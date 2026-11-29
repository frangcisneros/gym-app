package com.gymapp.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class AppLanguage { ES, EN }

enum class MuscleGroup(
    val labelEs: String,
    val labelEn: String,
    val broadCategoryEn: String,
    val broadCategoryEs: String
) {
    CHEST("Pecho", "Chest", "Chest", "Pecho"),
    BACK("Espalda", "Back", "Back", "Espalda"),
    QUADS("Cuádriceps", "Quads", "Legs", "Piernas"),
    HAMSTRINGS("Isquiotibiales", "Hamstrings", "Legs", "Piernas"),
    GLUTES("Glúteos", "Glutes", "Glutes", "Glúteos"),
    ADDUCTORS("Aductores", "Adductors", "Legs", "Piernas"),
    CALVES("Gemelos", "Calves", "Legs", "Piernas"),
    SHOULDERS("Hombros", "Shoulders", "Shoulders", "Hombros"),
    BICEPS("Bíceps", "Biceps", "Arms", "Brazos"),
    TRICEPS("Tríceps", "Triceps", "Arms", "Brazos"),
    CORE("Abdomen", "Core", "Core", "Abdomen");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ES) labelEs else labelEn

    companion object {
        fun parseCsv(csv: String): List<MuscleGroup> {
            if (csv.isBlank()) return emptyList()
            val result = mutableListOf<MuscleGroup>()
            for (raw in csv.split(',')) {
                val token = raw.trim()
                if (token.isEmpty()) continue
                val match = entries.firstOrNull { it.name.equals(token, ignoreCase = true) }
                if (match != null && match !in result) {
                    result.add(match)
                }
            }
            return result
        }

        fun toCsv(muscles: Iterable<MuscleGroup>): String =
            muscles.distinct().joinToString(",") { it.name }
    }
}

enum class SetType(val labelEs: String, val labelEn: String) {
    WORKING("Serie", "Working"),
    WARMUP("Calentamiento", "Warmup"),
    FEEDER("Aproximación", "Feeder");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ES) labelEs else labelEn
}

