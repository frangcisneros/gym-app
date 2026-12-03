package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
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
}
