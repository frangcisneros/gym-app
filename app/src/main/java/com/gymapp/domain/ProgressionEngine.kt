package com.gymapp.domain

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Equipamiento del ejercicio; define cómo se redondea la carga. */
enum class EquipmentKind { BARBELL, DUMBBELL, MACHINE_CABLE, BODYWEIGHT, OTHER }

/** Serie efectiva completada en la última sesión. [rir] null = el usuario contestó "no sé". */
data class SetPerformance(val weightKg: Double, val reps: Int, val rir: Int?)

/** Prescripción objetivo de la próxima sesión. */
data class ProgressionTarget(
    val weightKg: Double,
    val repsMin: Int,
    val repsMax: Int,
    val rirTarget: Int
)

/** Entrada de [ProgressionEngine]: lo hecho la última vez y el contexto del equipo. */
data class ProgressionInput(
    /** Series efectivas COMPLETADAS de la última sesión con ese ejercicio. */
    val lastWorkingSets: List<SetPerformance>,
    /** null = todavía no hay prescripción. */
    val previousTarget: ProgressionTarget?,
    val isCompound: Boolean,
    val equipment: EquipmentKind,
    /** Peso de la barra vacía (ej. 20.0); 0 para el resto. */
    val barWeightKg: Double,
    /** Escalón del equipo elegido por el usuario (ej. 2.5). */
    val incrementKg: Double,
    /** La sesión anterior falló el piso del rango: a las 2 seguidas se baja 5% [R2]. */
    val falloPisoPrevSession: Boolean = false,
    val isSmallMuscle: Boolean = false,
    val recommendRirToFailure: Boolean = false,
    val recommendSmallMuscleDropWeight: Boolean = true
)

/**
 * Doble progresión pura (sin Android): primero reps dentro del rango, después carga.
 * Reglas corregidas en docs/research/02-ciencia-sobrecarga.md (R2).
 */
object ProgressionEngine {

    const val COMPOUND_REPS_MIN = 6
    const val COMPOUND_REPS_MAX = 12
    const val ISOLATION_REPS_MIN = 10
    const val ISOLATION_REPS_MAX = 15
    const val DEFAULT_RIR_COMPOUND = 2
    const val DEFAULT_RIR_ISOLATION = 1

    /** Rango de reps por tipo de ejercicio: 5-30 reps son equivalentes para hipertrofia. */
    fun repsRange(isCompound: Boolean): IntRange =
        if (isCompound) COMPOUND_REPS_MIN..COMPOUND_REPS_MAX else ISOLATION_REPS_MIN..ISOLATION_REPS_MAX

    /** Prescripción inicial sin carga; [rirTarget] null usa el default del tipo. */
    fun defaultTarget(isCompound: Boolean, rirTarget: Int?): ProgressionTarget {
        val range = repsRange(isCompound)
        return ProgressionTarget(
            weightKg = 0.0,
            repsMin = range.first,
            repsMax = range.last,
            rirTarget = rirTarget ?: if (isCompound) DEFAULT_RIR_COMPOUND else DEFAULT_RIR_ISOLATION
        )
    }

    /**
     * Qué cargar en la próxima sesión.
     * Con prescripción previa la devuelve tal cual; sin ella deriva un target inicial desde
     * la serie más pesada. Devuelve null si no hay ninguna señal (sin target y sin series).
     */
    fun suggestion(input: ProgressionInput): ProgressionTarget? {
        input.previousTarget?.let { return it }
        if (input.lastWorkingSets.isEmpty()) return null
        val heaviest = input.lastWorkingSets.maxOf { it.weightKg }
        val range = repsRange(input.isCompound)
        val last = input.lastWorkingSets.last()
        val defaultTarget = defaultTarget(input.isCompound, null)
        // Si la última sesión falló por debajo del piso del rango (ej. 90×4 en compuesto),
        // ajustar el peso sugerido al piso del rango para no repetir una carga fallada.
        if (last.weightKg > 0.0 && last.reps in 1 until range.first && (last.rir == 0 || last.rir == null)) {
            val adjusted = adjustedTargetForFailureOrLowReps(
                last = last,
                performedSets = input.lastWorkingSets,
                targetReps = range.first,
                repsMax = range.last,
                desiredRir = defaultTarget.rirTarget,
                equipment = input.equipment,
                incrementKg = input.incrementKg,
                barWeightKg = input.barWeightKg
            )
            if (adjusted.weightKg > 0.0) return adjusted
        }
        // Sin prescripción previa se arranca desde lo que realmente hizo (su serie más floja),
        // no desde el piso del rango: evita sugerir una regresión al migrar datos viejos.
        val performedReps = input.lastWorkingSets.minOf { it.reps }.coerceIn(range.first, range.last)
        return defaultTarget.copy(
            weightKg = roundWeight(heaviest, input.equipment, input.incrementKg, input.barWeightKg),
            repsMin = performedReps
        )
    }

