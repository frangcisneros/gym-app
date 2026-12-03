package com.gymapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gymapp.data.AppLanguage
import com.gymapp.data.OverrideType
import com.gymapp.data.RoutineGroupWithSlots
import com.gymapp.data.RoutineWithExercises

/**
 * Rutinas y Agenda en una sola pantalla: grupos con sus días, overrides del día y las
 * rutinas de cada grupo (iniciar, editar, vaciar, borrar). Nada toca el historial.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutinesScreen(
    state: GymUiState,
    viewModel: GymViewModel,
    onEditRoutine: (Long) -> Unit,
    onCreateRoutine: () -> Unit
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    var showGroupDialog by remember { mutableStateOf(false) }
    var routineToDelete by remember { mutableStateOf<Long?>(null) }
    var routineToClear by remember { mutableStateOf<Long?>(null) }
    var chartsRoutineId by remember { mutableStateOf<Long?>(null) }
    val eval = state.scheduleEvaluation
    val routinesById = remember(state.routines) { state.routines.associateBy { it.routine.id } }
    val dayNames = if (isEs) {
        listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }

    val sections = remember(state.routineGroups, state.routines, state.preferences.activeRoutineGroupId) {
        groupRoutinesByGroup(
            routines = state.routines,
            groups = state.routineGroups,
            activeGroupId = state.preferences.activeRoutineGroupId
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { showGroupDialog = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEs) "Nuevo Grupo" else "New Group")
                }
                FilledTonalButton(onClick = onCreateRoutine, modifier = Modifier.weight(1f)) {
                    Text(if (isEs) "Nueva Rutina" else "New Routine")
                }
            }
        }

        if (state.routines.isEmpty()) {
            item {
                Text(
                    text = if (isEs) {
                        "Todavía no tenés rutinas. Creá la primera con el botón de arriba."
                    } else {
                        "No routines yet. Create your first one above."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (eval != null && eval.missedSlots.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isEs) "Días pendientes esta semana" else "Pending slots this week",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = eval.summary(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        eval.missedSlots.forEach { slot ->
                            val rName = routinesById[slot.routineId]?.routine?.name ?: "#${slot.routineId}"
                            Text(
                                text = "• ${dayNames[slot.dayOfWeekIso - 1]}: $rName",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEs) "Ajuste manual de hoy" else "Manual override for today",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val todayEpoch = state.logicalToday.toEpochDay()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.setDayOverride(todayEpoch, OverrideType.REST_MANUAL) }) {
                            Text(if (isEs) "Descanso hoy" else "Rest today")
                        }
                        OutlinedButton(onClick = { viewModel.setDayOverride(todayEpoch, OverrideType.GYM_OPEN_SPECIAL) }) {
                            Text(if (isEs) "Gym abierto hoy" else "Gym open today")
                        }
                        OutlinedButton(onClick = { viewModel.clearDayOverride(todayEpoch) }) {
                            Text(if (isEs) "Limpiar ajuste" else "Clear override")
                        }
                    }
                    if (state.routines.isNotEmpty()) {
                        Text(
                            text = if (isEs) "Forzar rutina para hoy:" else "Force routine today:",
                            style = MaterialTheme.typography.labelMedium
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.routines.forEach { r ->
                                FilterChip(
                                    selected = eval?.todayOverride?.overrideType == OverrideType.FORCED_ROUTINE &&
                                        eval.todayOverride.routineId == r.routine.id,
                                    onClick = {
                                        viewModel.setDayOverride(todayEpoch, OverrideType.FORCED_ROUTINE, r.routine.id)
                                    },
                                    label = { Text(r.routine.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        sections.forEach { (group, routines) ->
            if (group == null) {
                if (state.routineGroups.isNotEmpty()) {
                    item(key = "group-none") {
                        Text(
                            text = if (isEs) "Sin grupo" else "No group",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                item(key = "group-" + group.group.id) {
                    GroupHeader(
                        group = group,
                        routines = routines,
                        routinesById = routinesById,
                        isActive = group.group.id == state.preferences.activeRoutineGroupId,
                        isEs = isEs,
                        dayNames = dayNames,
                        onActivate = { viewModel.setActiveRoutineGroup(group.group.id) },
                        onDelete = { viewModel.deleteRoutineGroup(group.group.id) },
                        onShortWeek = { days -> viewModel.createGroupVariant(group.group.id, days) }
                    )
                }
            }
            items(routines, key = { "section-" + (group?.group?.id ?: 0) + "-" + it.routine.id }) { routine ->
                RoutineCard(
                    routine = routine,
                    days = group?.slots.orEmpty()
                        .filter { it.routineId == routine.routine.id }
                        .map { it.dayOfWeekIso }
                        .sorted(),
                    dayNames = dayNames,
                    isEs = isEs,
                    viewModel = viewModel,
                    onEditRoutine = onEditRoutine,
                    onCharts = { chartsRoutineId = it },
                    onDelete = { routineToDelete = it },
                    onClear = { routineToClear = it }
                )
            }
        }
    }

    if (showGroupDialog) {
        CreateRoutineGroupDialog(
            state = state,
            onDismiss = { showGroupDialog = false },
            onSave = { name, days, slots ->
                viewModel.saveRoutineGroup(name = name, targetDaysPerWeek = days, slotsByDay = slots)
                showGroupDialog = false
            }
        )
    }

    routineToDelete?.let { id ->
        val name = routinesById[id]?.routine?.name.orEmpty()
        AlertDialog(
            onDismissRequest = { routineToDelete = null },
            title = { Text(if (isEs) "Borrar rutina" else "Delete routine") },
            text = {
                Text(
                    if (isEs) {
                        "Se elimina \"$name\". Las sesiones ya hechas quedan en el Historial con su nombre y ejercicios; los días del grupo donde estaba quedan sin asignar."
                    } else {
                        "\"$name\" will be deleted. Past sessions stay in History with their name and exercises; its group slots become unassigned."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteRoutine(id)
                    routineToDelete = null
                }) { Text(if (isEs) "Borrar" else "Delete") }
            },
            dismissButton = {
                TextButton(onClick = { routineToDelete = null }) { Text(if (isEs) "Cancelar" else "Cancel") }
            }
        )
    }

    routinesById[chartsRoutineId]?.let { routine ->
        ExerciseChartsDialog(
            title = routine.routine.name,
            exercises = routine.exercises,
            workouts = state.completedWorkouts,
            language = lang,
            onDismiss = { chartsRoutineId = null }
        )
    }

    routineToClear?.let { id ->
        val name = routinesById[id]?.routine?.name.orEmpty()
        AlertDialog(
            onDismissRequest = { routineToClear = null },
            title = { Text(if (isEs) "Vaciar rutina" else "Clear routine") },
            text = {
                Text(
                    if (isEs) {
                        "\"$name\" queda sin ejercicios para que la armes de cero. El historial no se toca."
                    } else {
                        "\"$name\" will have no exercises so you can rebuild it. History is untouched."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.clearRoutine(id)
                    routineToClear = null
                }) { Text(if (isEs) "Vaciar" else "Clear") }
            },
            dismissButton = {
                TextButton(onClick = { routineToClear = null }) { Text(if (isEs) "Cancelar" else "Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupHeader(
    group: RoutineGroupWithSlots,
    routines: List<RoutineWithExercises>,
    routinesById: Map<Long, RoutineWithExercises>,
    isActive: Boolean,
    isEs: Boolean,
    dayNames: List<String>,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
    onShortWeek: (Int) -> Unit
) {
    val shownIds = routines.map { it.routine.id }.toSet()
    // Días sin tarjeta abajo: sin asignar, o de una rutina que ya se lista en otro grupo.
    val looseDays = group.slots
        .sortedBy { it.dayOfWeekIso }
        .filter { it.routineId == null || it.routineId !in shownIds }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.group.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isEs) {
                        "${group.group.targetDaysPerWeek} días/semana"
                    } else {
                        "${group.group.targetDaysPerWeek} days/week"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isActive) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            if (isEs) "Activo" else "Active",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else {
                OutlinedButton(onClick = onActivate) {
                    Text(if (isEs) "Activar" else "Activate")
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = if (isEs) "Borrar grupo" else "Delete group"
                )
            }
        }
        if (looseDays.isNotEmpty()) {
            Text(
                text = looseDays.joinToString(" • ") { slot ->
                    "${dayNames[slot.dayOfWeekIso - 1]}: " +
                        (slot.routineId?.let { routinesById[it]?.routine?.name }
                            ?: (if (isEs) "sin asignar" else "unassigned"))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = if (isEs) "Semana corta (feriado):" else "Short week (holiday):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(3, 4, 5).forEach { days ->
                OutlinedButton(onClick = { onShortWeek(days) }) {
                    Text(
                        if (isEs) "$days días" else "$days days",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineCard(
    routine: RoutineWithExercises,
    days: List<Int>,
    dayNames: List<String>,
    isEs: Boolean,
    viewModel: GymViewModel,
    onEditRoutine: (Long) -> Unit,
    onCharts: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onClear: (Long) -> Unit
) {
    val id = routine.routine.id
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = routine.routine.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append(if (isEs) "${routine.exercises.size} ejercicios" else "${routine.exercises.size} exercises")
                            if (days.isNotEmpty()) {
                                append(" • ")
                                append(days.joinToString(", ") { dayNames[it - 1] })
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onCharts(id) },
                    enabled = routine.exercises.isNotEmpty()
                ) {
                    Icon(
                        Icons.Default.ShowChart,
                        contentDescription = if (isEs) "Gráficos de la rutina" else "Routine charts"
                    )
                }
                IconButton(onClick = { onDelete(id) }) {
                    Icon(Icons.Default.Delete, contentDescription = if (isEs) "Borrar rutina" else "Delete routine")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.startRoutine(id) },
                    enabled = routine.exercises.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isEs) "Iniciar" else "Start")
                }
                OutlinedButton(onClick = { onEditRoutine(id) }) {
                    Text(if (isEs) "Editar" else "Edit")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.startShortRoutine(id) }, enabled = routine.exercises.isNotEmpty()) {
                    Text(if (isEs) "Sesión corta" else "Short session")
                }
                TextButton(onClick = { onClear(id) }, enabled = routine.exercises.isNotEmpty()) {
                    Text(if (isEs) "Vaciar ejercicios" else "Clear exercises")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateRoutineGroupDialog(
    state: GymUiState,
    onDismiss: () -> Unit,
    onSave: (String, Int, Map<Int, Long?>) -> Unit
) {
    val isEs = state.language == AppLanguage.ES
    var name by remember { mutableStateOf("") }
    val slots = remember { mutableStateMapOf<Int, Long?>() }
    val dayNames = if (isEs) {
        listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEs) "Nuevo Grupo de Rutinas" else "New Routine Group") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isEs) "Nombre (ej. Split 3 días)" else "Name (e.g. 3-day split)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (state.routines.isEmpty()) {
                    item {
                        Text(
                            text = if (isEs) "Creá al menos una rutina primero para asignarla a los días." else "Create at least one routine first.",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    items((1..7).toList()) { day ->
                        Column {
                            Text(dayNames[day - 1], fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.routines.forEach { r ->
                                    val selected = slots[day] == r.routine.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            slots[day] = if (selected) null else r.routine.id
                                        },
                                        label = { Text(r.routine.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && slots.values.any { it != null },
                onClick = {
                    val count = slots.values.count { it != null }.coerceAtLeast(1)
                    onSave(name, count, slots.toMap())
                }
            ) {
                Text(if (isEs) "Guardar" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEs) "Cancelar" else "Cancel")
            }
        }
    )
}
