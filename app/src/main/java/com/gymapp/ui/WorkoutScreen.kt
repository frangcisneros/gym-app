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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity
import com.gymapp.domain.WorkoutMath

@Composable
fun WorkoutScreen(state: GymUiState, elapsedSeconds: Long, viewModel: GymViewModel) {
    val active = state.activeWorkout
    if (active == null) {
        IdleWorkoutView(state = state, viewModel = viewModel)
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
private fun IdleWorkoutView(state: GymUiState, viewModel: GymViewModel) {
    var showCreateRoutine by remember { mutableStateOf(false) }
    val lang = state.language
    val isEs = lang == AppLanguage.ES

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEs) "Entreno" else "Workout",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = GymColors.TextPrimary
                )
                LanguagePill(language = lang, onClick = { viewModel.toggleLanguage() })
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { viewModel.startEmptyWorkout() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GymColors.Primary)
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
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEs) "Rutinas" else "Routines",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = GymColors.TextPrimary
                )
                TextButton(onClick = { showCreateRoutine = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isEs) "Nueva Rutina" else "New Routine")
                }
            }
        }

        if (state.routines.isEmpty()) {
            item {
                Text(
                    text = if (isEs) "Sin rutinas todavía. Tocá Nueva Rutina para armar una." else "No routines yet. Tap New Routine to build one.",
                    color = GymColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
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
                                    fontWeight = FontWeight.Bold,
                                    color = GymColors.TextPrimary
                                )
                                Text(
                                    text = if (isEs) "${item.exercises.size} ejercicios" else "${item.exercises.size} exercises",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymColors.TextSecondary
                                )
                            }
                            IconButton(onClick = { viewModel.deleteRoutine(item.routine.id) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete routine",
                                    tint = GymColors.TextSecondary
                                )
                            }
                        }
                        if (item.exercises.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.exercises.joinToString(", ") { it.displayName(lang) },
                                style = MaterialTheme.typography.bodySmall,
                                color = GymColors.TextSecondary,
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.startRoutine(item.routine.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GymColors.SurfaceVariant)
                        ) {
                            Text(
                                if (isEs) "Iniciar Rutina" else "Start Routine",
                                color = GymColors.Primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateRoutine) {
        CreateRoutineDialog(
            exercises = state.exercises,
            language = lang,
            onDismiss = { showCreateRoutine = false },
            onSave = { name, ids ->
                viewModel.createRoutine(name, ids)
                showCreateRoutine = false
            }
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
    var detailExercise by remember { mutableStateOf<ExerciseEntity?>(null) }

    val lang = state.language
    val isEs = lang == AppLanguage.ES
    val completedSetsCount = state.activeSets.count { it.isCompleted }
    val setsLabel = if (isEs) {
        if (completedSetsCount == 1) "1 serie" else "$completedSetsCount series"
    } else {
        if (completedSetsCount == 1) "1 set" else "$completedSetsCount sets"
    }
    val volumeKg = WorkoutMath.totalVolumeKg(state.activeSets)
    val groupedSets = remember(state.activeSets) {
        state.activeSets.groupBy { it.exerciseId }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GymColors.Surface)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workout.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = GymColors.TextPrimary
                    )
                    Text(
                        text = "${WorkoutMath.formatDuration(elapsedSeconds)}  •  $setsLabel  •  ${WorkoutMath.formatWeight(volumeKg)} kg",
                        style = MaterialTheme.typography.bodySmall,
                        color = GymColors.TextSecondary
                    )
                }
                TextButton(onClick = { viewModel.discardWorkout() }) {
                    Text(if (isEs) "Descartar" else "Discard", color = GymColors.DangerRed)
                }
                Button(
                    onClick = { showFinishDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = GymColors.CompletedGreen),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(if (isEs) "Finalizar" else "Finish", fontWeight = FontWeight.Bold)
                }
            }

            if (state.restRemainingSeconds > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                RestTimerBanner(
                    isEs = isEs,
                    remaining = state.restRemainingSeconds,
                    total = state.restTotalSeconds,
                    onAdjust = { viewModel.adjustRestTimer(it) },
                    onSkip = { viewModel.skipRestTimer() }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            groupedSets.forEach { (exerciseId, sets) ->
                val exercise = state.exerciseMap[exerciseId]
                val prevSets = state.previousSetsByExercise[exerciseId].orEmpty()
                item(key = "ex_$exerciseId") {
                    ExerciseLogCard(
                        isEs = isEs,
                        exerciseName = exercise?.displayName(lang) ?: "#$exerciseId",
                        muscleGroup = exercise?.displayMuscle(lang) ?: "",
                        gifAsset = exercise?.gifAsset ?: "",
                        sets = sets,
                        prevSets = prevSets,
                        onOpenDetail = { exercise?.let { detailExercise = it } },
                        onOpenPlateCalc = {
                            val defaultKg = sets.lastOrNull { it.weightKg > 0.0 }?.weightKg ?: 60.0
                            plateTargetKg = defaultKg
                        },
                        onAddSet = { viewModel.addSet(exerciseId) },
                        onUpdateSet = { viewModel.updateSet(it) },
                        onToggleCompleted = { viewModel.toggleSetCompleted(it) },
                        onToggleWarmup = { viewModel.toggleSetWarmup(it) },
                        onDeleteSet = { viewModel.deleteSet(it) }
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = { showAddExercise = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    border = BorderStroke(1.dp, GymColors.Primary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = GymColors.Primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isEs) "Agregar Ejercicio" else "Add Exercise",
                        color = GymColors.Primary,
                        fontWeight = FontWeight.SemiBold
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
            }
        )
    }

    detailExercise?.let { ex ->
        ExerciseDetailDialog(
            exercise = ex,
            language = lang,
            bestPr = state.bestPrByExercise[ex.id],
            onDismiss = { detailExercise = null }
        )
    }

    plateTargetKg?.let { initialKg ->
        PlateCalculatorDialog(
            isEs = isEs,
            initialKg = initialKg,
            onDismiss = { plateTargetKg = null }
        )
    }

    if (showFinishDialog) {
        FinishWorkoutDialog(
            isEs = isEs,
            completedSets = completedSetsCount,
            volumeKg = volumeKg,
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
private fun RestTimerBanner(
    isEs: Boolean,
    remaining: Int,
    total: Int,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit
) {
    val progress = if (total > 0) remaining.toFloat() / total.toFloat() else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GymColors.SurfaceVariant)
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = GymColors.Primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${if (isEs) "Descanso" else "Rest"} ${WorkoutMath.formatDuration(remaining.toLong())}",
                    color = GymColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onAdjust(-15) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("-15s", color = GymColors.TextPrimary)
                }
                TextButton(onClick = { onAdjust(15) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("+15s", color = GymColors.TextPrimary)
                }
                TextButton(onClick = onSkip, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(if (isEs) "Saltar" else "Skip", color = GymColors.Primary, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = GymColors.Primary,
            trackColor = GymColors.Border
        )
    }
}

@Composable
private fun ExerciseLogCard(
    isEs: Boolean,
    exerciseName: String,
    muscleGroup: String,
    gifAsset: String,
    sets: List<WorkoutSetEntity>,
    prevSets: List<WorkoutSetEntity>,
    onOpenDetail: () -> Unit,
    onOpenPlateCalc: () -> Unit,
    onAddSet: () -> Unit,
    onUpdateSet: (WorkoutSetEntity) -> Unit,
    onToggleCompleted: (WorkoutSetEntity) -> Unit,
    onToggleWarmup: (WorkoutSetEntity) -> Unit,
    onDeleteSet: (Long) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = GymColors.Surface),
        border = BorderStroke(1.dp, GymColors.Border),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenDetail() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExerciseGifThumb(gifAsset = gifAsset, size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = exerciseName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = GymColors.Primary
                        )
                        if (muscleGroup.isNotEmpty()) {
                            Text(
                                text = muscleGroup,
                                style = MaterialTheme.typography.bodySmall,
                                color = GymColors.TextSecondary
                            )
                        }
                    }
                }
                IconButton(onClick = onOpenPlateCalc) {
                    Icon(
                        Icons.Default.Calculate,
                        contentDescription = "Plate calculator",
                        tint = GymColors.TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SET", Modifier.width(32.dp), color = GymColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(if (isEs) "ANT" else "PREV", Modifier.weight(1f), color = GymColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("KG", Modifier.width(64.dp), color = GymColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.width(4.dp))
                Text("REPS", Modifier.width(52.dp), color = GymColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.width(64.dp))
            }

            var workingSetCounter = 0
            sets.forEachIndexed { index, set ->
                val label = if (set.isWarmup) "W" else (++workingSetCounter).toString()
                val prev = prevSets.getOrNull(index)
                val prevText = if (prev != null && (prev.weightKg > 0 || prev.reps > 0)) {
                    "${WorkoutMath.formatWeight(prev.weightKg)}×${prev.reps}"
                } else {
                    "-"
                }
                SetRow(
                    set = set,
                    label = label,
                    prevText = prevText,
                    onUpdateSet = onUpdateSet,
                    onToggleCompleted = { onToggleCompleted(set) },
                    onToggleWarmup = { onToggleWarmup(set) },
                    onDeleteSet = { onDeleteSet(set.id) }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            TextButton(
                onClick = onAddSet,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isEs) "Agregar Serie" else "Add Set")
            }
        }
    }
}

