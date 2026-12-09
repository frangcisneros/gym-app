package com.gymapp.domain

import com.gymapp.data.AppLanguage
import com.gymapp.data.DayOverrideEntity
import com.gymapp.data.OverrideType
import com.gymapp.data.RoutineGroupEntity
import com.gymapp.data.RoutineGroupSlotEntity
import com.gymapp.data.RoutineGroupWithSlots
import com.gymapp.data.UserPreferencesEntity
import com.gymapp.data.WorkoutEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AdaptiveSchedulerTest {

    // 2026-11-23 is Monday; 2026-11-29 is Sunday.
    private val mon = LocalDate.of(2026, 11, 23)
    private val tue = mon.plusDays(1)
    private val wed = mon.plusDays(2)
    private val thu = mon.plusDays(3)
    private val fri = mon.plusDays(4)
    private val sat = mon.plusDays(5)
    private val sun = mon.plusDays(6)

    private val pushId = 101L
    private val pullId = 102L
    private val legId = 103L
    private val fullBodyId = 104L

    private fun pplGroup(id: Long = 1L): RoutineGroupWithSlots = RoutineGroupWithSlots(
        group = RoutineGroupEntity(id = id, name = "PPL 3d", targetDaysPerWeek = 3),
        slots = listOf(
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 1, routineId = pushId),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 2, routineId = null),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 3, routineId = pullId),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 4, routineId = null),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 5, routineId = legId),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 6, routineId = null),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 7, routineId = null)
        )
    )

    private fun twoDayGroup(id: Long = 2L): RoutineGroupWithSlots = RoutineGroupWithSlots(
        group = RoutineGroupEntity(id = id, name = "Upper/Lower 2d", targetDaysPerWeek = 2),
        slots = listOf(
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 1, routineId = pushId),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 4, routineId = legId)
        )
    )

    private fun fourDayGroup(id: Long = 3L): RoutineGroupWithSlots = RoutineGroupWithSlots(
        group = RoutineGroupEntity(id = id, name = "Torso/Pierna 4d", targetDaysPerWeek = 4),
        slots = listOf(
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 1, routineId = pushId),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 2, routineId = pullId),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 4, routineId = legId),
            RoutineGroupSlotEntity(groupId = id, dayOfWeekIso = 5, routineId = fullBodyId)
        )
    )

    private fun completedOn(date: LocalDate, routineId: Long?): WorkoutEntity = WorkoutEntity(
        id = date.toEpochDay() * 10 + (routineId ?: 0L),
        routineId = routineId,
        title = "W",
        finishedAt = 1_700_000_000_000L,
        logicalEpochDay = date.toEpochDay()
    )

    @Test
    fun evaluateWeek_noActiveGroupReturnsNoActiveGroupAndAvailableOpenDates() {
        val ppl = pplGroup()
        val twoDay = twoDayGroup()
        val eval = AdaptiveScheduler.evaluateWeek(
            today = fri,
            openDaysMask = 0b0111111, // Mon-Sat
            activeGroup = null,
            allGroups = listOf(ppl, twoDay),
            completedWorkouts = emptyList(),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.NO_ACTIVE_GROUP, eval.status)
        assertNull(eval.suggestedRoutineId)
        assertEquals(listOf(fri, sat), eval.availableOpenDates)
        assertEquals(twoDay.group.id, eval.suggestedFallbackGroupId)
    }

    @Test
    fun evaluateWeek_onTrackTodayPendingAndCompleted() {
        val ppl = pplGroup()
        val pendingEval = AdaptiveScheduler.evaluateWeek(
            today = mon,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = emptyList(),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.ON_TRACK, pendingEval.status)
        assertEquals(pushId, pendingEval.suggestedRoutineId)
        assertFalse(pendingEval.isTodayCompleted)
        assertEquals(3, pendingEval.pendingSessionsCount)
        assertEquals(6, pendingEval.remainingOpenDaysCount)
        assertTrue(pendingEval.missedSlots.isEmpty())

        val doneEval = AdaptiveScheduler.evaluateWeek(
            today = mon,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId)),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.ON_TRACK, doneEval.status)
        assertTrue(doneEval.isTodayCompleted)
        assertNull(doneEval.suggestedRoutineId)
        assertEquals(2, doneEval.pendingSessionsCount)
        assertEquals(5, doneEval.remainingOpenDaysCount)
    }

    @Test
    fun evaluateWeek_restDayAndGymClosedByMaskOrOverride() {
        val ppl = pplGroup()
        val restEval = AdaptiveScheduler.evaluateWeek(
            today = tue,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId)),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.REST_DAY, restEval.status)
        assertNull(restEval.suggestedRoutineId)

        val sundayClosed = AdaptiveScheduler.evaluateWeek(
            today = sun,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(
                completedOn(mon, pushId),
                completedOn(wed, pullId),
                completedOn(fri, legId)
            ),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.GYM_CLOSED_TODAY, sundayClosed.status)
        assertFalse(sundayClosed.isGymOpenToday)
        assertNull(sundayClosed.suggestedRoutineId)

        val wedClosedOverride = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId)),
            overrides = listOf(DayOverrideEntity(wed.toEpochDay(), OverrideType.GYM_CLOSED))
        )
        assertEquals(ScheduleStatus.GYM_CLOSED_TODAY, wedClosedOverride.status)
        assertFalse(wedClosedOverride.isGymOpenToday)
        // Thu, Fri, Sat open (3) for Pull + Leg (2) -> still recoverable on remaining days
        assertEquals(3, wedClosedOverride.remainingOpenDaysCount)
        assertEquals(0, wedClosedOverride.deficitSessionsCount)
    }

    @Test
    fun evaluateWeek_recoverableWithoutRestSuggestsMissedRoutineOnRestDay() {
        val ppl = pplGroup()
        val eval = AdaptiveScheduler.evaluateWeek(
            today = tue,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = emptyList(), // missed Monday Push
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.RECOVERABLE_WITHOUT_REST, eval.status)
        assertEquals(1, eval.missedSlots.size)
        assertEquals(pushId, eval.missedSlots.first().routineId)
        assertEquals(pushId, eval.suggestedRoutineId)
        assertEquals(3, eval.pendingSessionsCount)
        assertEquals(5, eval.remainingOpenDaysCount)
        assertEquals(0, eval.deficitSessionsCount)
        assertTrue(eval.summary(AppLanguage.ES).contains("Recuperable sin descanso"))
    }

    @Test
    fun evaluateWeek_impossibleNoOpenDaysComputesDeficitAndSelectsFittingFallbackGroup() {
        val ppl = pplGroup(id = 1L)
        val twoDay = twoDayGroup(id = 2L)
        val fourDay = fourDayGroup(id = 3L)
        // Only Fri & Sat open (bits 4 & 5 = 0b0110000), today = Fri, Mon & Wed missed -> 3 pending, 2 open days!
        val maskFriSat = (1 shl 4) or (1 shl 5)
        val eval = AdaptiveScheduler.evaluateWeek(
            today = fri,
            openDaysMask = maskFriSat,
            activeGroup = ppl,
            allGroups = listOf(ppl, twoDay, fourDay),
            completedWorkouts = emptyList(),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS, eval.status)
        assertEquals(3, eval.pendingSessionsCount)
        assertEquals(2, eval.remainingOpenDaysCount)
        assertEquals(1, eval.deficitSessionsCount)
        assertEquals(twoDay.group.id, eval.suggestedFallbackGroupId)
        assertTrue(eval.summary(AppLanguage.EN).contains("deficit: 1"))
    }

    @Test
    fun evaluateWeek_overridesSpecialOpenManualRestSkippedAndForcedRoutine() {
        val ppl = pplGroup()
        val maskMonWedFri = (1 shl 0) or (1 shl 2) or (1 shl 4)

        // Mon Push missed; today = Wed; Fri open; Sun GYM_OPEN_SPECIAL -> 3 pending, 3 open (Wed, Fri, Sun) -> RECOVERABLE
        val specialOpenEval = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = maskMonWedFri,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = emptyList(),
            overrides = listOf(DayOverrideEntity(sun.toEpochDay(), OverrideType.GYM_OPEN_SPECIAL))
        )
        assertEquals(ScheduleStatus.RECOVERABLE_WITHOUT_REST, specialOpenEval.status)
        assertEquals(3, specialOpenEval.remainingOpenDaysCount)

        // SKIPPED_MISSED on Mon waives missed Push -> Wed is ON_TRACK with Pull suggested
        val skippedEval = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = emptyList(),
            overrides = listOf(DayOverrideEntity(mon.toEpochDay(), OverrideType.SKIPPED_MISSED))
        )
        assertEquals(ScheduleStatus.ON_TRACK, skippedEval.status)
        assertTrue(skippedEval.missedSlots.isEmpty())
        assertEquals(pullId, skippedEval.suggestedRoutineId)

        // REST_MANUAL on Wed when Fri/Sat still cover remaining 2 sessions -> REST_DAY, 2 pending
        val manualRestEval = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId)),
            overrides = listOf(DayOverrideEntity(wed.toEpochDay(), OverrideType.REST_MANUAL))
        )
        assertEquals(ScheduleStatus.REST_DAY, manualRestEval.status)
        assertNull(manualRestEval.suggestedRoutineId)
        assertEquals(2, manualRestEval.pendingSessionsCount)

        // FORCED_ROUTINE on closed Sunday when Fri Leg was missed -> opens Sun & suggests Leg without inflating deficit
        val forcedSunEval = AdaptiveScheduler.evaluateWeek(
            today = sun,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId), completedOn(wed, pullId)),
            overrides = listOf(DayOverrideEntity(sun.toEpochDay(), OverrideType.FORCED_ROUTINE, routineId = legId))
        )
        assertEquals(ScheduleStatus.RECOVERABLE_WITHOUT_REST, forcedSunEval.status)
        assertEquals(legId, forcedSunEval.suggestedRoutineId)
        assertEquals(1, forcedSunEval.remainingOpenDaysCount)
        assertEquals(0, forcedSunEval.deficitSessionsCount)
    }

    @Test
    fun evaluateWeek_makeupWorkoutClearsMissedSlotOneToOneAndIgnoresUnfinishedAndOutOfWeek() {
        val ppl = pplGroup()
        // Missed Mon Push, made it up on Tue rest day; out-of-week & unfinished workouts must be ignored
        val unfinishedPull = WorkoutEntity(
            id = 500L,
            routineId = pullId,
            title = "In progress",
            finishedAt = null,
            logicalEpochDay = wed.toEpochDay()
        )
        val prevWeekLeg = completedOn(mon.minusDays(1), legId)
        val nextWeekPush = completedOn(sun.plusDays(1), pushId)

        val wedEval = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(
                completedOn(tue, pushId),
                unfinishedPull,
                prevWeekLeg,
                nextWeekPush
            ),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.ON_TRACK, wedEval.status)
        assertTrue(wedEval.missedSlots.isEmpty())
        assertEquals(pullId, wedEval.suggestedRoutineId)
        assertEquals(1, wedEval.completedWorkoutsThisWeekCount)

        // Repeated routine (Full Body 3x/wk): 1 workout on Mon satisfies only Mon, NOT Wed or Fri
        val fullBodyGroup = RoutineGroupWithSlots(
            group = RoutineGroupEntity(id = 9L, name = "Full Body 3d", targetDaysPerWeek = 3),
            slots = listOf(
                RoutineGroupSlotEntity(groupId = 9L, dayOfWeekIso = 1, routineId = fullBodyId),
                RoutineGroupSlotEntity(groupId = 9L, dayOfWeekIso = 3, routineId = fullBodyId),
                RoutineGroupSlotEntity(groupId = 9L, dayOfWeekIso = 5, routineId = fullBodyId)
            )
        )
        val thuEval = AdaptiveScheduler.evaluateWeek(
            today = thu,
            openDaysMask = 0b0111111,
            activeGroup = fullBodyGroup,
            allGroups = listOf(fullBodyGroup),
            completedWorkouts = listOf(completedOn(mon, fullBodyId)),
            overrides = emptyList()
        )
        assertEquals(ScheduleStatus.RECOVERABLE_WITHOUT_REST, thuEval.status)
        assertEquals(1, thuEval.missedSlots.size)
        assertEquals(wed, thuEval.missedSlots.first().date)
        assertEquals(2, thuEval.pendingSessionsCount)
    }

    @Test
    fun evaluateWeek_plannedSlotsBeforeTrackingStartAreNotCountedOrMissed() {
        // Fresh install: onboarding on Wednesday, 4-day group (Mon/Tue/Thu/Fri). Mon & Tue were never expected.
        val fourDay = fourDayGroup()
        val eval = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = 0b0111111,
            activeGroup = fourDay,
            allGroups = listOf(fourDay),
            completedWorkouts = emptyList(),
            overrides = emptyList(),
            trackingStartEpochDay = wed.toEpochDay()
        )
        assertTrue(eval.missedSlots.isEmpty())
        assertEquals(2, eval.plannedSessionsThisWeekCount)
        assertEquals(2, eval.pendingSessionsCount)
        assertEquals(0, eval.deficitSessionsCount)
        assertEquals(0, eval.completedWorkoutsThisWeekCount)
        assertFalse(eval.status == ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS)
        assertFalse(eval.summaryEs.contains("faltan"))
        assertFalse(eval.summaryEs.contains("déficit"))
        assertFalse(eval.summaryEs.contains("deficit"))
        assertFalse(eval.summaryEs.contains("Imposible"))
        assertFalse(eval.summaryEn.contains("deficit"))
        assertFalse(eval.summaryEn.contains("Impossible"))
    }

    @Test
    fun evaluateWeek_workoutCompletedBeforeTrackingStartDoesNotSatisfyLaterSlot() {
        // Monday Full Body finished before tracking started on Wednesday: it must not be counted as make-up.
        val fullBodyGroup = RoutineGroupWithSlots(
            group = RoutineGroupEntity(id = 9L, name = "Full Body 3d", targetDaysPerWeek = 3),
            slots = listOf(
                RoutineGroupSlotEntity(groupId = 9L, dayOfWeekIso = 1, routineId = fullBodyId),
                RoutineGroupSlotEntity(groupId = 9L, dayOfWeekIso = 3, routineId = fullBodyId),
                RoutineGroupSlotEntity(groupId = 9L, dayOfWeekIso = 5, routineId = fullBodyId)
            )
        )
        val eval = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = 0b0111111,
            activeGroup = fullBodyGroup,
            allGroups = listOf(fullBodyGroup),
            completedWorkouts = listOf(completedOn(mon, fullBodyId)),
            overrides = emptyList(),
            trackingStartEpochDay = wed.toEpochDay()
        )
        assertTrue(eval.missedSlots.isEmpty())
        assertEquals(2, eval.plannedSessionsThisWeekCount) // Wed + Fri only
        assertEquals(2, eval.pendingSessionsCount)
        assertEquals(0, eval.deficitSessionsCount)
        assertEquals(ScheduleStatus.ON_TRACK, eval.status)
        assertEquals(fullBodyId, eval.suggestedRoutineId)
    }

    @Test
    fun evaluateWeek_manualRestPreservesPlannedSlotsAndForcedRoutineRespectsNullAndFreeWorkout() {
        val ppl = pplGroup()
        val maskMonWedFri = (1 shl 0) or (1 shl 2) or (1 shl 4)
        val maskMonToFri = 0b0011111

        // 1. REST_MANUAL on Wed when only Fri remains open -> IMPOSSIBLE_NO_OPEN_DAYS (pending=2, deficit=1)
        val wedRestImpossible = AdaptiveScheduler.evaluateWeek(
            today = wed,
            openDaysMask = maskMonWedFri,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId)),
            overrides = listOf(DayOverrideEntity(wed.toEpochDay(), OverrideType.REST_MANUAL))
        )
        assertEquals(ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS, wedRestImpossible.status)
        assertEquals(2, wedRestImpossible.pendingSessionsCount)
        assertEquals(1, wedRestImpossible.deficitSessionsCount)
        assertNull(wedRestImpossible.suggestedRoutineId)

        // 2. REST_MANUAL on Wed with Mon-Sat open, evaluated on Thu -> RECOVERABLE_WITHOUT_REST with Wed Pull missed
        val thuAfterWedManualRest = AdaptiveScheduler.evaluateWeek(
            today = thu,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId)),
            overrides = listOf(DayOverrideEntity(wed.toEpochDay(), OverrideType.REST_MANUAL))
        )
        assertEquals(ScheduleStatus.RECOVERABLE_WITHOUT_REST, thuAfterWedManualRest.status)
        assertEquals(1, thuAfterWedManualRest.missedSlots.size)
        assertEquals(wed, thuAfterWedManualRest.missedSlots.first().date)
        assertEquals(pullId, thuAfterWedManualRest.missedSlots.first().routineId)
        assertEquals(pullId, thuAfterWedManualRest.suggestedRoutineId)

        // 3. REST_MANUAL on Fri (last open day with scheduled Leg) -> IMPOSSIBLE_NO_OPEN_DAYS (pending=1, deficit=1)
        val friRestLastDay = AdaptiveScheduler.evaluateWeek(
            today = fri,
            openDaysMask = maskMonToFri,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(completedOn(mon, pushId), completedOn(wed, pullId)),
            overrides = listOf(DayOverrideEntity(fri.toEpochDay(), OverrideType.REST_MANUAL))
        )
        assertEquals(ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS, friRestLastDay.status)
        assertEquals(1, friRestLastDay.pendingSessionsCount)
        assertEquals(1, friRestLastDay.deficitSessionsCount)
        assertNull(friRestLastDay.suggestedRoutineId)

        // 4. FORCED_ROUTINE with routineId == null on closed Sunday stays GYM_CLOSED_TODAY
        val forcedNullOnSun = AdaptiveScheduler.evaluateWeek(
            today = sun,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(
                completedOn(mon, pushId),
                completedOn(wed, pullId),
                completedOn(fri, legId)
            ),
            overrides = listOf(DayOverrideEntity(sun.toEpochDay(), OverrideType.FORCED_ROUTINE, routineId = null))
        )
        assertEquals(ScheduleStatus.GYM_CLOSED_TODAY, forcedNullOnSun.status)
        assertFalse(forcedNullOnSun.isGymOpenToday)
        assertNull(forcedNullOnSun.suggestedRoutineId)

        // 5. FORCED_ROUTINE when a free workout (routineId == null) is already completed today -> no duplicate suggestion
        val forcedWithFreeWorkoutDone = AdaptiveScheduler.evaluateWeek(
            today = tue,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = listOf(
                completedOn(mon, pushId),
                completedOn(tue, null)
            ),
            overrides = listOf(DayOverrideEntity(tue.toEpochDay(), OverrideType.FORCED_ROUTINE, routineId = legId))
        )
        assertTrue(forcedWithFreeWorkoutDone.isTodayCompleted)
        assertNull(forcedWithFreeWorkoutDone.suggestedRoutineId)

        // 6. SKIPPED_MISSED on today clears scheduledTodayRoutineId consistently
        val skippedToday = AdaptiveScheduler.evaluateWeek(
            today = mon,
            openDaysMask = 0b0111111,
            activeGroup = ppl,
            allGroups = listOf(ppl),
            completedWorkouts = emptyList(),
            overrides = listOf(DayOverrideEntity(mon.toEpochDay(), OverrideType.SKIPPED_MISSED))
        )
        assertNull(skippedToday.scheduledTodayRoutineId)
        assertNull(skippedToday.suggestedRoutineId)
    }
}
