package com.comfyui.studio.data.api

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val TAG = "ComfyAPI"

class ComfyApi(private var baseUrl: String, private var apiKey: String = "") {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30,   TimeUnit.SECONDS)
        .writeTimeout(30,  TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    fun updateBase(url: String) { baseUrl = url.trimEnd('/') }
    fun updateApiKey(key: String) { apiKey = key }

    /** Adds Authorization header if an API key is set */
    private fun Request.Builder.withAuth(): Request.Builder = apply {
        if (apiKey.isNotBlank()) header("Authorization", "Bearer $apiKey")
    }

    // ── Connectivity ──────────────────────────────────────────────────────────
    suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
        try {
            val r = client.newCall(Request.Builder().url("$baseUrl/queue").withAuth().build()).execute()
            r.close()
            r.isSuccessful
        } catch (e: Exception) { false }
    }

    // ── Model file lists ───────────────────────────────────────────────────────
    suspend fun fetchModels(type: String): List<String> = withContext(Dispatchers.IO) {
        // CLIP/text encoders live in TWO folders — fetch both and merge
        if (type == "clip") return@withContext fetchClipFromAllSources()

        val endpoint = when (type) {
            "checkpoints"        -> "/models/checkpoints"
            "loras"              -> "/models/loras"
            "vae"                -> "/models/vae"
            "unet"               -> "/models/unet"
            "upscale_models"     -> "/models/upscale_models"
            "controlnet"         -> "/models/controlnet"
            "animatediff_models" -> "/models/animatediff_models"
            else                 -> "/models/$type"
        }
        try {
            val r = client.newCall(Request.Builder().url("$baseUrl$endpoint").withAuth().build()).execute()
            if (r.isSuccessful) {
                val body = r.body?.string()
                if (!body.isNullOrBlank()) {
                    val result = gson.fromJson<List<String>>(body, object : TypeToken<List<String>>() {}.type)
                    if (!result.isNullOrEmpty()) return@withContext result
                }
            }
            r.close()
        } catch (e: Exception) {
            Log.w(TAG, "fetchModels $type direct: ${e.message}")
        }
        try {
            val r = client.newCall(Request.Builder().url("$baseUrl/object_info").withAuth().build()).execute()
            if (!r.isSuccessful) return@withContext emptyList()
            val body = r.body?.string() ?: return@withContext emptyList()
            val json = gson.fromJson(body, JsonObject::class.java) ?: return@withContext emptyList()
            val nodeNames = when (type) {
                "unet" -> listOf("UnetLoaderGGUF", "UNETLoader", "UnetLoader")
                else   -> emptyList()
            }
            val results = mutableSetOf<String>()
            for (nodeName in nodeNames) {
                val node = json[nodeName]?.asJsonObject ?: continue
                val inputs = node["input"]?.asJsonObject ?: continue
                val required = inputs["required"]?.asJsonObject ?: continue
                required.entrySet().forEach { (_, v) ->
                    val arr = v?.asJsonArray ?: return@forEach
                    val opts = arr.firstOrNull()?.asJsonArray ?: return@forEach
                    opts.forEach { el -> el?.asString?.let { results.add(it) } }
                }
            }
            results.toList()
        } catch (e: Exception) {
            Log.w(TAG, "fetchModels $type object_info: ${e.message}")
            emptyList()
        }
    }

    /** Merges models/clip + models/text_encoders into one deduplicated sorted list */
    private suspend fun fetchClipFromAllSources(): List<String> {
        val merged = linkedSetOf<String>()
        for (endpoint in listOf("/models/clip", "/models/text_encoders")) {
            try {
                val r = client.newCall(Request.Builder().url("$baseUrl$endpoint").withAuth().build()).execute()
                if (r.isSuccessful) {
                    val body = r.body?.string()
                    if (!body.isNullOrBlank()) {
                        val list = gson.fromJson<List<String>>(body, object : TypeToken<List<String>>() {}.type)
                        if (!list.isNullOrEmpty()) merged.addAll(list)
                    }
                }
                r.close()
            } catch (e: Exception) { Log.w(TAG, "fetchClip $endpoint: ${e.message}") }
        }
        if (merged.isEmpty()) {
            try {
                val r = client.newCall(Request.Builder().url("$baseUrl/object_info").withAuth().build()).execute()
                if (r.isSuccessful) {
                    val body = r.body?.string()
                    if (!body.isNullOrBlank()) {
                        val json = gson.fromJson(body, JsonObject::class.java)
                        for (n in listOf("CLIPLoader", "DualCLIPLoader", "TripleCLIPLoader")) {
                            val req = json[n]?.asJsonObject?.get("input")?.asJsonObject?.get("required")?.asJsonObject ?: continue
                            req.entrySet().forEach { (_, v) ->
                                v?.asJsonArray?.firstOrNull()?.asJsonArray?.forEach { el -> el?.asString?.let { merged.add(it) } }
                            }
                        }
                    }
                }
                r.close()
            } catch (e: Exception) { Log.w(TAG, "fetchClip object_info: ${e.message}") }
        }
        return merged.toList().sorted()
    }

    // ── Queue prompt ──────────────────────────────────────────────────────────
    suspend fun queuePrompt(workflow: Map<String, Any>): String? = withContext(Dispatchers.IO) {
        try {
            val body = gson.toJson(mapOf("prompt" to workflow, "client_id" to "comfystudio"))
            val req = Request.Builder()
                .url("$baseUrl/prompt")
                .post(body.toRequestBody("application/json".toMediaType()))
                .withAuth()
                .build()
            val r = client.newCall(req).execute()
            if (!r.isSuccessful) {
                Log.e(TAG, "queue failed HTTP ${r.code}")
                return@withContext null
            }
            val json = gson.fromJson(r.body?.string(), JsonObject::class.java)
            json["prompt_id"]?.asString
        } catch (e: Exception) {
            Log.e(TAG, "queuePrompt: ${e.message}")
            null
        }
    }

    // ── History ───────────────────────────────────────────────────────────────
    suspend fun getHistory(promptId: String): JsonObject? = withContext(Dispatchers.IO) {
        try {
            val r = client.newCall(Request.Builder().url("$baseUrl/history/$promptId").withAuth().build()).execute()
            if (!r.isSuccessful) return@withContext null
            gson.fromJson(r.body?.string(), JsonObject::class.java)
        } catch (e: Exception) { null }
    }

    // ── Queue status ──────────────────────────────────────────────────────────
    suspend fun getQueue(): JsonObject? = withContext(Dispatchers.IO) {
        try {
            val r = client.newCall(Request.Builder().url("$baseUrl/queue").withAuth().build()).execute()
            if (!r.isSuccessful) return@withContext null
            gson.fromJson(r.body?.string(), JsonObject::class.java)
        } catch (e: Exception) { null }
    }

    // ── Upload image ──────────────────────────────────────────────────────────
    suspend fun uploadImage(bytes: ByteArray, filename: String, mimeType: String = "image/png"): String? =
        withContext(Dispatchers.IO) {
            try {
                val body = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("image", filename, bytes.toRequestBody(mimeType.toMediaType()))
                    .addFormDataPart("type", "input")
                    .addFormDataPart("overwrite", "true")
                    .build()
                val r = client.newCall(Request.Builder().url("$baseUrl/upload/image").post(body).withAuth().build()).execute()
                if (!r.isSuccessful) return@withContext null
                val json = gson.fromJson(r.body?.string(), JsonObject::class.java)
                val name = json["name"]?.asString ?: return@withContext null
                val sub  = json["subfolder"]?.asString
                if (!sub.isNullOrEmpty()) "$sub/$name" else name
            } catch (e: Exception) {
                Log.e(TAG, "uploadImage: ${e.message}")
                null
            }
        }

    // ── View/fetch image bytes ────────────────────────────────────────────────
    fun imageUrl(filename: String, subfolder: String = "", type: String = "output") =
        "$baseUrl/view?filename=${filename}&subfolder=${subfolder}&type=$type"

    /**
     * Browse any folder on the ComfyUI server using the /api/folder endpoint.
     * Returns list of filenames ending in .json
     */
    suspend fun browseWorkflows(subfolder: String): List<com.comfyui.studio.data.model.RemoteWorkflow> =
        withContext(Dispatchers.IO) {
            try {
                // Try ComfyUI /api/userdata endpoint (ComfyUI >= 0.3)
                val candidates = listOf(subfolder, "workflows", "user/default/workflows", "output", "").distinct()
                for (dir in candidates) {
                    val url = "$baseUrl/api/userdata?dir=${dir}&recurse=false&full_info=true"
                    val r = client.newCall(Request.Builder().url(url).withAuth().build()).execute()
                    if (r.isSuccessful) {
                        val body = r.body?.string() ?: continue
                        val results = parseWorkflowList(body, dir)
                        if (results.isNotEmpty()) return@withContext results
                    }
                }
                emptyList()
            } catch (e: Exception) {
                Log.w(TAG, "browseWorkflows: ${e.message}")
                emptyList()
            }
        }

    private fun parseWorkflowList(json: String, subfolder: String): List<com.comfyui.studio.data.model.RemoteWorkflow> {
        return try {
            val arr = gson.fromJson(json, com.google.gson.JsonArray::class.java)
            arr.mapNotNull { el ->
                val obj = el?.asJsonObject ?: return@mapNotNull null
                val name = obj["name"]?.asString ?: obj["filename"]?.asString ?: return@mapNotNull null
                if (!name.endsWith(".json", ignoreCase = true)) return@mapNotNull null
                val size = obj["size"]?.asLong ?: 0L
                val mod  = obj["modified"]?.asLong ?: 0L
                com.comfyui.studio.data.model.RemoteWorkflow(
                    filename   = name,
                    subfolder  = subfolder,
                    sizeBytes  = size,
                    modified   = mod,
                    category   = guessCategory(name),
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun guessCategory(name: String): com.comfyui.studio.data.model.WorkflowCategory {
        val n = name.lowercase()
        return when {
            "flux"       in n -> com.comfyui.studio.data.model.WorkflowCategory.FLUX
            "sdxl"       in n -> com.comfyui.studio.data.model.WorkflowCategory.SDXL
            "upscale"    in n -> com.comfyui.studio.data.model.WorkflowCategory.UPSCALE
            "video"      in n || "svd" in n -> com.comfyui.studio.data.model.WorkflowCategory.VIDEO
            "inpaint"    in n -> com.comfyui.studio.data.model.WorkflowCategory.INPAINT
            "controlnet" in n || "depth" in n -> com.comfyui.studio.data.model.WorkflowCategory.CONTROLNET
            "img2img"    in n -> com.comfyui.studio.data.model.WorkflowCategory.IMG2IMG
            "txt2img"    in n -> com.comfyui.studio.data.model.WorkflowCategory.TXT2IMG
            else              -> com.comfyui.studio.data.model.WorkflowCategory.OTHER
        }
    }

    // ── Fetch live workflow from ComfyUI ──────────────────────────────────────
    /**
     * Fetches a JSON workflow file from the ComfyUI server.
     *
     * The /view endpoint only serves images and will reject .json files, so we
     * use proper file-serving endpoints instead:
     *   1. /api/userdata/{path}          — ComfyUI >= 0.3 (handles output/ too)
     *   2. /api/userdata?file={path}     — alternative query-param form
     *   3. /{path}                       — direct path (works with reverse proxies
     *                                      or ComfyUI setups that serve static files)
     */
    suspend fun fetchLiveWorkflow(wfPath: String, filename: String): Map<String, Any>? =
        withContext(Dispatchers.IO) {
            val sub      = wfPath.trim('/')
            val filePath = if (sub.isBlank()) filename else "$sub/$filename"

            // URL-encode each path segment individually so spaces/special chars don't break the URL.
            // We encode each segment separately and re-join with '/' so directory separators survive.
            fun String.encPath() = split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            val encFile = filename.encPath()
            val encPath = filePath.encPath()
            val encSub  = sub.encPath()

            val candidates = listOf(
                "$baseUrl/api/userdata/$encPath",
                "$baseUrl/api/userdata?file=$encPath",
                "$baseUrl/api/userdata/workflows/$encFile",
                "$baseUrl/api/userdata/user/default/workflows/$encFile",
                "$baseUrl/$encPath",
                // Also try un-encoded in case the server doesn't accept encoding
                "$baseUrl/api/userdata/$filePath",
                "$baseUrl/api/userdata?file=$filePath",
                "$baseUrl/$filePath",
                "$baseUrl/view?filename=$encFile&type=output&subfolder=$encSub",
            )
            for (url in candidates) {
                try {
                    val r = client.newCall(Request.Builder().url(url).withAuth().build()).execute()
                    if (!r.isSuccessful) { r.close(); continue }
                    val body = r.body?.string() ?: continue
                    if (body.isBlank() || !body.trimStart().startsWith("{")) continue
                    val result = gson.fromJson<Map<String, Any>>(
                        body, object : TypeToken<Map<String, Any>>() {}.type
                    )
                    if (result != null) return@withContext result
                } catch (e: Exception) {
                    Log.w(TAG, "fetchLiveWorkflow [$url]: ${e.message}")
                }
            }
            null
        }

    // ── Download image bytes ──────────────────────────────────────────────────
    suspend fun fetchImageBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val r = client.newCall(Request.Builder().url(url).withAuth().build()).execute()
            if (!r.isSuccessful) return@withContext null
            r.body?.bytes()
        } catch (e: Exception) {
            Log.e(TAG, "fetchImageBytes: ${e.message}")
            null
        }
    }

    // ── Interrupt ─────────────────────────────────────────────────────────────
    suspend fun interrupt() = withContext(Dispatchers.IO) {
        try {
            client.newCall(Request.Builder().url("$baseUrl/interrupt").post("".toRequestBody()).withAuth().build()).execute().close()
        } catch (_: Exception) {}
    }

    fun buildImageUrl(filename: String, subfolder: String, type: String) =
        "$baseUrl/view?filename=$filename&subfolder=$subfolder&type=$type"

    fun getOkHttp() = client
    fun getBaseUrl() = baseUrl
}
