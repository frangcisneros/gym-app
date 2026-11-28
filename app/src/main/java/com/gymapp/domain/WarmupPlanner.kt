package com.gymapp.domain

import kotlin.math.abs
import kotlin.math.roundToLong

/** Serie de aproximación calculada: peso redondeado al equipo y reps objetivo. */
data class WarmupSet(val weightKg: Double, val reps: Int)

/**
 * Planificador puro de la rampa de calentamiento por porcentaje del peso de trabajo (03 R6).
 *
 * Compuestos: 45 % x8, 70 % x5, 85 % x3. Aislados: 55 % x8. Todo peso se redondea al escalón
 * real del equipo y nunca queda por debajo del piso (barra vacía o primer escalón); las series
 * repetidas tras redondear se descartan (se conserva la primera). Máximo 3 series.
 */
object WarmupPlanner {

    private val COMPOUND_RAMP = listOf(0.45 to 8, 0.70 to 5, 0.85 to 3)
    private val ISOLATION_RAMP = listOf(0.55 to 8)

    private const val MAX_SETS = 3
    private const val DEFAULT_INCREMENT_KG = 2.5
    private const val EPSILON = 1e-6

    /**
     * @param workingWeightKg peso de la primera serie efectiva del ejercicio.
     * @param isCompound rampa de compuesto (3 series) o de aislado (1 serie).
     * @param isBarbell la barra vacía es el piso del equipo; si no, el piso es [incrementKg].
     * @param barWeightKg peso de la barra vacía (sólo se usa si [isBarbell]).
     * @param incrementKg escalón real del equipo (2,5 kg en barra estándar, 2 en mancuernas, etc.).
     * @return series de aproximación en orden creciente, sin pesos repetidos.
     */
    fun plan(
        workingWeightKg: Double,
        isCompound: Boolean,
        isBarbell: Boolean,
        barWeightKg: Double,
        incrementKg: Double
    ): List<WarmupSet> {
        if (!workingWeightKg.isFinite() || workingWeightKg <= 0.0) return emptyList()

        val increment = if (incrementKg.isFinite() && incrementKg > 0.0) incrementKg else DEFAULT_INCREMENT_KG
        val barWeight = if (barWeightKg.isFinite() && barWeightKg > 0.0) barWeightKg else 0.0
        val floorKg = if (isBarbell) barWeight else increment
        if (floorKg >= workingWeightKg - EPSILON) return emptyList()

        val ramp = if (isCompound) COMPOUND_RAMP else ISOLATION_RAMP
        val result = mutableListOf<WarmupSet>()
        for ((percent, reps) in ramp) {
            val rounded = roundToStep(workingWeightKg * percent, increment)
            val weightKg = rounded.coerceAtLeast(floorKg)
            if (weightKg <= 0.0) continue
            if (weightKg >= workingWeightKg - EPSILON) continue
            if (result.any { abs(it.weightKg - weightKg) < EPSILON }) continue
            result += WarmupSet(weightKg, reps)
            if (result.size == MAX_SETS) break
        }
        return result
    }

    private fun roundToStep(weightKg: Double, stepKg: Double): Double =
        (weightKg / stepKg).roundToLong() * stepKg
}
