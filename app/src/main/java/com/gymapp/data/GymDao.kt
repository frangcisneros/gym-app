package com.gymapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
}
