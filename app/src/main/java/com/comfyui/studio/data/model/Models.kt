package com.comfyui.studio.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

// ── Gallery ──────────────────────────────────────────────────────────────────
@Entity(tableName = "gallery")
data class GalleryItem(
    @PrimaryKey val id: Long = System.currentTimeMillis(),
    val filename: String,
    val subfolder: String = "",
    val url: String,           // full URL to fetch from ComfyUI
    val thumbUrl: String = url,
    val prompt: String = "",
    val negPrompt: String = "",
    val model: String = "",
    val pipeline: String = "txt2img",
    val steps: Int = 20,
    val cfg: Float = 7f,
    val sampler: String = "euler_ancestral",
    val seed: Long = -1,
    val width: Int = 512,
    val height: Int = 512,
    val genTimeSec: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val loras: String = "",   // comma-separated
)

// ── Preset ────────────────────────────────────────────────────────────────────
data class Preset(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val pipeline: String,
    val model: String,
    val vae: String,
    val te: String,
    val gguf: String,
    val sampler: String,
    val scheduler: String,
    val steps: Int,
    val cfg: Float,
    val denoise: Float,
    val width: Int,
    val height: Int,
    val posPrompt: String,
    val negPrompt: String,
    val loras: String,   // JSON string
)

// ── LoRA row ──────────────────────────────────────────────────────────────────
data class LoraRow(
    val name: String,
    val strength: Float = 1f,
)

// ── Pipeline enum ─────────────────────────────────────────────────────────────
enum class Pipeline(val id: String, val label: String, val icon: String, val badge: String = "") {
    TXT2IMG    ("txt2img",     "txt2img",    "🖼️"),
    IMG2IMG    ("img2img",     "img2img",    "🔄"),
    UPSCALE    ("upscale",     "Upscale",    "⬆️"),
    VIDEO      ("video",       "Video",      "🎬", "BETA"),
    DEPTH      ("depth",       "Depth CN",   "📐"),
    ANIMATION  ("animation",   "Animate",    "🎭"),
    BGREMOVE   ("bgremove",    "BG Remove",  "✂️"),
    INPAINT    ("inpaint",     "Inpaint",    "🖌️"),
    ANIMATEDIFF("animatediff", "AnimateDiff","🌀", "NEW"),
    SDXL       ("sdxl",        "SDXL",       "🎨"),
    SD3        ("sd3",         "SD3",        "🧊", "NEW"),
    FLUX       ("flux",        "Flux",       "⚡", "NEW"),
    LUMINA2    ("lumina2",     "Lumina2",    "🌸", "NEW"),
    ZTURBO     ("zturbo",      "Z-Turbo",    "🔥", "NEW"),
    QWENEDIT   ("qwenedit",    "Qwen Edit",  "✏️", "NEW"),
    QWENT2I    ("qwent2i",     "Qwen t2i",   "🤖", "NEW"),
}

// ── Workflow mode ─────────────────────────────────────────────────────────────
enum class WfMode { AUTO, JSON, LIVE }

// ── Sampler / Scheduler options ───────────────────────────────────────────────
val SAMPLERS = listOf(
    "euler_ancestral" to "Euler A",
    "euler"           to "Euler",
    "dpmpp_2m"        to "DPM++ 2M",
    "dpmpp_2m_sde"    to "DPM++ 2M SDE",
    "dpmpp_3m_sde"    to "DPM++ 3M SDE",
    "ddim"            to "DDIM",
    "uni_pc"          to "UniPC",
    "lcm"             to "LCM",
    "res_multistep"   to "Res Multistep",
)

val SCHEDULERS = listOf(
    "karras"       to "Karras",
    "normal"       to "Normal",
    "exponential"  to "Exponential",
    "sgm_uniform"  to "SGM Uniform",
    "simple"       to "Simple",
)

// ── Server profile ────────────────────────────────────────────────────────────
data class ServerProfile(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val url: String,
    val apiKey: String = "",
    val isDefault: Boolean = false,
)

