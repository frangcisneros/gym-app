package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupPlannerTest {

    private fun plan(
        workingWeightKg: Double,
        isCompound: Boolean = true,
        isBarbell: Boolean = true,
        barWeightKg: Double = 20.0,
        incrementKg: Double = 2.5
    ) = WarmupPlanner.plan(workingWeightKg, isCompound, isBarbell, barWeightKg, incrementKg)

    private fun List<WarmupSet>.shape() = map { it.weightKg to it.reps }

    @Test
    fun compoundBarbell100kg_producesFullRamp() {
        assertEquals(
            listOf(WarmupSet(45.0, 8), WarmupSet(70.0, 5), WarmupSet(85.0, 3)),
            plan(100.0)
        )
    }

    @Test
    fun compoundBarbell30kg_startsAtEmptyBarAndSkipsImpossibleWeights() {
        // 45 % = 13,5 kg no existe con escalón 2,5: se usa la barra vacía (20 x 8) y luego 25 x 3.
        assertEquals(listOf(20.0 to 8, 25.0 to 3), plan(30.0).shape())
    }

    @Test
    fun compoundBarbell20kg_doesNotRepeatWorkingWeight() {
        assertTrue(plan(20.0).isEmpty())
    }

    @Test
    fun isolationCable40kg_roundsToStackIncrement() {
        assertEquals(
            listOf(WarmupSet(20.0, 8)),
            plan(40.0, isCompound = false, isBarbell = false, barWeightKg = 0.0, incrementKg = 5.0)
        )
    }

    @Test
    fun dumbbell30kg_roundsToTheTwoKiloStepWithoutDuplicates() {
        val sets = plan(30.0, isBarbell = false, barWeightKg = 0.0, incrementKg = 2.0)
        assertEquals(listOf(14.0 to 8, 22.0 to 5, 26.0 to 3), sets.shape())
        assertEquals(sets.map { it.weightKg }.distinct(), sets.map { it.weightKg })
        assertTrue(sets.all { it.weightKg < 30.0 })
    }

    @Test
    fun dumbbell10kg_deduplicatesWeightsAfterRounding() {
        assertEquals(listOf(4.0 to 8, 8.0 to 5), plan(10.0, isBarbell = false, barWeightKg = 0.0, incrementKg = 2.0).shape())
    }

    @Test
    fun compoundBarbell60kg_hasNoDuplicatesAscendingAndAtMostThree() {
        val sets = plan(60.0)
        assertEquals(3, sets.size)
        assertEquals(sets.map { it.weightKg }.distinct(), sets.map { it.weightKg })
        assertEquals(sets.map { it.weightKg }.sorted(), sets.map { it.weightKg })
        assertTrue(sets.all { it.weightKg < 60.0 })
    }

    @Test
    fun lightDumbbell_neverProducesZeroWeight() {
        val sets = plan(5.0, isBarbell = false, barWeightKg = 0.0, incrementKg = 2.0)
        assertTrue(sets.isNotEmpty())
        assertTrue(sets.all { it.weightKg > 0.0 })
        assertEquals(listOf(2.0 to 8, 4.0 to 5), sets.shape())
    }

    @Test
    fun nonPositiveOrInvalidWorkingWeight_returnsEmpty() {
        assertTrue(plan(0.0).isEmpty())
        assertTrue(plan(-50.0).isEmpty())
        assertTrue(plan(Double.NaN).isEmpty())
        assertTrue(plan(Double.POSITIVE_INFINITY).isEmpty())
    }

    @Test
    fun invalidIncrement_fallsBackToDefaultAndStillFilters() {
        val sets = WarmupPlanner.plan(100.0, isCompound = true, isBarbell = false, barWeightKg = 0.0, incrementKg = 0.0)
        assertEquals(listOf(45.0 to 8, 70.0 to 5, 85.0 to 3), sets.shape())
    }

    @Test
    fun isolation_firstCompoundOfGroupGetsOnlyOneSet() {
        assertEquals(1, plan(40.0, isCompound = false, isBarbell = false, barWeightKg = 0.0, incrementKg = 2.5).size)
    }
}
