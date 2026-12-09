package com.gymapp.domain

import com.gymapp.data.AppLanguage
import com.gymapp.data.DayOverrideEntity
import com.gymapp.data.OverrideType
import com.gymapp.data.RoutineGroupWithSlots
import com.gymapp.data.WorkoutEntity
import java.time.LocalDate

enum class ScheduleStatus {
    NO_ACTIVE_GROUP,
    ON_TRACK,
    REST_DAY,
    GYM_CLOSED_TODAY,
    RECOVERABLE_WITHOUT_REST,
    IMPOSSIBLE_NO_OPEN_DAYS
}

data class MissedSlotInfo(
    val date: LocalDate,
    val dayOfWeekIso: Int,
    val routineId: Long
)

data class ScheduleEvaluation(
    val status: ScheduleStatus,
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val today: LocalDate,
    val isGymOpenToday: Boolean,
    val isTodayCompleted: Boolean,
    val todayOverride: DayOverrideEntity?,
    val scheduledTodayRoutineId: Long?,
    val suggestedRoutineId: Long?,
    val missedSlots: List<MissedSlotInfo>,
    val completedWorkoutsThisWeekCount: Int,
    val plannedSessionsThisWeekCount: Int,
    val pendingSessionsCount: Int,
    val remainingOpenDaysCount: Int,
    val deficitSessionsCount: Int,
    val availableOpenDates: List<LocalDate>,
    val suggestedFallbackGroupId: Long?,
    val summaryEs: String,
    val summaryEn: String
) {
    fun summary(lang: AppLanguage): String = if (lang == AppLanguage.ES) summaryEs else summaryEn
}

object AdaptiveScheduler {

    private data class PlannedSlot(
        val date: LocalDate,
        val dayOfWeekIso: Int,
        val routineId: Long,
        var satisfied: Boolean = false
    )

