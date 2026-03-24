package com.comfyui.studio.workflow

import com.comfyui.studio.data.model.*
import kotlin.random.Random

typealias Wf = MutableMap<String, Any>

private fun node(classType: String, inputs: Map<String, Any?>) =
    mapOf("class_type" to classType, "inputs" to inputs.filterValues { it != null })

private fun link(id: String, slot: Int = 0) = listOf(id, slot)

private fun rnd32() = Random.nextLong(0, 0xFFFFFFFFL)

// ── Shared params container ───────────────────────────────────────────────────
data class BaseParams(
    val pos: String, val neg: String,
    val ck: String, val vae: String, val te: String, val gguf: String,
    val sampler: String, val scheduler: String,
    val steps: Int, val cfg: Float, val denoise: Float,
    val w: Int, val h: Int, val batch: Int,
    val seed: Long, val loras: List<LoraRow>,
    /** CLIPLoader "type" arg — set per-pipeline in buildAutoWf */
    val teType: String = "stable_diffusion",
) {
    val useGguf   get() = gguf.isNotBlank() && gguf != "none"
    val useCustomTe get() = te.isNotBlank() && te != "default" && te != "none"
    val useVae    get() = vae.isNotBlank() && vae != "default" && vae != "none"
    val resolvedSeed get() = if (seed == -1L) rnd32() else seed
}

// ── Model loading helpers ─────────────────────────────────────────────────────
private fun Wf.addModel(p: BaseParams) {
    if (p.useGguf) {
        this["1"] = node("UnetLoaderGGUF", mapOf("unet_name" to p.gguf))
    } else {
        this["1"] = node("CheckpointLoaderSimple", mapOf("ckpt_name" to p.ck))
    }
}

/** Returns clip link [nodeId, slot] */
private fun Wf.addClip(p: BaseParams): List<Any> {
    // Custom TE always takes priority — use it regardless of GGUF
    if (p.useCustomTe) {
        this["11"] = node("CLIPLoader", mapOf("clip_name" to p.te, "type" to p.teType))
        return link("11")
    }
    // GGUF has no bundled CLIP — a custom TE must be selected
    if (p.useGguf) throw IllegalStateException(
        "GGUF mode requires a Text Encoder — select a CLIP file in the Checkpoint section"
    )
    // Standard checkpoint: slot 1 is the CLIP output
    return link("1", 1)
}

/** Returns vae link [nodeId, slot] — may throw if GGUF and no VAE */
private fun Wf.addVae(p: BaseParams): List<Any> {
    if (p.useVae) {
        this["12"] = node("VAELoader", mapOf("vae_name" to p.vae))
        return link("12")
    }
    if (p.useGguf) throw IllegalStateException("GGUF mode requires a VAE — select one in the Checkpoint section")
    return link("1", 2)
}

/** Returns (modelLink, clipLink) after threading LoRA stack */
private fun Wf.addLoras(p: BaseParams, modelIn: List<Any>, clipIn: List<Any>): Pair<List<Any>, List<Any>> {
    var modelLink = modelIn
    var clipLink  = clipIn
    p.loras.forEachIndexed { i, lora ->
        val nid = (20 + i).toString()
        this[nid] = node("LoraLoader", mapOf(
            "model"          to modelLink,
            "clip"           to clipLink,
            "lora_name"      to lora.name,
            "strength_model" to lora.strength,
            "strength_clip"  to lora.strength,
        ))
        modelLink = link(nid, 0)
        clipLink  = link(nid, 1)
    }
    return modelLink to clipLink
}

