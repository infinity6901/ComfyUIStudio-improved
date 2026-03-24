package com.comfyui.studio.ui.components

import android.graphics.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.comfyui.studio.ui.theme.*
import java.io.ByteArrayOutputStream
import kotlin.math.sqrt

data class BitmapState(val bmp: android.graphics.Bitmap?, val version: Int = 0)

/** Shared mutable painting state passed between inline and fullscreen views */
class InpaintState(
    bitmap: android.graphics.Bitmap? = null,
    val undoStack: ArrayDeque<android.graphics.Bitmap> = ArrayDeque(),
) {
    var bitmapState by mutableStateOf(BitmapState(bitmap))
    var maskCanvas: android.graphics.Canvas? = null
    var isEraseMode by mutableStateOf(false)

    fun bump() { bitmapState = bitmapState.copy(version = bitmapState.version + 1) }

    fun export(onMaskChanged: (ByteArray?) -> Unit) {
        val bmp = bitmapState.bmp ?: run { onMaskChanged(null); return }
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        if (pixels.none { android.graphics.Color.alpha(it) > 0 }) { onMaskChanged(null); return }
        val out = android.graphics.Bitmap.createBitmap(bmp.width, bmp.height, android.graphics.Bitmap.Config.RGB_565)
        android.graphics.Canvas(out).apply {
            drawColor(android.graphics.Color.BLACK)
            drawBitmap(bmp, 0f, 0f, android.graphics.Paint())
        }
        val baos = ByteArrayOutputStream()
        out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
        onMaskChanged(baos.toByteArray())
    }

    fun undo(onMaskChanged: (ByteArray?) -> Unit) {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        maskCanvas?.apply {
            drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
            drawBitmap(prev, 0f, 0f, null)
        }
        bump()
        export(onMaskChanged)
    }

    fun clear(onMaskChanged: (ByteArray?) -> Unit) {
        maskCanvas?.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        undoStack.clear()
        bump()
        onMaskChanged(null)
    }

    fun drawStroke(x: Float, y: Float, radius: Float, erase: Boolean, hardness: Float) {
        val c = maskCanvas ?: return
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            style = android.graphics.Paint.Style.FILL
            if (erase) {
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                color = android.graphics.Color.TRANSPARENT
            } else {
                xfermode = null
                val innerRadius = radius * hardness.coerceIn(0f, 1f)
                if (innerRadius < radius * 0.95f) {
                    shader = android.graphics.RadialGradient(
                        x, y, radius,
                        intArrayOf(android.graphics.Color.argb(220, 255, 255, 255), android.graphics.Color.TRANSPARENT),
                        floatArrayOf(innerRadius / radius, 1f),
                        android.graphics.Shader.TileMode.CLAMP
                    )
                } else {
                    shader = null
                    color = android.graphics.Color.argb(200, 255, 255, 255)
                }
            }
        }
        c.drawCircle(x, y, radius, paint)
    }

    fun saveUndoSnapshot() {
        val bmp = bitmapState.bmp ?: return
        val snap = bmp.copy(bmp.config ?: android.graphics.Bitmap.Config.ARGB_8888, true)
        undoStack.addLast(snap)
        if (undoStack.size > 20) undoStack.removeFirst()
    }

    /** Paint an externally generated mask (e.g. from auto-body-mask) onto the canvas */
    fun loadExternalMask(maskBytes: ByteArray) {
        val c = maskCanvas ?: return
        val bmp = bitmapState.bmp ?: return
        saveUndoSnapshot()
        val decoded = android.graphics.BitmapFactory.decodeByteArray(maskBytes, 0, maskBytes.size) ?: return
        // Scale to canvas size and draw with SRC_OVER so user can refine on top
        val paint = android.graphics.Paint().apply { xfermode = null }
        c.drawBitmap(decoded, null, android.graphics.RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()), paint)
        decoded.recycle()
        bump()
    }
}

