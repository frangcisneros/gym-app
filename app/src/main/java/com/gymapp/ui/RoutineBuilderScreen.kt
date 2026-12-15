package com.gymapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.gymapp.BuildConfig
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MovementSlot
import com.gymapp.data.FeedbackOutcome
import com.gymapp.data.MuscleGroup
import com.gymapp.data.sendCustomExerciseIdea
import com.gymapp.domain.CoverageAlertType
import com.gymapp.domain.ExercisePattern
import com.gymapp.domain.OrderPreset
import com.gymapp.domain.PatternCoverage
import com.gymapp.domain.VolumeCalculator
import com.gymapp.domain.RoutineDraftItem
import com.gymapp.domain.RoutineOrderer
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineBuilderScreen(
    state: GymUiState,
    viewModel: GymViewModel,
    onSaved: () -> Unit,
    editingRoutineId: Long? = null
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES

    var routineName by remember { mutableStateOf("") }
    val muscleSequence = remember { mutableStateListOf<MuscleGroup>() }
    var activeMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    val draftItems = remember { mutableStateListOf<RoutineDraftItem>() }
    var selectedPreset by remember { mutableStateOf(OrderPreset.MANUAL) }
    var initializedFromRoutine by remember(editingRoutineId) { mutableStateOf(false) }
    var showCreateExerciseDialog by remember { mutableStateOf(false) }
    var detailExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var showRoutineCharts by remember { mutableStateOf(false) }
    val chartDateFormat = remember { SimpleDateFormat("d/M", Locale.getDefault()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var draggedExerciseId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(editingRoutineId, state.routines) {
        if (editingRoutineId == null || initializedFromRoutine) return@LaunchedEffect
        val routine = state.routines.firstOrNull { it.routine.id == editingRoutineId }
            ?: return@LaunchedEffect
        routineName = routine.routine.name
        draftItems.clear()
        draftItems.addAll(
            routine.items.sortedBy { it.sortOrder }.map { item ->
                RoutineDraftItem(
                    exerciseId = item.exerciseId,
                    defaultSets = item.defaultSets,
                    restSeconds = item.restSeconds,
                    targetRir = item.targetRir,
                    muscleBlockOrder = item.muscleBlockOrder,
                    warmupSets = item.warmupSets,
                    supersetGroupId = item.supersetGroupId
                )
            }
        )
        muscleSequence.clear()
        for (item in routine.items.sortedBy { it.sortOrder }) {
            val exercise = state.exerciseMap[item.exerciseId] ?: continue
            val muscle = VolumeCalculator.resolvePrimaryMuscles(exercise).firstOrNull() ?: continue
            if (muscle !in muscleSequence) muscleSequence.add(muscle)
        }
        initializedFromRoutine = true
    }

    fun applyOrder(preset: OrderPreset) {
        selectedPreset = preset
        if (preset != OrderPreset.MANUAL && draftItems.isNotEmpty()) {
            val ordered = RoutineOrderer.orderExercises(
                items = draftItems.toList(),
                exercisesById = state.exerciseMap,
                preset = preset,
                muscleSequence = muscleSequence.toList()
            )
            draftItems.clear()
            draftItems.addAll(ordered)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = routineName,
                onValueChange = { routineName = it },
                label = { Text(if (isEs) "Nombre de la rutina (ej. Pecho y Tríceps)" else "Routine name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Step 1: Pick muscle groups in order
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEs) "1. Elegí los grupos musculares en orden" else "1. Pick muscle groups in order",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MuscleGroup.entries.forEach { muscle ->
                            val seqIndex = muscleSequence.indexOf(muscle)
                            val selected = seqIndex >= 0
                            FilterChip(
                                selected = activeMuscle == muscle || selected,
                                onClick = {
                                    if (!selected) {
                                        muscleSequence.add(muscle)
                                    }
                                    activeMuscle = muscle
                                },
                                label = {
                                    val prefix = if (selected) "${seqIndex + 1}. " else ""
                                    Text("$prefix${muscle.label(lang)}")
                                }
                            )
                        }
                    }
                }
            }
        }

        // Step 2: Pick exercises for active muscle
        activeMuscle?.let { muscle ->
            item {
                val matching = remember(state.exercises, muscle) {
                    RoutineOrderer.exercisesForMuscle(state.exercises, muscle)
                }
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isEs) {
                                "2. Ejercicios para ${muscle.label(lang)}"
                            } else {
                                "2. Exercises for ${muscle.label(lang)}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        // La acción de alta va antes de la lista: con muchos ejercicios o
                        // tipografía grande quedaba debajo del fold y sin scroll visible.
                        TextButton(onClick = { showCreateExerciseDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isEs) "+ Crear ejercicio" else "+ Create exercise")
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            matching.forEach { ex ->
                                val alreadyAdded = draftItems.any { it.exerciseId == ex.id }
                                FilterChip(
                                    selected = alreadyAdded,
                                    onClick = {
                                        if (alreadyAdded) {
                                            draftItems.removeAll { it.exerciseId == ex.id }
                                        } else {
                                            val blockOrder = muscleSequence.indexOf(muscle).coerceAtLeast(0)
                                            draftItems.add(
                                                RoutineDraftItem(
                                                    exerciseId = ex.id,
                                                    defaultSets = 3,
                                                    targetRir = 2,
                                                    muscleBlockOrder = blockOrder
                                                )
                                            )
                                            if (selectedPreset != OrderPreset.MANUAL) {
                                                applyOrder(selectedPreset)
                                            }
                                        }
                                    },
                                    leadingIcon = if (alreadyAdded) {
                                        { Icon(Icons.Default.Check, contentDescription = null) }
                                    } else null,
                                    label = { Text(ex.displayName(lang)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Step 3: Ordering preset + manual reorder
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEs) "3. Orden de ejercicios (${draftItems.size})" else "3. Exercise order (${draftItems.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { showRoutineCharts = true },
                            enabled = draftItems.isNotEmpty()
                        ) {
                            Icon(
                                Icons.Default.ShowChart,
                                contentDescription = if (isEs) "Gráficos de la rutina" else "Routine charts"
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrderPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = { applyOrder(preset) },
                                label = { Text(if (isEs) preset.labelEs else preset.labelEn) }
                            )
                        }
                    }
                }
            }
        }

        if (draftItems.size >= 2) {
            item {
                val patterns = draftItems.mapNotNull { draft ->
                    val ex = state.exerciseMap[draft.exerciseId] ?: return@mapNotNull null
                    ExercisePattern(
                        exerciseId = ex.id,
                        name = ex.displayName(lang),
                        slot = ex.slot,
                        plane = ex.plane,
                        length = ex.length,
                        unilateral = ex.unilateral,
                        primaryMuscles = VolumeCalculator.resolvePrimaryMuscles(ex).map { it.name }.toSet(),
                        isCompound = ex.isCompound()
                    )
                }
                val alerts = PatternCoverage.analyze(patterns)
                val coveredSlots = patterns
                    .mapNotNull { MovementSlot.parse(it.slot)?.label(lang) }
                    .distinct()
                if (alerts.isNotEmpty() || coveredSlots.isNotEmpty()) {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isEs) "Cobertura de la rutina" else "Routine coverage",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (coveredSlots.isNotEmpty()) {
                                Text(
                                    text = (if (isEs) "Cubre: " else "Covers: ") + coveredSlots.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            alerts.forEach { alert ->
                                Text(
                                    text = (if (alert.type == CoverageAlertType.REDUNDANT) "⚠ " else "+ ") + alert.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (isEs) {
                                    "Sugerencias de cobertura por patrón/ángulo; no es obligatorio seguirlas."
                                } else {
                                    "Pattern/angle coverage suggestions; not mandatory."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        itemsIndexed(draftItems, key = { _, item -> item.exerciseId }) { index, item ->
            val ex = state.exerciseMap[item.exerciseId]
            val isDragging = draggedExerciseId == item.exerciseId
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                    }
                    .pointerInput(item.exerciseId) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggedExerciseId = item.exerciseId
                                dragOffsetY = 0f
                            },
                            onDragEnd = {
                                draggedExerciseId = null
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                draggedExerciseId = null
                                dragOffsetY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetY += dragAmount.y
                                val currentIndex = draftItems.indexOfFirst { it.exerciseId == item.exerciseId }
                                if (currentIndex < 0) return@detectDragGesturesAfterLongPress
                                val visible = listState.layoutInfo.visibleItemsInfo
                                val currentInfo = visible.firstOrNull { it.key == item.exerciseId }
                                    ?: return@detectDragGesturesAfterLongPress
                                val draggedCenter = currentInfo.offset + currentInfo.size / 2f + dragOffsetY
                                if (currentIndex > 0) {
                                    val prevId = draftItems[currentIndex - 1].exerciseId
                                    val prevInfo = visible.firstOrNull { it.key == prevId }
                                    if (prevInfo != null && draggedCenter < prevInfo.offset + prevInfo.size / 2f) {
                                        selectedPreset = OrderPreset.MANUAL
                                        val moved = RoutineOrderer.moveItem(draftItems.toList(), currentIndex, currentIndex - 1)
                                        draftItems.clear()
                                        draftItems.addAll(moved)
                                        dragOffsetY += (currentInfo.offset - prevInfo.offset)
                                        return@detectDragGesturesAfterLongPress
                                    }
                                }
                                if (currentIndex < draftItems.lastIndex) {
                                    val nextId = draftItems[currentIndex + 1].exerciseId
                                    val nextInfo = visible.firstOrNull { it.key == nextId }
                                    if (nextInfo != null && draggedCenter > nextInfo.offset + nextInfo.size / 2f) {
                                        selectedPreset = OrderPreset.MANUAL
                                        val moved = RoutineOrderer.moveItem(draftItems.toList(), currentIndex, currentIndex + 1)
                                        draftItems.clear()
                                        draftItems.addAll(moved)
                                        dragOffsetY -= (nextInfo.offset - currentInfo.offset)
                                    }
                                }
                            }
                        )
                    }
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${index + 1}. ${ex?.displayName(lang) ?: "#${item.exerciseId}"}",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${ex?.displayMuscle(lang).orEmpty()} • ${item.defaultSets} ${if (isEs) "series" else "sets"} • " +
                                    "${item.warmupSets} ${if (isEs) "calent." else "warm."} • RIR ${item.targetRir ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (ex != null) {
                            IconButton(onClick = { detailExercise = ex }) {
                                Icon(
                                    Icons.Default.ShowChart,
                                    contentDescription = if (isEs) "Estadísticas" else "Stats"
                                )
                            }
                        }
                        IconButton(
                            enabled = index > 0,
                            onClick = {
                                selectedPreset = OrderPreset.MANUAL
                                val moved = RoutineOrderer.moveItem(draftItems.toList(), index, index - 1)
                                draftItems.clear()
                                draftItems.addAll(moved)
                            }
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Up")
                        }
                        IconButton(
                            enabled = index < draftItems.lastIndex,
                            onClick = {
                                selectedPreset = OrderPreset.MANUAL
                                val moved = RoutineOrderer.moveItem(draftItems.toList(), index, index + 1)
                                draftItems.clear()
                                draftItems.addAll(moved)
                            }
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Down")
                        }
                        IconButton(onClick = { draftItems.removeAt(index) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CountStepper(
                            label = if (isEs) "Series" else "Sets",
                            value = item.defaultSets,
                            min = 1,
                            max = 10
                        ) { next -> draftItems[index] = item.copy(defaultSets = next) }
                        CountStepper(
                            label = if (isEs) "Calent." else "Warmup",
                            value = item.warmupSets,
                            min = 0,
                            max = 6
                        ) { next -> draftItems[index] = item.copy(warmupSets = next) }
                    }
                }
            }
        }

        if (editingRoutineId != null) {
            item {
                OutlinedButton(
                    onClick = { draftItems.clear() },
                    enabled = draftItems.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isEs) "Vaciar ejercicios de esta rutina" else "Clear this routine's exercises")
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val autoName = routineName.trim().ifEmpty {
                        muscleSequence.joinToString(" + ") { it.label(lang) }.ifEmpty {
                            if (isEs) "Mi Rutina" else "My Routine"
                        }
                    }
                    if (editingRoutineId != null) {
                        viewModel.updateRoutine(editingRoutineId, autoName, draftItems.toList())
                    } else {
                        viewModel.createGuidedRoutine(autoName, draftItems.toList())
                    }
                    onSaved()
                },
                enabled = draftItems.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    if (editingRoutineId != null) {
                        if (isEs) "Guardar cambios" else "Save changes"
                    } else {
                        if (isEs) "Guardar Rutina" else "Save Routine"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showCreateExerciseDialog) {
        CreateExerciseDialog(
            isEs = isEs,
            onDismiss = { showCreateExerciseDialog = false },
            onCreate = { name, muscle, equipment ->
                viewModel.createCustomExercise(name, muscle, equipment) { newId ->
                    val blockOrder = activeMuscle?.let { muscleSequence.indexOf(it).coerceAtLeast(0) } ?: 0
                    draftItems.add(
                        RoutineDraftItem(
                            exerciseId = newId,
                            defaultSets = 3,
                            targetRir = 2,
                            muscleBlockOrder = blockOrder
                        )
                    )
                    if (selectedPreset != OrderPreset.MANUAL) {
                        applyOrder(selectedPreset)
                    }
                }
                showCreateExerciseDialog = false
            },
            onRequestIdea = if (BuildConfig.FEEDBACK_ENDPOINT.isNotBlank()) {
                { name, muscle, equipment ->
                    scope.launch {
                        val outcome = sendCustomExerciseIdea(name, muscle, equipment, context)
                        val text = when (outcome) {
                            is FeedbackOutcome.Sent -> if (isEs) "Idea enviada. ¡Gracias!" else "Idea sent. Thanks!"
                            is FeedbackOutcome.QueuedOffline -> if (isEs) {
                                "Sin conexión: idea guardada para enviar luego."
                            } else {
                                "Offline: idea saved to retry later."
                            }
                            is FeedbackOutcome.Error -> if (isEs) {
                                "No se pudo enviar la idea."
                            } else {
                                "Could not send the idea."
                            }
                        }
                        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } else null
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

    if (showRoutineCharts) {
        ExerciseChartsDialog(
            title = routineName.trim().ifEmpty { if (isEs) "Rutina actual" else "Current routine" },
            exercises = draftItems.mapNotNull { state.exerciseMap[it.exerciseId] },
            workouts = state.completedWorkouts,
            language = lang,
            onDismiss = { showRoutineCharts = false }
        )
    }
}

@Composable
private fun CountStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        StepChip("−", enabled = value > min) { onChange(value - 1) }
        Text(
            text = "$value",
            modifier = Modifier.width(24.dp),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
        StepChip("+", enabled = value < max) { onChange(value + 1) }
    }
}

@Composable
private fun StepChip(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (enabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
