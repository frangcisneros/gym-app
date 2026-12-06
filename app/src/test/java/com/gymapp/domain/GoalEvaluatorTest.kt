package com.gymapp.domain

import com.gymapp.data.GoalEntity
import com.gymapp.data.GoalTargetScope
import com.gymapp.data.GoalType
import com.gymapp.data.SetType
import com.gymapp.data.WorkoutEntity
import com.gymapp.data.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalEvaluatorTest {

    @Test
    fun evaluate_repBasedChecksRangeOptionalWeightAndExcludesNonWorkingSets() {
        val goal = GoalEntity(
            id = 1L,
            title = "3x8-12 @ 80kg",
            targetScope = GoalTargetScope.EXERCISE,
            exerciseId = 10L,
            goalType = GoalType.REP_BASED,
            targetSets = 3,
            targetRepsMin = 8,
            targetRepsMax = 12,
            targetWeightKg = 80.0
        )

        val sets = listOf(
            // Qualified (80 x 8)
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 1, weightKg = 80.0, reps = 8, isCompleted = true),
            // Qualified (85 x 12)
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 2, weightKg = 85.0, reps = 12, isCompleted = true),
            // Rejected: below min reps
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 3, weightKg = 80.0, reps = 7, isCompleted = true),
            // Rejected: above max reps
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 4, weightKg = 80.0, reps = 13, isCompleted = true),
            // Rejected: below target weight
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 5, weightKg = 79.5, reps = 10, isCompleted = true),
            // Rejected: warmup, feeder, incomplete, wrong exerciseId
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 6, weightKg = 80.0, reps = 10, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 7, weightKg = 80.0, reps = 10, setType = SetType.FEEDER.name, isCompleted = true),
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 8, weightKg = 80.0, reps = 10, isCompleted = false),
            WorkoutSetEntity(workoutId = 1L, exerciseId = 99L, setNumber = 1, weightKg = 80.0, reps = 10, isCompleted = true)
        )

        val progress = GoalEvaluator.evaluate(goal, sets)
        assertEquals(2, progress.completedSets)
        assertEquals(3, progress.targetSets)
        assertEquals(2f / 3f, progress.progressFraction, 0.001f)
        assertFalse(progress.isAchieved)
    }

    @Test
    fun evaluate_rirBasedTreatsReachedFailureAsZeroRir() {
        val rirTwoGoal = GoalEntity(
            id = 2L,
            title = "3x6-10 @ RIR <= 2",
            targetScope = GoalTargetScope.EXERCISE,
            exerciseId = 10L,
            goalType = GoalType.RIR_BASED,
            targetSets = 3,
            targetRepsMin = 6,
            targetRepsMax = 10,
            targetRir = 2
        )

        val sets = listOf(
            // Qualified: reachedFailure = true overrides stale rir = 4 to effectiveRir = 0 <= 2
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 1, weightKg = 0.0, reps = 8, isCompleted = true, reachedFailure = true, rir = 4),
            // Qualified: rir = 2 <= 2
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 2, weightKg = 0.0, reps = 9, isCompleted = true, reachedFailure = false, rir = 2),
            // Qualified: rir = 0 <= 2
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 3, weightKg = 0.0, reps = 6, isCompleted = true, reachedFailure = false, rir = 0),
            // Rejected: rir = 3 > 2
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 4, weightKg = 0.0, reps = 8, isCompleted = true, reachedFailure = false, rir = 3),
            // Rejected: no rir and no failure
            WorkoutSetEntity(workoutId = 1L, exerciseId = 10L, setNumber = 5, weightKg = 0.0, reps = 8, isCompleted = true, reachedFailure = false, rir = null)
        )

        val progress = GoalEvaluator.evaluate(rirTwoGoal, sets)
        assertEquals(3, progress.completedSets)
        assertEquals(1.0f, progress.progressFraction, 0.001f)
        assertTrue(progress.isAchieved)

        // Failure-only goal (targetRir = 0)
        val failureGoal = rirTwoGoal.copy(targetSets = 2, targetRir = 0)
        val failureProgress = GoalEvaluator.evaluate(failureGoal, sets)
        assertEquals(2, failureProgress.completedSets)
        assertTrue(failureProgress.isAchieved)
    }

    @Test
    fun evaluate_routineScopeAndBoundaries() {
        val routineGoal = GoalEntity(
            id = 3L,
            title = "Routine 3 sets of 8+",
            targetScope = GoalTargetScope.ROUTINE,
            routineId = 5L,
            goalType = GoalType.REP_BASED,
            targetSets = 3,
            targetRepsMin = 8,
            targetRepsMax = 0 // open-ended >= 8
        )

        val workoutSets = (1..5).map { idx ->
            WorkoutSetEntity(workoutId = 1L, exerciseId = idx.toLong(), setNumber = 1, weightKg = 50.0, reps = 15, isCompleted = true)
        }

        // Over-completion clamps progressFraction to 1.0f
        val matchingWorkout = WorkoutEntity(id = 1L, routineId = 5L, title = "Push")
        val matched = GoalEvaluator.evaluateForWorkout(routineGoal, matchingWorkout, workoutSets)
        assertEquals(5, matched.completedSets)
        assertEquals(1.0f, matched.progressFraction, 0.001f)
        assertTrue(matched.isAchieved)

        // Wrong routine workout yields 0 progress
        val otherWorkout = WorkoutEntity(id = 2L, routineId = 99L, title = "Pull")
        val mismatched = GoalEvaluator.evaluateForWorkout(routineGoal, otherWorkout, workoutSets)
        assertEquals(0, mismatched.completedSets)
        assertEquals(0f, mismatched.progressFraction, 0.001f)
        assertFalse(mismatched.isAchieved)

        // Empty sets
        val empty = GoalEvaluator.evaluate(routineGoal.copy(targetSets = 0), emptyList())
        assertEquals(1, empty.targetSets)
        assertEquals(0f, empty.progressFraction, 0.001f)
        assertFalse(empty.isAchieved)

        // EXERCISE-scoped goal with exerciseId == null yields 0 completed sets
        val missingExerciseGoal = GoalEntity(
            id = 4L,
            title = "Unbound exercise goal",
            targetScope = GoalTargetScope.EXERCISE,
            exerciseId = null,
            goalType = GoalType.REP_BASED,
            targetSets = 2,
            targetRepsMin = 8,
            targetRepsMax = 12
        )
        val unboundProgress = GoalEvaluator.evaluate(missingExerciseGoal, workoutSets)
        assertEquals(0, unboundProgress.completedSets)
        assertEquals(0f, unboundProgress.progressFraction, 0.001f)
        assertFalse(unboundProgress.isAchieved)
    }

    // --- Issue #34: un drop no suma serie efectiva para la meta. ---

    @Test
    fun evaluate_dropSetDoesNotCountAsExtraSet() {
        val goal = GoalEntity(
            id = 5L,
            title = "2x8-12 @ 80kg",
            targetScope = GoalTargetScope.EXERCISE,
            exerciseId = 10L,
            goalType = GoalType.REP_BASED,
            targetSets = 2,
            targetRepsMin = 8,
            targetRepsMax = 12,
            targetWeightKg = 80.0
        )
        val parent = WorkoutSetEntity(
            workoutId = 1L, exerciseId = 10L, setNumber = 1,
            weightKg = 80.0, reps = 10, isCompleted = true
        )
        val drop = WorkoutSetEntity(
            workoutId = 1L, exerciseId = 10L, setNumber = 1,
            weightKg = 70.0, reps = 12, isCompleted = true,
            dropGroupId = "drop_1", dropIndex = 1
        )

        val progress = GoalEvaluator.evaluate(goal, listOf(parent, drop))
        assertEquals(1, progress.completedSets)
        assertEquals(0.5f, progress.progressFraction, 0.001f)
        assertFalse(progress.isAchieved)
    }
}