// ── Feed item (ephemeral, in-memory) ─────────────────────────────────────────
data class FeedItem(
    val id: Long = System.currentTimeMillis(),
    val url: String,
    val prompt: String,
    val pipeline: String,
    val model: String,
    val timestamp: Long = System.currentTimeMillis(),
)

// ── GenerationProgress ────────────────────────────────────────────────────────
data class GenProgress(
    val visible: Boolean = false,
    val message: String = "",
    val pct: Int = 0,
    val nodeInfo: String = "",
)

// ── Remote workflow (fetched from ComfyUI server) ─────────────────────────────
data class RemoteWorkflow(
    val filename: String,
    val subfolder: String = "",
    val sizeBytes: Long = 0L,
    val modified: Long = 0L,
    val category: WorkflowCategory = WorkflowCategory.OTHER,
    val description: String = "",
    val tags: List<String> = emptyList(),
)

enum class WorkflowCategory(val label: String, val icon: String) {
    TXT2IMG   ("Text to Image",   "🖼️"),
    IMG2IMG   ("Image to Image",  "🔄"),
    UPSCALE   ("Upscale",         "⬆️"),
    VIDEO     ("Video",           "🎬"),
    INPAINT   ("Inpaint",         "✏️"),
    CONTROLNET("ControlNet",      "📐"),
    FLUX      ("Flux",            "⚡"),
    SDXL      ("SDXL",            "🎨"),
    OTHER     ("Other",           "📄"),
}

// ── Queued generation prompt ───────────────────────────────────────────────────
data class QueuedPrompt(
    val id: Long = System.currentTimeMillis(),
    val label: String,
    val posPrompt: String,
    val negPrompt: String,
    val pipeline: String,
    val model: String,
    val seed: Long,
    val width: Int,
    val height: Int,
    val status: QueueStatus = QueueStatus.PENDING,
)

enum class QueueStatus { PENDING, RUNNING, DONE, FAILED }