    /**
     * Target para la sesión abierta (issues #30/#32/#71): si ya se hicieron series efectivas hoy,
     * la sugerencia se ancla a la última serie real en vez de mostrar la prescripción guardada.
     * Si la serie falló o quedó por debajo del rango/promedio habitual, ajusta la carga para
     * poder completar las repeticiones requeridas según el historial, caída intra-sesión y RIR.
     * Sin series, o si lo hecho coincide con el plan, devuelve [planned] sin tocar.
     */
    fun inSessionTarget(
        planned: ProgressionTarget,
        performedSets: List<SetPerformance>,
        historicalWorkingSets: List<SetPerformance> = emptyList(),
        isCompound: Boolean = true,
        equipment: EquipmentKind = EquipmentKind.OTHER,
        incrementKg: Double = 2.5,
        barWeightKg: Double = 0.0
    ): ProgressionTarget {
        if (performedSets.isEmpty()) return planned
        val range = repsRange(isCompound)
        val typicalReps = typicalRepsFor(historicalWorkingSets, planned.repsMin, range)
        val last = performedSets.last()

        val failedOrMissedFloor = last.reps < typicalReps && (last.rir == 0 || last.reps < range.first)
        val intraSessionDropAtFailure = last.rir == 0 &&
            performedSets.size >= 2 &&
            last.reps < performedSets.first().reps
        if (last.weightKg > 0.0 && last.reps > 0 && (failedOrMissedFloor || intraSessionDropAtFailure)) {
            val firstReps = performedSets.first().reps.coerceIn(range.first, range.last)
            val targetReps = if (intraSessionDropAtFailure) maxOf(typicalReps, firstReps) else typicalReps
            return adjustedTargetForFailureOrLowReps(
                last = last,
                performedSets = performedSets,
                targetReps = targetReps,
                repsMax = maxOf(targetReps, planned.repsMax),
                desiredRir = planned.rirTarget.coerceIn(0, 2),
                equipment = equipment,
                incrementKg = incrementKg,
                barWeightKg = barWeightKg
            )
        }

        val differs = performedSets.any { set ->
            kotlin.math.abs(set.weightKg - planned.weightKg) > 1e-6 ||
                set.reps !in planned.repsMin..planned.repsMax
        }
        if (!differs) return planned
        val maxWeight = performedSets.maxOf { it.weightKg }
        val maxReps = performedSets.maxOf { it.reps }
        return ProgressionTarget(
            weightKg = last.weightKg.coerceAtMost(maxWeight),
            repsMin = last.reps.coerceAtMost(maxReps),
            repsMax = maxOf(last.reps, planned.repsMax),
            rirTarget = last.rir ?: planned.rirTarget
        )
    }

    private fun typicalRepsFor(
        historicalWorkingSets: List<SetPerformance>,
        plannedRepsMin: Int,
        range: IntRange
    ): Int {
        val valid = historicalWorkingSets.filter { it.reps > 0 }
        return if (valid.size >= 2) {
            valid.map { it.reps }.average().roundToInt().coerceIn(range.first, range.last)
        } else {
            plannedRepsMin.coerceIn(range.first, range.last)
        }
    }

