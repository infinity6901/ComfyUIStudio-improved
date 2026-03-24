package com.comfyui.studio.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.comfyui.studio.data.model.AppTheme
import com.comfyui.studio.data.model.Preset
import com.comfyui.studio.ui.components.*
import com.comfyui.studio.ui.theme.*
import com.comfyui.studio.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

// ── FEED SCREEN ───────────────────────────────────────────────────────────────
@Composable
fun FeedScreen(vm: MainViewModel) {
    val s   by vm.state.collectAsState()
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().background(LocalAppColors.current.Bg)) {
        Row(
            Modifier.fillMaxWidth().background(LocalAppColors.current.S1).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(LocalAppColors.current.Ag))
            Spacer(Modifier.width(8.dp))
            Text("Generation Feed", style = MaterialTheme.typography.titleMedium.copy(color = LocalAppColors.current.Br))
            Spacer(Modifier.weight(1f))
            Text("${s.feed.size} items", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu))
        }

        if (s.feed.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📡", fontSize = 40.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Your generations will appear here in real time", style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di))
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 80.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(s.feed, key = { it.id }) { item ->
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = LocalAppColors.current.S2),
                        border = BorderStroke(1.dp, LocalAppColors.current.Ln),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(item.url).crossfade(true).build(),
                                contentDescription = null,
                                modifier = Modifier.size(70.dp).clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.prompt.take(80), style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text(item.pipeline.uppercase(), style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ac))
                                Text(item.model.take(30), style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di), maxLines = 1)
                                Text(SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(item.timestamp)),
                                    style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── PRESETS SCREEN ────────────────────────────────────────────────────────────
@Composable
fun PresetsScreen(vm: MainViewModel) {
    val s by vm.state.collectAsState()
    var showSaveDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(LocalAppColors.current.Bg).verticalScroll(rememberScrollState()).padding(bottom = 80.dp)) {

        SectionCard("Saved Presets", trailing = {
            IconButton(onClick = { showSaveDialog = true }) { Icon(Icons.Default.Add, null, tint = LocalAppColors.current.Ac) }
        }) {
            if (s.presets.isEmpty()) {
                Text("No presets saved yet", style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
            } else {
                s.presets.forEach { preset ->
                    PresetRow(preset, onLoad = { vm.loadPreset(preset) }, onDelete = { vm.deletePreset(preset) })
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Button(onClick = { showSaveDialog = true }, Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac)) {
                Text("+ Save Current Settings as Preset")
            }
        }

        SectionCard("Prompt History") {
            if (s.promptHistory.isEmpty()) {
                Text("No history yet", style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di))
            } else {
                s.promptHistory.forEach { prompt ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(LocalAppColors.current.S3)
                            .clickable { vm.loadFromHistory(prompt) }.padding(10.dp),
                    ) {
                        Text(prompt, style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(onDismiss = { showSaveDialog = false }, onSave = { name -> vm.savePreset(name); showSaveDialog = false })
    }
}

@Composable
private fun PresetRow(preset: Preset, onLoad: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(LocalAppColors.current.S3).border(1.dp, LocalAppColors.current.Ln, RoundedCornerShape(8.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(preset.name, style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Br, fontWeight = FontWeight.SemiBold))
            Text("${preset.pipeline} · ${preset.model.take(25)} · ${preset.steps}steps · CFG ${preset.cfg}",
                style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (preset.posPrompt.isNotBlank())
                Text(preset.posPrompt.take(50), style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onLoad)   { Icon(Icons.Default.Download, null, tint = LocalAppColors.current.Ac) }
        IconButton(onClick = onDelete) { Icon(Icons.Default.Delete,   null, tint = LocalAppColors.current.Ar) }
    }
}

@Composable
private fun SavePresetDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalAppColors.current.S1,
        title = { Text("Save Preset", color = LocalAppColors.current.Br) },
        text = {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
                label = { Text("Preset name", color = LocalAppColors.current.Di) }, singleLine = true,
                colors = outlinedTextFieldColors(), textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx))
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac)) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LocalAppColors.current.Di) }
        },
    )
}