// ── TXT2IMG / IMG2IMG ─────────────────────────────────────────────────────────
fun buildTxt2ImgWf(p: BaseParams, uploadedFilename: String? = null, inpaintMask: String? = null): Wf {
    val W = mutableMapOf<String, Any>()
    W.addModel(p)
    val clipLink = W.addClip(p)
    val vaeLink  = W.addVae(p)
    val (modelLink, finalClip) = W.addLoras(p, link("1"), clipLink)

    W["6"] = node("CLIPTextEncode", mapOf("clip" to finalClip, "text" to p.pos))
    W["7"] = node("CLIPTextEncode", mapOf("clip" to finalClip, "text" to p.neg))

    val latLink: List<Any>
    if (uploadedFilename != null) {
        W["9"] = node("LoadImage", mapOf("image" to uploadedFilename, "upload" to "image"))
        if (inpaintMask != null) {
            W["15"] = node("LoadImage", mapOf("image" to inpaintMask, "upload" to "image"))
            // Convert loaded image to a single-channel mask tensor (uses red channel)
            W["17"] = node("ImageToMask", mapOf("image" to link("15"), "channel" to "red"))
            W["16"] = node("VAEEncodeForInpaint", mapOf("pixels" to link("9"), "vae" to vaeLink, "mask" to link("17"), "grow_mask_by" to 6))
            latLink = link("16")
        } else {
            W["10"] = node("VAEEncode", mapOf("pixels" to link("9"), "vae" to vaeLink))
            latLink = link("10")
        }
    } else {
        W["5"] = node("EmptyLatentImage", mapOf("width" to p.w, "height" to p.h, "batch_size" to p.batch))
        latLink = link("5")
    }

    W["3"] = node("KSampler", mapOf(
        "model" to modelLink, "positive" to link("6"), "negative" to link("7"),
        "latent_image" to latLink, "seed" to p.resolvedSeed,
        "steps" to p.steps, "cfg" to p.cfg,
        "sampler_name" to p.sampler, "scheduler" to p.scheduler, "denoise" to p.denoise,
    ))
    W["4"] = node("VAEDecode", mapOf("samples" to link("3"), "vae" to vaeLink))
    W["2"] = node("SaveImage", mapOf("images" to link("4"), "filename_prefix" to "cs"))
    return W
}

// ── UPSCALE ───────────────────────────────────────────────────────────────────
fun buildUpscaleWf(p: BaseParams, uploadedFilename: String, upscaleModel: String, factor: Int, tileDenoise: Float, tile: Int, pad: Int): Wf {
    val W = mutableMapOf<String, Any>()
    W.addModel(p)
    val clipLink = W.addClip(p)
    val vaeLink  = W.addVae(p)
    val (modelLink, finalClip) = W.addLoras(p, link("1"), clipLink)

    W["6"] = node("CLIPTextEncode", mapOf("clip" to finalClip, "text" to p.pos))
    W["7"] = node("CLIPTextEncode", mapOf("clip" to finalClip, "text" to p.neg))

    W["9"]  = node("LoadImage", mapOf("image" to uploadedFilename, "upload" to "image"))
    W["30"] = node("UpscaleModelLoader", mapOf("model_name" to upscaleModel))
    W["31"] = node("UltimateSDUpscale", mapOf(
        "image" to link("9"), "model" to modelLink, "positive" to link("6"), "negative" to link("7"),
        "vae" to vaeLink, "upscale_model" to link("30"),
        "upscale_by" to factor, "tile_width" to tile, "tile_height" to tile,
        "tile_padding" to pad, "seam_fix_mode" to "None", "seam_fix_denoise" to tileDenoise,
        "seam_fix_width" to 64, "seam_fix_mask_blur" to 8, "seam_fix_padding" to 16,
        "force_uniform_tiles" to true, "tiled_decode" to false,
        "seed" to p.resolvedSeed, "steps" to p.steps, "cfg" to p.cfg,
        "sampler_name" to p.sampler, "scheduler" to p.scheduler, "denoise" to tileDenoise,
    ))
    W["2"] = node("SaveImage", mapOf("images" to link("31"), "filename_prefix" to "cs_up"))
    return W
}

