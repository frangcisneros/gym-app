package com.gymapp.domain

import com.gymapp.data.SetType
import com.gymapp.data.WorkoutSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrDetectorTest {

    @Test
    fun evaluateSet_returnsNullOnEmptyHistoryAndInvalidOrNonWorkingCandidates() {
        val valid = WorkoutSetEntity(id = 10L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 100.0, reps = 5, isCompleted = true)
        assertNull(PrDetector.evaluateSet(valid, emptyList()))

        val prior = listOf(
            WorkoutSetEntity(id = 1L, workoutId = 1L, exerciseId = 1L, setNumber = 1, weightKg = 80.0, reps = 5, isCompleted = true)
        )
        assertNull(PrDetector.evaluateSet(valid.copy(isCompleted = false), prior))
        assertNull(PrDetector.evaluateSet(valid.copy(isWarmup = true), prior))
        assertNull(PrDetector.evaluateSet(valid.withSetType(SetType.FEEDER), prior))
        assertNull(PrDetector.evaluateSet(valid.copy(weightKg = 0.0), prior))
        assertNull(PrDetector.evaluateSet(valid.copy(reps = 0), prior))
    }

    @Test
    fun evaluateSet_ignoresWarmupFeederIncompleteAndOtherExercisePriorSets() {
        val candidate = WorkoutSetEntity(id = 10L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 90.0, reps = 5, isCompleted = true)
        val nonBaselinePrior = listOf(
            WorkoutSetEntity(id = 1L, workoutId = 1L, exerciseId = 1L, setNumber = 1, weightKg = 120.0, reps = 5, isWarmup = true, isCompleted = true),
            WorkoutSetEntity(id = 2L, workoutId = 1L, exerciseId = 1L, setNumber = 2, weightKg = 120.0, reps = 5, setType = SetType.FEEDER.name, isCompleted = true),
            WorkoutSetEntity(id = 3L, workoutId = 1L, exerciseId = 1L, setNumber = 3, weightKg = 120.0, reps = 5, isCompleted = false),
            WorkoutSetEntity(id = 4L, workoutId = 1L, exerciseId = 2L, setNumber = 1, weightKg = 150.0, reps = 5, isCompleted = true)
        )
        assertNull(PrDetector.evaluateSet(candidate, nonBaselinePrior))

        val withRealPrior = nonBaselinePrior + WorkoutSetEntity(
            id = 5L, workoutId = 1L, exerciseId = 1L, setNumber = 4, weightKg = 80.0, reps = 5, isCompleted = true
        )
        val pr = PrDetector.evaluateSet(candidate, withRealPrior)
        assertEquals(PrType.BOTH, pr?.type)
        assertEquals(80.0, pr?.previousBestWeightKg ?: 0.0, 0.001)
    }

    @Test
    fun evaluateSet_discriminatesWeightPrE1rmPrBothAndEpsilon() {
        // Prior: 100kg x 5 -> weight = 100, e1RM = 100 * (1 + 5/30) = 116.6667
        val prior = listOf(
            WorkoutSetEntity(id = 1L, workoutId = 1L, exerciseId = 1L, setNumber = 1, weightKg = 100.0, reps = 5, isCompleted = true)
        )

        // 105kg x 1 -> weight = 105 > 100 (WEIGHT_PR), e1RM = 105 < 116.67 (not E1RM_PR)
        val weightOnly = WorkoutSetEntity(id = 2L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 105.0, reps = 1, isCompleted = true)
        assertEquals(PrType.WEIGHT_PR, PrDetector.evaluateSet(weightOnly, prior)?.type)

        // 95kg x 10 -> weight = 95 < 100, e1RM = 95 * (1 + 10/30) = 126.67 > 116.67 (E1RM_PR)
        val e1rmOnly = WorkoutSetEntity(id = 3L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 95.0, reps = 10, isCompleted = true)
        assertEquals(PrType.E1RM_PR, PrDetector.evaluateSet(e1rmOnly, prior)?.type)

        // 102.5kg x 5 -> weight = 102.5 > 100 AND e1RM = 119.58 > 116.67 (BOTH)
        val both = WorkoutSetEntity(id = 4L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 102.5, reps = 5, isCompleted = true)
        assertEquals(PrType.BOTH, PrDetector.evaluateSet(both, prior)?.type)

        // Epsilon threshold > 0.01
        val withinEpsilon = WorkoutSetEntity(id = 5L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 100.005, reps = 5, isCompleted = true)
        assertNull(PrDetector.evaluateSet(withinEpsilon, prior))

        val beyondEpsilon = WorkoutSetEntity(id = 6L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 100.02, reps = 5, isCompleted = true)
        assertEquals(PrType.BOTH, PrDetector.evaluateSet(beyondEpsilon, prior)?.type)
    }

    @Test
    fun evaluateSet_selfExcludesCandidateSafelyWithZeroAndNonZeroIds() {
        val priorZeroId = WorkoutSetEntity(id = 0L, workoutId = 1L, exerciseId = 1L, setNumber = 1, weightKg = 80.0, reps = 5, isCompleted = true)
        val candidateZeroId = WorkoutSetEntity(id = 0L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 85.0, reps = 5, isCompleted = true)
        val pr = PrDetector.evaluateSet(candidateZeroId, listOf(priorZeroId, candidateZeroId))
        assertEquals(PrType.BOTH, pr?.type)

        // Candidate alone in list -> null (self-excluded, no other prior)
        assertNull(PrDetector.evaluateSet(candidateZeroId, listOf(candidateZeroId)))

        val persistedCandidate = WorkoutSetEntity(id = 42L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 85.0, reps = 5, isCompleted = true)
        assertNull(PrDetector.evaluateSet(persistedCandidate, listOf(persistedCandidate.copy())))
    }

    @Test
    fun evaluateSessionPrs_updatesRollingBaselineAcrossSessionSets() {
        val historical = listOf(
            WorkoutSetEntity(id = 1L, workoutId = 1L, exerciseId = 1L, setNumber = 1, weightKg = 80.0, reps = 5, isCompleted = true)
        )
        val set1 = WorkoutSetEntity(id = 11L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 85.0, reps = 5, isCompleted = true)
        val set2 = WorkoutSetEntity(id = 12L, workoutId = 2L, exerciseId = 1L, setNumber = 2, weightKg = 90.0, reps = 5, isCompleted = true)
        val set3 = WorkoutSetEntity(id = 13L, workoutId = 2L, exerciseId = 1L, setNumber = 3, weightKg = 87.5, reps = 5, isCompleted = true)
        // Exercise 2 has no historical baseline -> must NOT emit false PR in first session
        val firstEverEx2 = WorkoutSetEntity(id = 14L, workoutId = 2L, exerciseId = 2L, setNumber = 1, weightKg = 50.0, reps = 10, isCompleted = true)

        val prs = PrDetector.evaluateSessionPrs(listOf(set1, set2, set3, firstEverEx2), historical)
        assertEquals(2, prs.size)
        assertEquals(11L, prs[0].setId)
        assertEquals(80.0, prs[0].previousBestWeightKg, 0.001)
        assertEquals(12L, prs[1].setId)
        assertEquals(85.0, prs[1].previousBestWeightKg, 0.001)
    }

    // --- Issue #34: un drop no detona PR, solo la serie padre. ---

    @Test
    fun evaluateSet_dropSetNeverEmitsPr() {
        val prior = listOf(
            WorkoutSetEntity(id = 1L, workoutId = 1L, exerciseId = 1L, setNumber = 1, weightKg = 80.0, reps = 5, isCompleted = true)
        )
        val drop = WorkoutSetEntity(
            id = 2L, workoutId = 2L, exerciseId = 1L, setNumber = 1,
            weightKg = 120.0, reps = 8, isCompleted = true,
            dropGroupId = "drop_1", dropIndex = 1
        )
        assertNull(PrDetector.evaluateSet(drop, prior))
        // El mismo peso como serie padre sí es PR: no se apaga el detector general.
        assertEquals(PrType.BOTH, PrDetector.evaluateSet(drop.copy(dropGroupId = null, dropIndex = 0), prior)?.type)

        // En la sesión, el drop tampoco entra al baseline rodante.
        val parent = WorkoutSetEntity(
            id = 3L, workoutId = 2L, exerciseId = 1L, setNumber = 1, weightKg = 100.0, reps = 5, isCompleted = true
        )
        val prs = PrDetector.evaluateSessionPrs(listOf(parent, drop), prior)
        assertEquals(listOf(3L), prs.map { it.setId })
    }
}
