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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gymapp.data.AppLanguage

/**
 * Lista de rutinas con acciones de gestión (WP: rutinas editables/borrables).
 * Editar/limpiar/borrar no toca el historial: cada sesión guarda su nombre y sus series.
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
    var routineToDelete by remember { mutableStateOf<Long?>(null) }
    var routineToClear by remember { mutableStateOf<Long?>(null) }
    val dayNames = if (isEs) {
        listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }
    val activeGroup = state.routineGroups.firstOrNull {
        it.group.id == state.preferences.activeRoutineGroupId
    } ?: state.routineGroups.firstOrNull()
    val daysByRoutine = remember(state.routineGroups, state.preferences.activeRoutineGroupId) {
        activeGroup?.slots.orEmpty()
            .filter { it.routineId != null }
            .groupBy({ it.routineId!! }, { it.dayOfWeekIso })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = onCreateRoutine, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isEs) "Nueva Rutina" else "New Routine")
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isEs) {
                        "Podés editar, vaciar o borrar una rutina sin perder el historial: cada sesión guarda su nombre y los ejercicios que hiciste."
                    } else {
                        "You can edit, clear or delete a routine without losing history: every session keeps its name and exercises."
                    },
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

        items(state.routines, key = { it.routine.id }) { routine ->
            val id = routine.routine.id
            val days = daysByRoutine[id].orEmpty().sorted()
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
                        IconButton(onClick = { routineToDelete = id }) {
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
                        TextButton(onClick = { routineToClear = id }, enabled = routine.exercises.isNotEmpty()) {
                            Text(if (isEs) "Vaciar ejercicios" else "Clear exercises")
                        }
                    }
                }
            }
        }
    }

    routineToDelete?.let { id ->
        val name = state.routines.firstOrNull { it.routine.id == id }?.routine?.name.orEmpty()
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

    routineToClear?.let { id ->
        val name = state.routines.firstOrNull { it.routine.id == id }?.routine?.name.orEmpty()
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
