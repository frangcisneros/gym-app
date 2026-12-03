package com.gymapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymapp.BuildConfig
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.FeedbackSender
import com.gymapp.data.OwnerMode
import com.gymapp.domain.WorkoutMath
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private data class MuscleFilter(val key: String, val labelEs: String, val labelEn: String)

private val muscleFilters = listOf(
    MuscleFilter("All", "Todos", "All"),
    MuscleFilter("Chest", "Pecho", "Chest"),
    MuscleFilter("Back", "Espalda", "Back"),
    MuscleFilter("Legs", "Piernas", "Legs"),
    MuscleFilter("Glutes", "Glúteos", "Glutes"),
    MuscleFilter("Shoulders", "Hombros", "Shoulders"),
    MuscleFilter("Arms", "Brazos", "Arms"),
    MuscleFilter("Core", "Abdomen", "Core")
)

@Composable
fun ExercisesScreen(state: GymUiState, viewModel: GymViewModel) {
    var search by remember { mutableStateOf("") }
    var selectedMuscleKey by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    val chartDateFormat = remember { SimpleDateFormat("d/M", Locale.getDefault()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val filtered = remember(state.exercises, search, selectedMuscleKey) {
        state.exercises.filter { ex ->
            val matchesMuscle = selectedMuscleKey == "All" ||
                ex.muscleGroupEn.equals(selectedMuscleKey, ignoreCase = true)
            matchesMuscle && ex.matchesQuery(search)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEs) "Ejercicios (${filtered.size})" else "Exercises (${filtered.size})",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = GymColors.TextPrimary
                    )
                    LanguagePill(language = lang, onClick = { viewModel.toggleLanguage() })
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text(if (isEs) "Buscar en español o inglés..." else "Search in English or Spanish...")
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(muscleFilters) { filter ->
                        FilterChip(
                            selected = selectedMuscleKey == filter.key,
                            onClick = { selectedMuscleKey = filter.key },
                            label = { Text(if (isEs) filter.labelEs else filter.labelEn) }
                        )
                    }
                }
            }

            items(filtered, key = { it.id }) { ex ->
                val pr = state.bestPrByExercise[ex.id]
                Card(
                    colors = CardDefaults.cardColors(containerColor = GymColors.Surface),
                    border = BorderStroke(1.dp, GymColors.Border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedExercise = ex }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExerciseGifThumb(gifAsset = ex.gifAsset, size = 56.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ex.displayName(lang),
                                color = GymColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = ex.secondaryName(lang),
                                color = GymColors.TextSecondary,
                                fontSize = 12.sp
                            )
                            val primaryText = ex.primaryMuscleList().joinToString(", ") { it.label(lang) }
                            val secondaryText = ex.secondaryMuscleList().joinToString(", ") { it.label(lang) }
                            val musclesSummary = buildString {
                                append(primaryText.ifEmpty { ex.displayMuscle(lang) })
                                if (secondaryText.isNotEmpty()) {
                                    append(" (+ ")
                                    append(secondaryText)
                                    append(")")
                                }
                            }
                            Text(
                                text = "$musclesSummary • ${ex.displayEquipment(lang)}" +
                                    if (ex.isCustom) (if (isEs) " • Propio" else " • Custom") else "",
                                color = GymColors.Primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (pr != null && pr > 0.0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "PR ${WorkoutMath.formatWeight(pr)} kg",
                                color = GymColors.CompletedGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(64.dp)) }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = GymColors.Primary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = if (isEs) "Nuevo ejercicio" else "Create custom exercise")
        }
    }

    selectedExercise?.let { ex ->
        ExerciseDetailDialog(
            exercise = ex,
            language = lang,
            bestPr = state.bestPrByExercise[ex.id],
            progress = progressPointsFor(state.completedWorkouts, ex.id, chartDateFormat),
            onDismiss = { selectedExercise = null }
        )
    }

    if (showCreateDialog) {
        var pendingIdea by remember { mutableStateOf<Triple<String, String, String>?>(null) }
        CreateExerciseDialog(
            isEs = isEs,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, muscle, equipment ->
                pendingIdea = Triple(name, muscle, equipment)
                viewModel.createCustomExercise(name, muscle, equipment)
                showCreateDialog = false
            },
            onRequestIdea = if (BuildConfig.FEEDBACK_KEY.isNotBlank()) {
                {
                    val (name, muscle, equipment) = pendingIdea ?: Triple("", "", "")
                    scope.launch {
                        val sent = FeedbackSender.send(
                            kind = "idea",
                            message = "Ejercicio personalizado: $name ($muscle, $equipment). " +
                                "Sumarlo al catálogo y generar su gif.",
                            contact = "",
                            ownerToken = OwnerMode.token(context)
                        ).isSuccess
                        val text = when {
                            sent && isEs -> "Idea enviada. ¡Gracias!"
                            sent -> "Idea sent. Thanks!"
                            isEs -> "No se pudo enviar la idea."
                            else -> "Could not send the idea."
                        }
                        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } else null
        )
    }
}

@Composable
fun LanguagePill(language: AppLanguage, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(GymColors.SurfaceVariant)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = if (language == AppLanguage.ES) "ES / en" else "EN / es",
            color = GymColors.Primary,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
fun CreateExerciseDialog(
    isEs: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, muscle: String, equipment: String) -> Unit,
    onRequestIdea: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(if (isEs) "Pecho" else "Chest") }
    var equipment by remember { mutableStateOf(if (isEs) "Mancuernas" else "Dumbbell") }
    var asIdea by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = {
            Text(
                if (isEs) "Ejercicio Personalizado" else "Custom Exercise",
                color = GymColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isEs) "Nombre del ejercicio" else "Exercise Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = muscle,
                    onValueChange = { muscle = it },
                    label = { Text(if (isEs) "Grupo muscular" else "Muscle Group") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = equipment,
                    onValueChange = { equipment = it },
                    label = { Text(if (isEs) "Equipamiento" else "Equipment") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onRequestIdea != null && BuildConfig.FEEDBACK_KEY.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = asIdea, onCheckedChange = { asIdea = it })
                        Column {
                            Text(
                                if (isEs) "Enviar como idea" else "Send as idea",
                                color = GymColors.TextPrimary
                            )
                            Text(
                                if (isEs) "Para sumarlo al catálogo y generarle un gif."
                                else "So it can join the catalog and get a gif.",
                                color = GymColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(name, muscle, equipment)
                    if (asIdea) onRequestIdea?.invoke()
                },
                enabled = name.isNotBlank()
            ) {
                Text(if (isEs) "Agregar" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cancelar" else "Cancel") }
        }
    )
}
