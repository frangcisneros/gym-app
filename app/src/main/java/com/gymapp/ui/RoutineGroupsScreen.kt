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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineGroupsScreen(
    state: GymUiState,
    viewModel: GymViewModel,
    onOpenRoutineBuilder: () -> Unit
) {
    val lang = state.language
    val isEs = lang == AppLanguage.ES
    var showGroupDialog by remember { mutableStateOf(false) }
    val eval = state.scheduleEvaluation
    val routinesById = remember(state.routines) { state.routines.associateBy { it.routine.id } }
    val dayNames = if (isEs) {
        listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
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
                Button(
                    onClick = { showGroupDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEs) "Nuevo Grupo" else "New Group")
                }
                FilledTonalButton(
                    onClick = onOpenRoutineBuilder,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isEs) "Nueva Rutina" else "New Routine")
                }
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

        items(state.routineGroups, key = { it.group.id }) { groupWithSlots ->
            val isActive = groupWithSlots.group.id == state.preferences.activeRoutineGroupId
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = groupWithSlots.group.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isEs) {
                                    "${groupWithSlots.group.targetDaysPerWeek} días/semana"
                                } else {
                                    "${groupWithSlots.group.targetDaysPerWeek} days/week"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isActive) {
                            FilterChip(
                                selected = true,
                                onClick = {},
                                leadingIcon = { Icon(Icons.Default.Check, contentDescription = null) },
                                label = { Text(if (isEs) "Activo" else "Active") }
                            )
                        } else {
                            OutlinedButton(onClick = { viewModel.setActiveRoutineGroup(groupWithSlots.group.id) }) {
                                Text(if (isEs) "Activar" else "Activate")
                            }
                        }
                        IconButton(onClick = { viewModel.deleteRoutineGroup(groupWithSlots.group.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete group")
                        }
                    }
                    groupWithSlots.slots.sortedBy { it.dayOfWeekIso }.forEach { slot ->
                        val rName = slot.routineId?.let { routinesById[it]?.routine?.name }
                            ?: (if (isEs) "Sin asignar" else "Unassigned")
                        Text(
                            text = "• ${dayNames[slot.dayOfWeekIso - 1]}: $rName",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = if (isEs) "Semana corta (feriado):" else "Short week (holiday):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 4, 5).forEach { days ->
                            OutlinedButton(onClick = {
                                viewModel.createGroupVariant(groupWithSlots.group.id, days)
                            }) {
                                Text(
                                    if (isEs) "$days días" else "$days days",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGroupDialog) {
        CreateRoutineGroupDialog(
            state = state,
            onDismiss = { showGroupDialog = false },
            onSave = { name, days, slots ->
                viewModel.saveRoutineGroup(
                    name = name,
                    targetDaysPerWeek = days,
                    slotsByDay = slots
                )
                showGroupDialog = false
            }
        )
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