// ── VIDEO DIFFUSION ───────────────────────────────────────────────────────────
fun buildVideoWf(p: BaseParams, uploadedFilename: String, videoModel: String, frames: Int, fps: Int, motion: Int, aug: Float): Wf {
    val W = mutableMapOf<String, Any>()
    W["9"] = node("LoadImage", mapOf("image" to uploadedFilename, "upload" to "image"))
    val isXt = videoModel == "svd_xt"
    val ckName = if (isXt) "svd_xt.safetensors" else "svd.safetensors"
    W["1"]  = node("ImageOnlyCheckpointLoader", mapOf("ckpt_name" to ckName))
    W["30"] = node("SVD_img2vid_Conditioning", mapOf(
        "clip_vision" to link("1", 1), "init_image" to link("9"), "vae" to link("1", 2),
        "width" to p.w, "height" to p.h, "video_frames" to frames,
        "motion_bucket_id" to motion, "fps" to fps, "augmentation_level" to aug,
    ))
    W["3"] = node("KSampler", mapOf(
        "model" to link("1"), "positive" to link("30"), "negative" to link("30", 1),
        "latent_image" to link("30", 2), "seed" to p.resolvedSeed,
        "steps" to p.steps, "cfg" to p.cfg,
        "sampler_name" to p.sampler, "scheduler" to p.scheduler, "denoise" to p.denoise,
    ))
    W["4"] = node("VAEDecode", mapOf("samples" to link("3"), "vae" to link("1", 2)))
    W["2"] = node("SaveAnimatedWEBP", mapOf("images" to link("4"), "filename_prefix" to "cs_video", "fps" to fps, "lossless" to false, "quality" to 85))
    return W
}

// ── SDXL ──────────────────────────────────────────────────────────────────────
fun buildSdxlWf(p: BaseParams, baseSteps: Int, refSteps: Int, aesP: Float, aesN: Float, refiner: String): Wf {
    val W = mutableMapOf<String, Any>()
    W["1"] = node("CheckpointLoaderSimple", mapOf("ckpt_name" to p.ck))
    val clipLink = link("1", 1)
    val vaeLink  = if (p.useVae) { W["12"] = node("VAELoader", mapOf("vae_name" to p.vae)); link("12") } else link("1", 2)
    val (modelLink, finalClip) = W.addLoras(p, link("1"), clipLink)

    W["6"] = node("CLIPTextEncodeSDXL", mapOf(
        "clip" to finalClip, "text_g" to p.pos, "text_l" to p.pos,
        "width" to p.w, "height" to p.h, "target_width" to p.w, "target_height" to p.h,
        "crop_w" to 0, "crop_h" to 0,
    ))
    W["7"] = node("CLIPTextEncodeSDXLRefiner", mapOf("clip" to finalClip, "ascore" to aesN, "text" to p.neg, "width" to p.w, "height" to p.h))
    W["5"] = node("EmptyLatentImage", mapOf("width" to p.w, "height" to p.h, "batch_size" to p.batch))
    W["3"] = node("KSampler", mapOf(
        "model" to modelLink, "positive" to link("6"), "negative" to link("7"),
        "latent_image" to link("5"), "seed" to p.resolvedSeed,
        "steps" to baseSteps, "cfg" to p.cfg,
        "sampler_name" to p.sampler, "scheduler" to p.scheduler, "denoise" to 1.0,
    ))
    if (refiner.isNotBlank() && refiner != "none") {
        W["80"] = node("CLIPTextEncodeSDXLRefiner", mapOf("clip" to finalClip, "ascore" to aesP, "text" to p.pos, "width" to p.w, "height" to p.h))
        W["40"] = node("CheckpointLoaderSimple", mapOf("ckpt_name" to refiner))
        W["41"] = node("KSampler", mapOf(
            "model" to link("40"), "positive" to link("80"), "negative" to link("7"),
            "latent_image" to link("3"), "seed" to p.resolvedSeed,
            "steps" to refSteps, "cfg" to p.cfg,
            "sampler_name" to p.sampler, "scheduler" to p.scheduler, "denoise" to 0.25f,
        ))
        W["4"] = node("VAEDecode", mapOf("samples" to link("41"), "vae" to vaeLink))
    } else {
        W["4"] = node("VAEDecode", mapOf("samples" to link("3"), "vae" to vaeLink))
    }
    W["2"] = node("SaveImage", mapOf("images" to link("4"), "filename_prefix" to "cs_sdxl"))
    return W
}

