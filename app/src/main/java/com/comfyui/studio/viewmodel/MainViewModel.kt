package com.comfyui.studio.viewmodel

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.comfyui.studio.data.api.*
import com.comfyui.studio.data.db.AppDatabase
import com.comfyui.studio.data.model.*
import com.comfyui.studio.data.prefs.AppPrefs
import com.comfyui.studio.data.prefs.PrefKeys
import com.comfyui.studio.workflow.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class MainViewModel(context: Context) : ViewModel() {

    private val appCtx = context.applicationContext
    private val prefs  = AppPrefs(appCtx)
    private val db     = AppDatabase.getInstance(appCtx)
    private val gson   = Gson()

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private lateinit var api: ComfyApi
    private lateinit var ws:  WsManager
    private var pollJob: Job? = null

    // ── Toast / snackbar events ────────────────────────────────────────────────
    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toasts: SharedFlow<String> = _toasts

    init {
        viewModelScope.launch { loadPrefs() }
        viewModelScope.launch { observeGallery() }
    }

    // ── Prefs load/save ────────────────────────────────────────────────────────
    private suspend fun loadPrefs() {
        val serverUrl  = prefs.observe(PrefKeys.SERVER_URL,    "http://192.168.1.100:8188").first()
        val wfPath     = prefs.observe(PrefKeys.WF_PATH,       "output").first()
        val pipelineId = prefs.observe(PrefKeys.PIPELINE,      "txt2img").first()
        val wfModeStr  = prefs.observe(PrefKeys.WF_MODE,       "AUTO").first()
        val themeStr   = prefs.observe(PrefKeys.THEME,         "DARK").first()
        val sound      = prefs.observe(PrefKeys.SOUND_ENABLED, true).first()
        val selCk      = prefs.observe(PrefKeys.SEL_CK,        "").first()
        val selVae     = prefs.observe(PrefKeys.SEL_VAE,       "default").first()
        val selTe      = prefs.observe(PrefKeys.SEL_TE,        "default").first()
        val selGguf    = prefs.observe(PrefKeys.SEL_GGUF,      "none").first()
        val sampler    = prefs.observe(PrefKeys.SAMPLER,       "euler_ancestral").first()
        val scheduler  = prefs.observe(PrefKeys.SCHEDULER,     "karras").first()
        val steps      = prefs.observe(PrefKeys.STEPS,         20).first()
        val cfg        = prefs.observe(PrefKeys.CFG,           7f).first()
        val denoise    = prefs.observe(PrefKeys.DENOISE,       1f).first()
        val w          = prefs.observe(PrefKeys.WIDTH,         512).first()
        val h          = prefs.observe(PrefKeys.HEIGHT,        512).first()
        val batch      = prefs.observe(PrefKeys.BATCH,         1).first()
        val seed       = prefs.observe(PrefKeys.SEED,          -1L).first()
        val pos        = prefs.observe(PrefKeys.POS_PROMPT,    "").first()
        val neg        = prefs.observe(PrefKeys.NEG_PROMPT,    "").first()
        val fluxShift  = prefs.observe(PrefKeys.FLUX_SHIFT,    1.15f).first()
        val brushSize  = prefs.observe(PrefKeys.INPAINT_BRUSH, 40f).first()
        val apiKey     = prefs.observe(PrefKeys.API_KEY,          "").first()
        val onboardingDone = prefs.observe(PrefKeys.ONBOARDING_DONE, false).first()
        val profilesJson   = prefs.observe(PrefKeys.SERVER_PROFILES, "").first()
        val activeProfileId = prefs.observe(PrefKeys.ACTIVE_PROFILE, -1L).first()

        // Cached file lists
        fun parseList(s: String) = if (s.isBlank()) emptyList() else
            gson.fromJson<List<String>>(s, object : TypeToken<List<String>>() {}.type) ?: emptyList()

        val filesJson   = mapOf(
            "ck"      to prefs.observe(PrefKeys.FILES_CK,     "").first(),
            "vae"     to prefs.observe(PrefKeys.FILES_VAE,    "").first(),
            "clip"    to prefs.observe(PrefKeys.FILES_CLIP,   "").first(),
            "unet"    to prefs.observe(PrefKeys.FILES_UNET,   "").first(),
            "lora"    to prefs.observe(PrefKeys.FILES_LORA,   "").first(),
            "upscale" to prefs.observe(PrefKeys.FILES_UPSCALE,"").first(),
            "cn"      to prefs.observe(PrefKeys.FILES_CN,     "").first(),
            "ad"      to prefs.observe(PrefKeys.FILES_AD,     "").first(),
        )
        val loraRowsJson = prefs.observe(PrefKeys.LORA_ROWS_JSON, "").first()
        val presetsJson  = prefs.observe(PrefKeys.PRESETS_JSON,   "").first()
        val histJson     = prefs.observe(PrefKeys.PROMPT_HIST,    "").first()
        val jsonListJson = prefs.observe(PrefKeys.JSON_LIST,      "").first()
        val selJson      = prefs.observe(PrefKeys.SEL_JSON,       "").first()

        api = ComfyApi(serverUrl, apiKey)
        ws  = WsManager(api.getOkHttp())

        _state.update { s -> s.copy(
            serverUrl        = serverUrl,
            wfPath           = wfPath,
            pipeline         = Pipeline.entries.find { it.id == pipelineId } ?: Pipeline.TXT2IMG,
            wfMode           = WfMode.valueOf(wfModeStr.uppercase().ifBlank { "AUTO" }),
            theme            = AppTheme.valueOf(themeStr.uppercase().ifBlank { "DARK" }),
            soundEnabled     = sound,
            selCk            = selCk,
            selVae           = selVae,
            selTe            = selTe,
            selGguf          = selGguf,
            sampler          = sampler,
            scheduler        = scheduler,
            steps            = steps,
            cfg              = cfg,
            denoise          = denoise,
            width            = w,
            height           = h,
            batch            = batch,
            seed             = seed,
            posPrompt        = pos,
            negPrompt        = neg,
            fluxShift        = fluxShift,
            inpaintBrushSize = brushSize,
            apiKey           = apiKey,
            onboardingDone   = onboardingDone,
            serverProfiles   = if (profilesJson.isBlank()) emptyList() else
                               gson.fromJson(profilesJson, object : TypeToken<List<ServerProfile>>() {}.type) ?: emptyList(),
            activeProfileId  = activeProfileId,
            checkpoints      = parseList(filesJson["ck"]!!),
            vaes             = parseList(filesJson["vae"]!!),
            clips            = parseList(filesJson["clip"]!!),
            unets            = parseList(filesJson["unet"]!!),
            loras            = parseList(filesJson["lora"]!!),
            upscaleModels    = parseList(filesJson["upscale"]!!),
            controlnets      = parseList(filesJson["cn"]!!),
            animatediffModels= parseList(filesJson["ad"]!!),
            loraRows         = if (loraRowsJson.isBlank()) emptyList() else
                               gson.fromJson(loraRowsJson, object : TypeToken<List<LoraRow>>() {}.type) ?: emptyList(),
            presets          = if (presetsJson.isBlank()) emptyList() else
                               gson.fromJson(presetsJson, object : TypeToken<List<Preset>>() {}.type) ?: emptyList(),
            promptHistory    = if (histJson.isBlank()) emptyList() else
                               gson.fromJson(histJson, object : TypeToken<List<String>>() {}.type) ?: emptyList(),
            jsonList         = if (jsonListJson.isBlank()) emptyList() else
                               gson.fromJson(jsonListJson, object : TypeToken<List<String>>() {}.type) ?: emptyList(),
            selJson          = selJson.takeIf { it.isNotBlank() },
        )}

        // Start WebSocket connection
        connectWs()
        ping(silent = true)
    }

    private suspend fun observeGallery() {
        db.galleryDao().observeAll().collect { items ->
            _state.update { it.copy(gallery = items) }
        }
    }

    // ── WebSocket + ping ───────────────────────────────────────────────────────
    private fun connectWs() {
        ws.connect(_state.value.serverUrl)
        viewModelScope.launch {
            ws.events.collect { event ->
                when (event) {
                    is WsEvent.Connected    -> { /* handled by ping */ }
                    is WsEvent.Disconnected -> { /* handled by ping */ }
                    else -> { /* handled in pollWs */ }
                }
            }
        }
    }

    fun ping(silent: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(connecting = true) }
            val ok = api.ping()
            _state.update { it.copy(connected = ok, connecting = false) }
            if (!silent) toast(if (ok) "✓ Connected to ${_state.value.serverUrl}" else "✗ Cannot reach server")
            if (!ok && !silent) showError("Cannot reach ${_state.value.serverUrl} — check URL and that ComfyUI is running with --listen 0.0.0.0")
            if (ok) {
                dismissError()
                if (!ws.isConnected) ws.connect(_state.value.serverUrl)
            }
        }
    }

    // ── Model fetching ─────────────────────────────────────────────────────────
    fun fetchModels(type: String) {
        viewModelScope.launch {
            val files = api.fetchModels(type)
            if (files.isEmpty()) { toast("✗ No $type found or not connected"); return@launch }
            updateFileList(type, files)
            toast("✓ ${files.size} $type loaded")
        }
    }

    /** Suspend version — use from UI coroutines so a loading spinner can wrap it correctly. */
    suspend fun fetchModelsSync(type: String) {
        val files = api.fetchModels(type)
        if (files.isEmpty()) { toast("✗ No $type found or not connected"); return }
        updateFileList(type, files)
        toast("✓ ${files.size} $type loaded")
    }

    fun fetchAll() {
        viewModelScope.launch {
            val coreTypes = listOf("checkpoints", "loras", "vae", "clip", "unet")
            val optTypes  = listOf("upscale_models", "controlnet", "animatediff_models")
            coreTypes.forEach { t ->
                val files = api.fetchModels(t)
                if (files.isNotEmpty()) updateFileList(t, files)
            }
            optTypes.forEach { t ->
                try { val files = api.fetchModels(t); if (files.isNotEmpty()) updateFileList(t, files) }
                catch (_: Exception) {}
            }
            toast("✓ All model lists refreshed")
        }
    }

    private suspend fun updateFileList(type: String, files: List<String>) {
        val key = when (type) {
            "checkpoints"        -> PrefKeys.FILES_CK
            "vae"                -> PrefKeys.FILES_VAE
            "clip"               -> PrefKeys.FILES_CLIP
            "unet"               -> PrefKeys.FILES_UNET
            "loras"              -> PrefKeys.FILES_LORA
            "upscale_models"     -> PrefKeys.FILES_UPSCALE
            "controlnet"         -> PrefKeys.FILES_CN
            "animatediff_models" -> PrefKeys.FILES_AD
            else                 -> null
        }
        prefs.set(key ?: return, gson.toJson(files))
        _state.update { s -> when (type) {
            "checkpoints"        -> s.copy(checkpoints       = files)
            "vae"                -> s.copy(vaes              = files)
            "clip"               -> s.copy(clips             = files)
            "unet"               -> s.copy(unets             = files)
            "loras"              -> s.copy(loras             = files)
            "upscale_models"     -> s.copy(upscaleModels     = files)
            "controlnet"         -> s.copy(controlnets       = files)
            "animatediff_models" -> s.copy(animatediffModels = files)
            else                 -> s
        }}
    }

    // ── State setters ──────────────────────────────────────────────────────────
    fun setPipeline(p: Pipeline) {
        _state.update { it.copy(pipeline = p) }
        viewModelScope.launch { prefs.set(PrefKeys.PIPELINE, p.id) }
    }

    fun setWfMode(m: WfMode) {
        _state.update { it.copy(wfMode = m) }
        viewModelScope.launch { prefs.set(PrefKeys.WF_MODE, m.name) }
    }

    fun setTheme(t: AppTheme) {
        _state.update { it.copy(theme = t) }
        viewModelScope.launch { prefs.set(PrefKeys.THEME, t.name) }
    }

    fun setSoundEnabled(b: Boolean) {
        _state.update { it.copy(soundEnabled = b) }
        viewModelScope.launch { prefs.set(PrefKeys.SOUND_ENABLED, b) }
    }

    fun setServerUrl(url: String) {
        _state.update { it.copy(serverUrl = url) }
        api.updateBase(url)
        viewModelScope.launch { prefs.set(PrefKeys.SERVER_URL, url) }
    }

    fun setApiKey(key: String) {
        _state.update { it.copy(apiKey = key) }
        api.updateApiKey(key)
        viewModelScope.launch { prefs.set(PrefKeys.API_KEY, key) }
    }

    fun completeOnboarding() {
        _state.update { it.copy(onboardingDone = true) }
        viewModelScope.launch { prefs.set(PrefKeys.ONBOARDING_DONE, true) }
    }

    fun resetOnboarding() {
        _state.update { it.copy(onboardingDone = false, onboardingStep = 0) }
        viewModelScope.launch { prefs.set(PrefKeys.ONBOARDING_DONE, false) }
    }

    fun setOnboardingStep(step: Int) { _state.update { it.copy(onboardingStep = step) } }

    fun showError(msg: String) { _state.update { it.copy(errorBanner = msg, errorBannerVisible = true) } }
    fun dismissError()         { _state.update { it.copy(errorBannerVisible = false) } }

    // ── Server profiles ────────────────────────────────────────────────────────
    fun saveServerProfile(name: String, url: String, apiKey: String) {
        val existing = _state.value.serverProfiles
        val profile = ServerProfile(name = name, url = url, apiKey = apiKey)
        val updated = (existing + profile)
        _state.update { it.copy(serverProfiles = updated) }
        viewModelScope.launch { prefs.set(PrefKeys.SERVER_PROFILES, gson.toJson(updated)) }
        toast("Profile \"$name\" saved")
    }

    fun deleteServerProfile(id: Long) {
        val updated = _state.value.serverProfiles.filter { it.id != id }
        _state.update { it.copy(serverProfiles = updated) }
        viewModelScope.launch { prefs.set(PrefKeys.SERVER_PROFILES, gson.toJson(updated)) }
    }

    fun activateServerProfile(profile: ServerProfile) {
        setServerUrl(profile.url)
        setApiKey(profile.apiKey)
        _state.update { it.copy(activeProfileId = profile.id) }
        viewModelScope.launch {
            prefs.set(PrefKeys.ACTIVE_PROFILE, profile.id)
        }
        ping()
        toast("Switched to \"${profile.name}\"")
    }

    fun setWfPath(p: String) {
        _state.update { it.copy(wfPath = p) }
        viewModelScope.launch { prefs.set(PrefKeys.WF_PATH, p) }
    }

    fun setModel(ck: String)    { _state.update { it.copy(selCk   = ck)   }; viewModelScope.launch { prefs.set(PrefKeys.SEL_CK,   ck) } }
    fun setVae(v: String)       { _state.update { it.copy(selVae  = v)    }; viewModelScope.launch { prefs.set(PrefKeys.SEL_VAE,  v) } }
    fun setTe(t: String)        { _state.update { it.copy(selTe   = t)    }; viewModelScope.launch { prefs.set(PrefKeys.SEL_TE,   t) } }
    fun setGguf(g: String)      { _state.update { it.copy(selGguf = g)    }; viewModelScope.launch { prefs.set(PrefKeys.SEL_GGUF, g) } }
    fun setSampler(s: String)   { _state.update { it.copy(sampler    = s) }; viewModelScope.launch { prefs.set(PrefKeys.SAMPLER,    s) } }
    fun setScheduler(s: String) { _state.update { it.copy(scheduler  = s) }; viewModelScope.launch { prefs.set(PrefKeys.SCHEDULER,  s) } }
    fun setSteps(n: Int)        { _state.update { it.copy(steps      = n) }; viewModelScope.launch { prefs.set(PrefKeys.STEPS,      n) } }
    fun setCfg(f: Float)        { _state.update { it.copy(cfg        = f) }; viewModelScope.launch { prefs.set(PrefKeys.CFG,        f) } }
    fun setDenoise(f: Float)    { _state.update { it.copy(denoise    = f) }; viewModelScope.launch { prefs.set(PrefKeys.DENOISE,    f) } }
    fun setWidth(w: Int)        { _state.update { it.copy(width      = w) }; viewModelScope.launch { prefs.set(PrefKeys.WIDTH,      w) } }
    fun setHeight(h: Int)       { _state.update { it.copy(height     = h) }; viewModelScope.launch { prefs.set(PrefKeys.HEIGHT,     h) } }
    fun setBatch(b: Int)        { _state.update { it.copy(batch      = b) }; viewModelScope.launch { prefs.set(PrefKeys.BATCH,      b) } }
    fun setSeed(s: Long)        { _state.update { it.copy(seed       = s) }; viewModelScope.launch { prefs.set(PrefKeys.SEED,       s) } }

    fun setPosPrompt(t: String) { _state.update { it.copy(posPrompt = t) }; viewModelScope.launch { prefs.set(PrefKeys.POS_PROMPT, t) } }
    fun setNegPrompt(t: String) { _state.update { it.copy(negPrompt = t) }; viewModelScope.launch { prefs.set(PrefKeys.NEG_PROMPT, t) } }

    fun setUpload(uri: Uri?, bytes: ByteArray?, name: String) { _state.update { it.copy(uploadUri = uri, uploadBytes = bytes, uploadName = name) } }
    fun clearUpload() { _state.update { it.copy(uploadUri = null, uploadBytes = null, uploadName = "input.png", inpaintActive = false) } }
    fun toggleInpaint() { _state.update { it.copy(inpaintActive = !it.inpaintActive) } }

    fun addLoraRow(row: LoraRow) {
        val rows = _state.value.loraRows + row
        _state.update { it.copy(loraRows = rows) }
        viewModelScope.launch { prefs.set(PrefKeys.LORA_ROWS_JSON, gson.toJson(rows)) }
    }
    fun removeLoraRow(idx: Int) {
        val rows = _state.value.loraRows.toMutableList().also { it.removeAt(idx) }
        _state.update { it.copy(loraRows = rows) }
        viewModelScope.launch { prefs.set(PrefKeys.LORA_ROWS_JSON, gson.toJson(rows)) }
    }
    fun updateLoraRow(idx: Int, row: LoraRow) {
        val rows = _state.value.loraRows.toMutableList().also { it[idx] = row }
        _state.update { it.copy(loraRows = rows) }
        viewModelScope.launch { prefs.set(PrefKeys.LORA_ROWS_JSON, gson.toJson(rows)) }
    }

    fun setSelJson(j: String?) { _state.update { it.copy(selJson = j) }; viewModelScope.launch { prefs.set(PrefKeys.SEL_JSON, j ?: "") } }
    fun setLiveWf(raw: String?) { _state.update { it.copy(liveWfRaw = raw, liveWfFetched = raw != null) } }

    // Pipeline-specific setters
    fun setUpscaleModel(v: String)   { _state.update { it.copy(upscaleModel = v) } }
    fun setUpscaleFactor(v: Int)     { _state.update { it.copy(upscaleFactor = v) } }
    fun setUpscaleTileDen(v: Float)  { _state.update { it.copy(upscaleTileDenoise = v) } }
    fun setUpscaleTile(v: Int)       { _state.update { it.copy(upscaleTile = v) } }
    fun setUpscalePad(v: Int)        { _state.update { it.copy(upscalePad = v) } }
    fun setVideoModel(v: String)     { _state.update { it.copy(videoModel = v) } }
    fun setVideoFrames(v: Int)       { _state.update { it.copy(videoFrames = v) } }
    fun setVideoFps(v: Int)          { _state.update { it.copy(videoFps = v) } }
    fun setVideoMotion(v: Int)       { _state.update { it.copy(videoMotion = v) } }
    fun setVideoAug(v: Float)        { _state.update { it.copy(videoAug = v) } }
    fun setCnModel(v: String)        { _state.update { it.copy(cnModel = v) } }
    fun setCnPre(v: String)          { _state.update { it.copy(cnPre = v) } }
    fun setCnStrength(v: Float)      { _state.update { it.copy(cnStrength = v) } }
    fun setCnStart(v: Float)         { _state.update { it.copy(cnStart = v) } }
    fun setCnEnd(v: Float)           { _state.update { it.copy(cnEnd = v) } }
    fun setFluxGuidance(v: Float)    { _state.update { it.copy(fluxGuidance = v) } }
    fun setQwenEditClip(v: String)   { _state.update { it.copy(qwenEditClip = v) } }
    fun setQwenEditLora(v: String)   { _state.update { it.copy(qwenEditLora = v) } }
    fun setQwenEditShift(v: Float)   { _state.update { it.copy(qwenEditShift = v) } }
    fun setQwenEditCfgNorm(v: Float) { _state.update { it.copy(qwenEditCfgNorm = v) } }

    // Flux shift
    fun setFluxShift(v: Float) { _state.update { it.copy(fluxShift = v) }; viewModelScope.launch { prefs.set(PrefKeys.FLUX_SHIFT, v) } }

    // Inpaint canvas
    fun setInpaintMask(bytes: ByteArray?)  { _state.update { it.copy(inpaintMaskBytes = bytes) } }
    fun setInpaintBrushSize(v: Float)      { _state.update { it.copy(inpaintBrushSize = v) }; viewModelScope.launch { prefs.set(PrefKeys.INPAINT_BRUSH, v) } }
    fun setInpaintBrushHardness(v: Float)  { _state.update { it.copy(inpaintBrushHardness = v) } }
    fun clearInpaintMask()                 { _state.update { it.copy(inpaintMaskBytes = null) } }

    /**
     * Auto-generates an inpaint mask covering the person's body but NOT the face.
     *
     * Pipeline (fully on-device, no server needed):
     *   1. ML Kit SelfieSegmentation → per-pixel confidence that a pixel is "person"
     *   2. ML Kit FaceDetection      → bounding boxes of detected faces
     *   3. Build mask bitmap:
     *        - White where person confidence > 0.5f
     *        - Black (erased) over expanded face bounding boxes (forehead + neck included)
     *   4. Export PNG bytes → setInpaintMask()
     *
     * The result is loaded back into InpaintCanvas as an externalMaskBytes so the user
     * can see and refine it with the brush before generating.
     */
    fun autoMaskBody(context: android.content.Context) {
        val uploadBytes = _state.value.uploadBytes ?: run { toast("Upload an image first"); return }
        _state.update { it.copy(autoMaskLoading = true) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val bmp = android.graphics.BitmapFactory.decodeByteArray(uploadBytes, 0, uploadBytes.size)
                    ?: throw Exception("Cannot decode uploaded image")

                val inputImage = com.google.mlkit.vision.common.InputImage.fromBitmap(bmp, 0)

                // ── 1. Selfie segmentation ─────────────────────────────────
                val segmenterOptions = com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions.Builder()
                    .setDetectorMode(com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                    .enableRawSizeMask()
                    .build()
                val segmenter = com.google.mlkit.vision.segmentation.Segmentation.getClient(segmenterOptions)
                val segResult = kotlinx.coroutines.suspendCancellableCoroutine<com.google.mlkit.vision.segmentation.SegmentationMask> { cont ->
                    segmenter.process(inputImage)
                        .addOnSuccessListener { cont.resume(it, null) }
                        .addOnFailureListener { cont.cancel(it) }
                }

                // ── 2. Face detection ──────────────────────────────────────
                val faceOpts = com.google.mlkit.vision.face.FaceDetectorOptions.Builder()
                    .setPerformanceMode(com.google.mlkit.vision.face.FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setLandmarkMode(com.google.mlkit.vision.face.FaceDetectorOptions.LANDMARK_MODE_NONE)
                    .setClassificationMode(com.google.mlkit.vision.face.FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
                    .build()
                val faceDetector = com.google.mlkit.vision.face.FaceDetection.getClient(faceOpts)
                val faces = kotlinx.coroutines.suspendCancellableCoroutine<List<com.google.mlkit.vision.face.Face>> { cont ->
                    faceDetector.process(inputImage)
                        .addOnSuccessListener { cont.resume(it, null) }
                        .addOnFailureListener { cont.cancel(it) }
                }

                // ── 3. Build mask bitmap ───────────────────────────────────
                val w = bmp.width
                val h = bmp.height
                val maskBmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                val maskCanvas = android.graphics.Canvas(maskBmp)

                // Draw person mask — scale confidence mask to image size if needed
                val confidenceMask = segResult.buffer
                confidenceMask.rewind()
                val maskW = segResult.width
                val maskH = segResult.height
                val personPixels = IntArray(maskW * maskH)
                for (i in 0 until maskW * maskH) {
                    val conf = confidenceMask.float
                    personPixels[i] = if (conf > 0.5f) android.graphics.Color.argb(220, 255, 255, 255) else 0
                }
                val personBmp = android.graphics.Bitmap.createBitmap(maskW, maskH, android.graphics.Bitmap.Config.ARGB_8888)
                personBmp.setPixels(personPixels, 0, maskW, 0, 0, maskW, maskH)
                // Scale mask to match original image dimensions
                maskCanvas.drawBitmap(
                    personBmp,
                    null,
                    android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat()),
                    null,
                )
                personBmp.recycle()

                // Erase face regions (with generous expansion to cover forehead/chin/neck)
                val erasePaint = android.graphics.Paint().apply {
                    xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                }
                for (face in faces) {
                    val box = face.boundingBox
                    val expandW  = box.width()  * 0.18f
                    val expandUp = box.height() * 0.45f  // forehead
                    val expandDn = box.height() * 0.30f  // chin / neck top
                    maskCanvas.drawRoundRect(
                        android.graphics.RectF(
                            (box.left  - expandW ).coerceAtLeast(0f),
                            (box.top   - expandUp).coerceAtLeast(0f),
                            (box.right + expandW ).coerceAtMost(w.toFloat()),
                            (box.bottom + expandDn).coerceAtMost(h.toFloat()),
                        ),
                        24f, 24f, erasePaint,
                    )
                }

                // ── 4. Export ──────────────────────────────────────────────
                val baos = java.io.ByteArrayOutputStream()
                maskBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
                val maskBytes = baos.toByteArray()
                maskBmp.recycle()
                segmenter.close()
                faceDetector.close()

                val faceCount = faces.size
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    _state.update { it.copy(autoMaskLoading = false, inpaintMaskBytes = maskBytes) }
                    toast("✓ Body mask ready${if (faceCount > 0) " — $faceCount face${if (faceCount > 1) "s" else ""} excluded" else " (no face detected)"}")
                }
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    _state.update { it.copy(autoMaskLoading = false) }
                    showError("Auto-mask failed: ${e.message}")
                }
            }
        }
    }

    // Remote workflow browser
    fun fetchRemoteWorkflows() {
        viewModelScope.launch {
            _state.update { it.copy(remoteWorkflowsLoading = true) }
            try {
                val s = _state.value
                val workflows = api.browseWorkflows(s.wfPath)
                _state.update { it.copy(remoteWorkflows = workflows, remoteWorkflowsLoading = false) }
                if (workflows.isEmpty()) toast("No .json workflows found in '${s.wfPath}' — check your wf path in Settings")
                else toast("✓ Found ${workflows.size} workflows")
            } catch (e: Exception) {
                _state.update { it.copy(remoteWorkflowsLoading = false) }
                val msg = e.message ?: "Unknown error"
                toast("✗ $msg")
                showError(msg)
            }
        }
    }

    fun setRemoteWorkflowFilter(q: String) { _state.update { it.copy(remoteWorkflowFilter = q) } }

    fun loadRemoteWorkflow(wf: com.comfyui.studio.data.model.RemoteWorkflow) {
        // Add to JSON list and select it
        val list = (_state.value.jsonList + wf.filename).distinct()
        _state.update { it.copy(jsonList = list, selJson = wf.filename, wfMode = WfMode.JSON) }
        viewModelScope.launch {
            prefs.set(PrefKeys.JSON_LIST, gson.toJson(list))
            prefs.set(PrefKeys.SEL_JSON, wf.filename)
            prefs.set(PrefKeys.WF_MODE, WfMode.JSON.name)
        }
        toast("✓ '${wf.filename}' loaded — switched to JSON mode")
    }

    // Local generation queue
    fun addToQueue(label: String) {
        val s = _state.value
        val item = com.comfyui.studio.data.model.QueuedPrompt(
            label = label.ifBlank { "#${s.genQueue.size + 1}" },
            posPrompt = s.posPrompt, negPrompt = s.negPrompt,
            pipeline = s.pipeline.id, model = s.selCk,
            seed = s.seed, width = s.width, height = s.height,
        )
        _state.update { it.copy(genQueue = it.genQueue + item) }
        toast("Added '${item.label}' to queue (${_state.value.genQueue.size} total)")
    }

    fun removeFromQueue(id: Long) {
        _state.update { it.copy(genQueue = it.genQueue.filter { q -> q.id != id }) }
    }

    fun clearQueue() { _state.update { it.copy(genQueue = emptyList()) } }

    // ── Prompt enhancer ────────────────────────────────────────────────────────
    fun enhancePrompt() {
        val s = _state.value
        if (s.posPrompt.isBlank() || s.promptEnhancerLoading) return
        _state.update { it.copy(promptEnhancerLoading = true) }
        viewModelScope.launch {
            try {
                val enhanced = localEnhancePrompt(s.posPrompt, s.pipeline)
                setPosPrompt(enhanced)
                toast("✨ Prompt enhanced!")
            } catch (e: Exception) {
                toast("✗ Enhance failed: ${e.message}")
            } finally {
                _state.update { it.copy(promptEnhancerLoading = false) }
            }
        }
    }

    /** Rule-based prompt enhancer that appends quality boosters based on pipeline context */
    private fun localEnhancePrompt(prompt: String, pipeline: Pipeline): String {
        val base = prompt.trimEnd().trimEnd(',')
        val qualityTags = when (pipeline) {
            Pipeline.FLUX, Pipeline.SDXL ->
                "masterpiece, best quality, highly detailed, sharp focus, professional photography"
            Pipeline.VIDEO, Pipeline.ANIMATEDIFF ->
                "smooth motion, cinematic, high quality frames, consistent lighting"
            Pipeline.SD3, Pipeline.LUMINA2 ->
                "ultra detailed, photorealistic, 8k resolution, professional"
            Pipeline.QWENEDIT, Pipeline.QWENT2I ->
                "high quality, detailed, precise editing"
            else ->
                "masterpiece, best quality, highly detailed, 8k uhd, sharp focus"
        }
        // Don't add if most quality words are already there
        val alreadyEnhanced = listOf("masterpiece", "best quality", "highly detailed", "8k", "photorealistic")
            .count { it in prompt.lowercase() } >= 2
        return if (alreadyEnhanced) base else "$base, $qualityTags"
    }

    /** Called after each successful generation — marks first PENDING item as next and runs it */
    private fun advanceQueue() {
        val queue = _state.value.genQueue
        // Mark the RUNNING item as DONE
        val updated = queue.map { if (it.status == QueueStatus.RUNNING) it.copy(status = QueueStatus.DONE) else it }
        _state.update { it.copy(genQueue = updated) }
        // Find next PENDING
        val next = updated.firstOrNull { it.status == QueueStatus.PENDING } ?: return
        viewModelScope.launch {
            delay(600) // brief pause between queue items
            runQueueItem(next)
        }
    }

    private fun runQueueItem(item: com.comfyui.studio.data.model.QueuedPrompt) {
        // Update status to RUNNING and load its settings into state
        _state.update { s ->
            s.copy(
                posPrompt = item.posPrompt,
                negPrompt = item.negPrompt,
                pipeline  = Pipeline.entries.find { it.id == item.pipeline } ?: s.pipeline,
                selCk     = item.model,
                seed      = item.seed,
                width     = item.width,
                height    = item.height,
                genQueue  = s.genQueue.map { q -> if (q.id == item.id) q.copy(status = QueueStatus.RUNNING) else q },
            )
        }
        generate()
    }

    /** Runs all queued PENDING items sequentially starting from the first */
    fun runQueue() {
        val first = _state.value.genQueue.firstOrNull { it.status == QueueStatus.PENDING }
            ?: run { toast("No pending items in queue"); return }
        runQueueItem(first)
    }

    // ── GENERATE ──────────────────────────────────────────────────────────────
    fun generate() {
        if (_state.value.busy) return
        val s = _state.value
        if (!s.connected) { toast("Not connected — check Settings"); return }
        if (s.posPrompt.isBlank()) { toast("Enter a prompt first"); return }

        genStartTime = System.currentTimeMillis()
        _state.update { it.copy(busy = true, progress = GenProgress(true, "Building workflow…", 5)) }
        addToHistory(s.posPrompt)

        viewModelScope.launch {
            try {
                val wf: Map<String, Any> = when (s.wfMode) {
                    WfMode.AUTO -> buildAutoWf(s)
                    WfMode.JSON -> buildJsonWf(s)
                    WfMode.LIVE -> buildLiveWf(s)
                }

                // Subscribe to the WS event stream BEFORE queuing so we never miss
                // events that fire between queuePrompt() returning and pollWs() collecting.
                // Combined with replay=128 on the SharedFlow this gives complete coverage.
                val wsChannel = if (ws.isConnected) {
                    kotlinx.coroutines.channels.Channel<WsEvent>(capacity = 256).also { ch ->
                        viewModelScope.launch { ws.events.collect { ch.trySend(it) } }
                    }
                } else null

                progress("Queueing…", 18)
                val promptId = api.queuePrompt(wf)
                    ?: throw Exception("Queue failed — check ComfyUI console")

                progress("In queue…", 22)
                if (wsChannel != null) pollWs(promptId, wsChannel) else pollHttp(promptId)

            } catch (e: Exception) {
                val msg = e.message ?: "Unknown error"
                toast("✗ $msg")
                showError(msg)
                finishGen()
            }
        }
    }

    private suspend fun buildAutoWf(s: AppState): Map<String, Any> {
        // Determine the right CLIPLoader "type" string based on the active pipeline
        val teTypeName = when (s.pipeline) {
            Pipeline.FLUX                        -> "flux"
            Pipeline.SDXL                        -> "stable_diffusion_xl"
            Pipeline.SD3                         -> "sd3"
            Pipeline.LUMINA2, Pipeline.ZTURBO    -> "llama"
            Pipeline.QWENEDIT, Pipeline.QWENT2I  -> "sd3"
            else                                 -> "stable_diffusion"
        }
        val p = BaseParams(
            pos = s.posPrompt, neg = s.negPrompt.ifBlank { "ugly, blurry, watermark, low quality, worst quality" },
            ck = s.selCk, vae = s.selVae, te = s.selTe, gguf = s.selGguf,
            sampler = s.sampler, scheduler = s.scheduler,
            steps = s.steps, cfg = s.cfg, denoise = s.denoise,
            w = s.width, h = s.height, batch = s.batch, seed = s.seed,
            loras = s.loraRows, teType = teTypeName,
        )

        // Upload image if present
        val uploadedFilename: String? = if (s.uploadBytes != null) {
            progress("Uploading input image…", 10)
            api.uploadImage(s.uploadBytes, s.uploadName)
                ?: throw Exception("Image upload failed — check server connection")
        } else null

        // Upload inpaint mask if present
        val uploadedMask: String? = if (s.inpaintMaskBytes != null && uploadedFilename != null) {
            progress("Uploading inpaint mask…", 12)
            api.uploadImage(s.inpaintMaskBytes, "mask_${s.uploadName}")
        } else null

        return when (s.pipeline) {
            Pipeline.TXT2IMG, Pipeline.IMG2IMG, Pipeline.DEPTH, Pipeline.ANIMATION ->
                buildTxt2ImgWf(p, uploadedFilename)
            Pipeline.INPAINT -> {
                if (uploadedFilename == null) throw Exception("Inpaint requires an input image")
                buildTxt2ImgWf(p, uploadedFilename, uploadedMask)
            }
            Pipeline.UPSCALE -> {
                if (uploadedFilename == null) throw Exception("Upscale requires an input image")
                buildUpscaleWf(p, uploadedFilename, s.upscaleModel, s.upscaleFactor, s.upscaleTileDenoise, s.upscaleTile, s.upscalePad)
            }
            Pipeline.VIDEO -> {
                if (uploadedFilename == null) throw Exception("Video requires an input image as first frame")
                buildVideoWf(p, uploadedFilename, s.videoModel, s.videoFrames, s.videoFps, s.videoMotion, s.videoAug)
            }
            Pipeline.BGREMOVE -> {
                if (uploadedFilename == null) throw Exception("BG Remove requires an input image")
                buildBgRemoveWf(uploadedFilename)
            }
            Pipeline.SDXL -> buildSdxlWf(p, s.sdxlBaseSteps, s.sdxlRefinerSteps, 6f, 2.5f, s.sdxlRefiner)
            Pipeline.SD3  -> buildSd3Wf(p, s.sd3Variant, s.sd3Shift, s.selTe.ifBlank { "default" }, "none")
            Pipeline.FLUX -> buildFluxWf(p, s.fluxGuidance, s.fluxShift, s.selTe.ifBlank { "default" }, "default")
            Pipeline.LUMINA2 -> buildLumina2Wf(p, s.lumina2Clip, s.selGguf)
            Pipeline.ZTURBO  -> buildLumina2Wf(p, s.lumina2Clip, s.selGguf) // similar structure
            Pipeline.QWENEDIT -> {
                if (uploadedFilename == null) throw Exception("Qwen Edit requires an input image")
                buildQwenEditWf(p, uploadedFilename, s.qwenEditClip, s.qwenEditLora, s.qwenEditShift, s.qwenEditCfgNorm)
            }
            Pipeline.QWENT2I -> buildQwenT2iWf(p, s.qwenT2iClip, s.qwenT2iLora, "none")
            Pipeline.ANIMATEDIFF -> buildAnimateDiffWf(p, s.animatediffModels.firstOrNull() ?: "", s.animFrames, s.animFps, uploadedFilename)
            // No else needed — all Pipeline entries are now covered
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun buildJsonWf(s: AppState): Map<String, Any> {
        val jsonName = s.selJson ?: throw Exception("No JSON selected — tap a file in JSON mode")
        val wf = api.fetchLiveWorkflow(s.wfPath, jsonName)
            ?: throw Exception("Cannot load \"$jsonName\" — put API-format JSON in your ComfyUI output/ folder")
        val mutable = sanitizeNumbers(deepCopy(wf)) as MutableMap<String, Any>
        injectParams(mutable, s.posPrompt, s.negPrompt, s.seed, s.width, s.height, s.jiPos.takeIf { it.isNotBlank() }, s.jiNeg.takeIf { it.isNotBlank() }, s.jiKs.takeIf { it.isNotBlank() }, s.jiLat.takeIf { it.isNotBlank() })
        return mutable
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildLiveWf(s: AppState): Map<String, Any> {
        val raw = s.liveWfRaw ?: throw Exception("No live workflow — tap ↻ Fetch first")
        val gson = Gson()
        val wf = gson.fromJson(raw, object : com.google.gson.reflect.TypeToken<MutableMap<String, Any>>() {}.type) as MutableMap<String, Any>
        val sanitized = sanitizeNumbers(wf) as MutableMap<String, Any>
        injectParams(sanitized, s.posPrompt, s.negPrompt, s.seed, s.width, s.height, s.liPos.takeIf { it.isNotBlank() }, s.liNeg.takeIf { it.isNotBlank() }, s.liKs.takeIf { it.isNotBlank() }, null)
        return sanitized
    }

    // ── WebSocket polling ──────────────────────────────────────────────────────
    /**
     * Poll progress via WebSocket using a Channel that was opened BEFORE queuePrompt()
     * to guarantee no events are missed even on fast/cached models.
     *
     * Progress formula: 20-85% maps across all sampler steps.
     * Node names are shown so the user can see which node is running.
     */
    private suspend fun pollWs(pid: String, ch: kotlinx.coroutines.channels.Channel<WsEvent>) {
        val deadline = System.currentTimeMillis() + 7 * 60 * 1000L
        // Track total steps across ALL sampler nodes (multi-pass pipelines like SDXL)
        var totalStepsDone = 0
        var lastMax = 0
        var currentNodeLabel = ""
        var seenStart = false   // guards against stale replayed events from a previous job
        try {
            for (event in ch) {
                if (System.currentTimeMillis() > deadline) throw Exception("Timeout (7+ minutes)")
                when (event) {
                    is WsEvent.Status -> if (event.queueRemaining > 0)
                        progress("Queue: ${event.queueRemaining} job${if (event.queueRemaining > 1) "s" else ""} ahead…", 15)
                    is WsEvent.ExecutionStart -> if (event.promptId == pid) {
                        totalStepsDone = 0; lastMax = 0; currentNodeLabel = ""
                        seenStart = true
                        progress("Starting…", 20)
                    }
                    is WsEvent.Progress -> {
                        // Older ComfyUI omits prompt_id from progress — accept blank OR matching.
                        // Also skip the seenStart guard when promptId explicitly matches (missed ExecutionStart).
                        val pidMatch = event.promptId.isBlank() || event.promptId == pid
                        val exactPid = event.promptId == pid
                        if (pidMatch && (seenStart || exactPid)) {
                            // Detect new node (step restarted from 1)
                            if (event.value == 1 && lastMax > 0) totalStepsDone += lastMax
                            lastMax = event.max
                            val stepInNode = event.value
                            val nid = event.node.take(12)
                            if (nid != currentNodeLabel) currentNodeLabel = nid
                            val pct = if (event.max > 0) 20 + (stepInNode * 65 / event.max) else 50
                            val msg = "Step $stepInNode/${event.max}" + if (currentNodeLabel.isNotBlank()) "  [$currentNodeLabel]" else ""
                            _state.update { it.copy(progress = GenProgress(true, msg, pct, currentNodeLabel)) }
                        }
                    }
                    is WsEvent.ExecutionCached -> if (event.promptId == pid) progress("Using cached result…", 80)
                    is WsEvent.ExecutionError  -> if (event.promptId == pid) throw Exception(event.message)
                    is WsEvent.Executing -> if ((event.promptId.isBlank() || event.promptId == pid) && event.node == null) {
                        progress("Saving…", 92)
                        delay(300)
                        val history = api.getHistory(pid) ?: throw Exception("No history found")
                        grabImages(history[pid]?.asJsonObject, System.currentTimeMillis())
                        ch.cancel()
                        return
                    }
                    else -> {}
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e.message != "done") throw e
        }
    }

    private suspend fun pollHttp(pid: String) {
        var att = 0
        while (true) {
            delay(1100); att++
            if (att > 400) throw Exception("Timeout (7+ minutes)")
            val queue = api.getQueue()
            if (queue != null) {
                val pending = queue["queue_pending"]?.asJsonArray
                val pos = pending?.indexOfFirst { it.asJsonArray?.get(1)?.asString == pid }
                if (pos != null && pos >= 0) { progress("Queue position ${pos + 1}…", 22); continue }
            }
            val history = api.getHistory(pid) ?: continue
            val item = history[pid]?.asJsonObject ?: continue
            val status = item["status"]?.asJsonObject
            if (status?.get("status_str")?.asString == "error") throw Exception("ComfyUI execution error")
            if (status?.get("completed")?.asBoolean == true) {
                progress("Saving…", 92)
                grabImages(item, System.currentTimeMillis())
                return
            }
        }
    }

    private var genStartTime = 0L  // set when generation kicks off

    private suspend fun grabImages(histItem: com.google.gson.JsonObject?, finishTime: Long) {
        histItem ?: throw Exception("No history data — ComfyUI may have restarted")
        val s = _state.value
        var n = 0
        val outputs = histItem["outputs"]?.asJsonObject
            ?: throw Exception("History item has no outputs — check ComfyUI logs")
        if (outputs.entrySet().isEmpty()) throw Exception("ComfyUI returned empty outputs")

        for ((_, nodeOut) in outputs.entrySet()) {
            val images = nodeOut?.asJsonObject?.get("images")?.asJsonArray ?: continue
            for (imgEl in images) {
                val img   = imgEl?.asJsonObject ?: continue
                val fname = img["filename"]?.asString ?: continue
                val sub   = img["subfolder"]?.asString ?: ""
                val type  = img["type"]?.asString ?: "output"
                if (type == "temp") continue  // skip preview/temp images
                val url   = api.buildImageUrl(fname, sub, type)
                val genSec = if (genStartTime > 0) ((finishTime - genStartTime) / 1000).toInt() else 0
                val item  = GalleryItem(
                    filename  = fname, subfolder = sub, url = url,
                    prompt    = s.posPrompt, negPrompt = s.negPrompt,
                    model     = s.selCk, pipeline = s.pipeline.id,
                    steps     = s.steps, cfg = s.cfg, sampler = s.sampler,
                    seed      = s.seed, width = s.width, height = s.height,
                    genTimeSec = genSec,
                )
                db.galleryDao().insert(item)
                _state.update { it.copy(feed = listOf(
                    FeedItem(url = url, prompt = s.posPrompt, pipeline = s.pipeline.id, model = s.selCk)
                ) + it.feed.take(49)) }  // cap feed at 50
                n++
            }
        }
        if (n == 0) throw Exception("No output images found — workflow may have a SaveImage node issue")
        _state.update { it.copy(
            progress = GenProgress(true, "Done — $n image${if (n > 1) "s" else ""} in ${((finishTime - genStartTime) / 1000)}s", 100),
            lastGenImages = _state.value.feed.take(n).map { it.url },
            showGenPreview = true,
        )}
        toast("✓ $n image${if (n > 1) "s" else ""} generated!")
        // Advance queue: mark current as done, auto-start next if any
        advanceQueue()
        delay(1400)
        finishGen()
    }

    private fun finishGen() {
        _state.update { it.copy(busy = false, progress = GenProgress(false)) }
    }

    fun dismissGenPreview() { _state.update { it.copy(showGenPreview = false) } }

    fun interrupt() {
        viewModelScope.launch { api.interrupt(); finishGen() }
    }

    // ── Gallery ────────────────────────────────────────────────────────────────
    fun deleteGalleryItem(item: GalleryItem) {
        viewModelScope.launch { db.galleryDao().delete(item); toast("Deleted") }
    }
    fun deleteSelected() {
        viewModelScope.launch {
            db.galleryDao().deleteByIds(_state.value.galSelected.toList())
            _state.update { it.copy(galSelected = emptySet(), galBatchMode = false) }
        }
    }
    fun clearGallery() {
        viewModelScope.launch { db.galleryDao().deleteAll(); toast("Gallery cleared") }
    }
    fun toggleGalBatch()   { _state.update { it.copy(galBatchMode = !it.galBatchMode, galSelected = emptySet()) } }
    fun toggleGalCmp()     { _state.update { it.copy(galCmpMode = !it.galCmpMode, galCmpSel = emptyList()) } }
    fun toggleGalSelect(id: Long) {
        _state.update { s ->
            val sel = s.galSelected.toMutableSet()
            if (id in sel) sel.remove(id) else sel.add(id)
            s.copy(galSelected = sel)
        }
    }
    fun toggleCmpSelect(id: Long) {
        _state.update { s ->
            val sel = s.galCmpSel.toMutableList()
            if (id in sel) sel.remove(id) else if (sel.size < 2) sel.add(id)
            s.copy(galCmpSel = sel)
        }
    }
    fun setGalSearch(q: String)  { _state.update { it.copy(galSearch = q) } }
    fun setGalFilterModel(m: String) { _state.update { it.copy(galFilterModel = m) } }
    fun setGalFilterDate(d: String)  { _state.update { it.copy(galFilterDate = d) } }

    // ── Save to phone ──────────────────────────────────────────────────────────
    fun saveToPhone(context: Context, item: GalleryItem) {
        viewModelScope.launch {
            try {
                toast("⬇ Downloading…")
                val bytes = api.fetchImageBytes(item.url)
                    ?: throw Exception("Failed to download image from server")
                writeImageToMediaStore(context, bytes, item.filename)
                toast("✓ Saved to Pictures/ComfyStudio")
            } catch (e: Exception) {
                toast("✗ Save failed: ${e.message}")
            }
        }
    }

    fun saveSelectedToPhone(context: Context) {
        val ids = _state.value.galSelected
        if (ids.isEmpty()) return
        val items = _state.value.gallery.filter { it.id in ids }
        viewModelScope.launch {
            var saved = 0
            var failed = 0
            toast("⬇ Saving ${items.size} image${if (items.size > 1) "s" else ""}…")
            items.forEach { item ->
                try {
                    val bytes = api.fetchImageBytes(item.url)
                        ?: throw Exception("Download failed")
                    writeImageToMediaStore(context, bytes, item.filename)
                    saved++
                } catch (_: Exception) {
                    failed++
                }
            }
            toast(buildString {
                if (saved > 0)  append("✓ $saved saved to Pictures/ComfyStudio")
                if (failed > 0) append(if (saved > 0) "  ✗ $failed failed" else "✗ $failed failed")
            })
        }
    }

    private suspend fun writeImageToMediaStore(context: Context, bytes: ByteArray, filename: String) {
        withContext(Dispatchers.IO) {
            val displayName = if ('.' in filename) filename else "$filename.png"
            val mimeType    = when {
                displayName.endsWith(".webp", ignoreCase = true) -> "image/webp"
                displayName.endsWith(".jpg",  ignoreCase = true) ||
                displayName.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
                else -> "image/png"
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE,    mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ComfyStudio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI

            val uri = context.contentResolver.insert(collection, values)
                ?: throw Exception("MediaStore insert failed")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
        }
    }

    // ── Presets ────────────────────────────────────────────────────────────────
    fun savePreset(name: String) {
        val s = _state.value
        val preset = Preset(
            name = name, pipeline = s.pipeline.id, model = s.selCk,
            vae = s.selVae, te = s.selTe, gguf = s.selGguf,
            sampler = s.sampler, scheduler = s.scheduler,
            steps = s.steps, cfg = s.cfg, denoise = s.denoise,
            width = s.width, height = s.height,
            posPrompt = s.posPrompt, negPrompt = s.negPrompt,
            loras = gson.toJson(s.loraRows),
        )
        val presets = listOf(preset) + s.presets
        _state.update { it.copy(presets = presets) }
        viewModelScope.launch { prefs.set(PrefKeys.PRESETS_JSON, gson.toJson(presets)) }
        toast("Preset \"$name\" saved")
    }

    fun loadPreset(preset: Preset) {
        _state.update { s -> s.copy(
            pipeline  = Pipeline.entries.find { it.id == preset.pipeline } ?: s.pipeline,
            selCk     = preset.model, selVae = preset.vae, selTe = preset.te, selGguf = preset.gguf,
            sampler   = preset.sampler, scheduler = preset.scheduler,
            steps     = preset.steps, cfg = preset.cfg, denoise = preset.denoise,
            width     = preset.width, height = preset.height,
            posPrompt = preset.posPrompt, negPrompt = preset.negPrompt,
            loraRows  = try { gson.fromJson(preset.loras, object : TypeToken<List<LoraRow>>() {}.type) } catch (_: Exception) { emptyList() },
        )}
        toast("Preset \"${preset.name}\" loaded")
    }

    fun deletePreset(preset: Preset) {
        val presets = _state.value.presets.filter { it.id != preset.id }
        _state.update { it.copy(presets = presets) }
        viewModelScope.launch { prefs.set(PrefKeys.PRESETS_JSON, gson.toJson(presets)) }
    }

    // ── Prompt history ─────────────────────────────────────────────────────────
    private fun addToHistory(prompt: String) {
        val hist = (listOf(prompt) + _state.value.promptHistory.filter { it != prompt }).take(30)
        _state.update { it.copy(promptHistory = hist) }
        viewModelScope.launch { prefs.set(PrefKeys.PROMPT_HIST, gson.toJson(hist)) }
    }

    fun loadFromHistory(prompt: String) { setPosPrompt(prompt) }

    // ── JSON list ─────────────────────────────────────────────────────────────
    fun setJsonList(list: List<String>) {
        _state.update { it.copy(jsonList = list) }
        viewModelScope.launch { prefs.set(PrefKeys.JSON_LIST, gson.toJson(list)) }
    }

    // ── Live workflow fetch ────────────────────────────────────────────────────
    fun fetchLiveWorkflow() {
        viewModelScope.launch {
            val s = _state.value
            progress("Fetching workflow…", 10)
            try {
                val selJson = s.selJson ?: throw Exception("Select a JSON file first")
                val raw = api.fetchLiveWorkflow(s.wfPath, selJson)?.let { Gson().toJson(it) }
                    ?: throw Exception("Cannot load \"$selJson\"")
                setLiveWf(raw)
                toast("✓ Live workflow loaded")
            } catch (e: Exception) {
                toast("✗ ${e.message}")
            }
            _state.update { it.copy(progress = GenProgress(false)) }
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private fun toast(msg: String) { _toasts.tryEmit(msg) }

    private fun progress(msg: String, pct: Int) {
        _state.update { it.copy(progress = GenProgress(true, msg, pct)) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun deepCopy(obj: Any?): Any? = when (obj) {
        is Map<*, *>  -> obj.entries.associate { (k, v) -> k to deepCopy(v) }
        is List<*>    -> obj.map { deepCopy(it) }
        else          -> obj
    }

    /**
     * Gson deserializes all JSON numbers as Double by default.
     * ComfyUI nodes with integer fields (steps, seed, width, height, batch_size …)
     * will reject values like 20.0 instead of 20.
     * This walk converts any whole-number Double to Long.
     */
    @Suppress("UNCHECKED_CAST")
    private fun sanitizeNumbers(obj: Any?): Any? = when (obj) {
        is Map<*, *> -> obj.entries.associate { (k, v) -> k to sanitizeNumbers(v) }
        is List<*>   -> obj.map { sanitizeNumbers(it) }
        is Double    -> if (!obj.isInfinite() && !obj.isNaN() && obj == kotlin.math.floor(obj)) obj.toLong() else obj
        else         -> obj
    }

    override fun onCleared() {
        ws.disconnect()
        super.onCleared()
    }
}
