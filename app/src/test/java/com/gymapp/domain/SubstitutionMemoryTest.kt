package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubstitutionMemoryTest {

    private val dayMillis = 86_400_000L
    private val nowMillis = 200L * dayMillis

    private fun millisAgo(days: Long): Long = nowMillis - days * dayMillis

    private fun record(from: Long, to: Long, daysAgo: Long, completedSets: Int = 3) =
        SubstitutionRecord(
            fromExerciseId = from,
            toExerciseId = to,
            atMillis = millisAgo(daysAgo),
            completedSets = completedSets
        )

    // 1) 3 cambios del mismo par dentro de la ventana -> sugiere permanente.
    @Test
    fun threeChangesInWindow_suggestsPermanent() {
        val history = listOf(record(1, 2, 30), record(1, 2, 20), record(1, 2, 5))
        val advice = SubstitutionMemory.advise(history, 1, 2, nowMillis)
        assertEquals(3, advice.count)
        assertTrue(advice.suggestPermanent)
        assertEquals(1L, advice.fromExerciseId)
        assertEquals(2L, advice.toExerciseId)
    }

    // 2) 2 cambios -> todavía no sugiere.
    @Test
    fun twoChangesInWindow_doesNotSuggest() {
        val advice = SubstitutionMemory.advise(listOf(record(1, 2, 40), record(1, 2, 1)), 1, 2, nowMillis)
        assertEquals(2, advice.count)
        assertFalse(advice.suggestPermanent)
    }

    // 3) Cambios de más de 90 días no cuentan.
    @Test
    fun oldChangesOutsideWindow_doNotCount() {
        val history = listOf(
            record(1, 2, 91),
            record(1, 2, 120),
            record(1, 2, 200),
            record(1, 2, 10)
        )
        val advice = SubstitutionMemory.advise(history, 1, 2, nowMillis)
        assertEquals(1, advice.count)
        assertFalse(advice.suggestPermanent)
    }

    // 4) El límite de la ventana es inclusivo: exactamente 90 días atrás cuenta.
    @Test
    fun recordExactlyAtWindowEdge_counts() {
        val history = listOf(record(1, 2, 90), record(1, 2, 89), record(1, 2, 88))
        assertEquals(3, SubstitutionMemory.advise(history, 1, 2, nowMillis).count)
    }

    // 5) Preguntar por otro par devuelve count 0 y no sugiere.
    @Test
    fun adviseForAnotherPair_returnsZero() {
        val history = listOf(record(1, 2, 1), record(1, 2, 2), record(1, 2, 3), record(3, 4, 1))
        val advice = SubstitutionMemory.advise(history, 3, 4, nowMillis)
        assertEquals(1, advice.count)
        assertFalse(advice.suggestPermanent)

        val unknown = SubstitutionMemory.advise(history, 9, 10, nowMillis)
        assertEquals(0, unknown.count)
        assertFalse(unknown.suggestPermanent)
    }

    // 6) completedSets se ignora: la cuenta depende sólo de la repetición del par.
    @Test
    fun completedSets_doNotAffectCount() {
        val history = listOf(
            record(1, 2, 5, completedSets = 0),
            record(1, 2, 4, completedSets = 1),
            record(1, 2, 3, completedSets = 10)
        )
        val advice = SubstitutionMemory.advise(history, 1, 2, nowMillis)
        assertEquals(3, advice.count)
        assertTrue(advice.suggestPermanent)
    }

    // 7) Agrupa por par y filtra: sólo pares con >= 3 cambios en la ventana.
    @Test
    fun suggestedPermanentChanges_groupsByPairAndFilters() {
        val history = listOf(
            record(1, 2, 60), record(1, 2, 50), record(1, 2, 40), record(1, 2, 5),
            record(3, 4, 30), record(3, 4, 10),
            record(5, 6, 100), record(5, 6, 95), record(5, 6, 92),
            record(7, 8, 7), record(7, 8, 6), record(7, 8, 5)
        )
        val suggestions = SubstitutionMemory.suggestedPermanentChanges(history, nowMillis)

        assertEquals(listOf(1L to 2L, 7L to 8L), suggestions.map { it.fromExerciseId to it.toExerciseId })
        assertEquals(listOf(4, 3), suggestions.map { it.count })
        assertTrue(suggestions.all { it.suggestPermanent })
    }

    // 8) Empate de cantidad: gana el par con el cambio más reciente.
    @Test
    fun suggestedPermanentChanges_tieBrokenByRecency() {
        val antiguo = listOf(record(1, 2, 80), record(1, 2, 70), record(1, 2, 60))
        val reciente = listOf(record(3, 4, 20), record(3, 4, 10), record(3, 4, 2))
        val suggestions = SubstitutionMemory.suggestedPermanentChanges(antiguo + reciente, nowMillis)

        assertEquals(listOf(3L to 4L, 1L to 2L), suggestions.map { it.fromExerciseId to it.toExerciseId })
        assertEquals(listOf(3, 3), suggestions.map { it.count })
    }

    // 9) Lista vacía -> sin sugerencias.
    @Test
    fun emptyHistory_returnsEmpty() {
        assertTrue(SubstitutionMemory.suggestedPermanentChanges(emptyList(), nowMillis).isEmpty())
        assertEquals(0, SubstitutionMemory.advise(emptyList(), 1, 2, nowMillis).count)
    }
}
