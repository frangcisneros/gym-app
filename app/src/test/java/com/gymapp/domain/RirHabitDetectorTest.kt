package com.gymapp.domain

import com.gymapp.data.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RirHabitDetectorTest {

    private fun obs(
        exerciseId: Long = 1L,
        workoutId: Long = 1L,
        orderKey: Long,
        rir: Int? = 0,
        reachedFailure: Boolean = true,
        isDrop: Boolean = false,
        isWarmup: Boolean = false
    ) = RirObservation(
        exerciseId = exerciseId,
        workoutId = workoutId,
        orderKey = orderKey,
        weightKg = 100.0,
        reps = 8,
        rir = rir,
        reachedFailure = reachedFailure,
        isDrop = isDrop,
        isWarmup = isWarmup
    )

    private fun failureHistory(count: Int, exerciseId: Long = 1L): List<RirObservation> =
        (1..count).map { i ->
            obs(
                exerciseId = exerciseId,
                workoutId = if (i <= 3) 1L else 2L,
                orderKey = i.toLong()
            )
        }

    @Test
    fun rirHabit_prefillMarksFailureSoDetectorSeesSignal() {
        val habit = RirHabitDetector.evaluate(failureHistory(6))
        assertTrue(habit.enabled)

        val prefill = RirHabitDetector.prefill(habit, masterEnabled = true)
        assertNotNull(prefill)
        val set = WorkoutSetEntity(
            workoutId = 3L,
            exerciseId = 1L,
            setNumber = 1,
            weightKg = 100.0,
            reps = 8,
            rir = prefill!!.rir,
            reachedFailure = prefill.reachedFailure,
            isCompleted = true
        )
        assertEquals(0, set.rir)
        assertTrue(set.reachedFailure)

        val after = RirHabitDetector.evaluate(
            failureHistory(6) + obs(
                orderKey = 7L,
                workoutId = set.workoutId,
                rir = set.rir,
                reachedFailure = set.reachedFailure
            )
        )
        assertTrue(after.enabled)
        assertEquals(7, after.sampleSize)
        assertEquals(1.0, after.failureRate, 0.0001)
    }

    @Test
    fun rirHabit_fiveOfTenDoesNotEnable() {
        val habit = RirHabitDetector.evaluate(failureHistory(5))
        assertEquals(5, habit.sampleSize)
        assertEquals(2, habit.sessionCount)
        assertFalse(habit.enabled)
    }

    @Test
    fun rirHabit_sixOfTenAcrossTwoSessionsEnables() {
        val habit = RirHabitDetector.evaluate(failureHistory(6))
        assertEquals(6, habit.sampleSize)
        assertEquals(2, habit.sessionCount)
        assertTrue(habit.enabled)
    }

    @Test
    fun rirHabit_singleSessionDoesNotEnable() {
        val tenInOneSession = (1..10).map { i -> obs(workoutId = 1L, orderKey = i.toLong()) }
        val habit = RirHabitDetector.evaluate(tenInOneSession)
        assertEquals(10, habit.sampleSize)
        assertEquals(1, habit.sessionCount)
        assertFalse(habit.enabled)
    }

    @Test
    fun rirHabit_globalNeedsThreeExercises() {
        val one = listOf(RirHabitDetector.evaluate(failureHistory(6, exerciseId = 1L)))
        assertFalse(RirHabitDetector.globalEnabled(one))

        val three = (1L..3L).map { exerciseId ->
            RirHabitDetector.evaluate(failureHistory(6, exerciseId = exerciseId))
        }
        assertTrue(RirHabitDetector.globalEnabled(three))
    }

    @Test
    fun rirHabit_masterOffKeepsTodaysBehavior() {
        val habit = RirHabitDetector.evaluate(failureHistory(6))
        assertTrue(habit.enabled)
        assertNull(RirHabitDetector.prefill(habit, masterEnabled = false))
    }

    @Test
    fun rirHabit_ignoresWarmupsAndDrops() {
        val warmups = (1..10).map { i ->
            obs(orderKey = i.toLong(), isWarmup = true)
        }
        val drops = (11..20).map { i ->
            obs(orderKey = i.toLong(), isDrop = true)
        }
        val effective = (21..25).map { i ->
            obs(orderKey = i.toLong())
        }
        val habit = RirHabitDetector.evaluate(warmups + drops + effective)
        assertEquals(5, habit.sampleSize)
        assertFalse(habit.enabled)
    }
}
