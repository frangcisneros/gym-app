package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup
import com.gymapp.data.WorkoutSetEntity
import com.gymapp.data.WorkoutWithSets

/** Fase de la superserie al completar una serie. */
enum class SupersetStepPhase {
    /** Queda un ejercicio de la misma ronda pendiente: se salta sin descanso. */
    SAME_ROUND,
    /** La ronda cerró: arranca el descanso y el foco vuelve al primero del grupo. */
    ROUND_COMPLETE
}

data class SupersetStepResult(
    val nextExerciseId: Long?,
    val shouldStartRest: Boolean,
    val groupExerciseIds: List<Long>,
    val phase: SupersetStepPhase =
        if (shouldStartRest) SupersetStepPhase.ROUND_COMPLETE else SupersetStepPhase.SAME_ROUND
)

data class SupersetSuggestion(
    val exerciseIds: List<Long>,
    val isFromHistory: Boolean,
    val usesCount: Int = 0,
    val reasonEs: String,
    val reasonEn: String,
    val allInCurrentSession: Boolean
)

/** Lógica pura de superseries: rondas, descanso al final de la ronda, historial y recomendaciones. */
object SupersetEngine {

    private val antagonistPairs: Set<Set<MuscleGroup>> = setOf(
        setOf(MuscleGroup.CHEST, MuscleGroup.BACK),
        setOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS),
        setOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS)
    )

    /**
     * Decide si al completar [completedSet] hay que saltar a otro ejercicio de la misma ronda
     * (sin descanso) o si la ronda terminó (dispara descanso).
     */
    fun nextStepAfterSet(
        activeSets: List<WorkoutSetEntity>,
        completedSet: WorkoutSetEntity,
        orderedExerciseIds: List<Long>
    ): SupersetStepResult {
        val groupId = completedSet.supersetGroupId
            ?: return SupersetStepResult(nextExerciseId = null, shouldStartRest = true, groupExerciseIds = emptyList())

        // Consideramos el set recién completado aunque el estado todavía no se haya refrescado.
        val effectiveSets = activeSets.map { if (it.id == completedSet.id) completedSet else it }
        // Los drops pertenecen a su serie padre: no son series del grupo ni cierran ronda.
        val groupSets = effectiveSets.filter { it.supersetGroupId == groupId && !it.isDropSet() }
        val groupExIds = orderedExerciseIds.filter { exId -> groupSets.any { it.exerciseId == exId } }
            .ifEmpty { groupSets.map { it.exerciseId }.distinct() }

        if (completedSet.isDropSet()) {
            return SupersetStepResult(nextExerciseId = null, shouldStartRest = false, groupExerciseIds = groupExIds)
        }

        if (groupExIds.size < 2 || !completedSet.isWorkingSet()) {
            return SupersetStepResult(nextExerciseId = null, shouldStartRest = true, groupExerciseIds = groupExIds)
        }

        val completedWorkingByEx = groupExIds.associateWith { exId ->
            groupSets.count { it.exerciseId == exId && it.isWorkingSet() && it.isCompleted }
        }
        val myCompleted = completedWorkingByEx[completedSet.exerciseId] ?: 0
        val currentIdx = groupExIds.indexOf(completedSet.exerciseId).coerceAtLeast(0)
        val rotated = (1 until groupExIds.size).map { offset ->
            groupExIds[(currentIdx + offset) % groupExIds.size]
        }

        // Si otro ejercicio del grupo tiene menos series efectivas hechas y tiene series pendientes, sigue la ronda.
        val sameRoundNext = rotated.firstOrNull { exId ->
            val hasPending = groupSets.any { it.exerciseId == exId && it.isWorkingSet() && !it.isCompleted }
            val count = completedWorkingByEx[exId] ?: 0
            hasPending && count < myCompleted
        }
        if (sameRoundNext != null) {
            return SupersetStepResult(
                nextExerciseId = sameRoundNext,
                shouldStartRest = false,
                groupExerciseIds = groupExIds
            )
        }

        // Ronda completa: arranca el descanso y el próximo foco vuelve al primero con series efectivas
        // pendientes. Los calentamientos no cuentan: un warmup suelto no debe ganarle al primer real.
        // Si ya no hay series efectivas pendientes (serie extra/drop), el foco vuelve al primero del grupo.
        val nextRoundEx = groupExIds.firstOrNull { exId ->
            groupSets.any { it.exerciseId == exId && it.isWorkingSet() && !it.isCompleted }
        } ?: groupExIds.firstOrNull()
        return SupersetStepResult(
            nextExerciseId = nextRoundEx,
            shouldStartRest = true,
            groupExerciseIds = groupExIds,
            phase = SupersetStepPhase.ROUND_COMPLETE
        )
    }

    /** Detecta combinaciones de superseries hechas en sesiones anteriores. */
    fun historicalSupersets(
        completedWorkouts: List<WorkoutWithSets>,
        activeExerciseIds: Set<Long>
    ): List<SupersetSuggestion> {
        data class Acc(val ids: List<Long>, var count: Int, var lastAt: Long)
        val byKey = linkedMapOf<Set<Long>, Acc>()

        completedWorkouts.forEach { w ->
            val byGroup = w.sets
                .filter { !it.supersetGroupId.isNullOrBlank() }
                .groupBy { it.supersetGroupId!! }
            byGroup.values.forEach { sets ->
                val ids = sets.map { it.exerciseId }.distinct()
                if (ids.size >= 2) {
                    val key = ids.toSet()
                    val at = w.workout.finishedAt ?: w.workout.startedAt
                    val existing = byKey[key]
                    if (existing == null) {
                        byKey[key] = Acc(ids, 1, at)
                    } else {
                        existing.count += 1
                        if (at > existing.lastAt) existing.lastAt = at
                    }
                }
            }
        }

        return byKey.values
            .map { acc ->
                val allHere = acc.ids.all { it in activeExerciseIds }
                val anyHere = acc.ids.any { it in activeExerciseIds }
                val timesEs = if (acc.count == 1) "Hecha 1 vez" else "Hecha ${acc.count} veces"
                val timesEn = if (acc.count == 1) "Done once" else "Done ${acc.count}x"
                SupersetSuggestion(
                    exerciseIds = acc.ids,
                    isFromHistory = true,
                    usesCount = acc.count,
                    reasonEs = if (allHere) "$timesEs • en esta rutina" else timesEs,
                    reasonEn = if (allHere) "$timesEn • in this routine" else timesEn,
                    allInCurrentSession = allHere
                ) to (if (allHere) 2 else if (anyHere) 1 else 0)
            }
            .sortedWith(
                compareByDescending<Pair<SupersetSuggestion, Int>> { it.second }
                    .thenByDescending { it.first.usesCount }
            )
            .map { it.first }
    }

    /** Recomienda superseries nuevas compatibles con los ejercicios de la sesión actual. */
    fun recommendedSupersets(
        activeStandaloneExercises: List<ExerciseEntity>,
        allExercises: List<ExerciseEntity>,
        historicalKeys: Set<Set<Long>>,
        limit: Int = 4
    ): List<SupersetSuggestion> {
        if (activeStandaloneExercises.isEmpty()) return emptyList()

        val candidates = mutableListOf<Pair<SupersetSuggestion, Int>>()
        val seenPairs = mutableSetOf<Set<Long>>()

        fun evaluatePair(a: ExerciseEntity, b: ExerciseEntity, bothInSession: Boolean) {
            if (a.id == b.id) return
            val key = setOf(a.id, b.id)
            if (key in historicalKeys || !seenPairs.add(key)) return

            val primA = a.primaryMuscleList().toSet()
            val primB = b.primaryMuscleList().toSet()
            if (primA.isEmpty() || primB.isEmpty()) return

            val isAntagonist = primA.any { mA -> primB.any { mB -> setOf(mA, mB) in antagonistPairs } }
            val overlapsPrimary = primA.intersect(primB).isNotEmpty()
            val overlapsAny = a.allWorkedMuscles().intersect(b.allWorkedMuscles().toSet()).isNotEmpty()

            val (score, reasonEs, reasonEn) = when {
                isAntagonist && bothInSession -> 100 to "Antagonistas • en tu rutina" to "Antagonists • in your routine"
                isAntagonist -> 70 to "Antagonistas recomendados" to "Recommended antagonists"
                !overlapsAny && bothInSession -> 85 to "Sin fatiga cruzada • en tu rutina" to "Zero overlap • in your routine"
                !overlapsPrimary && bothInSession -> 60 to "Músculos distintos • en tu rutina" to "Different muscles • in your routine"
                else -> return
            }

            candidates += SupersetSuggestion(
                exerciseIds = listOf(a.id, b.id),
                isFromHistory = false,
                reasonEs = reasonEs,
                reasonEn = reasonEn,
                allInCurrentSession = bothInSession
            ) to score
        }

        // 1. Pares dentro de la rutina actual.
        for (i in activeStandaloneExercises.indices) {
            for (j in i + 1 until activeStandaloneExercises.size) {
                evaluatePair(activeStandaloneExercises[i], activeStandaloneExercises[j], bothInSession = true)
            }
        }

        // 2. Si faltan sugerencias, emparejar ejercicios de la rutina con antagonistas del catálogo.
        if (candidates.size < limit) {
            val activeIds = activeStandaloneExercises.map { it.id }.toSet()
            for (a in activeStandaloneExercises) {
                val primA = a.primaryMuscleList().toSet()
                val partner = allExercises.firstOrNull { b ->
                    b.id !in activeIds &&
                        setOf(a.id, b.id) !in historicalKeys &&
                        b.primaryMuscleList().any { mB -> primA.any { mA -> setOf(mA, mB) in antagonistPairs } }
                }
                if (partner != null) {
                    evaluatePair(a, partner, bothInSession = false)
                }
            }
        }

        return candidates
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }
}

private infix fun <A, B, C> Pair<A, B>.to(third: C): Triple<A, B, C> = Triple(first, second, third)