@Composable
fun InpaintCanvas(
    backgroundImageBitmap: ImageBitmap?,
    brushSize: Float,
    brushHardness: Float,
    onMaskChanged: (ByteArray?) -> Unit,
    modifier: Modifier = Modifier,
    externalMaskBytes: ByteArray? = null,  // auto-generated mask to load into canvas
) {
    // Shared painting state — survives fullscreen open/close
    val state = remember { InpaintState() }
    var showFullscreen by remember { mutableStateOf(false) }

    // When an external mask arrives (e.g. auto-body-mask), paint it onto the canvas.
    // key = size so we don't re-apply on recompose; we track the bytes reference.
    val prevExternal = remember { androidx.compose.runtime.mutableStateOf<ByteArray?>(null) }
    if (externalMaskBytes != null && externalMaskBytes !== prevExternal.value) {
        prevExternal.value = externalMaskBytes
        // maskCanvas is available after the canvas sizes itself; defer slightly
        androidx.compose.runtime.LaunchedEffect(externalMaskBytes) {
            kotlinx.coroutines.delay(50) // let canvas init if needed
            state.loadExternalMask(externalMaskBytes)
            state.export(onMaskChanged)
        }
    }

    if (showFullscreen) {
        FullscreenInpaintDialog(
            state = state,
            backgroundImageBitmap = backgroundImageBitmap,
            brushSize = brushSize,
            brushHardness = brushHardness,
            onMaskChanged = onMaskChanged,
            onDismiss = { showFullscreen = false },
        )
    }

    Column(modifier) {
        InpaintToolbar(
            state = state,
            onMaskChanged = onMaskChanged,
            onFullscreen = { showFullscreen = true },
            isFullscreen = false,
        )
        InpaintCanvasBody(
            state = state,
            backgroundImageBitmap = backgroundImageBitmap,
            brushSize = brushSize,
            brushHardness = brushHardness,
            onMaskChanged = onMaskChanged,
            zoomable = false,
            fixedHeight = 260.dp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Tap ⛶ for fullscreen with pinch-to-zoom for fine details",
            style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp),
        )
    }
}

@Composable
private fun FullscreenInpaintDialog(
    state: InpaintState,
    backgroundImageBitmap: ImageBitmap?,
    brushSize: Float,
    brushHardness: Float,
    onMaskChanged: (ByteArray?) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF070A14))
        ) {
            Column(Modifier.fillMaxSize()) {
                // Top bar
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0E1220))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Inpaint Mask  •  Pinch to zoom",
                        style = MaterialTheme.typography.titleSmall.copy(color = LocalAppColors.current.Br),
                    )
                    InpaintToolbar(
                        state = state,
                        onMaskChanged = onMaskChanged,
                        onFullscreen = onDismiss,
                        isFullscreen = true,
                    )
                }
                // Canvas fills remaining space — with zoom enabled
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    InpaintCanvasBody(
                        state = state,
                        backgroundImageBitmap = backgroundImageBitmap,
                        brushSize = brushSize,
                        brushHardness = brushHardness,
                        onMaskChanged = onMaskChanged,
                        zoomable = true,
                        fixedHeight = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun InpaintToolbar(
    state: InpaintState,
    onMaskChanged: (ByteArray?) -> Unit,
    onFullscreen: () -> Unit,
    isFullscreen: Boolean,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val eraseColor = if (state.isEraseMode) LocalAppColors.current.Ar else LocalAppColors.current.Ac
        OutlinedButton(
            onClick = { state.isEraseMode = !state.isEraseMode },
            modifier = Modifier.height(32.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, eraseColor),
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text(
                if (state.isEraseMode) "🧹 Erase" else "🖌️ Paint",
                style = MaterialTheme.typography.labelSmall.copy(color = eraseColor),
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = { state.undo(onMaskChanged) },
            modifier = Modifier.size(32.dp),
        ) { Icon(Icons.Default.Undo, "Undo", tint = LocalAppColors.current.Di) }
        IconButton(
            onClick = { state.clear(onMaskChanged) },
            modifier = Modifier.size(32.dp),
        ) { Icon(Icons.Default.Clear, "Clear", tint = LocalAppColors.current.Ar) }
        IconButton(
            onClick = onFullscreen,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                tint = LocalAppColors.current.Ac,
            )
        }
    }
}

