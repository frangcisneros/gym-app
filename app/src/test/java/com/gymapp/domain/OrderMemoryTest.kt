package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderMemoryTest {

    private val routine = listOf(10L, 20L, 30L)
    private val altered = listOf(30L, 10L, 20L)
    private val now = 10_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    /** Construye sesiones con tiempos crecientes: el último argumento es la más reciente. */
    private fun sessions(vararg orders: List<Long>): List<SessionOrder> =
        orders.mapIndexed { i, order -> SessionOrder((i + 1) * 1_000L, order) }

    private fun suggest(
        orders: List<SessionOrder>,
        routineOrder: List<Long> = routine,
        dismissedAtMillis: Long? = null,
        nowMillis: Long = now
    ) = OrderMemory.suggest(1L, routineOrder, orders, dismissedAtMillis, nowMillis)

    @Test
    fun noSessions_returnsNull() {
        assertNull(suggest(emptyList()))
    }

    @Test
    fun threeSessionsWithSameAlteredOrder_suggestsThatOrder() {
        val result = suggest(sessions(altered, altered, altered))
        assertNotNull(result)
        assertEquals(1L, result!!.routineId)
        assertEquals(altered, result.suggestedOrder)
        assertTrue(result.message.contains("orden"))
        assertTrue(result.message.contains("Guardar"))
    }

    @Test
    fun oneChangedSession_suggestsThatOrder() {
        // Con una sesión con orden distinto ya se pregunta al terminar.
        assertEquals(altered, suggest(sessions(routine, routine, altered))!!.suggestedOrder)
        // Si la más reciente volvió al orden de la rutina, no se pregunta.
        assertNull(suggest(sessions(altered, routine, routine)))
    }

    @Test
    fun differentChangeEachTime_suggestsLatest() {
        assertEquals(
            altered,
            suggest(sessions(listOf(30L, 20L, 10L), listOf(20L, 30L, 10L), altered))!!.suggestedOrder
        )
    }

    @Test
    fun exercisesNotInRoutine_areIgnored() {
        val withExtra = listOf(30L, 99L, 10L, 20L)
        val result = suggest(sessions(withExtra, withExtra, withExtra))
        assertEquals(altered, result!!.suggestedOrder)

        // Un ejercicio ajeno a la rutina no convierte al orden correcto en "cambiado".
        val routinePlusExtra = listOf(10L, 20L, 30L, 99L)
        assertNull(suggest(sessions(routinePlusExtra, routinePlusExtra, routinePlusExtra)))
    }

    @Test
    fun routineWithFewerThanThreeExercises_returnsNull() {
        val shortOrder = listOf(10L, 20L)
        val reversed = listOf(20L, 10L)
        assertNull(suggest(sessions(reversed, reversed, reversed), routineOrder = shortOrder))
    }

    @Test
    fun recentDismiss_returnsNull() {
        val alteredSessions = sessions(altered, altered, altered)
        assertNull(suggest(alteredSessions, dismissedAtMillis = now - 10 * day))
    }

    @Test
    fun dismissOlderThanTwentyEightDays_suggestsAgain() {
        val alteredSessions = sessions(altered, altered, altered)
        assertNotNull(suggest(alteredSessions, dismissedAtMillis = now - 29 * day))
    }

    @Test
    fun dismissExactlyTwentyEightDaysAgo_suggestsAgain() {
        val alteredSessions = sessions(altered, altered, altered)
        assertNotNull(suggest(alteredSessions, dismissedAtMillis = now - 28 * day))
        assertNull(suggest(alteredSessions, dismissedAtMillis = now - 28 * day + 1))
    }

    @Test
    fun sessionsAreOrderedByFinishedAtMillis() {
        val shuffled = listOf(
            SessionOrder(3_000L, altered),   // más reciente
            SessionOrder(1_000L, routine),
            SessionOrder(2_000L, altered)
        )
        assertNotNull(suggest(shuffled))
    }

    @Test
    fun latestSessionMissingAnExercise_keepsItAtTheEnd() {
        val partial = listOf(30L, 10L)
        val result = suggest(sessions(partial, partial, partial))
        assertEquals(listOf(30L, 10L, 20L), result!!.suggestedOrder)
    }

    @Test
    fun twoSessionsWithSameAlteredOrder_suggests() {
        val result = suggest(sessions(altered, altered))
        assertEquals(altered, result!!.suggestedOrder)
    }
}
