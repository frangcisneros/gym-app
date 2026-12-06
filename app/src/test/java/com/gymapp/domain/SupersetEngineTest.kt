package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.SetType
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity
import com.gymapp.data.WorkoutWithSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupersetEngineTest {

    private fun ex(id: Long, name: String, primary: String, secondary: String = "") = ExerciseEntity(
        id = id,
        nameEn = name,
        nameEs = name,
        muscleGroupEn = primary,
        muscleGroupEs = primary,
        equipmentEn = "Barbell",
        equipmentEs = "Barra",
        primaryMuscles = primary,
        secondaryMuscles = secondary
    )

    @Test
    fun nextStepAfterSet_skipsRestWithinRoundAndStartsRestAtRoundEnd() {
        val sets = listOf(
            WorkoutSetEntity(id = 1, workoutId = 1, exerciseId = 10, setNumber = 1, supersetGroupId = "ss_1"),
            WorkoutSetEntity(id = 2, workoutId = 1, exerciseId = 10, setNumber = 2, supersetGroupId = "ss_1"),
            WorkoutSetEntity(id = 3, workoutId = 1, exerciseId = 20, setNumber = 1, supersetGroupId = "ss_1"),
            WorkoutSetEntity(id = 4, workoutId = 1, exerciseId = 20, setNumber = 2, supersetGroupId = "ss_1")
        )
        val order = listOf(10L, 20L)

        // Completa ejercicio 10 serie 1 -> salta a 20 sin descanso
        val step1 = SupersetEngine.nextStepAfterSet(sets, sets[0].copy(isCompleted = true), order)
        assertFalse(step1.shouldStartRest)
        assertEquals(20L, step1.nextExerciseId)

        // Completa ejercicio 20 serie 1 -> fin de ronda 1 -> arranca descanso y vuelve a 10
        val after1 = sets.map { if (it.id == 1L) it.copy(isCompleted = true) else it }
        val step2 = SupersetEngine.nextStepAfterSet(after1, after1[2].copy(isCompleted = true), order)
        assertTrue(step2.shouldStartRest)
        assertEquals(10L, step2.nextExerciseId)
    }

    @Test
    fun historicalAndRecommendedSupersets_detectHistoryAndSuggestAntagonists() {
        val bench = ex(1, "Bench", "CHEST", "TRICEPS")
        val row = ex(2, "Row", "BACK", "BICEPS")
        val curl = ex(3, "Curl", "BICEPS")
        val tricep = ex(4, "Pushdown", "TRICEPS")

        val pastWorkout = WorkoutWithSets(
            workout = WorkoutEntity(id = 99, title = "Push", startedAt = 1000L, finishedAt = 2000L),
            sets = listOf(
                WorkoutSetEntity(id = 1, workoutId = 99, exerciseId = 1, setNumber = 1, isCompleted = true, supersetGroupId = "ss_a"),
                WorkoutSetEntity(id = 2, workoutId = 99, exerciseId = 3, setNumber = 1, isCompleted = true, supersetGroupId = "ss_a")
            )
        )

        val history = SupersetEngine.historicalSupersets(listOf(pastWorkout), setOf(1L, 2L, 3L, 4L))
        assertEquals(1, history.size)
        assertEquals(listOf(1L, 3L), history.first().exerciseIds)
        assertTrue(history.first().allInCurrentSession)

        val recs = SupersetEngine.recommendedSupersets(
            activeStandaloneExercises = listOf(bench, row, curl, tricep),
            allExercises = listOf(bench, row, curl, tricep),
            historicalKeys = history.map { it.exerciseIds.toSet() }.toSet()
        )
        assertTrue(recs.isNotEmpty())
        assertTrue(recs.any { it.exerciseIds.toSet() == setOf(1L, 2L) || it.exerciseIds.toSet() == setOf(3L, 4L) })
    }

    // --- Issue #33: al cerrar la ronda el foco vuelve al primero de la superserie. ---

    private fun ssSet(
        id: Long,
        exerciseId: Long,
        number: Int,
        completed: Boolean = false,
        warmup: Boolean = false,
        group: String = "ss_1",
        dropGroupId: String? = null,
        dropIndex: Int = 0
    ) = WorkoutSetEntity(
        id = id,
        workoutId = 1,
        exerciseId = exerciseId,
        setNumber = number,
        isCompleted = completed,
        isWarmup = warmup,
        setType = if (warmup) SetType.WARMUP.name else SetType.WORKING.name,
        supersetGroupId = group,
        dropGroupId = dropGroupId,
        dropIndex = dropIndex
    )

    @Test
    fun nextStepAfterSet_twoExercisesEvenSets_roundEndReturnsToFirst() {
        val sets = listOf(
            ssSet(1, 10, 1), ssSet(2, 10, 2),
            ssSet(3, 20, 1), ssSet(4, 20, 2)
        )

        val midRound = SupersetEngine.nextStepAfterSet(sets, sets[0].copy(isCompleted = true), listOf(10L, 20L))
        assertFalse(midRound.shouldStartRest)
        assertEquals(20L, midRound.nextExerciseId)
        assertEquals(SupersetStepPhase.SAME_ROUND, midRound.phase)

        val withA1 = sets.map { if (it.id == 1L) it.copy(isCompleted = true) else it }
        val roundEnd = SupersetEngine.nextStepAfterSet(withA1, withA1[2].copy(isCompleted = true), listOf(10L, 20L))
        assertTrue(roundEnd.shouldStartRest)
        assertEquals(10L, roundEnd.nextExerciseId)
        assertEquals(SupersetStepPhase.ROUND_COMPLETE, roundEnd.phase)
    }

    @Test
    fun nextStepAfterSet_threeExercises_rotatesAndReturnsToFirst() {
        val order = listOf(10L, 20L, 30L)
        val sets = listOf(
            ssSet(1, 10, 1), ssSet(5, 10, 2),
            ssSet(2, 20, 1), ssSet(6, 20, 2),
            ssSet(3, 30, 1), ssSet(7, 30, 2)
        )

        val a1 = SupersetEngine.nextStepAfterSet(sets, sets[0].copy(isCompleted = true), order)
        assertFalse(a1.shouldStartRest)
        assertEquals(20L, a1.nextExerciseId)

        val afterA1 = sets.map { if (it.id == 1L) it.copy(isCompleted = true) else it }
        val b1 = SupersetEngine.nextStepAfterSet(afterA1, afterA1[2].copy(isCompleted = true), order)
        assertFalse(b1.shouldStartRest)
        assertEquals(30L, b1.nextExerciseId)

        val afterB1 = afterA1.map { if (it.id == 2L) it.copy(isCompleted = true) else it }
        val c1 = SupersetEngine.nextStepAfterSet(afterB1, afterB1[4].copy(isCompleted = true), order)
        assertTrue(c1.shouldStartRest)
        assertEquals(10L, c1.nextExerciseId)
        assertEquals(SupersetStepPhase.ROUND_COMPLETE, c1.phase)
    }

    @Test
    fun nextStepAfterSet_unevenSets_stillWorks() {
        val order = listOf(10L, 20L)
        // A tiene 3 series efectivas, B tiene 2.
        val sets = listOf(
            ssSet(1, 10, 1), ssSet(2, 10, 2), ssSet(3, 10, 3),
            ssSet(4, 20, 1), ssSet(5, 20, 2)
        )

        val afterA1 = sets.map { if (it.id == 1L) it.copy(isCompleted = true) else it }
        val b1 = SupersetEngine.nextStepAfterSet(afterA1, afterA1[3].copy(isCompleted = true), order)
        assertTrue(b1.shouldStartRest)
        assertEquals(10L, b1.nextExerciseId)

        val afterB1 = afterA1.map { if (it.id == 4L) it.copy(isCompleted = true) else it }
        val a2 = SupersetEngine.nextStepAfterSet(afterB1, afterB1[1].copy(isCompleted = true), order)
        assertFalse(a2.shouldStartRest)
        assertEquals(20L, a2.nextExerciseId)

        val afterA2 = afterB1.map { if (it.id == 2L) it.copy(isCompleted = true) else it }
        val b2 = SupersetEngine.nextStepAfterSet(afterA2, afterA2[4].copy(isCompleted = true), order)
        assertTrue(b2.shouldStartRest)
        assertEquals(10L, b2.nextExerciseId)
    }

    @Test
    fun nextStepAfterSet_pendingWarmupDoesNotWinOverWorkingSet() {
        val order = listOf(10L, 20L)
        // A ya hizo su serie efectiva pero le queda un calentamiento; B tiene la serie 2 efectiva pendiente.
        val sets = listOf(
            ssSet(1, 10, 1, completed = true),
            ssSet(2, 10, 0, warmup = true),
            ssSet(3, 20, 1, completed = true),
            ssSet(4, 20, 2)
        )

        val step = SupersetEngine.nextStepAfterSet(sets, sets[2], order)
        assertTrue(step.shouldStartRest)
        assertEquals(20L, step.nextExerciseId)
        assertEquals(SupersetStepPhase.ROUND_COMPLETE, step.phase)
    }

    @Test
    fun nextStepAfterSet_allWorkingDone_returnsFirstForExtraSet() {
        val order = listOf(10L, 20L)
        val sets = listOf(
            ssSet(1, 10, 1, completed = true),
            ssSet(2, 10, 2, completed = true),
            ssSet(3, 20, 1, completed = true),
            ssSet(4, 20, 2)
        )

        val step = SupersetEngine.nextStepAfterSet(sets, sets[3].copy(isCompleted = true), order)
        assertTrue(step.shouldStartRest)
        assertEquals(10L, step.nextExerciseId)
        assertEquals(SupersetStepPhase.ROUND_COMPLETE, step.phase)
    }

    // --- Issue #34: un drop no cierra ronda ni cambia el conteo de efectivas. ---

    @Test
    fun nextStepAfterSet_dropDoesNotCloseRoundNorChangeEffectiveCount() {
        val order = listOf(10L, 20L)
        // A1 hecha con su drop; B1 pendiente. La serie efectiva de A sigue siendo 1.
        val withDrop = listOf(
            ssSet(1, 10, 1, completed = true),
            ssSet(2, 10, 1, completed = true, dropGroupId = "drop_1", dropIndex = 1),
            ssSet(3, 20, 1)
        )
        val withoutDrop = listOf(
            ssSet(1, 10, 1, completed = true),
            ssSet(3, 20, 1)
        )

        val withDropStep = SupersetEngine.nextStepAfterSet(withDrop, withDrop[0], order)
        val withoutDropStep = SupersetEngine.nextStepAfterSet(withoutDrop, withoutDrop[0], order)
        assertEquals(withoutDropStep.nextExerciseId, withDropStep.nextExerciseId)
        assertEquals(withoutDropStep.shouldStartRest, withDropStep.shouldStartRest)
        assertEquals(SupersetStepPhase.SAME_ROUND, withDropStep.phase)

        // Completar el drop no dispara descanso ni cierra la ronda.
        val dropDone = SupersetEngine.nextStepAfterSet(withDrop, withDrop[1], order)
        assertFalse(dropDone.shouldStartRest)
        assertEquals(SupersetStepPhase.SAME_ROUND, dropDone.phase)
    }
}
