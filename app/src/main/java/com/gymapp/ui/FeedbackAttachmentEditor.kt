package com.gymapp.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class FeedbackGenericScreen(
    val key: String,
    val labelEs: String,
    val labelEn: String,
    val assetFile: String
) {
    HOME("home", "Panel principal", "Home", "home.jpg"),
    WORKOUT("workout", "Sesión activa", "Active workout", "workout.jpg"),
    REST("rest", "Descanso", "Rest timer", "rest.jpg"),
    ROUTINES("routines", "Rutinas", "Routines", "routines.jpg"),
    HISTORY("history", "Historial y gráficos", "History & charts", "history.jpg"),
    SETTINGS("settings", "Ajustes", "Settings", "settings.jpg");

    fun label(isEs: Boolean): String = if (isEs) labelEs else labelEn
    fun assetPath(): String = "feedback_screens/$assetFile"
}

enum class AnnotationMode { ZONE, DRAW }

enum class AnnotationColor(val argb: Int) {
    RED(0xFFEF4444.toInt()),
    AMBER(0xFFF59E0B.toInt()),
    GREEN(0xFF22C55E.toInt());

    fun composeColor(): Color = Color(argb)
}

data class NormalizedPoint(val x: Float, val y: Float)

data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun normalized(): NormalizedRect = NormalizedRect(
        left = min(left, right).coerceIn(0f, 1f),
        top = min(top, bottom).coerceIn(0f, 1f),
        right = max(left, right).coerceIn(0f, 1f),
        bottom = max(top, bottom).coerceIn(0f, 1f)
    )

    fun isMeaningful(): Boolean {
        val n = normalized()
        return (n.right - n.left) >= 0.02f && (n.bottom - n.top) >= 0.02f
    }
}

sealed interface AnnotationElement {
    val color: AnnotationColor

    data class Zone(val rect: NormalizedRect, override val color: AnnotationColor) : AnnotationElement
    data class StrokePath(val points: List<NormalizedPoint>, override val color: AnnotationColor) : AnnotationElement
}

data class FeedbackAttachmentDraft(
    val filePath: String,
    val genericScreen: String = "",
    val zoneSummary: String = ""
)

sealed interface FeedbackAttachmentSource {
    data class GenericScreen(val screen: FeedbackGenericScreen) : FeedbackAttachmentSource
    data class UserUri(val uri: Uri) : FeedbackAttachmentSource
}

object FeedbackAnnotationSummary {
    fun build(
        genericScreenLabel: String?,
        zones: List<NormalizedRect>,
        strokeCount: Int,
        isEs: Boolean = true
    ): String {
        val parts = mutableListOf<String>()
        genericScreenLabel?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        if (zones.isNotEmpty()) {
            val formatted = zones.take(3).joinToString("; ") { raw ->
                val z = raw.normalized()
                val l = (z.left * 100f).roundToInt()
                val t = (z.top * 100f).roundToInt()
                val r = (z.right * 100f).roundToInt()
                val b = (z.bottom * 100f).roundToInt()
                "$l%,$t%–$r%,$b%"
            }
            val zoneLabel = if (isEs) {
                if (zones.size == 1) "1 zona ($formatted)" else "${zones.size} zonas ($formatted)"
            } else {
                if (zones.size == 1) "1 zone ($formatted)" else "${zones.size} zones ($formatted)"
            }
            parts.add(zoneLabel)
        }
        if (strokeCount > 0) {
            parts.add(
                if (isEs) {
                    if (strokeCount == 1) "1 trazo" else "$strokeCount trazos"
                } else {
                    if (strokeCount == 1) "1 stroke" else "$strokeCount strokes"
                }
            )
        }
        return parts.joinToString(" · ")
    }
}

