package com.gymapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionEngineTest {

    private fun set(weightKg: Double, reps: Int, rir: Int? = null) = SetPerformance(weightKg, reps, rir)

    private fun input(
        sets: List<SetPerformance>,
        target: ProgressionTarget?,
        isCompound: Boolean = true,
        equipment: EquipmentKind = EquipmentKind.BARBELL,
        barWeightKg: Double = 20.0,
        incrementKg: Double = 2.5,
        falloPisoPrevSession: Boolean = false
    ) = ProgressionInput(
        lastWorkingSets = sets,
        previousTarget = target,
        isCompound = isCompound,
        equipment = equipment,
        barWeightKg = barWeightKg,
        incrementKg = incrementKg,
        falloPisoPrevSession = falloPisoPrevSession
    )

    @Test
    fun advance_metTargetWithoutTopAddsOneRepAtSameWeight() {
        val target = ProgressionTarget(weightKg = 60.0, repsMin = 8, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(60.0, 8, 2), set(60.0, 8, 2), set(60.0, 8, 2)), target)
        )!!
        assertEquals(ProgressionTarget(60.0, 9, 12, 2), next)
    }

    @Test
    fun advance_atTopOfRangeAddsWeightAndKeepsFloor() {
        val target = ProgressionTarget(weightKg = 60.0, repsMin = 6, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(60.0, 12, 2), set(60.0, 12, 2), set(60.0, 12, 2)), target)
        )!!
        assertEquals(ProgressionTarget(62.5, 6, 12, 2), next)
    }

    @Test
    fun advance_missedTargetKeepsSamePrescription() {
        val target = ProgressionTarget(weightKg = 40.0, repsMin = 10, repsMax = 15, rirTarget = 1)
        val next = ProgressionEngine.advance(
            input(
                listOf(set(40.0, 10, 1), set(40.0, 10, 1), set(40.0, 9, 1)),
                target,
                isCompound = false,
                equipment = EquipmentKind.DUMBBELL,
                barWeightKg = 0.0,
                incrementKg = 2.0
            )
        )!!
        assertEquals(target, next)
    }

    @Test
    fun advance_floorFailureSecondSessionDropsFivePercent() {
        val target = ProgressionTarget(weightKg = 100.0, repsMin = 8, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(
                listOf(set(100.0, 8, 2), set(100.0, 8, 2), set(100.0, 7, 2)),
                target,
                falloPisoPrevSession = true
            )
        )!!
        assertEquals(ProgressionTarget(95.0, 8, 12, 2), next)
    }

    @Test
    fun advance_floorFailureFirstSessionKeepsPrescription() {
        val target = ProgressionTarget(weightKg = 100.0, repsMin = 8, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(
                listOf(set(100.0, 8, 2), set(100.0, 8, 2), set(100.0, 7, 2)),
                target,
                falloPisoPrevSession = false
            )
        )!!
        assertEquals(target, next)
    }

    @Test
    fun advance_highDeclaredRirDoesNotEnableProgression() {
        val target = ProgressionTarget(weightKg = 60.0, repsMin = 8, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(60.0, 8, 2), set(60.0, 8, 2), set(60.0, 8, 5)), target)
        )!!
        assertEquals(target, next)
    }

    @Test
    fun advance_fourPlusChipRaisesWeight() {
        val target = ProgressionTarget(weightKg = 60.0, repsMin = 6, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(60.0, 8, 4), set(60.0, 8, 4), set(60.0, 8, 4)), target)
        )!!
        assertEquals(ProgressionTarget(62.5, 6, 12, 2), next)
    }

    @Test
    fun advance_noDeclaredRirFallsBackToRepsAchieved() {
        val target = ProgressionTarget(weightKg = 60.0, repsMin = 8, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(60.0, 8, null), set(60.0, 8, null), set(60.0, 8, null)), target)
        )!!
        assertEquals(ProgressionTarget(60.0, 9, 12, 2), next)
    }

    @Test
    fun advance_bigIncrementUsesRepBridge() {
        val target = ProgressionTarget(weightKg = 20.0, repsMin = 6, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(20.0, 12, 2), set(20.0, 12, 2), set(20.0, 12, 2)), target)
        )!!
        assertEquals(ProgressionTarget(20.0, 7, 12, 2), next)
    }

    @Test
    fun advance_repBridgeNeverExceedsRepsMaxPlusOne() {
        val target = ProgressionTarget(weightKg = 20.0, repsMin = 12, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(20.0, 12, 2), set(20.0, 12, 2), set(20.0, 12, 2)), target)
        )!!
        assertEquals(ProgressionTarget(20.0, 13, 12, 2), next)
    }

    @Test
    fun advance_repsProgressCapsAtRepsMax() {
        val target = ProgressionTarget(weightKg = 60.0, repsMin = 11, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.advance(
            input(listOf(set(60.0, 11, 2), set(60.0, 11, 2), set(60.0, 11, 2)), target)
        )!!
        assertEquals(ProgressionTarget(60.0, 12, 12, 2), next)
    }

    @Test
    fun advance_dumbbellTopOfRangeAddsTwoKg() {
        val target = ProgressionTarget(weightKg = 40.0, repsMin = 10, repsMax = 15, rirTarget = 1)
        val next = ProgressionEngine.advance(
            input(
                listOf(set(40.0, 15, 1), set(40.0, 15, 1), set(40.0, 15, 1)),
                target,
                isCompound = false,
                equipment = EquipmentKind.DUMBBELL,
                barWeightKg = 0.0,
                incrementKg = 2.0
            )
        )!!
        assertEquals(ProgressionTarget(42.0, 10, 15, 1), next)
    }

    @Test
    fun advance_withoutAnySignalReturnsNull() {
        val signal = input(emptyList(), null)
        assertNull(ProgressionEngine.advance(signal))
        assertNull(ProgressionEngine.suggestion(signal))
    }

    @Test
    fun suggestion_initialTargetFromHeaviestSet() {
        val next = ProgressionEngine.suggestion(
            input(
                listOf(set(60.0, 8, 2), set(62.5, 8, 2), set(62.5, 7, 2)),
                null
            )
        )!!
        assertEquals(ProgressionTarget(62.5, 7, 12, 2), next)
    }

    @Test
    fun suggestion_returnsStoredPrescriptionAsIs() {
        val target = ProgressionTarget(weightKg = 60.0, repsMin = 8, repsMax = 12, rirTarget = 2)
        val next = ProgressionEngine.suggestion(input(emptyList(), target))!!
        assertEquals(target, next)
    }

    @Test
    fun inSessionTarget_planned40x10ButPerformed50x11AnchorsToRealSet() {
        val planned = ProgressionTarget(weightKg = 40.0, repsMin = 10, repsMax = 15, rirTarget = 1)
        val target = ProgressionEngine.inSessionTarget(
            planned,
            listOf(set(45.0, 10, 1), set(50.0, 11, 0))
        )
        assertEquals(ProgressionTarget(50.0, 11, 15, 0), target)
    }

    @Test
    fun inSessionTarget_planned50x11ButPerformed40x8AnchorsToRealSet() {
        val planned = ProgressionTarget(weightKg = 50.0, repsMin = 11, repsMax = 15, rirTarget = 1)
        val target = ProgressionEngine.inSessionTarget(
            planned,
            listOf(set(50.0, 11, 1), set(40.0, 8, 2))
        )
        assertEquals(ProgressionTarget(40.0, 8, 15, 2), target)
    }

    @Test
    fun inSessionTarget_withoutPerformedSetsKeepsPlan() {
        val planned = ProgressionTarget(weightKg = 50.0, repsMin = 11, repsMax = 15, rirTarget = 1)
        assertEquals(planned, ProgressionEngine.inSessionTarget(planned, emptyList()))
    }

    @Test
    fun inSessionTarget_setsMatchingPlanKeepPlan() {
        val planned = ProgressionTarget(weightKg = 40.0, repsMin = 10, repsMax = 15, rirTarget = 1)
        val target = ProgressionEngine.inSessionTarget(
            planned,
            listOf(set(40.0, 10, 1), set(40.0, 12, 1))
        )
        assertEquals(planned, target)
    }

    @Test
    fun inSessionTarget_neverExceedsPerformedRepsOrWeight() {
        val planned = ProgressionTarget(weightKg = 60.0, repsMin = 10, repsMax = 12, rirTarget = 2)
        val target = ProgressionEngine.inSessionTarget(planned, listOf(set(55.0, 9, null)))
        assertEquals(55.0, target.weightKg, 0.001)
        assertEquals(9, target.repsMin)
        assertEquals(12, target.repsMax)
        assertEquals(2, target.rirTarget)
    }

    @Test
    fun roundWeight_barbellSnapsToBarAndIncrement() {
        assertEquals(62.5, ProgressionEngine.roundWeight(61.3, EquipmentKind.BARBELL, 2.5, 20.0), 0.001)
        assertEquals(20.0, ProgressionEngine.roundWeight(0.0, EquipmentKind.BARBELL, 2.5, 20.0), 0.001)
        assertEquals(5.0, ProgressionEngine.roundWeight(5.0, EquipmentKind.BARBELL, 2.5, 20.0), 0.001)
    }

    @Test
    fun advance_compoundLightLowRepsRecommendsLowerWeightAndHigherReps() {
        val signal = input(
            sets = listOf(set(5.0, 6, 1), set(5.0, 6, 1), set(5.0, 6, 1)),
            target = ProgressionTarget(5.0, 6, 12, 2),
            isCompound = true,
            equipment = EquipmentKind.BARBELL,
            barWeightKg = 20.0,
            incrementKg = 2.5
        )
        val next = ProgressionEngine.advance(signal)!!
        assertEquals(ProgressionTarget(2.5, 8, 12, 2), next)
    }

    @Test
    fun roundWeight_dumbbellsUseIncrementStep() {
        assertEquals(10.0, ProgressionEngine.roundWeight(10.0, EquipmentKind.DUMBBELL, 2.0, 0.0), 0.001)
        assertEquals(12.0, ProgressionEngine.roundWeight(11.0, EquipmentKind.DUMBBELL, 2.0, 0.0), 0.001)
        assertEquals(22.0, ProgressionEngine.roundWeight(21.0, EquipmentKind.DUMBBELL, 2.0, 0.0), 0.001)
    }

    @Test
    fun defaultTarget_usesRangeAndDefaultRir() {
        assertEquals(
            ProgressionTarget(0.0, ProgressionEngine.COMPOUND_REPS_MIN, ProgressionEngine.COMPOUND_REPS_MAX, 2),
            ProgressionEngine.defaultTarget(isCompound = true, rirTarget = null)
        )
        assertEquals(
            ProgressionTarget(0.0, ProgressionEngine.ISOLATION_REPS_MIN, ProgressionEngine.ISOLATION_REPS_MAX, 3),
            ProgressionEngine.defaultTarget(isCompound = false, rirTarget = 3)
        )
    }

    @Test
    fun inSessionTarget_failed90x4DropsWeightForTypicalRepsInsteadOfRepeatingFailure() {
        val planned = ProgressionTarget(weightKg = 80.0, repsMin = 8, repsMax = 12, rirTarget = 1)
        val history = listOf(set(80.0, 8, 1), set(80.0, 8, 1), set(80.0, 8, 1))
        val target = ProgressionEngine.inSessionTarget(
            planned = planned,
            performedSets = listOf(set(90.0, 4, 0)),
            historicalWorkingSets = history,
            isCompound = true,
            equipment = EquipmentKind.BARBELL,
            incrementKg = 2.5,
            barWeightKg = 20.0
        )
        assertTrue("Debe bajar peso tras fallar 90x4, dio ${target.weightKg}", target.weightKg < 90.0)
        assertEquals(75.0, target.weightKg, 0.001)
        assertEquals(8, target.repsMin)
    }

    @Test
    fun inSessionTarget_belowFloorWithoutRirDropsWeight() {
        val planned = ProgressionTarget(weightKg = 80.0, repsMin = 8, repsMax = 12, rirTarget = 2)
        val target = ProgressionEngine.inSessionTarget(
            planned = planned,
            performedSets = listOf(set(90.0, 4, null)),
            historicalWorkingSets = emptyList(),
            isCompound = true,
            equipment = EquipmentKind.BARBELL,
            incrementKg = 2.5,
            barWeightKg = 20.0
        )
        assertTrue(target.weightKg < 90.0)
        assertEquals(8, target.repsMin)
    }

    @Test
    fun inSessionTarget_intraSessionDropAtFailureAccountsForFatigueAndConsecutiveFailuresDropMore() {
        val planned = ProgressionTarget(weightKg = 80.0, repsMin = 10, repsMax = 12, rirTarget = 1)
        val firstDrop = ProgressionEngine.inSessionTarget(
            planned = planned,
            performedSets = listOf(set(80.0, 10, 1), set(80.0, 6, 0)),
            historicalWorkingSets = listOf(set(80.0, 10, 1), set(80.0, 10, 1)),
            isCompound = true,
            equipment = EquipmentKind.BARBELL,
            incrementKg = 2.5,
            barWeightKg = 20.0
        )
        assertTrue(firstDrop.weightKg < 80.0)
        assertEquals(10, firstDrop.repsMin)

        val secondDrop = ProgressionEngine.inSessionTarget(
            planned = planned,
            performedSets = listOf(set(80.0, 10, 1), set(80.0, 6, 0), set(firstDrop.weightKg, 5, 0)),
            historicalWorkingSets = listOf(set(80.0, 10, 1), set(80.0, 10, 1)),
            isCompound = true,
            equipment = EquipmentKind.BARBELL,
            incrementKg = 2.5,
            barWeightKg = 20.0
        )
        assertTrue(
            "Otro fallo consecutivo debe seguir bajando (${secondDrop.weightKg} < ${firstDrop.weightKg})",
            secondDrop.weightKg < firstDrop.weightKg
        )
    }

    @Test
    fun suggestion_initialFromFailedBelowFloorAdjustsWeightDown() {
        val next = ProgressionEngine.suggestion(
            input(
                sets = listOf(set(90.0, 4, 0)),
                target = null,
                isCompound = true,
                equipment = EquipmentKind.BARBELL,
                barWeightKg = 20.0,
                incrementKg = 2.5
            )
        )!!
        assertTrue(next.weightKg < 90.0)
        assertEquals(ProgressionEngine.COMPOUND_REPS_MIN, next.repsMin)
    }
}
