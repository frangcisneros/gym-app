package com.gymapp.domain

import com.gymapp.data.WorkoutSetEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Pure workout calculations: 1RM estimation, volume, duration formatting, and plate loading. */
object WorkoutMath {

    fun estimatedOneRepMax(weightKg: Double, reps: Int): Double {
        if (!weightKg.isFinite() || weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }

    fun totalVolumeKg(sets: List<WorkoutSetEntity>): Double =
        sets.asSequence()
            .filter { it.isCompleted && it.isWorkingSet() && it.weightKg > 0.0 && it.reps > 0 }
            .sumOf { it.weightKg * it.reps }

    fun effectiveRir(set: WorkoutSetEntity): Int? =
        if (set.reachedFailure) 0 else set.rir?.coerceAtLeast(0)

    fun syncFailureAndRir(set: WorkoutSetEntity): WorkoutSetEntity = when {
        set.reachedFailure -> set.copy(rir = 0)
        set.rir != null && set.rir <= 0 -> set.copy(reachedFailure = true, rir = 0)
        else -> set.copy(rir = set.rir?.coerceAtLeast(0))
    }

    fun withFailure(set: WorkoutSetEntity, reachedFailure: Boolean): WorkoutSetEntity =
        if (reachedFailure) {
            set.copy(reachedFailure = true, rir = 0)
        } else {
            set.copy(
                reachedFailure = false,
                rir = if (set.rir == 0) null else set.rir?.coerceAtLeast(0)
            )
        }

    fun withRir(set: WorkoutSetEntity, rir: Int?): WorkoutSetEntity {
        val normalized = rir?.coerceAtLeast(0)
        return if (normalized == 0) {
            set.copy(rir = 0, reachedFailure = true)
        } else {
            set.copy(rir = normalized, reachedFailure = false)
        }
    }

    fun effectiveRmKg(set: WorkoutSetEntity): Double {
        if (!set.isWorkingSet()) return 0.0
        val manual = set.manualRmKg
        if (manual != null && manual > 0.0) return manual
        return estimatedOneRepMax(set.weightKg, set.reps)
    }

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val secs = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, secs)
        }
    }

    fun calculatePlatesPerSide(
        targetKg: Double,
        barKg: Double = 20.0,
        availablePlates: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    ): List<Double> {
        if (targetKg <= barKg) return emptyList()
        var remaining = (targetKg - barKg) / 2.0
        val result = mutableListOf<Double>()
        for (plate in availablePlates.sortedDescending()) {
            if (plate <= 0.0) continue
            while (remaining + 1e-6 >= plate) {
                result.add(plate)
                remaining -= plate
            }
        }
        return result
    }

    /**
     * Series a crear al iniciar un ejercicio: las de calentamiento son un grupo aparte y no
     * consumen las series efectivas configuradas en la rutina.
     * @return [efectivas, calentamiento]
     */
    fun plannedSetCounts(
        defaultSets: Int,
        routineWarmupSets: Int,
        previousSets: List<WorkoutSetEntity>,
        rememberWarmups: Boolean
    ): Pair<Int, Int> {
        val previousWorking = previousSets.count { it.isWorkingSet() }
        val previousWarmup = previousSets.count { !it.isWorkingSet() }
        val working = maxOf(defaultSets, previousWorking).coerceIn(1, 8)
        val warmups = if (rememberWarmups) maxOf(routineWarmupSets, previousWarmup) else routineWarmupSets
        return working to warmups.coerceIn(0, 6)
    }

    /**
     * Etiqueta de la serie según su posición dentro de su grupo (efectivas o calentamiento).
     * [includeTotal] = false deja solo "Serie 2" / "Calent. 1", para las pills de navegación.
     */
    fun setPositionLabel(
        set: WorkoutSetEntity,
        exerciseSets: List<WorkoutSetEntity>,
        isEs: Boolean,
        includeTotal: Boolean = true
    ): String {
        val working = set.isWorkingSet()
        val group = exerciseSets.filter { it.isWorkingSet() == working }
        val index = group.indexOfFirst { it === set }
            .let { if (it >= 0) it else group.indexOfFirst { other -> other.id == set.id }.coerceAtLeast(0) }
        val position = index + 1
        return when {
            working && includeTotal -> if (isEs) "Serie $position de ${group.size}" else "Set $position of ${group.size}"
            working -> if (isEs) "Serie $position" else "Set $position"
            includeTotal -> if (isEs) "Calent. $position de ${group.size}" else "Warmup $position of ${group.size}"
            else -> if (isEs) "Calent. $position" else "Warmup $position"
        }
    }

    fun formatWeight(kg: Double): String {
        val rounded = kg.roundToLong()
        return if (abs(kg - rounded) < 1e-4) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", kg).trimEnd('0').trimEnd('.')
        }
    }
}