@Composable
private fun SetRow(
    set: WorkoutSetEntity,
    label: String,
    prevText: String,
    onUpdateSet: (WorkoutSetEntity) -> Unit,
    onToggleCompleted: () -> Unit,
    onToggleWarmup: () -> Unit,
    onDeleteSet: () -> Unit
) {
    var kgText by remember(set.id) {
        mutableStateOf(if (set.weightKg == 0.0) "" else WorkoutMath.formatWeight(set.weightKg))
    }
    var repsText by remember(set.id) {
        mutableStateOf(if (set.reps == 0) "" else set.reps.toString())
    }

    val rowBg = if (set.isCompleted) GymColors.CompletedGreen.copy(alpha = 0.16f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (set.isWarmup) GymColors.WarmupAmber.copy(alpha = 0.25f) else GymColors.SurfaceVariant)
                .clickable { onToggleWarmup() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (set.isWarmup) GymColors.WarmupAmber else GymColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }

        Text(
            text = prevText,
            modifier = Modifier.weight(1f),
            color = GymColors.TextSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )

        CompactNumberInput(
            value = kgText,
            placeholder = "0",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.width(64.dp),
            onValueChange = { raw ->
                kgText = raw
                val parsed = raw.replace(',', '.').toDoubleOrNull() ?: 0.0
                onUpdateSet(set.copy(weightKg = parsed))
            }
        )

        Spacer(modifier = Modifier.width(4.dp))

        CompactNumberInput(
            value = repsText,
            placeholder = "0",
            keyboardType = KeyboardType.Number,
            modifier = Modifier.width(52.dp),
            onValueChange = { raw ->
                val digitsOnly = raw.filter { it.isDigit() }
                repsText = digitsOnly
                val parsed = digitsOnly.toIntOrNull() ?: 0
                onUpdateSet(set.copy(reps = parsed))
            }
        )

        Spacer(modifier = Modifier.width(4.dp))

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (set.isCompleted) GymColors.CompletedGreen else GymColors.SurfaceVariant)
                .clickable { onToggleCompleted() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Check,
                contentDescription = "Complete set",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onDeleteSet,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Remove set",
                tint = GymColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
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
            Text(
                text = placeholder,
                color = GymColors.TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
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
private fun ExercisePickerDialog(
    exercises: List<ExerciseEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSelect: (ExerciseEntity) -> Unit
) {
    val isEs = language == AppLanguage.ES
    var query by remember { mutableStateOf("") }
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
        }
    )
}

