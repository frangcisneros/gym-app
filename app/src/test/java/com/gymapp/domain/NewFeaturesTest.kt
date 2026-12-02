package com.gymapp.domain

import com.gymapp.data.RoutineEntity
import com.gymapp.data.RoutineGroupEntity
import com.gymapp.data.RoutineGroupSlotEntity
import com.gymapp.data.RoutineGroupWithSlots
import com.gymapp.data.SessionContextTag
import com.gymapp.data.UserPreferencesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NewFeaturesTest {

    @Test
    fun loadVariantConversionsRoundTrip() {
        assertEquals(25.0, WorkoutMath.toTotalKg(12.5, LoadVariant.DUMBBELL_PER_HAND, 20.0, 5.0), 1e-6)
        assertEquals(12.5, WorkoutMath.fromTotalKg(25.0, LoadVariant.DUMBBELL_PER_HAND, 20.0, 5.0), 1e-6)
        assertEquals(30.0, WorkoutMath.toTotalKg(6.0, LoadVariant.CABLE_PLATES, 20.0, 5.0), 1e-6)
        assertEquals(60.0, WorkoutMath.toTotalKg(20.0, LoadVariant.BARBELL_PER_SIDE, 20.0, 5.0), 1e-6)
        assertEquals(60.0, WorkoutMath.toTotalKg(40.0, LoadVariant.BARBELL_NO_BAR, 20.0, 5.0), 1e-6)
    }

    @Test
    fun outlierDetectionFlagsSharpSpikeOrDrop() {
        val flags = WorkoutMath.detectOutliers(listOf(50.0, 51.0, 50.5, 52.0, 20.0, 51.5))
        assertEquals(listOf(false, false, false, false, true, false), flags)
    }

    @Test
    fun smallMuscleLowRepsRecommendsLowerWeight() {
        val input = ProgressionInput(
            lastWorkingSets = listOf(SetPerformance(15.0, 9, 1)),
            previousTarget = ProgressionTarget(15.0, 10, 15, 1),
            isCompound = false,
            equipment = EquipmentKind.DUMBBELL,
            barWeightKg = 0.0,
            incrementKg = 2.0,
            isSmallMuscle = true,
            recommendSmallMuscleDropWeight = true
        )
        val dropped = ProgressionEngine.smallMuscleDropAdvice(input)
        assertNotNull(dropped)
        assertTrue(dropped!! < 15.0)
    }

    @Test
    fun freshInstallHasNoMissedSlotsBeforeToday() {
        val wednesday = LocalDate.of(2026, 12, 2)
        val group = RoutineGroupWithSlots(
            group = RoutineGroupEntity(id = 1L, name = "4d", targetDaysPerWeek = 4),
            slots = listOf(
                RoutineGroupSlotEntity(groupId = 1L, dayOfWeekIso = 1, routineId = 10L),
                RoutineGroupSlotEntity(groupId = 1L, dayOfWeekIso = 2, routineId = 11L),
                RoutineGroupSlotEntity(groupId = 1L, dayOfWeekIso = 4, routineId = 12L)
            )
        )
        val eval = AdaptiveScheduler.evaluateWeek(
            today = wednesday,
            openDaysMask = UserPreferencesEntity.DEFAULT_OPEN_DAYS_MASK,
            activeGroup = group,
            allGroups = listOf(group),
            completedWorkouts = emptyList(),
            overrides = emptyList(),
            trackingStartEpochDay = wednesday.toEpochDay()
        )
        assertTrue(eval.missedSlots.isEmpty())
    }

    @Test
    fun sessionContextTagParsesLegacyAndCanonical() {
        val tags = SessionContextTag.parseCsv("Dormí mal, Pre-entreno, PAIN_INJURY")
        assertTrue(SessionContextTag.POOR_SLEEP in tags)
        assertTrue(SessionContextTag.CAFFEINE in tags)
        assertTrue(SessionContextTag.PAIN_INJURY in tags)
        assertFalse(SessionContextTag.FASTED in tags)
    }
}
