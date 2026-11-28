package com.gymapp.domain

import com.gymapp.data.SetType
import com.gymapp.data.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutMathTest {

    @Test
    fun estimatedOneRepMax_handlesSingleMultiAndInvalidInputs() {
        assertEquals(0.0, WorkoutMath.estimatedOneRepMax(0.0, 5), 0.001)
        assertEquals(0.0, WorkoutMath.estimatedOneRepMax(100.0, 0), 0.001)
        assertEquals(0.0, WorkoutMath.estimatedOneRepMax(Double.NaN, 5), 0.001)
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

    @Test
    fun totalVolumeKg_excludesWarmupFeederIncompleteAndZeroWeightSets() {
        val sets = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1, weightKg = 40.0, reps = 10, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 2, weightKg = 70.0, reps = 5, isWarmup = false, isCompleted = true, setType = SetType.FEEDER.name),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 3, weightKg = 0.0, reps = 12, isWarmup = false, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 4, weightKg = 90.0, reps = 6, isWarmup = false, isCompleted = false),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 5, weightKg = 90.0, reps = 6, isWarmup = false, isCompleted = true)
        )
        assertEquals(540.0, WorkoutMath.totalVolumeKg(sets), 0.001)
    }

    @Test
    fun effectiveRir_andSyncFailureAndRir_maintainConsistentFailureState() {
        val failureWithStaleRir = WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1, reachedFailure = true, rir = 3)
        assertEquals(0, WorkoutMath.effectiveRir(failureWithStaleRir))
        val synced = WorkoutMath.syncFailureAndRir(failureWithStaleRir)
        assertTrue(synced.reachedFailure)
        assertEquals(0, synced.rir)

        val zeroRirSet = WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 2, reachedFailure = false, rir = 0)
        val syncedZero = WorkoutMath.syncFailureAndRir(zeroRirSet)
        assertTrue(syncedZero.reachedFailure)
        assertEquals(0, syncedZero.rir)

        val toggledOff = WorkoutMath.withFailure(synced, reachedFailure = false)
        assertFalse(toggledOff.reachedFailure)
        assertNull(toggledOff.rir)

        val withRirTwo = WorkoutMath.withRir(synced, rir = 2)
        assertFalse(withRirTwo.reachedFailure)
        assertEquals(2, withRirTwo.rir)

        val withNegativeRir = WorkoutMath.withRir(toggledOff, rir = -2)
        assertTrue(withNegativeRir.reachedFailure)
        assertEquals(0, withNegativeRir.rir)

        val syncedNegativeRir = WorkoutMath.syncFailureAndRir(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 3, reachedFailure = false, rir = -2)
        )
        assertTrue(syncedNegativeRir.reachedFailure)
        assertEquals(0, syncedNegativeRir.rir)
    }

    @Test
    fun plannedSetCounts_keepsWarmupsSeparateFromWorkingSets() {
        val previous = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 2, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 3, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 4, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 5, isCompleted = true)
        )
        // Aprendido: 3 efectivas configuradas + 2 calentamientos de la sesión anterior.
        assertEquals(3 to 2, WorkoutMath.plannedSetCounts(3, 0, previous, rememberWarmups = true))
        // Sin memoria: solo lo configurado en la rutina.
        assertEquals(3 to 0, WorkoutMath.plannedSetCounts(3, 0, previous, rememberWarmups = false))
        // La rutina manda como piso aunque la sesión anterior no haya tenido calentamientos.
        assertEquals(3 to 2, WorkoutMath.plannedSetCounts(3, 2, emptyList(), rememberWarmups = true))
        // Un APROX. (feeder) también va al grupo de calentamiento.
        val feeder = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1, setType = SetType.FEEDER.name)
        )
        assertEquals(3 to 1, WorkoutMath.plannedSetCounts(3, 0, feeder, rememberWarmups = true))
        // Series agregadas en la sesión se conservan (tope 8).
        assertEquals(
            8 to 0,
            WorkoutMath.plannedSetCounts(
                3, 0, List(10) { WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = it + 1) }, true
            )
        )
    }

    @Test
    fun setPositionLabel_numbersWarmupsSeparatelyFromWorkingSets() {
        val warmup1 = WorkoutSetEntity(id = 1, workoutId = 1, exerciseId = 1, setNumber = 1, isWarmup = true)
        val warmup2 = WorkoutSetEntity(id = 2, workoutId = 1, exerciseId = 1, setNumber = 2, isWarmup = true)
        val working1 = WorkoutSetEntity(id = 3, workoutId = 1, exerciseId = 1, setNumber = 3)
        val working2 = WorkoutSetEntity(id = 4, workoutId = 1, exerciseId = 1, setNumber = 4)
        val sets = listOf(warmup1, warmup2, working1, working2)

        assertEquals("Serie 1 de 2", WorkoutMath.setPositionLabel(working1, sets, isEs = true))
        assertEquals("Serie 2 de 2", WorkoutMath.setPositionLabel(working2, sets, isEs = true))
        assertEquals("Calent. 1 de 2", WorkoutMath.setPositionLabel(warmup1, sets, isEs = true))
        assertEquals("Calent. 2", WorkoutMath.setPositionLabel(warmup2, sets, isEs = true, includeTotal = false))
        assertEquals("Set 2 of 2", WorkoutMath.setPositionLabel(working2, sets, isEs = false))
    }

    @Test
    fun effectiveRmKg_prefersPositiveManualRmFallsBackToEpleyAndZerosNonWorking() {
        val workingWithManual = WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1, weightKg = 80.0, reps = 8, manualRmKg = 112.5)
        assertEquals(112.5, WorkoutMath.effectiveRmKg(workingWithManual), 0.001)

        val workingFallback = WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 2, weightKg = 100.0, reps = 6, manualRmKg = 0.0)
        assertEquals(120.0, WorkoutMath.effectiveRmKg(workingFallback), 0.001)

        val feeder = WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 3, weightKg = 100.0, reps = 6, setType = SetType.FEEDER.name, manualRmKg = 125.0)
        assertEquals(0.0, WorkoutMath.effectiveRmKg(feeder), 0.001)

        val warmup = WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 4, weightKg = 100.0, reps = 6, isWarmup = true, manualRmKg = 125.0)
        assertEquals(0.0, WorkoutMath.effectiveRmKg(warmup), 0.001)
    }
}