    private fun adjustedTargetForFailureOrLowReps(
        last: SetPerformance,
        performedSets: List<SetPerformance>,
        targetReps: Int,
        repsMax: Int,
        desiredRir: Int,
        equipment: EquipmentKind,
        incrementKg: Double,
        barWeightKg: Double
    ): ProgressionTarget {
        val lastE1rm = WorkoutMath.rirAdjustedOneRepMax(last.weightKg, last.reps, last.rir)
        val dropRatio = if (performedSets.size >= 2) {
            val prev = performedSets[performedSets.lastIndex - 1]
            val prevE1rm = WorkoutMath.rirAdjustedOneRepMax(prev.weightKg, prev.reps, prev.rir)
            if (prevE1rm > 0.0 && lastE1rm < prevE1rm) {
                (lastE1rm / prevE1rm).coerceIn(0.85, 0.98)
            } else {
                1.0
            }
        } else {
            1.0
        }
        val fatigueFactor = if (last.rir == 0) minOf(dropRatio, 0.95) else dropRatio
        val expectedNextE1rm = lastE1rm * fatigueFactor
        val rawWeight = expectedNextE1rm / (1.0 + (targetReps + desiredRir) / 30.0)
        val rounded = roundWeight(rawWeight, equipment, incrementKg, barWeightKg)
        val step = incrementKg.coerceAtLeast(0.5)
        val oneStepDown = roundWeight(
            (last.weightKg - step).coerceAtLeast(0.0),
            equipment,
            incrementKg,
            barWeightKg
        )
        val finalWeight = if (oneStepDown > 0.0 && oneStepDown < last.weightKg) {
            minOf(rounded, oneStepDown)
        } else {
            rounded
        }
        return ProgressionTarget(
            weightKg = finalWeight,
            repsMin = targetReps,
            repsMax = repsMax,
            rirTarget = desiredRir
        )
    }

    /**
     * Target nuevo después de completar el ejercicio, usando [ProgressionInput.lastWorkingSets]
     * como la sesión recién hecha. Tres estados: tope del rango -> +peso; objetivo cumplido ->
     * +1 rep; no cumplió -> mismo target. Null sólo si no hay prescripción ni series.
     */
    fun advance(input: ProgressionInput): ProgressionTarget? {
        val target = input.previousTarget ?: return suggestion(input)
        val sets = input.lastWorkingSets
        if (sets.isEmpty()) return target

        val rirOk = rirOk(sets, target.rirTarget)
        val atTop = sets.all { it.reps >= target.repsMax } && rirOk
        val metTarget = sets.all { it.reps >= target.repsMin } && rirOk
        val missedFloor = sets.last().reps < target.repsMin

        smallMuscleDropAdvice(input)?.let { droppedWeight ->
            return target.copy(
                weightKg = droppedWeight,
                repsMin = 12,
                repsMax = ISOLATION_REPS_MAX
            )
        }
        compoundLightDropAdvice(input)?.let { droppedWeight ->
            return target.copy(
                weightKg = droppedWeight,
                repsMin = 8,
                repsMax = COMPOUND_REPS_MAX
            )
        }

        // Estancamiento local: recién la 2ª sesión seguida bajo el piso justifica bajar carga [R2].
        if (missedFloor && input.falloPisoPrevSession && target.weightKg > 0.0) {
            return target.copy(weightKg = round(input, target.weightKg * 0.95))
        }
        if (atTop) {
            // Puente: si el escalón supera 10% de la carga se suma una rep en vez de saltar el peso.
            return if (input.incrementKg > target.weightKg * 0.10) {
                target.copy(repsMin = minOf(target.repsMin + 1, target.repsMax + 1))
            } else {
                // Al subir carga se vuelve al piso del rango: el ciclo de reps se reinicia.
                target.copy(
                    weightKg = round(input, target.weightKg + input.incrementKg),
                    repsMin = repsRange(input.isCompound).first
                )
            }
        }
        if (input.recommendRirToFailure && sets.all { it.rir != null && it.rir >= 2 && it.reps >= target.repsMin }) {
            val avgRir = sets.mapNotNull { it.rir }.average().toInt().coerceAtLeast(2)
            val suggested = recommendWeightForFailure(
                weightKg = target.weightKg,
                reps = sets.map { it.reps }.average().toInt().coerceAtLeast(1),
                rir = avgRir,
                equipment = input.equipment,
                incrementKg = input.incrementKg,
                barWeightKg = input.barWeightKg
            )
            if (suggested > target.weightKg) {
                return target.copy(weightKg = suggested)
            }
        }
        if (metTarget) {
            return target.copy(repsMin = minOf(target.repsMin + 1, target.repsMax))
        }
        // Chip "4+" en todas las series con el piso cumplido: el peso quedó liviano, subir un escalón.
        val explicitTooLight = sets.all { it.rir != null && it.rir >= 4 } &&
            sets.all { it.reps >= target.repsMin }
        return if (explicitTooLight) {
            target.copy(
                weightKg = round(input, target.weightKg + input.incrementKg),
                repsMin = repsRange(input.isCompound).first
            )
        } else {
            target
        }
    }

