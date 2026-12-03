package com.gymapp.domain

import com.gymapp.data.ExerciseEntity
import com.gymapp.data.MuscleGroup
import com.gymapp.data.RoutineExerciseEntity

enum class OrderPreset(val labelEs: String, val labelEn: String) {
    BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST("Por músculo (compuestos primero)", "By muscle (compounds first)"),
    COMPOUNDS_FIRST_GLOBAL("Compuestos primero (global)", "Compounds first (global)"),
    ALTERNATING_MUSCLES("Alternando músculos", "Alternating muscles"),
    MANUAL("Orden manual", "Manual order")
}

data class RoutineDraftItem(
    val exerciseId: Long,
    val defaultSets: Int = 3,
    val restSeconds: Int = 90,
    val targetRir: Int? = null,
    val muscleBlockOrder: Int = 0,
    val warmupSets: Int = 0,
    val supersetGroupId: String? = null
)

object RoutineOrderer {

    fun primaryMuscleFor(exercise: ExerciseEntity?): MuscleGroup? {
        if (exercise == null) return null
        return exercise.primaryMuscleList().firstOrNull()
            ?: VolumeCalculator.fallbackMuscleFromLabels(exercise)
    }

    fun isCompound(exercise: ExerciseEntity?): Boolean =
        exercise?.movementPattern?.equals("ISOLATION", ignoreCase = true) != true

    fun orderExercises(
        items: List<RoutineDraftItem>,
        exercisesById: Map<Long, ExerciseEntity>,
        preset: OrderPreset,
        muscleSequence: List<MuscleGroup> = emptyList()
    ): List<RoutineDraftItem> {
        if (items.isEmpty() || preset == OrderPreset.MANUAL) {
            return items.toList()
        }
        if (items.size == 1) {
            return if (preset == OrderPreset.BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST) {
                listOf(items.first().copy(muscleBlockOrder = 0))
            } else {
                items.toList()
            }
        }

        val indexed = items.withIndex().toList()
        return when (preset) {
            OrderPreset.MANUAL -> items.toList()

            OrderPreset.COMPOUNDS_FIRST_GLOBAL -> {
                indexed
                    .sortedWith(
                        compareBy<IndexedValue<RoutineDraftItem>>(
                            { if (isCompound(exercisesById[it.value.exerciseId])) 0 else 1 },
                            { it.index }
                        )
                    )
                    .map { it.value }
            }

            OrderPreset.BY_MUSCLE_SEQUENCE_COMPOUNDS_FIRST -> {
                val fallbackAppearance = linkedMapOf<MuscleGroup?, Int>()
                val resolvedBlocks = indexed.map { iv ->
                    val ex = exercisesById[iv.value.exerciseId]
                    val primaries = ex?.let { VolumeCalculator.resolvePrimaryMuscles(it) }.orEmpty()
                    val seqIdx = if (muscleSequence.isNotEmpty()) {
                        muscleSequence.indexOfFirst { it in primaries }
                    } else {
                        -1
                    }
                    val blockRank = if (seqIdx >= 0) {
                        seqIdx
                    } else {
                        val key = primaries.firstOrNull()
                        val order = fallbackAppearance.getOrPut(key) { fallbackAppearance.size }
                        muscleSequence.size + order
                    }
                    Triple(iv, blockRank, if (isCompound(ex)) 0 else 1)
                }

                val sorted = resolvedBlocks.sortedWith(
                    compareBy<Triple<IndexedValue<RoutineDraftItem>, Int, Int>>(
                        { it.second },
                        { it.third },
                        { it.first.index }
                    )
                )

                val normalizedBlockMap = linkedMapOf<Int, Int>()
                sorted.map { (iv, blockRank, _) ->
                    val normalizedBlock = normalizedBlockMap.getOrPut(blockRank) { normalizedBlockMap.size }
                    iv.value.copy(muscleBlockOrder = normalizedBlock)
                }
            }

            OrderPreset.ALTERNATING_MUSCLES -> {
                val buckets = linkedMapOf<MuscleGroup?, MutableList<IndexedValue<RoutineDraftItem>>>()
                for (iv in indexed) {
                    val ex = exercisesById[iv.value.exerciseId]
                    val primaries = ex?.let { VolumeCalculator.resolvePrimaryMuscles(it) }.orEmpty()
                    val key = if (muscleSequence.isNotEmpty()) {
                        muscleSequence.firstOrNull { it in primaries } ?: primaries.firstOrNull()
                    } else {
                        primaries.firstOrNull()
                    }
                    buckets.getOrPut(key) { mutableListOf() }.add(iv)
                }

                val orderedKeys = buckets.keys.sortedWith(
                    compareBy<MuscleGroup?> { key ->
                        val seqIdx = if (key != null) muscleSequence.indexOf(key) else -1
                        if (seqIdx >= 0) seqIdx else Int.MAX_VALUE
                    }
                )

                val queues = orderedKeys.map { key ->
                    val sortedBucket = buckets.getValue(key).sortedWith(
                        compareBy<IndexedValue<RoutineDraftItem>>(
                            { if (isCompound(exercisesById[it.value.exerciseId])) 0 else 1 },
                            { it.index }
                        )
                    ).toMutableList()
                    key to sortedBucket
                }

                val result = mutableListOf<RoutineDraftItem>()
                var lastMuscle: MuscleGroup? = null
                var hasLast = false

                while (queues.any { it.second.isNotEmpty() }) {
                    val nonEmpty = queues.filter { it.second.isNotEmpty() }
                    val candidate = nonEmpty
                        .filter { !hasLast || it.first != lastMuscle }
                        .maxByOrNull { it.second.size }
                        ?: nonEmpty.first()
                    val picked = candidate.second.removeAt(0)
                    result.add(picked.value)
                    lastMuscle = candidate.first
                    hasLast = true
                }
                result
            }
        }
    }

    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (items.isEmpty() || fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return items.toList()
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun exercisesForMuscle(
        exercises: List<ExerciseEntity>,
        muscle: MuscleGroup,
        includeSecondary: Boolean = false
    ): List<ExerciseEntity> {
        val primaryMatches = exercises.filter { ex ->
            muscle in VolumeCalculator.resolvePrimaryMuscles(ex)
        }
        if (!includeSecondary) return primaryMatches
        val primaryIds = primaryMatches.toSet()
        val secondaryMatches = exercises.filter { ex ->
            ex !in primaryIds && muscle in ex.secondaryMuscleList()
        }
        return primaryMatches + secondaryMatches
    }

    fun groupExercisesByMuscle(
        exercises: List<ExerciseEntity>,
        includeSecondary: Boolean = false
    ): Map<MuscleGroup, List<ExerciseEntity>> =
        MuscleGroup.entries.associateWith { muscle ->
            exercisesForMuscle(exercises, muscle, includeSecondary)
        }

    fun toRoutineExerciseEntities(
        routineId: Long,
        items: List<RoutineDraftItem>
    ): List<RoutineExerciseEntity> = items.mapIndexed { index, item ->
        RoutineExerciseEntity(
            routineId = routineId,
            exerciseId = item.exerciseId,
            sortOrder = index,
            defaultSets = item.defaultSets,
            restSeconds = item.restSeconds,
            targetRir = item.targetRir,
            muscleBlockOrder = item.muscleBlockOrder,
            warmupSets = item.warmupSets,
            supersetGroupId = item.supersetGroupId
        )
    }
}
