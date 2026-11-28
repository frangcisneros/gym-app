package com.gymapp.domain

import com.gymapp.data.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutMathTest {

    @Test
    fun estimatedOneRepMax_handlesSingleMultiAndInvalidInputs() {
        assertEquals(0.0, WorkoutMath.estimatedOneRepMax(0.0, 5), 0.001)
        assertEquals(0.0, WorkoutMath.estimatedOneRepMax(100.0, 0), 0.001)
        assertEquals(100.0, WorkoutMath.estimatedOneRepMax(100.0, 1), 0.001)
        assertEquals(120.0, WorkoutMath.estimatedOneRepMax(100.0, 6), 0.001)
    }

    @Test
    fun totalVolumeKg_ignoresWarmupAndIncompleteSets() {
        val sets = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1, weightKg = 40.0, reps = 10, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 2, weightKg = 80.0, reps = 8, isWarmup = false, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 3, weightKg = 80.0, reps = 8, isWarmup = false, isCompleted = false),
            WorkoutSetEntity(workoutId = 1, exerciseId = 2, setNumber = 1, weightKg = 60.0, reps = 10, isWarmup = false, isCompleted = true)
        )
        assertEquals(1240.0, WorkoutMath.totalVolumeKg(sets), 0.001)
    }

    @Test
    fun formatDuration_formatsMinutesHoursAndClampsNegative() {
        assertEquals("00:00", WorkoutMath.formatDuration(-5))
        assertEquals("01:30", WorkoutMath.formatDuration(90))
        assertEquals("1:01:05", WorkoutMath.formatDuration(3665))
    }

    @Test
    fun calculatePlatesPerSide_decomposesGreedyStandardPlates() {
        assertEquals(listOf(25.0, 15.0), WorkoutMath.calculatePlatesPerSide(100.0))
        assertEquals(listOf(20.0, 1.25), WorkoutMath.calculatePlatesPerSide(62.5))
        assertEquals(emptyList<Double>(), WorkoutMath.calculatePlatesPerSide(20.0))
        assertEquals(emptyList<Double>(), WorkoutMath.calculatePlatesPerSide(10.0))
    }
}