    fun evaluateWeek(
        today: LocalDate,
        openDaysMask: Int,
        activeGroup: RoutineGroupWithSlots?,
        allGroups: List<RoutineGroupWithSlots>,
        completedWorkouts: List<WorkoutEntity>,
        overrides: List<DayOverrideEntity>,
        trackingStartEpochDay: Long = 0L
    ): ScheduleEvaluation {
        val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val weekEnd = weekStart.plusDays(6)
        val weekDates = (0L..6L).map { weekStart.plusDays(it) }
        val startEpoch = weekStart.toEpochDay()
        val endEpoch = weekEnd.toEpochDay()
        val todayEpoch = today.toEpochDay()

        val overridesByEpoch = overrides
            .filter { it.epochDay in startEpoch..endEpoch }
            .associateBy { it.epochDay }
        val todayOverride = overridesByEpoch[todayEpoch]

        val validCompleted = completedWorkouts.filter {
            it.finishedAt != null && it.logicalEpochDay in startEpoch..endEpoch
        }
        val completedByEpoch = validCompleted.groupBy { it.logicalEpochDay }
        val isTodayCompleted = !completedByEpoch[todayEpoch].isNullOrEmpty()
        val isGymOpenToday = isPhysicallyOpen(today, openDaysMask, todayOverride)

        val availableOpenDates = weekDates.filter { date ->
            !date.isBefore(today) &&
                isAvailableTrainingDay(date, openDaysMask, overridesByEpoch[date.toEpochDay()]) &&
                completedByEpoch[date.toEpochDay()].isNullOrEmpty()
        }
        val remainingOpenDaysCount = availableOpenDates.size

        if (activeGroup == null) {
            val fallbackId = pickFallbackGroupId(
                activeGroup = null,
                activePlannedCount = Int.MAX_VALUE,
                allGroups = allGroups,
                remainingOpenDaysCount = remainingOpenDaysCount,
                totalWeekOpenDays = weekDates.count {
                    isPhysicallyOpen(it, openDaysMask, overridesByEpoch[it.toEpochDay()])
                }
            )
            return ScheduleEvaluation(
                status = ScheduleStatus.NO_ACTIVE_GROUP,
                weekStart = weekStart,
                weekEnd = weekEnd,
                today = today,
                isGymOpenToday = isGymOpenToday,
                isTodayCompleted = isTodayCompleted,
                todayOverride = todayOverride,
                scheduledTodayRoutineId = null,
                suggestedRoutineId = null,
                missedSlots = emptyList(),
                completedWorkoutsThisWeekCount = validCompleted.size,
                plannedSessionsThisWeekCount = 0,
                pendingSessionsCount = 0,
                remainingOpenDaysCount = remainingOpenDaysCount,
                deficitSessionsCount = 0,
                availableOpenDates = availableOpenDates,
                suggestedFallbackGroupId = fallbackId,
                summaryEs = "No hay un grupo de rutinas activo. Elegí o creá un grupo para planificar tu semana.",
                summaryEn = "No active routine group. Select or create a group to plan your week."
            )
        }

        val slotsByIso = activeGroup.slots.associateBy { it.dayOfWeekIso }
        val plannedSlots = mutableListOf<PlannedSlot>()
        for (date in weekDates) {
            // Do not plan slots before tracking started: those sessions were never expected.
            if (trackingStartEpochDay > 0L && date.toEpochDay() < trackingStartEpochDay) continue
            val iso = date.dayOfWeek.value
            val baseRoutineId = slotsByIso[iso]?.routineId
            val ov = overridesByEpoch[date.toEpochDay()]
            val expectedRoutineId = when (ov?.overrideType) {
                OverrideType.SKIPPED_MISSED -> null
                OverrideType.FORCED_ROUTINE -> if (baseRoutineId != null) (ov.routineId ?: baseRoutineId) else null
                else -> baseRoutineId
            }
            if (expectedRoutineId != null) {
                plannedSlots.add(PlannedSlot(date = date, dayOfWeekIso = iso, routineId = expectedRoutineId))
            }
        }

        val unconsumed = mutableListOf<WorkoutEntity>()
        for (workout in validCompleted.sortedBy { it.logicalEpochDay }) {
            val sameDaySlot = plannedSlots.firstOrNull { slot ->
                !slot.satisfied &&
                    slot.date.toEpochDay() == workout.logicalEpochDay &&
                    (workout.routineId == null || workout.routineId == slot.routineId)
            }
            if (sameDaySlot != null) {
                sameDaySlot.satisfied = true
            } else {
                unconsumed.add(workout)
            }
        }

        // Match make-up workouts (including rest-day sessions) 1-to-1 against remaining slots.
        for (workout in unconsumed) {
            if (trackingStartEpochDay > 0L && workout.logicalEpochDay < trackingStartEpochDay) continue
            val rId = workout.routineId ?: continue
            val match = plannedSlots.firstOrNull { !it.satisfied && it.routineId == rId }
            if (match != null) {
                match.satisfied = true
            }
        }

        val unsatisfied = plannedSlots.filter { !it.satisfied }
        val missedSlots = unsatisfied
            .filter { it.date.isBefore(today) && (trackingStartEpochDay <= 0L || it.date.toEpochDay() >= trackingStartEpochDay) }
            .map { MissedSlotInfo(date = it.date, dayOfWeekIso = it.dayOfWeekIso, routineId = it.routineId) }
        val upcomingSlots = unsatisfied.filter { !it.date.isBefore(today) }

        val plannedSessionsCount = plannedSlots.size
        val pendingSessionsCount = unsatisfied.size
        val deficitSessionsCount = (pendingSessionsCount - remainingOpenDaysCount).coerceAtLeast(0)

        val scheduledTodayRoutineId = when {
            todayOverride?.overrideType == OverrideType.FORCED_ROUTINE && todayOverride.routineId != null ->
                todayOverride.routineId
            todayOverride?.overrideType == OverrideType.REST_MANUAL ||
                todayOverride?.overrideType == OverrideType.SKIPPED_MISSED -> null
            else -> slotsByIso[today.dayOfWeek.value]?.routineId
        }

        val todayForcedPending = todayOverride?.overrideType == OverrideType.FORCED_ROUTINE &&
            todayOverride.routineId != null &&
            completedByEpoch[todayEpoch].orEmpty().none { it.routineId == todayOverride.routineId }

        val (status, suggestedRoutineId) = when {
            todayOverride?.overrideType == OverrideType.FORCED_ROUTINE && todayOverride.routineId != null -> {
                val st = when {
                    deficitSessionsCount > 0 -> ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS
                    missedSlots.isNotEmpty() -> ScheduleStatus.RECOVERABLE_WITHOUT_REST
                    else -> ScheduleStatus.ON_TRACK
                }
                val sug = if (!isTodayCompleted && todayForcedPending) todayOverride.routineId else null
                st to sug
            }
            todayOverride?.overrideType == OverrideType.REST_MANUAL -> {
                val st = if (deficitSessionsCount > 0) ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS else ScheduleStatus.REST_DAY
                st to null
            }
            !isGymOpenToday -> {
                val st = if (deficitSessionsCount > 0) ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS else ScheduleStatus.GYM_CLOSED_TODAY
                st to null
            }
            deficitSessionsCount > 0 -> {
                val sug = if (isTodayCompleted) {
                    null
                } else {
                    missedSlots.firstOrNull()?.routineId
                        ?: scheduledTodayRoutineId
                        ?: upcomingSlots.firstOrNull()?.routineId
                }
                ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS to sug
            }
            missedSlots.isNotEmpty() -> {
                val sug = if (isTodayCompleted) null else missedSlots.first().routineId
                ScheduleStatus.RECOVERABLE_WITHOUT_REST to sug
            }
            scheduledTodayRoutineId == null -> {
                val st = if (isTodayCompleted) ScheduleStatus.ON_TRACK else ScheduleStatus.REST_DAY
                st to null
            }
            else -> {
                val todayStillPending = upcomingSlots.any { it.date == today }
                val sug = if (todayStillPending && !isTodayCompleted) scheduledTodayRoutineId else null
                ScheduleStatus.ON_TRACK to sug
            }
        }

        val suggestedFallbackGroupId = if (
            status == ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS ||
            status == ScheduleStatus.RECOVERABLE_WITHOUT_REST
        ) {
            pickFallbackGroupId(
                activeGroup = activeGroup,
                activePlannedCount = plannedSessionsCount,
                allGroups = allGroups,
                remainingOpenDaysCount = remainingOpenDaysCount,
                totalWeekOpenDays = weekDates.count {
                    isPhysicallyOpen(it, openDaysMask, overridesByEpoch[it.toEpochDay()])
                }
            )
        } else {
            null
        }

        val (summaryEs, summaryEn) = buildSummaries(
            status = status,
            isTodayCompleted = isTodayCompleted,
            missedCount = missedSlots.size,
            pendingCount = pendingSessionsCount,
            remainingOpenDays = remainingOpenDaysCount,
            deficitCount = deficitSessionsCount
        )

        return ScheduleEvaluation(
            status = status,
            weekStart = weekStart,
            weekEnd = weekEnd,
            today = today,
            isGymOpenToday = isGymOpenToday,
            isTodayCompleted = isTodayCompleted,
            todayOverride = todayOverride,
            scheduledTodayRoutineId = scheduledTodayRoutineId,
            suggestedRoutineId = suggestedRoutineId,
            missedSlots = missedSlots,
            completedWorkoutsThisWeekCount = validCompleted.size,
            plannedSessionsThisWeekCount = plannedSessionsCount,
            pendingSessionsCount = pendingSessionsCount,
            remainingOpenDaysCount = remainingOpenDaysCount,
            deficitSessionsCount = deficitSessionsCount,
            availableOpenDates = availableOpenDates,
            suggestedFallbackGroupId = suggestedFallbackGroupId,
            summaryEs = summaryEs,
            summaryEn = summaryEn
        )
    }

