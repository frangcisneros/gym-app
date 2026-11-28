package com.gymapp.domain

import com.gymapp.data.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionComparisonTest {

    private fun set(
        id: Long,
        exerciseId: Long,
        setNumber: Int = 1,
        completedAt: Long? = null,
        replacedFrom: Long? = null
    ) = WorkoutSetEntity(
        id = id,
        workoutId = 1L,
        exerciseId = exerciseId,
        setNumber = setNumber,
        isCompleted = completedAt != null,
        completedAt = completedAt,
        replacedFromExerciseId = replacedFrom
    )

    @Test
    fun sessionOrder_completedFirstByCompletionThenPendingByCreation() {
        val sets = listOf(
            set(1, 10),
            set(2, 11),
            set(3, 12, completedAt = 300),
            set(4, 10, completedAt = 100)
        )
        assertEquals(listOf(10L, 12L, 11L), SessionComparison.sessionOrder(sets))
    }

    @Test
    fun sessionOrder_usesFirstCompletedSetOfEachExercise() {
        val sets = listOf(
            set(1, 10, setNumber = 1, completedAt = 500),
            set(2, 10, setNumber = 2, completedAt = 900),
            set(3, 11, completedAt = 100)
        )
        assertEquals(listOf(11L, 10L), SessionComparison.sessionOrder(sets))
    }

    @Test
    fun compare_flagsDifferentOrderAgainstLastSession() {
        val last = listOf(
            set(1, 10, completedAt = 100),
            set(2, 11, completedAt = 200),
            set(3, 12, completedAt = 300)
        )
        val current = listOf(
            set(4, 10),
            set(5, 11),
            set(6, 12, completedAt = 500)
        )
        val result = SessionComparison.compare(current, last)

        assertEquals(3, result.getValue(12).lastSessionOrder)
        assertTrue(result.getValue(12).differentOrder)
        assertEquals(1, result.getValue(10).lastSessionOrder)
        assertTrue(result.getValue(10).differentOrder)
        assertEquals(2, result.getValue(11).lastSessionOrder)
        assertTrue(result.getValue(11).differentOrder)
    }

    @Test
    fun compare_sameOrderHasNoWarnings() {
        val last = listOf(set(1, 10, completedAt = 100), set(2, 11, completedAt = 200))
        val current = listOf(set(3, 10, completedAt = 300), set(4, 11, completedAt = 400))
        val result = SessionComparison.compare(current, last)
        assertTrue(result.values.none { it.hasWarning })
    }

    @Test
    fun compare_absentExerciseAndSubstitutions() {
        val last = listOf(
            set(1, 10, completedAt = 100),
            set(2, 20, completedAt = 200, replacedFrom = 30)
        )
        // 30 no se hizo: lo reemplazó 20. Hoy vuelve 30 y 40 reemplaza a 20.
        val current = listOf(
            set(3, 30, completedAt = 300),
            set(4, 40, completedAt = 400, replacedFrom = 20),
            set(5, 50)
        )
        val result = SessionComparison.compare(current, last)

        assertNull(result.getValue(30).lastSessionOrder)
        assertEquals(20L, result.getValue(30).substitutedByExerciseId)
        assertTrue(result.getValue(30).hasWarning)
        assertEquals(20L, result.getValue(40).substitutedFromExerciseId)
        assertNull(result.getValue(50).lastSessionOrder)
        assertNull(result.getValue(50).substitutedByExerciseId)
        assertTrue(result.getValue(50).hasWarning)
        assertFalse(result.getValue(40).differentOrder)
    }

    @Test
    fun compare_emptyInputsAreSafe() {
        assertTrue(SessionComparison.compare(emptyList(), emptyList()).isEmpty())
        val current = listOf(set(1, 10, completedAt = 100))
        assertTrue(SessionComparison.compare(current, emptyList()).containsKey(10L))
    }
}
