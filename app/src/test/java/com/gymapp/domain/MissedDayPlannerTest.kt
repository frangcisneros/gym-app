package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissedDayPlannerTest {

    private val push = MissedRoutineInfo(
        routineId = 1L,
        name = "Push",
        compoundExerciseIds = listOf(10L, 11L, 12L),
        muscleGroups = setOf("Pecho", "Hombro", "Tríceps")
    )
    private val pull = MissedRoutineInfo(
        routineId = 2L,
        name = "Pull",
        compoundExerciseIds = listOf(20L, 21L),
        muscleGroups = setOf("Espalda", "Bíceps")
    )

    private fun plan(missed: List<MissedRoutineInfo>, days: Int, minutes: Int) =
        MissedDayPlanner.plan(missed, days, minutes)

    private fun List<RecoveryPlan>.byOption(option: RecoveryOption) = first { it.option == option }

    @Test
    fun twoDaysAndSixtyMinutes_recommendsOptionA() {
        val plans = plan(listOf(push, pull), 2, 60)
        assertEquals(
            listOf(RecoveryOption.A_FREQUENCY_2, RecoveryOption.B_SHORT_FULL_BODY, RecoveryOption.C_FREQUENCY_1),
            plans.map { it.option }
        )
        assertEquals(1, plans.count { it.recommended })
        assertTrue(plans.first().recommended)
        assertEquals(RecoveryOption.A_FREQUENCY_2, MissedDayPlanner.recommended(plans)?.option)
    }

    @Test
    fun oneDayAndThirtyMinutes_recommendsOptionB() {
        val plans = plan(listOf(push, pull), 1, 30)
        assertFalse(plans.any { it.option == RecoveryOption.A_FREQUENCY_2 })
        assertTrue(plans.any { it.option == RecoveryOption.B_SHORT_FULL_BODY })
        val recommended = MissedDayPlanner.recommended(plans)!!
        assertEquals(RecoveryOption.B_SHORT_FULL_BODY, recommended.option)
    }

    @Test
    fun zeroDays_onlyOptionCIsRecommended() {
        val plans = plan(listOf(push), 0, 120)
        assertEquals(listOf(RecoveryOption.C_FREQUENCY_1), plans.map { it.option })
        assertTrue(plans.single().recommended)
        assertEquals(RecoveryOption.C_FREQUENCY_1, MissedDayPlanner.recommended(plans)?.option)
    }

    @Test
    fun twoMissedRoutines_optionAUsesAtMostFourDistinctExercises() {
        val first = MissedRoutineInfo(1L, "A", listOf(1L, 2L, 3L), setOf("Pecho"))
        val second = MissedRoutineInfo(2L, "B", listOf(3L, 4L, 5L), setOf("Espalda"))
        val optionA = plan(listOf(first, second), 2, 60).byOption(RecoveryOption.A_FREQUENCY_2)
        assertEquals(listOf(1L, 2L, 3L, 4L), optionA.exerciseIds)
        assertEquals(optionA.exerciseIds.distinct(), optionA.exerciseIds)
        assertTrue(optionA.exerciseIds.size <= 4)
        assertEquals(2, optionA.setsPerExercise)
        assertEquals(60, optionA.estimatedMinutes)
    }

    @Test
    fun singleMissedRoutine_offersValidOptions() {
        val plans = plan(listOf(push), 2, 60)
        val optionA = plans.byOption(RecoveryOption.A_FREQUENCY_2)
        assertEquals(listOf(10L, 11L), optionA.exerciseIds)
        val optionB = plans.byOption(RecoveryOption.B_SHORT_FULL_BODY)
        assertEquals(listOf(10L, 11L, 12L), optionB.exerciseIds)
        assertEquals(2, optionB.setsPerExercise)
        assertEquals(30, optionB.estimatedMinutes)
        val optionC = plans.byOption(RecoveryOption.C_FREQUENCY_1)
        assertEquals(push.compoundExerciseIds, optionC.exerciseIds)
        assertEquals(1, optionC.setsPerExercise)
        assertEquals(0, optionC.estimatedMinutes)
    }

    @Test
    fun optionB_roundRobinsAcrossMissedRoutines() {
        val optionB = plan(listOf(push, pull), 1, 45).byOption(RecoveryOption.B_SHORT_FULL_BODY)
        assertEquals(listOf(10L, 20L, 11L), optionB.exerciseIds)
        assertEquals(3, optionB.exerciseIds.size)
    }

    @Test
    fun allPlannedExercisesAreCompoundsOfTheMissedRoutines() {
        val missed = listOf(push, pull)
        val compounds = missed.flatMap { it.compoundExerciseIds }.toSet()
        val plans = plan(missed, 2, 60)
        for (recovery in plans) {
            assertTrue(recovery.exerciseIds.isNotEmpty())
            assertTrue(compounds.containsAll(recovery.exerciseIds))
        }
        // 100 % de los ejercicios propuestos son compuestos de las rutinas perdidas.
        val proposed = plans.flatMap { it.exerciseIds }
        assertEquals(proposed.size, proposed.count { it in compounds })
    }

    @Test
    fun everyPlanHasANonBlankCostNote() {
        val plans = plan(listOf(push, pull), 2, 60) + plan(listOf(push), 0, 10)
        assertEquals(4, plans.size)
        for (recovery in plans) {
            assertTrue(recovery.costNote.isNotBlank())
            assertTrue(recovery.costNote.contains("min") || recovery.costNote.contains("series"))
        }
    }

    @Test
    fun affectsAllMissedMusclesInCostNote() {
        val optionC = plan(listOf(push, pull), 0, 0).byOption(RecoveryOption.C_FREQUENCY_1)
        assertTrue(optionC.costNote.contains("Pecho"))
        assertTrue(optionC.costNote.contains("Espalda"))
    }

    @Test
    fun emptyMissedList_returnsNoPlansAndNullRecommendation() {
        assertTrue(plan(emptyList(), 2, 60).isEmpty())
        assertTrue(plan(emptyList(), 0, 0).isEmpty())
        assertNull(MissedDayPlanner.recommended(emptyList()))
    }

    @Test
    fun invalidAvailability_fallsBackToOptionC() {
        val plans = plan(listOf(push), -1, -10)
        assertEquals(listOf(RecoveryOption.C_FREQUENCY_1), plans.map { it.option })
        assertTrue(plans.single().recommended)
    }

    @Test
    fun timerTooShortForFullBody_optionBIsNotOffered() {
        val plans = plan(listOf(push), 1, 10)
        assertEquals(listOf(RecoveryOption.C_FREQUENCY_1), plans.map { it.option })
    }
}