/** Patrón/ángulo de movimiento: base de la cobertura de rutina (WP6) y del calentamiento por patrón (WP2). */
enum class MovementSlot(val labelEs: String, val labelEn: String) {
    PUSH_H("Empuje horizontal", "Horizontal push"),
    PUSH_H_INC("Empuje horizontal inclinado", "Incline horizontal push"),
    PUSH_V("Empuje vertical", "Vertical push"),
    PULL_V("Tirón vertical", "Vertical pull"),
    PULL_H("Tirón horizontal", "Horizontal pull"),
    SH_EXT("Extensión de hombro", "Shoulder extension"),
    SH_ABD("Abducción de hombro", "Shoulder abduction"),
    SH_HABD("Rotación externa / face pull", "External rotation / face pull"),
    ELBOW_FLEX_SUP("Flexión de codo supinada", "Supinated elbow flexion"),
    ELBOW_FLEX_NEU("Flexión de codo neutra", "Neutral elbow flexion"),
    ELBOW_EXT_OVER("Extensión de codo sobre la cabeza", "Overhead elbow extension"),
    ELBOW_EXT_PUSH("Extensión de codo empujando", "Pushdown elbow extension"),
    KNEE_PUSH("Empuje de rodilla", "Knee push"),
    KNEE_EXT("Extensión de rodilla", "Knee extension"),
    HIP_HINGE("Bisagra de cadera", "Hip hinge"),
    HIP_EXT("Extensión de cadera", "Hip extension"),
    KNEE_FLEX("Flexión de rodilla", "Knee flexion"),
    HIP_ADD("Aducción de cadera", "Hip adduction"),
    PLANTARFLEX("Flexión plantar", "Plantarflexion"),
    CORE_EXT("Core anti-extensión", "Core anti-extension"),
    CORE_FLEX("Flexión de core", "Core flexion"),
    CORE_ROT("Rotación de core", "Core rotation");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ES) labelEs else labelEn

    companion object {
        fun parse(raw: String): MovementSlot? = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

enum class OverrideType {
    REST_MANUAL,
    GYM_CLOSED,
    GYM_OPEN_SPECIAL,
    FORCED_ROUTINE,
    SKIPPED_MISSED
}

enum class GoalTargetScope { EXERCISE, ROUTINE }

enum class GoalType { RIR_BASED, REP_BASED }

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
    val isCustom: Boolean = false,
    val primaryMuscles: String = "",
    val secondaryMuscles: String = "",
    val movementPattern: String = "COMPOUND",
    val alternativeSlugs: String = "",
    /** Slot de patrón/ángulo (ver MovementSlot); vacío en ejercicios viejos o custom sin configurar. */
    val slot: String = "",
    // --- Metadatos finos (WP11b): para cobertura, sustitutos y calentamiento ---
    val plane: String = "",
    val length: String = "MEDIUM",
    val unilateral: Boolean = false,
    val resistanceProfile: String = "BELL",
    val technicalLevel: Int = 1,
    /** Contraindicaciones separadas por coma (ej. "shoulder,lower_back"). */
    val contraindications: String = ""
) {
    fun displayName(lang: AppLanguage): String = if (lang == AppLanguage.ES) nameEs else nameEn
    fun secondaryName(lang: AppLanguage): String = if (lang == AppLanguage.ES) nameEn else nameEs
    fun displayMuscle(lang: AppLanguage): String = if (lang == AppLanguage.ES) muscleGroupEs else muscleGroupEn
    fun displayEquipment(lang: AppLanguage): String = if (lang == AppLanguage.ES) equipmentEs else equipmentEn
    fun displayInstructions(lang: AppLanguage): String = if (lang == AppLanguage.ES) instructionsEs else instructionsEn

    fun primaryMuscleList(): List<MuscleGroup> = MuscleGroup.parseCsv(primaryMuscles)
    fun secondaryMuscleList(): List<MuscleGroup> = MuscleGroup.parseCsv(secondaryMuscles)
    fun allWorkedMuscles(): List<MuscleGroup> = (primaryMuscleList() + secondaryMuscleList()).distinct()
    fun alternativeSlugList(): List<String> =
        alternativeSlugs.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun movementSlot(): MovementSlot? = MovementSlot.parse(slot)

    fun isCompound(): Boolean = movementPattern.equals("COMPOUND", ignoreCase = true)

    fun matchesQuery(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return nameEn.contains(q, ignoreCase = true) ||
            nameEs.contains(q, ignoreCase = true) ||
            muscleGroupEn.contains(q, ignoreCase = true) ||
            muscleGroupEs.contains(q, ignoreCase = true) ||
            equipmentEn.contains(q, ignoreCase = true) ||
            equipmentEs.contains(q, ignoreCase = true) ||
            allWorkedMuscles().any {
                it.labelEs.contains(q, ignoreCase = true) || it.labelEn.contains(q, ignoreCase = true)
            }
    }
}

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Última vez que se descartó la sugerencia de guardar el orden real (WP4). */
    val orderSuggestionDismissedAt: Long? = null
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
    val restSeconds: Int = 90,
    val targetRir: Int? = null,
    val muscleBlockOrder: Int = 0,
    /** Series de calentamiento planificadas para este ejercicio (no cuentan como series efectivas). */
    val warmupSets: Int = 0
)

@Entity(
    tableName = "workouts",
    indices = [Index("logicalEpochDay")]
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long? = null,
    val title: String,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val notes: String = "",
    val routineGroupId: Long? = null,
    val logicalEpochDay: Long = 0L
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
    val isCompleted: Boolean = false,
    val setType: String = if (isWarmup) SetType.WARMUP.name else SetType.WORKING.name,
    val reachedFailure: Boolean = false,
    val rir: Int? = null,
    val manualRmKg: Double? = null,
    val replacedFromExerciseId: Long? = null,
    /** Momento en que se marcó la serie; define el orden real de los ejercicios en la sesión. */
    val completedAt: Long? = null
) {
    fun effectiveSetType(): SetType {
        if (isWarmup) return SetType.WARMUP
        val parsed = SetType.entries.firstOrNull { it.name.equals(setType, ignoreCase = true) }
        return if (parsed == SetType.FEEDER) SetType.FEEDER else SetType.WORKING
    }

    fun isWorkingSet(): Boolean = effectiveSetType() == SetType.WORKING

    fun withSetType(type: SetType): WorkoutSetEntity =
        copy(setType = type.name, isWarmup = (type == SetType.WARMUP))
}

/**
 * Prescripción vigente por ejercicio para la próxima sesión (WP1).
 * Es una caché derivada del último entreno: se puede borrar sin perder datos.
 */
