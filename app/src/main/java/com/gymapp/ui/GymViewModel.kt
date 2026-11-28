package com.gymapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gymapp.data.AppClock
import com.gymapp.data.AppLanguage
import com.gymapp.data.DayOverrideEntity
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.GoalEntity
import com.gymapp.data.GoalTargetScope
import com.gymapp.data.GoalType
import com.gymapp.data.GymDao
import com.gymapp.data.GymDatabase
import com.gymapp.data.OffsetAppClock
import com.gymapp.data.OverrideType
import com.gymapp.data.RoutineEntity
import com.gymapp.data.RoutineExerciseEntity
import com.gymapp.data.RoutineGroupEntity
import com.gymapp.data.RoutineGroupSlotEntity
import com.gymapp.data.RoutineGroupWithSlots
import com.gymapp.data.RoutineWithExercises
import com.gymapp.data.SessionNoteEntity
import com.gymapp.data.SetType
import com.gymapp.data.SystemAppClock
import com.gymapp.data.UserPreferencesEntity
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity
import com.gymapp.data.WorkoutWithSets
import com.gymapp.domain.AdaptiveScheduler
import com.gymapp.domain.GoalEvaluator
import com.gymapp.domain.ExerciseComparison
import com.gymapp.domain.GoalProgress
import com.gymapp.domain.PrAchievement
import com.gymapp.domain.PrDetector
import com.gymapp.domain.RoutineDraftItem
import com.gymapp.domain.RoutineOrderer
import com.gymapp.domain.ScheduleEvaluation
import com.gymapp.domain.ScheduleStatus
import com.gymapp.domain.SessionComparison
import com.gymapp.domain.SessionVolumeSummary
import com.gymapp.domain.VolumeCalculator
import com.gymapp.domain.WorkoutMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class GymUiState(
    val language: AppLanguage = AppLanguage.ES,
    val preferences: UserPreferencesEntity = UserPreferencesEntity(),
    val logicalToday: LocalDate = LocalDate.now(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val exerciseMap: Map<Long, ExerciseEntity> = emptyMap(),
    val routines: List<RoutineWithExercises> = emptyList(),
    val routineGroups: List<RoutineGroupWithSlots> = emptyList(),
    val dayOverrides: List<DayOverrideEntity> = emptyList(),
    val scheduleEvaluation: ScheduleEvaluation? = null,
    val activeWorkout: WorkoutEntity? = null,
    val activeSets: List<WorkoutSetEntity> = emptyList(),
    val activeSessionVolume: SessionVolumeSummary = SessionVolumeSummary(),
    /** Orden real de los ejercicios de la sesión activa (completados por hora, luego pendientes). */
    val sessionOrder: List<Long> = emptyList(),
    val sessionComparisonByExercise: Map<Long, ExerciseComparison> = emptyMap(),
    val lastRoutineSession: WorkoutWithSets? = null,
    val restRemainingSeconds: Int = 0,
    val restTotalSeconds: Int = 90,
    val previousSetsByExercise: Map<Long, List<WorkoutSetEntity>> = emptyMap(),
    val completedWorkouts: List<WorkoutWithSets> = emptyList(),
    val bestPrByExercise: Map<Long, Double> = emptyMap(),
    val sessionNotes: List<SessionNoteEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val goalProgressMap: Map<Long, GoalProgress> = emptyMap(),
    val recentPrAlert: PrAchievement? = null,
    val lastFinishedSummary: Pair<WorkoutEntity, SessionVolumeSummary>? = null
)

class GymViewModel(
    private val dao: GymDao,
    private val database: GymDatabase,
    private val baseClock: AppClock = SystemAppClock()
) : ViewModel() {

    private val defaultRestSeconds = 90
    private val _restRemainingSeconds = MutableStateFlow(0)
    private val _restTotalSeconds = MutableStateFlow(defaultRestSeconds)
    private val _recentPrAlert = MutableStateFlow<PrAchievement?>(null)
    private val _lastFinishedSummary = MutableStateFlow<Pair<WorkoutEntity, SessionVolumeSummary>?>(null)
    private var restJob: Job? = null

    private val activeWorkoutFlow = dao.observeActiveWorkout()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val elapsedSeconds: StateFlow<Long> = activeWorkoutFlow.flatMapLatest { workout ->
        if (workout == null) {
            flowOf(0L)
        } else {
            flow {
                while (true) {
                    emit(((System.currentTimeMillis() - workout.startedAt) / 1000L).coerceAtLeast(0L))
                    delay(1000L)
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = 0L
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val activeSetsFlow = activeWorkoutFlow.flatMapLatest { workout ->
        if (workout == null) flowOf(emptyList()) else dao.observeSetsForWorkout(workout.id)
    }

    private data class CoreSnapshot(
        val exercises: List<ExerciseEntity>,
        val routines: List<RoutineEntity>,
        val routineExercises: List<RoutineExerciseEntity>,
        val completed: List<WorkoutEntity>,
        val allSets: List<WorkoutSetEntity>,
        val activeWorkout: WorkoutEntity?,
        val activeSets: List<WorkoutSetEntity>
    )

    private data class DomainSnapshot(
        val preferences: UserPreferencesEntity,
        val groups: List<RoutineGroupWithSlots>,
        val overrides: List<DayOverrideEntity>,
        val notes: List<SessionNoteEntity>,
        val goals: List<GoalEntity>
    )

    private val coreFlow = combine(
        dao.observeExercises(),
        dao.observeRoutines(),
        dao.observeRoutineExercises(),
        dao.observeCompletedWorkouts(),
        dao.observeAllSets(),
        activeWorkoutFlow,
        activeSetsFlow
    ) { v ->
        @Suppress("UNCHECKED_CAST")
        CoreSnapshot(
            exercises = v[0] as List<ExerciseEntity>,
            routines = v[1] as List<RoutineEntity>,
            routineExercises = v[2] as List<RoutineExerciseEntity>,
            completed = v[3] as List<WorkoutEntity>,
            allSets = v[4] as List<WorkoutSetEntity>,
            activeWorkout = v[5] as WorkoutEntity?,
            activeSets = v[6] as List<WorkoutSetEntity>
        )
    }

    private val domainFlow = combine(
        dao.observePreferences(),
        dao.observeRoutineGroupsWithSlots(),
        dao.observeDayOverrides(),
        dao.observeSessionNotes(),
        dao.observeGoals()
    ) { prefs, groups, overrides, notes, goals ->
        DomainSnapshot(
            preferences = prefs ?: UserPreferencesEntity(),
            groups = groups,
            overrides = overrides,
            notes = notes,
            goals = goals
        )
    }

    private val transientFlow = combine(
        _restRemainingSeconds,
        _restTotalSeconds,
        _recentPrAlert,
        _lastFinishedSummary
    ) { restRem, restTot, prAlert, finishedSummary ->
        listOf(restRem, restTot, prAlert, finishedSummary)
    }

    val uiState: StateFlow<GymUiState> = combine(
        coreFlow,
        domainFlow,
        transientFlow
    ) { core, dom, transient ->
        val restRemaining = transient[0] as Int
        val restTotal = transient[1] as Int
        val prAlert = transient[2] as PrAchievement?
        @Suppress("UNCHECKED_CAST")
        val finishedSummary = transient[3] as Pair<WorkoutEntity, SessionVolumeSummary>?

        val prefs = dom.preferences
        val clock = OffsetAppClock(dayOffsetDays = prefs.debugDayOffsetDays, baseClock = baseClock)
        val logicalToday = clock.today()

        val exerciseMap = core.exercises.associateBy { it.id }

        val routineItemsMap = core.routineExercises
            .groupBy { it.routineId }
            .mapValues { (_, items) -> items.sortedBy { it.sortOrder } }
        val routinesWithExercises = core.routines.map { routine ->
            val items = routineItemsMap[routine.id].orEmpty()
            val exList = items.mapNotNull { exerciseMap[it.exerciseId] }
            RoutineWithExercises(routine = routine, exercises = exList, items = items)
        }

        val setsByWorkout = core.allSets.groupBy { it.workoutId }
        val completedWorkouts = core.completed.map { workout ->
            WorkoutWithSets(workout, setsByWorkout[workout.id].orEmpty())
        }

        val previousByExercise = mutableMapOf<Long, List<WorkoutSetEntity>>()
        for (workoutWithSets in completedWorkouts) {
            for ((exerciseId, sets) in workoutWithSets.sets.groupBy { it.exerciseId }) {
                if (exerciseId !in previousByExercise) {
                    previousByExercise[exerciseId] = sets
                }
            }
        }

        val completedWorkoutIds = core.completed.map { it.id }.toHashSet()
        val bestPrByExercise = mutableMapOf<Long, Double>()
        for (set in core.allSets) {
            if (set.workoutId in completedWorkoutIds && set.isCompleted && set.isWorkingSet()) {
                val e1rm = WorkoutMath.effectiveRmKg(set)
                val current = bestPrByExercise[set.exerciseId] ?: 0.0
                if (e1rm > current) {
                    bestPrByExercise[set.exerciseId] = e1rm
                }
            }
        }

        val activeGroup = dom.groups.firstOrNull { it.group.id == prefs.activeRoutineGroupId }
            ?: dom.groups.firstOrNull()
        val scheduleEvaluation = AdaptiveScheduler.evaluateWeek(
            today = logicalToday,
            openDaysMask = prefs.openDaysMask,
            activeGroup = activeGroup,
            allGroups = dom.groups,
            completedWorkouts = core.completed,
            overrides = dom.overrides
        )

        val activeSessionVolume = VolumeCalculator.computeSessionVolume(core.activeSets, exerciseMap)

        val lastRoutineSession = core.activeWorkout?.let { active ->
            active.routineId?.let { routineId ->
                completedWorkouts.firstOrNull {
                    it.workout.id != active.id && it.workout.routineId == routineId
                }
            }
        }
        val sessionComparisonByExercise = if (core.activeWorkout != null && lastRoutineSession != null) {
            SessionComparison.compare(core.activeSets, lastRoutineSession.sets)
        } else {
            emptyMap()
        }

        val goalProgressMap = dom.goals.associate { goal ->
            val progress = if (core.activeWorkout != null) {
                GoalEvaluator.evaluateForWorkout(goal, core.activeWorkout, core.activeSets)
            } else {
                val latestMatching = completedWorkouts.firstOrNull { w ->
                    goal.targetScope == GoalTargetScope.EXERCISE ||
                        goal.routineId == null ||
                        w.workout.routineId == goal.routineId
                }
                if (latestMatching != null) {
                    GoalEvaluator.evaluateForWorkout(goal, latestMatching.workout, latestMatching.sets)
                } else {
                    GoalProgress(goal.id, 0, goal.targetSets.coerceAtLeast(1), 0f, false)
                }
            }
            goal.id to progress
        }

        GymUiState(
            language = prefs.language,
            preferences = prefs,
            logicalToday = logicalToday,
            exercises = core.exercises,
            exerciseMap = exerciseMap,
            routines = routinesWithExercises,
            routineGroups = dom.groups,
            dayOverrides = dom.overrides,
            scheduleEvaluation = scheduleEvaluation,
            activeWorkout = core.activeWorkout,
            activeSets = core.activeSets,
            activeSessionVolume = activeSessionVolume,
            sessionOrder = SessionComparison.sessionOrder(core.activeSets),
            sessionComparisonByExercise = sessionComparisonByExercise,
            lastRoutineSession = lastRoutineSession,
            restRemainingSeconds = restRemaining,
            restTotalSeconds = restTotal,
            previousSetsByExercise = previousByExercise,
            completedWorkouts = completedWorkouts,
            bestPrByExercise = bestPrByExercise,
            sessionNotes = dom.notes,
            goals = dom.goals,
            goalProgressMap = goalProgressMap,
            recentPrAlert = prAlert,
            lastFinishedSummary = finishedSummary
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = GymUiState()
    )

    init {
        viewModelScope.launch {
            database.seedIfEmpty()
        }
    }

    private fun currentLogicalClock(): OffsetAppClock =
        OffsetAppClock(dayOffsetDays = uiState.value.preferences.debugDayOffsetDays, baseClock = baseClock)

    // --- Onboarding & Preferences ---

    fun completeOnboarding(language: AppLanguage, openDaysMask: Int) {
        viewModelScope.launch {
            val current = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            dao.upsertPreferences(
                current.copy(
                    language = language,
                    openDaysMask = openDaysMask,
                    onboardingCompleted = true
                )
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            if (dao.getPreferencesOnce() == null) {
                dao.upsertPreferences(UserPreferencesEntity(language = language))
            } else {
                dao.updateLanguage(language)
            }
        }
    }

    fun toggleLanguage() {
        val next = if (uiState.value.language == AppLanguage.ES) AppLanguage.EN else AppLanguage.ES
        setLanguage(next)
    }

    fun toggleOpenDay(dayOfWeekIso: Int) {
        viewModelScope.launch {
            val current = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            val updated = current.withGymOpenOn(dayOfWeekIso, !current.isGymOpenOn(dayOfWeekIso))
            dao.upsertPreferences(updated)
        }
    }

    fun shiftDebugDay(deltaDays: Int) {
        viewModelScope.launch {
            val current = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            dao.upsertPreferences(current.copy(debugDayOffsetDays = current.debugDayOffsetDays + deltaDays))
        }
    }

    fun resetDebugDay() {
        viewModelScope.launch {
            val current = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            dao.upsertPreferences(current.copy(debugDayOffsetDays = 0))
        }
    }

    fun setAutoAdvanceOnComplete(enabled: Boolean) {
        updatePreferences { it.copy(autoAdvanceOnComplete = enabled) }
    }

    fun setRememberWarmupSets(enabled: Boolean) {
        updatePreferences { it.copy(rememberWarmupSets = enabled) }
    }

    private fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity) {
        viewModelScope.launch {
            val current = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            dao.upsertPreferences(transform(current))
        }
    }

    // --- Routine Groups & Schedule Overrides ---

    fun setActiveRoutineGroup(groupId: Long) {
        viewModelScope.launch {
            dao.updateActiveRoutineGroupId(groupId)
        }
    }

    fun saveRoutineGroup(
        groupId: Long = 0L,
        name: String,
        description: String = "",
        targetDaysPerWeek: Int,
        slotsByDay: Map<Int, Long?>
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val slots = (1..7).mapNotNull { day ->
                val routineId = slotsByDay[day] ?: return@mapNotNull null
                RoutineGroupSlotEntity(groupId = groupId, dayOfWeekIso = day, routineId = routineId)
            }
            val savedId = dao.saveRoutineGroupWithSlots(
                group = RoutineGroupEntity(
                    id = groupId,
                    name = cleanName,
                    description = description.trim(),
                    targetDaysPerWeek = targetDaysPerWeek.coerceIn(1, 7)
                ),
                slots = slots
            )
            if (uiState.value.preferences.activeRoutineGroupId == null || groupId == 0L) {
                dao.updateActiveRoutineGroupId(savedId)
            }
        }
    }

    fun deleteRoutineGroup(groupId: Long) {
        viewModelScope.launch {
            dao.deleteRoutineGroup(groupId)
            if (uiState.value.preferences.activeRoutineGroupId == groupId) {
                dao.updateActiveRoutineGroupId(null)
            }
        }
    }

    fun setDayOverride(epochDay: Long, type: OverrideType, routineId: Long? = null) {
        viewModelScope.launch {
            dao.upsertDayOverride(DayOverrideEntity(epochDay = epochDay, overrideType = type, routineId = routineId))
        }
    }

    fun clearDayOverride(epochDay: Long) {
        viewModelScope.launch {
            dao.deleteDayOverride(epochDay)
        }
    }

    // --- Routines ---

    fun createGuidedRoutine(name: String, items: List<RoutineDraftItem>) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || items.isEmpty()) return
        viewModelScope.launch {
            val routineId = dao.insertRoutine(RoutineEntity(name = cleanName))
            val entities = RoutineOrderer.toRoutineExerciseEntities(routineId, items)
            dao.insertRoutineExercises(entities)
        }
    }

    fun createRoutine(name: String, exerciseIds: List<Long>) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || exerciseIds.isEmpty()) return
        viewModelScope.launch {
            val routineId = dao.insertRoutine(RoutineEntity(name = cleanName))
            val items = exerciseIds.mapIndexed { index, exId ->
                RoutineExerciseEntity(routineId = routineId, exerciseId = exId, sortOrder = index)
            }
            dao.insertRoutineExercises(items)
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            dao.deleteRoutine(routineId)
        }
    }

    // --- Workouts & Sets ---

    fun startEmptyWorkout() {
        viewModelScope.launch {
            if (uiState.value.activeWorkout != null) return@launch
            val clock = currentLogicalClock()
            val title = if (uiState.value.language == AppLanguage.ES) "Entreno Libre" else "Quick Workout"
            dao.insertWorkout(
                WorkoutEntity(
                    title = title,
                    startedAt = clock.nowMillis(),
                    routineGroupId = uiState.value.preferences.activeRoutineGroupId,
                    logicalEpochDay = clock.todayEpochDay()
                )
            )
        }
    }

    fun startRoutine(routineId: Long) {
        viewModelScope.launch {
            if (uiState.value.activeWorkout != null) return@launch
            val routine = uiState.value.routines.find { it.routine.id == routineId } ?: return@launch
            val clock = currentLogicalClock()
            val workoutId = dao.insertWorkout(
                WorkoutEntity(
                    routineId = routineId,
                    title = routine.routine.name,
                    startedAt = clock.nowMillis(),
                    routineGroupId = uiState.value.preferences.activeRoutineGroupId,
                    logicalEpochDay = clock.todayEpochDay()
                )
            )
            val itemsByExercise = routine.items.associateBy { it.exerciseId }
            val rememberWarmups = uiState.value.preferences.rememberWarmupSets
            val setsToInsert = mutableListOf<WorkoutSetEntity>()
            for (exercise in routine.exercises) {
                val item = itemsByExercise[exercise.id]
                val prevSets = dao.getPreviousWorkoutSets(exercise.id, workoutId)
                val (workingCount, warmupCount) = WorkoutMath.plannedSetCounts(
                    defaultSets = item?.defaultSets ?: 3,
                    routineWarmupSets = item?.warmupSets ?: 0,
                    previousSets = prevSets,
                    rememberWarmups = rememberWarmups
                )
                val prevWarmups = prevSets.filter { !it.isWorkingSet() }
                val prevWorking = prevSets.filter { it.isWorkingSet() }
                var setNumber = 0
                for (i in 0 until warmupCount) {
                    val prev = prevWarmups.getOrNull(i)
                    setsToInsert.add(
                        WorkoutSetEntity(
                            workoutId = workoutId,
                            exerciseId = exercise.id,
                            setNumber = ++setNumber,
                            weightKg = prev?.weightKg ?: 0.0,
                            reps = prev?.reps ?: 0,
                            isWarmup = true,
                            setType = SetType.WARMUP.name
                        )
                    )
                }
                for (i in 0 until workingCount) {
                    val prev = prevWorking.getOrNull(i)
                    setsToInsert.add(
                        WorkoutSetEntity(
                            workoutId = workoutId,
                            exerciseId = exercise.id,
                            setNumber = ++setNumber,
                            weightKg = prev?.weightKg ?: 0.0,
                            reps = prev?.reps ?: 0,
                            rir = item?.targetRir
                        )
                    )
                }
            }
            if (setsToInsert.isNotEmpty()) {
                dao.insertSets(setsToInsert)
            }
        }
    }

    fun addExerciseToActiveWorkout(exerciseId: Long) {
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val existing = uiState.value.activeSets.filter { it.exerciseId == exerciseId }
            val nextSetNum = existing.size + 1
            val prev = dao.getPreviousWorkoutSets(exerciseId, workout.id).getOrNull(nextSetNum - 1)
            dao.insertSet(
                WorkoutSetEntity(
                    workoutId = workout.id,
                    exerciseId = exerciseId,
                    setNumber = nextSetNum,
                    weightKg = prev?.weightKg ?: 0.0,
                    reps = prev?.reps ?: 0
                )
            )
        }
    }

    fun replaceExerciseInActiveWorkout(oldExerciseId: Long, newExerciseId: Long) {
        if (oldExerciseId == newExerciseId) return
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val existingOld = uiState.value.activeSets.filter { it.exerciseId == oldExerciseId }
            val uncompleted = existingOld.filter { !it.isCompleted }
            if (uncompleted.isNotEmpty()) {
                val prevNew = dao.getPreviousWorkoutSets(newExerciseId, workout.id)
                uncompleted.sortedBy { it.setNumber }.forEachIndexed { index, set ->
                    val prev = prevNew.getOrNull(index)
                    dao.updateSet(
                        set.copy(
                            exerciseId = newExerciseId,
                            replacedFromExerciseId = oldExerciseId,
                            weightKg = prev?.weightKg ?: set.weightKg,
                            reps = prev?.reps ?: set.reps
                        )
                    )
                }
            } else {
                val prev = dao.getPreviousWorkoutSets(newExerciseId, workout.id)
                val count = maxOf(3, prev.size).coerceAtMost(4)
                val newSets = (0 until count).map { idx ->
                    WorkoutSetEntity(
                        workoutId = workout.id,
                        exerciseId = newExerciseId,
                        setNumber = idx + 1,
                        weightKg = prev.getOrNull(idx)?.weightKg ?: 0.0,
                        reps = prev.getOrNull(idx)?.reps ?: 0,
                        replacedFromExerciseId = oldExerciseId
                    )
                }
                dao.insertSets(newSets)
            }
        }
    }

    fun addSet(exerciseId: Long) {
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val existing = uiState.value.activeSets.filter { it.exerciseId == exerciseId }
            val last = existing.lastOrNull { it.isWorkingSet() } ?: existing.lastOrNull()
            val prevWorking = uiState.value.previousSetsByExercise[exerciseId].orEmpty().filter { it.isWorkingSet() }
            val prev = prevWorking.getOrNull(existing.count { it.isWorkingSet() })
            dao.insertSet(
                WorkoutSetEntity(
                    workoutId = workout.id,
                    exerciseId = exerciseId,
                    setNumber = existing.size + 1,
                    weightKg = last?.weightKg ?: prev?.weightKg ?: 0.0,
                    reps = last?.reps ?: prev?.reps ?: 0,
                    rir = last?.rir
                )
            )
        }
    }

    fun updateSet(set: WorkoutSetEntity) {
        viewModelScope.launch {
            dao.updateSet(set)
        }
    }

    fun toggleSetCompleted(set: WorkoutSetEntity) {
        val nextCompleted = !set.isCompleted
        val updated = set.copy(
            isCompleted = nextCompleted,
            completedAt = if (nextCompleted) currentLogicalClock().nowMillis() else null
        )
        viewModelScope.launch {
            dao.updateSet(updated)
            if (nextCompleted && updated.isWorkingSet()) {
                val priorSets = uiState.value.completedWorkouts.flatMap { it.sets } +
                    uiState.value.activeSets.filter { it.id != updated.id && it.isCompleted }
                val pr = PrDetector.evaluateSet(updated, priorSets)
                if (pr != null) {
                    _recentPrAlert.value = pr
                }
            }
        }
        if (nextCompleted && updated.isWorkingSet()) {
            startRestTimer(restSecondsFor(set.exerciseId))
        }
    }

    private fun restSecondsFor(exerciseId: Long): Int {
        val routineId = uiState.value.activeWorkout?.routineId ?: return defaultRestSeconds
        val item = uiState.value.routines
            .firstOrNull { it.routine.id == routineId }
            ?.items
            ?.firstOrNull { it.exerciseId == exerciseId }
        return item?.restSeconds?.takeIf { it > 0 } ?: defaultRestSeconds
    }

    fun toggleSetWarmup(set: WorkoutSetEntity) {
        val nextType = if (set.isWorkingSet()) SetType.WARMUP else SetType.WORKING
        viewModelScope.launch {
            dao.updateSet(set.withSetType(nextType))
        }
    }

    fun toggleSetFailure(set: WorkoutSetEntity) {
        viewModelScope.launch {
            dao.updateSet(WorkoutMath.withFailure(set, !set.reachedFailure))
        }
    }

    fun updateSetRir(set: WorkoutSetEntity, rir: Int?) {
        viewModelScope.launch {
            dao.updateSet(WorkoutMath.withRir(set, rir))
        }
    }

    fun updateSetManualRm(set: WorkoutSetEntity, manualRmKg: Double?) {
        viewModelScope.launch {
            dao.updateSet(set.copy(manualRmKg = manualRmKg?.takeIf { it > 0.0 }))
        }
    }

    fun deleteSet(setId: Long) {
        viewModelScope.launch {
            dao.deleteSet(setId)
        }
    }

    fun dismissPrAlert() {
        _recentPrAlert.value = null
    }

    fun dismissLastFinishedSummary() {
        _lastFinishedSummary.value = null
    }

    private fun startRestTimer(seconds: Int) {
        restJob?.cancel()
        _restTotalSeconds.value = seconds.coerceAtLeast(1)
        _restRemainingSeconds.value = seconds.coerceAtLeast(0)
        restJob = viewModelScope.launch {
            while (_restRemainingSeconds.value > 0) {
                delay(1000L)
                _restRemainingSeconds.value = (_restRemainingSeconds.value - 1).coerceAtLeast(0)
            }
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        val next = (_restRemainingSeconds.value + deltaSeconds).coerceAtLeast(0)
        if (next == 0) {
            skipRestTimer()
            return
        }
        if (restJob?.isActive != true) {
            startRestTimer(next)
        } else {
            _restRemainingSeconds.value = next
            if (next > _restTotalSeconds.value) {
                _restTotalSeconds.value = next
            }
        }
    }

    fun skipRestTimer() {
        restJob?.cancel()
        _restRemainingSeconds.value = 0
    }

    fun finishWorkout(notes: String = "") {
        val workout = uiState.value.activeWorkout ?: return
        val summary = VolumeCalculator.computeSessionVolume(uiState.value.activeSets, uiState.value.exerciseMap)
        val clock = currentLogicalClock()
        skipRestTimer()
        viewModelScope.launch {
            val finishedAt = clock.nowMillis()
            dao.finishWorkout(workout.id, finishedAt, notes.trim())
            _lastFinishedSummary.value = workout.copy(finishedAt = finishedAt, notes = notes.trim()) to summary
        }
    }

    fun discardWorkout() {
        val workout = uiState.value.activeWorkout ?: return
        skipRestTimer()
        viewModelScope.launch {
            dao.deleteWorkout(workout.id)
        }
    }

    // --- Notes, Goals & Custom Exercises ---

    fun saveSessionNote(
        workoutId: Long? = null,
        logicalEpochDay: Long = uiState.value.logicalToday.toEpochDay(),
        tags: List<String>,
        customText: String
    ) {
        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
        val cleanText = customText.trim()
        if (cleanTags.isEmpty() && cleanText.isEmpty()) return
        viewModelScope.launch {
            dao.upsertSessionNote(
                SessionNoteEntity(
                    workoutId = workoutId,
                    logicalEpochDay = logicalEpochDay,
                    tagsCsv = cleanTags,
                    customText = cleanText,
                    createdAt = currentLogicalClock().nowMillis()
                )
            )
        }
    }

    fun deleteSessionNote(noteId: Long) {
        viewModelScope.launch {
            dao.deleteSessionNote(noteId)
        }
    }

    fun saveGoal(
        title: String,
        targetScope: GoalTargetScope,
        exerciseId: Long?,
        routineId: Long?,
        goalType: GoalType,
        targetSets: Int,
        targetRepsMin: Int,
        targetRepsMax: Int,
        targetRir: Int?,
        targetWeightKg: Double?
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            dao.upsertGoal(
                GoalEntity(
                    title = cleanTitle,
                    targetScope = targetScope,
                    exerciseId = if (targetScope == GoalTargetScope.EXERCISE) exerciseId else null,
                    routineId = if (targetScope == GoalTargetScope.ROUTINE) routineId else null,
                    goalType = goalType,
                    targetSets = targetSets.coerceAtLeast(1),
                    targetRepsMin = targetRepsMin.coerceAtLeast(1),
                    targetRepsMax = targetRepsMax.coerceAtLeast(targetRepsMin.coerceAtLeast(1)),
                    targetRir = targetRir,
                    targetWeightKg = targetWeightKg,
                    createdAt = currentLogicalClock().nowMillis()
                )
            )
        }
    }

    fun toggleGoalActive(goalId: Long, isActive: Boolean) {
        viewModelScope.launch {
            dao.setGoalActive(goalId, isActive)
        }
    }

    fun deleteGoal(goalId: Long) {
        viewModelScope.launch {
            dao.deleteGoal(goalId)
        }
    }

    fun createCustomExercise(name: String, muscleGroup: String, equipment: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val cleanMuscle = muscleGroup.trim().ifEmpty { "Other" }
        val cleanEquip = equipment.trim().ifEmpty { "Other" }
        viewModelScope.launch {
            dao.insertExercise(
                ExerciseEntity(
                    nameEn = cleanName,
                    nameEs = cleanName,
                    muscleGroupEn = cleanMuscle,
                    muscleGroupEs = cleanMuscle,
                    equipmentEn = cleanEquip,
                    equipmentEs = cleanEquip,
                    isCustom = true
                )
            )
        }
    }

    companion object {
        fun factory(database: GymDatabase): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    GymViewModel(database.gymDao(), database) as T
            }
    }
}
