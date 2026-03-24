package com.comfyui.studio.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.comfyui.studio.data.model.*
import com.comfyui.studio.ui.components.*
import com.comfyui.studio.ui.theme.*
import com.comfyui.studio.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerateScreen(vm: MainViewModel) {
    val s by vm.state.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // Remote workflow browser sheet
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showWorkflowBrowser by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bytes = try { ctx.contentResolver.openInputStream(uri)?.readBytes() } catch (_: Exception) { null }
                val name  = uri.lastPathSegment?.substringAfterLast("/") ?: "input.png"
                withContext(Dispatchers.Main) {
                    if (bytes == null || bytes.isEmpty()) {
                        vm.showError("Could not read image — try a local file")
                    } else {
                        vm.setUpload(uri, bytes, name)
                    }
                }
            }
        }
    }

    if (showWorkflowBrowser) {
        ModalBottomSheet(
            onDismissRequest = { showWorkflowBrowser = false },
            sheetState = sheetState,
            containerColor = LocalAppColors.current.S1,
            tonalElevation = 0.dp,
        ) {
            RemoteWorkflowBrowserSheet(vm) {
                scope.launch { sheetState.hide() }
                showWorkflowBrowser = false
            }
        }
    }

    // ── Post-generation preview sheet ─────────────────────────────────────────
    if (s.showGenPreview && s.lastGenImages.isNotEmpty()) {
        val previewSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { vm.dismissGenPreview() },
            sheetState = previewSheetState,
            containerColor = LocalAppColors.current.S1,
            tonalElevation = 0.dp,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "✅ Generated ${s.lastGenImages.size} image${if (s.lastGenImages.size > 1) "s" else ""}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = LocalAppColors.current.Br,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    IconButton(onClick = { vm.dismissGenPreview() }) {
                        Icon(Icons.Default.Close, null, tint = LocalAppColors.current.Mu)
                    }
                }
                Spacer(Modifier.height(12.dp))
                s.lastGenImages.forEachIndexed { idx, url ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, LocalAppColors.current.Ac.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = "Generated image ${idx + 1}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 400.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(4.dp))
                // Save all to phone button
                Button(
                    onClick = {
                        val items = s.gallery.filter { it.url in s.lastGenImages }
                        items.forEach { vm.saveToPhone(ctx, it) }
                        vm.dismissGenPreview()
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac),
                ) {
                    Text(
                        "⬇  Save to Gallery",
                        fontWeight = FontWeight.Bold,
                        color = LocalAppColors.current.Br,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { vm.dismissGenPreview() },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LocalAppColors.current.Ln2),
                ) {
                    Text("Close", color = LocalAppColors.current.Di)
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(LocalAppColors.current.Bg)
            .padding(bottom = 100.dp),
    ) {
        // ── Pipeline selector ─────────────────────────────────────────────────
        SectionCard("Pipeline") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Pipeline.entries) { pipe ->
                    PipelineCard(pipe, selected = s.pipeline == pipe) { vm.setPipeline(pipe) }
                }
            }
        }

        // ── Workflow mode ─────────────────────────────────────────────────────
        SectionCard("Workflow Mode") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WfModeCard(WfMode.AUTO, "⚙️", "AUTO",  "Build from settings", s.wfMode == WfMode.AUTO) { vm.setWfMode(WfMode.AUTO) }
                WfModeCard(WfMode.JSON, "📄", "JSON",  "Load saved file",      s.wfMode == WfMode.JSON) { vm.setWfMode(WfMode.JSON) }
                WfModeCard(WfMode.LIVE, "⚡", "LIVE",  "Use open workflow",    s.wfMode == WfMode.LIVE) { vm.setWfMode(WfMode.LIVE) }
            }
        }

        // ── Checkpoint (only in AUTO mode) ────────────────────────────────────
        if (s.wfMode == WfMode.AUTO) {
            // Determine whether GGUF mode is active
            val ggufActive = s.selGguf.isNotBlank() && s.selGguf != "none"

            SectionCard(
                if (ggufActive) "Model Source  ⚡ GGUF mode" else "Model Source",
            ) {
                var loadingCk   by remember { mutableStateOf(false) }
                var loadingVae  by remember { mutableStateOf(false) }
                var loadingTe   by remember { mutableStateOf(false) }
                var loadingGguf by remember { mutableStateOf(false) }

                // ── GGUF / UNET row — always at the top so user can switch modes ──
                DropdownField("GGUF / UNET", s.selGguf,
                    options = listOf("none" to "— None (use Checkpoint below) —") + s.unets.map { it to it },
                    onSelect = vm::setGguf, modifier = Modifier.fillMaxWidth(),
                    fetchButton = true, loading = loadingGguf,
                    onFetch = { scope.launch { loadingGguf = true; vm.fetchModelsSync("unet"); loadingGguf = false } },
                )

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = LocalAppColors.current.Ln, thickness = 0.5.dp)
                Spacer(Modifier.height(10.dp))

                // ── Checkpoint — greyed out when GGUF is active ──────────────────
                val ckAlpha = if (ggufActive) 0.35f else 1f
                Box(Modifier.fillMaxWidth().alpha(ckAlpha)) {
                    DropdownField(
                        if (ggufActive) "Checkpoint (ignored — GGUF active)" else "Checkpoint",
                        s.selCk,
                        options = listOf("" to "— None / GGUF only —") + s.checkpoints.map { it to it },
                        onSelect = vm::setModel,
                        modifier = Modifier.fillMaxWidth(),
                        fetchButton = !ggufActive,
                        loading = loadingCk,
                        onFetch = { scope.launch { loadingCk = true; vm.fetchModelsSync("checkpoints"); loadingCk = false } },
                    )
                }

                Spacer(Modifier.height(10.dp))

                // ── VAE ──────────────────────────────────────────────────────────
                // In GGUF mode VAE is REQUIRED — highlight it
                val vaeLabel = if (ggufActive) "VAE  ★ required for GGUF" else "VAE"
                DropdownField(vaeLabel, s.selVae,
                    options = listOf("default" to if (ggufActive) "⚠ Select a VAE file" else "Baked in") + s.vaes.map { it to it },
                    onSelect = vm::setVae, modifier = Modifier.fillMaxWidth(),
                    fetchButton = true, loading = loadingVae,
                    onFetch = { scope.launch { loadingVae = true; vm.fetchModelsSync("vae"); loadingVae = false } },
                )

                // Warn if GGUF active but no VAE chosen
                if (ggufActive && (s.selVae.isBlank() || s.selVae == "default")) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "⚠  GGUF models have no baked-in VAE — fetch and select a .safetensors VAE above",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = LocalAppColors.current.Ar, fontSize = 10.sp),
                        lineHeight = 14.sp,
                    )
                }

                Spacer(Modifier.height(10.dp))

                // ── Text Encoder (CLIP) ──────────────────────────────────────────
                val teLabel = if (ggufActive) "Text Encoder  ★ required for GGUF" else "Text Encoder (optional)"
                DropdownField(teLabel, s.selTe,
                    options = listOf("default" to if (ggufActive) "⚠ Select a CLIP file" else "— Default (from checkpoint) —") + s.clips.map { it to it },
                    onSelect = vm::setTe, modifier = Modifier.fillMaxWidth(),
                    fetchButton = true, loading = loadingTe,
                    onFetch = { scope.launch { loadingTe = true; vm.fetchModelsSync("clip"); loadingTe = false } },
                )

                // Warn if GGUF active but no TE chosen
                if (ggufActive && (s.selTe.isBlank() || s.selTe == "default" || s.selTe == "none")) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "⚠  GGUF models need a separate CLIP/text encoder — fetch and select one above",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = LocalAppColors.current.Ar, fontSize = 10.sp),
                        lineHeight = 14.sp,
                    )
                }
            }

            // ── LoRA Stack ────────────────────────────────────────────────────
            SectionCard("LoRA Stack", trailing = {
                var loadingLora by remember { mutableStateOf(false) }
                RefreshButton(loadingLora) { loadingLora = true; vm.fetchModels("loras"); loadingLora = false }
            }) {
                s.loraRows.forEachIndexed { idx, lora ->
                    LoraRowItem(lora, s.loras,
                        onUpdate = { vm.updateLoraRow(idx, it) },
                        onRemove = { vm.removeLoraRow(idx) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(
                    onClick = { vm.addLoraRow(LoraRow("none")) },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, LocalAppColors.current.Ln),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalAppColors.current.Di),
                ) { Text("+ Add LoRA", style = MaterialTheme.typography.bodySmall) }
            }

            // ── Sampler ───────────────────────────────────────────────────────
            SectionCard("Sampler") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DropdownField("Sampler", s.sampler,
                        options = SAMPLERS, onSelect = vm::setSampler, modifier = Modifier.weight(1f))
                    DropdownField("Scheduler", s.scheduler,
                        options = SCHEDULERS, onSelect = vm::setScheduler, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                LabeledSlider("Steps", s.steps.toFloat(), { vm.setSteps(it.toInt()) }, 1f..60f, 58, s.steps.toString())
                Spacer(Modifier.height(8.dp))
                LabeledSlider("CFG Scale", s.cfg, vm::setCfg, 1f..20f, valueDisplay = "%.1f".format(s.cfg))
                Spacer(Modifier.height(8.dp))
                LabeledSlider("Denoise", s.denoise, vm::setDenoise, 0f..1f, valueDisplay = "%.2f".format(s.denoise))
            }

            // ── Size ──────────────────────────────────────────────────────────
            SectionCard("Image Size") {
                val sizePresets = listOf(
                    (512 to 512)   to "512²",
                    (768 to 768)   to "768²",
                    (1024 to 1024) to "1024²",
                    (1024 to 576)  to "16:9",
                    (576 to 1024)  to "9:16",
                )
                val isCustom = sizePresets.none { it.first == (s.width to s.height) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sizePresets.forEach { (size, label) ->
                        val on = !isCustom && (s.width to s.height) == size
                        Text(label,
                            Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) LocalAppColors.current.Gac else LocalAppColors.current.S3)
                                .border(1.dp, if (on) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(20.dp))
                                .clickable { vm.setWidth(size.first); vm.setHeight(size.second) }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall.copy(color = if (on) LocalAppColors.current.Ac else LocalAppColors.current.Mu))
                    }
                    Text("Custom",
                        Modifier.clip(RoundedCornerShape(20.dp)).background(if (isCustom) LocalAppColors.current.Gac else LocalAppColors.current.S3)
                            .border(1.dp, if (isCustom) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(20.dp))
                            .clickable { /* handled below */ }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall.copy(color = if (isCustom) LocalAppColors.current.Ac else LocalAppColors.current.Mu))
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Width")
                        Spacer(Modifier.height(5.dp))
                        OutlinedTextField(s.width.toString(), { it.toIntOrNull()?.let(vm::setWidth) },
                            Modifier.fillMaxWidth(), singleLine = true, colors = outlinedTextFieldColors(),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx))
                    }
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Height")
                        Spacer(Modifier.height(5.dp))
                        OutlinedTextField(s.height.toString(), { it.toIntOrNull()?.let(vm::setHeight) },
                            Modifier.fillMaxWidth(), singleLine = true, colors = outlinedTextFieldColors(),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx))
                    }
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Batch")
                        Spacer(Modifier.height(5.dp))
                        DropdownField("", s.batch.toString(),
                            listOf("1" to "1", "2" to "2", "4" to "4"),
                            { vm.setBatch(it.toInt()) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column {
                    FieldLabel("Seed", if (s.seed == -1L) "RANDOM" else "FIXED")
                    Spacer(Modifier.height(5.dp))
                    OutlinedTextField(
                        value = s.seed.toString(),
                        onValueChange = { it.toLongOrNull()?.let(vm::setSeed) },
                        Modifier.fillMaxWidth(), singleLine = true, colors = outlinedTextFieldColors(),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
                        placeholder = { Text("-1 = random", color = LocalAppColors.current.Mu) },
                        trailingIcon = {
                            IconButton(onClick = { vm.setSeed(-1L) }) { Icon(Icons.Default.Shuffle, null, tint = LocalAppColors.current.Di) }
                        }
                    )
                }
            }
        }

        // ── Pipeline-specific panel ───────────────────────────────────────────
        PipelinePanel(s, vm)

        // ── INPAINT requires image — show inline warning if none attached ─────
        if (s.pipeline == Pipeline.INPAINT && s.uploadUri == null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LocalAppColors.current.Ar.copy(alpha = 0.08f))
                    .border(1.dp, LocalAppColors.current.Ar.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Text(
                    "⚠️  Inpaint requires an input image — attach one in the Input Image section below",
                    style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Ar),
                    lineHeight = 18.sp,
                )
            }
        }

        // ── JSON mode panel ───────────────────────────────────────────────────
        if (s.wfMode == WfMode.JSON) JsonModePanel(s, vm, onBrowseServer = { showWorkflowBrowser = true })

        // ── Live mode panel ───────────────────────────────────────────────────
        if (s.wfMode == WfMode.LIVE) LiveModePanel(s, vm)

        // ── Prompts ───────────────────────────────────────────────────────────
        var showHistory by remember { mutableStateOf(false) }
        var showTagLib  by remember { mutableStateOf(false) }
        var tagTarget   by remember { mutableStateOf("pos") } // "pos" or "neg"

        if (showHistory && s.promptHistory.isNotEmpty()) {
            PromptHistorySheet(
                history   = s.promptHistory,
                onPick    = { vm.setPosPrompt(it); showHistory = false },
                onDismiss = { showHistory = false },
            )
        }
        if (showTagLib) {
            TagLibrarySheet(
                onTag     = { tag ->
                    if (tagTarget == "pos")
                        vm.setPosPrompt((s.posPrompt + (if (s.posPrompt.isBlank()) "" else ", ") + tag).trim())
                    else
                        vm.setNegPrompt((s.negPrompt + (if (s.negPrompt.isBlank()) "" else ", ") + tag).trim())
                },
                onDismiss = { showTagLib = false },
            )
        }

        SectionCard("Prompt", trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s.promptHistory.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showHistory = true },
                        modifier = Modifier.height(28.dp),
                        border = BorderStroke(1.dp, LocalAppColors.current.Di),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text("🕐 History", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di, fontSize = 9.sp))
                    }
                }
                OutlinedButton(
                    onClick = { vm.enhancePrompt() },
                    modifier = Modifier.height(28.dp),
                    border = BorderStroke(1.dp, LocalAppColors.current.Av),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    enabled = s.posPrompt.isNotBlank() && !s.promptEnhancerLoading,
                ) {
                    if (s.promptEnhancerLoading) {
                        CircularProgressIndicator(Modifier.size(12.dp), color = LocalAppColors.current.Av, strokeWidth = 1.5.dp)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text("✨ Enhance", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Av, fontSize = 9.sp))
                }
            }
        }) {
            // ── Positive prompt ──────────────────────────────────────────────
            OutlinedTextField(
                value = s.posPrompt,
                onValueChange = vm::setPosPrompt,
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                placeholder = { Text("Describe your image — subject, style, lighting, mood…", color = LocalAppColors.current.Mu) },
                colors = outlinedTextFieldColors(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Br),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { tagTarget = "pos"; showTagLib = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp),
                ) { Text("+ Tags", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ac, fontSize = 9.sp)) }
                if (s.posPrompt.isNotBlank()) {
                    TextButton(
                        onClick = { vm.setPosPrompt("") },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp),
                    ) { Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp)) }
                }
            }
            Spacer(Modifier.height(4.dp))
            // ── Negative prompt ──────────────────────────────────────────────
            OutlinedTextField(
                value = s.negPrompt,
                onValueChange = vm::setNegPrompt,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Negative — blurry, watermark, bad anatomy…", color = LocalAppColors.current.Mu) },
                colors = outlinedTextFieldColors().copy(
                    focusedIndicatorColor = LocalAppColors.current.Ar,
                    unfocusedIndicatorColor = LocalAppColors.current.Ln
                ),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di),
                minLines = 2,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { tagTarget = "neg"; showTagLib = true },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp),
                ) { Text("+ Tags", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ar, fontSize = 9.sp)) }
                if (s.negPrompt.isNotBlank()) {
                    TextButton(
                        onClick = { vm.setNegPrompt("") },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp),
                    ) { Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp)) }
                }
            }
        }

        // ── Input image ───────────────────────────────────────────────────────
        SectionCard("Input Image") {
            if (s.uploadUri != null) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, LocalAppColors.current.Ac, RoundedCornerShape(8.dp))) {
                    AsyncImage(model = s.uploadUri, contentDescription = null,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp), contentScale = ContentScale.Fit)
                    IconButton(onClick = vm::clearUpload, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Default.Close, null, tint = LocalAppColors.current.Ar)
                    }
                }
            } else {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .border(BorderStroke(1.dp, LocalAppColors.current.Ln), RoundedCornerShape(8.dp))
                        .clickable { imagePicker.launch("image/*") }
                        .padding(vertical = 30.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📎", fontSize = 24.sp)
                        Spacer(Modifier.height(5.dp))
                        Text("Tap to attach image", style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di))
                        Text("PNG · JPG · WEBP · img2img / Qwen edit", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu))
                    }
                }
            }
        }

        // ── Inpaint canvas (only shown when INPAINT pipeline + image uploaded) ──
        if (s.pipeline == Pipeline.INPAINT && s.uploadUri != null) {
            SectionCard("Inpaint Mask", trailing = {
                if (s.inpaintMaskBytes != null) {
                    Text("✓ Mask ready", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ag))
                }
            }) {
                // ── Auto-mask row ────────────────────────────────────────────
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { vm.autoMaskBody(ctx) },
                        enabled = !s.autoMaskLoading && !s.busy,
                        modifier = Modifier.weight(1f).height(40.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LocalAppColors.current.Av.copy(alpha = 0.15f),
                            contentColor   = LocalAppColors.current.Av,
                        ),
                        border = BorderStroke(1.dp, LocalAppColors.current.Av.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp),
                    ) {
                        if (s.autoMaskLoading) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = LocalAppColors.current.Av, strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Detecting…", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Text("🎭  Auto-mask body", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (s.inpaintMaskBytes != null) {
                        OutlinedButton(
                            onClick = { vm.clearInpaintMask() },
                            modifier = Modifier.height(40.dp),
                            border = BorderStroke(1.dp, LocalAppColors.current.Ar.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelMedium.copy(color = LocalAppColors.current.Ar))
                        }
                    }
                }
                Text(
                    "Detects person on-device, masks body except face. Refine with brush below.",
                    style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp),
                    modifier = Modifier.padding(top = 3.dp, bottom = 10.dp),
                )
                HorizontalDivider(color = LocalAppColors.current.Ln, thickness = 0.5.dp)
                Spacer(Modifier.height(10.dp))

                // ── Manual brush controls ────────────────────────────────────
                LabeledSlider(
                    "Brush Size", s.inpaintBrushSize, vm::setInpaintBrushSize,
                    4f..120f, valueDisplay = "${s.inpaintBrushSize.toInt()}px"
                )
                Spacer(Modifier.height(8.dp))
                LabeledSlider(
                    "Brush Hardness", s.inpaintBrushHardness, vm::setInpaintBrushHardness,
                    0f..1f, valueDisplay = "%.0f%%".format(s.inpaintBrushHardness * 100)
                )
                Spacer(Modifier.height(10.dp))

                // Load background image bitmap for canvas
                val bgBitmap = remember(s.uploadUri) {
                    try {
                        val stream = ctx.contentResolver.openInputStream(s.uploadUri!!) ?: return@remember null
                        val bmp = android.graphics.BitmapFactory.decodeStream(stream)
                        bmp?.asImageBitmap()
                    } catch (_: Exception) { null }
                }

                InpaintCanvas(
                    backgroundImageBitmap = bgBitmap,
                    brushSize = s.inpaintBrushSize,
                    brushHardness = s.inpaintBrushHardness,
                    onMaskChanged = vm::setInpaintMask,
                    modifier = Modifier.fillMaxWidth(),
                    externalMaskBytes = s.inpaintMaskBytes,
                )
            }
        }

        // ── Progress ──────────────────────────────────────────────────────────
        if (s.progress.visible) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                GenProgressBar(s.progress.message, s.progress.pct, s.progress.nodeInfo)
            }
        }

        // ── Local generation queue ─────────────────────────────────────────────
        if (s.genQueue.isNotEmpty()) {
            GenQueueSection(s, vm)
        }

        // ── Generate button ───────────────────────────────────────────────────
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { if (s.busy) vm.interrupt() else vm.generate() },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (s.busy) LocalAppColors.current.Ar else LocalAppColors.current.Ac,
                    contentColor   = LocalAppColors.current.Br,
                ),
                enabled = s.connected || s.busy,
            ) {
                if (s.busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = LocalAppColors.current.Br, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Cancel", fontWeight = FontWeight.Bold)
                } else {
                    val pipeLabel = s.pipeline.label
                    Text("🎨 Generate $pipeLabel", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            // Add to queue button
            if (!s.busy) {
                var showQueueDialog by remember { mutableStateOf(false) }
                if (showQueueDialog) {
                    var qLabel by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { showQueueDialog = false },
                        title = { Text("Add to Queue", color = LocalAppColors.current.Br) },
                        text = {
                            OutlinedTextField(
                                qLabel, { qLabel = it },
                                Modifier.fillMaxWidth(),
                                placeholder = { Text("Label (optional)", color = LocalAppColors.current.Mu) },
                                colors = outlinedTextFieldColors(),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
                                singleLine = true,
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = { vm.addToQueue(qLabel); showQueueDialog = false }) {
                                Text("Add", color = LocalAppColors.current.Ac)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showQueueDialog = false }) { Text("Cancel", color = LocalAppColors.current.Di) }
                        },
                        containerColor = LocalAppColors.current.S2,
                    )
                }
                OutlinedButton(
                    onClick = { showQueueDialog = true },
                    modifier = Modifier.height(52.dp).width(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LocalAppColors.current.Ln2),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text("📋", fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun PipelineCard(pipe: Pipeline, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) LocalAppColors.current.Gac else LocalAppColors.current.S2)
            .border(1.dp, if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(pipe.icon, fontSize = 20.sp)
        Spacer(Modifier.height(3.dp))
        Text(pipe.label, style = MaterialTheme.typography.labelSmall.copy(color = if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Mu, fontSize = 9.sp))
        if (pipe.badge.isNotBlank()) { Spacer(Modifier.height(2.dp)); PipelineBadge(pipe.badge) }
    }
}

@Composable
private fun RowScope.WfModeCard(mode: WfMode, icon: String, label: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) LocalAppColors.current.Gac else LocalAppColors.current.S3)
            .border(1.dp, if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 18.sp)
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Di, fontWeight = FontWeight.Bold))
        Text(desc,  style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 10.sp), lineHeight = 13.sp)
    }
}