@Composable
private fun InpaintCanvasBody(
    state: InpaintState,
    backgroundImageBitmap: ImageBitmap?,
    brushSize: Float,
    brushHardness: Float,
    onMaskChanged: (ByteArray?) -> Unit,
    zoomable: Boolean,
    fixedHeight: androidx.compose.ui.unit.Dp?,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    // Zoom / pan state
    var zoom  by remember { mutableStateOf(1f) }
    var panX  by remember { mutableStateOf(0f) }
    var panY  by remember { mutableStateOf(0f) }

    // Init / resize the mask bitmap when canvas size changes
    LaunchedEffect(canvasSize) {
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            val prev = state.bitmapState.bmp
            val bmp = android.graphics.Bitmap.createBitmap(
                canvasSize.width, canvasSize.height,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            android.graphics.Canvas(bmp).let { c ->
                if (prev != null) c.drawBitmap(prev, null,
                    android.graphics.RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()), null)
                state.maskCanvas = c
            }
            state.bitmapState = BitmapState(bmp)
        }
    }

    val baseModifier = if (fixedHeight != null)
        Modifier.fillMaxWidth().height(fixedHeight)
    else
        Modifier.fillMaxSize()

    Box(
        baseModifier
            .clip(RoundedCornerShape(if (fixedHeight != null) 10.dp else 0.dp))
            .border(
                if (fixedHeight != null) 1.dp else 0.dp,
                if (state.isEraseMode) LocalAppColors.current.Ar else LocalAppColors.current.Ac,
                RoundedCornerShape(10.dp),
            )
            .background(Color(0xFF0A0D18))
            .onSizeChanged { canvasSize = it }
            .pointerInput(brushSize, brushHardness, state.isEraseMode, zoomable) {
                if (zoomable) {
                    // Separate zoom detector
                    awaitEachGesture {
                        var prevZoom = zoom
                        var prevPanX = panX
                        var prevPanY = panY

                        // Track all pointers
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        var lastSingle = firstDown.position
                        var isDraw = true

                        do {
                            val event = awaitPointerEvent()
                            val pressedPtrs = event.changes.filter { it.pressed }

                            if (pressedPtrs.size >= 2) {
                                isDraw = false
                                // Pinch zoom + pan
                                val p1 = pressedPtrs[0].position
                                val p2 = pressedPtrs[1].position
                                val p1prev = pressedPtrs[0].previousPosition
                                val p2prev = pressedPtrs[1].previousPosition

                                val curDist  = sqrt(((p2.x - p1.x) * (p2.x - p1.x) + (p2.y - p1.y) * (p2.y - p1.y)).toDouble()).toFloat()
                                val prevDist = sqrt(((p2prev.x - p1prev.x) * (p2prev.x - p1prev.x) + (p2prev.y - p1prev.y) * (p2prev.y - p1prev.y)).toDouble()).toFloat()
                                if (prevDist > 0f) {
                                    val scaleDelta = curDist / prevDist
                                    zoom = (zoom * scaleDelta).coerceIn(0.5f, 8f)
                                }
                                // Pan from centroid
                                val curMid  = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                                val prevMid = Offset((p1prev.x + p2prev.x) / 2f, (p1prev.y + p2prev.y) / 2f)
                                panX += curMid.x - prevMid.x
                                panY += curMid.y - prevMid.y
                                event.changes.forEach { it.consume() }
                            } else if (pressedPtrs.size == 1 && isDraw) {
                                val change = pressedPtrs[0]
                                val pos = change.position
                                if (pos == firstDown.position && change == firstDown) {
                                    // Drag start
                                    state.saveUndoSnapshot()
                                }
                                // Map screen coords → canvas coords via inverse transform
                                val cx = canvasSize.width / 2f
                                val cy = canvasSize.height / 2f
                                val canvasX = (pos.x - panX - cx) / zoom + cx
                                val canvasY = (pos.y - panY - cy) / zoom + cy
                                val prevPos = change.previousPosition
                                val prevCanvasX = (prevPos.x - panX - cx) / zoom + cx
                                val prevCanvasY = (prevPos.y - panY - cy) / zoom + cy
                                // Interpolate strokes
                                val dist = sqrt(((canvasX - prevCanvasX) * (canvasX - prevCanvasX) + (canvasY - prevCanvasY) * (canvasY - prevCanvasY)).toDouble()).toFloat()
                                val step = (brushSize / zoom) * 0.3f
                                val steps = (dist / step.coerceAtLeast(0.5f)).toInt().coerceAtLeast(1)
                                for (i in 0..steps) {
                                    val t = i.toFloat() / steps
                                    state.drawStroke(
                                        prevCanvasX + (canvasX - prevCanvasX) * t,
                                        prevCanvasY + (canvasY - prevCanvasY) * t,
                                        brushSize / zoom,
                                        state.isEraseMode, brushHardness,
                                    )
                                }
                                lastSingle = pos
                                state.bump()
                                change.consume()
                            }
                        } while (pressedPtrs.isNotEmpty())

                        if (isDraw) state.export(onMaskChanged)
                    }
                } else {
                    // Non-zoomable: simple drag detection
                    var lastPos: Offset? = null
                    detectDragGestures(
                        onDragStart = { offset ->
                            state.saveUndoSnapshot()
                            state.drawStroke(offset.x, offset.y, brushSize, state.isEraseMode, brushHardness)
                            lastPos = offset
                            state.bump()
                        },
                        onDrag = { change, _ ->
                            val cur = change.position
                            val prev = lastPos
                            if (prev != null) {
                                val dist = (cur - prev).getDistance()
                                val step = brushSize * 0.25f
                                val steps = (dist / step.coerceAtLeast(0.5f)).toInt().coerceAtLeast(1)
                                for (i in 0..steps) {
                                    val t = i.toFloat() / steps
                                    state.drawStroke(prev.x + (cur.x - prev.x) * t, prev.y + (cur.y - prev.y) * t, brushSize, state.isEraseMode, brushHardness)
                                }
                            } else {
                                state.drawStroke(cur.x, cur.y, brushSize, state.isEraseMode, brushHardness)
                            }
                            lastPos = cur
                            state.bump()
                            change.consume()
                        },
                        onDragEnd = { lastPos = null; state.export(onMaskChanged) },
                    )
                }
            }
    ) {
        // Apply zoom+pan transform to the visual layers only
        val transformMod = if (zoomable) Modifier.graphicsLayer {
            scaleX = zoom; scaleY = zoom
            translationX = panX; translationY = panY
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
        } else Modifier

        // Background image
        if (backgroundImageBitmap != null) {
            Canvas(transformMod.fillMaxSize()) {
                drawImage(backgroundImageBitmap, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()))
            }
        }

        // Mask overlay (blue tint)
        val bmp = state.bitmapState.bmp
        @Suppress("UNUSED_VARIABLE") val _ver = state.bitmapState.version
        if (bmp != null) {
            Canvas(transformMod.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                    canvas.drawImageRect(
                        image     = bmp.asImageBitmap(),
                        dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                        dstSize   = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                        paint     = Paint().apply {
                            colorFilter = ColorFilter.tint(Color(0x885B8CFF), BlendMode.SrcIn)
                        },
                    )
                }
            }
        }

        if (bmp == null) {
            Text(
                if (zoomable) "Draw mask — pinch to zoom, 2-finger drag to pan" else "Draw the area to inpaint",
                Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Mu),
            )
        }

        // Status line (bottom-end)
        val statusText = buildString {
            append(if (state.isEraseMode) "🧹" else "🖌")
            append(" ⌀ ${brushSize.toInt()}px")
            if (zoomable && zoom != 1f) append("  ×${"%.1f".format(zoom)}")
        }
        Text(
            statusText,
            Modifier.align(Alignment.BottomEnd).padding(6.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (state.isEraseMode) LocalAppColors.current.Ar else LocalAppColors.current.Ac,
            ),
        )

        // Reset zoom button (fullscreen only)
        if (zoomable && zoom != 1f) {
            TextButton(
                onClick = { zoom = 1f; panX = 0f; panY = 0f },
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("Reset zoom", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, fontSize = 9.sp))
            }
        }
    }
}
