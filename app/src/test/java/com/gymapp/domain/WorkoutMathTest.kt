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
    fun fromTotalKg_toTotalKg_roundTripsCableAndMachinePlates() {
        val cableTotal = 250.0
        val cableDisplay = WorkoutMath.fromTotalKg(cableTotal, LoadVariant.CABLE_PLATES, 0.0, 5.0)
        assertEquals(50.0, cableDisplay, 0.001)
        assertEquals(cableTotal, WorkoutMath.toTotalKg(cableDisplay, LoadVariant.CABLE_PLATES, 0.0, 5.0), 0.001)

        val machineTotal = 112.5
        val machineDisplay = WorkoutMath.fromTotalKg(machineTotal, LoadVariant.MACHINE_STACK, 0.0, 5.0)
        assertEquals(22.5, machineDisplay, 0.001)
        assertEquals(machineTotal, WorkoutMath.toTotalKg(machineDisplay, LoadVariant.MACHINE_STACK, 0.0, 5.0), 0.001)
    }

    @Test
    fun fromTotalKg_toTotalKg_roundTripsPerSideAndBarbell() {
        assertEquals(40.0, WorkoutMath.fromTotalKg(80.0, LoadVariant.MACHINE_PER_SIDE, 0.0, 5.0), 0.001)
        assertEquals(80.0, WorkoutMath.toTotalKg(40.0, LoadVariant.MACHINE_PER_SIDE, 0.0, 5.0), 0.001)
        assertEquals(21.25, WorkoutMath.fromTotalKg(62.5, LoadVariant.BARBELL_PER_SIDE, 20.0, 5.0), 0.001)
        assertEquals(62.5, WorkoutMath.toTotalKg(21.25, LoadVariant.BARBELL_PER_SIDE, 20.0, 5.0), 0.001)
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

    @Test
    fun plannedSetCounts_ignoresDropSets() {
        val previous = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 1, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 2, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 3, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 4, isCompleted = true, dropGroupId = "g1", dropIndex = 1),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1, setNumber = 5, isCompleted = true, dropGroupId = "g1", dropIndex = 2)
        )
        // Tres efectivas + dos drops: los drops no son series planificadas extra.
        assertEquals(3 to 0, WorkoutMath.plannedSetCounts(3, 0, previous, rememberWarmups = true))
    }

    @Test
    fun setPositionLabel_dropsInheritParentPositionAndIgnoreThemselves() {
        val working1 = WorkoutSetEntity(id = 1, workoutId = 1, exerciseId = 1, setNumber = 1)
        val drop1 = WorkoutSetEntity(id = 2, workoutId = 1, exerciseId = 1, setNumber = 2, weightKg = 30.0, reps = 8, dropGroupId = "g1", dropIndex = 1)
        val drop2 = WorkoutSetEntity(id = 3, workoutId = 1, exerciseId = 1, setNumber = 3, weightKg = 20.0, reps = 6, dropGroupId = "g1", dropIndex = 2)
        val working2 = WorkoutSetEntity(id = 4, workoutId = 1, exerciseId = 1, setNumber = 4)
        val sets = listOf(working1, drop1, drop2, working2)

        assertEquals("Serie 1 de 2", WorkoutMath.setPositionLabel(working1, sets, isEs = true))
        assertEquals("Serie 1 de 2 · Drop 1", WorkoutMath.setPositionLabel(drop1, sets, isEs = true))
        assertEquals("Serie 1 de 2 · Drop 2", WorkoutMath.setPositionLabel(drop2, sets, isEs = true))
        assertEquals("Serie 2 de 2", WorkoutMath.setPositionLabel(working2, sets, isEs = true))
        assertEquals("Set 1 · Drop 1", WorkoutMath.setPositionLabel(drop1, sets, isEs = false, includeTotal = false))
    }

    @Test
    fun recommendDropWeight_rounds90PercentToRealEquipmentSteps() {
        // Polea/máquina: 90% de 40 = 36, redondeado al escalón de 2,5 kg -> 35.
        assertEquals(35.0, recommendDropWeight(40.0, EquipmentKind.MACHINE_CABLE, 2.5, 0.0), 0.001)
        // Escalón de 5 kg -> 35 (no 36).
        assertEquals(35.0, recommendDropWeight(40.0, EquipmentKind.MACHINE_CABLE, 5.0, 0.0), 0.001)
        // Barra: 90% de 100 con barra de 20 sigue siendo múltiplo del escalón.
        assertEquals(90.0, recommendDropWeight(100.0, EquipmentKind.BARBELL, 2.5, 20.0), 0.001)
        // Mancuerna: 90% de 40 = 36, múltiplo de 2.
        assertEquals(36.0, recommendDropWeight(40.0, EquipmentKind.DUMBBELL, 2.0, 0.0), 0.001)
        // Carga liviana por debajo de la barra: no se fuerza al piso de 20 kg.
        assertEquals(12.5, recommendDropWeight(15.0, EquipmentKind.BARBELL, 2.5, 20.0), 0.001)
    }

    @Test
    fun previousFieldHint_keepsWeightAndRepsSeparate() {
        assertEquals("ant. 60", WorkoutMath.previousFieldHint("60", isEs = true))
        assertEquals("ant. 8", WorkoutMath.previousFieldHint("8", isEs = true))
        assertEquals("last 60", WorkoutMath.previousFieldHint("60", isEs = false))
        assertNull(WorkoutMath.previousFieldHint("-", isEs = true))
        assertNull(WorkoutMath.previousFieldHint("   ", isEs = true))
    }

    @Test
    fun nextSetIndexAfterCompleteAndAdd_andNextSetNumber_neverSkipOrCollide() {
        val sets = listOf(
            WorkoutSetEntity(id = 1, workoutId = 1, exerciseId = 1, setNumber = 1, isCompleted = true),
            WorkoutSetEntity(id = 2, workoutId = 1, exerciseId = 1, setNumber = 2, isCompleted = false),
            WorkoutSetEntity(id = 3, workoutId = 1, exerciseId = 1, setNumber = 4, isCompleted = false)
        )
        assertEquals(1, WorkoutMath.nextSetIndexAfterCompleteAndAdd(0, sets))

        val allDone = sets.map { it.copy(isCompleted = true) }
        assertEquals(3, WorkoutMath.nextSetIndexAfterCompleteAndAdd(2, allDone))
        assertEquals(5, WorkoutMath.nextSetNumber(sets))
        assertEquals(1, WorkoutMath.nextSetNumber(emptyList()))
    }
}
