package com.gymapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.SessionContextTag
import com.gymapp.data.SessionNoteEntity
import com.gymapp.data.TagPolarity
import com.gymapp.data.WorkoutWithSets
import com.gymapp.domain.SessionComparison
import com.gymapp.domain.WorkoutMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Un punto por sesión finalizada: peso máximo, 1RM, RIR, orden y contexto. */
data class ProgressPoint(
    val label: String,
    val maxWeightKg: Double,
    val e1rmKg: Double,
    val avgRir: Double? = null,
    val rirAdjustedRmKg: Double = e1rmKg,
    val orderIndex: Int = 1,
    val orderChanged: Boolean = false,
    val contextTags: List<SessionContextTag> = emptyList(),
    val isOutlier: Boolean = false,
    val outlierExplained: Boolean = false,
    val inSuperset: Boolean = false
)

fun exerciseIdsWithWeightData(workouts: List<WorkoutWithSets>): List<Long> =
    workouts
        .flatMap { it.sets }
        .filter { it.isCompleted && it.isWorkingSet() && it.weightKg > 0.0 && it.reps > 0 }
        .map { it.exerciseId }
        .distinct()

fun progressPointsFor(
    workouts: List<WorkoutWithSets>,
    exerciseId: Long,
    dateFormat: SimpleDateFormat,
    sessionNotes: List<SessionNoteEntity> = emptyList()
): List<ProgressPoint> {
    var prevOrder: Int? = null
    val raw = workouts
        .asReversed()
        .mapNotNull { workoutWithSets ->
            val logged = workoutWithSets.sets.filter {
                it.exerciseId == exerciseId && it.isCompleted && it.isWorkingSet() && it.weightKg > 0.0
            }
            // Los drops no son un punto propio: el gráfico usa la serie padre (o el drop si no hay padre).
            val valid = logged.filterNot { it.isDropSet() }.ifEmpty { logged }
            if (valid.isEmpty()) {
                null
            } else {
                val order = SessionComparison.sessionOrder(workoutWithSets.sets)
                    .indexOf(exerciseId)
                    .let { if (it >= 0) it + 1 else 1 }
                val orderChanged = prevOrder != null && prevOrder != order
                prevOrder = order
                val rirs = valid.mapNotNull { WorkoutMath.effectiveRir(it) }
                val avgRir = if (rirs.isNotEmpty()) rirs.average() else null
                val rirAdj = valid.maxOf {
                    WorkoutMath.rirAdjustedOneRepMax(it.weightKg, it.reps, WorkoutMath.effectiveRir(it))
                }
                val tags = sessionNotes
                    .filter { it.workoutId == workoutWithSets.workout.id || it.logicalEpochDay == workoutWithSets.workout.logicalEpochDay }
                    .flatMap { SessionContextTag.parseCsv(it.tagsCsv) }
                    .distinct()
                ProgressPoint(
                    label = dateFormat.format(
                        Date(workoutWithSets.workout.finishedAt ?: workoutWithSets.workout.startedAt)
                    ),
                    maxWeightKg = valid.maxOf { it.weightKg },
                    e1rmKg = valid.maxOf { WorkoutMath.effectiveRmKg(it) },
                    avgRir = avgRir,
                    rirAdjustedRmKg = rirAdj,
                    orderIndex = order,
                    orderChanged = orderChanged,
                    contextTags = tags,
                    inSuperset = valid.any { !it.supersetGroupId.isNullOrBlank() }
                )
            }
        }
    val outlierFlags = WorkoutMath.detectOutliers(raw.map { it.rirAdjustedRmKg })
    return raw.mapIndexed { idx, pt ->
        val isOutlier = outlierFlags.getOrElse(idx) { false }
        val explained = isOutlier && (pt.orderChanged || pt.contextTags.any { it.polarity != TagPolarity.NEUTRAL })
        pt.copy(isOutlier = isOutlier, outlierExplained = explained)
    }
}

