package com.gymapp.domain

import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseBilingualTest {

    private val bench = ExerciseEntity(
        slug = "bench_press",
        nameEn = "Bench Press (Barbell)",
        nameEs = "Press de Banca (Barra)",
        muscleGroupEn = "Chest",
        muscleGroupEs = "Pecho",
        equipmentEn = "Barbell",
        equipmentEs = "Barra",
        gifAsset = "bench_press.gif"
    )

    @Test
    fun displayHelpers_returnExpectedLanguageStrings() {
        assertEquals("Press de Banca (Barra)", bench.displayName(AppLanguage.ES))
        assertEquals("Bench Press (Barbell)", bench.displayName(AppLanguage.EN))
        assertEquals("Pecho", bench.displayMuscle(AppLanguage.ES))
        assertEquals("Chest", bench.displayMuscle(AppLanguage.EN))
    }

    @Test
    fun matchesQuery_findsByEitherSpanishOrEnglishFields() {
        assertTrue(bench.matchesQuery("banca"))
        assertTrue(bench.matchesQuery("BENCH"))
        assertTrue(bench.matchesQuery("pecho"))
        assertTrue(bench.matchesQuery("barbell"))
        assertFalse(bench.matchesQuery("sentadilla"))
    }
}
