package com.gymapp.domain

/** Rutina perdida con lo mínimo para redistribuir su volumen: compuestos clave y músculos. */
data class MissedRoutineInfo(
    val routineId: Long,
    val name: String,
    val compoundExerciseIds: List<Long>,
    val muscleGroups: Set<String>
)

/** Las tres respuestas posibles ante un día perdido (03 R5). */
enum class RecoveryOption { A_FREQUENCY_2, B_SHORT_FULL_BODY, C_FREQUENCY_1 }

/**
 * Opción calculada para recuperar un día perdido. Sólo sugiere ejercicios y series extra: nunca
 * reescribe la rutina guardada.
 */
data class RecoveryPlan(
    val option: RecoveryOption,
    val recommended: Boolean,
    val exerciseIds: List<Long>,
    val setsPerExercise: Int,
    val estimatedMinutes: Int,
    val costNote: String
)

/**
 * Reglas del flujo "falté un día" (03 §5, §8 y R5).
 *
 * A: hasta 2 compuestos por rutina perdida (máx. 4), 2 series; requiere ≥2 días abiertos y
 * ≥60 min. B: full body corto con 3 compuestos en round-robin, 2 series; requiere ≥1 día y
 * ≥30 min. C: fallback que no reasigna sesiones; 1 serie extra de los compuestos perdidos en las
 * próximas sesiones, así que siempre es viable. Planes en orden A, B, C; la primera viable queda
 * recomendada.
 */
object MissedDayPlanner {

    private const val A_MIN_DAYS = 2
    private const val A_MIN_MINUTES = 60
    private const val A_MAX_EXERCISES = 4
    private const val A_COMPOUNDS_PER_ROUTINE = 2
    private const val A_SETS = 2
    private const val A_MINUTES = 60

    private const val B_MIN_DAYS = 1
    private const val B_MIN_MINUTES = 30
    private const val B_EXERCISES = 3
    private const val B_SETS = 2
    private const val B_MINUTES = 30

    private const val C_SETS = 1

    /** Devuelve las opciones viables en orden A, B, C, con la recomendada marcada. */
    fun plan(
        missed: List<MissedRoutineInfo>,
        availableDays: Int,
        availableMinutes: Int
    ): List<RecoveryPlan> {
        if (missed.isEmpty()) return emptyList()
        val muscles = missed.flatMap { it.muscleGroups }.filter { it.isNotBlank() }.distinct()

        val plans = mutableListOf<RecoveryPlan>()
        if (availableDays >= A_MIN_DAYS && availableMinutes >= A_MIN_MINUTES) {
            plans += RecoveryPlan(
                option = RecoveryOption.A_FREQUENCY_2,
                recommended = false,
                exerciseIds = keyCompounds(missed),
                setsPerExercise = A_SETS,
                estimatedMinutes = A_MINUTES,
                costNote = "Sesión de ~$A_MINUTES min; el volumen perdido no se recupera completo y los accesorios quedan afuera."
            )
        }
        if (availableDays >= B_MIN_DAYS && availableMinutes >= B_MIN_MINUTES) {
            plans += RecoveryPlan(
                option = RecoveryOption.B_SHORT_FULL_BODY,
                recommended = false,
                exerciseIds = shortFullBody(missed),
                setsPerExercise = B_SETS,
                estimatedMinutes = B_MINUTES,
                costNote = "Sesión de ~$B_MINUTES min con $B_EXERCISES compuestos; el volumen semanal queda por debajo del objetivo."
            )
        }
        plans += RecoveryPlan(
            option = RecoveryOption.C_FREQUENCY_1,
            recommended = false,
            exerciseIds = missed.flatMap { it.compoundExerciseIds }.distinct(),
            setsPerExercise = C_SETS,
            estimatedMinutes = 0,
            costNote = costNoteC(muscles)
        )
        return plans.mapIndexed { index, plan -> plan.copy(recommended = index == 0) }
    }

    /** La opción marcada como recomendada; si la lista no trae marca, la primera. */
    fun recommended(plans: List<RecoveryPlan>): RecoveryPlan? =
        plans.firstOrNull { it.recommended } ?: plans.firstOrNull()

    /** A: 1-2 compuestos por rutina perdida, sin repetir, con tope global de 4 ejercicios. */
    private fun keyCompounds(missed: List<MissedRoutineInfo>): List<Long> {
        val picked = LinkedHashSet<Long>()
        for (routine in missed) {
            var fromThisRoutine = 0
            for (exerciseId in routine.compoundExerciseIds) {
                if (picked.size == A_MAX_EXERCISES) return picked.toList()
                if (fromThisRoutine == A_COMPOUNDS_PER_ROUTINE) break
                if (picked.add(exerciseId)) fromThisRoutine++
            }
        }
        return picked.toList()
    }

    /** B: round-robin de las rutinas perdidas hasta juntar 3 compuestos distintos. */
    private fun shortFullBody(missed: List<MissedRoutineInfo>): List<Long> {
        val picked = LinkedHashSet<Long>()
        var round = 0
        while (picked.size < B_EXERCISES) {
            var consumedAny = false
            for (routine in missed) {
                val exerciseId = routine.compoundExerciseIds.getOrNull(round) ?: continue
                consumedAny = true
                picked.add(exerciseId)
                if (picked.size == B_EXERCISES) break
            }
            if (!consumedAny) break
            round++
        }
        return picked.toList()
    }

    private fun costNoteC(muscles: List<String>): String {
        val where = if (muscles.isEmpty()) "los músculos afectados" else muscles.joinToString(", ")
        return "Perdés ~2 series de $where esta semana; no se reasigna la sesión."
    }
}
