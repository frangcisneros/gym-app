package com.gymapp.domain

import com.gymapp.data.SessionContextTag
import com.gymapp.data.SessionNoteEntity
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
     *
     * [override] es el orden manual guardado en el workout: sus ids existentes van primero,
     * el resto conserva la regla derivada.
     */
    fun sessionOrder(sets: List<WorkoutSetEntity>, override: List<Long>? = null): List<Long> {
        // Los drops no deciden el orden: ordenan por su serie padre, sin perder ejercicios.
        val derived = sets.groupBy { it.exerciseId }
            .mapValues { (_, group) -> group.filterNot { it.isDropSet() }.ifEmpty { group } }
            .entries
            .sortedWith(
                compareBy(
                    { entry -> entry.value.mapNotNull { it.completedAt }.minOrNull() ?: Long.MAX_VALUE },
                    { entry -> entry.value.minOf { it.id } }
                )
            )
            .map { it.key }
        if (override == null) return derived
        val existing = sets.map { it.exerciseId }.toSet()
        val head = override.filter { it in existing }.distinct()
        val headSet = head.toSet()
        return head + derived.filter { it !in headSet }
    }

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

    data class ExerciseSessionDelta(
        val exerciseId: Long,
        val currentOrder: Int,
        val previousOrder: Int?,
        val maxWeightDeltaKg: Double,
        val e1rmDeltaKg: Double,
        val avgRirDelta: Double?,
        val currentTags: List<SessionContextTag>,
        val previousTags: List<SessionContextTag>
    )

    fun compareExerciseDelta(
        exerciseId: Long,
        currentSets: List<WorkoutSetEntity>,
        previousSets: List<WorkoutSetEntity>,
        currentNotes: List<SessionNoteEntity> = emptyList(),
        previousNotes: List<SessionNoteEntity> = emptyList()
    ): ExerciseSessionDelta? {
        // Los drops son parte de su serie padre: no cuentan como serie extra en el delta.
        val currWorking = currentSets.filter {
            it.exerciseId == exerciseId && it.isCompleted && it.isWorkingSet() && !it.isDropSet() && it.weightKg > 0.0
        }
        val prevWorking = previousSets.filter {
            it.exerciseId == exerciseId && it.isCompleted && it.isWorkingSet() && !it.isDropSet() && it.weightKg > 0.0
        }
        if (currWorking.isEmpty() || prevWorking.isEmpty()) return null

        val currOrder = sessionOrder(currentSets).indexOf(exerciseId).let { if (it >= 0) it + 1 else 1 }
        val prevOrder = sessionOrder(previousSets).indexOf(exerciseId).let { if (it >= 0) it + 1 else null }
        val currMaxW = currWorking.maxOf { it.weightKg }
        val prevMaxW = prevWorking.maxOf { it.weightKg }
        val currRm = currWorking.maxOf { WorkoutMath.effectiveRmKg(it) }
        val prevRm = prevWorking.maxOf { WorkoutMath.effectiveRmKg(it) }
        val currRirs = currWorking.mapNotNull { WorkoutMath.effectiveRir(it) }
        val prevRirs = prevWorking.mapNotNull { WorkoutMath.effectiveRir(it) }
        val avgRirDelta = if (currRirs.isNotEmpty() && prevRirs.isNotEmpty()) {
            currRirs.average() - prevRirs.average()
        } else null

        return ExerciseSessionDelta(
            exerciseId = exerciseId,
            currentOrder = currOrder,
            previousOrder = prevOrder,
            maxWeightDeltaKg = currMaxW - prevMaxW,
            e1rmDeltaKg = currRm - prevRm,
            avgRirDelta = avgRirDelta,
            currentTags = currentNotes.flatMap { SessionContextTag.parseCsv(it.tagsCsv) }.distinct(),
            previousTags = previousNotes.flatMap { SessionContextTag.parseCsv(it.tagsCsv) }.distinct()
        )
    }
}
