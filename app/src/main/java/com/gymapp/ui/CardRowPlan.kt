package com.gymapp.ui

/**
 * Fila declarada de la card: el alto no se fija aca, se reparte por [weight].
 * [stretch] = el contenido ocupa todo el alto asignado; si es false (fila solo de texto),
 * no recibe sobrante y se queda en su minimo.
 */
internal class RowDemand(
    val key: String,
    val weight: Float,
    val touchable: Boolean,
    val priority: Int,
    val stretch: Boolean = true
)

/** Fila ya repartida, en unidades de densidad. */
internal class RowSlot(val key: String, val weight: Float, val heightDp: Float)

internal class RowPlan(val slots: List<RowSlot>, val gapDp: Float)

internal const val MIN_TOUCH_ROW_DP = 48f
internal const val MIN_TEXT_ROW_DP = 26f

/**
 * Da a cada fila su minimo y reparte el sobrante en proporcion a [weights].
 * Cuando los minimos entran, la suma de los altos es exactamente [spaceDp].
 * Si no entran, escala proporcionalmente: el llamador que tenga filas tactiles
 * debe haber quitado antes filas de texto para no pasar por esta rama.
 */
internal fun allocateHeightsDp(weights: List<Float>, mins: List<Float>, spaceDp: Float): List<Float> {
    require(weights.size == mins.size) { "weights y mins deben tener el mismo tamano" }
    if (mins.isEmpty()) return emptyList()
    val space = spaceDp.coerceAtLeast(0f)
    val sumMin = mins.sum()
    if (sumMin > space) {
        if (sumMin <= 0f) return mins
        val scale = space / sumMin
        return mins.map { it * scale }
    }
    val leftover = space - sumMin
    val extras = if (weights.sum() > 0f) {
        weights.map { leftover * it / weights.sum() }
    } else {
        List(mins.size) { leftover / mins.size }
    }
    val out = mins.mapIndexed { index, min -> min + extras[index] }.toMutableList()
    // Ajuste de redondeo: la suma queda exacta.
    out[out.lastIndex] = out.last() + (space - out.sum())
    return out
}

/**
 * Reparte el sobrante solo entre las filas que estiran, en proporcion a sus pesos.
 * Las filas que no estiran conservan su minimo. La suma sigue siendo [spaceDp].
 */
private fun allocateStretchHeightsDp(
    kept: List<RowDemand>,
    weights: List<Float>,
    mins: List<Float>,
    spaceDp: Float
): List<Float> {
    val out = mins.toMutableList()
    val leftover = spaceDp - mins.sum()
    if (leftover <= 0f) return out
    val pool = kept.indices.filter { kept[it].stretch }
    if (pool.isEmpty()) return allocateHeightsDp(weights, mins, spaceDp)
    val sumWeights = pool.sumOf { weights[it].toDouble() }.toFloat()
    if (sumWeights > 0f) {
        for (index in pool) out[index] += leftover * weights[index] / sumWeights
    } else {
        val each = leftover / pool.size
        for (index in pool) out[index] += each
    }
    // Ajuste de redondeo: la suma queda exacta.
    out[pool.last()] = out[pool.last()] + (spaceDp - out.sum())
    return out
}

/**
 * Reparte el alto disponible entre las filas declaradas y devuelve el primer intento que entra.
 *
 * Orden de reduccion (se para en el primero que deja todas las filas >= su minimo):
 *  0. todas las filas, gap base, pesos completos.
 *  1. se ocultan textos secundarios (priority 1).
 *  2. gap base -> 6 -> 4.
 *  3. se compactan los pesos del nucleo: titulo x0.55, PESO/REPS x0.85.
 *  4. se ocultan las variantes de carga (priority 3): son un selector de modo, no
 *     el aviso que el usuario necesita para decidir peso/reps.
 *  5. se ocultan banners opcionales (priority 2).
 *  6. ultimo recurso: se oculta la navegacion de series (priority 4).
 *
 * Una fila tactil nunca baja de [MIN_TOUCH_ROW_DP]. Si ni los minimos entran, se
 * devuelven los minimos (la card desborda antes que encoger un control).
 */
internal fun planCardRows(demands: List<RowDemand>, availableDp: Float, baseGapDp: Float): RowPlan {
    val baseGap = baseGapDp.coerceAtLeast(0f)
    if (demands.isEmpty()) return RowPlan(emptyList(), baseGap)

    fun minOfRow(demand: RowDemand): Float =
        if (demand.touchable) MIN_TOUCH_ROW_DP else MIN_TEXT_ROW_DP

    fun spaceFor(count: Int, gap: Float): Float =
        (availableDp - gap * (count - 1).coerceAtLeast(0)).coerceAtLeast(0f)

    fun fits(kept: List<RowDemand>, gap: Float): Boolean {
        val need = kept.fold(0f) { acc, demand -> acc + minOfRow(demand) }
        return need <= spaceFor(kept.size, gap) + 0.01f
    }

    fun dropPriority(rows: List<RowDemand>, priority: Int): List<RowDemand> {
        val kept = rows.filter { it.priority != priority }
        return kept.ifEmpty { rows }
    }

    fun compute(kept: List<RowDemand>, gap: Float, shrinkCore: Boolean): RowPlan {
        val weights = kept.map { demand ->
            demand.weight * if (!shrinkCore) 1f else when (demand.key) {
                "title" -> 0.55f
                "values" -> 0.85f
                else -> 1f
            }
        }
        val space = spaceFor(kept.size, gap)
        val mins = kept.map(::minOfRow)
        val heights = when {
            mins.sum() > space + 0.01f -> mins
            // Solo las filas que estiran reciben sobrante; las de texto se quedan en su minimo.
            kept.all { it.stretch } -> allocateHeightsDp(weights, mins, space)
            else -> allocateStretchHeightsDp(kept, weights, mins, space)
        }
        return RowPlan(
            slots = kept.mapIndexed { index, demand ->
                RowSlot(demand.key, weights[index], heights[index])
            },
            gapDp = gap
        )
    }

    val tightGap = minOf(baseGap, 6f)
    val minGap = minOf(tightGap, 4f)
    val noTexts = dropPriority(demands, 1)
    val withoutVariants = dropPriority(noTexts, 3)
    val noBanners = dropPriority(withoutVariants, 2)
    val essentials = dropPriority(noBanners, 4)
    val attempts = listOf(
        Triple(demands, baseGap, false),
        Triple(noTexts, baseGap, false),
        Triple(noTexts, tightGap, false),
        Triple(noTexts, minGap, false),
        Triple(noTexts, minGap, true),
        Triple(withoutVariants, minGap, true),
        Triple(noBanners, minGap, true),
        Triple(essentials, minGap, true)
    )
    val chosen = attempts.firstOrNull { (kept, gap, _) -> fits(kept, gap) } ?: attempts.last()
    return compute(chosen.first, chosen.second, chosen.third)
}