@Composable
fun ExerciseProgressChart(
    points: List<ProgressPoint>,
    isEs: Boolean,
    modifier: Modifier = Modifier,
    chartHeight: androidx.compose.ui.unit.Dp = 132.dp
) {
    if (points.isEmpty()) {
        Text(
            text = if (isEs) "Sin series con peso registradas." else "No weighted sets logged yet.",
            color = GymColors.TextSecondary,
            fontSize = 12.sp,
            modifier = modifier
        )
        return
    }

    var excludeOutliers by remember { mutableStateOf(false) }
    var hideSupersets by remember { mutableStateOf(false) }
    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }
    val hasOutliers = points.any { it.isOutlier || it.contextTags.isNotEmpty() || it.orderChanged }
    val hasSupersets = points.any { it.inSuperset }
    val visiblePoints = remember(points, excludeOutliers, hideSupersets) {
        points
            .filter { (!excludeOutliers || !it.isOutlier) && (!hideSupersets || !it.inSuperset) }
            .ifEmpty { points }
    }
    val weightedAvgRm = remember(visiblePoints) {
        var sumW = 0.0
        var sumVal = 0.0
        visiblePoints.forEach { pt ->
            val w = if (pt.isOutlier || pt.outlierExplained) 0.35 else 1.0
            sumW += w
            sumVal += pt.rirAdjustedRmKg * w
        }
        if (sumW > 0.0) sumVal / sumW else 0.0
    }

    val maxVal = visiblePoints.maxOf { maxOf(it.maxWeightKg, it.e1rmKg, it.rirAdjustedRmKg) }.coerceAtLeast(1.0)
    val minVal = (visiblePoints.minOf { minOf(it.maxWeightKg, it.e1rmKg, it.rirAdjustedRmKg) } * 0.85).coerceAtLeast(0.0)
    val range = (maxVal - minVal).coerceAtLeast(1.0)
    val weightColor = MaterialTheme.colorScheme.primary
    val rmColor = GymColors.CompletedGreen
    val outlierColor = GymColors.WarmupAmber
    val gridColor = GymColors.Border
    val latest = visiblePoints.last()
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (isEs) "Peso: ${WorkoutMath.formatWeight(latest.maxWeightKg)} kg" else "Weight: ${WorkoutMath.formatWeight(latest.maxWeightKg)} kg",
                style = MaterialTheme.typography.bodySmall,
                color = weightColor,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = (if (isEs) "1RM prom: " else "Avg 1RM: ") + "${WorkoutMath.formatWeight(weightedAvgRm)} kg",
                style = MaterialTheme.typography.bodySmall,
                color = rmColor,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (hasOutliers || hasSupersets) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasOutliers) {
                    item {
                        FilterChip(
                            selected = excludeOutliers,
                            onClick = {
                                excludeOutliers = !excludeOutliers
                                selectedIdx = null
                            },
                            label = {
                                Text(
                                    if (isEs) "Excluir casos borde / outliers" else "Exclude edge cases / outliers",
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
                if (hasSupersets) {
                    item {
                        FilterChip(
                            selected = hideSupersets,
                            onClick = {
                                hideSupersets = !hideSupersets
                                selectedIdx = null
                            },
                            label = {
                                Text(
                                    if (isEs) "Ocultar superseries" else "Hide supersets",
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(visiblePoints) {
                    detectTapGestures { offset ->
                        if (visiblePoints.isEmpty()) return@detectTapGestures
                        val insetX = 8.dp.toPx()
                        val chartW = (size.width - insetX * 2).coerceAtLeast(1f)
                        val nearest = visiblePoints.indices.minByOrNull { idx ->
                            val x = if (visiblePoints.size == 1) size.width / 2f else insetX + chartW * idx / (visiblePoints.size - 1).toFloat()
                            abs(x - offset.x)
                        }
                        selectedIdx = nearest
                    }
                }
        ) {
            val insetX = 8.dp.toPx()
            val insetY = 8.dp.toPx()
            val chartW = (size.width - insetX * 2).coerceAtLeast(1f)
            val chartH = (size.height - insetY * 2).coerceAtLeast(1f)

            fun xFor(index: Int): Float =
                if (visiblePoints.size == 1) size.width / 2f else insetX + chartW * index / (visiblePoints.size - 1).toFloat()

            fun yFor(value: Double): Float {
                val norm = ((value - minVal) / range).toFloat().coerceIn(0f, 1f)
                return insetY + chartH * (1f - norm)
            }

            repeat(3) { line ->
                val y = insetY + chartH * line / 2f
                drawLine(
                    color = gridColor,
                    start = Offset(insetX, y),
                    end = Offset(size.width - insetX, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            for (i in 1 until visiblePoints.size) {
                val prev = visiblePoints[i - 1]
                val curr = visiblePoints[i]
                val isConditioned = prev.isOutlier || curr.isOutlier || curr.outlierExplained
                drawLine(
                    color = if (isConditioned) outlierColor else weightColor,
                    start = Offset(xFor(i - 1), yFor(prev.maxWeightKg)),
                    end = Offset(xFor(i), yFor(curr.maxWeightKg)),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = if (isConditioned) dashEffect else null
                )
                drawLine(
                    color = if (isConditioned) outlierColor else rmColor,
                    start = Offset(xFor(i - 1), yFor(prev.rirAdjustedRmKg)),
                    end = Offset(xFor(i), yFor(curr.rirAdjustedRmKg)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = if (isConditioned) dashEffect else null
                )
            }
            visiblePoints.forEachIndexed { index, point ->
                val x = xFor(index)
                val dotColor = when {
                    point.inSuperset -> GymColors.SupersetViolet
                    point.isOutlier || point.outlierExplained -> outlierColor
                    else -> rmColor
                }
                val wDotColor = when {
                    point.inSuperset -> GymColors.SupersetViolet
                    point.isOutlier || point.outlierExplained -> outlierColor
                    else -> weightColor
                }
                drawCircle(color = GymColors.Surface, radius = 4.5.dp.toPx(), center = Offset(x, yFor(point.rirAdjustedRmKg)))
                drawCircle(color = dotColor, radius = 3.dp.toPx(), center = Offset(x, yFor(point.rirAdjustedRmKg)))
                drawCircle(color = GymColors.Surface, radius = 5.dp.toPx(), center = Offset(x, yFor(point.maxWeightKg)))
                drawCircle(
                    color = wDotColor,
                    radius = 3.5.dp.toPx(),
                    center = Offset(x, yFor(point.maxWeightKg))
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(visiblePoints.first().label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
            Text(visiblePoints.last().label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
        }
        selectedIdx?.let { idx ->
            visiblePoints.getOrNull(idx)?.let { pt ->
                Surface(color = GymColors.SurfaceVariant, shape = MaterialTheme.shapes.small) {
                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val rirTxt = pt.avgRir?.let { String.format(Locale.US, "RIR %.1f", it) } ?: "RIR -"
                        Text(
                            "${pt.label} • ${WorkoutMath.formatWeight(pt.maxWeightKg)} kg • 1RM adj ${WorkoutMath.formatWeight(pt.rirAdjustedRmKg)} kg",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GymColors.TextPrimary
                        )
                        val orderTxt = if (pt.orderChanged) (if (isEs) "Orden #${pt.orderIndex} (cambió)" else "Order #${pt.orderIndex} (changed)") else (if (isEs) "Orden #${pt.orderIndex}" else "Order #${pt.orderIndex}")
                        val ssTxt = if (pt.inSuperset) (if (isEs) "Superserie" else "Superset") else null
                        val tagsTxt = pt.contextTags.joinToString(", ") { it.label(if (isEs) AppLanguage.ES else AppLanguage.EN) }
                        Text(
                            listOfNotNull(rirTxt, orderTxt, ssTxt, tagsTxt.takeIf { it.isNotBlank() }).joinToString(" • "),
                            fontSize = 11.sp,
                            color = when {
                                pt.inSuperset -> GymColors.SupersetViolet
                                pt.isOutlier -> outlierColor
                                else -> GymColors.TextSecondary
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Selector + gráficos de los ejercicios de una rutina. */
@Composable
fun ExerciseChartsDialog(
    title: String,
    exercises: List<ExerciseEntity>,
    workouts: List<WorkoutWithSets>,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val isEs = language == AppLanguage.ES
    val dateFormat = remember { SimpleDateFormat("d/M", Locale.getDefault()) }
    val withData = remember(exercises, workouts) {
        val ids = exerciseIdsWithWeightData(workouts).toSet()
        exercises.filter { it.id in ids }
    }
    val selectable = withData.ifEmpty { exercises }
    val selectedIds = remember(selectable) {
        mutableStateListOf<Long>().apply { selectable.firstOrNull()?.let { add(it.id) } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text(title, color = GymColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectable.isEmpty()) {
                    Text(
                        text = if (isEs) "Esta rutina no tiene ejercicios." else "This routine has no exercises.",
                        color = GymColors.TextSecondary
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectable, key = { it.id }) { exercise ->
                            FilterChip(
                                selected = exercise.id in selectedIds,
                                onClick = {
                                    if (exercise.id in selectedIds) {
                                        selectedIds.remove(exercise.id)
                                    } else {
                                        selectedIds.add(exercise.id)
                                    }
                                },
                                label = { Text(exercise.displayName(language)) }
                            )
                        }
                    }
                    if (selectedIds.isEmpty()) {
                        Text(
                            text = if (isEs) "Elegí uno o más ejercicios." else "Pick one or more exercises.",
                            color = GymColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(selectable.filter { it.id in selectedIds }, key = { it.id }) { exercise ->
                            Text(
                                text = exercise.displayName(language),
                                color = GymColors.Primary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            ExerciseProgressChart(
                                points = progressPointsFor(workouts, exercise.id, dateFormat),
                                isEs = isEs,
                                chartHeight = 110.dp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cerrar" else "Close") }
        }
    )
}