@Composable
fun GenericScreenPickerDialog(
    isEs: Boolean,
    onSelect: (FeedbackGenericScreen) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = {
            Text(
                if (isEs) "Elegí la pantalla del error" else "Choose the screen with the bug",
                color = GymColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                contentPadding = PaddingValues(4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(FeedbackGenericScreen.entries) { screen ->
                    val thumb by produceState<ImageBitmap?>(initialValue = null, key1 = screen) {
                        value = withContext(Dispatchers.IO) {
                            runCatching {
                                context.assets.open(screen.assetPath()).use { stream ->
                                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                                }
                            }.getOrNull()
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = GymColors.SurfaceVariant),
                        border = BorderStroke(1.dp, GymColors.Border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(screen) }
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(9f / 16f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(GymColors.Background),
                                contentAlignment = Alignment.Center
                            ) {
                                thumb?.let { bmp ->
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = screen.label(isEs),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Text(
                                text = screen.label(isEs),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = GymColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEs) "Cancelar" else "Cancel")
            }
        }
    )
}

@Composable
fun ImageAnnotatorDialog(
    source: FeedbackAttachmentSource,
    isEs: Boolean,
    onDone: (FeedbackAttachmentDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loadedBitmap by produceState<Bitmap?>(initialValue = null, key1 = source) {
        value = withContext(Dispatchers.IO) { loadScaledBitmap(context, source, maxEdgePx = 1280) }
    }

    var mode by remember { mutableStateOf(AnnotationMode.ZONE) }
    var color by remember { mutableStateOf(AnnotationColor.RED) }
    val elements = remember { mutableStateListOf<AnnotationElement>() }
    var draftZone by remember { mutableStateOf<NormalizedRect?>(null) }
    var draftStroke by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = GymColors.Background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEs) "Marcar zona o dibujar" else "Mark zone or draw",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GymColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(enabled = !saving, onClick = onDismiss) {
                        Text(if (isEs) "Cancelar" else "Cancel")
                    }
                    Button(
                        enabled = !saving && loadedBitmap != null,
                        onClick = {
                            val bmp = loadedBitmap ?: return@Button
                            saving = true
                            val snapshot = elements.toList()
                            scope.launch {
                                val savedFile = withContext(Dispatchers.IO) {
                                    renderAndSaveAnnotatedJpeg(context, bmp, snapshot)
                                }
                                saving = false
                                if (savedFile == null) {
                                    loadError = if (isEs) "No se pudo guardar la captura." else "Could not save screenshot."
                                } else {
                                    val genericKey = (source as? FeedbackAttachmentSource.GenericScreen)?.screen?.key.orEmpty()
                                    val screenLabel = (source as? FeedbackAttachmentSource.GenericScreen)?.screen?.label(isEs)
                                    val zones = snapshot.filterIsInstance<AnnotationElement.Zone>().map { it.rect }
                                    val strokes = snapshot.count { it is AnnotationElement.StrokePath }
                                    val summary = FeedbackAnnotationSummary.build(
                                        genericScreenLabel = screenLabel,
                                        zones = zones,
                                        strokeCount = strokes,
                                        isEs = isEs
                                    )
                                    onDone(
                                        FeedbackAttachmentDraft(
                                            filePath = savedFile.absolutePath,
                                            genericScreen = genericKey,
                                            zoneSummary = summary
                                        )
                                    )
                                }
                            }
                        }
                    ) {
                        Text(if (saving) (if (isEs) "Guardando…" else "Saving…") else (if (isEs) "Listo" else "Done"))
                    }
                }

                // Controls bar: Mode + Color + Undo/Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = mode == AnnotationMode.ZONE,
                        onClick = { mode = AnnotationMode.ZONE },
                        label = { Text(if (isEs) "Zona" else "Zone") }
                    )
                    FilterChip(
                        selected = mode == AnnotationMode.DRAW,
                        onClick = { mode = AnnotationMode.DRAW },
                        label = { Text(if (isEs) "Dibujar" else "Draw") }
                    )
                    Spacer(Modifier.weight(1f))
                    AnnotationColor.entries.forEach { c ->
                        val selected = color == c
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c.composeColor())
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else GymColors.Border,
                                    shape = CircleShape
                                )
                                .clickable { color = c }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (mode == AnnotationMode.ZONE) {
                            if (isEs) "Arrastrá para encerrar la zona del error" else "Drag to highlight the problem area"
                        } else {
                            if (isEs) "Dibujá libremente sobre la imagen" else "Draw freely on the image"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = GymColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = elements.isNotEmpty() && !saving,
                        onClick = { if (elements.isNotEmpty()) elements.removeAt(elements.lastIndex) }
                    ) {
                        Text(if (isEs) "Deshacer" else "Undo")
                    }
                    TextButton(
                        enabled = elements.isNotEmpty() && !saving,
                        onClick = { elements.clear() }
                    ) {
                        Text(if (isEs) "Limpiar" else "Clear")
                    }
                }

                loadError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GymColors.Surface),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = loadedBitmap
                    if (bmp == null) {
                        Text(
                            text = if (isEs) "Cargando imagen…" else "Loading image…",
                            color = GymColors.TextSecondary
                        )
                    } else {
                        val density = LocalDensity.current
                        val maxW = with(density) { maxWidth.toPx() }
                        val maxH = with(density) { maxHeight.toPx() }
                        val scale = min(maxW / bmp.width.toFloat(), maxH / bmp.height.toFloat()).coerceAtLeast(0.01f)
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val offsetX = (maxW - drawW) / 2f
                        val offsetY = (maxH - drawH) / 2f
                        val imageBmp = remember(bmp) { bmp.asImageBitmap() }

                        fun toNorm(pos: Offset): NormalizedPoint = NormalizedPoint(
                            x = ((pos.x - offsetX) / drawW).coerceIn(0f, 1f),
                            y = ((pos.y - offsetY) / drawH).coerceIn(0f, 1f)
                        )

                        ComposeCanvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(mode, color, drawW, drawH) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val p = toNorm(start)
                                            if (mode == AnnotationMode.ZONE) {
                                                draftZone = NormalizedRect(p.x, p.y, p.x, p.y)
                                                draftStroke = emptyList()
                                            } else {
                                                draftStroke = listOf(p)
                                                draftZone = null
                                            }
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val p = toNorm(change.position)
                                            if (mode == AnnotationMode.ZONE) {
                                                draftZone = draftZone?.copy(right = p.x, bottom = p.y)
                                            } else {
                                                draftStroke = draftStroke + p
                                            }
                                        },
                                        onDragEnd = {
                                            if (mode == AnnotationMode.ZONE) {
                                                draftZone?.takeIf { it.isMeaningful() }?.let {
                                                    elements.add(AnnotationElement.Zone(it.normalized(), color))
                                                }
                                                draftZone = null
                                            } else {
                                                if (draftStroke.size >= 2) {
                                                    elements.add(AnnotationElement.StrokePath(draftStroke, color))
                                                }
                                                draftStroke = emptyList()
                                            }
                                        },
                                        onDragCancel = {
                                            draftZone = null
                                            draftStroke = emptyList()
                                        }
                                    )
                                }
                        ) {
                            drawImage(
                                image = imageBmp,
                                dstOffset = androidx.compose.ui.unit.IntOffset(offsetX.roundToInt(), offsetY.roundToInt()),
                                dstSize = androidx.compose.ui.unit.IntSize(drawW.roundToInt(), drawH.roundToInt())
                            )
                            val strokePx = 4.dp.toPx()

                            fun drawZoneElement(rect: NormalizedRect, col: Color) {
                                val r = rect.normalized()
                                val left = offsetX + r.left * drawW
                                val top = offsetY + r.top * drawH
                                val w = (r.right - r.left) * drawW
                                val h = (r.bottom - r.top) * drawH
                                drawRect(
                                    color = col.copy(alpha = 0.22f),
                                    topLeft = Offset(left, top),
                                    size = Size(w, h)
                                )
                                drawRect(
                                    color = col,
                                    topLeft = Offset(left, top),
                                    size = Size(w, h),
                                    style = Stroke(width = strokePx)
                                )
                            }

                            fun drawStrokeElement(pts: List<NormalizedPoint>, col: Color) {
                                if (pts.size < 2) return
                                val path = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(offsetX + pts[0].x * drawW, offsetY + pts[0].y * drawH)
                                    for (i in 1 until pts.size) {
                                        lineTo(offsetX + pts[i].x * drawW, offsetY + pts[i].y * drawH)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = col,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            elements.forEach { el ->
                                when (el) {
                                    is AnnotationElement.Zone -> drawZoneElement(el.rect, el.color.composeColor())
                                    is AnnotationElement.StrokePath -> drawStrokeElement(el.points, el.color.composeColor())
                                }
                            }
                            draftZone?.let { drawZoneElement(it, color.composeColor()) }
                            if (draftStroke.size >= 2) {
                                drawStrokeElement(draftStroke, color.composeColor())
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadScaledBitmap(context: Context, source: FeedbackAttachmentSource, maxEdgePx: Int): Bitmap? {
    val rawBytes = when (source) {
        is FeedbackAttachmentSource.GenericScreen -> runCatching {
            context.assets.open(source.screen.assetPath()).use { it.readBytes() }
        }.getOrNull()
        is FeedbackAttachmentSource.UserUri -> runCatching {
            context.contentResolver.openInputStream(source.uri)?.use { it.readBytes() }
        }.getOrNull()
    } ?: return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    var longest = max(bounds.outWidth, bounds.outHeight)
    while (longest / sampleSize > maxEdgePx * 2) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts) ?: return null
    return scaleBitmapToMaxEdge(decoded, maxEdgePx)
}

private fun scaleBitmapToMaxEdge(bitmap: Bitmap, maxEdgePx: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    val longest = max(w, h)
    if (longest <= maxEdgePx) return bitmap
    val ratio = maxEdgePx.toFloat() / longest.toFloat()
    val targetW = (w * ratio).roundToInt().coerceAtLeast(1)
    val targetH = (h * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
}

private fun renderAndSaveAnnotatedJpeg(
    context: Context,
    sourceBitmap: Bitmap,
    elements: List<AnnotationElement>
): File? = runCatching {
    val rendered = scaleBitmapToMaxEdge(sourceBitmap, maxEdgePx = 900)
        .copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(rendered)
    val w = rendered.width.toFloat()
    val h = rendered.height.toFloat()
    val strokeWidth = (max(w, h) * 0.008f).coerceIn(4f, 10f)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    for (el in elements) {
        when (el) {
            is AnnotationElement.Zone -> {
                val r = el.rect.normalized()
                val rectF = RectF(r.left * w, r.top * h, r.right * w, r.bottom * h)
                fillPaint.color = (el.color.argb and 0x00FFFFFF) or 0x38000000
                strokePaint.color = el.color.argb
                canvas.drawRect(rectF, fillPaint)
                canvas.drawRect(rectF, strokePaint)
            }
            is AnnotationElement.StrokePath -> {
                if (el.points.size < 2) continue
                strokePaint.color = el.color.argb
                val path = Path().apply {
                    moveTo(el.points[0].x * w, el.points[0].y * h)
                    for (i in 1 until el.points.size) {
                        lineTo(el.points[i].x * w, el.points[i].y * h)
                    }
                }
                canvas.drawPath(path, strokePaint)
            }
        }
    }

    val jpegBytes = compressJpegWithinLimit(rendered, maxBytes = 120 * 1024)
    val dir = File(context.filesDir, "feedback_attachments").apply { mkdirs() }
    val outFile = File(dir, "draft_${UUID.randomUUID()}.jpg")
    outFile.writeBytes(jpegBytes)
    outFile
}.getOrNull()

internal fun compressJpegWithinLimit(bitmap: Bitmap, maxBytes: Int = 120 * 1024): ByteArray {
    var current = scaleBitmapToMaxEdge(bitmap, 900)
    val qualities = listOf(75, 60, 45, 35)
    for (q in qualities) {
        val out = ByteArrayOutputStream()
        current.compress(Bitmap.CompressFormat.JPEG, q, out)
        val bytes = out.toByteArray()
        if (bytes.size <= maxBytes) return bytes
    }
    current = scaleBitmapToMaxEdge(current, 600)
    val out = ByteArrayOutputStream()
    current.compress(Bitmap.CompressFormat.JPEG, 45, out)
    return out.toByteArray()
}