@Composable
private fun LoraRowItem(lora: LoraRow, availableLoras: List<String>, onUpdate: (LoraRow) -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DropdownField("", lora.name,
            (listOf("none" to "— None —") + availableLoras.map { it to it }),
            { onUpdate(lora.copy(name = it)) }, Modifier.weight(1f))
        Column(Modifier.width(100.dp)) {
            FieldLabel("Str", "%.2f".format(lora.strength))
            Slider(lora.strength, { onUpdate(lora.copy(strength = it)) }, valueRange = 0f..2f,
                colors = SliderDefaults.colors(thumbColor = LocalAppColors.current.Av, activeTrackColor = LocalAppColors.current.Av, inactiveTrackColor = LocalAppColors.current.Ln2))
        }
        IconButton(onClick = onRemove) { Icon(Icons.Default.Close, null, tint = LocalAppColors.current.Ar) }
    }
}

@Composable
private fun PipelinePanel(s: AppState, vm: MainViewModel) {
    when (s.pipeline) {
        Pipeline.UPSCALE -> SectionCard("Upscale Settings") {
            DropdownField("Upscale Model", s.upscaleModel,
                listOf("RealESRGAN_x4plus.pth" to "RealESRGAN x4+", "RealESRGAN_x4plus_anime_6B.pth" to "RealESRGAN Anime",
                    "4x_NMKD-Superscale-SP_178000_G.pth" to "NMKD Superscale", "4x-UltraSharp.pth" to "4x UltraSharp") + s.upscaleModels.map { it to it },
                vm::setUpscaleModel, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            FieldLabel("Upscale Factor")
            Spacer(Modifier.height(5.dp))
            ChipRow(listOf(2 to "2×", 4 to "4×", 8 to "8×"), s.upscaleFactor, vm::setUpscaleFactor, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            LabeledSlider("Tile Denoise", s.upscaleTileDenoise, vm::setUpscaleTileDen, 0f..1f, valueDisplay = "%.2f".format(s.upscaleTileDenoise))
        }
        Pipeline.VIDEO -> SectionCard("Video Settings") {
            DropdownField("Video Model", s.videoModel,
                listOf("svd" to "SVD 1.0 (14 frames)", "svd_xt" to "SVD-XT (25 frames)", "animatediff" to "AnimateDiff Video"),
                vm::setVideoModel, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) { LabeledSlider("Frames", s.videoFrames.toFloat(), { vm.setVideoFrames(it.toInt()) }, 4f..64f, valueDisplay = s.videoFrames.toString()) }
                Column(Modifier.weight(1f)) { LabeledSlider("FPS", s.videoFps.toFloat(), { vm.setVideoFps(it.toInt()) }, 2f..24f, valueDisplay = s.videoFps.toString()) }
            }
            Spacer(Modifier.height(8.dp))
            LabeledSlider("Motion Bucket", s.videoMotion.toFloat(), { vm.setVideoMotion(it.toInt()) }, 1f..255f, valueDisplay = s.videoMotion.toString())
        }
        Pipeline.DEPTH -> SectionCard("ControlNet — Depth") {
            DropdownField("ControlNet Model", s.cnModel,
                listOf("control_v11f1p_sd15_depth.pth" to "SD1.5 Depth", "control_v11p_sd15_openpose.pth" to "SD1.5 OpenPose") + s.controlnets.map { it to it },
                vm::setCnModel, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            LabeledSlider("Strength", s.cnStrength, vm::setCnStrength, 0f..2f, valueDisplay = "%.2f".format(s.cnStrength))
        }
        Pipeline.QWENEDIT -> SectionCard("Qwen Image Edit") {
            DropdownField("CLIP (qwen_image)", s.qwenEditClip,
                (listOf(s.qwenEditClip) + s.clips).distinct().map { it to it },
                vm::setQwenEditClip, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            DropdownField("Lightning LoRA", s.qwenEditLora,
                (listOf(s.qwenEditLora) + s.loras).distinct().map { it to it },
                vm::setQwenEditLora, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            LabeledSlider("AuraFlow Shift", s.qwenEditShift, vm::setQwenEditShift, 0f..10f, valueDisplay = "%.1f".format(s.qwenEditShift))
            Spacer(Modifier.height(8.dp))
            LabeledSlider("CFGNorm Strength", s.qwenEditCfgNorm, vm::setQwenEditCfgNorm, 0f..2f, valueDisplay = "%.2f".format(s.qwenEditCfgNorm))
        }
        Pipeline.FLUX -> SectionCard("Flux Settings") {
            LabeledSlider("Guidance", s.fluxGuidance, vm::setFluxGuidance, 0f..10f, valueDisplay = "%.1f".format(s.fluxGuidance))
            Spacer(Modifier.height(8.dp))
            LabeledSlider("Shift", s.fluxShift, vm::setFluxShift, 0.1f..5f, valueDisplay = "%.2f".format(s.fluxShift))
        }
        Pipeline.INPAINT -> SectionCard("Inpaint Settings") {
            Text(
                "Upload an image and draw a mask below to inpaint specific areas. White areas will be regenerated.",
                style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di),
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(8.dp))
            LabeledSlider("Denoise Strength", s.denoise, vm::setDenoise, 0f..1f, valueDisplay = "%.2f".format(s.denoise))
        }
        else -> {}
    }
}

@Composable
private fun JsonModePanel(s: AppState, vm: MainViewModel, onBrowseServer: () -> Unit) {
    SectionCard("JSON Workflow", trailing = {
        // Browse server button
        OutlinedButton(
            onClick = { vm.fetchRemoteWorkflows(); onBrowseServer() },
            modifier = Modifier.height(28.dp),
            border = BorderStroke(1.dp, LocalAppColors.current.Av),
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            Text("🌐 Browse Server", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Av, fontSize = 9.sp))
        }
    }) {
        if (s.jsonList.isEmpty()) {
            Text("No JSON files — tap \"Browse Server\" to fetch from your ComfyUI PC, or add filenames manually below",
                style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di), lineHeight = 18.sp)
        } else {
            s.jsonList.forEach { filename ->
                val selected = s.selJson == filename
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(if (selected) LocalAppColors.current.Gac else LocalAppColors.current.S3)
                        .border(1.dp, if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(8.dp))
                        .clickable { vm.setSelJson(filename) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("📄", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp))
                    Spacer(Modifier.width(8.dp))
                    Text(filename, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall.copy(color = if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Tx))
                    // Remove from list
                    IconButton(
                        onClick = { vm.setJsonList(s.jsonList.filter { it != filename }) },
                        modifier = Modifier.size(24.dp),
                    ) { Icon(Icons.Default.Close, null, tint = LocalAppColors.current.Mu, modifier = Modifier.size(14.dp)) }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        var newFilename by remember { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newFilename, { newFilename = it }, Modifier.weight(1f),
                placeholder = { Text("workflow.json", color = LocalAppColors.current.Mu) }, singleLine = true,
                colors = outlinedTextFieldColors(), textStyle = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx))
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                if (newFilename.isNotBlank()) {
                    vm.setJsonList(s.jsonList + newFilename.trim())
                    newFilename = ""
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac)) { Text("Add") }
        }
    }
}

