package com.gymapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.WorkoutWithSets
import com.gymapp.domain.WorkoutMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Un punto por sesión finalizada: peso máximo y mejor 1RM de un ejercicio. */
data class ProgressPoint(
    val label: String,
    val maxWeightKg: Double,
    val e1rmKg: Double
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
    dateFormat: SimpleDateFormat
): List<ProgressPoint> =
    workouts
        .asReversed()
        .mapNotNull { workoutWithSets ->
            val valid = workoutWithSets.sets.filter {
                it.exerciseId == exerciseId && it.isCompleted && it.isWorkingSet() && it.weightKg > 0.0
            }
            if (valid.isEmpty()) {
                null
            } else {
                ProgressPoint(
                    label = dateFormat.format(
                        Date(workoutWithSets.workout.finishedAt ?: workoutWithSets.workout.startedAt)
                    ),
                    maxWeightKg = valid.maxOf { it.weightKg },
                    e1rmKg = valid.maxOf { WorkoutMath.effectiveRmKg(it) }
                )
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

    val maxVal = points.maxOf { maxOf(it.maxWeightKg, it.e1rmKg) }.coerceAtLeast(1.0)
    val minVal = (points.minOf { minOf(it.maxWeightKg, it.e1rmKg) } * 0.85).coerceAtLeast(0.0)
    val range = (maxVal - minVal).coerceAtLeast(1.0)
    val weightColor = MaterialTheme.colorScheme.primary
    val rmColor = GymColors.CompletedGreen
    val gridColor = GymColors.Border
    val latest = points.last()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (isEs) "Peso: ${WorkoutMath.formatWeight(latest.maxWeightKg)} kg" else "Weight: ${WorkoutMath.formatWeight(latest.maxWeightKg)} kg",
                style = MaterialTheme.typography.bodySmall,
                color = weightColor,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "1RM: ${WorkoutMath.formatWeight(latest.e1rmKg)} kg",
                style = MaterialTheme.typography.bodySmall,
                color = rmColor,
                fontWeight = FontWeight.SemiBold
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            val insetX = 8.dp.toPx()
            val insetY = 8.dp.toPx()
            val chartW = (size.width - insetX * 2).coerceAtLeast(1f)
            val chartH = (size.height - insetY * 2).coerceAtLeast(1f)

            fun xFor(index: Int): Float =
                if (points.size == 1) size.width / 2f else insetX + chartW * index / (points.size - 1).toFloat()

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

            val weightPath = Path()
            val rmPath = Path()
            points.forEachIndexed { index, point ->
                val x = xFor(index)
                val yWeight = yFor(point.maxWeightKg)
                val yRm = yFor(point.e1rmKg)
                if (index == 0) {
                    weightPath.moveTo(x, yWeight)
                    rmPath.moveTo(x, yRm)
                } else {
                    weightPath.lineTo(x, yWeight)
                    rmPath.lineTo(x, yRm)
                }
            }
            if (points.size > 1) {
                drawPath(
                    path = weightPath,
                    color = weightColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = rmPath,
                    color = rmColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            points.forEachIndexed { index, point ->
                val x = xFor(index)
                drawCircle(color = GymColors.Surface, radius = 4.5.dp.toPx(), center = Offset(x, yFor(point.e1rmKg)))
                drawCircle(color = rmColor, radius = 3.dp.toPx(), center = Offset(x, yFor(point.e1rmKg)))
                drawCircle(color = GymColors.Surface, radius = 5.dp.toPx(), center = Offset(x, yFor(point.maxWeightKg)))
                drawCircle(color = weightColor, radius = 3.5.dp.toPx(), center = Offset(x, yFor(point.maxWeightKg)))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
            Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = GymColors.TextSecondary)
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