// ── SD3 ───────────────────────────────────────────────────────────────────────
fun buildSd3Wf(p: BaseParams, variant: String, shift: Float, clipg: String, t5: String): Wf {
    val W = mutableMapOf<String, Any>()
    W["1"] = node("CheckpointLoaderSimple", mapOf("ckpt_name" to p.ck))

    val useClipG = clipg.isNotBlank() && clipg != "default"
    val useT5    = t5.isNotBlank()    && t5    != "none"

    // Resolve the primary clip source before threading LoRAs
    val sd3ClipSrc: List<Any> = if (useClipG || useT5) {
        W["20"] = node("CLIPLoader", mapOf("clip_name" to if (useClipG) clipg else "clip_g.safetensors", "type" to "sd3"))
        link("20")
    } else {
        link("1", 1)
    }

    // Thread the user LoRA stack (model + clip)
    val (sd3Model, sd3Clip) = W.addLoras(p, link("1"), sd3ClipSrc)

    W["6"]  = node("CLIPTextEncode", mapOf("clip" to sd3Clip, "text" to p.pos))
    W["7"]  = node("CLIPTextEncode", mapOf("clip" to sd3Clip, "text" to p.neg))

    if (useT5) {
        W["21"] = node("CLIPLoader", mapOf("clip_name" to t5, "type" to "sd3"))
        W["22"] = node("ConditioningConcat", mapOf("conditioning_1" to link("6"), "conditioning_2" to link("21")))
    }

    W["8"]  = node("ModelSamplingSD3", mapOf("model" to sd3Model, "shift" to shift))
    W["5"]  = node("EmptySD3LatentImage", mapOf("width" to p.w, "height" to p.h, "batch_size" to p.batch))
    W["3"]  = node("KSampler", mapOf(
        "model" to link("8"), "positive" to link("6"), "negative" to link("7"),
        "latent_image" to link("5"), "seed" to p.resolvedSeed,
        "steps" to p.steps, "cfg" to p.cfg,
        "sampler_name" to "dpmpp_2m", "scheduler" to "sgm_uniform", "denoise" to 1.0,
    ))
    W["4"] = node("VAEDecode", mapOf("samples" to link("3"), "vae" to link("1", 2)))
    W["2"] = node("SaveImage", mapOf("images" to link("4"), "filename_prefix" to "cs_sd3"))
    return W
}

// ── FLUX ──────────────────────────────────────────────────────────────────────
fun buildFluxWf(p: BaseParams, guidance: Float, shift: Float, fluxClip: String, fluxT5: String): Wf {
    val W = mutableMapOf<String, Any>()
    W["1"] = node("CheckpointLoaderSimple", mapOf("ckpt_name" to p.ck))

    val useFluxClip = fluxClip.isNotBlank() && fluxClip != "default" && fluxClip != "none"
    val useFluxT5   = fluxT5.isNotBlank()   && fluxT5   != "default"  && fluxT5   != "none"
    val clipSrc: List<Any>
    if (useFluxClip || useFluxT5) {
        W["20"] = node("CLIPLoader", mapOf("clip_name" to if (useFluxClip) fluxClip else "clip_l.safetensors", "type" to "flux"))
        clipSrc = link("20")
    } else {
        // No explicit CLIP — try checkpoint's bundled clip; Flux1 checkpoints expose clip at slot 1
        clipSrc = link("1", 1)
    }

    // Thread LoRA stack after base model + clip are resolved
    val (fluxModel, fluxClip) = W.addLoras(p, link("1"), clipSrc)
    W["6"]  = node("CLIPTextEncode", mapOf("clip" to fluxClip, "text" to p.pos))
    W["7"]  = node("CLIPTextEncode", mapOf("clip" to fluxClip, "text" to p.neg))
    W["8"]  = node("ModelSamplingFlux", mapOf("model" to fluxModel, "max_shift" to shift, "base_shift" to 0.5f, "width" to p.w, "height" to p.h))
    W["9"]  = node("FluxGuidance", mapOf("conditioning" to link("6"), "guidance" to guidance))
    W["5"]  = node("EmptyLatentImage", mapOf("width" to p.w, "height" to p.h, "batch_size" to p.batch))
    W["3"]  = node("KSampler", mapOf(
        "model" to link("8"), "positive" to link("9"), "negative" to link("7"),
        "latent_image" to link("5"), "seed" to p.resolvedSeed,
        "steps" to p.steps, "cfg" to 1.0, "sampler_name" to "euler", "scheduler" to "simple", "denoise" to 1.0,
    ))
    val fluxVaeLink: List<Any> = if (p.useVae) {
        W["21"] = node("VAELoader", mapOf("vae_name" to p.vae)); link("21")
    } else link("1", 2)
    W["4"]  = node("VAEDecode", mapOf("samples" to link("3"), "vae" to fluxVaeLink))
    W["2"]  = node("SaveImage", mapOf("images" to link("4"), "filename_prefix" to "cs_flux"))
    return W
}

