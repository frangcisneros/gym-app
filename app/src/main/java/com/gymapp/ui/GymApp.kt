package com.gymapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymapp.data.AppLanguage
import com.gymapp.domain.VolumeFunFacts
import com.gymapp.domain.WorkoutMath

enum class AppDestination {
    HOME,
    EXERCISES,
    ACTIVE_WORKOUT,
    ROUTINE_BUILDER,
    ROUTINE_GROUPS,
    ROUTINES,
    HISTORY,
    GOALS_NOTES,
    SETTINGS,
    FEATURES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymApp(viewModel: GymViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.elapsedSeconds.collectAsStateWithLifecycle()
    var destination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var editingRoutineId by rememberSaveable { mutableStateOf(0L) }
    val lang = state.language
    val isEs = lang == AppLanguage.ES

    if (!state.preferences.onboardingCompleted) {
        OnboardingScreen(
            initialLanguage = state.preferences.language,
            initialOpenDaysMask = state.preferences.openDaysMask,
            onFinish = { selectedLang, mask ->
                viewModel.completeOnboarding(selectedLang, mask)
            }
        )
        return
    }

    if (destination != AppDestination.HOME) {
        BackHandler { destination = AppDestination.HOME }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    if (destination != AppDestination.HOME) {
                        IconButton(onClick = { destination = AppDestination.HOME }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isEs) "Volver" else "Back"
                            )
                        }
                    }
                },
                title = {
                    val title = when (destination) {
                        AppDestination.HOME -> "Gym App"
                        AppDestination.EXERCISES -> if (isEs) "Ejercicios" else "Exercises"
                        AppDestination.ACTIVE_WORKOUT -> state.activeWorkout?.title
                            ?: (if (isEs) "Entreno" else "Workout")
                        AppDestination.ROUTINE_BUILDER -> if (isEs) "Crear Rutina" else "Routine Builder"
                        AppDestination.ROUTINE_GROUPS -> if (isEs) "Grupos y Agenda" else "Routine Groups"
                        AppDestination.ROUTINES -> if (isEs) "Rutinas" else "Routines"
                        AppDestination.HISTORY -> if (isEs) "Historial y Gráficos" else "History & Charts"
                        AppDestination.GOALS_NOTES -> if (isEs) "Objetivos y Notas" else "Goals & Notes"
                        AppDestination.SETTINGS -> if (isEs) "Ajustes" else "Settings"
                        AppDestination.FEATURES -> if (isEs) "Features pedidas" else "Requested features"
                    }
                    Text(title, fontWeight = FontWeight.Bold)
                },
                actions = {
                    if (destination == AppDestination.HOME) {
                        FilledTonalButton(
                            onClick = { destination = AppDestination.EXERCISES },
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isEs) "Ejercicios" else "Exercises")
                        }
                        IconButton(onClick = { destination = AppDestination.SETTINGS }) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = if (isEs) "Ajustes" else "Settings"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val active = state.activeWorkout
            if (active != null && destination != AppDestination.ACTIVE_WORKOUT) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { destination = AppDestination.ACTIVE_WORKOUT }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEs) "Entreno en curso: ${active.title}" else "Active: ${active.title}",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = WorkoutMath.formatDuration(elapsedSeconds),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            when (destination) {
                AppDestination.HOME -> MainPanelScreen(
                    state = state,
                    elapsedSeconds = elapsedSeconds,
                    viewModel = viewModel,
                    onNavigate = { destination = it }
                )
                AppDestination.EXERCISES -> ExercisesScreen(state = state, viewModel = viewModel)
                AppDestination.ACTIVE_WORKOUT -> WorkoutScreen(
                    state = state,
                    elapsedSeconds = elapsedSeconds,
                    viewModel = viewModel,
                    onOpenRoutineBuilder = { destination = AppDestination.ROUTINE_BUILDER }
                )
                AppDestination.ROUTINE_BUILDER -> RoutineBuilderScreen(
                    state = state,
                    viewModel = viewModel,
                    onSaved = {
                        editingRoutineId = 0L
                        destination = AppDestination.ROUTINES
                    },
                    editingRoutineId = editingRoutineId.takeIf { it > 0L }
                )
                AppDestination.ROUTINE_GROUPS -> RoutineGroupsScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenRoutineBuilder = {
                        editingRoutineId = 0L
                        destination = AppDestination.ROUTINE_BUILDER
                    }
                )
                AppDestination.ROUTINES -> RoutinesScreen(
                    state = state,
                    viewModel = viewModel,
                    onEditRoutine = { routineId ->
                        editingRoutineId = routineId
                        destination = AppDestination.ROUTINE_BUILDER
                    },
                    onCreateRoutine = {
                        editingRoutineId = 0L
                        destination = AppDestination.ROUTINE_BUILDER
                    }
                )
                AppDestination.HISTORY -> HistoryScreen(state = state)
                AppDestination.GOALS_NOTES -> GoalsAndNotesScreen(state = state, viewModel = viewModel)
                AppDestination.SETTINGS -> SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenFeatures = { destination = AppDestination.FEATURES }
                )
                AppDestination.FEATURES -> FeaturesScreen(isEs = isEs)
            }
        }
    }

    state.orderSuggestion?.takeIf { state.lastFinishedSummary == null }?.let { suggestion ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissOrderSuggestion() },
            title = { Text(if (isEs) "¿Guardar el orden?" else "Save this order?") },
            text = {
                Text(
                    if (isEs) {
                        "Cambiaste el orden en esta sesión. ¿Mantener el orden que usaste para la próxima?"
                    } else {
                        "You changed the order in this session. Keep the order you used next time?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.applyOrderSuggestion() }) {
                    Text(if (isEs) "Guardar orden" else "Save order")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissOrderSuggestion() }) {
                    Text(if (isEs) "Ahora no" else "Not now")
                }
            }
        )
    }

    val freePrompt = state.freeWorkoutSavePrompt
    if (state.lastFinishedSummary == null && state.orderSuggestion == null && freePrompt != null) {
        var freeRoutineName by remember(freePrompt) { mutableStateOf(freePrompt.defaultName) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissFreeWorkoutSavePrompt() },
            title = { Text(if (isEs) "¿Guardar como rutina?" else "Save as routine?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isEs) {
                            "Terminaste un entreno libre. Podés guardarlo como rutina con los ${freePrompt.items.size} ejercicios y las series que hiciste."
                        } else {
                            "You finished a free workout. Save it as a routine with its ${freePrompt.items.size} exercises and sets?"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = freeRoutineName,
                        onValueChange = { freeRoutineName = it },
                        singleLine = true,
                        label = { Text(if (isEs) "Nombre de la rutina" else "Routine name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.saveFreeWorkoutAsRoutine(freeRoutineName) }) {
                    Text(if (isEs) "Guardar rutina" else "Save routine")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissFreeWorkoutSavePrompt() }) {
                    Text(if (isEs) "Ahora no" else "Not now")
                }
            }
        )
    }

    state.lastFinishedSummary?.let { (workout, summary) ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissLastFinishedSummary() },
            title = {
                Text(if (isEs) "Resumen de sesión" else "Session Summary")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        workout.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        if (isEs) {
                            "Volumen total: ${WorkoutMath.formatWeight(summary.totalVolumeKg)} kg • ${summary.workingSetsCount} series efectivas (${summary.warmupSetsCount} calent., ${summary.feederSetsCount} aprox.)"
                        } else {
                            "Total volume: ${WorkoutMath.formatWeight(summary.totalVolumeKg)} kg • ${summary.workingSetsCount} working sets"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (state.preferences.celebrationsEnabled) {
                        VolumeFunFacts.fact(summary.totalVolumeKg, lang)?.let { funFact ->
                            Celebration(emoji = funFact.emoji, modifier = Modifier.fillMaxWidth())
                            Text(
                                text = funFact.text,
                                color = GymColors.CompletedGreen,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    summary.byMuscle.values.sortedByDescending { it.effectiveSets }.forEach { m ->
                        Text(
                            "• ${m.muscle.label(lang)}: ${WorkoutMath.formatWeight(m.effectiveSets)} series eff. • ${WorkoutMath.formatWeight(m.volumeKg)} kg",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.dismissLastFinishedSummary() }) {
                    Text(if (isEs) "Cerrar" else "Done")
                }
            }
        )
    }
}
