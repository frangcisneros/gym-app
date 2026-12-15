package com.gymapp.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gymapp.data.AppClock
import com.gymapp.data.AppLanguage
import com.gymapp.data.DayOverrideEntity
import com.gymapp.data.BackupRepository
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.ExercisePrescriptionEntity
import com.gymapp.data.ExerciseSubstitutionEntity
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
import com.gymapp.data.SessionContextTag
import com.gymapp.data.SessionNoteEntity
import com.gymapp.data.SetType
import com.gymapp.data.SystemAppClock
import com.gymapp.data.UsageLogger
import com.gymapp.data.UserPreferencesEntity
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity
import com.gymapp.data.WorkoutWithSets
import com.gymapp.data.defaultAppLanguage
import com.gymapp.domain.AdaptiveScheduler
import com.gymapp.domain.GoalEvaluator
import com.gymapp.domain.EquipmentKind
import com.gymapp.domain.ExerciseComparison
import com.gymapp.domain.DeloadSignals
import com.gymapp.domain.GoalProgress
import com.gymapp.domain.MissedDayPlanner
import com.gymapp.domain.MissedRoutineInfo
import com.gymapp.domain.MuscleWeeklyVolume
import com.gymapp.domain.OrderMemory
import com.gymapp.domain.OrderSuggestion
import com.gymapp.domain.SupersetEngine
import java.util.UUID
import com.gymapp.domain.ProgressionEngine
import com.gymapp.domain.ProgressionInput
import com.gymapp.domain.ProgressionTarget
import com.gymapp.domain.SetPerformance
import com.gymapp.domain.WarmupPlanner
import com.gymapp.domain.PrAchievement
import com.gymapp.domain.PrDetector
import com.gymapp.domain.RecoveryPlan
import com.gymapp.domain.RirHabit
import com.gymapp.domain.RirHabitDetector
import com.gymapp.domain.RirObservation
import com.gymapp.domain.RirPrefill
import com.gymapp.domain.RoutineCandidate
import com.gymapp.domain.RoutineDraftItem
import com.gymapp.domain.RoutineOrderer
import com.gymapp.domain.SessionOrder
import com.gymapp.domain.ShortSessionPlanner
import com.gymapp.domain.SubstitutionAdvice
import com.gymapp.domain.SubstitutionMemory
import com.gymapp.domain.SubstitutionRecord
import com.gymapp.domain.VolumeAdvice
import com.gymapp.domain.WeeklyVolumeAdvisor
import com.gymapp.domain.ScheduleEvaluation
import com.gymapp.domain.ScheduleStatus
import com.gymapp.domain.SessionComparison
import com.gymapp.domain.SessionVolumeSummary
import com.gymapp.domain.VolumeCalculator
import com.gymapp.domain.WorkoutMath
import com.gymapp.domain.recommendDropWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Entreno libre terminado que se puede guardar como rutina. */
data class FreeWorkoutSavePrompt(
    val workoutId: Long,
    val defaultName: String,
    val items: List<RoutineDraftItem>
)

/** Rutina modificada durante la sesión: ofrece actualizar la rutina original o dejarla igual. */
data class RoutineUpdatePrompt(
    val routineId: Long,
    val routineTitle: String,
    val exercises: List<Pair<Long, Int>>,
    val addedCount: Int,
    val removedCount: Int,
    val reordered: Boolean
)

data class GymUiState(
    val language: AppLanguage = defaultAppLanguage(),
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
    val restEndTimeMillis: Long = 0L,
    /** Próximo ejercicio de la superserie a enfocar al terminar el descanso (issue #33). */
    val restPendingNextExerciseId: Long? = null,
    /** Hábito de fallo por ejercicio, derivado del historial cerrado. */
    val rirHabits: Map<Long, RirHabit> = emptyMap(),
    /** Master switch encendido y al menos 3 ejercicios con hábito. */
    val globalRirHabitEnabled: Boolean = false,
    val pendingPreWorkoutCheckIn: Boolean = false,
    val weightModeMigrationVisible: Boolean = false,
    val previousSetsByExercise: Map<Long, List<WorkoutSetEntity>> = emptyMap(),
    val completedWorkouts: List<WorkoutWithSets> = emptyList(),
    val bestPrByExercise: Map<Long, Double> = emptyMap(),
    val sessionNotes: List<SessionNoteEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val goalProgressMap: Map<Long, GoalProgress> = emptyMap(),
    val recentPrAlert: PrAchievement? = null,
    val lastFinishedSummary: Pair<WorkoutEntity, SessionVolumeSummary>? = null,
    /** Prescripción vigente por ejercicio (WP1). */
    val prescriptions: Map<Long, ExercisePrescriptionEntity> = emptyMap(),
    /** Sugerencia de progresión para los ejercicios de la sesión activa. */
    val progressionTargets: Map<Long, ProgressionTarget> = emptyMap(),
    /** Sustituciones registradas (WP5). */
    val substitutions: List<ExerciseSubstitutionEntity> = emptyList(),
    /** Volumen semanal por músculo con avisos (WP8). */
    val weeklyVolumeAdvice: List<VolumeAdvice> = emptyList(),
    val deloadSignals: DeloadSignals? = null,
    val deloadSuggested: Boolean = false,
    /** Rutinas con sesión perdida esta semana y planes A/B/C (WP3). */
    val missedRoutineInfos: List<MissedRoutineInfo> = emptyList(),
    val missedDayPlans: List<RecoveryPlan> = emptyList(),
    val missedPromptVisible: Boolean = false,
    /** Sugerencia de guardar el orden real (WP4). */
    val orderSuggestion: OrderSuggestion? = null,
    /** Modo calentamiento: las series que se hagan ahora se cargan como calentamiento. */
    val warmupMode: Boolean = false,
    /** Si terminó un entreno libre, se ofrece guardarlo como rutina. */
    val freeWorkoutSavePrompt: FreeWorkoutSavePrompt? = null,
    /** Si modificó una rutina durante la sesión, se ofrece actualizarla. */
    val routineUpdatePrompt: RoutineUpdatePrompt? = null
)

/** CSV del orden manual del workout; null cuando está vacío (usar orden derivado). */
internal fun parseExerciseOrderCsv(csv: String?): List<Long>? {
    if (csv.isNullOrBlank()) return null
    return csv.split(',')
        .mapNotNull { it.trim().toLongOrNull() }
        .distinct()
        .takeIf { it.isNotEmpty() }
}

/**
 * CSV del orden al que hay que agregar el ejercicio recien insertado en la sesion.
 * null si el workout no tiene orden manual (la lista se deriva de las series).
 */
internal fun appendExerciseToOrderCsv(csv: String?, exerciseId: Long): String? {
    val order = parseExerciseOrderCsv(csv) ?: return null
    if (exerciseId in order) return csv
    return (order + exerciseId).joinToString(",")
}

