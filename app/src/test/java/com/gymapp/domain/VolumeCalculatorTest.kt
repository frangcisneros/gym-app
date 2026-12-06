package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup
import com.gymapp.data.SetType
import com.gymapp.data.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeCalculatorTest {

    private fun exercise(
        id: Long,
        name: String,
        primary: String,
        secondary: String = "",
        muscleGroupEn: String = "Chest",
        muscleGroupEs: String = "Pecho"
    ) = ExerciseEntity(
        id = id,
        slug = name.lowercase().replace(" ", "_"),
        nameEn = name,
        nameEs = name,
        muscleGroupEn = muscleGroupEn,
        muscleGroupEs = muscleGroupEs,
        equipmentEn = "Barbell",
        equipmentEs = "Barra",
        primaryMuscles = primary,
        secondaryMuscles = secondary
    )

    @Test
    fun computeSessionVolume_emptySetsReturnsZeroesAndNoNaN() {
        val summary = VolumeCalculator.computeSessionVolume(emptyList(), emptyMap())
        assertEquals(0, summary.workingSetsCount)
        assertEquals(0, summary.warmupSetsCount)
        assertEquals(0, summary.feederSetsCount)
        assertEquals(0.0, summary.totalVolumeKg, 0.001)
        assertEquals(0.0, summary.totalEffectiveSets, 0.001)
        assertEquals(0, summary.unmappedSetsCount)
        assertTrue(summary.byMuscle.isEmpty())
    }

    @Test
    fun computeSessionVolume_tracksPrimarySecondaryAndWarmupFeederSeparately() {
        val bench = exercise(1L, "Bench Press", primary = "CHEST", secondary = "TRICEPS,SHOULDERS")
        val pushdown = exercise(2L, "Tricep Pushdown", primary = "TRICEPS", secondary = "", muscleGroupEn = "Arms", muscleGroupEs = "Brazos")
        val exercisesById = mapOf(1L to bench, 2L to pushdown)

        val sets = listOf(
            // Completed warmup & feeder should NOT inflate working sets or kg volume
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 1, weightKg = 40.0, reps = 10, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 2, weightKg = 60.0, reps = 5, setType = SetType.FEEDER.name, isCompleted = true),
            // Incomplete sets should be completely ignored
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 3, weightKg = 80.0, reps = 8, isWarmup = true, isCompleted = false),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 4, weightKg = 100.0, reps = 8, isCompleted = false),
            // Two completed working sets of Bench (80x10 + 80x10 = 1600 kg)
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 5, weightKg = 80.0, reps = 10, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 6, weightKg = 80.0, reps = 10, isCompleted = true),
            // One completed working set of Pushdown (30x12 = 360 kg)
            WorkoutSetEntity(workoutId = 1, exerciseId = 2L, setNumber = 1, weightKg = 30.0, reps = 12, isCompleted = true)
        )

        val summary = VolumeCalculator.computeSessionVolume(sets, exercisesById)
        assertEquals(3, summary.workingSetsCount)
        assertEquals(1, summary.warmupSetsCount)
        assertEquals(1, summary.feederSetsCount)
        assertEquals(1960.0, summary.totalVolumeKg, 0.001)
        // CHEST: 2.0, TRICEPS: 1 direct + 2*0.5 indirect = 2.0, SHOULDERS: 2*0.5 = 1.0 => total = 5.0
        assertEquals(5.0, summary.totalEffectiveSets, 0.001)

        val chest = summary.byMuscle.getValue(MuscleGroup.CHEST)
        assertEquals(2, chest.directSets)
        assertEquals(0, chest.indirectSets)
        assertEquals(2.0, chest.effectiveSets, 0.001)
        assertEquals(1600.0, chest.volumeKg, 0.001)
        assertEquals(0.4f, chest.shareFraction, 0.001f)

        val triceps = summary.byMuscle.getValue(MuscleGroup.TRICEPS)
        assertEquals(1, triceps.directSets)
        assertEquals(2, triceps.indirectSets)
        assertEquals(2.0, triceps.effectiveSets, 0.001)
        assertEquals(360.0, triceps.volumeKg, 0.001) // indirect sets do NOT double-count kg volume
        assertEquals(0.4f, triceps.shareFraction, 0.001f)

        val shoulders = summary.byMuscle.getValue(MuscleGroup.SHOULDERS)
        assertEquals(0, shoulders.directSets)
        assertEquals(2, shoulders.indirectSets)
        assertEquals(1.0, shoulders.effectiveSets, 0.001)
        assertEquals(0.0, shoulders.volumeKg, 0.001)
        assertEquals(0.2f, shoulders.shareFraction, 0.001f)

        val totalShare = summary.byMuscle.values.sumOf { it.shareFraction.toDouble() }
        assertEquals(1.0, totalShare, 0.001)
    }

    @Test
    fun computeSessionVolume_bodyweightSetsCountTowardMuscleSetsAndShares() {
        val pullUp = exercise(10L, "Pull Up", primary = "BACK", secondary = "BICEPS,CORE", muscleGroupEn = "Back", muscleGroupEs = "Espalda")
        val sets = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 10L, setNumber = 1, weightKg = 0.0, reps = 10, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 10L, setNumber = 2, weightKg = 0.0, reps = 8, isCompleted = true)
        )

        val summary = VolumeCalculator.computeSessionVolume(sets, mapOf(10L to pullUp))
        assertEquals(2, summary.workingSetsCount)
        assertEquals(0.0, summary.totalVolumeKg, 0.001)
        assertEquals(4.0, summary.totalEffectiveSets, 0.001) // BACK 2.0 + BICEPS 1.0 + CORE 1.0
        assertEquals(0.5f, summary.byMuscle.getValue(MuscleGroup.BACK).shareFraction, 0.001f)
        assertEquals(0.25f, summary.byMuscle.getValue(MuscleGroup.BICEPS).shareFraction, 0.001f)
    }

    @Test
    fun computeSessionVolume_deduplicatesOverlapAndHandlesFallbackAndUnmappedExercises() {
        val overlapped = exercise(1L, "Overlap", primary = "CHEST", secondary = "CHEST,TRICEPS")
        val customBroad = exercise(2L, "Custom Legs", primary = "", secondary = "", muscleGroupEn = "Legs", muscleGroupEs = "Piernas")
        val customOther = exercise(3L, "Custom Other", primary = "", secondary = "", muscleGroupEn = "Other", muscleGroupEs = "Otro")

        val sets = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 1, weightKg = 50.0, reps = 10, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 2L, setNumber = 1, weightKg = 60.0, reps = 10, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 3L, setNumber = 1, weightKg = 20.0, reps = 10, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 999L, setNumber = 1, weightKg = 10.0, reps = 10, isCompleted = true)
        )

        val summary = VolumeCalculator.computeSessionVolume(
            sets,
            mapOf(1L to overlapped, 2L to customBroad, 3L to customOther)
        )

        assertEquals(4, summary.workingSetsCount)
        assertEquals(1400.0, summary.totalVolumeKg, 0.001)
        // Overlap: CHEST must be 1 direct + 0 indirect = 1.0 (not 1.5)
        val chest = summary.byMuscle.getValue(MuscleGroup.CHEST)
        assertEquals(1, chest.directSets)
        assertEquals(0, chest.indirectSets)
        assertEquals(1.0, chest.effectiveSets, 0.001)
        // Custom broad "Legs" mapped to QUADS
        assertEquals(1.0, summary.byMuscle.getValue(MuscleGroup.QUADS).effectiveSets, 0.001)
        assertEquals(600.0, summary.byMuscle.getValue(MuscleGroup.QUADS).volumeKg, 0.001)
        // "Other" and missing exerciseId tracked in unmapped without crashing
        assertEquals(2, summary.unmappedSetsCount)
        assertEquals(300.0, summary.unmappedVolumeKg, 0.001)
        assertFalse(summary.byMuscle.isEmpty())
    }

    @Test
    fun computeSessionVolume_countsDropVolumeButOnlyParentEffectiveSet() {
        val bench = exercise(1L, "Bench Press", primary = "CHEST")
        val sets = listOf(
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 1, weightKg = 40.0, reps = 10, isCompleted = true),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 2, weightKg = 30.0, reps = 8, isCompleted = true, dropGroupId = "g1", dropIndex = 1),
            WorkoutSetEntity(workoutId = 1, exerciseId = 1L, setNumber = 3, weightKg = 20.0, reps = 6, isCompleted = true, dropGroupId = "g1", dropIndex = 2)
        )

        val summary = VolumeCalculator.computeSessionVolume(sets, mapOf(1L to bench))
        // 40*10 + 30*8 + 20*6 = 400 + 240 + 120
        assertEquals(760.0, summary.totalVolumeKg, 0.001)
        // Sólo la serie padre cuenta como efectiva.
        assertEquals(1, summary.workingSetsCount)
        assertEquals(1.0, summary.totalEffectiveSets, 0.001)

        val chest = summary.byMuscle.getValue(MuscleGroup.CHEST)
        assertEquals(1, chest.directSets)
        assertEquals(1.0, chest.effectiveSets, 0.001)
        // El volumen por músculo incluye los drops.
        assertEquals(760.0, chest.volumeKg, 0.001)
    }
}