// ── LUMINA2 ───────────────────────────────────────────────────────────────────
fun buildLumina2Wf(p: BaseParams, lumClip: String, gguf: String): Wf {
    val W = mutableMapOf<String, Any>()
    if (gguf.isNotBlank() && gguf != "none")
        W["1"] = node("UnetLoaderGGUF", mapOf("unet_name" to gguf))
    else
        W["1"] = node("CheckpointLoaderSimple", mapOf("ckpt_name" to p.ck))
    val clipName = if (lumClip == "default") "clip_l_4b.safetensors" else lumClip
    W["20"] = node("CLIPLoader", mapOf("clip_name" to clipName, "type" to "llama"))
    // Thread LoRA stack — Lumina2 uses a separate CLIPLoader so we pass link("20") as clipIn
    val (lumModel, lumClip2) = W.addLoras(p, link("1"), link("20"))
    W["21"] = node("CLIPTextEncode", mapOf("clip" to lumClip2, "text" to p.pos))
    W["22"] = node("ConditioningZeroOut", mapOf("conditioning" to link("21")))
    W["5"]  = node("EmptySD3LatentImage", mapOf("width" to p.w, "height" to p.h, "batch_size" to p.batch))
    W["3"]  = node("KSampler", mapOf(
        "model" to lumModel, "positive" to link("21"), "negative" to link("22"),
        "latent_image" to link("5"), "seed" to p.resolvedSeed,
        "steps" to p.steps, "cfg" to p.cfg, "sampler_name" to p.sampler, "scheduler" to p.scheduler, "denoise" to 1.0,
    ))
    W["4"]  = node("VAEDecode", mapOf("samples" to link("3"), "vae" to link("1", 2)))
    W["2"]  = node("SaveImage", mapOf("images" to link("4"), "filename_prefix" to "cs_lumina2"))
    return W
}

