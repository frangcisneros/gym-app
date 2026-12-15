package com.gymapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    contentDescription = if (isEs) {
                                        "Iniciar rutina ${item.routine.name}"
                                    } else {
                                        "Start routine ${item.routine.name}"
                                    }
                                }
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
    var dropTarget by remember(workout.id) { mutableStateOf<WorkoutSetEntity?>(null) }
    var pendingFocusSetId by remember(workout.id) { mutableStateOf<Long?>(null) }
    var focusedExerciseId by remember(workout.id) { mutableStateOf<Long?>(null) }
    var focusedSetIndex by remember(workout.id) { mutableStateOf(0) }
    // Avance pendiente: mientras corre el descanso la card muestra sólo el timer.
    var pendingRestNextIndex by remember(workout.id) { mutableStateOf<Int?>(null) }
    // El próximo ejercicio de superserie vive en el ViewModel para sobrevivir a un reinicio (issue #33).
    val pendingRestNextExerciseId = state.restPendingNextExerciseId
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
    if (com.gymapp.BuildConfig.DEBUG) {
        // Traza de alta de ejercicio: que ve el render vs lo que hay en DB.
        androidx.compose.runtime.LaunchedEffect(state.activeSets.size, orderedIds) {
            println(
                "[DBG285] sets=" + state.activeSets.size +
                    " exIds=" + state.activeSets.map { it.exerciseId }.distinct() +
                    " ordered=" + orderedIds +
                    " exMap=" + state.exerciseMap.size
            )
        }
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
        restWasRunning = false
    }

    // Al insertar un drop, enfocarlo en cuanto llega a la lista reactiva.
    LaunchedEffect(pendingFocusSetId, focusedSets) {
        val target = pendingFocusSetId ?: return@LaunchedEffect
        val index = focusedSets.indexOfFirst { it.id == target }
        if (index >= 0) {
            focusedSetIndex = index
            pendingFocusSetId = null
        }
    }

    // Al terminar (o saltar) el descanso, pasa a la serie o ejercicio que seguía.
    LaunchedEffect(state.restRemainingSeconds, pendingRestNextIndex, pendingRestNextExerciseId) {
        if (state.restRemainingSeconds > 0) {
            restWasRunning = true
        } else if (restWasRunning && (pendingRestNextExerciseId != null || pendingRestNextIndex != null)) {
            val nextEx = pendingRestNextExerciseId
            if (nextEx != null) {
                // Fin de ronda de superserie: el foco vuelve al primero del grupo.
                focusedExerciseId = nextEx
            } else if (pendingRestNextIndex != null) {
                focusedSetIndex = pendingRestNextIndex!!
            }
            pendingRestNextIndex = null
            restWasRunning = false
            if (nextEx != null) viewModel.clearRestPendingNextExercise()
        }
    }

    // Foco de teclado: el scrim suave va detrás del contenido para no tapar la card.
    var editingField by remember(workout.id) { mutableStateOf(false) }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val keyboardOpen = editingField && imeVisible

    Box(modifier = Modifier.fillMaxSize()) {
    if (keyboardOpen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f))
                .semantics {
                    contentDescription = if (isEs) "Fondo atenuado" else "Dimmed background"
                }
        )
    }
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        // Header: sesión, volumen acumulado y PR en vivo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GymColors.Surface)
                // Padding corto: el alto ahorrado se lo queda la card.
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Stats a todo el ancho: a 1.5x entra en una linea y no empuja la card.
            Text(
                text = "${WorkoutMath.formatDuration(elapsedSeconds)} • ${sessionVol.workingSetsCount} ${if (isEs) "series" else "sets"} • ${WorkoutMath.formatWeight(sessionVol.totalVolumeKg)} kg",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = GymColors.Primary,
                maxLines = 2
            )
            // Iconos + Descartar + Finalizar en una fila: los botones se reparten el sobrante.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showWorkoutCharts = true }) {
                    Icon(Icons.Default.ShowChart, contentDescription = if (isEs) "Estadísticas" else "Stats")
                }
                IconButton(onClick = { showFeedback = true }) {
                    Icon(Icons.Default.Feedback, contentDescription = "Feedback")
                }
                IconButton(onClick = { showNoteDialog = true }) {
                    Icon(Icons.Default.EditNote, contentDescription = if (isEs) "Nota" else "Note")
                }
                TextButton(
                    onClick = { viewModel.discardWorkout() },
                    // "Descartar" es mas largo que "Finalizar": se lleva el ancho que necesita.
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                ) {
                    Text(if (isEs) "Descartar" else "Discard", color = GymColors.DangerRed)
                }
                Button(
                    onClick = { showFinishDialog = true },
                    modifier = Modifier.weight(1f).padding(start = 6.dp).heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GymColors.CompletedGreen),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(if (isEs) "Finalizar" else "Finish", fontWeight = FontWeight.Bold)
                }
            }

            // Chips de volumen por musculo + accion de superserie: la fila llena el ancho.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Con tipografia grande entran menos chips sin partir el texto.
                val bigFont = LocalDensity.current.fontScale >= 1.25f
                val muscles = sessionVol.byMuscle.values.sortedByDescending { it.effectiveSets }
                    .take(if (bigFont) 2 else 4)
                if (orderedIds.isNotEmpty()) {
                    Surface(
                        onClick = { showSupersetDialog = true },
                        // Sin chips ocupa la fila entera: no queda un bloque vacio al costado.
                        modifier = if (muscles.isEmpty()) Modifier.weight(1f) else Modifier,
                        color = GymColors.SupersetViolet.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GymColors.SupersetViolet.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = if (isEs) "⚡ Superserie" else "⚡ Superset",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GymColors.SupersetViolet,
                            textAlign = if (muscles.isEmpty()) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (muscles.isNotEmpty()) {
                    // Chips con weight: se reparten el ancho y el texto envuelve, nunca se recorta.
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        muscles.forEach { m ->
                            Surface(
                                modifier = Modifier.weight(1f),
                                color = GymColors.SurfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "${m.muscle.label(lang)}: ${WorkoutMath.formatWeight(m.effectiveSets)}s",
                                    fontSize = 11.sp,
                                    color = GymColors.TextPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // PR Achievement Banner: se va solo para no comerse el alto de la card.
            state.recentPrAlert?.let { pr ->
                LaunchedEffect(pr) {
                    delay(4_000)
                    viewModel.dismissPrAlert()
                }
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (focusedId != null && focusedExercise != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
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
                        if (nextEx != null) {
                            // Ronda de superserie terminada: foco al primero del grupo.
                            focusedExerciseId = nextEx
                        } else {
                            val target = pendingRestNextIndex
                                ?: (safeSetIndex + 1).takeIf {
                                    it < focusedSets.size && focusedSets.getOrNull(safeSetIndex)?.isCompleted == true
                                }
                            if (target != null) focusedSetIndex = target
                        }
                        pendingRestNextIndex = null
                        restWasRunning = false
                        if (nextEx != null) viewModel.clearRestPendingNextExercise()
                    },
                    onOpenDetail = { detailExercise = focusedExercise },
                    onOpenAlternative = { replaceTargetExercise = focusedExercise },
                    onOpenPlateCalc = {
                        val defaultKg = focusedSets.lastOrNull { it.weightKg > 0.0 }?.weightKg ?: 60.0
                        plateTargetKg = defaultKg
                    },
                    warmupMode = state.warmupMode,
                    logWarmupSets = state.preferences.logWarmupSets,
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
                            viewModel.completeSetInMode(current)
                        }
                        viewModel.addSet(focusedId)
                        val nextIdx = WorkoutMath.nextSetIndexAfterCompleteAndAdd(safeSetIndex, focusedSets)
                        // Issue #33: check+plus tiene que seguir la misma lógica de superserie que OK.
                        val ssStep = if (current != null && !state.warmupMode &&
                            current.isWorkingSet() && current.supersetGroupId != null
                        ) {
                            SupersetEngine.nextStepAfterSet(
                                activeSets = state.activeSets,
                                completedSet = current.copy(isCompleted = true),
                                orderedExerciseIds = orderedIds
                            )
                        } else {
                            null
                        }
                        if (ssStep != null && !ssStep.shouldStartRest && ssStep.nextExerciseId != null) {
                            // Queda un compañero de ronda: se salta sin descanso.
                            focusedExerciseId = ssStep.nextExerciseId
                        } else if (ssStep == null && !state.warmupMode &&
                            current?.isWorkingSet() == true && state.preferences.autoAdvanceOnComplete
                        ) {
                            pendingRestNextIndex = nextIdx
                        } else if (ssStep == null) {
                            focusedSetIndex = nextIdx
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
                        viewModel.completeSetInMode(set)
                        // Un drop no abre descanso ni avanza solo: el usuario agrega el siguiente o sigue.
                        if (!wasCompleted && !set.isDropSet()) {
                            val isFreeWorkout = state.activeWorkout?.routineId == null
                            val ssStep = if (!state.warmupMode && set.isWorkingSet() && set.supersetGroupId != null) {
                                SupersetEngine.nextStepAfterSet(state.activeSets, set.copy(isCompleted = true), orderedIds)
                            } else null

                            if (ssStep != null && !ssStep.shouldStartRest && ssStep.nextExerciseId != null) {
                                // Sigue la misma ronda de superserie: salta sin descanso al otro ejercicio.
                                focusedExerciseId = ssStep.nextExerciseId
                            } else if (ssStep != null && ssStep.shouldStartRest) {
                                // Ronda cerrada: el ViewModel ya guardó el primero del grupo para el
                                // final del descanso (independiente de autoAdvanceOnComplete).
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
                        restWasRunning = false
                    },
                    onDissolveSuperset = { groupId ->
                        viewModel.dissolveSuperset(groupId, saveToRoutine = state.activeWorkout?.routineId != null)
                    },
                    onRequestDrop = { dropTarget = it },
                    modifier = Modifier.fillMaxSize(),
                    editing = keyboardOpen,
                    onEditingChanged = { editingField = it }
                )
                }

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
        // Con el teclado abierto se oculta para que la card y el campo entren sobre el IME.
        if (!keyboardOpen && focusedId != null && focusedExercise != null) {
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
                    onReorder = { id, toIndex ->
                        viewModel.reorderSessionExercise(id, toIndex)
                    },
                    onAddExercise = { showAddExercise = true }
                )
            }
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

    dropTarget?.let { parent ->
        val parentExercise = state.exerciseMap[parent.exerciseId]
        val dropVariant = parentExercise?.let {
            LoadVariant.parse(it.lastLoadMode) ?: WorkoutMath.defaultVariantFor(it.equipmentEn, it.slug)
        }
        val recommendedTotal = viewModel.recommendDropWeightKg(parent.exerciseId, parent.weightKg)
            ?: (parent.weightKg * 0.9)
        DropSetDialog(
            isEs = isEs,
            initialWeight = WorkoutMath.fromTotalKg(
                recommendedTotal,
                dropVariant,
                state.preferences.barWeightKg,
                state.preferences.defaultCablePlateKg
            ),
            onDismiss = { dropTarget = null },
            onConfirm = { displayWeight ->
                val totalKg = WorkoutMath.toTotalKg(
                    displayWeight,
                    dropVariant,
                    state.preferences.barWeightKg,
                    state.preferences.defaultCablePlateKg
                )
                viewModel.addDropSet(
                    exerciseId = parent.exerciseId,
                    parentSet = parent,
                    weightKg = totalKg.takeIf { it > 0.0 },
                    onInserted = { id -> pendingFocusSetId = id }
                )
                dropTarget = null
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
    logWarmupSets: Boolean = true,
    onToggleWarmupMode: () -> Unit = {},
    onExtraSet: () -> Unit = {},
    onNextExercise: () -> Unit = {},
    onSkipWarmups: () -> Unit = {},
    onToggleFailure: (WorkoutSetEntity) -> Unit,
    onSetRir: (WorkoutSetEntity, Int?) -> Unit,
    onEditRm: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (Long) -> Unit,
    suggestion: ProgressionTarget? = null,
    barWeightKg: Double = 20.0,
    cablePlateKg: Double = 5.0,
    recommendSmallMuscleDrop: Boolean = true,
    onSelectLoadMode: (LoadVariant) -> Unit = {},
    supersetGroupId: String? = null,
    supersetPartnerIds: List<Long> = emptyList(),
    supersetRestSeconds: Int = 90,
    onFocusSupersetPartner: (Long) -> Unit = {},
    onDissolveSuperset: (String) -> Unit = {},
    onRequestDrop: (WorkoutSetEntity) -> Unit = {},
    editing: Boolean = false,
    onEditingChanged: (Boolean) -> Unit = {},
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
    val workingNonDrop = sets.filter { it.isWorkingSet() && !it.isDropSet() }
    val exerciseFinished = if (workingNonDrop.isNotEmpty()) {
        workingNonDrop.all { it.isCompleted }
    } else {
        sets.isNotEmpty() && sets.all { it.isCompleted }
    }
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

    // Los calentamientos arrancan con el campo vacío: su plan se muestra sólo como fantasma.
    var kgText by remember(currentSet?.id ?: -1L, activeVariant) {
        val displayed = currentSet?.takeIf { it.isWorkingSet() && it.weightKg > 0.0 }?.let {
            WorkoutMath.fromTotalKg(it.weightKg, activeVariant, barWeightKg, cablePlateKg)
        }
        mutableStateOf(displayed?.let { WorkoutMath.formatWeight(it) } ?: "")
    }
    var repsText by remember(currentSet?.id ?: -1L) {
        mutableStateOf(currentSet?.takeIf { it.isWorkingSet() }?.reps?.takeIf { it > 0 }?.toString() ?: "")
    }
    var suggestionHidden by remember(exerciseId) { mutableStateOf(false) }
    // Peso del banner en la unidad de display elegida (plaquitas, por mano, etc.), no en kg totales.
    val suggestionDisplayWeight = suggestion?.let {
        WorkoutMath.fromTotalKg(it.weightKg, activeVariant, barWeightKg, cablePlateKg)
    }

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
    val isWarmupSet = currentSet?.isWorkingSet() == false
    // Calentamiento: el plan de la fila va como fantasma del campo (no como valor real).
    val plannedWeightHint = currentSet
        ?.takeIf { isWarmupSet && it.weightKg > 0.0 }
        ?.let { WorkoutMath.formatWeight(WorkoutMath.fromTotalKg(it.weightKg, activeVariant, barWeightKg, cablePlateKg)) }
    val plannedRepsHint = currentSet?.takeIf { isWarmupSet && it.reps > 0 }?.reps?.toString()
    val previousWeightHint = WorkoutMath.previousFieldHint(
        prevInWeight.takeIf { it != "-" } ?: prevSessionWeight.takeIf { it != "-" },
        isEs = isEs
    )
    val previousRepsHint = WorkoutMath.previousFieldHint(
        prevInReps.takeIf { it != "-" } ?: prevSessionReps.takeIf { it != "-" },
        isEs = isEs
    )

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
        BoxWithConstraints {
            // Alturas chicas o tipografía agrandada: modo compacto, sin scroll y con todo tapeable.
            val compact = maxHeight < 560.dp || LocalDensity.current.fontScale >= 1.25f
            // lean: teclado abierto + card compacta. Se ocultan las filas opcionales.
            val lean = editing && compact
            val padH = if (compact) 8.dp else 12.dp
            val padV = if (lean) 4.dp else if (compact) 6.dp else 10.dp
            val iconSize = if (compact) 18.dp else 22.dp
            val restingNow = restRemaining > 0
            // La card llena el slot entre header y carrusel (sin scroll) y reparte el alto entre sus filas.
            Column(modifier = Modifier.fillMaxSize()) {
                if (isSuperset && supersetGroupId != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GymColors.SupersetViolet.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            // Piso tactil: cada chip de la superserie mide 48 dp.
                            .heightIn(min = 48.dp),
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
                            // Alto por contenido: el chip crece si el nombre necesita 2 lineas.
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(supersetPartnerIds) { pid ->
                                val selected = pid == exerciseId
                                Surface(
                                    onClick = { if (!selected) onFocusSupersetPartner(pid) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    color = if (selected) GymColors.SupersetViolet else GymColors.SurfaceVariant,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = exerciseMap[pid]?.displayName(lang) ?: "#$pid",
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) Color.White else GymColors.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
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
                if (restingNow) {
                    // Descanso: ocupa todo el alto de la card (sin lista de filas).
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = padH, vertical = padV),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RestPanel(
                            restRemaining = restRemaining,
                            isEs = isEs,
                            compact = compact,
                            onAdjustRest = onAdjustRest,
                            onSkipRest = onSkipRest
                        )
                    }
                } else {
                    // Filas declaradas desde el estado: agregar/quitar una reacomoda el reparto solo.
                    // weight = proporción del alto; priority = orden de descarte cuando falta alto.
                    val rows = mutableListOf<CardRowSpec>()
                    // Siempre tactil: el nombre abre el detalle y los icon buttons exigen 48 dp.
                    // Peso alto a proposito: el sobrante va al nombre (necesita 3 lineas reales) y no
                    // a la fila de valores, donde se lee como aire y rompe el tope de 12 dp del E2E #35.
                    rows += CardRowSpec("title", 4.8f, touchable = true, priority = 0) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        ) {
                            // El thumbnail ocupa el alto de la fila (tope 96 dp): sin aire muerto.
                            val thumbSize = minOf(maxHeight, 120.dp)
                            // El contenido llena el alto asignado: el sobrante estira, no deja aire.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // El area clickeable del nombre llena la fila: el texto queda
                                // centrado y el alto asignado no se ve como aire muerto.
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { onOpenDetail() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = exercise?.displayName(lang) ?: "#$exerciseId",
                                        color = GymColors.Primary,
                                        style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        // Interlineado corto: 3 lineas de nombre entran en la fila.
                                        lineHeight = 16.sp,
                                        // Nombre completo: 3 lineas si hace falta (la fila crece con el plan).
                                        maxLines = 3,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                                // Con el teclado abierto sólo queda el nombre: la card no puede scrollear.
                                if (!lean) {
                                    if (restRemaining <= 0) {
                                        IconButton(
                                            onClick = onStartRest,
                                            modifier = Modifier.fillMaxHeight()
                                        ) {
                                            Icon(
                                                Icons.Default.Timer,
                                                contentDescription = if (isEs) "Iniciar descanso" else "Start rest",
                                                tint = GymColors.TextSecondary,
                                                modifier = Modifier.size(iconSize)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onOpenAlternative,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        Icon(
                                            Icons.Default.SwapHoriz,
                                            contentDescription = if (isEs) "Alternativa" else "Alternative",
                                            tint = GymColors.TextSecondary,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    IconButton(
                                        onClick = onOpenPlateCalc,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        Icon(
                                            Icons.Default.Calculate,
                                            contentDescription = "Discos",
                                            tint = GymColors.TextSecondary,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                    // La demo cuenta como contenido: se anuncia y no deja aire a la derecha.
                                    ExerciseGifThumb(
                                        gifAsset = exercise?.gifAsset ?: "",
                                        size = thumbSize,
                                        modifier = Modifier.semantics {
                                            contentDescription = if (isEs) "Demostración del ejercicio" else "Exercise demo"
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (!lean && comparison != null && comparison.hasWarning) {
                        rows += CardRowSpec("comparison", 0.75f, touchable = false, priority = 2) {
                            ExerciseComparisonBanner(
                                comparison = comparison,
                                exerciseMap = exerciseMap,
                                isEs = isEs,
                                compact = compact,
                                modifier = Modifier.fillMaxHeight()
                            )
                        }
                    }

                    if (exerciseFinished) {
                        rows += CardRowSpec("finished", 0.7f, touchable = false, priority = 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GymColors.CompletedGreen.copy(alpha = 0.18f))
                                    .padding(horizontal = 10.dp),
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
                    }

                    if (!lean && suggestion != null && (suggestionDisplayWeight ?: 0.0) > 0.0 && !suggestionHidden &&
                        currentSet?.isWorkingSet() == true && !currentSet.isCompleted
                    ) {
                        rows += CardRowSpec("suggestion", 0.85f, touchable = true, priority = 2) {
                            SuggestionBanner(
                                suggestion = suggestion,
                                displayWeightKg = suggestionDisplayWeight ?: 0.0,
                                isEs = isEs,
                                compact = compact,
                                modifier = Modifier.fillMaxHeight(),
                                onApply = {
                                    val target = currentSet
                                    val shown = suggestionDisplayWeight ?: 0.0
                                    if (target != null) {
                                        val totalKg = WorkoutMath.toTotalKg(shown, activeVariant, barWeightKg, cablePlateKg)
                                        kgText = WorkoutMath.formatWeight(shown)
                                        repsText = suggestion.repsMin.toString()
                                        onUpdateSet(
                                            target.copy(
                                                weightKg = totalKg,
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
                    }

                    // Navegación de series: último recurso de descarte (priority 4), sólo con teclado.
                    rows += CardRowSpec("nav", 1f, touchable = true, priority = 4) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            previousSet?.let { prev ->
                                NavPill(
                                    label = WorkoutMath.setPositionLabel(prev, sets, isEs, includeTotal = false),
                                    left = true,
                                    isEs = isEs,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    onClick = onPreviousSet
                                )
                            }
                            // Etiqueta estática: sin fondo de pastilla para que no parezca un botón.
                            Box(
                                modifier = Modifier
                                    .weight(1.25f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = positionLabel,
                                    color = if (setType == SetType.WORKING) GymColors.TextPrimary else GymColors.WarmupAmber,
                                    fontSize = if (compact) 10.sp else 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            nextSet?.let { next ->
                                NavPill(
                                    label = WorkoutMath.setPositionLabel(next, sets, isEs, includeTotal = false),
                                    left = false,
                                    isEs = isEs,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    onClick = onNextSet
                                )
                            }

                            if (logWarmupSets) {
                                WarmupPill(
                                    active = warmupMode,
                                    isEs = isEs,
                                    compact = compact,
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .fillMaxHeight(),
                                    onClick = onToggleWarmupMode
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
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
                                    modifier = Modifier.size(if (compact) 20.dp else 26.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.25f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(GymColors.SurfaceVariant)
                                    .clickable { onCompleteAndAddSet() },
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
                                        modifier = Modifier.size(if (compact) 13.dp else 16.dp)
                                    )
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = if (isEs) "Completar y agregar serie" else "Complete and add set",
                                        tint = GymColors.Primary,
                                        modifier = Modifier.size(if (compact) 15.dp else 18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (logWarmupSets && !compact && pendingWarmups && pendingWorking) {
                        rows += CardRowSpec("pendingWarmups", 0.85f, touchable = true, priority = 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GymColors.WarmupAmber.copy(alpha = 0.12f))
                                    .padding(start = 10.dp, end = 2.dp),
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
                                    modifier = Modifier.heightIn(min = 48.dp),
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
                    }

                    if (!lean && availableVariants.size > 1) {
                        rows += CardRowSpec("variants", 1f, touchable = true, priority = 3) {
                            // Row con pesos y no LazyRow: cualquier scroller >= 46 dp dentro de la card
                            // lo toma el E2E de #26 como scroll vertical. Las variantes son 3 como máximo.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                availableVariants.forEach { variant ->
                                    FilterChip(
                                        selected = activeVariant == variant,
                                        onClick = { onSelectLoadMode(variant) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        label = {
                                            Text(
                                                text = variant.label(lang),
                                                fontSize = if (compact) 9.sp else 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    rows += CardRowSpec("values", 2.6f, touchable = true, priority = 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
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
                                hint = plannedWeightHint ?: previousWeightHint,
                                keyboardType = KeyboardType.Decimal,
                                modifier = Modifier.weight(1f),
                                onEditingChanged = onEditingChanged,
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
                                hint = plannedRepsHint ?: previousRepsHint,
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f),
                                onEditingChanged = onEditingChanged,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }
                                    repsText = digits
                                    currentSet?.let { onUpdateSet(it.copy(reps = digits.toIntOrNull() ?: 0)) }
                                }
                            )
                        }
                    }

                    if (!compact && currentSet != null && currentSet.weightKg > 0.0 && activeVariant != null &&
                        activeVariant != LoadVariant.DUMBBELL_TOTAL &&
                        activeVariant != LoadVariant.CABLE_TOTAL &&
                        activeVariant != LoadVariant.BARBELL_WITH_BAR &&
                        activeVariant != LoadVariant.MACHINE_TOTAL
                    ) {
                        rows += CardRowSpec("total", 0.35f, touchable = false, priority = 1, stretch = false) {
                            Text(
                                text = (if (isEs) "Total efectivo: " else "Effective total: ") + "${WorkoutMath.formatWeight(currentSet.weightKg)} kg",
                                color = GymColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!compact) {
                        rows += CardRowSpec("history", 0.4f, touchable = false, priority = 1, stretch = false) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = (if (isEs) "serie ant " else "prev set ") +
                                        if (prevInWeight == "-" && prevInReps == "-") "-" else "${prevInWeight}×${prevInReps}",
                                    color = GymColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = (if (isEs) "sesión ant " else "last session ") +
                                        if (prevSessionWeight == "-" && prevSessionReps == "-") "-" else "${prevSessionWeight}×${prevSessionReps}",
                                    color = GymColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (currentSet != null) {
                        val isSmallIso = exercise != null && !exercise.isCompound() &&
                            VolumeCalculator.resolvePrimaryMuscles(exercise).any { it.isSmall }
                        if (!compact && recommendSmallMuscleDrop && isSmallIso && currentSet.isCompleted &&
                            currentSet.reps in 1..9 && (currentSet.rir == null || currentSet.rir <= 2)
                        ) {
                            rows += CardRowSpec("tip", 0.7f, touchable = false, priority = 1, stretch = false) {
                                Text(
                                    text = if (isEs) {
                                        "Tip científico: <10 reps en músculo chico — probá bajar el peso para trabajar 10–20 reps"
                                    } else {
                                        "Science tip: <10 reps on small muscle — try lowering weight for 10–20 reps"
                                    },
                                    color = GymColors.WarmupAmber,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        rows += CardRowSpec("extras", 1.1f, touchable = true, priority = 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ExtraPill(
                                    text = if (currentSet.reachedFailure) (if (isEs) "Fallo ✓" else "Fail ✓") else (if (isEs) "Fallo" else "Fail"),
                                    active = currentSet.reachedFailure,
                                    activeColor = GymColors.DangerRed,
                                    weightFraction = 1f,
                                    compact = compact,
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
                                    compact = compact,
                                    onClick = { onEditRm(currentSet) }
                                )
                                if (currentSet.isWorkingSet() && currentSet.weightKg > 0.0) {
                                    ExtraPill(
                                        text = "Drop",
                                        active = false,
                                        activeColor = GymColors.Primary,
                                        weightFraction = 0.85f,
                                        compact = compact,
                                        onClick = { onRequestDrop(currentSet) }
                                    )
                                }
                                ExtraPill(
                                    text = if (isEs) "+ Serie" else "+ Set",
                                    active = false,
                                    activeColor = GymColors.TextSecondary,
                                    weightFraction = 0.95f,
                                    compact = compact,
                                    onClick = onExtraSet
                                )
                                ExtraPill(
                                    text = if (isEs) "Quitar" else "Remove",
                                    active = false,
                                    activeColor = GymColors.TextSecondary,
                                    weightFraction = 0.85f,
                                    compact = compact,
                                    onClick = { onDeleteSet(currentSet.id) }
                                )
                            }
                        }
                        rows += CardRowSpec("rir", 1.1f, touchable = true, priority = 0) {
                            RirChipsRow(
                                current = if (currentSet.reachedFailure) 0 else currentSet.rir,
                                isEs = isEs,
                                compact = compact,
                                onSelect = { rir -> onSetRir(currentSet, rir) }
                            )
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val available = (maxHeight - padV * 2).coerceAtLeast(0.dp)
                        val baseGap = when {
                            lean -> 6.dp
                            compact -> 8.dp
                            else -> 10.dp
                        }
                        // La matematica del reparto vive en CardRowPlan.kt (Kotlin puro).
                        val plan = planCardRows(
                            demands = rows.map { RowDemand(it.key, it.weight, it.touchable, it.priority, it.stretch) },
                            availableDp = available.value,
                            baseGapDp = baseGap.value
                        )
                        val contentByKey = rows.associateBy { it.key }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = padH, vertical = padV),
                            verticalArrangement = Arrangement.spacedBy(plan.gapDp.dp)
                        ) {
                            plan.slots.forEach { slot ->
                                // La key preserva el estado/foco de cada fila cuando el plan
                                // agrega o quita filas (p. ej. al abrir el teclado).
                                key(slot.key) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(slot.heightDp.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        contentByKey[slot.key]?.content?.invoke()
                                    }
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
}

/**
 * Fila declarada de la card activa: sólo el mapeo a Compose.
 * El reparto de alto vive en CardRowPlan.kt (Kotlin puro, sin dependencias de UI).
 *
 * [priority] es el orden de descarte cuando el alto no alcanza (el plan lo ordena
 * por prioridad creciente, no por el número solo):
 *  0 = núcleo (nunca se oculta): título, PESO/REPS, extras y RIR.
 *  1 = textos secundarios: total efectivo, serie/sesión anterior, tip de músculo chico.
 *  3 = variantes de carga: se descartan antes que el aviso de sugerencia.
 *  2 = banners opcionales: comparación, sugerencia, calentamientos pendientes, ejercicio terminado.
 *  4 = navegación de series (último recurso, sólo con el teclado abierto).
 */
private class CardRowSpec(
    val key: String,
    val weight: Float,
    val touchable: Boolean,
    val priority: Int,
    val stretch: Boolean = true,
    val content: @Composable () -> Unit
)

/** Descanso a pantalla completa de la card: sólo timer y botón de saltar. */
@Composable
private fun RestPanel(
    restRemaining: Int,
    isEs: Boolean,
    compact: Boolean = false,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 18.dp)
    ) {
        Text(
            text = if (isEs) "DESCANSO" else "REST",
            color = GymColors.TextSecondary,
            fontSize = if (compact) 11.sp else 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = WorkoutMath.formatDuration(restRemaining.toLong()),
            color = GymColors.Primary,
            fontSize = if (compact) 48.sp else 76.sp,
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
                .heightIn(min = 48.dp)
                .height(if (compact) 48.dp else 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GymColors.Primary)
        ) {
            Text(if (isEs) "Saltar descanso" else "Skip rest", fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BigNumberPill(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    /** Avisa cuando el campo toma o pierde foco para mostrar/ocultar el scrim del teclado. */
    onEditingChanged: (Boolean) -> Unit = {},
    /** Texto secundario con el set anterior (p. ej. "ant. 50×11"); nunca se precarga en el campo. */
    hint: String? = null,
    onValueChange: (String) -> Unit
) {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val fontScale = LocalDensity.current.fontScale
    // La fila le da el alto: la tipografía se deriva de ese alto real (compensando fontScale),
    // así el número nunca queda recortado ni chico cuando la card cambia de tamaño.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(GymColors.SurfaceVariant)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        val innerHeight = maxHeight.value
        val valueSize = (innerHeight * 0.40f / fontScale).coerceIn(18f, 44f)
        val labelSize = (innerHeight * 0.13f / fontScale).coerceIn(9f, 12f)
        val hintSize = (innerHeight * 0.26f / fontScale).coerceIn(11f, 26f)
        val placeholderSize = (innerHeight * 0.15f / fontScale).coerceIn(10f, 14f)
        // El contenido ocupa el alto de la fila: etiqueta arriba y campo con el resto.
        // Sin esto el sobrante del plan se ve como aire arriba y abajo del numero.
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = GymColors.TextSecondary,
                fontSize = labelSize.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Box(
                // El fantasma se lee por accesibilidad (y los casos E2E pueden verlo): el texto
                // dibujado queda tapado por el campo editable. El desc va en este contenedor y no
                // en el campo: el nodo del campo enfocado llega tarde al árbol de accesibilidad.
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .semantics {
                        if (value.isEmpty() && hint != null) contentDescription = hint
                    },
                contentAlignment = Alignment.Center
            ) {
                if (value.isEmpty()) {
                    if (hint != null) {
                        // Fantasma translúcido con el valor sugerido (plan del calentamiento o serie anterior).
                        Text(
                            text = hint,
                            color = GymColors.TextSecondary.copy(alpha = 0.45f),
                            fontSize = hintSize.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(placeholder, color = GymColors.TextSecondary, fontSize = placeholderSize.sp, maxLines = 1)
                    }
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    textStyle = TextStyle(
                        color = GymColors.TextPrimary,
                        fontSize = valueSize.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(GymColors.Primary),
                    // El texto se centra en el alto que la fila le da al campo.
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { inner() }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .bringIntoViewRequester(requester)
                        .onFocusChanged { focusState ->
                            onEditingChanged(focusState.isFocused)
                            if (focusState.isFocused) {
                                scope.launch { requester.bringIntoView() }
                            }
                        }
                )
            }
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
    compact: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .weight(weightFraction)
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .background(if (active) activeColor.copy(alpha = 0.18f) else GymColors.SurfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) activeColor else GymColors.TextSecondary,
            fontSize = if (compact) 9.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .background(GymColors.SurfaceVariant)
            // Con tipografia grande la etiqueta come el ancho y el icono de la flecha
            // puede quedar recortado: la direccion se anuncia desde la fila entera.
            .semantics {
                contentDescription = label + if (left) {
                    if (isEs) ", serie anterior" else ", previous set"
                } else {
                    if (isEs) ", serie siguiente" else ", next set"
                }
            }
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
            // La etiqueta cede ancho antes que la flecha: el icono nunca queda aplastado.
            modifier = Modifier.weight(1f, fill = false),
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
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val toggleLabel = if (active) {
        if (isEs) "Quitar calentamiento" else "Remove warmup"
    } else {
        if (isEs) "Marcar calentamiento" else "Mark warmup"
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .background(if (active) GymColors.WarmupAmber.copy(alpha = 0.22f) else GymColors.SurfaceVariant)
            .clickable { onClick() }
            .semantics { contentDescription = toggleLabel },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isEs) "Calent." else "Warmup",
            color = if (active) GymColors.WarmupAmber else GymColors.TextSecondary,
            fontSize = if (compact) 8.sp else 9.sp,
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
    compact: Boolean = false,
    onSelect: (Int?) -> Unit
) {
    val options = listOf("0" to 0, "1" to 1, "2" to 2, "3" to 3, "4+" to 4, "—" to null)
    // Chips de ancho fijo: el grupo se centra y cada target queda en 48 dp de lado.
    // Repartirlos con weight los estiraba hasta casi todo el ancho de la card.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = if (compact) 24.dp else 28.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "RIR",
                // El nodo cubre el ancho de la etiqueta: un texto corto no se lee como columna.
                modifier = Modifier.widthIn(min = if (compact) 32.dp else 28.dp),
                textAlign = TextAlign.Center,
                color = GymColors.TextSecondary,
                fontSize = if (compact) 9.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
        options.forEach { (label, value) ->
            val selected = when {
                value == null -> current == null
                value == 4 -> current != null && current >= 4
                else -> current == value
            }
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) GymColors.Primary.copy(alpha = 0.22f) else GymColors.SurfaceVariant)
                    .clickable { onSelect(value) }
                    .semantics { contentDescription = if (value == null) "Borrar RIR" else "RIR $label" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    // El nodo cubre el chip: un digito suelto no se lee como columna de texto.
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = if (selected) GymColors.Primary else GymColors.TextSecondary,
                    fontSize = if (compact) 11.sp else 13.sp,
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
    displayWeightKg: Double,
    isEs: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GymColors.CompletedGreen.copy(alpha = 0.14f))
            .padding(start = if (compact) 6.dp else 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isEs) {
                "Sugerencia: ${WorkoutMath.formatWeight(displayWeightKg)} kg × ${suggestion.repsMin} · RIR ${suggestion.rirTarget}"
            } else {
                "Suggested: ${WorkoutMath.formatWeight(displayWeightKg)} kg × ${suggestion.repsMin} · RIR ${suggestion.rirTarget}"
            },
            color = GymColors.CompletedGreen,
            fontSize = if (compact) 9.sp else 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        TextButton(
            onClick = onApply,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Text(if (isEs) "Usar" else "Use", fontSize = if (compact) 9.sp else 11.sp, fontWeight = FontWeight.Bold)
        }
        // Sin tamaño propio: queda el mínimo táctil de 48 dp.
        IconButton(onClick = onDismiss) {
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
    isEs: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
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
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(GymColors.WarmupAmber.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = if (compact) 2.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Warning,
            contentDescription = null,
            tint = GymColors.WarmupAmber,
            modifier = Modifier.size(if (compact) 10.dp else 12.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = messages.joinToString(" · "),
            color = GymColors.WarmupAmber,
            fontSize = if (compact) 8.sp else 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    onReorder: (Long, Int) -> Unit,
    onAddExercise: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val gap = 4.dp
        // Tres cards exactas por pantalla (calculado en px): la fila llena el ancho y no
        // deja una card cortada contra el borde con el texto partido.
        val gapPx = with(density) { gap.roundToPx() }
        val cardWidth = with(density) { ((constraints.maxWidth - 2 * gapPx) / 3).toDp() }
        val addWidth = cardWidth
        val sidePadding = 0.dp
        val scrollState = rememberScrollState()
        // Long-press drag: sólo una card a la vez, el desplazamiento decide el índice destino.
        var draggedId by remember { mutableStateOf<Long?>(null) }
        var dragOffsetX by remember { mutableStateOf(0f) }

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
                .padding(horizontal = sidePadding)
                // Todas las cards al mismo alto: la mas alta manda y no quedan escalones vacios.
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            orderedIds.forEachIndexed { index, exerciseId ->
                val exercise = exerciseMap[exerciseId]
                val sets = groupedSets[exerciseId].orEmpty()
                val workingSets = sets.filter { it.isWorkingSet() && !it.isDropSet() }
                val done = workingSets.count { it.isCompleted }
                val isFocused = exerciseId == focusedId
                val isCurrent = exerciseId == currentExerciseId
                val isCompleted = workingSets.isNotEmpty() && workingSets.all { it.isCompleted }
                val isSuperset = sets.any { !it.supersetGroupId.isNullOrBlank() }
                val hasWarning = warningByExercise[exerciseId] == true
                val isDragging = draggedId == exerciseId
                Card(
                    modifier = Modifier
                        .width(cardWidth)
                        // Sin alto fijo: la card crece para que el nombre entre completo.
                        .heightIn(min = 120.dp)
                        .fillMaxHeight()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (isDragging) dragOffsetX else 0f
                            val s = if (isDragging) 1.05f else 1f
                            scaleX = s
                            scaleY = s
                            shadowElevation = if (isDragging) 10.dp.toPx() else 0f
                            alpha = if (draggedId != null && !isDragging) 0.85f else 1f
                        }
                        .pointerInput(exerciseId, orderedIds.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggedId = exerciseId
                                    dragOffsetX = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX += dragAmount.x
                                },
                                onDragEnd = {
                                    val step = (cardWidth + gap).toPx()
                                    val to = if (step > 0f) {
                                        (index + (dragOffsetX / step).roundToInt())
                                            .coerceIn(0, orderedIds.lastIndex)
                                    } else index
                                    if (to != index) onReorder(exerciseId, to)
                                    draggedId = null
                                    dragOffsetX = 0f
                                },
                                onDragCancel = {
                                    draggedId = null
                                    dragOffsetX = 0f
                                }
                            )
                        }
                        .clickable(enabled = draggedId == null) { onFocus(exerciseId) },
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isCompleted && isFocused -> GymColors.CompletedGreen.copy(alpha = 0.24f)
                            isFocused && isSuperset -> GymColors.SupersetViolet.copy(alpha = 0.22f)
                            isFocused -> GymColors.Primary.copy(alpha = 0.18f)
                            isCompleted -> GymColors.CompletedGreen.copy(alpha = 0.18f)
                            isSuperset -> GymColors.SupersetViolet.copy(alpha = 0.10f)
                            else -> GymColors.Surface
                        }
                    ),
                    border = BorderStroke(
                        if (isFocused || isSuperset || isCompleted) 2.dp else 1.dp,
                        when {
                            isCompleted && !isSuperset -> GymColors.CompletedGreen
                            isSuperset -> GymColors.SupersetViolet
                            isFocused -> GymColors.Primary
                            else -> GymColors.Border
                        }
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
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
                            maxLines = 3,
                            overflow = TextOverflow.Clip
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
                                text = "$done/${workingSets.size}",
                                color = if (isCompleted) GymColors.CompletedGreen else GymColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isCompleted) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Card(
                modifier = Modifier
                    .width(addWidth)
                    .heightIn(min = 120.dp)
                    .fillMaxHeight()
                    .clickable { onAddExercise() },
                colors = CardDefaults.cardColors(containerColor = GymColors.Surface),
                border = BorderStroke(1.dp, GymColors.Primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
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

@Composable
private fun DropSetDialog(
    isEs: Boolean,
    initialWeight: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var text by remember {
        mutableStateOf(if (initialWeight > 0.0) WorkoutMath.formatWeight(initialWeight) else "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text("Drop set") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(if (isEs) "Peso del drop" else "Drop weight") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text.replace(',', '.').toDoubleOrNull() ?: 0.0) }) {
                Text(if (isEs) "Agregar drop" else "Add drop")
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