@Composable
private fun LiveModePanel(s: AppState, vm: MainViewModel) {
    SectionCard("Live Workflow") {
        val statusText = when {
            s.liveWfFetched -> "✓ Workflow loaded — ${s.selJson}"
            else            -> "Enter a workflow filename and tap Fetch"
        }
        Text(statusText, style = MaterialTheme.typography.bodySmall.copy(
            color = if (s.liveWfFetched) LocalAppColors.current.Ag else LocalAppColors.current.Di))
        Spacer(Modifier.height(10.dp))
        // Direct filename input — always visible
        var liveInput by remember(s.selJson) { androidx.compose.runtime.mutableStateOf(s.selJson ?: "") }
        OutlinedTextField(
            value = liveInput,
            onValueChange = { liveInput = it; vm.setSelJson(it.trim().ifBlank { null }) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("workflow.json", color = LocalAppColors.current.Mu) },
            label = { Text("Workflow filename", color = LocalAppColors.current.Di) },
            singleLine = true,
            colors = outlinedTextFieldColors(),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx),
        )
        Spacer(Modifier.height(8.dp))
        if (s.jsonList.size > 1) {
            DropdownField("Or pick saved file", s.selJson ?: "", s.jsonList.map { it to it }, { vm.setSelJson(it); liveInput = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        Button(onClick = vm::fetchLiveWorkflow, Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            enabled = !s.selJson.isNullOrBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = LocalAppColors.current.Av,
                disabledContainerColor = LocalAppColors.current.S3,
            )) {
            Text("↻ Fetch & Load Workflow")
        }
        if (s.liveWfFetched) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Prompt, seed and size are injected automatically — all other nodes use their saved values.",
                style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu),
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
private fun GenQueueSection(s: AppState, vm: MainViewModel) {
    SectionCard("Generation Queue", trailing = {
        TextButton(onClick = vm::clearQueue, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text("Clear All", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ar))
        }
    }) {
        Text(
            "${s.genQueue.size} prompt${if (s.genQueue.size > 1) "s" else ""} queued — tap Generate to run them sequentially",
            style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di),
        )
        Spacer(Modifier.height(8.dp))
        val hasPending = s.genQueue.any { it.status == QueueStatus.PENDING }
        if (hasPending && !s.busy) {
            Button(
                onClick = vm::runQueue,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Av),
            ) {
                Text("▶ Run Queue (${s.genQueue.count { it.status == QueueStatus.PENDING }} pending)", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
        }
        s.genQueue.forEachIndexed { idx, item ->
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LocalAppColors.current.S3)
                    .border(1.dp, when (item.status) {
                        QueueStatus.RUNNING -> LocalAppColors.current.Ac
                        QueueStatus.DONE    -> LocalAppColors.current.Ag
                        QueueStatus.FAILED  -> LocalAppColors.current.Ar
                        else                -> LocalAppColors.current.Ln
                    }, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    when (item.status) {
                        QueueStatus.PENDING -> "⏳"
                        QueueStatus.RUNNING -> "⚙️"
                        QueueStatus.DONE    -> "✅"
                        QueueStatus.FAILED  -> "❌"
                    },
                    fontSize = 14.sp,
                )
                Column(Modifier.weight(1f)) {
                    Text(item.label, style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx, fontWeight = FontWeight.SemiBold))
                    Text(
                        item.posPrompt.take(50) + if (item.posPrompt.length > 50) "…" else "",
                        style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu),
                    )
                }
                IconButton(onClick = { vm.removeFromQueue(item.id) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, null, tint = LocalAppColors.current.Mu, modifier = Modifier.size(14.dp))
                }
            }
            if (idx < s.genQueue.lastIndex) Spacer(Modifier.height(4.dp))
        }
    }
}