// ── QWEN EDIT ────────────────────────────────────────────────────────────────
fun buildQwenEditWf(p: BaseParams, uploadedFilename: String, clipName: String, loraName: String, shift: Float, cfgNorm: Float): Wf {
    val W = mutableMapOf<String, Any>()
    if (p.useGguf) W["1"] = node("UnetLoaderGGUF", mapOf("unet_name" to p.gguf))
    else W["1"] = node("UNETLoader", mapOf("unet_name" to "qwen_image_edit_2509_fp8_e4m3fn.safetensors", "weight_dtype" to "default"))
    W["2"]  = node("LoraLoaderModelOnly", mapOf("model" to link("1"), "lora_name" to loraName, "strength_model" to 1.0f))
    // Chain user LoRA stack (model-only) after the dedicated Qwen LoRA
    var qwenModel: List<Any> = link("2")
    p.loras.filter { it.name.isNotBlank() && it.name != "none" }.forEachIndexed { i, lora ->
        val nid = (50 + i).toString()
        W[nid] = node("LoraLoaderModelOnly", mapOf("model" to qwenModel, "lora_name" to lora.name, "strength_model" to lora.strength))
        qwenModel = listOf(nid, 0)
    }
    W["3"]  = node("ModelSamplingAuraFlow", mapOf("model" to qwenModel, "shift" to shift))
    W["4"]  = node("CFGNorm", mapOf("model" to link("3"), "strength" to cfgNorm))
    W["10"] = node("CLIPLoader", mapOf("clip_name" to clipName, "type" to "qwen_image"))
    W["11"] = node("VAELoader", mapOf("vae_name" to "qwen_image_vae.safetensors"))
    W["20"] = node("LoadImage", mapOf("image" to uploadedFilename, "upload" to "image"))
    W["21"] = node("FluxKontextImageScale", mapOf("image" to link("20")))
    W["22"] = node("VAEEncode", mapOf("pixels" to link("21"), "vae" to link("11")))
    W["30"] = node("TextEncodeQwenImageEditPlus", mapOf("clip" to link("10"), "vae" to link("11"), "image1" to link("21"), "prompt" to p.pos))
    W["31"] = node("TextEncodeQwenImageEditPlus", mapOf("clip" to link("10"), "vae" to link("11"), "image1" to link("21"), "prompt" to ""))
    W["40"] = node("KSampler", mapOf(
        "model" to link("4"), "positive" to link("30"), "negative" to link("31"),
        "latent_image" to link("22"), "seed" to p.resolvedSeed,
        "steps" to p.steps, "cfg" to p.cfg, "sampler_name" to "euler", "scheduler" to "simple", "denoise" to 1.0,
    ))
    W["41"] = node("VAEDecode", mapOf("samples" to link("40"), "vae" to link("11")))
    W["42"] = node("SaveImage", mapOf("images" to link("41"), "filename_prefix" to "cs_qwenedit"))
    return W
}

// ── QWEN T2I ─────────────────────────────────────────────────────────────────
fun buildQwenT2iWf(p: BaseParams, clipName: String, lora1: String, lora2: String): Wf {
    val W = mutableMapOf<String, Any>()
    if (p.useGguf) W["1"] = node("UnetLoaderGGUF", mapOf("unet_name" to p.gguf))
    else W["1"] = node("UNETLoader", mapOf("unet_name" to "qwen_image_t2i_2512_fp8_e4m3fn.safetensors", "weight_dtype" to "default"))
    W["2"]  = node("LoraLoaderModelOnly", mapOf("model" to link("1"), "lora_name" to lora1, "strength_model" to 1.0f))
    if (lora2.isNotBlank() && lora2 != "none")
        W["2b"] = node("LoraLoaderModelOnly", mapOf("model" to link("2"), "lora_name" to lora2, "strength_model" to 1.0f))
    var qwenT2iModel: List<Any> = if (lora2.isNotBlank() && lora2 != "none") link("2b") else link("2")
    // Chain user LoRA stack (model-only) after the dedicated Qwen LoRAs
    p.loras.filter { it.name.isNotBlank() && it.name != "none" }.forEachIndexed { i, lora ->
        val nid = (50 + i).toString()
        W[nid] = node("LoraLoaderModelOnly", mapOf("model" to qwenT2iModel, "lora_name" to lora.name, "strength_model" to lora.strength))
        qwenT2iModel = listOf(nid, 0)
    }
    W["3"]  = node("ModelSamplingAuraFlow", mapOf("model" to qwenT2iModel, "shift" to 3.0f))
    W["10"] = node("CLIPLoader", mapOf("clip_name" to clipName, "type" to "qwen_image"))
    W["20"] = node("TextEncodeQwenImageT2I", mapOf("clip" to link("10"), "prompt" to p.pos))
    W["21"] = node("TextEncodeQwenImageT2I", mapOf("clip" to link("10"), "prompt" to p.neg))
    W["5"]  = node("EmptySD3LatentImage", mapOf("width" to p.w, "height" to p.h, "batch_size" to p.batch))
    W["40"] = node("KSampler", mapOf(
        "model" to link("3"), "positive" to link("20"), "negative" to link("21"),
        "latent_image" to link("5"), "seed" to p.resolvedSeed,
        "steps" to p.steps, "cfg" to p.cfg, "sampler_name" to "euler", "scheduler" to "simple", "denoise" to 1.0,
    ))
    W["41"] = node("VAEDecode", mapOf("samples" to link("40"), "vae" to link("1", 2)))
    W["42"] = node("SaveImage", mapOf("images" to link("41"), "filename_prefix" to "cs_qwent2i"))
    return W
}

