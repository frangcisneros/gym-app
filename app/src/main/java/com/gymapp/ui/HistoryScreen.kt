package com.gymapp.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@Composable
fun HistoryScreen(state: GymUiState) {
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d • HH:mm", Locale.getDefault()) }
    val lang = state.language
    val isEs = lang == AppLanguage.ES

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = if (isEs) "Historial" else "History",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = GymColors.TextPrimary
            )
        }

        if (state.completedWorkouts.isEmpty()) {
            item {
                Text(
                    text = if (isEs) {
                        "Todavía no hay entrenamientos guardados. Finalizá una sesión para ver tu historial y PRs."
                    } else {
                        "No completed workouts yet. Finish a workout to see your history and PRs."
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
    val completedSets = item.sets.count { it.isCompleted }
    val setsLabel = if (isEs) {
        if (completedSets == 1) "1 serie" else "$completedSets series"
    } else {
        if (completedSets == 1) "1 set" else "$completedSets sets"
    }
    val volumeKg = WorkoutMath.totalVolumeKg(item.sets)

    Card(
        colors = CardDefaults.cardColors(containerColor = GymColors.Surface),
        border = BorderStroke(1.dp, GymColors.Border),
        shape = RoundedCornerShape(12.dp),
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
                text = "${WorkoutMath.formatDuration(durationSec)}  •  $setsLabel  •  ${WorkoutMath.formatWeight(volumeKg)} kg",
                color = GymColors.Primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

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

                item.sets.groupBy { it.exerciseId }.forEach { (exerciseId, exSets) ->
                    val name = exerciseMap[exerciseId]?.displayName(language) ?: "#$exerciseId"
                    val best1Rm = exSets
                        .filter { it.isCompleted && !it.isWarmup }
                        .maxOfOrNull { WorkoutMath.estimatedOneRepMax(it.weightKg, it.reps) } ?: 0.0

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = name,
                            color = GymColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        if (best1Rm > 0.0) {
                            Text(
                                text = "1RM ${WorkoutMath.formatWeight(best1Rm)} kg",
                                color = GymColors.CompletedGreen,
                                fontSize = 12.sp
                            )
                        }
                    }
                    exSets.forEachIndexed { idx, s ->
                        val tag = if (s.isWarmup) "W" else "${idx + 1}"
                        val status = if (s.isCompleted) "✓" else "○"
                        Text(
                            text = "  $tag: ${WorkoutMath.formatWeight(s.weightKg)} kg × ${s.reps}  $status",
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
