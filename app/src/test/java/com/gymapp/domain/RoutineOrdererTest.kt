package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup
import com.gymapp.data.SeedCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineOrdererTest {

    private val catalog = SeedCatalog.builtInExercises().mapIndexed { index, ex ->
        ex.copy(id = index + 1L)
    }
    private val bySlug = catalog.associateBy { it.slug }
    private val byId = catalog.associateBy { it.id }

    private fun draft(slug: String) = RoutineDraftItem(exerciseId = bySlug.getValue(slug).id)

    @Test
    fun orderExercises_byMuscleSequenceCompoundsFirstGroupsAndOrdersCorrectly() {
        val input = listOf(
            draft("cable_fly"),       // CHEST, ISOLATION
            draft("tricep_pushdown"), // TRICEPS, ISOLATION
            draft("bench_press"),     // CHEST, COMPOUND
            draft("chest_dips"),      // CHEST, COMPOUND
            draft("skullcrusher")     // TRICEPS, ISOLATION
        )

        val ordered = RoutineOrderer.orderExercises(
            items = input,
            exercisesById = byId,
            preset = OrderPreset.BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST,
            muscleSequence = listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS)
        )

        assertEquals(
            listOf("bench_press", "chest_dips", "cable_fly", "tricep_pushdown", "skullcrusher"),
            ordered.map { byId.getValue(it.exerciseId).slug }
        )
        assertEquals(listOf(0, 0, 0, 1, 1), ordered.map { it.muscleBlockOrder })

        val singleStale = listOf(draft("bench_press").copy(muscleBlockOrder = 4))
        val singleNormalized = RoutineOrderer.orderExercises(
            items = singleStale,
            exercisesById = byId,
            preset = OrderPreset.BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST,
            muscleSequence = listOf(MuscleGroup.CHEST)
        )
        assertEquals(listOf(0), singleNormalized.map { it.muscleBlockOrder })
    }

    @Test
    fun orderExercises_multiPrimaryRespectsMuscleSequence() {
        val input = listOf(
            draft("bench_press"), // CHEST
            draft("deadlift")     // BACK,HAMSTRINGS
        )
        val ordered = RoutineOrderer.orderExercises(
            items = input,
            exercisesById = byId,
            preset = OrderPreset.BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST,
            muscleSequence = listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.CHEST)
        )
        assertEquals(listOf("deadlift", "bench_press"), ordered.map { byId.getValue(it.exerciseId).slug })
    }

    @Test
    fun orderExercises_compoundsFirstGlobalPreservesRelativeOrderWithinPartitions() {
        val input = listOf(
            draft("cable_fly"),
            draft("bench_press"),
            draft("lateral_raise"),
            draft("overhead_press")
        )
        val ordered = RoutineOrderer.orderExercises(
            items = input,
            exercisesById = byId,
            preset = OrderPreset.COMPOUNDS_FIRST_GLOBAL
        )
        assertEquals(
            listOf("bench_press", "overhead_press", "cable_fly", "lateral_raise"),
            ordered.map { byId.getValue(it.exerciseId).slug }
        )
    }

    @Test
    fun orderExercises_alternatingMusclesAvoidsAdjacentSameMuscleWhenPossible() {
        val input = listOf(
            draft("bench_press"),
            draft("incline_db_press"),
            draft("cable_fly"),
            draft("barbell_row"),
            draft("tricep_pushdown")
        )
        val ordered = RoutineOrderer.orderExercises(
            items = input,
            exercisesById = byId,
            preset = OrderPreset.ALTERNATING_MUSCLES
        )
        assertEquals(input.size, ordered.size)
        val muscles = ordered.map { RoutineOrderer.primaryMuscleFor(byId[it.exerciseId]) }
        for (i in 0 until muscles.lastIndex) {
            assertNotEquals("Adjacent same muscle at $i in $muscles", muscles[i], muscles[i + 1])
        }

        // Single-muscle list degrades cleanly without dropping items
        val chestOnly = listOf(draft("cable_fly"), draft("bench_press"))
        assertEquals(2, RoutineOrderer.orderExercises(chestOnly, byId, OrderPreset.ALTERNATING_MUSCLES).size)
    }

    @Test
    fun orderExercises_manualPreservesExactInputOrder() {
        val input = listOf(draft("cable_fly"), draft("bench_press"), draft("skullcrusher"))
        val ordered = RoutineOrderer.orderExercises(
            items = input,
            exercisesById = byId,
            preset = OrderPreset.MANUAL,
            muscleSequence = listOf(MuscleGroup.TRICEPS, MuscleGroup.CHEST)
        )
        assertEquals(input, ordered)
    }

    @Test
    fun moveItem_handlesValidAndOutOfBoundsIndicesSafely() {
        val items = listOf("A", "B", "C", "D")
        assertEquals(listOf("B", "C", "A", "D"), RoutineOrderer.moveItem(items, 0, 2))
        assertEquals(listOf("A", "D", "B", "C"), RoutineOrderer.moveItem(items, 3, 1))
        assertEquals(items, RoutineOrderer.moveItem(items, 1, 1))
        assertEquals(items, RoutineOrderer.moveItem(items, -1, 2))
        assertEquals(items, RoutineOrderer.moveItem(items, 0, 99))
        assertEquals(emptyList<String>(), RoutineOrderer.moveItem(emptyList<String>(), 0, 0))
    }

    @Test
    fun exercisesForMuscleAndGrouping_coverCatalogSecondaryAndCustomFallback() {
        val grouped = RoutineOrderer.groupExercisesByMuscle(catalog, includeSecondary = false)
        for (muscle in MuscleGroup.entries) {
            assertTrue("Expected primary exercise for $muscle", grouped.getValue(muscle).isNotEmpty())
        }
        assertTrue(grouped.getValue(MuscleGroup.BACK).any { it.slug == "deadlift" })
        assertTrue(grouped.getValue(MuscleGroup.HAMSTRINGS).any { it.slug == "deadlift" })

        val tricepsWithSecondary = RoutineOrderer.exercisesForMuscle(catalog, MuscleGroup.TRICEPS, includeSecondary = true)
        val firstSecondaryIdx = tricepsWithSecondary.indexOfFirst { it.slug == "bench_press" }
        val lastPrimaryIdx = tricepsWithSecondary.indexOfLast { MuscleGroup.TRICEPS in it.primaryMuscleList() }
        assertTrue(firstSecondaryIdx > lastPrimaryIdx)

        val custom = ExerciseEntity(
            id = 999L,
            nameEn = "Custom Chest",
            nameEs = "Pecho Custom",
            muscleGroupEn = "Chest",
            muscleGroupEs = "Pecho",
            equipmentEn = "Machine",
            equipmentEs = "Máquina"
        )
        val chestMatches = RoutineOrderer.exercisesForMuscle(listOf(custom), MuscleGroup.CHEST)
        assertEquals(listOf(custom), chestMatches)

        val entities = RoutineOrderer.toRoutineExerciseEntities(
            routineId = 7L,
            items = listOf(draft("bench_press").copy(muscleBlockOrder = 0), draft("tricep_pushdown").copy(muscleBlockOrder = 1))
        )
        assertEquals(listOf(0, 1), entities.map { it.sortOrder })
        assertEquals(listOf(7L, 7L), entities.map { it.routineId })
    }
}