// ── BG REMOVE ────────────────────────────────────────────────────────────────
fun buildBgRemoveWf(uploadedFilename: String, model: String = "u2net"): Wf {
    val W = mutableMapOf<String, Any>()
    W["9"] = node("LoadImage",           mapOf("image" to uploadedFilename, "upload" to "image"))
    W["10"] = node("InspyrenetRembgSession", mapOf("model" to model, "torch_compile" to false))
    W["11"] = node("InspyrenetRembg",    mapOf("image" to link("9"), "rembg_session" to link("10"), "post_processing" to false, "only_mask" to false, "alpha_matting" to false, "alpha_matting_foreground_threshold" to 240, "alpha_matting_background_threshold" to 10, "alpha_matting_erode_size" to 10, "bgcolor" to null))
    W["2"]  = node("SaveImage",          mapOf("images" to link("11"), "filename_prefix" to "cs_bgremove"))
    return W
}

// ── INJECT (for JSON / Live modes) ───────────────────────────────────────────
fun injectParams(wf: MutableMap<String, Any>, pos: String, neg: String, seed: Long, w: Int, h: Int, posId: String?, negId: String?, ksId: String?, latId: String?) {
    val resolvedSeed = if (seed == -1L) rnd32() else seed

    // Try provided IDs first
    fun setInput(nodeId: String?, field: String, value: Any) {
        val n = nodeId?.let { wf[it] } as? Map<*, *> ?: return
        val inputs = n["inputs"] as? MutableMap<String, Any> ?: return
        inputs[field] = value
    }

    // Auto-detect if IDs are blank
    var pId = posId?.takeIf { it.isNotBlank() }
    var nId = negId?.takeIf { it.isNotBlank() }
    var kId = ksId?.takeIf { it.isNotBlank() }
    var lId = latId?.takeIf { it.isNotBlank() }

    if (pId == null || nId == null || kId == null) {
        @Suppress("UNCHECKED_CAST")
        val entries = wf.entries.toList()
        val ks    = entries.find { (_, v) -> (v as? Map<*, *>)?.get("class_type").let { it == "KSampler" || it == "KSamplerAdvanced" } }
        val lat   = entries.find { (_, v) -> (v as? Map<*, *>)?.get("class_type").let { it == "EmptyLatentImage" || it == "EmptySD3LatentImage" } }
        if (kId == null) kId = ks?.key
        if (lId == null) lId = lat?.key
        // Derive pos/neg by tracing KSampler's positive/negative links → more reliable than index order
        if ((pId == null || nId == null) && kId != null) {
            val ksInputs = (wf[kId] as? Map<*, *>)?.get("inputs") as? Map<*, *>
            fun resolveLink(field: String): String? {
                val arr = ksInputs?.get(field) as? List<*> ?: return null
                return arr.firstOrNull()?.toString()
            }
            // Walk through conditioning chains to find the root CLIPTextEncode node
            fun followToClip(nodeId: String?): String? {
                var cur = nodeId ?: return null
                repeat(8) {
                    val node = wf[cur] as? Map<*, *> ?: return null
                    val ct   = node["class_type"] as? String ?: return null
                    if (ct == "CLIPTextEncode") return cur
                    val inputs = node["inputs"] as? Map<*, *> ?: return null
                    // Follow first list-type input that points to another node
                    val next = inputs.values.filterIsInstance<List<*>>()
                        .firstOrNull { it.size >= 2 }?.firstOrNull()?.toString() ?: return null
                    cur = next
                }
                return null
            }
            if (pId == null) pId = followToClip(resolveLink("positive"))
            if (nId == null) nId = followToClip(resolveLink("negative"))
        }
        // Fallback: pick first two CLIPTextEncode nodes if tracing failed
        if (pId == null || nId == null) {
            val clips = entries.filter { (_, v) -> (v as? Map<*, *>)?.get("class_type") == "CLIPTextEncode" }
            if (pId == null && clips.isNotEmpty()) pId = clips[0].key
            if (nId == null && clips.size > 1)     nId = clips[1].key
        }
    }

    setInput(pId, "text", pos)
    setInput(nId, "text", neg)
    setInput(kId, "seed", resolvedSeed)
    if (lId != null) { setInput(lId, "width", w); setInput(lId, "height", h) }

    // Override Qwen text encoder nodes (use `prompt` not `text`)
    val qwenTypes = setOf("TextEncodeQwenImageEditPlus", "TextEncodeQwenImageT2I", "TextEncodeQwenImage")
    @Suppress("UNCHECKED_CAST")
    val qwenNodes = wf.entries
        .filter { (_, v) -> (v as? Map<*, *>)?.get("class_type") in qwenTypes }
        .sortedBy { it.key }
    qwenNodes.forEachIndexed { i, (key, _) ->
        setInput(key, "prompt", if (i == 0) pos else "")
    }
}