@Entity(tableName = "exercise_prescriptions")
data class ExercisePrescriptionEntity(
    @PrimaryKey val exerciseId: Long,
    val weightKg: Double,
    val repsMin: Int,
    val repsMax: Int,
    val rirTarget: Int,
    /** La sesión anterior falló el piso del rango: la próxima baja carga. */
    val failedFloorLastSession: Boolean = false,
    /** Sesiones seguidas sin progreso en este ejercicio (para el deload sistémico, WP8). */
    val stagnantSessions: Int = 0,
    val updatedAt: Long = 0L
)

/** Sustitución registrada en sesión: base para "hacerlo por defecto" (WP5). */
@Entity(tableName = "exercise_substitutions")
data class ExerciseSubstitutionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromExerciseId: Long,
    val toExerciseId: Long,
    val atMillis: Long,
    val completedSets: Int = 0
)

data class RoutineWithExercises(
    val routine: RoutineEntity,
    val exercises: List<ExerciseEntity>,
    val items: List<RoutineExerciseEntity> = emptyList()
)

data class WorkoutWithSets(
    val workout: WorkoutEntity,
    val sets: List<WorkoutSetEntity>
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val language: AppLanguage = AppLanguage.ES,
    val onboardingCompleted: Boolean = false,
    val openDaysMask: Int = DEFAULT_OPEN_DAYS_MASK,
    val activeRoutineGroupId: Long? = null,
    val debugDayOffsetDays: Int = 0,
    /** Al completar una serie, pasar solo a la siguiente. */
    val autoAdvanceOnComplete: Boolean = true,
    /** Replicar las series de calentamiento del ejercicio en la sesión siguiente. */
    val rememberWarmupSets: Boolean = true,
    /** Mostrar y precargar la sugerencia de sobrecarga progresiva (WP1). */
    val progressionSuggestionsEnabled: Boolean = true,
    /** Generar rampa de calentamiento por % del peso de trabajo cuando no hay calentamientos recordados (WP2). */
    val autoWarmupPercent: Boolean = true,
    val barWeightKg: Double = 20.0,
    val incrementBarKg: Double = 2.5,
    val incrementDumbbellKg: Double = 2.0,
    val incrementMachineKg: Double = 5.0,
    /** Festejos/animaciones de PR (WP7). */
    val celebrationsEnabled: Boolean = true,
    /** La próxima sesión se arranca como descarga (−50 % series) (WP8). */
    val deloadPending: Boolean = false,
    /** Día lógico en el que se descartó el diálogo de sesión salteada (WP3). */
    val missedPromptDismissedEpochDay: Long = -1L
) {
    fun isGymOpenOn(dayOfWeekIso: Int): Boolean =
        dayOfWeekIso in 1..7 && (openDaysMask and (1 shl (dayOfWeekIso - 1))) != 0

    fun withGymOpenOn(dayOfWeekIso: Int, open: Boolean): UserPreferencesEntity {
        if (dayOfWeekIso !in 1..7) return this
        val bit = 1 shl (dayOfWeekIso - 1)
        val nextMask = if (open) (openDaysMask or bit) else (openDaysMask and bit.inv())
        return copy(openDaysMask = nextMask)
    }

    companion object {
        const val DEFAULT_OPEN_DAYS_MASK: Int = 0b0011111
    }
}

@Entity(tableName = "routine_groups")
data class RoutineGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val targetDaysPerWeek: Int = 3,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "routine_group_slots",
    foreignKeys = [
        ForeignKey(
            entity = RoutineGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("groupId"),
        Index("routineId"),
        Index(value = ["groupId", "dayOfWeekIso"], unique = true)
    ]
)
data class RoutineGroupSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val dayOfWeekIso: Int,
    val routineId: Long? = null
)

data class RoutineGroupWithSlots(
    @Embedded val group: RoutineGroupEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "groupId"
    )
    val slots: List<RoutineGroupSlotEntity>
)

@Entity(
    tableName = "day_overrides",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("routineId")]
)
data class DayOverrideEntity(
    @PrimaryKey val epochDay: Long,
    val overrideType: OverrideType,
    val routineId: Long? = null
)

@Entity(
    tableName = "session_notes",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workoutId"), Index("logicalEpochDay")]
)
data class SessionNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long? = null,
    val logicalEpochDay: Long,
    val tagsCsv: String = "",
    val customText: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "goals",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("exerciseId"), Index("routineId")]
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetScope: GoalTargetScope,
    val exerciseId: Long? = null,
    val routineId: Long? = null,
    val goalType: GoalType,
    val targetSets: Int = 3,
    val targetRepsMin: Int = 8,
    val targetRepsMax: Int = 12,
    val targetRir: Int? = null,
    val targetWeightKg: Double? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
