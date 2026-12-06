package com.gymapp.domain

import com.gymapp.data.WorkoutSetEntity

enum class PrType {
    WEIGHT_PR,
    E1RM_PR,
    BOTH
}

data class PrAchievement(
    val setId: Long,
    val exerciseId: Long,
    val setNumber: Int,
    val type: PrType,
    val newWeightKg: Double,
    val previousBestWeightKg: Double,
    val newE1rmKg: Double,
    val previousBestE1rmKg: Double
)

object PrDetector {

    private const val PR_EPSILON = 0.01

    fun evaluateSet(
        candidate: WorkoutSetEntity,
        priorSets: List<WorkoutSetEntity>
    ): PrAchievement? {
        if (!isValidPrSet(candidate)) return null

        val validPrior = priorSets.filter { prior ->
            prior !== candidate &&
                (candidate.id == 0L || prior.id != candidate.id) &&
                prior.exerciseId == candidate.exerciseId &&
                isValidPrSet(prior)
        }
        if (validPrior.isEmpty()) return null

        val prevBestWeight = validPrior.maxOf { it.weightKg }
        val prevBestE1rm = validPrior.maxOf { WorkoutMath.estimatedOneRepMax(it.weightKg, it.reps) }
        val candidateE1rm = WorkoutMath.estimatedOneRepMax(candidate.weightKg, candidate.reps)

        val isWeightPr = candidate.weightKg > prevBestWeight + PR_EPSILON
        val isE1rmPr = candidateE1rm > prevBestE1rm + PR_EPSILON
        val prType = when {
            isWeightPr && isE1rmPr -> PrType.BOTH
            isWeightPr -> PrType.WEIGHT_PR
            isE1rmPr -> PrType.E1RM_PR
            else -> return null
        }

        return PrAchievement(
            setId = candidate.id,
            exerciseId = candidate.exerciseId,
            setNumber = candidate.setNumber,
            type = prType,
            newWeightKg = candidate.weightKg,
            previousBestWeightKg = prevBestWeight,
            newE1rmKg = candidateE1rm,
            previousBestE1rmKg = prevBestE1rm
        )
    }

    fun evaluateSessionPrs(
        sessionSets: List<WorkoutSetEntity>,
        historicalSets: List<WorkoutSetEntity>
    ): List<PrAchievement> {
        val baselineByExercise = historicalSets
            .asSequence()
            .filter { hist ->
                isValidPrSet(hist) && sessionSets.none { s ->
                    s === hist || (s.id != 0L && s.id == hist.id)
                }
            }
            .groupBy { it.exerciseId }
            .mapValues { (_, list) -> list.toMutableList() }
            .toMutableMap()

        val achievements = mutableListOf<PrAchievement>()
        for (candidate in sessionSets) {
            val rollingPrior = baselineByExercise[candidate.exerciseId] ?: continue
            if (rollingPrior.isEmpty()) continue
            val pr = evaluateSet(candidate, rollingPrior)
            if (pr != null) {
                achievements.add(pr)
            }
            if (isValidPrSet(candidate)) {
                rollingPrior.add(candidate)
            }
        }
        return achievements
    }

    // Un drop pertenece a su serie padre: no detona PR ni entra como baseline histórico.
    private fun isValidPrSet(set: WorkoutSetEntity): Boolean =
        set.isCompleted && set.isWorkingSet() && !set.isDropSet() && set.weightKg > 0.0 && set.reps > 0
}