// ── Prompt History Bottom Sheet ───────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PromptHistorySheet(
    history: List<String>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = androidx.compose.ui.graphics.Color(0xFF0E1220),
        tonalElevation = 0.dp,
    ) {
        Text(
            "Recent Prompts",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleSmall.copy(color = LocalAppColors.current.Br),
        )
        history.forEachIndexed { i, prompt ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onPick(prompt) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    prompt.take(160) + if (prompt.length > 160) "\u2026" else "",
                    style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Br),
                    maxLines = 3,
                )
            }
            if (i < history.lastIndex) HorizontalDivider(
                color = LocalAppColors.current.Ln,
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

// ── Tag Library Bottom Sheet ──────────────────────────────────────────────────
private val TAG_LIBRARY: List<Pair<String, List<String>>> = listOf(
    "Quality" to listOf(
        "masterpiece", "best quality", "ultra-detailed", "8k uhd", "sharp focus",
        "highly detailed", "intricate details", "professional", "award winning",
        "photorealistic", "hyperrealistic", "cinematic", "film grain",
        "perfect anatomy", "perfect proportions", "perfect lighting",
        "vivid colors", "rich colors", "vibrant", "stunning",
    ),
    "Style" to listOf(
        "anime style", "manga style", "oil painting", "watercolor", "digital art",
        "concept art", "illustration", "sketch", "pencil drawing", "pixel art",
        "3d render", "cel shading", "flat design", "gothic", "baroque", "impressionist",
        "cyberpunk", "steampunk", "vaporwave", "dark fantasy", "horror", "surrealist",
        "retro", "vintage", "noir", "ukiyo-e", "art nouveau", "art deco",
        "comic book", "graffiti", "low poly", "painterly", "realistic painting",
    ),
    "Lighting" to listOf(
        "soft lighting", "dramatic lighting", "rim lighting", "studio lighting",
        "golden hour", "cinematic lighting", "neon lights", "backlighting",
        "volumetric light", "ambient occlusion", "chiaroscuro", "candlelight",
        "moonlight", "sunlight", "subsurface scattering",
        "bloom", "lens flare", "god rays", "foggy", "misty atmosphere",
        "blue hour", "overcast", "harsh shadows", "warm lighting", "cold lighting",
    ),
    "Camera" to listOf(
        "close-up", "portrait", "full body", "wide shot", "dutch angle",
        "bird's eye view", "low angle", "macro lens", "bokeh", "depth of field",
        "fish-eye", "panoramic", "over the shoulder",
        "pov", "first person", "third person", "profile view", "from behind",
        "from above", "from below", "extreme close-up", "bust shot", "cowboy shot",
    ),
    "Character" to listOf(
        "1girl", "1boy", "solo", "2girls", "2boys", "multiple girls", "group",
        "mature female", "young adult", "milf", "tall", "petite",
        "long hair", "short hair", "medium hair", "ponytail", "twin tails",
        "ahoge", "braid", "bob cut", "silver hair", "blonde hair", "black hair",
        "red hair", "pink hair", "blue hair", "gradient hair",
        "blue eyes", "red eyes", "green eyes", "golden eyes", "purple eyes",
        "heterochromia", "glowing eyes",
        "cat ears", "fox ears", "bunny ears", "dog ears", "wolf ears", "tail",
        "horns", "wings", "halo", "elf ears", "pointy ears",
        "demon", "succubus", "angel", "vampire", "witch", "kunoichi",
        "muscular", "athletic", "slim", "curvy", "chubby", "thicc",
        "large breasts", "small breasts", "huge breasts",
        "abs", "fit body", "toned",
    ),
    "Pose" to listOf(
        "smiling", "serious", "looking at viewer", "looking away", "winking",
        "blushing", "embarrassed", "confident", "shy", "seductive look",
        "standing", "sitting", "lying down", "kneeling", "crouching",
        "dynamic pose", "action pose", "hands on hips", "crossed arms",
        "leaning forward", "leaning back", "stretching", "reaching out",
        "on all fours", "spread legs", "legs together", "arching back",
        "facing away", "looking back", "head tilt", "hand on chin",
    ),
    "Clothing" to listOf(
        "school uniform", "maid outfit", "suit", "kimono", "yukata", "armor",
        "casual wear", "evening gown", "wedding dress", "nurse outfit",
        "police uniform", "military uniform", "shrine maiden", "witch hat",
        "bikini", "micro bikini", "thong bikini", "sports bikini",
        "lingerie", "babydoll", "corset", "garter belt", "stockings",
        "thigh highs", "pantyhose", "fishnets", "knee socks",
        "revealing outfit", "torn clothes", "wet clothes", "transparent clothes",
        "naked apron", "see-through", "open shirt", "off shoulder",
        "miniskirt", "micro skirt", "no panties", "no bra",
        "collar", "choker", "chains", "latex outfit", "leather outfit",
        "bunny suit", "catsuit", "bodysuit", "leotard",
    ),
    "NSFW" to listOf(
        "nsfw", "nude", "naked", "topless", "bottomless", "explicit",
        "erotic", "lewd", "suggestive", "ecchi", "hentai", "r18",
        "nipples", "erect nipples", "nipple piercing",
        "pussy", "vagina", "vulva", "clitoris", "labia",
        "penis", "erection", "balls", "cock",
        "penetration", "vaginal", "anal", "sex", "intercourse",
        "oral", "blowjob", "cunnilingus", "deepthroat", "fellatio",
        "cum", "cum inside", "cum on body", "cum on face", "creampie",
        "ahegao", "orgasm", "moaning", "aroused", "drooling",
        "wet", "squirting", "juices",
        "masturbation", "fingering", "dildo", "vibrator", "sex toy",
        "missionary", "doggy style", "cowgirl", "reverse cowgirl",
        "69 position", "threesome", "orgy", "gangbang",
        "breast sucking", "groping", "fondling", "caressing",
        "spread pussy", "spread legs", "exposed", "nude beach",
        "public nudity", "naked outdoor", "voyeur",
    ),
    "Fetish" to listOf(
        "bondage", "bdsm", "tied up", "rope bondage", "shibari", "handcuffs",
        "blindfold", "gag", "ballgag", "collar and leash",
        "dominant", "submissive", "slave", "mistress", "master",
        "spanking", "whipping", "punishment", "discipline",
        "femdom", "maledom", "pegging",
        "foot fetish", "feet", "bare feet", "foot licking", "footjob",
        "lactation", "milking", "breast expansion",
        "tentacles", "tentacle sex", "monster sex",
        "futa", "futanari", "dickgirl", "trap",
        "gender swap", "feminization",
        "vore", "macro", "giantess", "size difference",
        "inflation", "belly inflation",
        "impregnation", "breeding",
        "ntr", "netorare", "cuckold",
        "exhibitionism", "public sex", "outdoor sex",
        "glory hole", "anonymous sex",
        "uniform fetish", "cosplay sex", "roleplay",
        "age difference", "older woman younger man",
        "incest", "step siblings",
        "rape fantasy", "forced", "reluctant",
        "hypnosis", "mind control", "mind break",
        "corruption", "ahegao face", "broken expression",
        "latex fetish", "rubber suit", "pvc outfit",
        "pet play", "kitten play", "puppy play",
        "wax play", "candle wax",
    ),
    "Body" to listOf(
        "big ass", "huge ass", "butt", "booty", "wide hips", "thick thighs",
        "toned body", "fit", "muscular female", "six pack",
        "tan lines", "sunburn", "pale skin", "dark skin", "brown skin",
        "freckles", "tattoo", "body piercing", "navel piercing",
        "sweat", "glistening skin", "oiled body", "wet skin",
        "blush", "red face", "tears", "teary eyes",
        "long legs", "thick legs", "slender legs",
        "big hips", "narrow waist", "hourglass figure",
        "plump lips", "pouty lips",
        "visible nipples", "nipple outline", "camel toe",
        "bulge", "erection outline",
    ),
    "Negative" to listOf(
        "bad anatomy", "deformed", "extra limbs", "missing limbs", "mutated hands",
        "fused fingers", "poorly drawn hands", "blurry", "lowres", "jpeg artifacts",
        "watermark", "text", "logo", "signature", "worst quality", "low quality",
        "normal quality", "monochrome", "grayscale", "censored", "mosaic censor",
        "bar censor", "ugly", "disfigured", "bad proportions",
        "extra fingers", "missing fingers", "long neck", "bad face",
        "poorly drawn face", "cloned face", "out of frame", "cropped",
        "draft", "amateur", "beginner", "low detail", "flat shading",
        "oversaturated", "overexposed", "underexposed", "noise", "grain",
    ),
)

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TagLibrarySheet(
    onTag: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedCat by remember { mutableStateOf(TAG_LIBRARY[0].first) }
    val cats = TAG_LIBRARY.map { it.first }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = androidx.compose.ui.graphics.Color(0xFF0E1220),
        tonalElevation = 0.dp,
    ) {
        Text(
            "Tag Library — tap to insert",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.titleSmall.copy(color = LocalAppColors.current.Br),
        )
        // Category chips
        LazyRow(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(cats) { cat ->
                val isNsfw = cat == "NSFW" || cat == "Fetish"
                val isNeg  = cat == "Negative"
                val accent = when { isNsfw -> LocalAppColors.current.Ar; isNeg -> LocalAppColors.current.Di; else -> LocalAppColors.current.Ac }
                FilterChip(
                    selected = cat == selectedCat,
                    onClick  = { selectedCat = cat },
                    label    = { Text(cat, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)) },
                    colors   = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.22f),
                        selectedLabelColor     = accent,
                        labelColor             = LocalAppColors.current.Di,
                    ),
                    modifier = Modifier.height(28.dp),
                )
            }
        }
        HorizontalDivider(color = LocalAppColors.current.Ln, thickness = 0.5.dp)
        // Tags
        val tags = TAG_LIBRARY.first { it.first == selectedCat }.second
        val isNsfw = selectedCat == "NSFW" || selectedCat == "Fetish"
        val isNeg  = selectedCat == "Negative"
        val tagColor = when { isNsfw -> LocalAppColors.current.Ar; isNeg -> LocalAppColors.current.Di; else -> LocalAppColors.current.Ac }
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement   = Arrangement.spacedBy(6.dp),
        ) {
            tags.forEach { tag ->
                SuggestionChip(
                    onClick = { onTag(tag) },
                    label   = { Text(tag, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = tagColor)) },
                    shape   = RoundedCornerShape(6.dp),
                    border  = SuggestionChipDefaults.suggestionChipBorder(enabled = true, borderColor = tagColor.copy(alpha = 0.35f)),
                    colors  = SuggestionChipDefaults.suggestionChipColors(containerColor = tagColor.copy(alpha = 0.08f)),
                )
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}
