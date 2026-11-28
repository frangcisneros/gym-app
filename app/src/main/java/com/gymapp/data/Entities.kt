package com.gymapp.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AppLanguage { ES, EN }

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val slug: String = "",
    val nameEn: String,
    val nameEs: String,
    val muscleGroupEn: String,
    val muscleGroupEs: String,
    val equipmentEn: String,
    val equipmentEs: String,
    val instructionsEn: String = "",
    val instructionsEs: String = "",
    val gifAsset: String = "",
    val isCustom: Boolean = false
) {
    fun displayName(lang: AppLanguage): String = if (lang == AppLanguage.ES) nameEs else nameEn
    fun secondaryName(lang: AppLanguage): String = if (lang == AppLanguage.ES) nameEn else nameEs
    fun displayMuscle(lang: AppLanguage): String = if (lang == AppLanguage.ES) muscleGroupEs else muscleGroupEn
    fun displayEquipment(lang: AppLanguage): String = if (lang == AppLanguage.ES) equipmentEs else equipmentEn
    fun displayInstructions(lang: AppLanguage): String = if (lang == AppLanguage.ES) instructionsEs else instructionsEn

    fun matchesQuery(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return nameEn.contains(q, ignoreCase = true) ||
            nameEs.contains(q, ignoreCase = true) ||
            muscleGroupEn.contains(q, ignoreCase = true) ||
            muscleGroupEs.contains(q, ignoreCase = true) ||
            equipmentEn.contains(q, ignoreCase = true) ||
            equipmentEs.contains(q, ignoreCase = true)
    }
}

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "routine_exercises",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("routineId"), Index("exerciseId")]
)
data class RoutineExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val sortOrder: Int,
    val defaultSets: Int = 3,
    val restSeconds: Int = 90
)

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long? = null,
    val title: String,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val notes: String = ""
)

@Entity(
    tableName = "workout_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workoutId"), Index("exerciseId")]
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    val setNumber: Int,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val isWarmup: Boolean = false,
    val isCompleted: Boolean = false
)

data class RoutineWithExercises(
    val routine: RoutineEntity,
    val exercises: List<ExerciseEntity>
)

data class WorkoutWithSets(
    val workout: WorkoutEntity,
    val sets: List<WorkoutSetEntity>
)
