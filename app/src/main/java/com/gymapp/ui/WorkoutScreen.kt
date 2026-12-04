package com.gymapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.SetType
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity
import com.gymapp.domain.AlternativeExerciseEngine
import com.gymapp.domain.ExerciseComparison
import com.gymapp.domain.LoadVariant
import com.gymapp.domain.ProgressionTarget
import com.gymapp.domain.SubstitutionAdvice
import com.gymapp.domain.SupersetEngine
import com.gymapp.domain.SupersetSuggestion
import com.gymapp.domain.VolumeCalculator
import com.gymapp.domain.VolumeFunFacts
import com.gymapp.domain.WorkoutMath
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun WorkoutScreen(
    state: GymUiState,
    elapsedSeconds: Long,
    viewModel: GymViewModel,
    onOpenRoutineBuilder: () -> Unit = {}
) {
    val active = state.activeWorkout
    if (active == null) {
        IdleWorkoutView(state = state, viewModel = viewModel, onOpenRoutineBuilder = onOpenRoutineBuilder)
    } else {
        ActiveWorkoutView(
            workout = active,
            state = state,
            elapsedSeconds = elapsedSeconds,
            viewModel = viewModel
        )
    }
}

@Composable
private fun IdleWorkoutView(
    state: GymUiState,
    viewModel: GymViewModel,
    onOpenRoutineBuilder: () -> Unit
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    var chartsRoutineId by remember { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { viewModel.startEmptyWorkout() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (isEs) "Iniciar Entreno Libre" else "Start Empty Workout",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEs) "Rutinas" else "Routines",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onOpenRoutineBuilder) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isEs) "Nueva Rutina" else "New Routine")
                }
            }
        }

        items(state.routines, key = { it.routine.id }) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = GymColors.Surface),
                border = BorderStroke(1.dp, GymColors.Border),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.routine.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isEs) "${item.exercises.size} ejercicios" else "${item.exercises.size} exercises",
                                style = MaterialTheme.typography.bodySmall,
                                color = GymColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { chartsRoutineId = item.routine.id }) {
                            Icon(
                                Icons.Default.ShowChart,
                                contentDescription = if (isEs) "Gráficos de la rutina" else "Routine charts",
                                tint = GymColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { viewModel.deleteRoutine(item.routine.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete routine", tint = GymColors.TextSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.startRoutine(item.routine.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isEs) "Iniciar Rutina" else "Start Routine")
                        }
                        OutlinedButton(onClick = { viewModel.startShortRoutine(item.routine.id) }) {
                            Text(if (isEs) "Corta" else "Short")
                        }
                    }
                }
            }
        }
    }

    state.routines.firstOrNull { it.routine.id == chartsRoutineId }?.let { routine ->
        ExerciseChartsDialog(
            title = routine.routine.name,
            exercises = routine.exercises,
            workouts = state.completedWorkouts,
            language = lang,
            onDismiss = { chartsRoutineId = null }
        )
    }
}

