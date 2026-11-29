package com.gymapp.ui

import com.gymapp.data.RoutineGroupWithSlots
import com.gymapp.data.RoutineWithExercises

/**
 * Agrupa las rutinas por grupo (el activo primero) sin repetirlas: si una rutina está en
 * varios grupos queda en el primero. Las que no están en ningún grupo van al final con null.
 * Los grupos sin rutinas también aparecen (con lista vacía) para poder activarlos o borrarlos.
 */
fun groupRoutinesByGroup(
    routines: List<RoutineWithExercises>,
    groups: List<RoutineGroupWithSlots>,
    activeGroupId: Long?
): List<Pair<RoutineGroupWithSlots?, List<RoutineWithExercises>>> {
    val ordered = groups.sortedBy { if (it.group.id == activeGroupId) 0 else 1 }
    val byId = routines.associateBy { it.routine.id }
    val used = mutableSetOf<Long>()
    val sections = ordered.map { group ->
        val daysByRoutine = group.slots
            .filter { it.routineId != null }
            .groupBy({ it.routineId!! }, { it.dayOfWeekIso })
        val picked = daysByRoutine.keys
            .sortedBy { id -> daysByRoutine[id].orEmpty().minOrNull() ?: 8 }
            .mapNotNull { if (used.add(it)) byId[it] else null }
        group to picked
    }
    val leftovers = routines.filter { used.add(it.routine.id) }
    return if (leftovers.isEmpty()) sections else sections + (null to leftovers)
}