    private fun isMaskOpen(date: LocalDate, openDaysMask: Int): Boolean =
        (openDaysMask and (1 shl (date.dayOfWeek.value - 1))) != 0

    private fun isPhysicallyOpen(date: LocalDate, openDaysMask: Int, override: DayOverrideEntity?): Boolean =
        when (override?.overrideType) {
            OverrideType.GYM_CLOSED -> false
            OverrideType.GYM_OPEN_SPECIAL -> true
            OverrideType.FORCED_ROUTINE -> override.routineId != null || isMaskOpen(date, openDaysMask)
            OverrideType.REST_MANUAL, OverrideType.SKIPPED_MISSED, null -> isMaskOpen(date, openDaysMask)
        }

    private fun isAvailableTrainingDay(date: LocalDate, openDaysMask: Int, override: DayOverrideEntity?): Boolean =
        when (override?.overrideType) {
            OverrideType.GYM_CLOSED, OverrideType.REST_MANUAL -> false
            OverrideType.GYM_OPEN_SPECIAL -> true
            OverrideType.FORCED_ROUTINE -> override.routineId != null || isMaskOpen(date, openDaysMask)
            OverrideType.SKIPPED_MISSED, null -> isMaskOpen(date, openDaysMask)
        }

    private fun pickFallbackGroupId(
        activeGroup: RoutineGroupWithSlots?,
        activePlannedCount: Int,
        allGroups: List<RoutineGroupWithSlots>,
        remainingOpenDaysCount: Int,
        totalWeekOpenDays: Int
    ): Long? {
        val candidates = allGroups.filter { it.group.id != activeGroup?.group?.id }
        if (candidates.isEmpty()) return null

        fun weeklyCount(groupWithSlots: RoutineGroupWithSlots): Int {
            val slotted = groupWithSlots.slots.count { it.routineId != null }
            return if (slotted > 0) slotted else groupWithSlots.group.targetDaysPerWeek
        }

        val fitsRemaining = candidates
            .filter { weeklyCount(it) in 1..remainingOpenDaysCount }
            .maxWithOrNull(compareBy<RoutineGroupWithSlots> { weeklyCount(it) }.thenByDescending { -it.group.id })
        if (fitsRemaining != null) return fitsRemaining.group.id

        val lighterForWeek = candidates
            .filter {
                val count = weeklyCount(it)
                count in 1 until activePlannedCount && count <= totalWeekOpenDays
            }
            .maxWithOrNull(compareBy<RoutineGroupWithSlots> { weeklyCount(it) }.thenByDescending { -it.group.id })
        return lighterForWeek?.group?.id
    }

