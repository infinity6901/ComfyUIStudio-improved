package com.comfyui.studio.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comfyui.studio.ui.theme.*

// ── Section card ──────────────────────────────────────────────────────────────
@Composable
fun SectionCard(title: String, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LocalAppColors.current.S2)
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(2.dp).height(11.dp).clip(RoundedCornerShape(2.dp)).background(LocalAppColors.current.Ac))
            Spacer(Modifier.width(7.dp))
            Text(title, style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, letterSpacing = 2.sp))
            Spacer(Modifier.weight(1f))
            trailing?.invoke()
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

// ── Field label ───────────────────────────────────────────────────────────────
@Composable
fun FieldLabel(text: String, valueLabel: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di))
        if (valueLabel != null)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ac))
    }
}

// ── Dropdown selector ─────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(
    label: String,
    value: String,
    options: List<Pair<String, String>>, // value to display label
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    fetchButton: Boolean = false,
    onFetch: (() -> Unit)? = null,
    loading: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = options.find { it.first == value }?.second ?: value.ifBlank { "— fetch files —" },
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        colors = outlinedTextFieldColors(),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
                        singleLine = true,
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
                        modifier = Modifier.background(LocalAppColors.current.S1).heightIn(max = 260.dp)) {
                        options.forEach { (v, lbl) ->
                            DropdownMenuItem(
                                text = { Text(lbl, style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx)) },
                                onClick = { onSelect(v); expanded = false },
                            )
                        }
                    }
                }
            }
            if (fetchButton && onFetch != null) {
                Spacer(Modifier.width(6.dp))
                RefreshButton(loading = loading, onClick = onFetch)
            }
        }
    }
}

@Composable
fun outlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor   = LocalAppColors.current.Ac,
    unfocusedBorderColor = LocalAppColors.current.Ln,
    focusedContainerColor   = LocalAppColors.current.S2,
    unfocusedContainerColor = LocalAppColors.current.S2,
    cursorColor = LocalAppColors.current.Ac,
)

// ── Refresh button ────────────────────────────────────────────────────────────
@Composable
fun RefreshButton(loading: Boolean, onClick: () -> Unit) {
    val rotation by rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f, targetValue = if (loading) 360f else 0f,
        animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing)),
        label = "rotation",
    )
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).background(LocalAppColors.current.S3).border(1.dp, LocalAppColors.current.Ln, RoundedCornerShape(8.dp)),
    ) {
        Icon(Icons.Default.Refresh, null, tint = if (loading) LocalAppColors.current.Ac else LocalAppColors.current.Di,
            modifier = if (loading) Modifier.rotate(rotation) else Modifier)
    }
}

// ── Chip row ──────────────────────────────────────────────────────────────────
@Composable
fun <T> ChipRow(items: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (value, label) ->
            val on = value == selected
            Text(
                label,
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (on) LocalAppColors.current.Gac else LocalAppColors.current.S3)
                    .border(1.dp, if (on) LocalAppColors.current.Ac else LocalAppColors.current.Ln, RoundedCornerShape(20.dp))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall.copy(color = if (on) LocalAppColors.current.Ac else LocalAppColors.current.Mu),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// ── Slider with label ─────────────────────────────────────────────────────────
@Composable
fun LabeledSlider(label: String, value: Float, onValueChange: (Float) -> Unit, valueRange: ClosedFloatingPointRange<Float>, steps: Int = 0, valueDisplay: String = "%.1f".format(value)) {
    Column {
        FieldLabel(label, valueDisplay)
        Slider(
            value = value, onValueChange = onValueChange,
            valueRange = valueRange, steps = steps,
            colors = SliderDefaults.colors(thumbColor = LocalAppColors.current.Ac, activeTrackColor = LocalAppColors.current.Ac, inactiveTrackColor = LocalAppColors.current.Ln2),
        )
    }
}

// ── Connection chip ────────────────────────────────────────────────────────────
@Composable
fun ConnectionChip(connected: Boolean, connecting: Boolean, onClick: () -> Unit) {
    val dotColor = when { connecting -> LocalAppColors.current.Ac; connected -> LocalAppColors.current.Ag; else -> LocalAppColors.current.Ar }
    val label    = when { connecting -> "CONNECTING"; connected -> "ONLINE"; else -> "OFFLINE" }
    val dotAnim by rememberInfiniteTransition(label = "dot").animateFloat(
        initialValue = 0.4f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "dotAlpha",
    )

    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(LocalAppColors.current.S2)
            .border(1.dp, LocalAppColors.current.Ln, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier.size(6.dp).clip(CircleShape).background(dotColor.copy(alpha = if (connecting) dotAnim else 1f))
        )
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = if (connected) LocalAppColors.current.Tx else LocalAppColors.current.Mu), fontSize = 10.sp)
    }
}

// ── Progress bar ──────────────────────────────────────────────────────────────
@Composable
fun GenProgressBar(message: String, pct: Int, nodeInfo: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LocalAppColors.current.S2).padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(message, style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx))
            Text("$pct%", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Ac))
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { pct / 100f },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = LocalAppColors.current.Ac, trackColor = LocalAppColors.current.Ln,
        )
        if (nodeInfo.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(nodeInfo, style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di))
        }
    }
}

// ── Pipeline badge ─────────────────────────────────────────────────────────────
@Composable
fun PipelineBadge(text: String) {
    val color = when (text) {
        "NEW"  -> LocalAppColors.current.Ac
        "BETA" -> LocalAppColors.current.Ao
        else   -> LocalAppColors.current.Ag
    }
    Text(
        text,
        Modifier.clip(RoundedCornerShape(4.dp)).background(color.copy(alpha = 0.15f)).padding(horizontal = 4.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelSmall.copy(color = color, fontSize = 8.sp),
    )
}

// ── Divider ───────────────────────────────────────────────────────────────────
@Composable
fun ComfyDivider() = HorizontalDivider(color = LocalAppColors.current.Ln, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))
