package com.gymapp.ui

import android.content.Context
import com.gymapp.data.AppLanguage
import com.gymapp.data.ExerciseEntity
import java.text.Normalizer
import java.util.Locale

/** Las tres variantes visuales del gráfico de progreso, seleccionables desde la app. */
enum class ChartStyle(val key: String) {
    MINIMAL("minimal"),
    TECHNICAL("technical"),
    COMPACT("compact");

    fun label(isEs: Boolean): String = when (this) {
        MINIMAL -> if (isEs) "Minimalista" else "Minimal"
        TECHNICAL -> if (isEs) "Técnico" else "Technical"
        COMPACT -> if (isEs) "Compacto" else "Compact"
    }

    fun next(): ChartStyle = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT = MINIMAL

        fun fromKey(raw: String?): ChartStyle {
            val value = raw?.trim().orEmpty()
            if (value.isEmpty()) return DEFAULT
            return entries.firstOrNull {
                it.key.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true)
            } ?: DEFAULT
        }
    }
}

/** Persistencia liviana fuera de Room: no requiere migración de base de datos. */
object ChartStyleStore {
    const val PREFS_NAME = "gym_chart_style"
    private const val KEY = "selected_style"

    fun load(context: Context): ChartStyle {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ChartStyle.fromKey(prefs.getString(KEY, null))
    }

    fun save(context: Context, style: ChartStyle) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, style.key)
            .apply()
    }
}

data class ChartScale(val minValue: Double, val maxValue: Double) {
    val range: Double get() = (maxValue - minValue).coerceAtLeast(1.0)

    fun fractionOf(value: Double): Float =
        ((value - minValue) / range).toFloat().coerceIn(0f, 1f)
}

data class NormalizedChartPoint(
    val index: Int,
    val xFraction: Float,
    val weightFraction: Float,
    val rmFraction: Float
)

fun chartScaleFor(points: List<ProgressPoint>): ChartScale {
    if (points.isEmpty()) return ChartScale(0.0, 1.0)
    val maxVal = points.maxOf { maxOf(it.maxWeightKg, it.e1rmKg, it.rirAdjustedRmKg) }.coerceAtLeast(1.0)
    val minVal = (points.minOf { minOf(it.maxWeightKg, it.e1rmKg, it.rirAdjustedRmKg) } * 0.85).coerceAtLeast(0.0)
    return ChartScale(minVal, maxVal)
}

fun normalizeChartPoints(points: List<ProgressPoint>): List<NormalizedChartPoint> {
    if (points.isEmpty()) return emptyList()
    val scale = chartScaleFor(points)
    return points.mapIndexed { index, point ->
        NormalizedChartPoint(
            index = index,
            xFraction = if (points.size == 1) 0.5f else index / (points.size - 1).toFloat(),
            weightFraction = scale.fractionOf(point.maxWeightKg),
            rmFraction = scale.fractionOf(point.rirAdjustedRmKg)
        )
    }
}

fun chartTrendDeltaKg(points: List<ProgressPoint>): Double =
    if (points.size < 2) 0.0 else points.last().rirAdjustedRmKg - points.first().rirAdjustedRmKg

/** Promedio ponderado de 1RM ajustado por RIR, atenuando outliers explicados o detectados. */
fun weightedAvgAdjustedRm(points: List<ProgressPoint>): Double {
    var sumWeight = 0.0
    var sumValue = 0.0
    points.forEach { point ->
        val weight = if (point.isOutlier || point.outlierExplained) 0.35 else 1.0
        sumWeight += weight
        sumValue += point.rirAdjustedRmKg * weight
    }
    return if (sumWeight > 0.0) sumValue / sumWeight else 0.0
}

private val DIACRITICS = Regex("\\p{Mn}+")
private val WHITESPACE = Regex("\\s+")

fun normalizeChartSearch(raw: String): String =
    Normalizer.normalize(raw, Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .lowercase(Locale.ROOT)
        .trim()

fun matchesChartExercise(exercise: ExerciseEntity, query: String, language: AppLanguage): Boolean {
    val normalizedQuery = normalizeChartSearch(query)
    if (normalizedQuery.isEmpty()) return true
    val haystack = normalizeChartSearch(
        listOf(
            exercise.displayName(language),
            exercise.secondaryName(language),
            exercise.slug,
            exercise.displayMuscle(language),
            exercise.displayEquipment(language),
            exercise.muscleGroupEs,
            exercise.muscleGroupEn
        ).joinToString(" ")
    )
    return normalizedQuery.split(WHITESPACE).filter { it.isNotEmpty() }.all { haystack.contains(it) }
}

fun filterChartExercises(
    exercises: List<ExerciseEntity>,
    query: String,
    language: AppLanguage
): List<ExerciseEntity> =
    if (normalizeChartSearch(query).isEmpty()) exercises
    else exercises.filter { matchesChartExercise(it, query, language) }

fun toggleChartSelection(selected: List<Long>, exerciseId: Long): List<Long> =
    if (exerciseId in selected) selected.filterNot { it == exerciseId } else selected + exerciseId

fun selectedChartExercises(
    exercises: List<ExerciseEntity>,
    selectedIds: Collection<Long>
): List<ExerciseEntity> = exercises.filter { it.id in selectedIds }

data class ChartExerciseSummary(
    val exercise: ExerciseEntity,
    val sessionCount: Int,
    val latestWeightKg: Double?,
    val trendDeltaKg: Double
)

fun filterChartSummaries(
    summaries: List<ChartExerciseSummary>,
    query: String,
    language: AppLanguage
): List<ChartExerciseSummary> =
    if (normalizeChartSearch(query).isEmpty()) summaries
    else summaries.filter { matchesChartExercise(it.exercise, query, language) }

/** Agrupa por músculo respetando el orden de aparición y ordena por más sesiones y nombre. */
fun groupChartSummariesByMuscle(
    summaries: List<ChartExerciseSummary>,
    language: AppLanguage
): List<Pair<String, List<ChartExerciseSummary>>> =
    summaries
        .groupBy { it.exercise.displayMuscle(language) }
        .entries
        .map { (muscle, items) ->
            muscle to items.sortedWith(
                compareByDescending<ChartExerciseSummary> { it.sessionCount }
                    .thenBy { it.exercise.displayName(language) }
            )
        }