@Composable
private fun ActiveWorkoutView(
    workout: WorkoutEntity,
    state: GymUiState,
    elapsedSeconds: Long,
    viewModel: GymViewModel
) {
    var showAddExercise by remember { mutableStateOf(false) }
    var plateTargetKg by remember { mutableStateOf<Double?>(null) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showWorkoutCharts by remember { mutableStateOf(false) }
    var showSupersetDialog by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var detailExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var replaceTargetExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var rmEditSet by remember { mutableStateOf<WorkoutSetEntity?>(null) }
    var focusedExerciseId by remember(workout.id) { mutableStateOf<Long?>(null) }
    var focusedSetIndex by remember(workout.id) { mutableStateOf(0) }
    // Avance pendiente: mientras corre el descanso la card muestra sólo el timer.
    var pendingRestNextIndex by remember(workout.id) { mutableStateOf<Int?>(null) }
    var pendingRestNextExerciseId by remember(workout.id) { mutableStateOf<Long?>(null) }
    var restWasRunning by remember(workout.id) { mutableStateOf(false) }

    val lang = state.language
    val isEs = lang == AppLanguage.ES
    val chartDateFormat = remember { SimpleDateFormat("d/M", Locale.getDefault()) }
    val sessionVol = state.activeSessionVolume
    val groupedSets = remember(state.activeSets) {
        state.activeSets.groupBy { it.exerciseId }
    }
    val orderedIds = remember(state.sessionOrder, groupedSets) {
        state.sessionOrder.filter { groupedSets.containsKey(it) } +
            groupedSets.keys.filterNot { it in state.sessionOrder }
    }
    val currentExerciseId = orderedIds.firstOrNull { exerciseId ->
        groupedSets[exerciseId].orEmpty().any { !it.isCompleted }
    } ?: orderedIds.lastOrNull()
    val focusedId = focusedExerciseId?.takeIf { groupedSets.containsKey(it) } ?: currentExerciseId
    val focusedSets = groupedSets[focusedId].orEmpty()
    val focusedExercise = focusedId?.let { state.exerciseMap[it] }
    val safeSetIndex = focusedSetIndex.coerceIn(0, focusedSets.lastIndex.coerceAtLeast(0))
    val focusedSupersetGroupId = focusedSets.firstNotNullOfOrNull { it.supersetGroupId }
    val supersetPartnerIds = remember(focusedSupersetGroupId, orderedIds, groupedSets) {
        if (focusedSupersetGroupId == null) emptyList()
        else orderedIds.filter { id -> groupedSets[id].orEmpty().any { it.supersetGroupId == focusedSupersetGroupId } }
    }

    // WP10: notificación de descanso con cronómetro y acciones.
    val context = LocalContext.current
    var notificationGranted by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationGranted = granted
    }
    var notificationAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.restRemainingSeconds > 0, notificationGranted) {
        if (state.restRemainingSeconds > 0 && Build.VERSION.SDK_INT >= 33 && !notificationAsked &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationAsked = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(focusedId) {
        focusedSetIndex = focusedSets.indexOfFirst { !it.isCompleted }
            .takeIf { it >= 0 }
            ?: focusedSets.lastIndex.coerceAtLeast(0)
        pendingRestNextIndex = null
        pendingRestNextExerciseId = null
        restWasRunning = false
    }

    // Al terminar (o saltar) el descanso, pasa a la serie o ejercicio que seguía.
    LaunchedEffect(state.restRemainingSeconds, pendingRestNextIndex, pendingRestNextExerciseId) {
        if (state.restRemainingSeconds > 0) {
            restWasRunning = true
        } else if (restWasRunning && (pendingRestNextExerciseId != null || pendingRestNextIndex != null)) {
            val nextEx = pendingRestNextExerciseId
            if (nextEx != null && nextEx != focusedId) {
                focusedExerciseId = nextEx
            } else if (pendingRestNextIndex != null) {
                focusedSetIndex = pendingRestNextIndex!!
            }
            pendingRestNextExerciseId = null
            pendingRestNextIndex = null
            restWasRunning = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header: sesión, volumen acumulado y PR en vivo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GymColors.Surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${WorkoutMath.formatDuration(elapsedSeconds)} • ${sessionVol.workingSetsCount} ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(sessionVol.totalVolumeKg)} kg",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = GymColors.Primary
                    )
                }
                IconButton(onClick = { showWorkoutCharts = true }) {
                    Icon(Icons.Default.ShowChart, contentDescription = if (isEs) "Estadísticas" else "Stats")
                }
                IconButton(onClick = { showFeedback = true }) {
                    Icon(Icons.Default.Feedback, contentDescription = "Feedback")
                }
                IconButton(onClick = { showNoteDialog = true }) {
                    Icon(Icons.Default.EditNote, contentDescription = if (isEs) "Nota" else "Note")
                }
                TextButton(onClick = { viewModel.discardWorkout() }) {
                    Text(if (isEs) "Descartar" else "Discard", color = GymColors.DangerRed)
                }
                Button(
                    onClick = { showFinishDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = GymColors.CompletedGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (isEs) "Finalizar" else "Finish", fontWeight = FontWeight.Bold)
                }
            }

            // Continuous muscle volume chips + superset action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (orderedIds.isNotEmpty()) {
                    Surface(
                        onClick = { showSupersetDialog = true },
                        color = GymColors.SupersetViolet.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GymColors.SupersetViolet.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = if (isEs) "⚡ Superserie" else "⚡ Superset",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GymColors.SupersetViolet,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (sessionVol.byMuscle.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sessionVol.byMuscle.values.sortedByDescending { it.effectiveSets }) { m ->
                            Surface(
                                color = GymColors.SurfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "${m.muscle.label(lang)}: ${WorkoutMath.formatWeight(m.effectiveSets)}s",
                                    fontSize = 11.sp,
                                    color = GymColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // PR Achievement Banner
            state.recentPrAlert?.let { pr ->
                val exName = state.exerciseMap[pr.exerciseId]?.displayName(lang) ?: ""
                ElevatedCard(
                    onClick = { viewModel.dismissPrAlert() },
                    colors = CardDefaults.elevatedCardColors(containerColor = GymColors.CompletedGreen.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = GymColors.WarmupAmber)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isEs) {
                                "¡Nuevo Récord en $exName! ${WorkoutMath.formatWeight(pr.newWeightKg)} kg (1RM ${WorkoutMath.formatWeight(pr.newE1rmKg)} kg)"
                            } else {
                                "New PR in $exName! ${WorkoutMath.formatWeight(pr.newWeightKg)} kg"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = GymColors.TextPrimary
                        )
                    }
                }
            }

        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (focusedId != null && focusedExercise != null) {
                FocusedExerciseCard(
                    lang = lang,
                    exercise = focusedExercise,
                    exerciseId = focusedId,
                    sets = focusedSets,
                    setIndex = safeSetIndex,
                    prevSessionSets = state.previousSetsByExercise[focusedId].orEmpty(),
                    comparison = state.sessionComparisonByExercise[focusedId],
                    exerciseMap = state.exerciseMap,
                    restRemaining = state.restRemainingSeconds,
                    restTotal = state.restTotalSeconds,
                    onStartRest = { viewModel.startManualRest(focusedId) },
                    onAdjustRest = { viewModel.adjustRestTimer(it) },
                    onSkipRest = {
                        viewModel.skipRestTimer()
                        val nextEx = pendingRestNextExerciseId
                        if (nextEx != null && nextEx != focusedId) {
                            focusedExerciseId = nextEx
                        } else {
                            val target = pendingRestNextIndex
                                ?: (safeSetIndex + 1).takeIf {
                                    it < focusedSets.size && focusedSets.getOrNull(safeSetIndex)?.isCompleted == true
                                }
                            if (target != null) focusedSetIndex = target
                        }
                        pendingRestNextExerciseId = null
                        pendingRestNextIndex = null
                        restWasRunning = false
                    },
                    onOpenDetail = { detailExercise = focusedExercise },
                    onOpenAlternative = { replaceTargetExercise = focusedExercise },
                    onOpenPlateCalc = {
                        val defaultKg = focusedSets.lastOrNull { it.weightKg > 0.0 }?.weightKg ?: 60.0
                        plateTargetKg = defaultKg
                    },
                    warmupMode = state.warmupMode,
                    onPreviousSet = {
                        focusedSetIndex = (safeSetIndex - 1).coerceAtLeast(0)
                        pendingRestNextIndex = null
                        restWasRunning = false
                    },
                    onNextSet = {
                        focusedSetIndex = (safeSetIndex + 1).coerceAtMost(focusedSets.lastIndex.coerceAtLeast(0))
                        pendingRestNextIndex = null
                        restWasRunning = false
                    },
                    onCompleteAndAddSet = {
                        val current = focusedSets.getOrNull(safeSetIndex)
                        if (current != null && !current.isCompleted) {
                            val effectiveSet = if (state.usuallyTrainsToFailure && current.rir == null && !current.reachedFailure) {
                                WorkoutMath.withFailure(current, true)
                            } else {
                                current
                            }
                            viewModel.completeSetInMode(effectiveSet)
                        }
                        viewModel.addSet(focusedId)
                        val nextIdx = focusedSets.size
                        focusedSetIndex = nextIdx
                        if (!state.warmupMode && current?.isWorkingSet() == true && state.preferences.autoAdvanceOnComplete) {
                            pendingRestNextIndex = nextIdx
                        }
                    },

                    onToggleWarmupMode = {
                        viewModel.setWarmupMode(!state.warmupMode, focusedSets.getOrNull(safeSetIndex))
                    },
                    onExtraSet = {
                        val currentCompleted = focusedSets.getOrNull(safeSetIndex)?.isCompleted == true
                        viewModel.addSet(focusedId)
                        if (currentCompleted || focusedSets.isEmpty()) {
                            focusedSetIndex = focusedSets.size
                        }
                    },
                    onSkipWarmups = {
                        val keep = focusedSets.count { !it.isWorkingSet() && it.isCompleted }
                        viewModel.skipWarmups(focusedId)
                        focusedSetIndex = keep
                    },
                    onNextExercise = {
                        val next = orderedIds.firstOrNull { candidate ->
                            candidate != focusedId &&
                                groupedSets[candidate].orEmpty().any { candidateSet -> !candidateSet.isCompleted }
                        }
                        if (next != null) focusedExerciseId = next else showFinishDialog = true
                    },
                    onToggleCompleted = { set ->
                        val wasCompleted = set.isCompleted
                        val effectiveSet = if (!wasCompleted && state.usuallyTrainsToFailure && set.rir == null && !set.reachedFailure) {
                            WorkoutMath.withFailure(set, true)
                        } else {
                            set
                        }
                        viewModel.completeSetInMode(effectiveSet)
                        if (!wasCompleted) {
                            val isFreeWorkout = state.activeWorkout?.routineId == null
                            val ssStep = if (!state.warmupMode && effectiveSet.isWorkingSet() && effectiveSet.supersetGroupId != null) {
                                SupersetEngine.nextStepAfterSet(state.activeSets, effectiveSet.copy(isCompleted = true), orderedIds)
                            } else null

                            if (ssStep != null && !ssStep.shouldStartRest && ssStep.nextExerciseId != null) {
                                // Sigue la misma ronda de superserie: salta sin descanso al otro ejercicio.
                                focusedExerciseId = ssStep.nextExerciseId
                            } else if (ssStep != null && ssStep.shouldStartRest && ssStep.nextExerciseId != null) {
                                if (state.preferences.autoAdvanceOnComplete) {
                                    pendingRestNextExerciseId = ssStep.nextExerciseId
                                }
                            } else if (state.warmupMode) {
                                // Sigue en calentamiento: el próximo set también es calentamiento.
                                if (safeSetIndex < focusedSets.lastIndex) {
                                    viewModel.markSetWarmup(focusedSets[safeSetIndex + 1], true)
                                    focusedSetIndex = safeSetIndex + 1
                                } else {
                                    viewModel.addSet(focusedId, warmup = true)
                                    focusedSetIndex = focusedSets.size
                                }
                            } else {
                                val currentIndex = focusedSets.indexOfFirst { it.id == set.id }
                                val nextIndex = (currentIndex + 1 until focusedSets.size)
                                    .firstOrNull { !focusedSets[it].isCompleted }
                                    ?: (currentIndex + 1).takeIf { it < focusedSets.size }
                                if (state.preferences.autoAdvanceOnComplete && set.isWorkingSet() && nextIndex != null) {
                                    // El descanso ocupa toda la card; al saltarlo o terminar pasa a la siguiente serie.
                                    pendingRestNextIndex = nextIndex
                                } else if (state.preferences.autoAdvanceOnComplete) {
                                    if (nextIndex != null) {
                                        focusedSetIndex = nextIndex
                                    } else if (focusedSets.none { !it.isCompleted && it.id != set.id }) {
                                        val allDone = state.activeSets.none { !it.isCompleted && it.id != set.id }
                                        if (allDone && !isFreeWorkout) {
                                            showFinishDialog = true
                                        } else if (!isFreeWorkout) {
                                            focusedExerciseId = null
                                        }
                                    }
                                }
                            }
                        } else {
                            pendingRestNextIndex = null
                            restWasRunning = false
                        }
                    },
                    onUpdateSet = { viewModel.updateSet(it) },
                    onToggleFailure = { viewModel.toggleSetFailure(it) },
                    onSetRir = { s, rir -> viewModel.updateSetRir(s, rir) },
                    suggestion = focusedId?.let { state.progressionTargets[it] },
                    usuallyTrainsToFailure = state.usuallyTrainsToFailure,
                    barWeightKg = state.preferences.barWeightKg,
                    cablePlateKg = state.preferences.defaultCablePlateKg,
                    recommendSmallMuscleDrop = state.preferences.recommendSmallMuscleDropWeight,
                    onSelectLoadMode = { mode -> focusedId?.let { viewModel.setExerciseLoadMode(it, mode) } },
                    onEditRm = { rmEditSet = it },
                    onDeleteSet = { viewModel.deleteSet(it) },
                    supersetGroupId = focusedSupersetGroupId,
                    supersetPartnerIds = supersetPartnerIds,
                    supersetRestSeconds = state.preferences.effectiveSupersetRestSeconds(),
                    onFocusSupersetPartner = { partnerId ->
                        focusedExerciseId = partnerId
                        pendingRestNextIndex = null
                        pendingRestNextExerciseId = null
                        restWasRunning = false
                    },
                    onDissolveSuperset = { groupId ->
                        viewModel.dissolveSuperset(groupId, saveToRoutine = state.activeWorkout?.routineId != null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isEs) {
                            "Agregá un ejercicio para empezar a registrar series."
                        } else {
                            "Add an exercise to start logging sets."
                        },
                        color = GymColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = { showAddExercise = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEs) "Agregar ejercicio" else "Add exercise")
                    }
                }
            }
        }

        // Carrusel fijo abajo, al lado de la barra de navegación (WP: layout).
        if (focusedId != null && focusedExercise != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp)
            ) {
                ExerciseCarousel(
                    lang = lang,
                    orderedIds = orderedIds,
                    groupedSets = groupedSets,
                    exerciseMap = state.exerciseMap,
                    focusedId = focusedId,
                    currentExerciseId = currentExerciseId,
                    warningByExercise = state.sessionComparisonByExercise.mapValues { it.value.hasWarning },
                    workoutStartedAt = workout.startedAt,
                    elapsedSeconds = elapsedSeconds,
                    onFocus = {
                        focusedExerciseId = it
                        pendingRestNextIndex = null
                        restWasRunning = false
                    },
                    onAddExercise = { showAddExercise = true }
                )
            }
        }
    }

    if (showAddExercise) {
        ExercisePickerDialog(
            exercises = state.exercises,
            language = lang,
            onDismiss = { showAddExercise = false },
            onSelect = { exercise ->
                viewModel.addExerciseToActiveWorkout(exercise.id)
                showAddExercise = false
            },
            onCreate = { name, muscle, equipment ->
                viewModel.createCustomExercise(name, muscle, equipment) { newId ->
                    viewModel.addExerciseToActiveWorkout(newId)
                    focusedExerciseId = newId
                    showAddExercise = false
                }
            }
        )
    }

    replaceTargetExercise?.let { occupied ->
        AlternativeExerciseDialog(
            occupied = occupied,
            allExercises = state.exercises,
            alreadyInWorkoutIds = groupedSets.keys,
            language = lang,
            onDismiss = { replaceTargetExercise = null },
            onSelect = { alt ->
                viewModel.replaceExerciseInActiveWorkout(occupied.id, alt.id)
                replaceTargetExercise = null
            },
            onCreate = { name, muscle, equipment ->
                viewModel.createCustomExercise(name, muscle, equipment) { newId ->
                    viewModel.replaceExerciseInActiveWorkout(occupied.id, newId)
                    if (focusedExerciseId == occupied.id) focusedExerciseId = newId
                    replaceTargetExercise = null
                }
            },
            adviceFor = { alt -> viewModel.substitutionAdvice(occupied.id, alt.id) },
            onMakeDefault = { alt ->
                state.activeWorkout?.routineId?.let { routineId ->
                    viewModel.makeSubstitutionPermanent(routineId, occupied.id, alt.id)
                }
            }
        )
    }

    detailExercise?.let { ex ->
        ExerciseDetailDialog(
            exercise = ex,
            language = lang,
            bestPr = state.bestPrByExercise[ex.id],
            progress = progressPointsFor(state.completedWorkouts, ex.id, chartDateFormat, state.sessionNotes),
            onDismiss = { detailExercise = null }
        )
    }

    if (showWorkoutCharts) {
        val workoutExercises = orderedIds.mapNotNull { state.exerciseMap[it] }
        ExerciseChartsDialog(
            title = if (isEs) "Estadísticas de la sesión" else "Session Stats",
            exercises = workoutExercises,
            workouts = state.completedWorkouts,
            language = lang,
            onDismiss = { showWorkoutCharts = false }
        )
    }

    if (showFeedback) {
        val usageStats = "activeWorkout=${workout.id},sets=${state.activeSets.count { it.isCompleted }}/${state.activeSets.size},restRem=${state.restRemainingSeconds}s,workouts=${state.completedWorkouts.size},routines=${state.routines.size}"
        FeedbackDialog(
            isEs = isEs,
            usageStats = usageStats,
            onDismiss = { showFeedback = false }
        )
    }

    if (showSupersetDialog) {
        val activeExercises = orderedIds.mapNotNull { state.exerciseMap[it] }
        val standaloneExercises = orderedIds.mapNotNull { id ->
            val sets = groupedSets[id].orEmpty()
            if (sets.any { !it.supersetGroupId.isNullOrBlank() }) null else state.exerciseMap[id]
        }
        val history = remember(state.completedWorkouts, orderedIds) {
            SupersetEngine.historicalSupersets(state.completedWorkouts, orderedIds.toSet())
        }
        val recommended = remember(standaloneExercises, state.exercises, history) {
            SupersetEngine.recommendedSupersets(
                activeStandaloneExercises = standaloneExercises,
                allExercises = state.exercises,
                historicalKeys = history.map { it.exerciseIds.toSet() }.toSet()
            )
        }
        SupersetBuilderDialog(
            isEs = isEs,
            lang = lang,
            canSaveToRoutine = workout.routineId != null,
            activeExercises = activeExercises,
            allExercises = state.exercises,
            exerciseMap = state.exerciseMap,
            historySuggestions = history,
            recommendedSuggestions = recommended,
            defaultRestSeconds = state.preferences.defaultRestSeconds,
            customSupersetRestSeconds = state.preferences.supersetRestSeconds,
            onChangeSupersetRest = { viewModel.setSupersetRestSeconds(it) },
            onConfirm = { selectedIds, saveToRoutine ->
                viewModel.createSuperset(selectedIds, saveToRoutine)
                focusedExerciseId = selectedIds.firstOrNull()
                showSupersetDialog = false
            },
            onDismiss = { showSupersetDialog = false }
        )
    }

    plateTargetKg?.let { initialKg ->
        PlateCalculatorDialog(
            isEs = isEs,
            initialKg = initialKg,
            barWeightKg = state.preferences.barWeightKg,
            onDismiss = { plateTargetKg = null }
        )
    }

    rmEditSet?.let { targetSet ->
        ManualRmDialog(
            isEs = isEs,
            currentRm = targetSet.manualRmKg ?: WorkoutMath.effectiveRmKg(targetSet),
            onDismiss = { rmEditSet = null },
            onSave = { rmKg ->
                viewModel.updateSetManualRm(targetSet, rmKg)
                rmEditSet = null
            }
        )
    }

    if (showNoteDialog) {
        QuickWorkoutNoteDialog(
            isEs = isEs,
            onDismiss = { showNoteDialog = false },
            onSave = { tags, text ->
                viewModel.saveSessionNote(
                    workoutId = workout.id,
                    logicalEpochDay = workout.logicalEpochDay,
                    tags = tags,
                    customText = text
                )
                showNoteDialog = false
            }
        )
    }

    if (showFinishDialog) {
        FinishWorkoutDialog(
            isEs = isEs,
            completedSets = sessionVol.workingSetsCount,
            volumeKg = sessionVol.totalVolumeKg,
            elapsedSeconds = elapsedSeconds,
            onDismiss = { showFinishDialog = false },
            onConfirm = { notes ->
                viewModel.finishWorkout(notes)
                showFinishDialog = false
            }
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun FocusedExerciseCard(
    lang: AppLanguage,
    exercise: ExerciseEntity?,
    exerciseId: Long,
    sets: List<WorkoutSetEntity>,
    setIndex: Int,
    prevSessionSets: List<WorkoutSetEntity>,
    comparison: ExerciseComparison?,
    exerciseMap: Map<Long, ExerciseEntity>,
    restRemaining: Int,
    restTotal: Int,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenAlternative: () -> Unit,
    onOpenPlateCalc: () -> Unit,
    onStartRest: () -> Unit = {},
    onPreviousSet: () -> Unit,
    onNextSet: () -> Unit = {},
    onToggleCompleted: (WorkoutSetEntity) -> Unit,
    onCompleteAndAddSet: () -> Unit = {},
    onUpdateSet: (WorkoutSetEntity) -> Unit,
    warmupMode: Boolean = false,
    onToggleWarmupMode: () -> Unit = {},
    onExtraSet: () -> Unit = {},
    onNextExercise: () -> Unit = {},
    onSkipWarmups: () -> Unit = {},
    onToggleFailure: (WorkoutSetEntity) -> Unit,
    onSetRir: (WorkoutSetEntity, Int?) -> Unit,
    onEditRm: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (Long) -> Unit,
    suggestion: ProgressionTarget? = null,
    usuallyTrainsToFailure: Boolean = false,
    barWeightKg: Double = 20.0,
    cablePlateKg: Double = 5.0,
    recommendSmallMuscleDrop: Boolean = true,
    onSelectLoadMode: (LoadVariant) -> Unit = {},
    supersetGroupId: String? = null,
    supersetPartnerIds: List<Long> = emptyList(),
    supersetRestSeconds: Int = 90,
    onFocusSupersetPartner: (Long) -> Unit = {},
    onDissolveSuperset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isEs = lang == AppLanguage.ES
    val safeIndex = setIndex.coerceIn(0, sets.lastIndex.coerceAtLeast(0))
    val currentSet = sets.getOrNull(safeIndex)
    val setType = currentSet?.effectiveSetType() ?: SetType.WORKING
    val positionLabel = currentSet?.let { WorkoutMath.setPositionLabel(it, sets, isEs) }.orEmpty()
    val previousSet = sets.getOrNull(safeIndex - 1)
    val nextSet = sets.getOrNull(safeIndex + 1)
    val currentIsWorking = currentSet?.isWorkingSet() ?: true
    val groupSets = sets.filter { it.isWorkingSet() == currentIsWorking }
    val groupIndex = groupSets.indexOfFirst { it === currentSet }.coerceAtLeast(0)
    val exerciseFinished = sets.isNotEmpty() && sets.all { it.isCompleted }
    val pendingWarmups = sets.any { !it.isWorkingSet() && !it.isCompleted }
    val pendingWorking = sets.any { it.isWorkingSet() && !it.isCompleted }
    val autoRm = currentSet?.let { WorkoutMath.estimatedOneRepMax(it.weightKg, it.reps) } ?: 0.0
    val manualRm = currentSet?.manualRmKg?.takeIf { it > 0.0 }
    val availableVariants = remember(exercise?.id) {
        exercise?.let { WorkoutMath.variantsForEquipment(it.equipmentEn) }.orEmpty()
    }
    val activeVariant = remember(exercise?.id, exercise?.lastLoadMode) {
        exercise?.let { LoadVariant.parse(it.lastLoadMode) ?: WorkoutMath.defaultVariantFor(it.equipmentEn, it.slug) }
    }

    var kgText by remember(currentSet?.id ?: -1L, activeVariant) {
        val displayed = currentSet?.takeIf { it.weightKg > 0.0 }?.let {
            WorkoutMath.fromTotalKg(it.weightKg, activeVariant, barWeightKg, cablePlateKg)
        }
        mutableStateOf(displayed?.let { WorkoutMath.formatWeight(it) } ?: "")
    }
    var repsText by remember(currentSet?.id ?: -1L) {
        mutableStateOf(currentSet?.reps?.takeIf { it > 0 }?.toString() ?: "")
    }
    var suggestionHidden by remember(exerciseId) { mutableStateOf(false) }

    val prevInSession = groupSets.take(groupIndex).lastOrNull { it.weightKg > 0.0 || it.reps > 0 }
    val prevSession = prevSessionSets.filter { it.isWorkingSet() == currentIsWorking }
        .let { list -> list.getOrNull(groupIndex) ?: list.lastOrNull() }
    val prevInWeight = prevInSession?.takeIf { it.weightKg > 0.0 }?.let {
        WorkoutMath.formatWeight(WorkoutMath.fromTotalKg(it.weightKg, activeVariant, barWeightKg, cablePlateKg))
    } ?: "-"
    val prevInReps = prevInSession?.takeIf { it.reps > 0 }?.reps?.toString() ?: "-"
    val prevSessionWeight = prevSession?.takeIf { it.weightKg > 0.0 }?.let {
        WorkoutMath.formatWeight(WorkoutMath.fromTotalKg(it.weightKg, activeVariant, barWeightKg, cablePlateKg))
    } ?: "-"
    val prevSessionReps = prevSession?.takeIf { it.reps > 0 }?.reps?.toString() ?: "-"

    val isSuperset = supersetGroupId != null && supersetPartnerIds.size >= 2
    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                exerciseFinished -> GymColors.CompletedGreen.copy(alpha = 0.10f)
                isSuperset -> GymColors.SupersetViolet.copy(alpha = 0.06f)
                else -> GymColors.Surface
            }
        ),
        border = BorderStroke(
            2.dp,
            when {
                exerciseFinished -> GymColors.CompletedGreen
                isSuperset -> GymColors.SupersetViolet
                else -> GymColors.Primary
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isSuperset && supersetGroupId != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GymColors.SupersetViolet.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isEs) "SUPERSERIE • ${supersetRestSeconds}s" else "SUPERSET • ${supersetRestSeconds}s",
                        color = GymColors.SupersetViolet,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(supersetPartnerIds) { pid ->
                            val selected = pid == exerciseId
                            Surface(
                                onClick = { if (!selected) onFocusSupersetPartner(pid) },
                                color = if (selected) GymColors.SupersetViolet else GymColors.SurfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = exerciseMap[pid]?.displayName(lang) ?: "#$pid",
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) Color.White else GymColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isEs) "Separar superserie" else "Split superset",
                        tint = GymColors.SupersetViolet,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onDissolveSuperset(supersetGroupId) }
                    )
                }
            }
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val restingNow = restRemaining > 0
                val roomy = maxHeight > 560.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (roomy || restingNow) Modifier
                            else Modifier.verticalScroll(rememberScrollState())
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = when {
                        restingNow -> Arrangement.SpaceEvenly
                        roomy -> Arrangement.SpaceBetween
                        else -> Arrangement.spacedBy(10.dp)
                    }
                ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = exercise?.displayName(lang) ?: "#$exerciseId",
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenDetail() },
                    color = GymColors.Primary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (restRemaining <= 0) {
                    IconButton(onClick = onStartRest, modifier = Modifier.size(42.dp)) {
                        Icon(
                            Icons.Default.Timer,
                            contentDescription = if (isEs) "Iniciar descanso" else "Start rest",
                            tint = GymColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(onClick = onOpenAlternative, modifier = Modifier.size(42.dp)) {
                    Icon(
                        Icons.Default.SwapHoriz,
                        contentDescription = if (isEs) "Alternativa" else "Alternative",
                        tint = GymColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = onOpenPlateCalc, modifier = Modifier.size(42.dp)) {
                    Icon(
                        Icons.Default.Calculate,
                        contentDescription = "Discos",
                        tint = GymColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                ExerciseGifThumb(gifAsset = exercise?.gifAsset ?: "", size = 58.dp)
            }

            if (restRemaining > 0) {
                RestPanel(
                    restRemaining = restRemaining,
                    isEs = isEs,
                    onAdjustRest = onAdjustRest,
                    onSkipRest = onSkipRest
                )
            } else {
            ExerciseComparisonBanner(comparison = comparison, exerciseMap = exerciseMap, isEs = isEs)

            if (exerciseFinished) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(GymColors.CompletedGreen.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = GymColors.CompletedGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isEs) "Ejercicio terminado" else "Exercise finished",
                        color = GymColors.CompletedGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (suggestion != null && suggestion.weightKg > 0.0 && !suggestionHidden &&
                currentSet?.isWorkingSet() == true && !currentSet.isCompleted
            ) {
                SuggestionBanner(
                    suggestion = suggestion,
                    isEs = isEs,
                    onApply = {
                        val target = currentSet
                        if (target != null) {
                            kgText = WorkoutMath.formatWeight(suggestion.weightKg)
                            repsText = suggestion.repsMin.toString()
                            onUpdateSet(
                                target.copy(
                                    weightKg = suggestion.weightKg,
                                    reps = suggestion.repsMin,
                                    rir = suggestion.rirTarget,
                                    reachedFailure = false
                                )
                            )
                        }
                    },
                    onDismiss = { suggestionHidden = true }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                previousSet?.let { prev ->
                    NavPill(
                        label = WorkoutMath.setPositionLabel(prev, sets, isEs, includeTotal = false),
                        left = true,
                        isEs = isEs,
                        modifier = Modifier.weight(1f),
                        onClick = onPreviousSet
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(GymColors.SurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = positionLabel,
                        color = if (setType == SetType.WORKING) GymColors.TextPrimary else GymColors.WarmupAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                nextSet?.let { next ->
                    NavPill(
                        label = WorkoutMath.setPositionLabel(next, sets, isEs, includeTotal = false),
                        left = false,
                        isEs = isEs,
                        modifier = Modifier.weight(1f),
                        onClick = onNextSet
                    )
                }

                WarmupPill(
                    active = warmupMode,
                    isEs = isEs,
                    onClick = onToggleWarmupMode
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            if (exerciseFinished || currentSet?.isCompleted == true) GymColors.CompletedGreen else GymColors.SurfaceVariant
                        )
                        .clickable { currentSet?.let(onToggleCompleted) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = if (isEs) "Completar serie" else "Complete set",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(GymColors.SurfaceVariant)
                        .clickable { onCompleteAndAddSet() }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = GymColors.Primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Icon(
                            Icons.Default.Check,
                            contentDescription = if (isEs) "Completar y agregar serie" else "Complete and add set",
                            tint = GymColors.Primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (pendingWarmups && pendingWorking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GymColors.WarmupAmber.copy(alpha = 0.12f))
                        .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Whatshot,
                        contentDescription = null,
                        tint = GymColors.WarmupAmber,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isEs) "Calentamientos pendientes" else "Pending warmups",
                        color = GymColors.WarmupAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onSkipWarmups,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = if (isEs) "Saltear" else "Skip",
                            color = GymColors.WarmupAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }


            if (availableVariants.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableVariants) { variant ->
                        FilterChip(
                            selected = activeVariant == variant,
                            onClick = { onSelectLoadMode(variant) },
                            label = { Text(variant.label(lang), fontSize = 11.sp) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BigNumberPill(
                    label = activeVariant?.let {
                        if (it == LoadVariant.CABLE_PLATES || it == LoadVariant.MACHINE_STACK) {
                            if (isEs) "PLAQUITAS" else "PLATES"
                        } else if (isEs) "PESO" else "WEIGHT"
                    } ?: (if (isEs) "PESO" else "WEIGHT"),
                    value = kgText,
                    placeholder = if (activeVariant == LoadVariant.CABLE_PLATES || activeVariant == LoadVariant.MACHINE_STACK) "u" else "kg",
                    hint = prevInWeight.takeIf { it != "-" } ?: prevSessionWeight.takeIf { it != "-" },
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    onValueChange = { raw ->
                        kgText = raw
                        val parsed = raw.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val totalKg = WorkoutMath.toTotalKg(parsed, activeVariant, barWeightKg, cablePlateKg)
                        currentSet?.let { onUpdateSet(it.copy(weightKg = totalKg)) }
                    }
                )
                BigNumberPill(
                    label = "REPS",
                    value = repsText,
                    placeholder = "reps",
                    hint = prevInReps.takeIf { it != "-" } ?: prevSessionReps.takeIf { it != "-" },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        repsText = digits
                        currentSet?.let { onUpdateSet(it.copy(reps = digits.toIntOrNull() ?: 0)) }
                    }
                )
            }
            if (currentSet != null && currentSet.weightKg > 0.0 && activeVariant != null &&
                activeVariant != LoadVariant.DUMBBELL_TOTAL &&
                activeVariant != LoadVariant.CABLE_TOTAL &&
                activeVariant != LoadVariant.BARBELL_WITH_BAR &&
                activeVariant != LoadVariant.MACHINE_TOTAL
            ) {
                Text(
                    text = (if (isEs) "Total efectivo: " else "Effective total: ") + "${WorkoutMath.formatWeight(currentSet.weightKg)} kg",
                    color = GymColors.TextSecondary,
                    fontSize = 11.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = (if (isEs) "serie ant " else "prev set ") +
                        if (prevInWeight == "-" && prevInReps == "-") "-" else "${prevInWeight}×${prevInReps}",
                    color = GymColors.TextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    text = (if (isEs) "sesión ant " else "last session ") +
                        if (prevSessionWeight == "-" && prevSessionReps == "-") "-" else "${prevSessionWeight}×${prevSessionReps}",
                    color = GymColors.TextSecondary,
                    fontSize = 11.sp
                )
            }

            if (currentSet != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExtraPill(
                        text = if (currentSet.reachedFailure) (if (isEs) "Fallo ✓" else "Fail ✓") else (if (isEs) "Fallo" else "Fail"),
                        active = currentSet.reachedFailure,
                        activeColor = GymColors.DangerRed,
                        weightFraction = 1f,
                        onClick = { onToggleFailure(currentSet) }
                    )
                    ExtraPill(
                        text = when {
                            manualRm != null && autoRm > 0.0 ->
                                "RM ${WorkoutMath.formatWeight(manualRm)} · auto ${WorkoutMath.formatWeight(autoRm)}"
                            manualRm != null -> "RM ${WorkoutMath.formatWeight(manualRm)} · auto -"
                            autoRm > 0.0 -> "RM auto ${WorkoutMath.formatWeight(autoRm)}"
                            else -> "RM auto -"
                        },
                        active = manualRm != null,
                        activeColor = GymColors.WarmupAmber,
                        weightFraction = 1.35f,
                        onClick = { onEditRm(currentSet) }
                    )
                    ExtraPill(
                        text = if (isEs) "+ Serie" else "+ Set",
                        active = false,
                        activeColor = GymColors.TextSecondary,
                        weightFraction = 0.95f,
                        onClick = onExtraSet
                    )
                    ExtraPill(
                        text = if (isEs) "Quitar" else "Remove",
                        active = false,
                        activeColor = GymColors.TextSecondary,
                        weightFraction = 0.85f,
                        onClick = { onDeleteSet(currentSet.id) }
                    )
                }
                if (!usuallyTrainsToFailure || !currentSet.reachedFailure && currentSet.rir != null) {
                    RirChipsRow(
                        current = if (currentSet.reachedFailure) 0 else currentSet.rir,
                        isEs = isEs,
                        onSelect = { rir -> onSetRir(currentSet, rir) }
                    )
                }
                val isSmallIso = exercise != null && !exercise.isCompound() &&
                    VolumeCalculator.resolvePrimaryMuscles(exercise).any { it.isSmall }
                if (recommendSmallMuscleDrop && isSmallIso && currentSet.isCompleted &&
                    currentSet.reps in 1..9 && (currentSet.rir == null || currentSet.rir <= 2)
                ) {
                    Text(
                        text = if (isEs) {
                            "Tip científico: <10 reps en músculo chico — probá bajar el peso para trabajar 10–20 reps"
                        } else {
                            "Science tip: <10 reps on small muscle — try lowering weight for 10–20 reps"
                        },
                        color = GymColors.WarmupAmber,
                        fontSize = 11.sp
                    )
                }
            }
            }
        }
            }
        if (exerciseFinished) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onNextExercise, modifier = Modifier.weight(1f)) {
                    Text(if (isEs) "Siguiente ejercicio" else "Next exercise")
                }
                OutlinedButton(onClick = onExtraSet) {
                    Text(if (isEs) "Serie extra" else "Extra set")
                }
            }
        }
    }
}
}

/** Descanso a pantalla completa de la card: sólo timer y botón de saltar. */
@Composable
private fun RestPanel(
    restRemaining: Int,
    isEs: Boolean,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = if (isEs) "DESCANSO" else "REST",
            color = GymColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = WorkoutMath.formatDuration(restRemaining.toLong()),
            color = GymColors.Primary,
            fontSize = 76.sp,
            fontWeight = FontWeight.Bold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { onAdjustRest(-15) }) { Text("-15 s") }
            OutlinedButton(onClick = { onAdjustRest(15) }) { Text("+15 s") }
        }
        Button(
            onClick = onSkipRest,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GymColors.Primary)
        ) {
            Text(if (isEs) "Saltar descanso" else "Skip rest", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BigNumberPill(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    /** Guía gris con el valor de la sesión anterior; no se guarda hasta que el usuario escribe. */
    hint: String? = null,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier
            .height(112.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(GymColors.SurfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            color = GymColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (value.isEmpty()) {
                if (hint != null) {
                    Text(
                        text = hint,
                        color = GymColors.TextSecondary.copy(alpha = 0.45f),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(placeholder, color = GymColors.TextSecondary, fontSize = 20.sp)
                }
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = TextStyle(
                    color = GymColors.TextPrimary,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(GymColors.Primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PreviousLine(label: String, value: String) {
    Text(
        text = "$label $value",
        color = GymColors.TextSecondary,
        fontSize = 13.sp
    )
}

@Composable
private fun RowScope.ExtraPill(
    text: String,
    active: Boolean,
    activeColor: Color,
    weightFraction: Float = 1f,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .weight(weightFraction)
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (active) activeColor.copy(alpha = 0.18f) else GymColors.SurfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) activeColor else GymColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniTimerButton(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .padding(top = 3.dp)
            .width(width)
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (highlighted) GymColors.Primary.copy(alpha = 0.25f) else GymColors.Surface)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (highlighted) GymColors.Primary else GymColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun NavPill(
    label: String,
    left: Boolean,
    isEs: Boolean = true,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(GymColors.SurfaceVariant)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (left) {
            Icon(
                Icons.Default.ChevronLeft,
                contentDescription = if (isEs) "Serie anterior" else "Previous set",
                tint = if (enabled) GymColors.Primary else GymColors.Border,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            color = if (enabled) GymColors.Primary else GymColors.Border,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!left) {
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = if (isEs) "Serie siguiente" else "Next set",
                tint = if (enabled) GymColors.Primary else GymColors.Border,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/** Pill para marcar/desmarcar la serie actual como calentamiento. */
@Composable
private fun WarmupPill(
    active: Boolean,
    isEs: Boolean,
    onClick: () -> Unit
) {
    val toggleLabel = if (active) {
        if (isEs) "Quitar calentamiento" else "Remove warmup"
    } else {
        if (isEs) "Marcar calentamiento" else "Mark warmup"
    }
    Box(
        modifier = Modifier
            .width(50.dp)
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(if (active) GymColors.WarmupAmber.copy(alpha = 0.22f) else GymColors.SurfaceVariant)
            .clickable { onClick() }
            .semantics { contentDescription = toggleLabel },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isEs) "Calent." else "Warmup",
            color = if (active) GymColors.WarmupAmber else GymColors.TextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Chips de RIR (1 toque): 0..3, 4+ y "—" (sin dato). El 0 equivale a fallo. */
@Composable
private fun RirChipsRow(
    current: Int?,
    isEs: Boolean,
    onSelect: (Int?) -> Unit
) {
    val options = listOf("0" to 0, "1" to 1, "2" to 2, "3" to 3, "4+" to 4, "—" to null)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "RIR",
            color = GymColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(28.dp)
        )
        options.forEach { (label, value) ->
            val selected = when {
                value == null -> current == null
                value == 4 -> current != null && current >= 4
                else -> current == value
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(if (selected) GymColors.Primary.copy(alpha = 0.22f) else GymColors.SurfaceVariant)
                    .clickable { onSelect(value) }
                    .semantics { contentDescription = if (value == null) "Borrar RIR" else "RIR $label" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (selected) GymColors.Primary else GymColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Banner de progresión (WP1): muestra el target de la próxima sesión y permite aplicarlo. */
@Composable
private fun SuggestionBanner(
    suggestion: ProgressionTarget,
    isEs: Boolean,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GymColors.CompletedGreen.copy(alpha = 0.14f))
            .padding(start = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isEs) {
                "Sugerencia: ${WorkoutMath.formatWeight(suggestion.weightKg)} kg × ${suggestion.repsMin} · RIR ${suggestion.rirTarget}"
            } else {
                "Suggested: ${WorkoutMath.formatWeight(suggestion.weightKg)} kg × ${suggestion.repsMin} · RIR ${suggestion.rirTarget}"
            },
            color = GymColors.CompletedGreen,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        TextButton(
            onClick = onApply,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Text(if (isEs) "Usar" else "Use", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = if (isEs) "Ocultar sugerencia" else "Hide suggestion",
                tint = GymColors.TextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}


@Composable
private fun ExerciseComparisonBanner(
    comparison: ExerciseComparison?,
    exerciseMap: Map<Long, ExerciseEntity>,
    isEs: Boolean
) {
    if (comparison == null || !comparison.hasWarning) return
    val lang = if (isEs) AppLanguage.ES else AppLanguage.EN
    val messages = buildList {
        comparison.substitutedFromExerciseId?.let { id ->
            val name = exerciseMap[id]?.displayName(lang) ?: "#$id"
            add(if (isEs) "Reemplaza a $name" else "Replaces $name")
        }
        comparison.substitutedByExerciseId?.let { id ->
            val name = exerciseMap[id]?.displayName(lang) ?: "#$id"
            add(if (isEs) "La última vez se hizo $name" else "Last time: $name")
        }
        if (comparison.lastSessionOrder == null && comparison.substitutedByExerciseId == null) {
            add(if (isEs) "No estaba en la sesión anterior" else "Not in the last session")
        }
        if (comparison.differentOrder && comparison.lastSessionOrder != null) {
            add(
                if (isEs) "Distinto orden (antes #${comparison.lastSessionOrder})"
                else "Different order (was #${comparison.lastSessionOrder})"
            )
        }
    }
    if (messages.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(GymColors.WarmupAmber.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Warning,
            contentDescription = null,
            tint = GymColors.WarmupAmber,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = messages.joinToString(" · "),
            color = GymColors.WarmupAmber,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ExerciseCarousel(
    lang: AppLanguage,
    orderedIds: List<Long>,
    groupedSets: Map<Long, List<WorkoutSetEntity>>,
    exerciseMap: Map<Long, ExerciseEntity>,
    focusedId: Long?,
    currentExerciseId: Long?,
    warningByExercise: Map<Long, Boolean>,
    workoutStartedAt: Long,
    elapsedSeconds: Long,
    onFocus: (Long) -> Unit,
    onAddExercise: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val cardWidth = 112.dp
        val addWidth = 72.dp
        val gap = 8.dp
        val sidePadding = ((maxWidth - cardWidth) / 2).coerceAtLeast(0.dp)
        val scrollState = rememberScrollState()

        LaunchedEffect(focusedId, orderedIds) {
            val index = orderedIds.indexOf(focusedId)
            if (index >= 0) {
                val target = with(density) { ((cardWidth + gap) * index).roundToPx() }
                scrollState.animateScrollTo(target)
            }
        }

        fun elapsedFor(exerciseId: Long): Long {
            val boundary = orderedIds
                .takeWhile { it != exerciseId }
                .flatMap { groupedSets[it].orEmpty() }
                .mapNotNull { it.completedAt }
                .maxOrNull() ?: workoutStartedAt
            val now = workoutStartedAt + elapsedSeconds * 1000
            return ((now - boundary) / 1000).coerceAtLeast(0)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = sidePadding),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            orderedIds.forEach { exerciseId ->
                val exercise = exerciseMap[exerciseId]
                val sets = groupedSets[exerciseId].orEmpty()
                val done = sets.count { it.isCompleted }
                val isFocused = exerciseId == focusedId
                val isCurrent = exerciseId == currentExerciseId
                val workingSets = sets.filter { it.isWorkingSet() }
                val isCompleted = workingSets.isNotEmpty() && workingSets.all { it.isCompleted }
                val isSuperset = sets.any { !it.supersetGroupId.isNullOrBlank() }
                val hasWarning = warningByExercise[exerciseId] == true
                Card(
                    modifier = Modifier
                        .width(cardWidth)
                        .height(120.dp)
                        .clickable { onFocus(exerciseId) },
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isFocused && isSuperset -> GymColors.SupersetViolet.copy(alpha = 0.22f)
                            isFocused -> GymColors.Primary.copy(alpha = 0.18f)
                            isCompleted -> GymColors.CompletedGreen.copy(alpha = 0.12f)
                            isSuperset -> GymColors.SupersetViolet.copy(alpha = 0.10f)
                            else -> GymColors.Surface
                        }
                    ),
                    border = BorderStroke(
                        if (isFocused || isSuperset) 2.dp else 1.dp,
                        when {
                            isSuperset -> GymColors.SupersetViolet
                            isFocused -> GymColors.Primary
                            else -> GymColors.Border
                        }
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseGifThumb(gifAsset = exercise?.gifAsset ?: "", size = 28.dp)
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (isSuperset) {
                                    Text(
                                        text = "SS",
                                        color = GymColors.SupersetViolet,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                when {
                                    isCompleted -> Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = GymColors.CompletedGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    hasWarning -> Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = GymColors.WarmupAmber,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = exercise?.displayName(lang) ?: "#$exerciseId",
                            color = if (isFocused) GymColors.Primary else GymColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isCurrent && !isCompleted) {
                            Text(
                                text = (if (lang == AppLanguage.ES) "tiempo " else "time ") +
                                    WorkoutMath.formatDuration(elapsedFor(exerciseId)),
                                color = GymColors.FeederTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = "$done/${sets.size}",
                                color = GymColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Card(
                modifier = Modifier
                    .width(addWidth)
                    .height(120.dp)
                    .clickable { onAddExercise() },
                colors = CardDefaults.cardColors(containerColor = GymColors.Surface),
                border = BorderStroke(1.dp, GymColors.Primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = if (lang == AppLanguage.ES) "Agregar ejercicio" else "Add exercise",
                        tint = GymColors.Primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}


@Composable
private fun CompactNumberInput(
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(GymColors.SurfaceVariant)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = GymColors.TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                color = GymColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(GymColors.Primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AlternativeExerciseDialog(
    occupied: ExerciseEntity,
    allExercises: List<ExerciseEntity>,
    alreadyInWorkoutIds: Set<Long>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSelect: (ExerciseEntity) -> Unit,
    onCreate: ((String, String, String) -> Unit)? = null,
    adviceFor: (ExerciseEntity) -> SubstitutionAdvice? = { null },
    onMakeDefault: (ExerciseEntity) -> Unit = {}
) {
    val isEs = language == AppLanguage.ES
    var query by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    val options = remember(occupied, allExercises, alreadyInWorkoutIds, query) {
        AlternativeExerciseEngine.rankAlternatives(
            occupiedExercise = occupied,
            allExercises = allExercises,
            alreadyInWorkoutExerciseIds = alreadyInWorkoutIds,
            query = query
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = {
            Text(
                if (isEs) "Alternativa para ${occupied.displayName(language)}" else "Alternative for ${occupied.displayName(language)}"
            )
        },
        text = {
            Column(modifier = Modifier.height(380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isEs) "Buscar manual..." else "Manual search...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (query.isBlank() && options.autoSuggestions.isNotEmpty()) {
                        item {
                            Text(
                                text = if (isEs) "Sugerencias automáticas" else "Auto suggestions",
                                style = MaterialTheme.typography.labelLarge,
                                color = GymColors.Primary
                            )
                        }
                        items(options.autoSuggestions, key = { "auto_${it.exercise.id}" }) { cand ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelect(cand.exercise) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExerciseGifThumb(gifAsset = cand.exercise.gifAsset, size = 36.dp)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(cand.exercise.displayName(language), fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (isEs) cand.reasonEs else cand.reasonEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GymColors.TextSecondary
                                    )
                                    val advice = adviceFor(cand.exercise)
                                    if (advice != null && advice.suggestPermanent) {
                                        TextButton(
                                            onClick = { onMakeDefault(cand.exercise) },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text(
                                                text = if (isEs) {
                                                    "Usado ${advice.count} veces · hacer por defecto"
                                                } else {
                                                    "Used ${advice.count}x · make default"
                                                },
                                                fontSize = 11.sp,
                                                color = GymColors.Primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            text = if (isEs) "Catálogo manual" else "Manual catalog",
                            style = MaterialTheme.typography.labelLarge,
                            color = GymColors.TextSecondary
                        )
                    }
                    items(options.manualCatalog, key = { "man_${it.id}" }) { ex ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelect(ex) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseGifThumb(gifAsset = ex.gifAsset, size = 36.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(ex.displayName(language), fontWeight = FontWeight.Medium)
                                Text(
                                    "${ex.displayMuscle(language)} • ${ex.displayEquipment(language)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cerrar" else "Close") }
        },
        dismissButton = if (onCreate != null) {
            {
                TextButton(onClick = { showCreate = true }) {
                    Text(if (isEs) "+ Crear ejercicio" else "+ Create exercise")
                }
            }
        } else null
    )

    if (showCreate && onCreate != null) {
        CreateExerciseDialog(
            isEs = isEs,
            onDismiss = { showCreate = false },
            onCreate = { name, muscle, equipment ->
                showCreate = false
                onCreate(name, muscle, equipment)
            }
        )
    }
}

@Composable
private fun ManualRmDialog(
    isEs: Boolean,
    currentRm: Double,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit
) {
    var text by remember { mutableStateOf(if (currentRm > 0.0) WorkoutMath.formatWeight(currentRm) else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text(if (isEs) "RM manual (kg)" else "Manual RM (kg)") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(if (isEs) "Dejá vacío para automático" else "Leave blank for auto") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onSave(text.replace(',', '.').toDoubleOrNull()) }) {
                Text(if (isEs) "Guardar" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cancelar" else "Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickWorkoutNoteDialog(
    isEs: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<String>, String) -> Unit
) {
    val presetTags = if (isEs) {
        listOf("Dormí mal", "Pre-entreno", "Buena energía", "Estrés", "Dolor articular")
    } else {
        listOf("Slept poorly", "Pre-workout", "High energy", "Stressed", "Joint pain")
    }
    val selected = remember { mutableStateListOf<String>() }
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text(if (isEs) "Nota de sesión" else "Session Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presetTags.forEach { tag ->
                        val isSel = tag in selected
                        FilterChip(
                            selected = isSel,
                            onClick = { if (isSel) selected.remove(tag) else selected.add(tag) },
                            label = { Text(tag) }
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(if (isEs) "Detalle adicional..." else "Additional details...") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selected.isNotEmpty() || text.isNotBlank(),
                onClick = { onSave(selected.toList(), text) }
            ) {
                Text(if (isEs) "Guardar" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cancelar" else "Cancel") }
        }
    )
}

@Composable
private fun ExercisePickerDialog(
    exercises: List<ExerciseEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSelect: (ExerciseEntity) -> Unit,
    onCreate: ((String, String, String) -> Unit)? = null
) {
    val isEs = language == AppLanguage.ES
    var query by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    val filtered = remember(exercises, query) {
        exercises.filter { it.matchesQuery(query) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text(if (isEs) "Agregar Ejercicio" else "Add Exercise", color = GymColors.TextPrimary) },
        text = {
            Column(modifier = Modifier.height(360.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isEs) "Buscar (ES / EN)" else "Search (EN / ES)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered, key = { it.id }) { ex ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelect(ex) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseGifThumb(gifAsset = ex.gifAsset, size = 40.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.displayName(language), color = GymColors.TextPrimary, fontWeight = FontWeight.Medium)
                                Text(
                                    "${ex.displayMuscle(language)} • ${ex.displayEquipment(language)}",
                                    color = GymColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cerrar" else "Close") }
        },
        dismissButton = if (onCreate != null) {
            {
                TextButton(onClick = { showCreate = true }) {
                    Text(if (isEs) "+ Crear ejercicio" else "+ Create exercise")
                }
            }
        } else null
    )

    if (showCreate && onCreate != null) {
        CreateExerciseDialog(
            isEs = isEs,
            onDismiss = { showCreate = false },
            onCreate = { name, muscle, equipment ->
                showCreate = false
                onCreate(name, muscle, equipment)
            }
        )
    }
}

@Composable
private fun PlateCalculatorDialog(
    isEs: Boolean,
    initialKg: Double,
    barWeightKg: Double = 20.0,
    onDismiss: () -> Unit
) {
    var targetText by remember { mutableStateOf(WorkoutMath.formatWeight(initialKg)) }
    val targetKg = targetText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val plates = remember(targetKg, barWeightKg) { WorkoutMath.calculatePlatesPerSide(targetKg, barWeightKg) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = {
            val barLabel = WorkoutMath.formatWeight(barWeightKg)
            Text(
                if (isEs) "Calculadora de Discos (barra $barLabel kg)" else "Plate Calculator (${barLabel}kg bar)",
                color = GymColors.TextPrimary
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text(if (isEs) "Peso Objetivo (kg)" else "Target Weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (targetKg <= barWeightKg) {
                        val barLabel = WorkoutMath.formatWeight(barWeightKg)
                        if (isEs) "Solo barra ($barLabel kg) — sin discos." else "Bar only ($barLabel kg) — no plates needed."
                    } else if (plates.isEmpty()) {
                        if (isEs) "Sin combinación estándar." else "No standard plates match."
                    } else {
                        val prefix = if (isEs) "Por lado: " else "Per side: "
                        prefix + plates.joinToString(" + ") { "${WorkoutMath.formatWeight(it)}kg" }
                    },
                    color = GymColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Listo" else "Done") }
        }
    )
}

@Composable
private fun FinishWorkoutDialog(
    isEs: Boolean,
    completedSets: Int,
    volumeKg: Double,
    elapsedSeconds: Long,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text(if (isEs) "¿Finalizar Entreno?" else "Finish Workout?", color = GymColors.TextPrimary) },
        text = {
            Column {
                Text(
                    text = "${WorkoutMath.formatDuration(elapsedSeconds)} • $completedSets ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(volumeKg)} kg",
                    color = GymColors.TextSecondary,
                    fontSize = 13.sp
                )
                VolumeFunFacts.describe(volumeKg, if (isEs) AppLanguage.ES else AppLanguage.EN)?.let { fact ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = fact,
                        color = GymColors.CompletedGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isEs) "Notas (opcional)" else "Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(notes) },
                colors = ButtonDefaults.buttonColors(containerColor = GymColors.CompletedGreen)
            ) {
                Text(if (isEs) "Guardar Entreno" else "Save Workout")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Seguir" else "Keep Lifting") }
        }
    )
}

@Composable
private fun SupersetBuilderDialog(
    isEs: Boolean,
    lang: AppLanguage,
    canSaveToRoutine: Boolean,
    activeExercises: List<ExerciseEntity>,
    allExercises: List<ExerciseEntity>,
    exerciseMap: Map<Long, ExerciseEntity>,
    historySuggestions: List<SupersetSuggestion>,
    recommendedSuggestions: List<SupersetSuggestion>,
    defaultRestSeconds: Int,
    customSupersetRestSeconds: Int?,
    onChangeSupersetRest: (Int?) -> Unit,
    onConfirm: (List<Long>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIds = remember { mutableStateListOf<Long>() }
    var saveToRoutine by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val activeIdSet = remember(activeExercises) { activeExercises.map { it.id }.toSet() }
    val extraCandidates = remember(allExercises, activeIdSet, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else allExercises.filter { it.id !in activeIdSet && it.matchesQuery(searchQuery) }.take(6)
    }
    val effectiveRest = (customSupersetRestSeconds ?: defaultRestSeconds).coerceIn(30, 300)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEs) "Crear superserie (2–3)" else "Create superset (2–3)",
                color = GymColors.SupersetViolet,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canSaveToRoutine) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { saveToRoutine = !saveToRoutine },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = saveToRoutine, onCheckedChange = { saveToRoutine = it })
                        Text(
                            text = if (isEs) "Guardar siempre en esta rutina" else "Save permanently in this routine",
                            fontSize = 13.sp,
                            color = GymColors.TextPrimary
                        )
                    }
                }

                // Descanso de superserie rápido
                Surface(color = GymColors.SurfaceVariant, shape = RoundedCornerShape(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEs) "Descanso al final de ronda" else "Rest after round",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GymColors.TextPrimary
                            )
                            Text(
                                text = if (customSupersetRestSeconds == null) {
                                    if (isEs) "Predeterminado (${effectiveRest}s)" else "Default (${effectiveRest}s)"
                                } else {
                                    if (isEs) "Personalizado (${effectiveRest}s)" else "Custom (${effectiveRest}s)"
                                },
                                fontSize = 11.sp,
                                color = GymColors.TextSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { onChangeSupersetRest((effectiveRest - 15).coerceAtLeast(30)) }) {
                                Text("-15s", fontSize = 11.sp)
                            }
                            TextButton(onClick = { onChangeSupersetRest((effectiveRest + 15).coerceAtMost(300)) }) {
                                Text("+15s", fontSize = 11.sp)
                            }
                        }
                    }
                }

                if (historySuggestions.isNotEmpty()) {
                    Text(
                        text = if (isEs) "Tus superseries anteriores" else "Your past supersets",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GymColors.SupersetViolet
                    )
                    historySuggestions.take(3).forEach { sug ->
                        SupersetSuggestionRow(
                            suggestion = sug,
                            exerciseMap = exerciseMap,
                            lang = lang,
                            isEs = isEs,
                            onClick = { onConfirm(sug.exerciseIds, saveToRoutine) }
                        )
                    }
                }

                if (recommendedSuggestions.isNotEmpty()) {
                    Text(
                        text = if (isEs) "Recomendadas para tu rutina" else "Recommended for your routine",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GymColors.Primary
                    )
                    recommendedSuggestions.take(3).forEach { sug ->
                        SupersetSuggestionRow(
                            suggestion = sug,
                            exerciseMap = exerciseMap,
                            lang = lang,
                            isEs = isEs,
                            onClick = { onConfirm(sug.exerciseIds, saveToRoutine) }
                        )
                    }
                }

                Text(
                    text = if (isEs) "Mezclar ejercicios (${selectedIds.size}/3)" else "Mix exercises (${selectedIds.size}/3)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = GymColors.TextPrimary
                )
                activeExercises.forEach { ex ->
                    val checked = ex.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedIds.remove(ex.id)
                                else if (selectedIds.size < 3) selectedIds.add(ex.id)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                if (checked) selectedIds.remove(ex.id)
                                else if (selectedIds.size < 3) selectedIds.add(ex.id)
                            }
                        )
                        Text(ex.displayName(lang), fontSize = 13.sp, color = GymColors.TextPrimary)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (isEs) "Sumar otro ejercicio del catálogo..." else "Add another catalog exercise...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                extraCandidates.forEach { ex ->
                    val checked = ex.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedIds.remove(ex.id)
                                else if (selectedIds.size < 3) selectedIds.add(ex.id)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                if (checked) selectedIds.remove(ex.id)
                                else if (selectedIds.size < 3) selectedIds.add(ex.id)
                            }
                        )
                        Text("${ex.displayName(lang)} (+)", fontSize = 13.sp, color = GymColors.FeederTeal)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedIds.size >= 2,
                onClick = { onConfirm(selectedIds.toList(), saveToRoutine) },
                colors = ButtonDefaults.buttonColors(containerColor = GymColors.SupersetViolet)
            ) {
                Text(if (isEs) "Unir superserie" else "Create superset", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEs) "Cancelar" else "Cancel") }
        }
    )
}

@Composable
private fun SupersetSuggestionRow(
    suggestion: SupersetSuggestion,
    exerciseMap: Map<Long, ExerciseEntity>,
    lang: AppLanguage,
    isEs: Boolean,
    onClick: () -> Unit
) {
    val names = suggestion.exerciseIds.joinToString(" + ") { exerciseMap[it]?.displayName(lang) ?: "#$it" }
    Surface(
        onClick = onClick,
        color = GymColors.SupersetViolet.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, GymColors.SupersetViolet.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(names, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = GymColors.TextPrimary)
            Text(
                text = if (isEs) suggestion.reasonEs else suggestion.reasonEn,
                fontSize = 11.sp,
                color = GymColors.SupersetViolet
            )
        }
    }
}
