package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyVolumeAdvisorTest {

    private fun volume(muscle: String, direct: Double, fractional: Double = 0.0) =
        MuscleWeeklyVolume(muscle, direct, fractional)

    private fun signals(
        failures: Int = 0,
        withoutProgress: Int = 0,
        repsDropping: Boolean = false,
        rirLow: Boolean = false,
        jointPain: Boolean = false
    ) = DeloadSignals(failures, withoutProgress, repsDropping, rirLow, jointPain)

    private fun adviceFor(muscle: String = "Pecho", direct: Double, fractional: Double = 0.0) =
        WeeklyVolumeAdvisor.advise(listOf(volume(muscle, direct, fractional))).single()

    @Test
    fun eightDirectSets_isOk() {
        assertEquals(VolumeStatus.OK, adviceFor(direct = 8.0).status)
    }

    @Test
    fun fourDirectSets_isLow() {
        assertEquals(VolumeStatus.LOW, adviceFor(direct = 4.0).status)
    }

    @Test
    fun twentyTwoDirectSets_isHigh() {
        assertEquals(VolumeStatus.HIGH, adviceFor(direct = 22.0).status)
    }

    @Test
    fun directBandBoundaries_sixAndTwentyAreOk_twentyOneIsHigh() {
        assertEquals(VolumeStatus.OK, adviceFor("Bíceps", 6.0).status)
        assertEquals(VolumeStatus.OK, adviceFor("Bíceps", 20.0).status)
        assertEquals(VolumeStatus.HIGH, adviceFor("Bíceps", 21.0).status)
    }

    @Test
    fun twelveDirectPlusThirtyFractional_isHighByFractionalWithDifferentMessage() {
        val directHigh = adviceFor("Pecho", 22.0)
        val fractionalHigh = adviceFor("Pecho", 12.0, 30.0)
        assertEquals(VolumeStatus.HIGH, fractionalHigh.status)
        assertEquals(27.0, fractionalHigh.effectiveSets, 0.001)
        assertNotEquals(directHigh.message, fractionalHigh.message)
        assertTrue(fractionalHigh.message.contains("fraccional"))
    }

    @Test
    fun twentyFourFractionalSets_doesNotAlert() {
        val advice = adviceFor("Hombro", 12.0, 24.0)
        assertEquals(VolumeStatus.OK, advice.status)
    }

    @Test
    fun effectiveSets_weightsFractionalSetsAtHalf() {
        assertEquals(17.0, volume("Espalda", 12.0, 10.0).effectiveSets, 0.001)
    }

    @Test
    fun shouldDeload_isTrueWithTwoCriteria() {
        assertTrue(WeeklyVolumeAdvisor.shouldDeload(signals(failures = 2, withoutProgress = 3)))
    }

    @Test
    fun shouldDeload_isFalseWithOneCriterion() {
        assertFalse(WeeklyVolumeAdvisor.shouldDeload(signals(failures = 5)))
        assertFalse(WeeklyVolumeAdvisor.shouldDeload(signals(withoutProgress = 4)))
        assertFalse(WeeklyVolumeAdvisor.shouldDeload(signals(jointPain = true)))
        assertFalse(WeeklyVolumeAdvisor.shouldDeload(signals(repsDropping = true)))
    }

    @Test
    fun shouldDeload_isFalseWithNoCriteria() {
        assertFalse(WeeklyVolumeAdvisor.shouldDeload(signals()))
    }

    @Test
    fun shouldDeload_isTrueWithAllFourCriteria() {
        val all = signals(failures = 2, withoutProgress = 3, repsDropping = true, rirLow = true, jointPain = true)
        assertEquals(4, WeeklyVolumeAdvisor.deloadCriteriaCount(all))
        assertTrue(WeeklyVolumeAdvisor.shouldDeload(all))
    }

    @Test
    fun deloadCriteriaCount_countsRepsDroppingOnlyWithLowRir() {
        assertEquals(0, WeeklyVolumeAdvisor.deloadCriteriaCount(signals(repsDropping = true)))
        assertEquals(1, WeeklyVolumeAdvisor.deloadCriteriaCount(signals(repsDropping = true, rirLow = true)))
        assertEquals(1, WeeklyVolumeAdvisor.deloadCriteriaCount(signals(failures = 2)))
        assertEquals(0, WeeklyVolumeAdvisor.deloadCriteriaCount(signals(failures = 1)))
    }

    @Test
    fun advise_emptyList_returnsEmpty() {
        assertTrue(WeeklyVolumeAdvisor.advise(emptyList()).isEmpty())
    }

    @Test
    fun advise_messagesContainMuscleAndKeepInputOrder() {
        val advices = WeeklyVolumeAdvisor.advise(
            listOf(volume("Pecho", 4.0), volume("Espalda", 8.0), volume("Cuádriceps", 22.0))
        )
        assertEquals(listOf("Pecho", "Espalda", "Cuádriceps"), advices.map { it.muscle })
        assertTrue(advices.all { it.message.contains(it.muscle) })
        assertEquals(listOf(VolumeStatus.LOW, VolumeStatus.OK, VolumeStatus.HIGH), advices.map { it.status })
    }
}
