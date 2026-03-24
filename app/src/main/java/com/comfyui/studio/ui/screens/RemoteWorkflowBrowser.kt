package com.comfyui.studio.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comfyui.studio.data.model.*
import com.comfyui.studio.ui.components.*
import com.comfyui.studio.ui.theme.*
import com.comfyui.studio.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteWorkflowBrowserSheet(
    vm: MainViewModel,
    onDismiss: () -> Unit,
) {
    val s by vm.state.collectAsState()

    val filteredWorkflows = remember(s.remoteWorkflows, s.remoteWorkflowFilter) {
        val q = s.remoteWorkflowFilter.lowercase().trim()
        if (q.isBlank()) s.remoteWorkflows
        else s.remoteWorkflows.filter {
            it.filename.lowercase().contains(q) ||
            it.category.label.lowercase().contains(q) ||
            it.subfolder.lowercase().contains(q)
        }
    }

    val categories = remember(s.remoteWorkflows) {
        listOf(null) + s.remoteWorkflows.map { it.category }.distinct().sortedBy { it.ordinal }
    }
    var selCategory by remember { mutableStateOf<WorkflowCategory?>(null) }

    val displayWorkflows = remember(filteredWorkflows, selCategory) {
        if (selCategory == null) filteredWorkflows
        else filteredWorkflows.filter { it.category == selCategory }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .background(LocalAppColors.current.S1)
    ) {
        // Handle bar
        Box(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(LocalAppColors.current.Ln2))
        }

        Spacer(Modifier.height(10.dp))

        // Header
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("📂", fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Remote Workflows", style = MaterialTheme.typography.titleMedium.copy(color = LocalAppColors.current.Br, fontWeight = FontWeight.Bold))
                Text("Browse & load JSON workflows from your ComfyUI PC",
                    style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu))
            }
            var refreshing by remember { mutableStateOf(false) }
            LaunchedEffect(s.remoteWorkflowsLoading) { refreshing = s.remoteWorkflowsLoading }
            RefreshButton(loading = s.remoteWorkflowsLoading) {
                vm.fetchRemoteWorkflows()
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search bar
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = s.remoteWorkflowFilter,
                onValueChange = vm::setRemoteWorkflowFilter,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search workflows…", color = LocalAppColors.current.Mu) },
                singleLine = true,
                colors = outlinedTextFieldColors(),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx),
                leadingIcon = { Icon(Icons.Default.Search, null, tint = LocalAppColors.current.Di) },
                trailingIcon = {
                    if (s.remoteWorkflowFilter.isNotBlank()) {
                        IconButton(onClick = { vm.setRemoteWorkflowFilter("") }) {
                            Icon(Icons.Default.Close, null, tint = LocalAppColors.current.Di)
                        }
                    }
                }
            )
        }

        Spacer(Modifier.height(8.dp))

        // Category filter chips
        if (s.remoteWorkflows.isNotEmpty()) {
            LazyRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(categories) { cat ->
                    val label = if (cat == null) "All (${s.remoteWorkflows.size})" else "${cat.icon} ${cat.label}"
                    val selected = selCategory == cat
                    Text(
                        label,
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) LocalAppColors.current.Gac else LocalAppColors.current.S3)
                            .border(1.dp, if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(20.dp))
                            .clickable { selCategory = cat }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (selected) LocalAppColors.current.Ac else LocalAppColors.current.Mu, fontSize = 10.sp),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Divider(color = LocalAppColors.current.Ln, thickness = 0.5.dp)

        // Content
        if (s.remoteWorkflows.isEmpty() && !s.remoteWorkflowsLoading) {
            Column(
                Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("📭", fontSize = 36.sp)
                Text("No workflows loaded yet",
                    style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx, fontWeight = FontWeight.SemiBold))
                Text(
                    "Make sure your ComfyUI is running and your workflows are saved.\n" +
                    "The server's userdata/workflows folder will be browsed.\n" +
                    "You can also place API-format JSON files in your output folder.",
                    style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Mu),
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = vm::fetchRemoteWorkflows,
                    colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("🔄 Fetch Workflows")
                }
            }
        } else if (s.remoteWorkflowsLoading) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LocalAppColors.current.Ac)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(displayWorkflows, key = { it.filename }) { wf ->
                    RemoteWorkflowCard(
                        wf = wf,
                        isSelected = s.selJson == wf.filename,
                        onLoad = {
                            vm.loadRemoteWorkflow(wf)
                            onDismiss()
                        },
                    )
                }

                if (displayWorkflows.isEmpty()) {
                    item {
                        Text(
                            "No workflows match your search",
                            Modifier.fillMaxWidth().padding(24.dp),
                            style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Mu),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteWorkflowCard(
    wf: RemoteWorkflow,
    isSelected: Boolean,
    onLoad: () -> Unit,
) {
    val sdf = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) LocalAppColors.current.Gac else LocalAppColors.current.S2)
            .border(1.dp, if (isSelected) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(10.dp))
            .clickable(onClick = onLoad)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Icon
        Text(wf.category.icon, fontSize = 22.sp)

        Column(Modifier.weight(1f)) {
            Text(
                wf.filename,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (isSelected) LocalAppColors.current.Ac else LocalAppColors.current.Tx,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Category badge
                Box(
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(LocalAppColors.current.S4)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(wf.category.label,
                        style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di, fontSize = 9.sp))
                }
                // Size
                if (wf.sizeBytes > 0) {
                    Text(
                        "${wf.sizeBytes / 1024}KB",
                        style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp),
                    )
                }
                // Modified date
                if (wf.modified > 0) {
                    Text(
                        sdf.format(Date(wf.modified * 1000)),
                        style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp),
                    )
                }
            }
            if (wf.subfolder.isNotBlank()) {
                Text("📁 ${wf.subfolder}",
                    style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp))
            }
        }

        // Load button
        if (isSelected) {
            Text("✓ Active", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ag, fontWeight = FontWeight.Bold))
        } else {
            Text("Load →", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ac))
        }
    }
}
