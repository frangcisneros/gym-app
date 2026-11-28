package com.gymapp.domain

/** Ejercicio de la rutina tal como lo consume el planificador: orden guardado, tipo y patrón (slot). */
data class RoutineCandidate(
    val exerciseId: Long,
    val order: Int,
    val isCompound: Boolean,
    val slot: String,
    val defaultSets: Int
)

/** Resultado del modo sesión corta: ejercicios elegidos, series por ejercicio y volumen resignado. */
data class ShortSessionPlan(
    val exerciseIds: List<Long>,
    val setsPerExercise: Int,
    val estimatedMinutes: Int,
    val lostWorkingSets: Int
)

/**
 * Recorta una rutina a 3-5 ejercicios cuando hay pocos minutos (03 §9 y R8).
 *
 * Compuestos primero por orden de rutina, después aislados; no repite slot si hay alternativa.
 * Series: 2 con menos de 30 min, 3 desde 30 min. Los minutos se estiman con
 * ejercicios × (series × 3 + 2) y [ShortSessionPlan.lostWorkingSets] descuenta las series
 * de la rutina que no se van a hacer.
 */
object ShortSessionPlanner {

    private const val SHORT_SESSION_SETS = 2
    private const val DEFAULT_SETS = 3
    private const val MINUTES_PER_SET = 3
    private const val TRANSITION_MINUTES = 2

    /**
     * @param minutes tiempo disponible del usuario.
     * @param candidates ejercicios de la rutina completa.
     * @param extraExerciseIds ejercicios a forzar al principio (p. ej. compuestos de un día perdido).
     */
    fun plan(
        minutes: Int,
        candidates: List<RoutineCandidate>,
        extraExerciseIds: List<Long> = emptyList()
    ): ShortSessionPlan {
        val extras = extraExerciseIds.distinct()
        if (candidates.isEmpty() && extras.isEmpty()) return ShortSessionPlan(emptyList(), 0, 0, 0)

        val setsPerExercise = if (minutes < 30) SHORT_SESSION_SETS else DEFAULT_SETS
        val cap = when {
            minutes < 20 -> 3
            minutes < 45 -> 4
            else -> 5
        }
        val ordered = candidates.sortedWith(
            compareBy<RoutineCandidate>({ if (it.isCompound) 0 else 1 }, { it.order })
        )

        val picked = mutableListOf<RoutineCandidate>()
        val usedSlots = mutableSetOf<String>()
        fun hasRoom() = extras.size + picked.size < cap

        // Primera pasada: un ejercicio por slot, en prioridad compuesto -> aislado.
        for (candidate in ordered) {
            if (!hasRoom()) break
            if (candidate.exerciseId in extras) continue
            if (picked.any { it.exerciseId == candidate.exerciseId }) continue
            if (usedSlots.add(candidate.slot)) picked += candidate
        }
        // Si sobran lugares (pocos slots distintos), completar sin inventar ejercicios.
        if (hasRoom()) {
            for (candidate in ordered) {
                if (!hasRoom()) break
                if (candidate.exerciseId in extras) continue
                if (picked.any { it.exerciseId == candidate.exerciseId }) continue
                picked += candidate
            }
        }

        val chosenIds = picked.map { it.exerciseId }
        val exerciseIds = extras + chosenIds
        val routineIds = candidates.map { it.exerciseId }.toSet()
        val performedRoutineSets = exerciseIds.distinct().count { it in routineIds } * setsPerExercise

        return ShortSessionPlan(
            exerciseIds = exerciseIds,
            setsPerExercise = setsPerExercise,
            estimatedMinutes = exerciseIds.size * (setsPerExercise * MINUTES_PER_SET + TRANSITION_MINUTES),
            lostWorkingSets = (candidates.sumOf { it.defaultSets } - performedRoutineSets).coerceAtLeast(0)
        )
    }
}