    /**
     * Evidencia científica (Schoenfeld et al.): en aislamiento de músculos chicos (deltoides lateral,
     * bíceps, tríceps, gemelos), bajar de 10 reps compromete técnica/articulaciones; se sugiere
     * bajar carga para trabajar entre 10 y 20 reps cerca del fallo.
     */
    fun smallMuscleDropAdvice(input: ProgressionInput): Double? {
        if (!input.recommendSmallMuscleDropWeight || input.isCompound || !input.isSmallMuscle) return null
        val working = input.lastWorkingSets.filter { it.weightKg > 0.0 && it.reps > 0 }
        if (working.isEmpty()) return null
        val lowRepHardSet = working.lastOrNull { it.reps < ISOLATION_REPS_MIN && (it.rir == null || it.rir <= 2) }
            ?: return null
        val e1rm = WorkoutMath.estimatedOneRepMax(lowRepHardSet.weightKg, lowRepHardSet.reps)
        val idealFor12 = e1rm / (1.0 + 12.0 / 30.0)
        val rounded = round(input, idealFor12)
        val step = input.incrementKg.coerceAtLeast(0.5)
        val capped = minOf(rounded, round(input, lowRepHardSet.weightKg - step))
        return capped.takeIf { it > 0.0 && it < lowRepHardSet.weightKg }
    }

    private fun compoundLightDropAdvice(input: ProgressionInput): Double? {
        if (!input.isCompound) return null
        val working = input.lastWorkingSets.filter { it.weightKg > 0.0 && it.reps > 0 }
        if (working.isEmpty()) return null
        val lowRepLightHardSet = working.lastOrNull {
            it.weightKg <= 10.0 && it.reps <= COMPOUND_REPS_MIN && (it.rir == null || it.rir <= 2)
        } ?: return null
        val step = input.incrementKg.coerceAtLeast(0.5)
        val e1rm = WorkoutMath.estimatedOneRepMax(lowRepLightHardSet.weightKg, lowRepLightHardSet.reps)
        val idealFor10 = e1rm / (1.0 + 10.0 / 30.0)
        val capped = minOf(round(input, idealFor10), round(input, lowRepLightHardSet.weightKg - step))
        return capped.takeIf { it > 0.0 && it < lowRepLightHardSet.weightKg }
    }

    /** Estima el peso necesario para alcanzar RIR 0 (fallo) manteniendo las mismas repeticiones. */
    fun recommendWeightForFailure(
        weightKg: Double,
        reps: Int,
        rir: Int,
        equipment: EquipmentKind,
        incrementKg: Double,
        barWeightKg: Double
    ): Double {
        if (weightKg <= 0.0 || reps <= 0 || rir <= 0) return weightKg
        val e1rm = WorkoutMath.estimatedOneRepMax(weightKg, reps + rir)
        val targetWeight = e1rm / (1.0 + reps / 30.0)
        val rounded = roundWeight(targetWeight, equipment, incrementKg, barWeightKg)
        return maxOf(rounded, roundWeight(weightKg + incrementKg, equipment, incrementKg, barWeightKg))
    }

    /**
     * Redondea a un peso que exista: en barra, desde [barWeightKg] en múltiplos de [incrementKg];
     * en el resto, múltiplos de [incrementKg]; nunca por debajo del mínimo del equipo.
     */
    fun roundWeight(
        weightKg: Double,
        equipment: EquipmentKind,
        incrementKg: Double,
        barWeightKg: Double
    ): Double {
        val isBarbell = equipment == EquipmentKind.BARBELL
        val floor = if (isBarbell) barWeightKg.coerceAtLeast(0.0) else 0.0
        if (incrementKg <= 0.0) {
            return if (isBarbell && weightKg > 0.0 && weightKg < floor) weightKg else weightKg.coerceAtLeast(floor)
        }
        // Cargas livianas (< barra estándar) no se fuerzan a 20 kg: se redondean por escalón.
        val useBarFloor = isBarbell && (weightKg <= 0.0 || weightKg >= floor)
        val base = if (useBarFloor) floor else 0.0
        val rounded = base + ((weightKg - base) / incrementKg).roundToLong() * incrementKg
        val minimum = if (!useBarFloor && weightKg > 0.0) incrementKg else floor
        return rounded.coerceAtLeast(minimum)
    }

    /** Sin RIR declarado manda la reps lograda; sólo restringen las series con RIR (null se ignora). */
    private fun rirOk(sets: List<SetPerformance>, rirTarget: Int): Boolean =
        sets.mapNotNull { it.rir }.all { it <= rirTarget + 1 }

    private fun round(input: ProgressionInput, weightKg: Double): Double =
        roundWeight(weightKg, input.equipment, input.incrementKg, input.barWeightKg)
}