// ── SETTINGS SCREEN ───────────────────────────────────────────────────────────
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s by vm.state.collectAsState()
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var showApiKeyVisible by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(LocalAppColors.current.Bg).verticalScroll(rememberScrollState()).padding(bottom = 80.dp)) {

        SectionCard("Server") {
            FieldLabel("ComfyUI URL")
            Spacer(Modifier.height(5.dp))
            OutlinedTextField(
                value = s.serverUrl,
                onValueChange = vm::setServerUrl,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("http://192.168.1.100:8188", color = LocalAppColors.current.Mu) },
                singleLine = true, colors = outlinedTextFieldColors(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
            )
            Spacer(Modifier.height(8.dp))
            FieldLabel("API Key (optional)")
            Spacer(Modifier.height(5.dp))
            OutlinedTextField(
                value = s.apiKey,
                onValueChange = vm::setApiKey,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Leave blank if no --api-key used", color = LocalAppColors.current.Mu) },
                singleLine = true, colors = outlinedTextFieldColors(),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
                visualTransformation = if (showApiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showApiKeyVisible = !showApiKeyVisible }) {
                        Icon(
                            if (showApiKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            null, tint = LocalAppColors.current.Di
                        )
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { vm.ping() }, Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (s.connected) LocalAppColors.current.Ag else LocalAppColors.current.Ac)) {
                Text(if (s.connected) "✓ Connected — Tap to re-ping" else "Ping Server", color = LocalAppColors.current.Br)
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = vm::fetchAll, Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Av)) {
                Text("↻ Fetch All Model Lists")
            }
            Spacer(Modifier.height(8.dp))
            FieldLabel("Workflow Path (for JSON mode)")
            Spacer(Modifier.height(5.dp))
            OutlinedTextField(
                value = s.wfPath, onValueChange = vm::setWfPath,
                modifier = Modifier.fillMaxWidth(), singleLine = true, colors = outlinedTextFieldColors(),
                placeholder = { Text("output", color = LocalAppColors.current.Mu) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
            )
        }

        // Server Profiles
        SectionCard("Server Profiles", trailing = {
            IconButton(onClick = { showAddProfileDialog = true }) {
                Icon(Icons.Default.Add, null, tint = LocalAppColors.current.Ac)
            }
        }) {
            if (s.serverProfiles.isEmpty()) {
                Text(
                    "No saved profiles yet. Add one to quickly switch between servers.",
                    style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di),
                )
                Spacer(Modifier.height(8.dp))
            } else {
                s.serverProfiles.forEach { profile ->
                    val isActive = profile.id == s.activeProfileId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isActive) LocalAppColors.current.Gac else LocalAppColors.current.S3)
                            .border(1.dp, if (isActive) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    profile.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (isActive) LocalAppColors.current.Ac else LocalAppColors.current.Br,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                if (isActive) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(LocalAppColors.current.Gac)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ac))
                                    }
                                }
                            }
                            Text(
                                profile.url,
                                style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di),
                                maxLines = 1,
                            )
                            if (profile.apiKey.isNotBlank()) {
                                Text("🔑 API key set", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu))
                            }
                        }
                        if (!isActive) {
                            IconButton(onClick = { vm.activateServerProfile(profile) }) {
                                Icon(Icons.Default.SwapHoriz, null, tint = LocalAppColors.current.Ac)
                            }
                        }
                        IconButton(onClick = { vm.deleteServerProfile(profile.id) }) {
                            Icon(Icons.Default.Delete, null, tint = LocalAppColors.current.Ar)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
            Button(
                onClick = { showAddProfileDialog = true },
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.S3),
                border = ButtonDefaults.outlinedButtonBorder,
            ) {
                Icon(Icons.Default.Add, null, tint = LocalAppColors.current.Ac, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Current as Profile", color = LocalAppColors.current.Ac)
            }
        }

        SectionCard("Appearance") {
            FieldLabel("Theme")
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeBtn("🌙 Dark",  s.theme == AppTheme.DARK) { vm.setTheme(AppTheme.DARK) }
                ThemeBtn("☀️ Light", s.theme == AppTheme.LIGHT) { vm.setTheme(AppTheme.LIGHT) }
            }
        }

        SectionCard("Notifications") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Sound Notifications", style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx))
                    Text("Play a sound when generation finishes", style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di))
                }
                Switch(
                    checked = s.soundEnabled, onCheckedChange = vm::setSoundEnabled,
                    colors = SwitchDefaults.colors(checkedThumbColor = LocalAppColors.current.Br, checkedTrackColor = LocalAppColors.current.Ac, uncheckedTrackColor = LocalAppColors.current.S4),
                )
            }
        }

        SectionCard("About & Support") {
            Text("ComfyUI Studio v3.7", style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Br, fontWeight = FontWeight.SemiBold))
            Text("Native Android frontend for ComfyUI", style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di))
            Spacer(Modifier.height(6.dp))
            Text("Supported pipelines: txt2img, img2img, upscale, video, depth, animation, bg remove, animatediff, SDXL, SD3, Flux, Lumina2, Z-Turbo, Qwen Edit, Qwen t2i",
                style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu), lineHeight = 16.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { vm.resetOnboarding() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, LocalAppColors.current.Ln),
            ) {
                Icon(Icons.Default.RestartAlt, null, tint = LocalAppColors.current.Di, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Re-run Setup Wizard", color = LocalAppColors.current.Di)
            }
        }
    }

    if (showAddProfileDialog) {
        AddProfileDialog(
            currentUrl = s.serverUrl,
            currentApiKey = s.apiKey,
            onDismiss = { showAddProfileDialog = false },
            onSave = { name, url, key ->
                vm.saveServerProfile(name, url, key)
                showAddProfileDialog = false
            }
        )
    }
}

