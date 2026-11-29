package com.gymapp.ui

import com.gymapp.data.RoutineEntity
import com.gymapp.data.RoutineGroupEntity
import com.gymapp.data.RoutineGroupSlotEntity
import com.gymapp.data.RoutineGroupWithSlots
import com.gymapp.data.RoutineWithExercises
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutineGroupingTest {

    private fun routine(id: Long) = RoutineWithExercises(RoutineEntity(id = id, name = "Rutina $id"), emptyList())

    private fun group(id: Long, vararg slots: Pair<Int, Long>) = RoutineGroupWithSlots(
        group = RoutineGroupEntity(id = id, name = "Grupo $id"),
        slots = slots.map { (day, routineId) ->
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = day, routineId = routineId)
        }
    )

    @Test
    fun eachRoutineAppearsOnceUnderTheActiveGroupFirstAndLeftoversLast() {
        val routines = listOf(routine(1), routine(2), routine(3))
        val groups = listOf(
            group(10, 1 to 1L, 2 to 2L),
            group(20, 1 to 3L, 2 to 1L)
        )

        val sections = groupRoutinesByGroup(routines, groups, activeGroupId = 20)

        assertEquals(listOf(20L, 10L), sections.map { it.first?.group?.id })
        assertEquals(listOf(3L, 1L), sections[0].second.map { it.routine.id })
        assertEquals(listOf(2L), sections[1].second.map { it.routine.id })
    }

    @Test
    fun withoutGroupsEveryRoutineGoesToTheUngroupedSectionInOrder() {
        val sections = groupRoutinesByGroup(listOf(routine(1), routine(2)), emptyList(), null)

        assertEquals(1, sections.size)
        assertNull(sections.single().first)
        assertEquals(listOf(1L, 2L), sections.single().second.map { it.routine.id })
    }

    @Test
    fun emptyGroupStaysVisibleSoItCanBeActivatedOrDeleted() {
        val sections = groupRoutinesByGroup(
            routines = listOf(routine(1)),
            groups = listOf(group(10, 1 to 1L), RoutineGroupWithSlots(RoutineGroupEntity(id = 20, name = "Grupo 20"), emptyList())),
            activeGroupId = null
        )

        assertEquals(listOf(10L, 20L), sections.map { it.first?.group?.id })
        assertEquals(emptyList<RoutineWithExercises>(), sections[1].second)
    }

    @Test
    fun routinesOrderedByFirstScheduledDayInsideTheGroup() {
        val routines = listOf(routine(1), routine(2))
        val sections = groupRoutinesByGroup(routines, listOf(group(10, 3 to 1L, 1 to 2L)), null)

        assertEquals(listOf(2L, 1L), sections.single().second.map { it.routine.id })
    }
}
