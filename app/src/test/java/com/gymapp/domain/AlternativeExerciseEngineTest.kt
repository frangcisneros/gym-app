package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup
import com.gymapp.data.SeedCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlternativeExerciseEngineTest {

    private val catalog = SeedCatalog.builtInExercises().mapIndexed { index, ex ->
        ex.copy(id = index + 1L)
    }
    private val bySlug = catalog.associateBy { it.slug }

    @Test
    fun rankAlternatives_prioritizesExplicitAndRelevantAlternativesAndExcludesUnrelated() {
        val bench = bySlug.getValue("bench_press")
        val options = AlternativeExerciseEngine.rankAlternatives(
            occupiedExercise = bench,
            allExercises = catalog,
            alreadyInWorkoutExerciseIds = emptySet()
        )

        val autoSlugs = options.autoSuggestions.map { it.exercise.slug }
        assertFalse("Occupied exercise must be excluded", bench.slug in autoSlugs)
        assertFalse("Unrelated leg exercise must be filtered by relevance gate", "back_squat" in autoSlugs)
        assertFalse("Unrelated calf raise must be filtered by relevance gate", "calf_raise" in autoSlugs)
        // incline_db_press is explicit #0 + primary CHEST + COMPOUND + Dumbbell != Barbell + shared secondaries
        assertEquals("incline_db_press", autoSlugs.first())
        assertTrue(options.autoSuggestions.first().isExplicitAlternative)
        assertTrue(options.autoSuggestions.first().sharesPrimaryMuscle)
        assertTrue(options.autoSuggestions.first().differentEquipment)

        val scores = options.autoSuggestions.map { it.score }
        assertEquals(scores.sortedDescending(), scores)
        assertFalse(options.manualCatalog.any { it.slug == bench.slug })
    }

    @Test
    fun rankAlternatives_excludesAlreadyInWorkoutFromAutoAndPrioritizesDifferentEquipment() {
        val bench = bySlug.getValue("bench_press")
        val inclineId = bySlug.getValue("incline_db_press").id
        val pushUpId = bySlug.getValue("push_up").id

        val options = AlternativeExerciseEngine.rankAlternatives(
            occupiedExercise = bench,
            allExercises = catalog,
            alreadyInWorkoutExerciseIds = setOf(inclineId, pushUpId)
        )
        val autoIds = options.autoSuggestions.map { it.exercise.id }.toSet()
        assertFalse(inclineId in autoIds)
        assertFalse(pushUpId in autoIds)
        assertTrue(bySlug.getValue("chest_dips").id in autoIds)

        // Synthetic tie-breaker: different equipment outscores same equipment
        val occupied = ExerciseEntity(
            id = 100L, slug = "bb_curl", nameEn = "Barbell Curl", nameEs = "Curl Barra",
            muscleGroupEn = "Arms", muscleGroupEs = "Brazos", equipmentEn = "Barbell", equipmentEs = "Barra",
            primaryMuscles = "BICEPS", movementPattern = "ISOLATION"
        )
        val sameEquip = occupied.copy(id = 101L, slug = "ez_curl", nameEn = "EZ Curl", nameEs = "Curl EZ")
        val diffEquip = occupied.copy(id = 102L, slug = "db_curl", nameEn = "DB Curl", nameEs = "Curl Mancuerna", equipmentEn = "Dumbbell", equipmentEs = "Mancuernas")
        val ranked = AlternativeExerciseEngine.rankAlternatives(
            occupiedExercise = occupied,
            allExercises = listOf(occupied, sameEquip, diffEquip),
            alreadyInWorkoutExerciseIds = emptySet()
        )
        assertEquals(listOf("db_curl", "ez_curl"), ranked.autoSuggestions.map { it.exercise.slug })
    }

    @Test
    fun rankAlternatives_manualCatalogFiltersByQueryAndMuscleAndHandlesCustomFallback() {
        val bench = bySlug.getValue("bench_press")

        val poleaChest = AlternativeExerciseEngine.rankAlternatives(
            occupiedExercise = bench,
            allExercises = catalog,
            alreadyInWorkoutExerciseIds = emptySet(),
            query = "polea",
            muscleFilter = MuscleGroup.CHEST
        )
        assertEquals(listOf("cable_fly"), poleaChest.manualCatalog.map { it.slug })

        val customOccupied = ExerciseEntity(
            id = 200L,
            slug = "custom_chest_press",
            nameEn = "Custom Chest Machine",
            nameEs = "Press Pecho Custom",
            muscleGroupEn = "Chest",
            muscleGroupEs = "Pecho",
            equipmentEn = "Machine",
            equipmentEs = "Máquina",
            primaryMuscles = "",
            secondaryMuscles = ""
        )
        val customOptions = AlternativeExerciseEngine.rankAlternatives(
            occupiedExercise = customOccupied,
            allExercises = catalog + customOccupied,
            alreadyInWorkoutExerciseIds = emptySet()
        )
        assertTrue(customOptions.autoSuggestions.isNotEmpty())
        assertTrue(customOptions.autoSuggestions.all { MuscleGroup.CHEST in it.exercise.primaryMuscleList() })
    }

    @Test
    fun rankAlternatives_excludesUnsavedOccupiedCustomExerciseWithZeroIdAndBlankSlug() {
        val unsavedA = ExerciseEntity(
            id = 0L,
            slug = "",
            nameEn = "Custom Press A",
            nameEs = "Press Custom A",
            muscleGroupEn = "Chest",
            muscleGroupEs = "Pecho",
            equipmentEn = "Machine",
            equipmentEs = "Máquina",
            primaryMuscles = "CHEST",
            movementPattern = "COMPOUND"
        )
        val unsavedB = ExerciseEntity(
            id = 0L,
            slug = "",
            nameEn = "Custom Press B",
            nameEs = "Press Custom B",
            muscleGroupEn = "Chest",
            muscleGroupEs = "Pecho",
            equipmentEn = "Dumbbell",
            equipmentEs = "Mancuernas",
            primaryMuscles = "CHEST",
            movementPattern = "COMPOUND"
        )

        val options = AlternativeExerciseEngine.rankAlternatives(
            occupiedExercise = unsavedA,
            allExercises = listOf(unsavedA, unsavedB),
            alreadyInWorkoutExerciseIds = emptySet()
        )

        assertFalse(options.autoSuggestions.any { it.exercise === unsavedA })
        assertFalse(options.manualCatalog.any { it === unsavedA })
        assertEquals(listOf(unsavedB), options.autoSuggestions.map { it.exercise })
        assertEquals(listOf(unsavedB), options.manualCatalog)
    }
}
