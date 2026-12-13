package com.gymapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.SetType
import com.gymapp.data.WorkoutWithSets
import com.gymapp.domain.PatternCoverage
import com.gymapp.domain.SessionComparison
import com.gymapp.domain.VolumeCalculator
import com.gymapp.domain.VolumeFunFacts
import com.gymapp.domain.WorkoutMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(state: GymUiState) {
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d • HH:mm", Locale.getDefault()) }
    val shortDate = remember { SimpleDateFormat("d/M", Locale.getDefault()) }
    val lang = state.language
    val isEs = lang == AppLanguage.ES

    val exercisesWithData = remember(state.completedWorkouts, state.exerciseMap) {
        exerciseIdsWithWeightData(state.completedWorkouts).mapNotNull { state.exerciseMap[it] }
    }
    val selectedChartIds = remember(exercisesWithData) {
        mutableStateListOf<Long>().apply { exercisesWithData.firstOrNull()?.let { add(it.id) } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Récords (WP7)
        if (state.bestPrByExercise.isNotEmpty()) {
            item {
                val records = state.bestPrByExercise.entries
                    .sortedByDescending { it.value }
                    .mapNotNull { (id, rm) -> state.exerciseMap[id]?.let { it to rm } }
                    .take(5)
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isEs) "Récords" else "Records",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        records.forEach { (exercise, rm) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    exercise.displayName(lang),
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "1RM " + WorkoutMath.formatWeight(rm) + " kg",
                                    modifier = Modifier.padding(start = 8.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GymColors.CompletedGreen
                                )
                            }
                        }
                        if (state.preferences.celebrationsEnabled) {
                            val totalVolume = state.completedWorkouts.sumOf { WorkoutMath.totalVolumeKg(it.sets) }
                            VolumeFunFacts.describe(totalVolume, lang)?.let { fact ->
                                Text(
                                    text = fact,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GymColors.CompletedGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        if (exercisesWithData.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isEs) "Progreso de Pesos y 1RM" else "Weight & 1RM Progression",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(exercisesWithData, key = { it.id }) { ex ->
                                FilterChip(
                                    selected = ex.id in selectedChartIds,
                                    onClick = {
                                        if (ex.id in selectedChartIds) {
                                            selectedChartIds.remove(ex.id)
                                        } else {
                                            selectedChartIds.add(ex.id)
                                        }
                                    },
                                    label = { Text(ex.displayName(lang)) }
                                )
                            }
                        }
                        if (selectedChartIds.isEmpty()) {
                            Text(
                                text = if (isEs) "Elegí uno o más ejercicios para ver su progreso." else "Pick one or more exercises to see progress.",
                                color = GymColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        exercisesWithData.filter { it.id in selectedChartIds }.forEach { ex ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ex.displayName(lang),
                                    color = GymColors.Primary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                ExerciseProgressChart(
                                    points = progressPointsFor(state.completedWorkouts, ex.id, shortDate, state.sessionNotes),
                                    isEs = isEs
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.completedWorkouts.isEmpty()) {
            item {
                Text(
                    text = if (isEs) {
                        "Todavía no hay entrenamientos guardados. Finalizá una sesión para ver tu historial, volumen y gráficos."
                    } else {
                        "No completed workouts yet. Finish a workout to see your history, volume and charts."
                    },
                    color = GymColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            items(state.completedWorkouts, key = { it.workout.id }) { item ->
                HistoryWorkoutCard(
                    item = item,
                    language = lang,
                    exerciseMap = state.exerciseMap,
                    dateFormat = dateFormat
                )
            }
        }
    }
}

@Composable
private fun HistoryWorkoutCard(
    item: WorkoutWithSets,
    language: AppLanguage,
    exerciseMap: Map<Long, ExerciseEntity>,
    dateFormat: SimpleDateFormat
) {
    val isEs = language == AppLanguage.ES
    var expanded by remember { mutableStateOf(false) }
    val workout = item.workout
    val durationSec = ((workout.finishedAt ?: workout.startedAt) - workout.startedAt) / 1000L
    val summary = remember(item.sets, exerciseMap) {
        VolumeCalculator.computeSessionVolume(item.sets, exerciseMap)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GymColors.Surface),
        border = BorderStroke(1.dp, GymColors.Border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workout.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GymColors.TextPrimary
                    )
                    Text(
                        text = dateFormat.format(Date(workout.finishedAt ?: workout.startedAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymColors.TextSecondary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = GymColors.TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${WorkoutMath.formatDuration(durationSec)} • ${summary.workingSetsCount} ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(summary.totalVolumeKg)} kg",
                color = GymColors.Primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (summary.byMuscle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = summary.byMuscle.values
                        .sortedByDescending { it.effectiveSets }
                        .joinToString(" • ") { "${it.muscle.label(language)}: ${WorkoutMath.formatWeight(it.effectiveSets)}s" },
                    color = GymColors.TextSecondary,
                    fontSize = 11.sp
                )
            }

            if (workout.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = workout.notes,
                    color = GymColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            if (expanded && item.sets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = GymColors.Border)
                Spacer(modifier = Modifier.height(8.dp))

                val groupedByExercise = item.sets.groupBy { it.exerciseId }
                SessionComparison.sessionOrder(item.sets).forEach { exerciseId ->
                    val exSets = groupedByExercise[exerciseId] ?: return@forEach
                    val name = exerciseMap[exerciseId]?.displayName(language) ?: "#$exerciseId"
                    val best1Rm = exSets
                        .filter { it.isCompleted && it.isWorkingSet() }
                        .maxOfOrNull { WorkoutMath.effectiveRmKg(it) } ?: 0.0

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = name,
                            color = GymColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (best1Rm > 0.0) {
                            Text(
                                text = "1RM ${WorkoutMath.formatWeight(best1Rm)} kg",
                                color = GymColors.CompletedGreen,
                                fontSize = 12.sp
                            )
                        }
                    }
                    exSets.forEach { s ->
                        val tag = when (s.effectiveSetType()) {
                            SetType.WARMUP -> "C"
                            SetType.FEEDER -> "A"
                            SetType.WORKING -> WorkoutMath.setPositionLabel(s, exSets, isEs, includeTotal = false)
                        }
                        val extras = buildList {
                            if (s.reachedFailure) add(if (isEs) "Fallo" else "Fail")
                            s.rir?.let { add("RIR $it") }
                            s.manualRmKg?.let { add("RM ${WorkoutMath.formatWeight(it)}") }
                        }.joinToString(" • ")
                        val status = if (s.isCompleted) "✓" else "○"
                        Text(
                            text = "  $tag: ${WorkoutMath.formatWeight(s.weightKg)} kg × ${s.reps} $status" +
                                if (extras.isNotEmpty()) " ($extras)" else "",
                            color = GymColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}
