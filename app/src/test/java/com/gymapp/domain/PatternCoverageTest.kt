package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternCoverageTest {

    private fun ex(
        id: Long,
        slot: String,
        muscles: Set<String> = setOf("BACK"),
        plane: String = "SAGITAL",
        length: String = "MEDIA",
        unilateral: Boolean = false,
        compound: Boolean = true
    ) = ExercisePattern(id, "Ejercicio $id", slot, plane, length, unilateral, muscles, compound)

    private fun List<CoverageAlert>.of(type: CoverageAlertType) = filter { it.type == type }

    @Test
    fun threeBackInSameBucket_marksRedundant() {
        val alerts = PatternCoverage.analyze(List(3) { ex(it + 1L, "PULL_H") })

        val redundant = alerts.of(CoverageAlertType.REDUNDANT).single()
        assertEquals("BACK", redundant.muscle)
        assertEquals("PULL_H", redundant.slot)
        assertEquals(listOf(1L, 2L, 3L), redundant.exerciseIds)
        assertTrue(redundant.missingSlots.isEmpty())
        assertTrue(redundant.message.isNotBlank())
    }

    @Test
    fun compoundsPlusIsolationWithCoveredSlots_noMissingAlert() {
        val alerts = PatternCoverage.analyze(
            listOf(
                ex(1, "PUSH_H", setOf("CHEST")),
                ex(2, "PUSH_H", setOf("CHEST")),
                ex(3, "PUSH_H", setOf("CHEST"), compound = false),
                ex(4, "PUSH_H_INC", setOf("CHEST"))
            )
        )

        assertEquals(1, alerts.of(CoverageAlertType.REDUNDANT).size)
        assertTrue(alerts.of(CoverageAlertType.MISSING_SLOT).isEmpty())
    }

    @Test
    fun fiveBackInSameBucket_redundantAndMissingSlot() {
        val alerts = PatternCoverage.analyze(List(5) { ex(it + 1L, "PULL_H") })

        assertEquals(1, alerts.of(CoverageAlertType.REDUNDANT).size)
        val missing = alerts.of(CoverageAlertType.MISSING_SLOT).single()
        assertEquals("BACK", missing.muscle)
        assertEquals("PULL_H", missing.slot)
        assertTrue(missing.missingSlots.contains("PULL_V"))
        assertTrue(missing.missingSlots.contains("SH_EXT"))
        assertEquals(5, missing.exerciseIds.size)
        assertTrue(missing.message.isNotBlank())
    }

    @Test
    fun verticalAndHorizontalPull_noAlerts() {
        val alerts = PatternCoverage.analyze(listOf(ex(1, "PULL_V"), ex(2, "PULL_H")))

        assertTrue(alerts.isEmpty())
    }

    @Test
    fun unilateralAndBilateral_areNotRedundant() {
        val alerts = PatternCoverage.analyze(
            listOf(
                ex(1, "PULL_V"),
                ex(2, "PULL_V"),
                ex(3, "PULL_V", unilateral = true),
                ex(4, "PULL_V", unilateral = true)
            )
        )

        assertTrue(alerts.isEmpty())
    }

    @Test
    fun differentLengthSplitsTheBucket() {
        val alerts = PatternCoverage.analyze(
            listOf(
                ex(1, "PULL_H", length = "MEDIA"),
                ex(2, "PULL_H", length = "MEDIA"),
                ex(3, "PULL_H", length = "LARGA")
            )
        )

        assertTrue(alerts.isEmpty())
    }

    @Test
    fun twoIdenticalCurls_noAlertsToAvoidNoise() {
        val alerts = PatternCoverage.analyze(
            listOf(
                ex(1, "ELBOW_FLEX_SUP", setOf("BICEPS")),
                ex(2, "ELBOW_FLEX_SUP", setOf("BICEPS"))
            )
        )

        assertTrue(alerts.isEmpty())
    }

    @Test
    fun threeIdenticalCurls_marksRedundant() {
        val alerts = PatternCoverage.analyze(List(3) { ex(it + 1L, "ELBOW_FLEX_SUP", setOf("BICEPS")) })

        assertEquals(1, alerts.of(CoverageAlertType.REDUNDANT).size)
    }

    @Test
    fun shouldersRedundancy_suggestsMissingSlotsIncludingFacePull() {
        val alerts = PatternCoverage.analyze(List(3) { ex(it + 1L, "SH_ABD", setOf("SHOULDERS")) })

        val missing = alerts.of(CoverageAlertType.MISSING_SLOT).single()
        assertTrue(missing.missingSlots.contains("PUSH_V"))
        assertTrue(missing.missingSlots.contains("SH_HABD"))
        assertTrue("SH_ABD" !in missing.missingSlots)
        assertTrue(PatternCoverage.slotLabelEs("SH_HABD").contains("face pull", ignoreCase = true))
    }

    @Test
    fun calvesRedundancy_doesNotAskForSeatedVariant() {
        val alerts = PatternCoverage.analyze(List(3) { ex(it + 1L, "PLANTARFLEX", setOf("CALVES")) })

        assertEquals(1, alerts.of(CoverageAlertType.REDUNDANT).size)
        assertTrue(alerts.of(CoverageAlertType.MISSING_SLOT).isEmpty())
    }

    @Test
    fun singleChestExercise_noMissingAlertWithoutRedundancy() {
        val alerts = PatternCoverage.analyze(listOf(ex(1, "PUSH_H", setOf("CHEST"))))

        assertTrue(alerts.isEmpty())
    }

    @Test
    fun unknownSlotAndMuscleDoNotBreakAnalysis() {
        val alerts = PatternCoverage.analyze(List(3) { ex(it + 1L, "SLOT_RARO", setOf("FOREARMS")) })

        val redundant = alerts.of(CoverageAlertType.REDUNDANT).single()
        assertEquals("SLOT_RARO", redundant.slot)
        assertTrue(redundant.message.isNotBlank())
        assertTrue(alerts.of(CoverageAlertType.MISSING_SLOT).isEmpty())
        assertEquals("SLOT_RARO", PatternCoverage.slotLabelEs("SLOT_RARO"))
    }

    @Test
    fun emptyList_noAlerts() {
        assertTrue(PatternCoverage.analyze(emptyList()).isEmpty())
    }

    @Test
    fun allMessagesAreNotBlank() {
        val alerts = PatternCoverage.analyze(
            List(5) { ex(it + 1L, "PULL_H") } +
                List(3) { ex(it + 10L, "SH_ABD", setOf("SHOULDERS")) }
        )

        assertFalse(alerts.isEmpty())
        assertTrue(alerts.all { it.message.isNotBlank() })
    }

    @Test
    fun slotLabelsAreInSpanish() {
        assertEquals("Tirón vertical", PatternCoverage.slotLabelEs("PULL_V"))
        assertEquals("Empuje horizontal inclinado", PatternCoverage.slotLabelEs("PUSH_H_INC"))
        assertEquals("Extensión de hombro", PatternCoverage.slotLabelEs("SH_EXT"))
        assertEquals("DESCONOCIDO", PatternCoverage.slotLabelEs("DESCONOCIDO"))
    }
}
