package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortSessionPlannerTest {

    private fun candidate(
        id: Long,
        order: Int,
        slot: String,
        compound: Boolean = true,
        sets: Int = 3
    ) = RoutineCandidate(
        exerciseId = id,
        order = order,
        isCompound = compound,
        slot = slot,
        defaultSets = sets
    )

    /** Rutina de 5 ejercicios: 3 compuestos (slots distintos) + 2 aislados, 3 series cada uno. */
    private fun fiveExerciseRoutine() = listOf(
        candidate(1, 0, "SQUAT"),
        candidate(2, 1, "H_PUSH"),
        candidate(3, 2, "V_PULL"),
        candidate(4, 3, "CURL", compound = false),
        candidate(5, 4, "EXT", compound = false)
    )

    @Test
    fun thirtyMinutes_fiveExercises_picksFourCompoundsFirst() {
        val plan = ShortSessionPlanner.plan(30, fiveExerciseRoutine())

        assertEquals(listOf(1L, 2L, 3L, 4L), plan.exerciseIds)
        assertEquals(3, plan.setsPerExercise)
        assertEquals(44, plan.estimatedMinutes)
        assertEquals(4, plan.exerciseIds.distinct().size)
    }

    @Test
    fun fifteenMinutes_picksThree() {
        val plan = ShortSessionPlanner.plan(15, fiveExerciseRoutine())

        assertEquals(listOf(1L, 2L, 3L), plan.exerciseIds)
        assertEquals(2, plan.setsPerExercise)
    }

    @Test
    fun sixtyMinutes_picksFive() {
        val plan = ShortSessionPlanner.plan(60, fiveExerciseRoutine())

        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), plan.exerciseIds)
        assertEquals(5, plan.exerciseIds.size)
        assertEquals(55, plan.estimatedMinutes)
    }

    @Test
    fun fortyFiveMinutes_picksFive() {
        val plan = ShortSessionPlanner.plan(45, fiveExerciseRoutine())

        assertEquals(5, plan.exerciseIds.size)
    }

    @Test
    fun routineOfThree_doesNotInventExercises() {
        val routine = listOf(
            candidate(1, 0, "SQUAT"),
            candidate(2, 1, "H_PUSH"),
            candidate(3, 2, "V_PULL")
        )

        assertEquals(listOf(1L, 2L, 3L), ShortSessionPlanner.plan(60, routine).exerciseIds)
        assertEquals(listOf(1L, 2L, 3L), ShortSessionPlanner.plan(15, routine).exerciseIds)
    }

    @Test
    fun duplicateSlot_isSkippedWhenAlternativeExists() {
        val routine = listOf(
            candidate(1, 0, "PUSH"),
            candidate(2, 1, "PUSH"),
            candidate(3, 2, "PULL"),
            candidate(4, 3, "SQUAT"),
            candidate(5, 4, "CURL", compound = false)
        )

        val plan = ShortSessionPlanner.plan(30, routine)

        assertEquals(listOf(1L, 3L, 4L, 5L), plan.exerciseIds)
        assertEquals(4, plan.exerciseIds.distinct().size)
    }

    @Test
    fun notEnoughDistinctSlots_fillsWithRemainingExercises() {
        val routine = listOf(
            candidate(1, 0, "PUSH"),
            candidate(2, 1, "PUSH"),
            candidate(3, 2, "PUSH")
        )

        val plan = ShortSessionPlanner.plan(60, routine)

        assertEquals(listOf(1L, 2L, 3L), plan.exerciseIds)
    }

    @Test
    fun lostWorkingSets_discountsTheSeriesNotPerformed() {
        val routine = listOf(
            candidate(1, 0, "SQUAT", sets = 3),
            candidate(2, 1, "H_PUSH", sets = 4),
            candidate(3, 2, "V_PULL", sets = 3),
            candidate(4, 3, "CURL", compound = false, sets = 2),
            candidate(5, 4, "EXT", compound = false, sets = 3)
        )

        // Rutina completa: 15 series. 30 min -> 4 ejercicios x 3 series = 12 hechas.
        val plan = ShortSessionPlanner.plan(30, routine)

        assertEquals(listOf(1L, 2L, 3L, 4L), plan.exerciseIds)
        assertEquals(3, plan.lostWorkingSets)
    }

    @Test
    fun underThirtyMinutes_usesTwoSets() {
        val plan = ShortSessionPlanner.plan(29, fiveExerciseRoutine())

        assertEquals(4, plan.exerciseIds.size)
        assertEquals(2, plan.setsPerExercise)
        // 15 series de rutina - 4 ejercicios x 2 series = 7.
        assertEquals(7, plan.lostWorkingSets)
    }

    @Test
    fun extraExerciseIds_arePrepended() {
        val plan = ShortSessionPlanner.plan(30, fiveExerciseRoutine(), extraExerciseIds = listOf(90L, 91L))

        assertEquals(listOf(90L, 91L, 1L, 2L), plan.exerciseIds)
        // Los extras no pertenecen a la rutina: no descuentan series perdidas.
        assertEquals(15 - 2 * 3, plan.lostWorkingSets)
    }

    @Test
    fun emptyCandidates_returnsEmptyPlan() {
        val plan = ShortSessionPlanner.plan(30, emptyList())

        assertEquals(ShortSessionPlan(emptyList(), 0, 0, 0), plan)
        assertTrue(plan.exerciseIds.isEmpty())
    }
}
