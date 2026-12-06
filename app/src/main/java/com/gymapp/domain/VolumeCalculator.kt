package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup
import com.gymapp.data.SetType
import com.gymapp.data.WorkoutSetEntity

data class MuscleVolumeBreakdown(
    val muscle: MuscleGroup,
    val directSets: Int = 0,
    val indirectSets: Int = 0,
    val effectiveSets: Double = 0.0,
    val volumeKg: Double = 0.0,
    val shareFraction: Float = 0f
)

data class SessionVolumeSummary(
    val workingSetsCount: Int = 0,
    val warmupSetsCount: Int = 0,
    val feederSetsCount: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val totalEffectiveSets: Double = 0.0,
    val unmappedSetsCount: Int = 0,
    val unmappedVolumeKg: Double = 0.0,
    val byMuscle: Map<MuscleGroup, MuscleVolumeBreakdown> = emptyMap()
)

object VolumeCalculator {

    private class MuscleAccumulator {
        var directSets: Int = 0
        var indirectSets: Int = 0
        var effectiveSets: Double = 0.0
        var volumeKg: Double = 0.0
    }

    fun computeSessionVolume(
        sets: List<WorkoutSetEntity>,
        exercisesById: Map<Long, ExerciseEntity>
    ): SessionVolumeSummary {
        var workingSetsCount = 0
        var warmupSetsCount = 0
        var feederSetsCount = 0
        var totalVolumeKg = 0.0
        var unmappedSetsCount = 0
        var unmappedVolumeKg = 0.0
        val acc = linkedMapOf<MuscleGroup, MuscleAccumulator>()

        for (set in sets) {
            if (!set.isCompleted) continue
            when (set.effectiveSetType()) {
                SetType.WARMUP -> warmupSetsCount++
                SetType.FEEDER -> feederSetsCount++
                SetType.WORKING -> {
                    if (set.reps <= 0) continue
                    // Un drop suma volumen pero no es una serie efectiva extra: pertenece a su padre.
                    val isDrop = set.isDropSet()
                    if (!isDrop) workingSetsCount++
                    val setKg = if (set.weightKg > 0.0) set.weightKg * set.reps else 0.0
                    totalVolumeKg += setKg

                    val exercise = exercisesById[set.exerciseId]
                    val primaries = exercise?.let { resolvePrimaryMuscles(it) }.orEmpty()
                    if (primaries.isEmpty()) {
                        if (!isDrop) unmappedSetsCount++
                        unmappedVolumeKg += setKg
                    } else {
                        val primarySet = primaries.toSet()
                        for (muscle in primaries) {
                            val bucket = acc.getOrPut(muscle) { MuscleAccumulator() }
                            if (!isDrop) {
                                bucket.directSets += 1
                                bucket.effectiveSets += 1.0
                            }
                            bucket.volumeKg += setKg
                        }
                        if (!isDrop) {
                            val secondaries = exercise!!.secondaryMuscleList().filter { it !in primarySet }
                            for (muscle in secondaries) {
                                val bucket = acc.getOrPut(muscle) { MuscleAccumulator() }
                                bucket.indirectSets += 1
                                bucket.effectiveSets += 0.5
                            }
                        }
                    }
                }
            }
        }

        val totalEffectiveSets = acc.values.sumOf { it.effectiveSets }
        val byMuscle = acc.mapValues { (muscle, bucket) ->
            val share = if (totalEffectiveSets > 0.0) {
                (bucket.effectiveSets / totalEffectiveSets).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            MuscleVolumeBreakdown(
                muscle = muscle,
                directSets = bucket.directSets,
                indirectSets = bucket.indirectSets,
                effectiveSets = bucket.effectiveSets,
                volumeKg = bucket.volumeKg,
                shareFraction = share
            )
        }

        return SessionVolumeSummary(
            workingSetsCount = workingSetsCount,
            warmupSetsCount = warmupSetsCount,
            feederSetsCount = feederSetsCount,
            totalVolumeKg = totalVolumeKg,
            totalEffectiveSets = totalEffectiveSets,
            unmappedSetsCount = unmappedSetsCount,
            unmappedVolumeKg = unmappedVolumeKg,
            byMuscle = byMuscle
        )
    }

    internal fun resolvePrimaryMuscles(exercise: ExerciseEntity): List<MuscleGroup> {
        val explicit = exercise.primaryMuscleList()
        if (explicit.isNotEmpty()) return explicit
        return listOfNotNull(fallbackMuscleFromLabels(exercise))
    }

    internal fun fallbackMuscleFromLabels(exercise: ExerciseEntity?): MuscleGroup? {
        if (exercise == null) return null
        val candidates = listOf(exercise.muscleGroupEn.trim(), exercise.muscleGroupEs.trim())
            .filter { it.isNotEmpty() }
        for (label in candidates) {
            MuscleGroup.entries.firstOrNull {
                it.name.equals(label, ignoreCase = true) ||
                    it.labelEn.equals(label, ignoreCase = true) ||
                    it.labelEs.equals(label, ignoreCase = true)
            }?.let { return it }

            when (label.lowercase()) {
                "legs", "piernas" -> return MuscleGroup.QUADS
                "arms", "brazos" -> return MuscleGroup.BICEPS
                else -> MuscleGroup.entries.firstOrNull {
                    it.broadCategoryEn.equals(label, ignoreCase = true) ||
                        it.broadCategoryEs.equals(label, ignoreCase = true)
                }?.let { return it }
            }
        }
        return null
    }
}
