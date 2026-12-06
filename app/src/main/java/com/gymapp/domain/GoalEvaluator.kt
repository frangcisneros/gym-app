package com.gymapp.domain

import com.gymapp.data.GoalEntity
import com.gymapp.data.GoalTargetScope
import com.gymapp.data.GoalType
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity

data class GoalProgress(
    val goalId: Long,
    val completedSets: Int,
    val targetSets: Int,
    val progressFraction: Float,
    val isAchieved: Boolean
)

object GoalEvaluator {

    fun evaluate(
        goal: GoalEntity,
        matchingSets: List<WorkoutSetEntity>
    ): GoalProgress {
        val targetSets = goal.targetSets.coerceAtLeast(1)
        val scopedSets = if (goal.targetScope == GoalTargetScope.EXERCISE) {
            val targetExId = goal.exerciseId
            if (targetExId == null) emptyList() else matchingSets.filter { it.exerciseId == targetExId }
        } else {
            matchingSets
        }

        val completedSets = scopedSets.count { setQualifies(goal, it) }
        val fraction = (completedSets.toFloat() / targetSets.toFloat()).coerceIn(0f, 1f)
        return GoalProgress(
            goalId = goal.id,
            completedSets = completedSets,
            targetSets = targetSets,
            progressFraction = fraction,
            isAchieved = completedSets >= targetSets
        )
    }

    fun evaluateForWorkout(
        goal: GoalEntity,
        workout: WorkoutEntity,
        workoutSets: List<WorkoutSetEntity>
    ): GoalProgress {
        if (goal.targetScope == GoalTargetScope.ROUTINE &&
            goal.routineId != null &&
            workout.routineId != goal.routineId
        ) {
            val targetSets = goal.targetSets.coerceAtLeast(1)
            return GoalProgress(
                goalId = goal.id,
                completedSets = 0,
                targetSets = targetSets,
                progressFraction = 0f,
                isAchieved = false
            )
        }
        return evaluate(goal, workoutSets)
    }

    private fun setQualifies(goal: GoalEntity, set: WorkoutSetEntity): Boolean {
        // Un drop pertenece a su serie padre: no suma una serie efectiva para la meta.
        if (!set.isCompleted || !set.isWorkingSet() || set.isDropSet()) return false

        val minWeight = goal.targetWeightKg
        if (minWeight != null && minWeight > 0.0 && set.weightKg + 1e-6 < minWeight) {
            return false
        }

        val minReps = goal.targetRepsMin.coerceAtLeast(1)
        val repsOk = if (goal.targetRepsMax >= minReps) {
            set.reps in minReps..goal.targetRepsMax
        } else {
            set.reps >= minReps
        }
        if (!repsOk) return false

        return when (goal.goalType) {
            GoalType.REP_BASED -> true
            GoalType.RIR_BASED -> {
                val effRir = WorkoutMath.effectiveRir(set) ?: return false
                val maxRir = (goal.targetRir ?: 0).coerceAtLeast(0)
                effRir <= maxRir
            }
        }
    }
}
