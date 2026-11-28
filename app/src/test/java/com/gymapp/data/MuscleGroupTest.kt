package com.gymapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MuscleGroupTest {

    @Test
    fun allMuscleGroups_haveNonBlankLabelsAndExpectedBroadCategories() {
        val broadCategoriesEn = MuscleGroup.entries.map { it.broadCategoryEn }.toSet()
        val broadCategoriesEs = MuscleGroup.entries.map { it.broadCategoryEs }.toSet()

        assertEquals(
            setOf("Chest", "Back", "Legs", "Glutes", "Shoulders", "Arms", "Core"),
            broadCategoriesEn
        )
        assertEquals(
            setOf("Pecho", "Espalda", "Piernas", "Glúteos", "Hombros", "Brazos", "Abdomen"),
            broadCategoriesEs
        )

        for (group in MuscleGroup.entries) {
            assertTrue("Missing labelEs for $group", group.labelEs.isNotBlank())
            assertTrue("Missing labelEn for $group", group.labelEn.isNotBlank())
            assertEquals(group.labelEs, group.label(AppLanguage.ES))
            assertEquals(group.labelEn, group.label(AppLanguage.EN))
        }
    }

    @Test
    fun parseCsvAndToCsv_handleRoundTripWhitespaceCaseDeduplicationAndUnknownTokens() {
        assertEquals(emptyList<MuscleGroup>(), MuscleGroup.parseCsv(""))
        assertEquals(emptyList<MuscleGroup>(), MuscleGroup.parseCsv("  ,  , "))

        val parsed = MuscleGroup.parseCsv(" chest , TRICEPS, unknown_muscle, Chest, shoulders ")
        assertEquals(
            listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
            parsed
        )

        val csv = MuscleGroup.toCsv(parsed + MuscleGroup.CHEST)
        assertEquals("CHEST,TRICEPS,SHOULDERS", csv)
        assertEquals(parsed, MuscleGroup.parseCsv(csv))
    }
}