// ── ANIMATEDIFF ───────────────────────────────────────────────────────────────
fun buildAnimateDiffWf(
    p: BaseParams,
    adModel: String,
    frames: Int,
    fps: Int,
    uploadedFilename: String? = null,
): Wf {
    val W = mutableMapOf<String, Any>()
    W.addModel(p)
    val clipLink = W.addClip(p)
    val vaeLink  = W.addVae(p)
    val (modelLink, finalClip) = W.addLoras(p, link("1"), clipLink)

    // AnimateDiff motion module loader
    val adModelName = adModel.ifBlank { "mm_sd_v15_v2.ckpt" }
    W["50"] = node("ADE_LoadAnimateDiffModel", mapOf("model_name" to adModelName))
    W["51"] = node("ADE_ApplyAnimateDiffModel", mapOf(
        "motion_model" to link("50"),
        "model"        to modelLink,
        "beta_schedule" to "sqrt_linear (AnimateDiff)",
    ))

    W["6"] = node("CLIPTextEncode", mapOf("clip" to finalClip, "text" to p.pos))
    W["7"] = node("CLIPTextEncode", mapOf("clip" to finalClip, "text" to p.neg))

    val latLink: List<Any>
    if (uploadedFilename != null) {
        W["9"]  = node("LoadImage", mapOf("image" to uploadedFilename, "upload" to "image"))
        W["10"] = node("VAEEncode", mapOf("pixels" to link("9"), "vae" to vaeLink))
        latLink = link("10")
    } else {
        W["5"] = node("ADE_EmptyLatentImageLarge", mapOf(
            "width" to p.w, "height" to p.h,
            "batch_size" to frames,
        ))
        latLink = link("5")
    }

    W["3"] = node("KSampler", mapOf(
        "model"        to link("51"),
        "positive"     to link("6"),
        "negative"     to link("7"),
        "latent_image" to latLink,
        "seed"         to p.resolvedSeed,
        "steps"        to p.steps,
        "cfg"          to p.cfg,
        "sampler_name" to p.sampler,
        "scheduler"    to p.scheduler,
        "denoise"      to p.denoise,
    ))
    W["4"]  = node("VAEDecode", mapOf("samples" to link("3"), "vae" to vaeLink))
    // Save as animated WEBP
    W["60"] = node("ADE_IterationOptions", mapOf("batch_offset" to 0))
    W["2"]  = node("SaveAnimatedWEBP", mapOf(
        "images"          to link("4"),
        "filename_prefix" to "cs_ad",
        "fps"             to fps,
        "lossless"        to false,
        "quality"         to 85,
        "method"          to "default",
    ))
    return W
}
