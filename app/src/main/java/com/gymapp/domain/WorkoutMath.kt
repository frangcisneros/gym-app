package com.gymapp.domain

import com.gymapp.data.AppLanguage
import com.gymapp.data.WorkoutSetEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

enum class LoadVariant(val labelEs: String, val labelEn: String) {
    DUMBBELL_PER_HAND("Por mancuerna", "Per dumbbell"),
    DUMBBELL_TOTAL("Peso total", "Total weight"),
    CABLE_PLATES("Plaquitas", "Plates"),
    CABLE_TOTAL("Peso total", "Total weight"),
    BARBELL_PER_SIDE("Discos por lado", "Plates per side"),
    BARBELL_NO_BAR("Total sin barra", "Total without bar"),
    BARBELL_WITH_BAR("Total con barra", "Total with bar"),
    MACHINE_TOTAL("Peso total", "Total weight"),
    MACHINE_PER_SIDE("Discos por lado", "Plates per side"),
    MACHINE_STACK("Plaquitas", "Pin stack");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ES) labelEs else labelEn

    companion object {
        fun parse(raw: String): LoadVariant? =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
    }
}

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

    fun rirAdjustedOneRepMax(weightKg: Double, reps: Int, rir: Int?): Double {
        if (!weightKg.isFinite() || weightKg <= 0.0 || reps <= 0) return 0.0
        val effectiveReps = reps + (rir?.coerceIn(0, 6) ?: 0)
        return estimatedOneRepMax(weightKg, effectiveReps)
    }

    /** Detecta outliers intra-usuario mediante mediana y MAD (Median Absolute Deviation). */
    fun detectOutliers(values: List<Double>): List<Boolean> {
        if (values.size < 4) return List(values.size) { false }
        val sorted = values.sorted()
        val median = sorted[sorted.size / 2]
        if (median <= 0.0) return List(values.size) { false }
        val deviations = values.map { abs(it - median) }.sorted()
        val mad = deviations[deviations.size / 2]
        val threshold = max(2.2 * mad, 0.12 * median)
        return values.map { abs(it - median) > threshold }
    }

    fun variantsForEquipment(equipmentEn: String): List<LoadVariant> = when {
        equipmentEn.contains("Dumbbell", ignoreCase = true) ->
            listOf(LoadVariant.DUMBBELL_PER_HAND, LoadVariant.DUMBBELL_TOTAL)
        equipmentEn.contains("Cable", ignoreCase = true) ->
            listOf(LoadVariant.CABLE_PLATES, LoadVariant.CABLE_TOTAL)
        equipmentEn.contains("Barbell", ignoreCase = true) ->
            listOf(LoadVariant.BARBELL_PER_SIDE, LoadVariant.BARBELL_NO_BAR, LoadVariant.BARBELL_WITH_BAR)
        equipmentEn.contains("Machine", ignoreCase = true) ->
            listOf(LoadVariant.MACHINE_TOTAL, LoadVariant.MACHINE_PER_SIDE, LoadVariant.MACHINE_STACK)
        else -> emptyList()
    }

    fun defaultVariantFor(equipmentEn: String, slug: String = ""): LoadVariant? = when {
        equipmentEn.contains("Dumbbell", ignoreCase = true) -> LoadVariant.DUMBBELL_PER_HAND
        equipmentEn.contains("Cable", ignoreCase = true) -> LoadVariant.CABLE_PLATES
        equipmentEn.contains("Barbell", ignoreCase = true) -> LoadVariant.BARBELL_WITH_BAR
        equipmentEn.contains("Machine", ignoreCase = true) -> {
            if (slug == "pec_deck" || slug == "leg_press" || slug == "t_bar_row") {
                LoadVariant.MACHINE_TOTAL
            } else {
                LoadVariant.MACHINE_STACK
            }
        }
        else -> null
    }

    fun toTotalKg(raw: Double, variant: LoadVariant?, barKg: Double, cablePlateKg: Double): Double {
        if (!raw.isFinite() || raw <= 0.0) return 0.0
        return when (variant) {
            LoadVariant.DUMBBELL_PER_HAND, LoadVariant.MACHINE_PER_SIDE -> raw * 2.0
            LoadVariant.CABLE_PLATES, LoadVariant.MACHINE_STACK -> raw * cablePlateKg.coerceAtLeast(0.5)
            LoadVariant.BARBELL_PER_SIDE -> raw * 2.0 + barKg.coerceAtLeast(0.0)
            LoadVariant.BARBELL_NO_BAR -> raw + barKg.coerceAtLeast(0.0)
            LoadVariant.DUMBBELL_TOTAL, LoadVariant.CABLE_TOTAL, LoadVariant.BARBELL_WITH_BAR, LoadVariant.MACHINE_TOTAL, null -> raw
        }
    }

    fun fromTotalKg(totalKg: Double, variant: LoadVariant?, barKg: Double, cablePlateKg: Double): Double {
        if (!totalKg.isFinite() || totalKg <= 0.0) return 0.0
        return when (variant) {
            LoadVariant.DUMBBELL_PER_HAND, LoadVariant.MACHINE_PER_SIDE -> totalKg / 2.0
            LoadVariant.CABLE_PLATES, LoadVariant.MACHINE_STACK -> totalKg / cablePlateKg.coerceAtLeast(0.5)
            LoadVariant.BARBELL_PER_SIDE -> ((totalKg - barKg.coerceAtLeast(0.0)) / 2.0).coerceAtLeast(0.0)
            LoadVariant.BARBELL_NO_BAR -> (totalKg - barKg.coerceAtLeast(0.0)).coerceAtLeast(0.0)
            LoadVariant.DUMBBELL_TOTAL, LoadVariant.CABLE_TOTAL, LoadVariant.BARBELL_WITH_BAR, LoadVariant.MACHINE_TOTAL, null -> totalKg
        }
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
        // Los drops pertenecen a una serie efectiva padre: no suman series planificadas.
        val previousWorking = previousSets.count { it.isWorkingSet() && !it.isDropSet() }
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
        // Los drops no son series efectivas propias: no cuentan en la posición ni en el total.
        val group = if (working) {
            exerciseSets.filter { it.isWorkingSet() && !it.isDropSet() }
        } else {
            exerciseSets.filter { !it.isWorkingSet() }
        }
        if (working && set.isDropSet()) {
            val parent = parentDropSet(exerciseSets, set)
            val parentIndex = group.indexOfFirst { sameSet(it, parent) }.let { if (it >= 0) it else 0 }
            val base = if (includeTotal) {
                if (isEs) "Serie ${parentIndex + 1} de ${group.size}" else "Set ${parentIndex + 1} of ${group.size}"
            } else {
                if (isEs) "Serie ${parentIndex + 1}" else "Set ${parentIndex + 1}"
            }
            return "$base · Drop ${set.dropIndex}"
        }
        val index = group.indexOfFirst { sameSet(it, set) }.let { if (it >= 0) it else 0 }
        val position = index + 1
        return when {
            working && includeTotal -> if (isEs) "Serie $position de ${group.size}" else "Set $position of ${group.size}"
            working -> if (isEs) "Serie $position" else "Set $position"
            includeTotal -> if (isEs) "Calent. $position de ${group.size}" else "Warmup $position of ${group.size}"
            else -> if (isEs) "Calent. $position" else "Warmup $position"
        }
    }

    private fun sameSet(a: WorkoutSetEntity?, b: WorkoutSetEntity?): Boolean =
        a != null && b != null && (a === b || (a.id != 0L && a.id == b.id))

    /** Serie efectiva padre de un drop: la última serie no-drop efectiva anterior en la sesión. */
    private fun parentDropSet(
        exerciseSets: List<WorkoutSetEntity>,
        drop: WorkoutSetEntity
    ): WorkoutSetEntity? {
        val index = exerciseSets.indexOfFirst { it === drop }
            .let { if (it >= 0) it else exerciseSets.indexOfFirst { other -> other.id == drop.id } }
        val before = if (index > 0) exerciseSets.subList(0, index) else emptyList()
        return before.lastOrNull { it.isWorkingSet() && !it.isDropSet() }
    }

    fun formatWeight(kg: Double): String {
        val rounded = kg.roundToLong()
        return if (abs(kg - rounded) < 1e-4) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", kg).trimEnd('0').trimEnd('.')
        }
    }

    /** Guía independiente para PESO o REPS (issue #75): nunca mezcla peso×reps en el mismo campo. */
    fun previousFieldHint(value: String?, isEs: Boolean): String? {
        val clean = value?.trim()?.takeIf { it.isNotEmpty() && it != "-" } ?: return null
        return if (isEs) "ant. $clean" else "last $clean"
    }

    /** Próximo índice tras "Completar y agregar serie" (issue #73): prioriza series pendientes sin saltearlas. */
    fun nextSetIndexAfterCompleteAndAdd(currentIndex: Int, setsBeforeAdd: List<WorkoutSetEntity>): Int {
        val safeCurrent = currentIndex.coerceAtLeast(0)
        val nextUncompleted = (safeCurrent + 1 until setsBeforeAdd.size)
            .firstOrNull { !setsBeforeAdd[it].isCompleted }
        return nextUncompleted ?: setsBeforeAdd.size
    }

    /** Siguiente número de serie monotónico aunque se hayan borrado series previas (issue #73). */
    fun nextSetNumber(existingSets: List<WorkoutSetEntity>): Int =
        (existingSets.maxOfOrNull { it.setNumber } ?: 0) + 1
}
