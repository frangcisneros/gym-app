package com.gymapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import com.gymapp.data.GymDao
import com.gymapp.data.GymDatabase
import com.gymapp.data.RoutineEntity
import com.gymapp.data.RoutineExerciseEntity
import com.gymapp.data.RoutineWithExercises
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity
import com.gymapp.data.WorkoutWithSets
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

data class GymUiState(
    val language: AppLanguage = AppLanguage.ES,
    val exercises: List<ExerciseEntity> = emptyList(),
    val exerciseMap: Map<Long, ExerciseEntity> = emptyMap(),
    val routines: List<RoutineWithExercises> = emptyList(),
    val activeWorkout: WorkoutEntity? = null,
    val activeSets: List<WorkoutSetEntity> = emptyList(),
    val restRemainingSeconds: Int = 0,
    val restTotalSeconds: Int = 90,
    val previousSetsByExercise: Map<Long, List<WorkoutSetEntity>> = emptyMap(),
    val completedWorkouts: List<WorkoutWithSets> = emptyList(),
    val bestPrByExercise: Map<Long, Double> = emptyMap()
)

class GymViewModel(
    private val dao: GymDao,
    private val database: GymDatabase
) : ViewModel() {

    private val defaultRestSeconds = 90
    private val _language = MutableStateFlow(AppLanguage.ES)
    private val _restRemainingSeconds = MutableStateFlow(0)
    private val _restTotalSeconds = MutableStateFlow(defaultRestSeconds)
    private var restJob: Job? = null

    private val activeWorkoutFlow = dao.observeActiveWorkout()

    // Dedicated ticker so active workout seconds do not recompute full DB state every second.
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

    val uiState: StateFlow<GymUiState> = combine(
        dao.observeExercises(),
        dao.observeRoutines(),
        dao.observeRoutineExercises(),
        dao.observeCompletedWorkouts(),
        dao.observeAllSets(),
        activeWorkoutFlow,
        activeSetsFlow,
        _restRemainingSeconds,
        _restTotalSeconds,
        _language
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val exercises = values[0] as List<ExerciseEntity>
        @Suppress("UNCHECKED_CAST")
        val routines = values[1] as List<RoutineEntity>
        @Suppress("UNCHECKED_CAST")
        val routineExercises = values[2] as List<RoutineExerciseEntity>
        @Suppress("UNCHECKED_CAST")
        val completed = values[3] as List<WorkoutEntity>
        @Suppress("UNCHECKED_CAST")
        val allSets = values[4] as List<WorkoutSetEntity>
        val activeWorkout = values[5] as WorkoutEntity?
        @Suppress("UNCHECKED_CAST")
        val activeSets = values[6] as List<WorkoutSetEntity>
        val restRemaining = values[7] as Int
        val restTotal = values[8] as Int
        val language = values[9] as AppLanguage

        val exerciseMap = exercises.associateBy { it.id }

        val routineMap = routineExercises
            .groupBy { it.routineId }
            .mapValues { (_, items) ->
                items.sortedBy { it.sortOrder }.mapNotNull { exerciseMap[it.exerciseId] }
            }
        val routinesWithExercises = routines.map { routine ->
            RoutineWithExercises(routine, routineMap[routine.id].orEmpty())
        }

        val setsByWorkout = allSets.groupBy { it.workoutId }
        val completedWorkouts = completed.map { workout ->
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

        val completedWorkoutIds = completed.map { it.id }.toHashSet()
        val bestPrByExercise = mutableMapOf<Long, Double>()
        for (set in allSets) {
            if (set.workoutId in completedWorkoutIds && set.isCompleted && !set.isWarmup) {
                val e1rm = WorkoutMath.estimatedOneRepMax(set.weightKg, set.reps)
                val current = bestPrByExercise[set.exerciseId] ?: 0.0
                if (e1rm > current) {
                    bestPrByExercise[set.exerciseId] = e1rm
                }
            }
        }

        GymUiState(
            language = language,
            exercises = exercises,
            exerciseMap = exerciseMap,
            routines = routinesWithExercises,
            activeWorkout = activeWorkout,
            activeSets = activeSets,
            restRemainingSeconds = restRemaining,
            restTotalSeconds = restTotal,
            previousSetsByExercise = previousByExercise,
            completedWorkouts = completedWorkouts,
            bestPrByExercise = bestPrByExercise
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

    fun toggleLanguage() {
        _language.value = if (_language.value == AppLanguage.ES) AppLanguage.EN else AppLanguage.ES
    }

    fun startEmptyWorkout() {
        viewModelScope.launch {
            if (uiState.value.activeWorkout != null) return@launch
            val title = if (_language.value == AppLanguage.ES) "Entreno Libre" else "Quick Workout"
            dao.insertWorkout(WorkoutEntity(title = title))
        }
    }

    fun startRoutine(routineId: Long) {
        viewModelScope.launch {
            if (uiState.value.activeWorkout != null) return@launch
            val routine = uiState.value.routines.find { it.routine.id == routineId } ?: return@launch
            val workoutId = dao.insertWorkout(
                WorkoutEntity(routineId = routineId, title = routine.routine.name)
            )
            val setsToInsert = mutableListOf<WorkoutSetEntity>()
            for (exercise in routine.exercises) {
                val prevSets = dao.getPreviousWorkoutSets(exercise.id, workoutId)
                val count = maxOf(3, prevSets.size).coerceAtMost(5)
                for (i in 0 until count) {
                    val prev = prevSets.getOrNull(i)
                    setsToInsert.add(
                        WorkoutSetEntity(
                            workoutId = workoutId,
                            exerciseId = exercise.id,
                            setNumber = i + 1,
                            weightKg = prev?.weightKg ?: 0.0,
                            reps = prev?.reps ?: 0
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

    fun addSet(exerciseId: Long) {
        viewModelScope.launch {
            val workout = uiState.value.activeWorkout ?: return@launch
            val existing = uiState.value.activeSets.filter { it.exerciseId == exerciseId }
            val last = existing.lastOrNull()
            val prev = uiState.value.previousSetsByExercise[exerciseId]?.getOrNull(existing.size)
            dao.insertSet(
                WorkoutSetEntity(
                    workoutId = workout.id,
                    exerciseId = exerciseId,
                    setNumber = existing.size + 1,
                    weightKg = last?.weightKg ?: prev?.weightKg ?: 0.0,
                    reps = last?.reps ?: prev?.reps ?: 0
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
        viewModelScope.launch {
            dao.updateSet(set.copy(isCompleted = nextCompleted))
        }
        if (nextCompleted && !set.isWarmup) {
            startRestTimer(defaultRestSeconds)
        }
    }

    fun toggleSetWarmup(set: WorkoutSetEntity) {
        viewModelScope.launch {
            dao.updateSet(set.copy(isWarmup = !set.isWarmup))
        }
    }

    fun deleteSet(setId: Long) {
        viewModelScope.launch {
            dao.deleteSet(setId)
        }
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
        skipRestTimer()
        viewModelScope.launch {
            dao.finishWorkout(workout.id, System.currentTimeMillis(), notes.trim())
        }
    }

    fun discardWorkout() {
        val workout = uiState.value.activeWorkout ?: return
        skipRestTimer()
        viewModelScope.launch {
            dao.deleteWorkout(workout.id)
        }
    }

    fun createRoutine(name: String, exerciseIds: List<Long>) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || exerciseIds.isEmpty()) return
        viewModelScope.launch {
            val routineId = dao.insertRoutine(RoutineEntity(name = cleanName))
            val items = exerciseIds.mapIndexed { index, exId ->
                RoutineExerciseEntity(
                    routineId = routineId,
                    exerciseId = exId,
                    sortOrder = index
                )
            }
            dao.insertRoutineExercises(items)
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            dao.deleteRoutine(routineId)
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