    private fun buildSummaries(
        status: ScheduleStatus,
        isTodayCompleted: Boolean,
        missedCount: Int,
        pendingCount: Int,
        remainingOpenDays: Int,
        deficitCount: Int
    ): Pair<String, String> = when (status) {
        ScheduleStatus.NO_ACTIVE_GROUP ->
            "Sin grupo activo." to "No active group."
        ScheduleStatus.ON_TRACK -> {
            if (isTodayCompleted) {
                "Al día: ya completaste tu sesión de hoy ($pendingCount pendiente(s) esta semana)." to
                    "On track: today's workout is completed ($pendingCount pending this week)."
            } else {
                "Al día: rutina programada para hoy ($pendingCount pendiente(s) en $remainingOpenDays días abiertos)." to
                    "On track: routine scheduled for today ($pendingCount pending across $remainingOpenDays open days)."
            }
        }
        ScheduleStatus.REST_DAY ->
            "Día de descanso programado. Sin sesiones atrasadas." to
                "Scheduled rest day. No missed sessions."
        ScheduleStatus.GYM_CLOSED_TODAY ->
            "Hoy el gimnasio está cerrado. Te quedan $remainingOpenDays días abiertos para $pendingCount sesión(es)." to
                "Gym is closed today. $remainingOpenDays open days remain for $pendingCount session(s)."
        ScheduleStatus.RECOVERABLE_WITHOUT_REST ->
            "Recuperable sin descanso: $missedCount sesión(es) atrasada(s), $pendingCount pendiente(s) en $remainingOpenDays días abiertos." to
                "Recoverable without rest: $missedCount missed session(s), $pendingCount pending across $remainingOpenDays open days."
        ScheduleStatus.IMPOSSIBLE_NO_OPEN_DAYS ->
            "Imposible completar la semana: faltan $pendingCount sesión(es) y solo quedan $remainingOpenDays días abiertos (déficit de $deficitCount)." to
                "Impossible to finish this week: $pendingCount session(s) pending with only $remainingOpenDays open days left (deficit: $deficitCount)."
    }
}
