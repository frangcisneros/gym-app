package com.gymapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymapp.data.AppLanguage
import com.gymapp.data.TelemetryLevel
import com.gymapp.data.UsageLogger
import com.gymapp.domain.LoadVariant
import com.gymapp.domain.VolumeFunFacts
import com.gymapp.domain.WorkoutMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AppDestination {
    HOME,
    EXERCISES,
    ACTIVE_WORKOUT,
    ROUTINE_BUILDER,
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
    val context = LocalContext.current
    // SharedPreferences fuera del hilo principal: en main costaba ~1 s de DiskRead por arranque.
    var showTelemetryPrompt by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        showTelemetryPrompt = withContext(Dispatchers.IO) { UsageLogger.shouldShowPrompt(context) }
    }

    LaunchedEffect(destination) {
        UsageLogger.log(context, "screen_view", "dest=${destination.name}")
    }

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
                        AppDestination.ROUTINES -> if (isEs) "Rutinas y Agenda" else "Routines & Schedule"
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
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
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

    if (showTelemetryPrompt) {
        var selectedLevel by remember { mutableStateOf(TelemetryLevel.FULL) }
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (isEs) "¿Nos ayudás a mejorar?" else "Help us improve?") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (isEs) {
                            "Podés elegir guardar datos de uso y del dispositivo (modelo, versión de Android y versión de la app) para detectar bugs difíciles de reproducir en ciertos teléfonos. Solo se envían cuando mandás un bug o una idea; nunca datos personales."
                        } else {
                            "You can choose to save usage and device data (model, Android version, app version) to help fix device-specific bugs. It is only sent when you submit a bug or idea; never personal data."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    TelemetryLevelSelector(
                        selected = selectedLevel,
                        isEs = isEs,
                        onSelect = { selectedLevel = it }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    UsageLogger.markPromptSeen(context, selectedLevel)
                    showTelemetryPrompt = false
                }) {
                    Text(if (isEs) "Aceptar" else "Confirm")
                }
            }
        )
    }

    if (state.pendingPreWorkoutCheckIn) {
        var drankCoffee by remember { mutableStateOf(false) }
        var wellRested by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissPreWorkoutCheckIn() },
            title = { Text(if (isEs) "Antes de arrancar" else "Before you start") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { drankCoffee = !drankCoffee },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = drankCoffee, onCheckedChange = { drankCoffee = it })
                        Text(if (isEs) "¿Tomaste café / pre-entreno?" else "Had coffee / pre-workout?")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { wellRested = !wellRested },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = wellRested, onCheckedChange = { wellRested = it })
                        Text(if (isEs) "¿Te sentís descansado?" else "Feeling well rested?")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.submitPreWorkoutCheckIn(drankCoffee, wellRested) }) {
                    Text(if (isEs) "Guardar nota" else "Save note")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPreWorkoutCheckIn() }) {
                    Text(if (isEs) "Omitir" else "Skip")
                }
            }
        )
    }

    if (state.weightModeMigrationVisible) {
        WeightModeMigrationDialog(
            state = state,
            lang = lang,
            isEs = isEs,
            onApply = { dbMode, bbMode, cableMode, plateKg, barKg ->
                viewModel.setBarWeightKg(barKg)
                viewModel.applyWeightModeMigration(dbMode, bbMode, cableMode, plateKg)
            }
        )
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

    val routinePrompt = state.routineUpdatePrompt
    if (state.lastFinishedSummary == null && state.orderSuggestion == null && routinePrompt != null) {
        val parts = buildList {
            if (routinePrompt.addedCount > 0) {
                add(if (isEs) "${routinePrompt.addedCount} ejercicio(s) agregado(s)" else "${routinePrompt.addedCount} exercise(s) added")
            }
            if (routinePrompt.removedCount > 0) {
                add(if (isEs) "${routinePrompt.removedCount} ejercicio(s) quitado(s)" else "${routinePrompt.removedCount} exercise(s) removed")
            }
            if (routinePrompt.reordered) {
                add(if (isEs) "orden modificado" else "order changed")
            }
        }.joinToString(", ")
        AlertDialog(
            onDismissRequest = { viewModel.dismissRoutineUpdatePrompt() },
            title = { Text(if (isEs) "¿Actualizar rutina?" else "Update routine?") },
            text = {
                Text(
                    if (isEs) {
                        "Modificaste \"${routinePrompt.routineTitle}\" en esta sesión ($parts). ¿Querés actualizar la rutina original o dejarla como estaba?"
                    } else {
                        "You modified \"${routinePrompt.routineTitle}\" in this session ($parts). Update the original routine or keep it as-is?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.applyRoutineUpdatePrompt() }) {
                    Text(if (isEs) "Actualizar rutina" else "Update routine")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissRoutineUpdatePrompt() }) {
                    Text(if (isEs) "Solo por esta vez" else "Just this once")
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
                    if (state.globalRirHabitEnabled) {
                        Text(
                            text = if (isEs) {
                                "Detecté que entrenás al fallo: la próxima arranca en RIR 0"
                            } else {
                                "I noticed you train to failure: next session starts at RIR 0"
                            },
                            color = GymColors.Primary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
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
                            "• ${m.muscle.label(lang)}: ${WorkoutMath.formatWeight(m.effectiveSets)} ${if (isEs) "series ef." else "eff. sets"} • ${WorkoutMath.formatWeight(m.volumeKg)} kg",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeightModeMigrationDialog(
    state: GymUiState,
    lang: AppLanguage,
    isEs: Boolean,
    onApply: (LoadVariant, LoadVariant, LoadVariant, Double, Double) -> Unit
) {
    val examplesByEquip = remember(state.completedWorkouts, state.exerciseMap, lang) {
        val map = mutableMapOf<String, List<String>>()
        val seen = mutableSetOf<Long>()
        for (w in state.completedWorkouts) {
            for (s in w.sets) {
                if (!s.isCompleted || s.weightKg <= 0.0 || !seen.add(s.exerciseId)) continue
                val ex = state.exerciseMap[s.exerciseId] ?: continue
                val key = when {
                    ex.equipmentEn.equals("Dumbbell", ignoreCase = true) -> "Dumbbell"
                    ex.equipmentEn.equals("Barbell", ignoreCase = true) -> "Barbell"
                    ex.equipmentEn.equals("Cable", ignoreCase = true) -> "Cable"
                    else -> continue
                }
                val list = map[key].orEmpty()
                if (list.size < 2) {
                    map[key] = list + "${ex.displayName(lang)} (${WorkoutMath.formatWeight(s.weightKg)} kg)"
                }
            }
        }
        map
    }
    var dbMode by remember { mutableStateOf(LoadVariant.DUMBBELL_TOTAL) }
    var bbMode by remember { mutableStateOf(LoadVariant.BARBELL_WITH_BAR) }
    var cableMode by remember { mutableStateOf(LoadVariant.CABLE_TOTAL) }
    var plateKgText by remember { mutableStateOf(WorkoutMath.formatWeight(state.preferences.defaultCablePlateKg)) }
    var barKgText by remember { mutableStateOf(WorkoutMath.formatWeight(state.preferences.barWeightKg)) }

    AlertDialog(
        onDismissRequest = {},
        title = { Text(if (isEs) "¿Cómo cargabas tus pesos?" else "How did you log your weights?") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (isEs) "Elegí cómo anotaste tus series anteriores para normalizar tu historial:"
                    else "Pick how you logged previous sets so we can normalize your history:",
                    style = MaterialTheme.typography.bodySmall
                )
                if ("Dumbbell" in examplesByEquip || examplesByEquip.isEmpty()) {
                    Text(if (isEs) "Mancuernas" else "Dumbbells", fontWeight = FontWeight.SemiBold)
                    examplesByEquip["Dumbbell"]?.let { exs ->
                        Text(
                            (if (isEs) "Ej: " else "e.g. ") + exs.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(LoadVariant.DUMBBELL_PER_HAND, LoadVariant.DUMBBELL_TOTAL).forEach { v ->
                            FilterChip(selected = dbMode == v, onClick = { dbMode = v }, label = { Text(v.label(lang)) })
                        }
                    }
                }
                if ("Barbell" in examplesByEquip || examplesByEquip.isEmpty()) {
                    Text(if (isEs) "Barra" else "Barbell", fontWeight = FontWeight.SemiBold)
                    examplesByEquip["Barbell"]?.let { exs ->
                        Text(
                            (if (isEs) "Ej: " else "e.g. ") + exs.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(LoadVariant.BARBELL_PER_SIDE, LoadVariant.BARBELL_NO_BAR, LoadVariant.BARBELL_WITH_BAR).forEach { v ->
                            FilterChip(selected = bbMode == v, onClick = { bbMode = v }, label = { Text(v.label(lang)) })
                        }
                    }
                    if (bbMode != LoadVariant.BARBELL_WITH_BAR) {
                        OutlinedTextField(
                            value = barKgText,
                            onValueChange = { barKgText = it },
                            label = { Text(if (isEs) "Peso de tu barra (kg)" else "Bar weight (kg)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if ("Cable" in examplesByEquip || examplesByEquip.isEmpty()) {
                    Text(if (isEs) "Polea" else "Cable", fontWeight = FontWeight.SemiBold)
                    examplesByEquip["Cable"]?.let { exs ->
                        Text(
                            (if (isEs) "Ej: " else "e.g. ") + exs.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(LoadVariant.CABLE_PLATES, LoadVariant.CABLE_TOTAL).forEach { v ->
                            FilterChip(selected = cableMode == v, onClick = { cableMode = v }, label = { Text(v.label(lang)) })
                        }
                    }
                    if (cableMode == LoadVariant.CABLE_PLATES) {
                        OutlinedTextField(
                            value = plateKgText,
                            onValueChange = { plateKgText = it },
                            label = { Text(if (isEs) "Kg por plaquita (polea)" else "Kg per cable plate") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val plateKg = plateKgText.replace(',', '.').toDoubleOrNull() ?: 5.0
                val barKg = barKgText.replace(',', '.').toDoubleOrNull() ?: 20.0
                onApply(dbMode, bbMode, cableMode, plateKg, barKg)
            }) {
                Text(if (isEs) "Aplicar" else "Apply")
            }
        }
    )
}
