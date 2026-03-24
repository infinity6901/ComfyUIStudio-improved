package com.comfyui.studio.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.comfyui.studio.data.model.GalleryItem
import androidx.compose.foundation.ExperimentalFoundationApi
import com.comfyui.studio.ui.components.*
import com.comfyui.studio.ui.theme.*
import com.comfyui.studio.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun GalleryScreen(vm: MainViewModel) {
    val s   by vm.state.collectAsState()
    val ctx = LocalContext.current
    var detailItem by remember { mutableStateOf<GalleryItem?>(null) }

    val filtered = remember(s.gallery, s.galSearch, s.galFilterModel, s.galFilterDate) {
        s.gallery.filter { item ->
            val matchSearch = s.galSearch.isBlank() || item.prompt.contains(s.galSearch, ignoreCase = true) ||
                item.model.contains(s.galSearch, ignoreCase = true) || item.loras.contains(s.galSearch, ignoreCase = true)
            val matchModel = s.galFilterModel.isBlank() || item.model == s.galFilterModel
            val now = System.currentTimeMillis()
            val matchDate = when (s.galFilterDate) {
                "today" -> item.timestamp > now - 86_400_000L
                "week"  -> item.timestamp > now - 7 * 86_400_000L
                "month" -> item.timestamp > now - 30 * 86_400_000L
                else    -> true
            }
            matchSearch && matchModel && matchDate
        }
    }

    val allModels = remember(s.gallery) { s.gallery.map { it.model }.distinct().filter { it.isNotBlank() } }

    Column(Modifier.fillMaxSize().background(LocalAppColors.current.Bg)) {
        // Toolbar
        Row(
            Modifier.fillMaxWidth().background(LocalAppColors.current.S1).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Images: ${filtered.size}", style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.galBatchMode && s.galSelected.isNotEmpty()) {
                    SmallButton("⬇ Save (${s.galSelected.size})", LocalAppColors.current.Ac) { vm.saveSelectedToPhone(ctx) }
                    SmallButton("🗑 Delete (${s.galSelected.size})", LocalAppColors.current.Ar) { vm.deleteSelected() }
                }
                SmallButton(if (s.galBatchMode) "Done" else "☑ Select", if (s.galBatchMode) LocalAppColors.current.Ac else LocalAppColors.current.Mu) { vm.toggleGalBatch() }
                SmallButton("🗑 All", LocalAppColors.current.Ar) { vm.clearGallery() }
            }
        }

        // Search
        OutlinedTextField(
            value = s.galSearch, onValueChange = vm::setGalSearch,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            placeholder = { Text("Search by prompt, model, LoRA…", color = LocalAppColors.current.Mu) },
            singleLine = true, colors = outlinedTextFieldColors(),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx),
            leadingIcon = { Icon(Icons.Default.Search, null, tint = LocalAppColors.current.Di) },
            trailingIcon = { if (s.galSearch.isNotBlank()) IconButton(onClick = { vm.setGalSearch("") }) { Icon(Icons.Default.Clear, null, tint = LocalAppColors.current.Di) } },
        )

        // Filters
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip("All Models", s.galFilterModel.isBlank()) { vm.setGalFilterModel("") }
            allModels.forEach { model ->
                FilterChip(model.take(20), s.galFilterModel == model) { vm.setGalFilterModel(model) }
            }
        }
        Spacer(Modifier.height(6.dp))

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("◫", fontSize = 40.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Nothing here yet", style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Di))
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 80.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    GalleryCell(
                        item      = item,
                        selected  = item.id in s.galSelected,
                        batchMode = s.galBatchMode,
                        cmpMode   = s.galCmpMode,
                        cmpSel    = item.id in s.galCmpSel,
                        onTap     = { if (s.galBatchMode) vm.toggleGalSelect(item.id) else if (s.galCmpMode) vm.toggleCmpSelect(item.id) else detailItem = item },
                        onLongPress = { vm.toggleGalBatch(); vm.toggleGalSelect(item.id) },
                    )
                }
            }
        }
    }

    detailItem?.let { item ->
        GalleryDetailDialog(
            item     = item,
            onDismiss = { detailItem = null },
            onDelete  = { vm.deleteGalleryItem(item); detailItem = null },
            onSave    = { vm.saveToPhone(ctx, item) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryCell(item: GalleryItem, selected: Boolean, batchMode: Boolean, cmpMode: Boolean, cmpSel: Boolean, onTap: () -> Unit, onLongPress: () -> Unit) {
    val ctx = LocalContext.current
    Box(
        Modifier.aspectRatio(item.width.toFloat() / item.height.toFloat().coerceAtLeast(1f))
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (selected || cmpSel) LocalAppColors.current.Ac else Color.Transparent, RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(ctx).data(item.url).crossfade(true).build(),
            contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
        )
        if (selected || cmpSel) {
            Box(Modifier.fillMaxSize().background(LocalAppColors.current.Ac.copy(alpha = 0.25f)))
            Icon(Icons.Default.CheckCircle, null, tint = LocalAppColors.current.Ac, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(LocalAppColors.current.Bg.copy(alpha = 0.7f)).padding(5.dp)) {
            Text(item.prompt.take(40), style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Tx, fontSize = 9.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GalleryDetailDialog(item: GalleryItem, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: () -> Unit) {
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LocalAppColors.current.S1).padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(item.url).crossfade(true).build(),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).heightIn(max = 360.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.height(12.dp))
            MetaRow("Prompt",   item.prompt)
            MetaRow("Model",    item.model)
            MetaRow("Pipeline", item.pipeline)
            MetaRow("Size",     "${item.width}×${item.height}")
            MetaRow("Steps",    item.steps.toString())
            MetaRow("CFG",      "%.1f".format(item.cfg))
            MetaRow("Sampler",  item.sampler)
            MetaRow("Seed",     item.seed.toString())
            if (item.genTimeSec > 0) MetaRow("Gen time", "${item.genTimeSec}s")
            MetaRow("Saved",    SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(item.timestamp)))
            Spacer(Modifier.height(12.dp))
            // Save to phone — full width, prominent
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac),
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save to Phone", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, Modifier.weight(1f), border = BorderStroke(1.dp, LocalAppColors.current.Ln)) { Text("Close", color = LocalAppColors.current.Di) }
                Button(onClick = onDelete, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ar)) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.width(80.dp), style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx), overflow = TextOverflow.Ellipsis, maxLines = 3)
    }
}

@Composable
private fun FilterChip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(label,
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (active) LocalAppColors.current.Gac else LocalAppColors.current.S3)
            .border(1.dp, if (active) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall.copy(color = if (active) LocalAppColors.current.Ac else LocalAppColors.current.Mu, fontSize = 10.sp))
}

@Composable
private fun SmallButton(text: String, color: Color, onClick: () -> Unit) {
    Text(text,
        Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        style = MaterialTheme.typography.labelSmall.copy(color = color))
}