@Composable
private fun CreateRoutineDialog(
    exercises: List<ExerciseEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (String, List<Long>) -> Unit
) {
    val isEs = language == AppLanguage.ES
    var name by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<Long>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = { Text(if (isEs) "Nueva Rutina" else "New Routine", color = GymColors.TextPrimary) },
        text = {
            Column(modifier = Modifier.height(380.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isEs) "Nombre (ej: Torso)" else "Routine Name (e.g. Upper)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isEs) "Ejercicios (${selectedIds.size} seleccionados):" else "Select exercises (${selectedIds.size} selected):",
                    color = GymColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                LazyColumn {
                    items(exercises, key = { it.id }) { ex ->
                        val checked = ex.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(ex.id) else selectedIds.add(ex.id)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (checked) selectedIds.remove(ex.id) else selectedIds.add(ex.id)
                                }
                            )
                            Column {
                                Text(ex.displayName(language), color = GymColors.TextPrimary, fontSize = 14.sp)
                                Text(ex.displayMuscle(language), color = GymColors.TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, selectedIds.toList()) },
                enabled = name.isNotBlank() && selectedIds.isNotEmpty()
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
private fun PlateCalculatorDialog(
    isEs: Boolean,
    initialKg: Double,
    onDismiss: () -> Unit
) {
    var targetText by remember { mutableStateOf(WorkoutMath.formatWeight(initialKg)) }
    val targetKg = targetText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val plates = remember(targetKg) { WorkoutMath.calculatePlatesPerSide(targetKg) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GymColors.Surface,
        title = {
            Text(
                if (isEs) "Calculadora de Discos (barra 20 kg)" else "Plate Calculator (20kg bar)",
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
                    text = if (targetKg <= 20.0) {
                        if (isEs) "Solo barra (20 kg) — sin discos." else "Bar only (20 kg) — no plates needed."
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
                val setsLabel = if (isEs) {
                    if (completedSets == 1) "1 serie" else "$completedSets series"
                } else {
                    if (completedSets == 1) "1 set" else "$completedSets sets"
                }
                Text(
                    text = "${WorkoutMath.formatDuration(elapsedSeconds)} • $setsLabel • ${WorkoutMath.formatWeight(volumeKg)} kg",
                    color = GymColors.TextSecondary,
                    fontSize = 13.sp
                )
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