// ── AppState — single source of truth flowing into UI ────────────────────────
data class AppState(
    val serverUrl: String = "http://192.168.1.100:8188",
    val wfPath: String = "output",
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val busy: Boolean = false,
    val pipeline: Pipeline = Pipeline.TXT2IMG,
    val wfMode: WfMode = WfMode.AUTO,
    val theme: AppTheme = AppTheme.DARK,
    val soundEnabled: Boolean = true,
    // Model files
    val checkpoints: List<String> = emptyList(),
    val vaes: List<String> = emptyList(),
    val clips: List<String> = emptyList(),
    val unets: List<String> = emptyList(),
    val loras: List<String> = emptyList(),
    val upscaleModels: List<String> = emptyList(),
    val controlnets: List<String> = emptyList(),
    val animatediffModels: List<String> = emptyList(),
    // Selected model values
    val selCk: String = "",
    val selVae: String = "default",
    val selTe: String = "default",
    val selGguf: String = "none",
    // LoRA stack
    val loraRows: List<LoraRow> = emptyList(),
    // Sampler
    val sampler: String = "euler_ancestral",
    val scheduler: String = "karras",
    val steps: Int = 20,
    val cfg: Float = 7f,
    val denoise: Float = 1f,
    // Size
    val width: Int = 512,
    val height: Int = 512,
    val batch: Int = 1,
    val seed: Long = -1L,
    // Prompts
    val posPrompt: String = "",
    val negPrompt: String = "",
    // Upload
    val uploadUri: android.net.Uri? = null,
    val uploadBytes: ByteArray? = null,
    val uploadName: String = "input.png",
    // Progress
    val progress: GenProgress = GenProgress(),
    // JSON mode
    val jsonList: List<String> = emptyList(),
    val selJson: String? = null,
    // Live mode
    val liveWfRaw: String? = null,
    val liveWfFetched: Boolean = false,
    // Gallery
    val gallery: List<GalleryItem> = emptyList(),
    val feed: List<FeedItem> = emptyList(),
    val presets: List<Preset> = emptyList(),
    val promptHistory: List<String> = emptyList(),
    // Pipeline-specific settings
    val upscaleFactor: Int = 4,
    val upscaleTileDenoise: Float = 0.35f,
    val upscaleTile: Int = 512,
    val upscalePad: Int = 32,
    val upscaleModel: String = "RealESRGAN_x4plus.pth",
    val videoModel: String = "svd",
    val videoFrames: Int = 14,
    val videoFps: Int = 8,
    val videoMotion: Int = 127,
    val videoAug: Float = 0.02f,
    val cnModel: String = "control_v11f1p_sd15_depth.pth",
    val cnPre: String = "depth_anything",
    val cnStrength: Float = 1f,
    val cnStart: Float = 0f,
    val cnEnd: Float = 1f,
    val animFrames: Int = 8,
    val animFps: Int = 12,
    val animDenoise: Float = 0.5f,
    val sdxlBaseSteps: Int = 20,
    val sdxlRefinerSteps: Int = 10,
    val sdxlRefiner: String = "none",
    val sd3Variant: String = "sd3_medium",
    val sd3Shift: Float = 3f,
    val fluxVariant: String = "flux1-dev",
    val fluxGuidance: Float = 3.5f,
    val lumina2Clip: String = "default",
    val lumina2Ratio: Float = 1f,
    val qwenEditClip: String = "qwen_2.5_vl_7b_fp8_scaled.safetensors",
    val qwenEditLora: String = "Qwen-Image-Edit-2509-Lightning-4steps-V1.0-bf16.safetensors",
    val qwenEditShift: Float = 3f,
    val qwenEditCfgNorm: Float = 1f,
    val qwenT2iClip: String = "qwen_2.5_vl_7b_fp8_scaled.safetensors",
    val qwenT2iLora: String = "Qwen-Image-T2I-2512-Lightning-4steps-V1.0-bf16.safetensors",
    // Flux shift (was referenced in ViewModel but missing from AppState)
    val fluxShift: Float = 1.15f,
    // Onboarding
    val onboardingDone: Boolean = false,
    val onboardingStep: Int = 0,      // 0=welcome, 1=server, 2=apikey, 3=ready
    // API key
    val apiKey: String = "",
    // Server profiles
    val serverProfiles: List<ServerProfile> = emptyList(),
    val activeProfileId: Long = -1L,
    // Error banner
    val errorBanner: String = "",
    val errorBannerVisible: Boolean = false,
    // Inpaint canvas mask
    val inpaintMaskBytes: ByteArray? = null,
    val autoMaskLoading: Boolean = false,
    val inpaintBrushSize: Float = 40f,
    val inpaintBrushHardness: Float = 0.8f,
    // Remote JSON workflows fetched from ComfyUI server
    val remoteWorkflows: List<RemoteWorkflow> = emptyList(),
    val remoteWorkflowsLoading: Boolean = false,
    val remoteWorkflowFilter: String = "",
    // Generation queue (multiple prompts queued locally)
    val genQueue: List<QueuedPrompt> = emptyList(),
    // Prompt enhancer loading state
    val promptEnhancerLoading: Boolean = false,
    // Gallery UI
    val galSearch: String = "",
    val galFilterModel: String = "",
    val galFilterDate: String = "all",
    val galSelected: Set<Long> = emptySet(),
    val galBatchMode: Boolean = false,
    val galCmpMode: Boolean = false,
    val galCmpSel: List<Long> = emptyList(),
    // Live inpaint
    val inpaintActive: Boolean = false,
    // Style tags
    val styleTagsActive: Set<String> = emptySet(),
    // Post-generation preview
    val lastGenImages: List<String> = emptyList(),
    val showGenPreview: Boolean = false,
    // JSON node id overrides
    val jiPos: String = "6",
    val jiNeg: String = "7",
    val jiKs: String = "",
    val jiLat: String = "",
    val liPos: String = "",
    val liNeg: String = "",
    val liKs: String = "",
    val liSeed: Long = -1L,
)

enum class AppTheme { DARK, LIGHT }