class GymViewModel(
    private val dao: GymDao,
    private val database: GymDatabase,
    private val baseClock: AppClock = SystemAppClock(),
    private val appContext: Context? = null
) : ViewModel() {

    private val backupRepository = BackupRepository(database)
    private val _restRemainingSeconds = MutableStateFlow(0)
    private val _restTotalSeconds = MutableStateFlow(90)
    private val _restEndTimeMillis = MutableStateFlow(0L)
    private val _restPendingNextExerciseId = MutableStateFlow<Long?>(null)
    private val _recentPrAlert = MutableStateFlow<PrAchievement?>(null)
    private val _lastFinishedSummary = MutableStateFlow<Pair<WorkoutEntity, SessionVolumeSummary>?>(null)
    private val _orderSuggestion = MutableStateFlow<OrderSuggestion?>(null)
    private val _warmupMode = MutableStateFlow(false)
    private val _freeWorkoutSavePrompt = MutableStateFlow<FreeWorkoutSavePrompt?>(null)
    private val _routineUpdatePrompt = MutableStateFlow<RoutineUpdatePrompt?>(null)
    private val _pendingPreWorkoutCheckIn = MutableStateFlow(false)
    private var restJob: Job? = null
    private var restNetAdjustmentInSession = 0
    private var restAdjustedCount = 0
    private var restStartedAtMillis = 0L
    private var restPlannedSeconds = 0

    init {
        RestTimerBridge.onSkip = { skipRestTimer("user_skip_notification") }
        RestTimerBridge.onAdjust = { delta -> adjustRestTimer(delta, source = "notification") }
        RestTimerBridge.onCompleteSet = { completeNextUncompletedSetFromLockscreen() }
        restoreRestTimerIfPending()
    }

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
        val activeSets: List<WorkoutSetEntity>,
        val prescriptions: List<ExercisePrescriptionEntity>,
        val substitutions: List<ExerciseSubstitutionEntity>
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
        activeSetsFlow,
        dao.observePrescriptions(),
        dao.observeSubstitutions()
    ) { v ->
        @Suppress("UNCHECKED_CAST")
        CoreSnapshot(
            exercises = v[0] as List<ExerciseEntity>,
            routines = v[1] as List<RoutineEntity>,
            routineExercises = v[2] as List<RoutineExerciseEntity>,
            completed = v[3] as List<WorkoutEntity>,
            allSets = v[4] as List<WorkoutSetEntity>,
            activeWorkout = v[5] as WorkoutEntity?,
            activeSets = v[6] as List<WorkoutSetEntity>,
            prescriptions = v[7] as List<ExercisePrescriptionEntity>,
            substitutions = v[8] as List<ExerciseSubstitutionEntity>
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
        combine(
            _restRemainingSeconds,
            _restTotalSeconds,
            _restEndTimeMillis,
            _recentPrAlert,
            _lastFinishedSummary
        ) { restRem, restTot, restEnd, prAlert, finishedSummary ->
            listOf<Any?>(restRem, restTot, restEnd, prAlert, finishedSummary)
        },
        combine(
            _orderSuggestion,
            _warmupMode,
            _freeWorkoutSavePrompt,
            _pendingPreWorkoutCheckIn,
            _routineUpdatePrompt
        ) { orderSuggestion, warmupMode, freeWorkoutPrompt, checkIn, routineUpdatePrompt ->
            listOf<Any?>(orderSuggestion, warmupMode, freeWorkoutPrompt, checkIn, routineUpdatePrompt)
        },
        _restPendingNextExerciseId
    ) { a, b, restNextExerciseId -> a + b + listOf<Any?>(restNextExerciseId) }

    val uiState: StateFlow<GymUiState> = combine(
        coreFlow,
        domainFlow,
        transientFlow
    ) { core, dom, transient ->
        val restRemaining = transient[0] as Int
        val restTotal = transient[1] as Int
        val restEnd = transient[2] as Long
        val prAlert = transient[3] as PrAchievement?
        @Suppress("UNCHECKED_CAST")
        val finishedSummary = transient[4] as Pair<WorkoutEntity, SessionVolumeSummary>?
        val orderSuggestion = transient[5] as OrderSuggestion?
        val warmupMode = transient[6] as Boolean
        val freeWorkoutSavePrompt = transient[7] as FreeWorkoutSavePrompt?
        val pendingCheckIn = transient[8] as Boolean
        val routineUpdatePrompt = transient[9] as RoutineUpdatePrompt?
        val restPendingNextExerciseId = transient[10] as Long?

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
            overrides = dom.overrides,
            trackingStartEpochDay = prefs.trackingStartEpochDay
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

        val prescriptions = core.prescriptions.associateBy { it.exerciseId }
        val progressionTargets = if (core.activeWorkout == null || !prefs.progressionSuggestionsEnabled) {
            emptyMap()
        } else {
            core.activeSets.map { it.exerciseId }.distinct().mapNotNull { exerciseId ->
                val exercise = exerciseMap[exerciseId] ?: return@mapNotNull null
                val stored = prescriptions[exerciseId]
                val planned = stored?.let { ProgressionTarget(it.weightKg, it.repsMin, it.repsMax, it.rirTarget) }
                    ?: ProgressionEngine.suggestion(
                        ProgressionInput(
                            lastWorkingSets = performedWorkingSets(previousByExercise[exerciseId].orEmpty())
                                .map { SetPerformance(it.weightKg, it.reps, it.rir) },
                            previousTarget = null,
                            isCompound = exercise.isCompound(),
                            equipment = equipmentKindFor(exercise),
                            barWeightKg = barWeightFor(prefs, exercise),
                            incrementKg = incrementFor(prefs, exercise),
                            isSmallMuscle = VolumeCalculator.resolvePrimaryMuscles(exercise).any { it.isSmall },
                            recommendRirToFailure = prefs.recommendRirToFailure,
                            recommendSmallMuscleDropWeight = prefs.recommendSmallMuscleDropWeight
                        )
                    )
                // Issues #30/#32/#71: con series hechas hoy la sugerencia sale de lo real,
                // ajustando peso hacia abajo si falló o cayó por debajo de sus reps habituales.
                val doneToday = performedWorkingSets(
                    core.activeSets.filter { it.exerciseId == exerciseId }
                ).sortedBy { it.setNumber }
                val historicalSets = completedWorkouts.asSequence()
                    .flatMap { it.sets.asSequence() }
                    .filter {
                        it.exerciseId == exerciseId &&
                            it.isCompleted &&
                            it.isWorkingSet() &&
                            !it.isDropSet() &&
                            it.weightKg > 0.0 &&
                            it.reps > 0
                    }
                    .take(30)
                    .map { SetPerformance(it.weightKg, it.reps, WorkoutMath.effectiveRir(it)) }
                    .toList()
                val target = planned?.let { plan ->
                    if (doneToday.isEmpty()) {
                        plan
                    } else {
                        ProgressionEngine.inSessionTarget(
                            planned = plan,
                            performedSets = doneToday.map { SetPerformance(it.weightKg, it.reps, WorkoutMath.effectiveRir(it)) },
                            historicalWorkingSets = historicalSets,
                            isCompound = exercise.isCompound(),
                            equipment = equipmentKindFor(exercise),
                            incrementKg = incrementFor(prefs, exercise),
                            barWeightKg = barWeightFor(prefs, exercise)
                        )
                    }
                }
                target?.let { exerciseId to it }
            }.toMap()
        }

        // --- Volumen semanal (WP8) y deload sistémico ---
        val weekStartEpoch = logicalToday.toEpochDay() - 6
        val directSetsByMuscle = mutableMapOf<com.gymapp.data.MuscleGroup, Double>()
        val fractionalSetsByMuscle = mutableMapOf<com.gymapp.data.MuscleGroup, Double>()
        for (session in completedWorkouts) {
            if (session.workout.logicalEpochDay < weekStartEpoch) continue
            for (set in session.sets) {
                if (!set.isCompleted || !set.isWorkingSet()) continue
                val exercise = exerciseMap[set.exerciseId] ?: continue
                for (muscle in VolumeCalculator.resolvePrimaryMuscles(exercise)) {
                    directSetsByMuscle[muscle] = (directSetsByMuscle[muscle] ?: 0.0) + 1.0
                }
                for (muscle in exercise.secondaryMuscleList()) {
                    fractionalSetsByMuscle[muscle] = (fractionalSetsByMuscle[muscle] ?: 0.0) + 1.0
                }
            }
        }
        val weeklyVolumeAdvice = (directSetsByMuscle.keys + fractionalSetsByMuscle.keys)
            .sortedBy { it.name }
            .map { muscle ->
                MuscleWeeklyVolume(
                    muscle = muscle.label(prefs.language),
                    directSets = directSetsByMuscle[muscle] ?: 0.0,
                    fractionalSets = fractionalSetsByMuscle[muscle] ?: 0.0
                )
            }
            .let { WeeklyVolumeAdvisor.advise(it) }
        val hasJointPain = dom.notes.any { note ->
            note.logicalEpochDay >= weekStartEpoch &&
                SessionContextTag.PAIN_INJURY in SessionContextTag.parseCsv(note.tagsCsv)
        }
        val deloadSignals = DeloadSignals(
            consecutiveFloorFailures = core.prescriptions.count { it.failedFloorLastSession },
            sessionsWithoutProgress = core.prescriptions.maxOfOrNull { it.stagnantSessions } ?: 0,
            repsDropping = false,
            rirLow = false,
            jointPain = hasJointPain
        )
        val deloadSuggested = WeeklyVolumeAdvisor.shouldDeload(deloadSignals)

        // --- Día perdido (WP3) ---
        val missedRoutineInfos = scheduleEvaluation.missedSlots
            .map { it.routineId }
            .distinct()
            .mapNotNull { routineId ->
                val routine = routinesWithExercises.firstOrNull { it.routine.id == routineId }
                    ?: return@mapNotNull null
                MissedRoutineInfo(
                    routineId = routineId,
                    name = routine.routine.name,
                    compoundExerciseIds = routine.items.mapNotNull { item ->
                        exerciseMap[item.exerciseId]?.takeIf { it.isCompound() }?.id
                    },
                    muscleGroups = routine.exercises
                        .flatMap { VolumeCalculator.resolvePrimaryMuscles(it) }
                        .map { it.label(prefs.language) }
                        .toSet()
                )
            }
        val missedDayPlans = if (missedRoutineInfos.isEmpty()) {
            emptyList()
        } else {
            MissedDayPlanner.plan(missedRoutineInfos, scheduleEvaluation.remainingOpenDaysCount, 60)
        }
        val missedPromptVisible = missedRoutineInfos.isNotEmpty() &&
            core.activeWorkout == null &&
            (prefs.trackingStartEpochDay > 0L || completedWorkouts.isNotEmpty()) &&
            prefs.missedPromptDismissedEpochDay != logicalToday.toEpochDay()

        val rirObservations = completedWorkouts.asReversed().flatMap { session ->
            session.sets.filter { it.isCompleted }.map { set ->
                RirObservation(
                    exerciseId = set.exerciseId,
                    workoutId = session.workout.id,
                    orderKey = set.id,
                    weightKg = set.weightKg,
                    reps = set.reps,
                    rir = set.rir,
                    reachedFailure = set.reachedFailure,
                    isDrop = set.isDropSet(),
                    isWarmup = !set.isWorkingSet()
                )
            }
        }
        val rirHabits = rirObservations.groupBy { it.exerciseId }
            .mapValues { (_, observations) -> RirHabitDetector.evaluate(observations) }
        val globalRirHabitEnabled = prefs.autoRirFailure &&
            RirHabitDetector.globalEnabled(rirHabits.values)
        val hasLoggedWeights = completedWorkouts.any { w -> w.sets.any { it.isCompleted && it.weightKg > 0.0 } }
        val weightModeMigrationVisible = !prefs.weightModeMigrationPrompted && hasLoggedWeights && prefs.onboardingCompleted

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
            sessionOrder = SessionComparison.sessionOrder(
                core.activeSets,
                parseExerciseOrderCsv(core.activeWorkout?.exerciseOrderCsv)
            ),
            sessionComparisonByExercise = sessionComparisonByExercise,
            lastRoutineSession = lastRoutineSession,
            restRemainingSeconds = restRemaining,
            restTotalSeconds = restTotal,
            restEndTimeMillis = restEnd,
            restPendingNextExerciseId = restPendingNextExerciseId,
            rirHabits = rirHabits,
            globalRirHabitEnabled = globalRirHabitEnabled,
            // Se muestra apenas se pide arrancar: esperar la carga de la DB retrasaba la hoja
            // y la interaccion del usuario (o de un E2E) podia caer en la card de atras.
            pendingPreWorkoutCheckIn = pendingCheckIn,
            weightModeMigrationVisible = weightModeMigrationVisible,
            previousSetsByExercise = previousByExercise,
            completedWorkouts = completedWorkouts,
            bestPrByExercise = bestPrByExercise,
            sessionNotes = dom.notes,
            goals = dom.goals,
            goalProgressMap = goalProgressMap,
            recentPrAlert = prAlert,
            lastFinishedSummary = finishedSummary,
            prescriptions = prescriptions,
            progressionTargets = progressionTargets,
            substitutions = core.substitutions,
            weeklyVolumeAdvice = weeklyVolumeAdvice,
            deloadSignals = deloadSignals,
            deloadSuggested = deloadSuggested,
            missedRoutineInfos = missedRoutineInfos,
            missedDayPlans = missedDayPlans,
            missedPromptVisible = missedPromptVisible,
            orderSuggestion = orderSuggestion,
            warmupMode = warmupMode,
            freeWorkoutSavePrompt = freeWorkoutSavePrompt,
            routineUpdatePrompt = routineUpdatePrompt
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
            val todayEpoch = currentLogicalClock().todayEpochDay()
            dao.upsertPreferences(
                current.copy(
                    language = language,
                    openDaysMask = openDaysMask,
                    onboardingCompleted = true,
                    trackingStartEpochDay = if (current.trackingStartEpochDay > 0L) current.trackingStartEpochDay else todayEpoch
                )
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        UsageLogger.log(appContext, "settings_change", "key=language val=${language.name}")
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


    fun setAutoAdvanceOnComplete(enabled: Boolean) {
        updatePreferences { it.copy(autoAdvanceOnComplete = enabled) }
    }

    fun setRememberWarmupSets(enabled: Boolean) {
        updatePreferences { it.copy(rememberWarmupSets = enabled) }
    }

    /**
     * Apagado: no se crean series de calentamiento ni rampa automática al iniciar sesión.
     * Además limpia la sesión en curso: borra los calentamientos pendientes y apaga el modo
     * calentamiento. Los calentamientos ya completados quedan como historial.
     */
    fun setLogWarmupSets(enabled: Boolean) {
        updatePreferences { it.copy(logWarmupSets = enabled) }
        if (!enabled) {
            _warmupMode.value = false
            val workoutId = uiState.value.activeWorkout?.id
            if (workoutId != null) {
                viewModelScope.launch { dao.deletePendingWarmupSets(workoutId) }
            }
        }
    }

    fun setProgressionSuggestionsEnabled(enabled: Boolean) {
        updatePreferences { it.copy(progressionSuggestionsEnabled = enabled) }
    }

    fun setAutoWarmupPercent(enabled: Boolean) {
        updatePreferences { it.copy(autoWarmupPercent = enabled) }
    }

    fun setBarWeightKg(value: Double) {
        updatePreferences { it.copy(barWeightKg = value.coerceIn(0.0, 50.0)) }
    }

    fun setIncrementBarKg(value: Double) {
        updatePreferences { it.copy(incrementBarKg = value.coerceIn(0.5, 20.0)) }
    }

    fun setIncrementDumbbellKg(value: Double) {
        updatePreferences { it.copy(incrementDumbbellKg = value.coerceIn(0.5, 20.0)) }
    }

    fun setIncrementMachineKg(value: Double) {
        updatePreferences { it.copy(incrementMachineKg = value.coerceIn(0.5, 20.0)) }
    }

    fun setDefaultCablePlateKg(value: Double) {
        updatePreferences { it.copy(defaultCablePlateKg = value.coerceIn(1.0, 25.0)) }
    }

    fun setDefaultRestSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(30, 300)
        UsageLogger.log(appContext, "settings_change", "key=defaultRest val=${clamped}s")
        updatePreferences { it.copy(defaultRestSeconds = clamped) }
    }

    fun setSupersetRestSeconds(seconds: Int?) {
        val clamped = seconds?.coerceIn(30, 300)
        UsageLogger.log(appContext, "settings_change", "key=supersetRest val=${clamped ?: "auto"}")
        updatePreferences { it.copy(supersetRestSeconds = clamped) }
    }

    fun setAutoRirFailure(enabled: Boolean) {
        updatePreferences { it.copy(autoRirFailure = enabled) }
    }

    fun setRecommendRirToFailure(enabled: Boolean) {
        updatePreferences { it.copy(recommendRirToFailure = enabled) }
    }

    fun setRecommendSmallMuscleDropWeight(enabled: Boolean) {
        updatePreferences { it.copy(recommendSmallMuscleDropWeight = enabled) }
    }

    fun setExerciseLoadMode(exerciseId: Long, variant: com.gymapp.domain.LoadVariant) {
        viewModelScope.launch {
            dao.updateExerciseLoadMode(exerciseId, variant.name)
        }
    }

    fun dismissPreWorkoutCheckIn() {
        _pendingPreWorkoutCheckIn.value = false
    }

    fun submitPreWorkoutCheckIn(drankCoffee: Boolean, wellRested: Boolean) {
        val workout = uiState.value.activeWorkout
        _pendingPreWorkoutCheckIn.value = false
        val tags = buildList {
            if (drankCoffee) add(SessionContextTag.CAFFEINE)
            if (wellRested) add(SessionContextTag.WELL_RESTED) else add(SessionContextTag.POOR_SLEEP)
        }
        if (tags.isEmpty()) return
        val clock = currentLogicalClock()
        viewModelScope.launch {
            dao.upsertSessionNote(
                SessionNoteEntity(
                    workoutId = workout?.id,
                    logicalEpochDay = workout?.logicalEpochDay ?: clock.todayEpochDay(),
                    tagsCsv = SessionContextTag.toCsv(tags),
                    customText = "",
                    createdAt = clock.nowMillis()
                )
            )
        }
    }

    fun applyWeightModeMigration(
        dumbbellVariant: com.gymapp.domain.LoadVariant,
        barbellVariant: com.gymapp.domain.LoadVariant,
        cableVariant: com.gymapp.domain.LoadVariant,
        cablePlateKg: Double
    ) {
        viewModelScope.launch {
            val prefs = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            val updatedPrefs = prefs.copy(
                defaultCablePlateKg = cablePlateKg.coerceIn(1.0, 25.0),
                weightModeMigrationPrompted = true
            )
            dao.upsertPreferences(updatedPrefs)
            val state = uiState.value
            val toUpdate = mutableListOf<WorkoutSetEntity>()
            for (session in state.completedWorkouts) {
                for (set in session.sets) {
                    if (set.weightKg <= 0.0) continue
                    val ex = state.exerciseMap[set.exerciseId] ?: continue
                    val variant = when (equipmentKindFor(ex)) {
                        EquipmentKind.DUMBBELL -> dumbbellVariant
                        EquipmentKind.BARBELL -> barbellVariant
                        EquipmentKind.MACHINE_CABLE -> if (ex.equipmentEn.equals("Cable", ignoreCase = true)) cableVariant else null
                        else -> null
                    } ?: continue
                    val converted = WorkoutMath.toTotalKg(set.weightKg, variant, updatedPrefs.barWeightKg, updatedPrefs.defaultCablePlateKg)
                    if (converted != set.weightKg) {
                        toUpdate.add(set.copy(weightKg = converted))
                    }
                }
            }
            if (toUpdate.isNotEmpty()) {
                dao.updateSets(toUpdate)
            }
            for (ex in state.exercises) {
                val chosen = when (equipmentKindFor(ex)) {
                    EquipmentKind.DUMBBELL -> dumbbellVariant
                    EquipmentKind.BARBELL -> barbellVariant
                    EquipmentKind.MACHINE_CABLE -> if (ex.equipmentEn.equals("Cable", ignoreCase = true)) cableVariant else null
                    else -> null
                }
                if (chosen != null && ex.lastLoadMode.isBlank()) {
                    dao.updateExerciseLoadMode(ex.id, chosen.name)
                }
            }
        }
    }

    // --- Backup (WP9) ---

    fun exportBackup(onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { backupRepository.exportJson() }
            UsageLogger.log(appContext, "backup_export", "ok=${res.isSuccess} err=${res.exceptionOrNull()?.message.orEmpty()}")
            onResult(res)
        }
    }

    fun importBackup(json: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { backupRepository.importJson(json) }
            UsageLogger.log(appContext, "backup_import", "ok=${res.isSuccess} err=${res.exceptionOrNull()?.message.orEmpty()}")
            onResult(res)
        }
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

    /** Editar nombre y ejercicios conservando el id (el historial y las comparaciones siguen). */
    fun updateRoutine(routineId: Long, name: String, items: List<RoutineDraftItem>) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || items.isEmpty()) return
        viewModelScope.launch {
            dao.updateRoutineName(routineId, cleanName)
            dao.replaceRoutineExercises(routineId, RoutineOrderer.toRoutineExerciseEntities(routineId, items))
        }
    }

    /** Deja la rutina sin ejercicios para volver a armarla; las sesiones viejas no se tocan. */
    fun clearRoutine(routineId: Long) {
        viewModelScope.launch {
            dao.replaceRoutineExercises(routineId, emptyList())
        }
    }

    /**
     * Variante de un grupo con N días (semana con feriado): reusa las rutinas del grupo en orden
     * sobre los primeros N días abiertos. Queda como grupo inactivo para activarlo cuando haga falta.
     */
    fun createGroupVariant(sourceGroupId: Long, days: Int) {
        viewModelScope.launch {
            val state = uiState.value
            val source = state.routineGroups.firstOrNull { it.group.id == sourceGroupId } ?: return@launch
            val routines = source.slots.sortedBy { it.dayOfWeekIso }
                .mapNotNull { it.routineId }
                .distinct()
            if (routines.isEmpty()) return@launch
            val targetDays = days.coerceIn(1, 7)
            val openDays = (1..7).filter { state.preferences.isGymOpenOn(it) }.ifEmpty { (1..7).toList() }
            val chosenDays = openDays.take(targetDays)
            if (chosenDays.isEmpty()) return@launch
            val slots = chosenDays.mapIndexed { index, day ->
                RoutineGroupSlotEntity(
                    groupId = 0,
                    dayOfWeekIso = day,
                    routineId = routines[index % routines.size]
                )
            }
            dao.saveRoutineGroupWithSlots(
                group = RoutineGroupEntity(
                    name = source.group.name + " · ${targetDays}d",
                    description = source.group.description,
                    targetDaysPerWeek = chosenDays.size
                ),
                slots = slots
            )
        }
    }

    // --- Workouts & Sets ---

    fun startEmptyWorkout() {
        _warmupMode.value = false
        _pendingPreWorkoutCheckIn.value = true
        UsageLogger.log(appContext, "workout_start", "type=free")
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
        _pendingPreWorkoutCheckIn.value = true
        UsageLogger.log(appContext, "workout_start", "type=routine routineId=$routineId")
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
            val prefs = uiState.value.preferences
            val prescriptions = uiState.value.prescriptions
            val setsToInsert = mutableListOf<WorkoutSetEntity>()
            val warmedSlots = mutableSetOf<String>()
            val defaultRir = learnedRir()
            _warmupMode.value = false
            for (exercise in routine.exercises) {
                val item = itemsByExercise[exercise.id]
                val prevSets = dao.getPreviousWorkoutSets(exercise.id, workoutId)
                val (workingCount, plannedWarmups) = WorkoutMath.plannedSetCounts(
                    defaultSets = item?.defaultSets ?: 3,
                    routineWarmupSets = item?.warmupSets ?: 0,
                    previousSets = prevSets,
                    rememberWarmups = prefs.rememberWarmupSets
                )
                // Preferencia global: sin anotación de calentamientos no se crea ninguna serie WARMUP.
                val warmupCount = if (prefs.logWarmupSets) plannedWarmups else 0
                val prevWarmups = prevSets.filter { !it.isWorkingSet() }
                val prevWorking = prevSets.filter { it.isWorkingSet() }
                val effectiveWorking = if (prefs.deloadPending) maxOf(1, workingCount / 2) else workingCount
                val equipment = equipmentKindFor(exercise)
                val storedTarget = prescriptions[exercise.id]?.let {
                    ProgressionTarget(it.weightKg, it.repsMin, it.repsMax, it.rirTarget)
                }
                val performed = performedWorkingSets(prevSets)
                val suggestion = storedTarget ?: ProgressionEngine.suggestion(
                    ProgressionInput(
                        lastWorkingSets = performed.map { SetPerformance(it.weightKg, it.reps, it.rir) },
                        previousTarget = null,
                        isCompound = exercise.isCompound(),
                        equipment = equipment,
                        barWeightKg = barWeightFor(prefs, exercise),
                        incrementKg = incrementFor(prefs, exercise)
                    )
                )
                val workingWeight = suggestion?.weightKg?.takeIf { it > 0.0 }
                    ?: performed.maxOfOrNull { it.weightKg } ?: 0.0

                // WP2: rampa por % del peso de trabajo cuando no hay calentamientos recordados.
                val autoWarmups = if (prefs.logWarmupSets && prefs.rememberWarmupSets && prefs.autoWarmupPercent &&
                    warmupCount == 0 && prevWarmups.isEmpty() && workingWeight > 0.0 &&
                    (exercise.slot.isEmpty() || exercise.slot !in warmedSlots)
                ) {
                    WarmupPlanner.plan(
                        workingWeightKg = workingWeight,
                        isCompound = exercise.isCompound(),
                        isBarbell = equipment == EquipmentKind.BARBELL,
                        barWeightKg = barWeightFor(prefs, exercise),
                        incrementKg = incrementFor(prefs, exercise)
                    )
                } else {
                    emptyList()
                }
                if (autoWarmups.isNotEmpty() && exercise.slot.isNotEmpty()) warmedSlots += exercise.slot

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
                            setType = SetType.WARMUP.name,
                            supersetGroupId = item?.supersetGroupId
                        )
                    )
                }
                for (warmup in autoWarmups) {
                    setsToInsert.add(
                        WorkoutSetEntity(
                            workoutId = workoutId,
                            exerciseId = exercise.id,
                            setNumber = ++setNumber,
                            weightKg = warmup.weightKg,
                            reps = warmup.reps,
                            isWarmup = true,
                            setType = SetType.WARMUP.name,
                            supersetGroupId = item?.supersetGroupId
                        )
                    )
                }
                val prefill = rirPrefillFor(exercise.id)
                for (i in 0 until effectiveWorking) {
                    // Sin autocompletar valores reales: la card muestra el peso/reps de la sesión
                    // anterior como texto gris (placeholder) para no confirmarlos sin querer.
                    setsToInsert.add(
                        WorkoutSetEntity(
                            workoutId = workoutId,
                            exerciseId = exercise.id,
                            setNumber = ++setNumber,
                            weightKg = 0.0,
                            reps = 0,
                            rir = prefill?.rir ?: item?.targetRir ?: defaultRir,
                            reachedFailure = prefill?.reachedFailure ?: false,
                            supersetGroupId = item?.supersetGroupId
                        )
                    )
                }
            }
            if (setsToInsert.isNotEmpty()) {
                dao.insertSets(setsToInsert)
            }
            if (prefs.deloadPending) {
                dao.getPreferencesOnce()?.let { dao.upsertPreferences(it.copy(deloadPending = false)) }
            }
        }
    }

    /**
     * Agrega un ejercicio a mitad de sesión con series efectivas nuevas en 0/0.
     * No copia peso/reps de la sesión anterior: sólo cuenta las series efectivas existentes
     * para numerar y usa la cantidad planificada de la rutina (default 3).
     */
    fun addExerciseToActiveWorkout(exerciseId: Long) {
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val existing = uiState.value.activeSets.filter { it.exerciseId == exerciseId }
            val existingWorking = existing.count { it.isWorkingSet() }
            val planned = uiState.value.routines
                .firstOrNull { it.routine.id == workout.routineId }
                ?.items
                ?.firstOrNull { it.exerciseId == exerciseId }
                ?.defaultSets
                ?.takeIf { it > 0 }
                ?: 3
            // Ejercicio nuevo en la sesión: la cantidad planificada. Ya presente: una serie más.
            val toCreate = if (existing.isEmpty()) planned.coerceIn(1, 8) else 1
            val prefill = rirPrefillFor(exerciseId)
            val rir = prefill?.rir ?: learnedRir()
            val supersetGroupId = existing.firstNotNullOfOrNull { it.supersetGroupId }
            val newSets = (1..toCreate).map { offset ->
                WorkoutSetEntity(
                    workoutId = workout.id,
                    exerciseId = exerciseId,
                    setNumber = existingWorking + offset,
                    weightKg = 0.0,
                    reps = 0,
                    rir = rir,
                    reachedFailure = prefill?.reachedFailure ?: false,
                    supersetGroupId = supersetGroupId
                )
            }
            dao.insertSets(newSets)
            // El orden manual persistido alimenta la lista de la sesion: sin actualizarlo el
            // ejercicio insertado no aparece en el carrusel aunque sus series existan.
            appendExerciseToOrderCsv(workout.exerciseOrderCsv, exerciseId)?.let { nuevoOrden ->
                dao.updateWorkoutExerciseOrder(workout.id, nuevoOrden)
            }
        }
    }

    fun replaceExerciseInActiveWorkout(oldExerciseId: Long, newExerciseId: Long) {
        if (oldExerciseId == newExerciseId) return
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val existingOld = uiState.value.activeSets.filter { it.exerciseId == oldExerciseId }
            val uncompleted = existingOld.filter { !it.isCompleted }
            val prefill = rirPrefillFor(newExerciseId)
            val newRir = prefill?.rir ?: learnedRir()
            if (uncompleted.isNotEmpty()) {
                val prevNew = dao.getPreviousWorkoutSets(newExerciseId, workout.id)
                uncompleted.sortedBy { it.setNumber }.forEach { set ->
                    dao.updateSet(
                        set.copy(
                            exerciseId = newExerciseId,
                            replacedFromExerciseId = oldExerciseId,
                            weightKg = 0.0,
                            reps = 0,
                            rir = newRir,
                            reachedFailure = prefill?.reachedFailure ?: false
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
                        weightKg = 0.0,
                        reps = 0,
                        rir = newRir,
                        reachedFailure = prefill?.reachedFailure ?: false,
                        replacedFromExerciseId = oldExerciseId
                    )
                }
                dao.insertSets(newSets)
            }
            dao.insertSubstitution(
                ExerciseSubstitutionEntity(
                    fromExerciseId = oldExerciseId,
                    toExerciseId = newExerciseId,
                    atMillis = currentLogicalClock().nowMillis(),
                    completedSets = uiState.value.activeSets.count { it.exerciseId == newExerciseId && it.isCompleted }
                )
            )
        }
    }

    /**
     * Mueve un ejercicio del carrusel a [toIndex] y guarda el orden manual en el workout activo.
     * Índice inválido o ejercicio ausente: no hace nada. Nunca duplica ids.
     */
    fun reorderSessionExercise(exerciseId: Long, toIndex: Int) {
        val workout = uiState.value.activeWorkout ?: return
        val currentOrder = uiState.value.sessionOrder
        if (exerciseId !in currentOrder) return
        if (toIndex !in currentOrder.indices) return
        val reordered = currentOrder.toMutableList().apply {
            remove(exerciseId)
            add(toIndex.coerceIn(0, size), exerciseId)
        }
        if (reordered == currentOrder) return
        viewModelScope.launch {
            dao.updateWorkoutExerciseOrder(workout.id, reordered.joinToString(","))
        }
    }

    /** Agrega una serie al final; [warmup] la crea como calentamiento (sin descanso). */
    fun addSet(exerciseId: Long, warmup: Boolean = false) {
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val existing = uiState.value.activeSets.filter { it.exerciseId == exerciseId }
            val existingGroupId = existing.firstNotNullOfOrNull { it.supersetGroupId }
            // Sin anotación de calentamientos la serie pedida como warmup se crea efectiva.
            val createWarmup = warmup && uiState.value.preferences.logWarmupSets
            val prefill = if (createWarmup) null else rirPrefillFor(exerciseId)
            dao.insertSet(
                WorkoutSetEntity(
                    workoutId = workout.id,
                    exerciseId = exerciseId,
                    setNumber = WorkoutMath.nextSetNumber(existing),
                    weightKg = 0.0,
                    reps = 0,
                    isWarmup = createWarmup,
                    setType = if (createWarmup) SetType.WARMUP.name else SetType.WORKING.name,
                    rir = if (createWarmup) null else prefill?.rir ?: learnedRir(),
                    reachedFailure = prefill?.reachedFailure ?: false,
                    supersetGroupId = existingGroupId
                )
            )
        }
    }

    /**
     * Agrega un drop al final de la cadena del padre: misma serie, un escalón más de peso.
     * Sin peso manual se recomienda el 90% del padre/drop anterior redondeado al equipo.
     */
    fun addDropSet(
        exerciseId: Long,
        parentSet: WorkoutSetEntity? = null,
        weightKg: Double? = null,
        onInserted: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val exercise = uiState.value.exerciseMap[exerciseId] ?: return@launch
            val exerciseSets = uiState.value.activeSets.filter { it.exerciseId == exerciseId }
            val parent = parentSet
                ?: exerciseSets
                    .sortedBy { it.id }
                    .firstOrNull { it.isWorkingSet() && !it.isDropSet() && it.weightKg > 0.0 }
                ?: return@launch
            val groupId = parent.dropGroupId?.takeIf { it.isNotBlank() }
                ?: "drop_${UUID.randomUUID().toString().take(8)}"
            val groupMax = exerciseSets
                .filter { it.dropGroupId == groupId }
                .maxOfOrNull { it.dropIndex } ?: 0
            val prefs = uiState.value.preferences
            val chosenWeight = weightKg?.takeIf { it > 0.0 }
                ?: recommendDropWeight(
                    parentWeightKg = parent.weightKg,
                    equipment = equipmentKindFor(exercise),
                    incrementKg = incrementFor(prefs, exercise),
                    barWeightKg = barWeightFor(prefs, exercise)
                )
            val id = dao.insertSet(
                WorkoutSetEntity(
                    workoutId = workout.id,
                    exerciseId = exerciseId,
                    setNumber = parent.setNumber,
                    weightKg = chosenWeight,
                    reps = 0,
                    rir = learnedRir(),
                    setType = SetType.WORKING.name,
                    dropGroupId = groupId,
                    dropIndex = groupMax + 1,
                    supersetGroupId = parent.supersetGroupId
                )
            )
            onInserted(id)
        }
    }

    /** Peso total recomendado para un drop del padre indicado (para precargar el diálogo). */
    fun recommendDropWeightKg(exerciseId: Long, parentWeightKg: Double): Double? {
        val exercise = uiState.value.exerciseMap[exerciseId] ?: return null
        val prefs = uiState.value.preferences
        return recommendDropWeight(
            parentWeightKg = parentWeightKg,
            equipment = equipmentKindFor(exercise),
            incrementKg = incrementFor(prefs, exercise),
            barWeightKg = barWeightFor(prefs, exercise)
        )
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
            // Un drop suma volumen pero no dispara PR propio: hereda la serie padre.
            if (nextCompleted && updated.isWorkingSet() && !updated.isDropSet()) {
                val priorSets = uiState.value.completedWorkouts.flatMap { it.sets } +
                    uiState.value.activeSets.filter { it.id != updated.id && it.isCompleted }
                val pr = PrDetector.evaluateSet(updated, priorSets)
                if (pr != null) {
                    _recentPrAlert.value = pr
                }
            }
        }
        var triggeredRestSecs: Int? = null
        // Completar un drop no abre descanso ni cierra la ronda de superserie: sigue el usuario.
        // Los calentamientos sí abren descanso: el usuario también descansa entre aproximaciones.
        if (nextCompleted && !updated.isDropSet()) {
            val step = SupersetEngine.nextStepAfterSet(
                activeSets = uiState.value.activeSets,
                completedSet = updated,
                orderedExerciseIds = uiState.value.sessionOrder
            )
            if (step.shouldStartRest) {
                val restSecs = if (updated.supersetGroupId != null) {
                    uiState.value.preferences.effectiveSupersetRestSeconds()
                } else {
                    restSecondsFor(set.exerciseId)
                }
                triggeredRestSecs = restSecs
                // Issue #33: si la ronda cerró en superserie, el descanso recuerda a qué ejercicio volver.
                val nextInGroup = step.nextExerciseId.takeIf { updated.supersetGroupId != null }
                startRestTimer(restSecs, source = "auto_after_set", nextExerciseIdInGroup = nextInGroup)
            }
        }
        UsageLogger.log(
            appContext,
            "set_toggle",
            "exId=${set.exerciseId} set=${set.setNumber} done=$nextCompleted working=${updated.isWorkingSet()} ss=${updated.supersetGroupId != null} rest=${triggeredRestSecs ?: 0}s"
        )
    }

    /** Agrupa 2 o 3 ejercicios de la sesión en una superserie; agrega los que falten y opcionalmente guarda en rutina. */
    fun createSuperset(exerciseIds: List<Long>, saveToRoutine: Boolean) {
        val uniqueIds = exerciseIds.distinct().take(3)
        if (uniqueIds.size < 2) return
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val groupId = "ss_${UUID.randomUUID().toString().take(8)}"
            val existingSets = uiState.value.activeSets
            val targetWorkingSets = uniqueIds
                .mapNotNull { id -> existingSets.count { it.exerciseId == id && it.isWorkingSet() }.takeIf { it > 0 } }
                .firstOrNull() ?: 3

            val toUpdate = mutableListOf<WorkoutSetEntity>()
            val toInsert = mutableListOf<WorkoutSetEntity>()
            uniqueIds.forEach { exId ->
                val exSets = existingSets.filter { it.exerciseId == exId }
                if (exSets.isEmpty()) {
                    val prefill = rirPrefillFor(exId)
                    for (i in 1..targetWorkingSets) {
                        toInsert.add(
                            WorkoutSetEntity(
                                workoutId = workout.id,
                                exerciseId = exId,
                                setNumber = i,
                                rir = prefill?.rir ?: learnedRir(),
                                reachedFailure = prefill?.reachedFailure ?: false,
                                supersetGroupId = groupId
                            )
                        )
                    }
                } else {
                    // Sólo se etiquetan las series pendientes: no se reescribe historia ya completada.
                    exSets.filter { !it.isCompleted }
                        .forEach { toUpdate.add(it.copy(supersetGroupId = groupId)) }
                }
            }
            if (toUpdate.isNotEmpty()) dao.updateSets(toUpdate)
            if (toInsert.isNotEmpty()) dao.insertSets(toInsert)

            if (saveToRoutine && workout.routineId != null) {
                saveSupersetToRoutine(workout.routineId, uniqueIds, groupId)
            }
        }
    }

    fun dissolveSuperset(groupId: String, saveToRoutine: Boolean) {
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val toUpdate = uiState.value.activeSets
                .filter { it.supersetGroupId == groupId }
                .map { it.copy(supersetGroupId = null) }
            if (toUpdate.isNotEmpty()) dao.updateSets(toUpdate)

            if (saveToRoutine && workout.routineId != null) {
                val routine = uiState.value.routines.firstOrNull { it.routine.id == workout.routineId }
                    ?: return@launch
                val updatedItems = routine.items.map { item ->
                    if (item.supersetGroupId == groupId) item.copy(supersetGroupId = null) else item
                }
                dao.replaceRoutineExercises(routine.routine.id, updatedItems)
            }
        }
    }

    private suspend fun saveSupersetToRoutine(routineId: Long, exerciseIds: List<Long>, groupId: String) {
        val routine = uiState.value.routines.firstOrNull { it.routine.id == routineId } ?: return
        val existingIds = routine.items.map { it.exerciseId }.toSet()
        val updated = routine.items.map { item ->
            if (item.exerciseId in exerciseIds) item.copy(supersetGroupId = groupId) else item
        }.toMutableList()
        var nextSort = (updated.maxOfOrNull { it.sortOrder } ?: -1) + 1
        exerciseIds.filter { it !in existingIds }.forEach { exId ->
            updated.add(
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = exId,
                    sortOrder = nextSort++,
                    supersetGroupId = groupId
                )
            )
        }
        dao.replaceRoutineExercises(routineId, updated)
    }

    private fun restSecondsFor(exerciseId: Long): Int {
        val fallback = uiState.value.preferences.defaultRestSeconds.coerceIn(30, 300)
        val routineId = uiState.value.activeWorkout?.routineId ?: return fallback
        val item = uiState.value.routines
            .firstOrNull { it.routine.id == routineId }
            ?.items
            ?.firstOrNull { it.exerciseId == exerciseId }
        return item?.restSeconds?.takeIf { it > 0 } ?: fallback
    }

    /** Modo calentamiento: al prenderlo la serie actual pasa a calentamiento y las que sigan también. */
    fun setWarmupMode(enabled: Boolean, currentSet: WorkoutSetEntity?) {
        if (enabled && !uiState.value.preferences.logWarmupSets) return
        _warmupMode.value = enabled
        if (currentSet == null) return
        val desired = if (enabled) SetType.WARMUP else SetType.WORKING
        if (currentSet.effectiveSetType() != desired) {
            viewModelScope.launch { dao.updateSet(currentSet.withSetType(desired)) }
        }
    }

    /** Salta los calentamientos pendientes del ejercicio (los borra) y apaga el modo calentamiento. */
    fun skipWarmups(exerciseId: Long) {
        _warmupMode.value = false
        viewModelScope.launch {
            uiState.value.activeSets
                .filter { it.exerciseId == exerciseId && !it.isWorkingSet() && !it.isCompleted }
                .forEach { dao.deleteSet(it.id) }
        }
    }

    /** Marca una serie como calentamiento o efectiva sin cambiar el modo global. */
    fun markSetWarmup(set: WorkoutSetEntity, warmup: Boolean = true) {
        val desired = if (warmup) SetType.WARMUP else SetType.WORKING
        if (set.effectiveSetType() == desired) return
        viewModelScope.launch { dao.updateSet(set.withSetType(desired)) }
    }

    /** Completa la serie respetando el modo calentamiento (la convierte antes de guardarla). */
    fun completeSetInMode(set: WorkoutSetEntity) {
        val prepared = if (_warmupMode.value && set.isWorkingSet()) set.withSetType(SetType.WARMUP) else set
        toggleSetCompleted(prepared)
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

    fun startManualRest(exerciseId: Long? = null) {
        val state = uiState.value
        if (state.activeWorkout == null) return
        val ssGroup = exerciseId?.let { id ->
            state.activeSets.firstOrNull { it.exerciseId == id }?.supersetGroupId
        }
        val secs = when {
            ssGroup != null -> state.preferences.effectiveSupersetRestSeconds()
            exerciseId != null -> restSecondsFor(exerciseId)
            else -> state.preferences.defaultRestSeconds
        }
        startRestTimer(secs, source = "manual")
    }

    private fun startRestTimer(
        seconds: Int,
        source: String = "manual",
        nextExerciseIdInGroup: Long? = null
    ) {
        val safeSeconds = seconds.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val endMillis = now + safeSeconds * 1000L
        restStartedAtMillis = now
        restPlannedSeconds = safeSeconds
        _restTotalSeconds.value = safeSeconds
        _restEndTimeMillis.value = endMillis
        _restRemainingSeconds.value = safeSeconds
        UsageLogger.log(appContext, "rest_start", "secs=${safeSeconds}s source=$source workoutId=${uiState.value.activeWorkout?.id ?: -1}")
        _restPendingNextExerciseId.value = nextExerciseIdInGroup
        persistRestTimer(endMillis, safeSeconds, nextExerciseIdInGroup)
        syncLockscreenNotification(endMillis, safeSeconds)
        scheduleRestFinishedAlarm(endMillis)
        launchRestLoop()
    }

    private fun launchRestLoop() {
        restJob?.cancel()
        restJob = viewModelScope.launch {
            while (true) {
                val rem = ((_restEndTimeMillis.value - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
                _restRemainingSeconds.value = rem
                if (rem <= 0) {
                    val elapsed = if (restStartedAtMillis > 0L) {
                        ((System.currentTimeMillis() - restStartedAtMillis) / 1000L).coerceAtLeast(0L)
                    } else {
                        restPlannedSeconds.toLong()
                    }
                    UsageLogger.log(
                        appContext,
                        "rest_end",
                        "reason=natural_countdown planned=${restPlannedSeconds}s elapsed=${elapsed}s rem=0s"
                    )
                    val finishedEndMillis = _restEndTimeMillis.value
                    restStartedAtMillis = 0L
                    _restEndTimeMillis.value = 0L
                    clearPersistedRestTimer()
                    // Disparo directo en primer plano (deduplicado con la alarma por finishedEndMillis).
                    notifyRestFinished(finishedEndMillis)
                    syncLockscreenNotification(0L, 0)
                    break
                }
                delay(500L)
            }
        }
    }

    private fun restoreRestTimerIfPending() {
        viewModelScope.launch {
            // SharedPreferences fuera del hilo principal: leerlas en el init del ViewModel
            // medía ~1 s de StrictMode DiskRead en cada arranque de sesión.
            val saved = withContext(Dispatchers.IO) {
                val prefs = appContext?.getSharedPreferences(REST_PREFS_NAME, Context.MODE_PRIVATE)
                    ?: return@withContext null
                longArrayOf(
                    prefs.getLong(KEY_REST_END_MS, 0L),
                    prefs.getInt(KEY_REST_TOTAL_S, 90).toLong(),
                    prefs.getLong(KEY_REST_WORKOUT_ID, -1L),
                    prefs.getLong(KEY_REST_NEXT_EXERCISE_ID, -1L)
                )
            } ?: return@launch
            val savedEnd = saved[0]
            val savedTotal = saved[1].toInt()
            val savedWorkoutId = saved[2]
            val savedNextExerciseId = saved[3].takeIf { it > 0L }
            if (savedEnd <= System.currentTimeMillis()) {
                if (savedEnd > 0L) {
                    UsageLogger.log(appContext, "rest_restore_expired", "workoutId=$savedWorkoutId")
                }
                withContext(Dispatchers.IO) { clearPersistedRestTimer() }
                return@launch
            }
            val active = dao.observeActiveWorkout().first()
            if (active == null || (savedWorkoutId > 0L && savedWorkoutId != active.id)) {
                withContext(Dispatchers.IO) { clearPersistedRestTimer() }
                return@launch
            }
            val rem = ((savedEnd - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
            if (rem <= 0) {
                withContext(Dispatchers.IO) { clearPersistedRestTimer() }
                return@launch
            }
            restPlannedSeconds = savedTotal.coerceAtLeast(rem)
            restStartedAtMillis = savedEnd - restPlannedSeconds * 1000L
            _restTotalSeconds.value = restPlannedSeconds
            _restEndTimeMillis.value = savedEnd
            _restRemainingSeconds.value = rem
            _restPendingNextExerciseId.value = savedNextExerciseId
            UsageLogger.log(
                appContext,
                "rest_restore",
                "rem=${rem}s total=${savedTotal}s workoutId=${active.id} nextEx=${savedNextExerciseId ?: -1}"
            )
            syncLockscreenNotification(savedEnd, rem)
            scheduleRestFinishedAlarm(savedEnd)
            launchRestLoop()
        }
    }

    private fun persistRestTimer(
        endMillis: Long,
        totalSeconds: Int,
        nextExerciseIdInGroup: Long? = _restPendingNextExerciseId.value
    ) {
        val prefs = appContext?.getSharedPreferences(REST_PREFS_NAME, Context.MODE_PRIVATE) ?: return
        val workoutId = uiState.value.activeWorkout?.id ?: -1L
        val editor = prefs.edit()
            .putLong(KEY_REST_END_MS, endMillis)
            .putInt(KEY_REST_TOTAL_S, totalSeconds)
            .putLong(KEY_REST_WORKOUT_ID, workoutId)
        if (nextExerciseIdInGroup != null) {
            editor.putLong(KEY_REST_NEXT_EXERCISE_ID, nextExerciseIdInGroup)
        } else {
            editor.remove(KEY_REST_NEXT_EXERCISE_ID)
        }
        editor.apply()
    }

    private fun clearPersistedRestTimer() {
        appContext?.getSharedPreferences(REST_PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_REST_END_MS)
            ?.remove(KEY_REST_TOTAL_S)
            ?.remove(KEY_REST_WORKOUT_ID)
            ?.remove(KEY_REST_NEXT_EXERCISE_ID)
            ?.apply()
    }

    /**
     * La pantalla ya aplicó el foco pendiente de la superserie al terminar/saltar el descanso.
     * Se limpia el valor en memoria y el persistido sin tocar el resto del estado del timer.
     */
    fun clearRestPendingNextExercise() {
        _restPendingNextExerciseId.value = null
        appContext?.getSharedPreferences(REST_PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_REST_NEXT_EXERCISE_ID)
            ?.apply()
    }

    fun adjustRestTimer(deltaSeconds: Int, source: String = "ui") {
        if (deltaSeconds != 0) {
            restNetAdjustmentInSession += deltaSeconds
            restAdjustedCount += 1
            if (restAdjustedCount >= 3 && kotlin.math.abs(restNetAdjustmentInSession) >= 45) {
                val shift = if (restNetAdjustmentInSession > 0) 15 else -15
                val nextDefault = (uiState.value.preferences.defaultRestSeconds + shift).coerceIn(30, 300)
                setDefaultRestSeconds(nextDefault)
                restNetAdjustmentInSession = 0
                restAdjustedCount = 0
            }
        }
        val currentRem = if (_restEndTimeMillis.value > 0L) {
            ((_restEndTimeMillis.value - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
        } else {
            _restRemainingSeconds.value
        }
        val next = (currentRem + deltaSeconds).coerceAtLeast(0)
        if (next == 0) {
            skipRestTimer("adjusted_to_zero_$source")
            return
        }
        UsageLogger.log(appContext, "rest_adjust", "delta=$deltaSeconds prevRem=${currentRem}s nextRem=${next}s source=$source")
        if (restJob?.isActive != true) {
            startRestTimer(next, source = "adjust_$source")
        } else {
            val newEnd = System.currentTimeMillis() + next * 1000L
            _restEndTimeMillis.value = newEnd
            _restRemainingSeconds.value = next
            if (next > _restTotalSeconds.value) {
                _restTotalSeconds.value = next
            }
            persistRestTimer(newEnd, _restTotalSeconds.value)
            syncLockscreenNotification(newEnd, next)
            scheduleRestFinishedAlarm(newEnd)
        }
    }

    fun skipRestTimer(reason: String = "user_skip_ui") {
        val wasRunning = _restEndTimeMillis.value > 0L || _restRemainingSeconds.value > 0 || restJob?.isActive == true
        if (wasRunning) {
            val rem = if (_restEndTimeMillis.value > 0L) {
                ((_restEndTimeMillis.value - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)
            } else {
                _restRemainingSeconds.value
            }
            val elapsed = if (restStartedAtMillis > 0L) {
                ((System.currentTimeMillis() - restStartedAtMillis) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            }
            UsageLogger.log(
                appContext,
                "rest_end",
                "reason=$reason planned=${restPlannedSeconds}s elapsed=${elapsed}s rem=${rem}s"
            )
        }
        restStartedAtMillis = 0L
        restJob?.cancel()
        _restEndTimeMillis.value = 0L
        _restRemainingSeconds.value = 0
        clearPersistedRestTimer()
        appContext?.let { RestFinishedAlarm.cancel(it) }
        syncLockscreenNotification(0L, 0)
    }

    private fun completeNextUncompletedSetFromLockscreen() {
        val state = uiState.value
        if (state.activeWorkout == null) return
        val nextSet = state.activeSets.firstOrNull { !it.isCompleted } ?: return
        UsageLogger.log(appContext, "lockscreen_complete_set", "exId=${nextSet.exerciseId} set=${nextSet.setNumber}")
        completeSetInMode(nextSet)
    }

    /** Dispara el aviso sonoro/notificación de fin de descanso en primer plano (deduplicado). */
    private fun notifyRestFinished(endMillis: Long) {
        val ctx = appContext ?: return
        val state = uiState.value
        val isEs = state.language == AppLanguage.ES
        val currentSet = state.activeSets.firstOrNull { !it.isCompleted }
        val exName = currentSet?.let { state.exerciseMap[it.exerciseId]?.displayName(state.language) }.orEmpty()
        RestTimerNotifications.notifyFinishedOnce(ctx, endMillis, isEs, exName)
    }

    /** Programa la alarma exacta que avisa el fin del descanso aunque la app esté en doze. */
    private fun scheduleRestFinishedAlarm(endMillis: Long) {
        val ctx = appContext ?: return
        val state = uiState.value
        val isEs = state.language == AppLanguage.ES
        val currentSet = state.activeSets.firstOrNull { !it.isCompleted }
        val exName = currentSet?.let { state.exerciseMap[it.exerciseId]?.displayName(state.language) }.orEmpty()
        RestFinishedAlarm.schedule(ctx, endMillis, isEs, exName)
    }

    private fun syncLockscreenNotification(endMillis: Long, remaining: Int) {
        val ctx = appContext ?: return
        val state = uiState.value
        if (state.activeWorkout == null) {
            RestTimerNotifications.cancel(ctx)
            return
        }
        val isEs = state.language == AppLanguage.ES
        val currentSet = state.activeSets.firstOrNull { !it.isCompleted }
        val exName = currentSet?.let { state.exerciseMap[it.exerciseId]?.displayName(state.language) }.orEmpty()
        val summary = currentSet?.let {
            val w = if (it.weightKg > 0.0) "${it.weightKg}kg" else "-"
            val r = if (it.reps > 0) "${it.reps} reps" else "-"
            "${if (isEs) "Serie" else "Set"} ${it.setNumber} • $w × $r"
        }.orEmpty()
        RestTimerNotifications.show(
            context = ctx,
            endTimeMillis = endMillis,
            remainingSeconds = remaining,
            isEs = isEs,
            exerciseName = exName,
            setSummary = summary
        )
    }

    fun finishWorkout(notes: String = "") {
        val workout = uiState.value.activeWorkout ?: return
        _warmupMode.value = false
        val state = uiState.value
        val summary = VolumeCalculator.computeSessionVolume(state.activeSets, state.exerciseMap)
        val clock = currentLogicalClock()
        skipRestTimer("workout_finished")
        UsageLogger.log(
            appContext,
            "workout_finish",
            "id=${workout.id} sets=${state.activeSets.count { it.isCompleted }}/${state.activeSets.size}"
        )
        viewModelScope.launch {
            val finishedAt = clock.nowMillis()
            dao.finishWorkout(workout.id, finishedAt, notes.trim())
            if (state.preferences.progressionSuggestionsEnabled) {
                updatePrescriptionsAfterSession(state, finishedAt)
            }
            _lastFinishedSummary.value = workout.copy(finishedAt = finishedAt, notes = notes.trim()) to summary
            if (workout.routineId == null) {
                _freeWorkoutSavePrompt.value = buildFreeWorkoutPrompt(workout, state)
            }
            workout.routineId?.let { routineId ->
                val updatePrompt = buildRoutineUpdatePrompt(routineId, state)
                if (updatePrompt != null) {
                    _routineUpdatePrompt.value = updatePrompt
                } else {
                    _orderSuggestion.value = buildOrderSuggestion(routineId, state, finishedAt)
                }
            }
        }
    }

/**
     * Entreno libre terminado: propone guardarlo como rutina con los ejercicios usados, respetando
     * el orden en que se completaron y la cantidad de series efectivas/calentamiento de cada uno.
     */
    private fun buildFreeWorkoutPrompt(workout: WorkoutEntity, state: GymUiState): FreeWorkoutSavePrompt? {
        val items = state.sessionOrder
            .mapNotNull { exerciseId ->
                val sets = state.activeSets.filter { it.exerciseId == exerciseId }
                val working = sets.count { it.isWorkingSet() }
                if (working == 0) return@mapNotNull null
                RoutineDraftItem(
                    exerciseId = exerciseId,
                    defaultSets = working.coerceAtLeast(1),
                    restSeconds = restSecondsFor(exerciseId),
                    targetRir = sets.firstOrNull { it.isWorkingSet() }?.rir,
                    warmupSets = sets.count { !it.isWorkingSet() }.coerceAtMost(3)
                )
            }
        if (items.isEmpty()) return null
        val date = LocalDate.ofEpochDay(workout.logicalEpochDay)
        return FreeWorkoutSavePrompt(
            workoutId = workout.id,
            defaultName = "Entreno libre ${date.dayOfMonth}/${date.monthValue}",
            items = items
        )
    }

    fun saveFreeWorkoutAsRoutine(name: String) {
        val prompt = _freeWorkoutSavePrompt.value ?: return
        val clean = name.trim().ifEmpty { prompt.defaultName }
        _freeWorkoutSavePrompt.value = null
        createGuidedRoutine(clean, prompt.items)
    }

    fun dismissFreeWorkoutSavePrompt() {
        _freeWorkoutSavePrompt.value = null
    }

    private fun buildRoutineUpdatePrompt(routineId: Long, state: GymUiState): RoutineUpdatePrompt? {
        val routine = state.routines.firstOrNull { it.routine.id == routineId } ?: return null
        val originalOrder = routine.items.sortedBy { it.sortOrder }.map { it.exerciseId }
        val setsByExercise = state.activeSets.groupBy { it.exerciseId }
        val completedExercises = state.sessionOrder.mapNotNull { exId ->
            val sets = setsByExercise[exId].orEmpty()
            if (sets.none { it.isCompleted }) return@mapNotNull null
            exId to sets.count { it.isCompleted && it.isWorkingSet() }.coerceAtLeast(1)
        }
        if (completedExercises.isEmpty()) return null

        val originalSet = originalOrder.toSet()
        val actualOrder = completedExercises.map { it.first }
        val actualSet = actualOrder.toSet()
        val addedCount = actualOrder.count { it !in originalSet }
        val removedCount = originalOrder.count { it !in actualSet }
        val reordered = originalOrder.filter { it in actualSet } != actualOrder.filter { it in originalSet }
        if (addedCount == 0 && removedCount == 0 && !reordered) return null

        return RoutineUpdatePrompt(
            routineId = routineId,
            routineTitle = routine.routine.name,
            exercises = completedExercises,
            addedCount = addedCount,
            removedCount = removedCount,
            reordered = reordered
        )
    }

    fun applyRoutineUpdatePrompt() {
        val prompt = _routineUpdatePrompt.value ?: return
        _routineUpdatePrompt.value = null
        viewModelScope.launch {
            val existingByEx = uiState.value.routines
                .firstOrNull { it.routine.id == prompt.routineId }
                ?.items
                ?.associateBy { it.exerciseId }
                .orEmpty()
            val entities = prompt.exercises.mapIndexed { index, (exerciseId, setsCount) ->
                existingByEx[exerciseId]?.copy(sortOrder = index, defaultSets = setsCount)
                    ?: RoutineExerciseEntity(
                        routineId = prompt.routineId,
                        exerciseId = exerciseId,
                        sortOrder = index,
                        defaultSets = setsCount,
                        restSeconds = restSecondsFor(exerciseId)
                    )
            }
            dao.replaceRoutineExercises(prompt.routineId, entities)
            dao.setOrderSuggestionDismissedAt(prompt.routineId, null)
        }
    }

    fun dismissRoutineUpdatePrompt() {
        _routineUpdatePrompt.value = null
    }

    /** WP4: si las últimas sesiones repitieron un orden distinto, propone guardarlo. */
    private fun buildOrderSuggestion(routineId: Long, state: GymUiState, nowMillis: Long): OrderSuggestion? {
        val routine = state.routines.firstOrNull { it.routine.id == routineId } ?: return null
        val routineOrder = routine.items.sortedBy { it.sortOrder }.map { it.exerciseId }
        val previous = state.completedWorkouts
            .filter { it.workout.routineId == routineId && it.workout.id != state.activeWorkout?.id }
            .map { session ->
                val order = session.sets.filter { it.completedAt != null }
                    .groupBy { it.exerciseId }
                    .entries
                    .sortedBy { (_, sets) -> sets.minOf { it.completedAt ?: Long.MAX_VALUE } }
                    .map { it.key }
                    .filter { it in routineOrder }
                SessionOrder(session.workout.finishedAt ?: 0L, order)
            }
            .filter { it.exerciseIdsInActualOrder.size >= 2 }
        val current = sessionActualOrder(state.activeSets, routineOrder)
        val all = if (current.size >= 2) previous + SessionOrder(nowMillis, current) else previous
        return OrderMemory.suggest(routineId, routineOrder, all, routine.routine.orderSuggestionDismissedAt, nowMillis)
    }

    private fun sessionActualOrder(sets: List<WorkoutSetEntity>, routineOrder: List<Long>): List<Long> =
        sets.filter { it.completedAt != null }
            .groupBy { it.exerciseId }
            .entries
            .sortedBy { (_, group) -> group.minOf { it.completedAt ?: Long.MAX_VALUE } }
            .map { it.key }
            .filter { it in routineOrder }

    /** Doble progresión (WP1): al cerrar la sesión se guarda el target para la próxima vez. */
    private suspend fun updatePrescriptionsAfterSession(state: GymUiState, nowMillis: Long) {
        for ((exerciseId, sets) in state.activeSets.groupBy { it.exerciseId }) {
            val exercise = state.exerciseMap[exerciseId] ?: continue
            val working = sets.filter { it.isCompleted && it.isWorkingSet() && it.reps > 0 }.sortedBy { it.setNumber }
            if (working.isEmpty()) continue
            val equipment = equipmentKindFor(exercise)
            val stored = state.prescriptions[exerciseId]
            val previousTarget = stored?.let {
                ProgressionTarget(it.weightKg, it.repsMin, it.repsMax, it.rirTarget)
            }
            val input = ProgressionInput(
                lastWorkingSets = working.map { SetPerformance(it.weightKg, it.reps, it.rir) },
                previousTarget = previousTarget,
                isCompound = exercise.isCompound(),
                equipment = equipment,
                barWeightKg = barWeightFor(state.preferences, exercise),
                incrementKg = incrementFor(state.preferences, exercise),
                falloPisoPrevSession = stored?.failedFloorLastSession == true,
                isSmallMuscle = VolumeCalculator.resolvePrimaryMuscles(exercise).any { it.isSmall },
                recommendRirToFailure = state.preferences.recommendRirToFailure,
                recommendSmallMuscleDropWeight = state.preferences.recommendSmallMuscleDropWeight
            )
            val base = previousTarget ?: ProgressionEngine.suggestion(input) ?: continue
            val next = ProgressionEngine.advance(input.copy(previousTarget = base)) ?: continue
            val stagnant = if (next == base) (stored?.stagnantSessions ?: 0) + 1 else 0
            dao.upsertPrescription(
                ExercisePrescriptionEntity(
                exerciseId = exerciseId,
                weightKg = next.weightKg,
                repsMin = next.repsMin,
                repsMax = next.repsMax,
                rirTarget = next.rirTarget,
                failedFloorLastSession = working.last().reps < base.repsMin,
                stagnantSessions = stagnant,
                updatedAt = nowMillis
            )
            )
        }
    }

    fun discardWorkout() {
        val workout = uiState.value.activeWorkout ?: return
        _warmupMode.value = false
        skipRestTimer("workout_discarded")
        UsageLogger.log(appContext, "workout_discard", "id=${workout.id}")
        viewModelScope.launch {
            dao.deleteWorkout(workout.id)
        }
    }

    // --- Orden real (WP4) ---

    fun applyOrderSuggestion() {
        val suggestion = _orderSuggestion.value ?: return
        viewModelScope.launch {
            suggestion.suggestedOrder.forEachIndexed { index, exerciseId ->
                dao.updateRoutineExerciseSortOrder(suggestion.routineId, exerciseId, index)
            }
            _orderSuggestion.value = null
        }
    }

    fun dismissOrderSuggestion() {
        val suggestion = _orderSuggestion.value ?: return
        val now = currentLogicalClock().nowMillis()
        viewModelScope.launch {
            dao.setOrderSuggestionDismissedAt(suggestion.routineId, now)
            _orderSuggestion.value = null
        }
    }

    // --- Día perdido (WP3) ---

    fun dismissMissedPrompt() {
        val today = uiState.value.logicalToday.toEpochDay()
        updatePreferences { it.copy(missedPromptDismissedEpochDay = today) }
    }

    private suspend fun skipMissedDays() {
        for (slot in uiState.value.scheduleEvaluation?.missedSlots.orEmpty()) {
            dao.upsertDayOverride(DayOverrideEntity(slot.date.toEpochDay(), OverrideType.SKIPPED_MISSED))
        }
    }

    fun startMissedRoutine() {
        val info = uiState.value.missedRoutineInfos.firstOrNull() ?: return
        viewModelScope.launch { skipMissedDays() }
        dismissMissedPrompt()
        startRoutine(info.routineId)
    }

    /** "Ya lo hice": crea la sesión retroactiva para cada día perdido y limpia el déficit. */
    fun markMissedDayAsDone() {
        val state = uiState.value
        val missed = state.scheduleEvaluation?.missedSlots.orEmpty()
        if (missed.isEmpty()) return
        viewModelScope.launch {
            for (slot in missed) {
                val routineName = state.routines
                    .firstOrNull { it.routine.id == slot.routineId }?.routine?.name ?: "Entreno"
                val dayMillis = slot.date.toEpochDay() * 86_400_000L + 12 * 3_600_000L
                dao.insertWorkout(
                    WorkoutEntity(
                        routineId = slot.routineId,
                        title = routineName,
                        startedAt = dayMillis,
                        finishedAt = dayMillis + 3_600_000L,
                        logicalEpochDay = slot.date.toEpochDay()
                    )
                )
            }
            dismissMissedPrompt()
        }
    }

    fun applyRecoveryPlan(plan: RecoveryPlan) {
        viewModelScope.launch {
            if (uiState.value.activeWorkout != null) return@launch
            val clock = currentLogicalClock()
            val isEs = uiState.value.language == AppLanguage.ES
            val workoutId = dao.insertWorkout(
                WorkoutEntity(
                    title = if (isEs) "Recuperación" else "Recovery",
                    startedAt = clock.nowMillis(),
                    routineGroupId = uiState.value.preferences.activeRoutineGroupId,
                    logicalEpochDay = clock.todayEpochDay()
                )
            )
            insertPlanSets(workoutId, plan.exerciseIds.map { it to plan.setsPerExercise })
            skipMissedDays()
            dismissMissedPrompt()
        }
    }

    // --- Sesión corta (WP12) ---

    fun startShortRoutine(routineId: Long, minutes: Int = 30) {
        _warmupMode.value = false
        viewModelScope.launch {
            if (uiState.value.activeWorkout != null) return@launch
            val routine = uiState.value.routines.firstOrNull { it.routine.id == routineId } ?: return@launch
            val candidates = routine.items.map { item ->
                val exercise = uiState.value.exerciseMap[item.exerciseId]
                RoutineCandidate(
                    exerciseId = item.exerciseId,
                    order = item.sortOrder,
                    isCompound = exercise?.isCompound() == true,
                    slot = exercise?.slot.orEmpty(),
                    defaultSets = item.defaultSets
                )
            }
            val plan = ShortSessionPlanner.plan(minutes, candidates)
            if (plan.exerciseIds.isEmpty()) return@launch
            val clock = currentLogicalClock()
            val isEs = uiState.value.language == AppLanguage.ES
            val workoutId = dao.insertWorkout(
                WorkoutEntity(
                    routineId = routineId,
                    title = routine.routine.name + (if (isEs) " · corta" else " · short"),
                    startedAt = clock.nowMillis(),
                    routineGroupId = uiState.value.preferences.activeRoutineGroupId,
                    logicalEpochDay = clock.todayEpochDay()
                )
            )
            insertPlanSets(workoutId, plan.exerciseIds.map { it to plan.setsPerExercise })
        }
    }

    private suspend fun insertPlanSets(workoutId: Long, plan: List<Pair<Long, Int>>) {
        for ((exerciseId, requestedSets) in plan) {
            if (uiState.value.exerciseMap[exerciseId] == null) continue
            val count = requestedSets.coerceIn(1, 8)
            val prefill = rirPrefillFor(exerciseId)
            val defaultRir = prefill?.rir ?: learnedRir()
            var setNumber = 0
            for (i in 0 until count) {
                dao.insertSet(
                    WorkoutSetEntity(
                        workoutId = workoutId,
                        exerciseId = exerciseId,
                        setNumber = ++setNumber,
                        weightKg = 0.0,
                        reps = 0,
                        rir = defaultRir,
                        reachedFailure = prefill?.reachedFailure ?: false
                    )
                )
            }
        }
    }

    // --- Sustitutos por defecto (WP5) ---

    fun substitutionAdvice(fromExerciseId: Long, toExerciseId: Long): SubstitutionAdvice? {
        val history = uiState.value.substitutions.map {
            SubstitutionRecord(it.fromExerciseId, it.toExerciseId, it.atMillis, it.completedSets)
        }
        if (history.none { it.fromExerciseId == fromExerciseId && it.toExerciseId == toExerciseId }) return null
        return SubstitutionMemory.advise(history, fromExerciseId, toExerciseId, currentLogicalClock().nowMillis())
    }

    fun makeSubstitutionPermanent(routineId: Long, fromExerciseId: Long, toExerciseId: Long) {
        viewModelScope.launch {
            val routine = uiState.value.routines.firstOrNull { it.routine.id == routineId } ?: return@launch
            if (routine.items.any { it.exerciseId == toExerciseId }) return@launch
            dao.replaceRoutineExercise(routineId, fromExerciseId, toExerciseId)
        }
    }

    // --- Volumen y deload (WP8) / festejos (WP7) ---

    fun setDeloadPending(enabled: Boolean) {
        updatePreferences { it.copy(deloadPending = enabled) }
    }

    fun setCelebrationsEnabled(enabled: Boolean) {
        updatePreferences { it.copy(celebrationsEnabled = enabled) }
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

    fun createCustomExercise(
        name: String,
        muscleGroup: String,
        equipment: String,
        onCreated: (Long) -> Unit = {}
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val cleanMuscle = muscleGroup.trim().ifEmpty { "Other" }
        val cleanEquip = equipment.trim().ifEmpty { "Other" }
        val draft = ExerciseEntity(
            nameEn = cleanName,
            nameEs = cleanName,
            muscleGroupEn = cleanMuscle,
            muscleGroupEs = cleanMuscle,
            equipmentEn = cleanEquip,
            equipmentEs = cleanEquip,
            isCustom = true
        )
        val resolvedMuscle = VolumeCalculator.fallbackMuscleFromLabels(draft)
        val entity = if (resolvedMuscle != null) {
            draft.copy(
                muscleGroupEn = resolvedMuscle.labelEn,
                muscleGroupEs = resolvedMuscle.labelEs,
                primaryMuscles = resolvedMuscle.name
            )
        } else {
            draft
        }
        viewModelScope.launch {
            val id = dao.insertExercise(entity)
            onCreated(id)
        }
    }

    /** Series que cuentan como performance real: completadas, efectivas y con reps (evita ceros viejos). */
    private fun performedWorkingSets(sets: List<WorkoutSetEntity>): List<WorkoutSetEntity> =
        sets.filter { it.isCompleted && it.isWorkingSet() && it.reps > 0 }

    /**
     * RIR por defecto aprendido: el valor más frecuente que declaró el usuario en las últimas
     * series (fallback 1). Así no tiene que marcarlo en cada serie.
     */
    private fun rirPrefillFor(exerciseId: Long): RirPrefill? {
        val state = uiState.value
        val habit = state.rirHabits[exerciseId] ?: return null
        return RirHabitDetector.prefill(habit, state.preferences.autoRirFailure)
    }

    private fun learnedRir(): Int {
        val declared = uiState.value.completedWorkouts.asSequence()
            .flatMap { it.sets.asSequence() }
            .filter { it.isCompleted && it.isWorkingSet() && it.rir != null }
            .map { it.rir!! }
            .take(40)
            .toList()
        if (declared.isEmpty()) return 1
        return declared.groupingBy { it }.eachCount().entries
            .maxWithOrNull(compareBy({ it.value }, { -it.key }))
            ?.key ?: 1
    }

    private fun equipmentKindFor(exercise: ExerciseEntity): EquipmentKind = when {
        exercise.equipmentEn.equals("Barbell", ignoreCase = true) -> EquipmentKind.BARBELL
        exercise.equipmentEn.equals("Dumbbell", ignoreCase = true) -> EquipmentKind.DUMBBELL
        exercise.equipmentEn.equals("Cable", ignoreCase = true) -> EquipmentKind.MACHINE_CABLE
        exercise.equipmentEn.equals("Machine", ignoreCase = true) -> EquipmentKind.MACHINE_CABLE
        exercise.equipmentEn.equals("Bodyweight", ignoreCase = true) -> EquipmentKind.BODYWEIGHT
        else -> EquipmentKind.OTHER
    }

    private fun barWeightFor(prefs: UserPreferencesEntity, exercise: ExerciseEntity): Double =
        if (equipmentKindFor(exercise) == EquipmentKind.BARBELL) prefs.barWeightKg else 0.0

    private fun incrementFor(prefs: UserPreferencesEntity, exercise: ExerciseEntity): Double = when (equipmentKindFor(exercise)) {
        EquipmentKind.BARBELL -> prefs.incrementBarKg
        EquipmentKind.DUMBBELL -> prefs.incrementDumbbellKg
        EquipmentKind.MACHINE_CABLE -> prefs.incrementMachineKg
        EquipmentKind.BODYWEIGHT -> 0.0
        EquipmentKind.OTHER -> 2.5
    }

    companion object {
        private const val REST_PREFS_NAME = "rest_timer_prefs"
        private const val KEY_REST_END_MS = "rest_end_ms"
        private const val KEY_REST_TOTAL_S = "rest_total_s"
        private const val KEY_REST_WORKOUT_ID = "rest_workout_id"
        private const val KEY_REST_NEXT_EXERCISE_ID = "rest_next_exercise_id"

        fun factory(database: GymDatabase, appContext: Context? = null): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    GymViewModel(database.gymDao(), database, appContext = appContext?.applicationContext) as T
            }
    }
}
