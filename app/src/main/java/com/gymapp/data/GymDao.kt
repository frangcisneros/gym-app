package com.gymapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GymDao {

    @Query("SELECT * FROM exercises ORDER BY muscleGroupEn ASC, nameEn ASC")
    fun observeExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM routines ORDER BY createdAt DESC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routine_exercises ORDER BY sortOrder ASC")
    fun observeRoutineExercises(): Flow<List<RoutineExerciseEntity>>

    @Query("SELECT * FROM workouts WHERE finishedAt IS NOT NULL ORDER BY finishedAt DESC")
    fun observeCompletedWorkouts(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workout_sets ORDER BY workoutId ASC, id ASC")
    fun observeAllSets(): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workouts WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveWorkout(): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workout_sets WHERE workoutId = :workoutId ORDER BY id ASC")
    fun observeSetsForWorkout(workoutId: Long): Flow<List<WorkoutSetEntity>>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun countExercises(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineExercises(items: List<RoutineExerciseEntity>)

    @Query("DELETE FROM routines WHERE id = :routineId")
    suspend fun deleteRoutine(routineId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Query("UPDATE workouts SET finishedAt = :finishedAt, notes = :notes WHERE id = :workoutId")
    suspend fun finishWorkout(workoutId: Long, finishedAt: Long, notes: String)

    @Query("DELETE FROM workouts WHERE id = :workoutId")
    suspend fun deleteWorkout(workoutId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Query("DELETE FROM workout_sets WHERE id = :setId")
    suspend fun deleteSet(setId: Long)

    @Query(
        """
        SELECT * FROM workout_sets
        WHERE exerciseId = :exerciseId
          AND workoutId = (
              SELECT w.id FROM workouts w
              INNER JOIN workout_sets ws ON ws.workoutId = w.id
              WHERE w.finishedAt IS NOT NULL
                AND w.id != :excludeWorkoutId
                AND ws.exerciseId = :exerciseId
              ORDER BY w.finishedAt DESC
              LIMIT 1
          )
        ORDER BY setNumber ASC, id ASC
        """
    )
    suspend fun getPreviousWorkoutSets(exerciseId: Long, excludeWorkoutId: Long): List<WorkoutSetEntity>

    // --- Seed / Catalog / Routine Editing ---

    @Query("SELECT * FROM exercises ORDER BY id ASC")
    suspend fun getAllExercisesOnce(): List<ExerciseEntity>

    @Query(
        """
        UPDATE exercises
        SET primaryMuscles = :primaryMuscles,
            secondaryMuscles = :secondaryMuscles,
            movementPattern = :movementPattern,
            alternativeSlugs = :alternativeSlugs,
            slot = :slot,
            plane = :plane,
            length = :length,
            unilateral = :unilateral,
            resistanceProfile = :resistanceProfile,
            technicalLevel = :technicalLevel,
            contraindications = :contraindications
        WHERE slug = :slug AND isCustom = 0
        """
    )
    suspend fun updateExerciseMetadataBySlug(
        slug: String,
        primaryMuscles: String,
        secondaryMuscles: String,
        movementPattern: String,
        alternativeSlugs: String,
        slot: String,
        plane: String,
        length: String,
        unilateral: Boolean,
        resistanceProfile: String,
        technicalLevel: Int,
        contraindications: String
    )

    @Query("SELECT * FROM routines ORDER BY id ASC")
    suspend fun getAllRoutinesOnce(): List<RoutineEntity>

    @Query("UPDATE routines SET name = :name WHERE id = :routineId")
    suspend fun updateRoutineName(routineId: Long, name: String)

    @Query("DELETE FROM routine_exercises WHERE routineId = :routineId")
    suspend fun deleteRoutineExercisesForRoutine(routineId: Long)

    @Transaction
    suspend fun replaceRoutineExercises(routineId: Long, items: List<RoutineExerciseEntity>) {
        deleteRoutineExercisesForRoutine(routineId)
        if (items.isNotEmpty()) {
            insertRoutineExercises(items.map { it.copy(id = 0L, routineId = routineId) })
        }
    }

    // --- Sustituciones (WP5) ---

    @Query("SELECT * FROM exercise_substitutions ORDER BY atMillis DESC")
    fun observeSubstitutions(): Flow<List<ExerciseSubstitutionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubstitution(substitution: ExerciseSubstitutionEntity)

    // --- Orden de rutina (WP4) ---

    @Query("UPDATE routines SET orderSuggestionDismissedAt = :dismissedAt WHERE id = :routineId")
    suspend fun setOrderSuggestionDismissedAt(routineId: Long, dismissedAt: Long?)

    @Query("UPDATE routine_exercises SET sortOrder = :sortOrder WHERE routineId = :routineId AND exerciseId = :exerciseId")
    suspend fun updateRoutineExerciseSortOrder(routineId: Long, exerciseId: Long, sortOrder: Int)

    @Query("UPDATE routine_exercises SET exerciseId = :newExerciseId WHERE routineId = :routineId AND exerciseId = :oldExerciseId")
    suspend fun replaceRoutineExercise(routineId: Long, oldExerciseId: Long, newExerciseId: Long)

    // --- Progresión (WP1) ---

    @Query("SELECT * FROM exercise_prescriptions")
    fun observePrescriptions(): Flow<List<ExercisePrescriptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrescription(prescription: ExercisePrescriptionEntity)

    @Query("DELETE FROM exercise_prescriptions WHERE exerciseId = :exerciseId")
    suspend fun deletePrescription(exerciseId: Long)

    // --- User Preferences ---

    @Query("SELECT * FROM user_preferences WHERE id = 1")
    fun observePreferences(): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE id = 1")
    suspend fun getPreferencesOnce(): UserPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(prefs: UserPreferencesEntity)

    @Query("UPDATE user_preferences SET language = :language WHERE id = 1")
    suspend fun updateLanguage(language: AppLanguage)

    @Query("UPDATE user_preferences SET onboardingCompleted = :completed WHERE id = 1")
    suspend fun updateOnboardingCompleted(completed: Boolean)

    @Query("UPDATE user_preferences SET openDaysMask = :openDaysMask WHERE id = 1")
    suspend fun updateOpenDaysMask(openDaysMask: Int)

    @Query("UPDATE user_preferences SET activeRoutineGroupId = :groupId WHERE id = 1")
    suspend fun updateActiveRoutineGroupId(groupId: Long?)

    @Query("UPDATE user_preferences SET debugDayOffsetDays = :offsetDays WHERE id = 1")
    suspend fun updateDebugDayOffsetDays(offsetDays: Int)

    // --- Routine Groups & Slots ---

    @Transaction
    @Query("SELECT * FROM routine_groups ORDER BY createdAt ASC, id ASC")
    fun observeRoutineGroupsWithSlots(): Flow<List<RoutineGroupWithSlots>>

    @Query("SELECT COUNT(*) FROM routine_groups")
    suspend fun countRoutineGroups(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineGroup(group: RoutineGroupEntity): Long

    @Update
    suspend fun updateRoutineGroup(group: RoutineGroupEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineGroupSlots(slots: List<RoutineGroupSlotEntity>)

    @Query("DELETE FROM routine_group_slots WHERE groupId = :groupId")
    suspend fun deleteSlotsForGroup(groupId: Long)

    @Transaction
    suspend fun saveRoutineGroupWithSlots(
        group: RoutineGroupEntity,
        slots: List<RoutineGroupSlotEntity>
    ): Long {
        val groupId = if (group.id == 0L) {
            insertRoutineGroup(group)
        } else {
            updateRoutineGroup(group)
            group.id
        }
        deleteSlotsForGroup(groupId)
        if (slots.isNotEmpty()) {
            insertRoutineGroupSlots(slots.map { it.copy(id = 0L, groupId = groupId) })
        }
        return groupId
    }

    @Query("DELETE FROM routine_groups WHERE id = :groupId")
    suspend fun deleteRoutineGroup(groupId: Long)

    // --- Day Overrides ---

    @Query("SELECT * FROM day_overrides ORDER BY epochDay DESC")
    fun observeDayOverrides(): Flow<List<DayOverrideEntity>>

    @Query(
        """
        SELECT * FROM day_overrides
        WHERE epochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY epochDay ASC
        """
    )
    fun observeDayOverridesInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DayOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayOverride(override: DayOverrideEntity)

    @Query("DELETE FROM day_overrides WHERE epochDay = :epochDay")
    suspend fun deleteDayOverride(epochDay: Long)

    // --- Session Notes ---

    @Query("SELECT * FROM session_notes ORDER BY logicalEpochDay DESC, createdAt DESC, id DESC")
    fun observeSessionNotes(): Flow<List<SessionNoteEntity>>

    @Query("SELECT * FROM session_notes WHERE workoutId = :workoutId ORDER BY createdAt DESC, id DESC")
    fun observeNotesForWorkout(workoutId: Long): Flow<List<SessionNoteEntity>>

    @Query("SELECT * FROM session_notes WHERE logicalEpochDay = :epochDay ORDER BY createdAt DESC, id DESC")
    fun observeNotesForDay(epochDay: Long): Flow<List<SessionNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionNote(note: SessionNoteEntity): Long

    @Query("DELETE FROM session_notes WHERE id = :noteId")
    suspend fun deleteSessionNote(noteId: Long)

    // --- Goals ---

    @Query("SELECT * FROM goals ORDER BY isActive DESC, createdAt DESC, id DESC")
    fun observeGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE isActive = 1 ORDER BY createdAt DESC, id DESC")
    fun observeActiveGoals(): Flow<List<GoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity): Long

    @Query("UPDATE goals SET isActive = :isActive WHERE id = :goalId")
    suspend fun setGoalActive(goalId: Long, isActive: Boolean)

    @Query("DELETE FROM goals WHERE id = :goalId")
    suspend fun deleteGoal(goalId: Long)

    // --- Workout Date Range ---

    @Query(
        """
        SELECT * FROM workouts
        WHERE finishedAt IS NOT NULL
          AND logicalEpochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY logicalEpochDay ASC, finishedAt ASC
        """
    )
    suspend fun getCompletedWorkoutsInRange(startEpochDay: Long, endEpochDay: Long): List<WorkoutEntity>

    // --- Utilidades para los datos demo del flavor dev ---
    @Query("SELECT * FROM routine_exercises")
    suspend fun getAllRoutineExercisesOnce(): List<RoutineExerciseEntity>

    @Query("SELECT COUNT(*) FROM workouts")
    suspend fun countWorkouts(): Int

    @Query("DELETE FROM workout_sets")
    suspend fun deleteAllSets()

    @Query("DELETE FROM workouts")
    suspend fun deleteAllWorkouts()

    @Query("DELETE FROM session_notes")
    suspend fun deleteAllSessionNotes()

    @Query("DELETE FROM day_overrides")
    suspend fun deleteAllDayOverrides()

    @Query("DELETE FROM goals")
    suspend fun deleteAllGoals()

    @Query("DELETE FROM exercise_prescriptions")
    suspend fun deleteAllPrescriptions()

    @Query("DELETE FROM exercise_substitutions")
    suspend fun deleteAllSubstitutions()

    @Query("DELETE FROM routine_groups")
    suspend fun deleteAllRoutineGroups()

    @Query("DELETE FROM routines")
    suspend fun deleteAllRoutines()
}
