package com.gymapp.domain

import com.gymapp.data.WorkoutSetEntity

/**
 * Comparación de la sesión en curso contra la última sesión finalizada de la misma rutina.
 * Todo lo que la UI necesita para avisar "distinto orden", "no estaba" o "sustituido".
 */
data class ExerciseComparison(
    /** Posición 1-based en la sesión anterior, null si el ejercicio no se hizo. */
    val lastSessionOrder: Int? = null,
    /** Ejercicio que la última vez ocupó el lugar de este (este no se hizo). */
    val substitutedByExerciseId: Long? = null,
    /** Ejercicio al que este reemplaza hoy en la sesión en curso. */
    val substitutedFromExerciseId: Long? = null,
    val differentOrder: Boolean = false
) {
    val hasWarning: Boolean
        get() = lastSessionOrder == null ||
            substitutedByExerciseId != null ||
            substitutedFromExerciseId != null ||
            differentOrder
}

object SessionComparison {

    /**
     * Orden real de una sesión: primero los ejercicios completados (por primer [WorkoutSetEntity.completedAt]),
     * después los pendientes en el orden en que se crearon sus series (orden de la rutina).
     */
    fun sessionOrder(sets: List<WorkoutSetEntity>): List<Long> =
        sets.groupBy { it.exerciseId }
            .entries
            .sortedWith(
                compareBy(
                    { entry -> entry.value.mapNotNull { it.completedAt }.minOrNull() ?: Long.MAX_VALUE },
                    { entry -> entry.value.minOf { it.id } }
                )
            )
            .map { it.key }

    fun compare(
        currentSets: List<WorkoutSetEntity>,
        lastSessionSets: List<WorkoutSetEntity>
    ): Map<Long, ExerciseComparison> {
        if (currentSets.isEmpty()) return emptyMap()
        val currentOrder = sessionOrder(currentSets)
        val lastOrder = sessionOrder(lastSessionSets)
        val lastPositions = lastOrder.withIndex().associate { (idx, exerciseId) -> exerciseId to idx + 1 }

        // La última sesión pudo haber sustituido un ejercicio: el sustituto guarda replacedFromExerciseId.
        val lastSubstitutions = lastSessionSets
            .groupBy { it.exerciseId }
            .mapNotNull { (exerciseId, sets) ->
                sets.firstNotNullOfOrNull { it.replacedFromExerciseId }?.let { original -> original to exerciseId }
            }
            .toMap()

        val currentPosition = currentOrder.withIndex().associate { (idx, exerciseId) -> exerciseId to idx + 1 }

        return currentOrder.associateWith { exerciseId ->
            val currentSubstitution = currentSets
                .firstOrNull { it.exerciseId == exerciseId && it.replacedFromExerciseId != null }
                ?.replacedFromExerciseId
            val lastPosition = lastPositions[exerciseId]
            ExerciseComparison(
                lastSessionOrder = lastPosition,
                substitutedByExerciseId = if (lastPosition == null) lastSubstitutions[exerciseId] else null,
                substitutedFromExerciseId = currentSubstitution,
                differentOrder = lastPosition != null && lastPosition != currentPosition[exerciseId]
            )
        }
    }
}