@Composable
private fun RowScope.ThemeBtn(label: String, active: Boolean, onClick: () -> Unit) {
    Text(label,
        Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (active) LocalAppColors.current.Gac else LocalAppColors.current.S3)
            .border(1.dp, if (active) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(vertical = 10.dp),
        style = MaterialTheme.typography.bodySmall.copy(color = if (active) LocalAppColors.current.Ac else LocalAppColors.current.Di, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal),
        textAlign = TextAlign.Center)
}

@Composable
fun AddProfileDialog(
    currentUrl: String,
    currentApiKey: String,
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, apiKey: String) -> Unit,
) {
    var name   by remember { mutableStateOf("") }
    var url    by remember { mutableStateOf(currentUrl) }
    var apiKey by remember { mutableStateOf(currentApiKey) }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalAppColors.current.S1,
        title = { Text("Add Server Profile", color = LocalAppColors.current.Br) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    name, { name = it }, Modifier.fillMaxWidth(),
                    label = { Text("Profile Name", color = LocalAppColors.current.Di) },
                    placeholder = { Text("Home PC", color = LocalAppColors.current.Mu) },
                    singleLine = true, colors = outlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
                )
                OutlinedTextField(
                    url, { url = it }, Modifier.fillMaxWidth(),
                    label = { Text("Server URL", color = LocalAppColors.current.Di) },
                    placeholder = { Text("http://192.168.1.100:8188", color = LocalAppColors.current.Mu) },
                    singleLine = true, colors = outlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
                )
                OutlinedTextField(
                    apiKey, { apiKey = it }, Modifier.fillMaxWidth(),
                    label = { Text("API Key (optional)", color = LocalAppColors.current.Di) },
                    placeholder = { Text("Leave blank if none", color = LocalAppColors.current.Mu) },
                    singleLine = true, colors = outlinedTextFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, null, tint = LocalAppColors.current.Di)
                        }
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank() && url.isNotBlank()) onSave(name.trim(), url.trim(), apiKey.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LocalAppColors.current.Di) }
        },
    )
}
