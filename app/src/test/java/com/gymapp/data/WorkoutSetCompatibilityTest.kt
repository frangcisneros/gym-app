package com.gymapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutSetCompatibilityTest {

    @Test
    fun legacyIsWarmupConstructor_initializesWarmupSetTypeAndNonWorkingStatus() {
        val warmupSet = WorkoutSetEntity(
            workoutId = 1L,
            exerciseId = 2L,
            setNumber = 1,
            weightKg = 40.0,
            reps = 10,
            isWarmup = true,
            isCompleted = true
        )
        assertEquals(SetType.WARMUP.name, warmupSet.setType)
        assertEquals(SetType.WARMUP, warmupSet.effectiveSetType())
        assertFalse(warmupSet.isWorkingSet())

        val workingSet = WorkoutSetEntity(
            workoutId = 1L,
            exerciseId = 2L,
            setNumber = 2,
            weightKg = 80.0,
            reps = 8,
            isWarmup = false,
            isCompleted = true
        )
        assertEquals(SetType.WORKING.name, workingSet.setType)
        assertEquals(SetType.WORKING, workingSet.effectiveSetType())
        assertTrue(workingSet.isWorkingSet())
    }

    @Test
    fun legacyCopyIsWarmupTrue_overridesDefaultWorkingSetType() {
        val defaultSet = WorkoutSetEntity(
            workoutId = 1L,
            exerciseId = 2L,
            setNumber = 1
        )
        val toggledWarmup = defaultSet.copy(isWarmup = true)
        assertEquals(SetType.WARMUP, toggledWarmup.effectiveSetType())
        assertFalse(toggledWarmup.isWorkingSet())
    }

    @Test
    fun withSetType_syncsIsWarmupAndDistinguishesFeederFromWarmupAndWorking() {
        val base = WorkoutSetEntity(workoutId = 1L, exerciseId = 2L, setNumber = 1)

        val feeder = base.withSetType(SetType.FEEDER)
        assertEquals(SetType.FEEDER.name, feeder.setType)
        assertEquals(SetType.FEEDER, feeder.effectiveSetType())
        assertFalse(feeder.isWarmup)
        assertFalse(feeder.isWorkingSet())

        val warmup = feeder.withSetType(SetType.WARMUP)
        assertEquals(SetType.WARMUP.name, warmup.setType)
        assertEquals(SetType.WARMUP, warmup.effectiveSetType())
        assertTrue(warmup.isWarmup)
        assertFalse(warmup.isWorkingSet())

        val working = warmup.withSetType(SetType.WORKING)
        assertEquals(SetType.WORKING.name, working.setType)
        assertEquals(SetType.WORKING, working.effectiveSetType())
        assertFalse(working.isWarmup)
        assertTrue(working.isWorkingSet())
    }

    @Test
    fun legacyCopyIsWarmupFalse_overridesWarmupSetTypeAndCopyTrueOverridesFeeder() {
        val constructedWarmup = WorkoutSetEntity(
            workoutId = 1L,
            exerciseId = 2L,
            setNumber = 1,
            isWarmup = true
        )
        val toggledOffConstructed = constructedWarmup.copy(isWarmup = false)
        assertEquals(SetType.WORKING, toggledOffConstructed.effectiveSetType())
        assertTrue(toggledOffConstructed.isWorkingSet())

        val setTypeWarmup = WorkoutSetEntity(workoutId = 1L, exerciseId = 2L, setNumber = 2)
            .withSetType(SetType.WARMUP)
        val toggledOffWarmup = setTypeWarmup.copy(isWarmup = false)
        assertEquals(SetType.WORKING, toggledOffWarmup.effectiveSetType())
        assertTrue(toggledOffWarmup.isWorkingSet())

        val feeder = WorkoutSetEntity(workoutId = 1L, exerciseId = 2L, setNumber = 3)
            .withSetType(SetType.FEEDER)
        val toggledOnFeeder = feeder.copy(isWarmup = true)
        assertEquals(SetType.WARMUP, toggledOnFeeder.effectiveSetType())
        assertFalse(toggledOnFeeder.isWorkingSet())
    }
}
