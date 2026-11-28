package com.gymapp.domain

/**
 * Volumen semanal de un músculo con conteo fraccional (R5).
 * [directSets] = series primarias (peso 1,0); [fractionalSets] = series sinergistas (peso 0,5).
 * Las estabilizadoras (peso 0) no cuentan.
 */
data class MuscleWeeklyVolume(
    val muscle: String,
    val directSets: Double,
    val fractionalSets: Double
) {
    /** Conteo fraccional de Pelland: directas + 0,5 × sinergistas. */
    val effectiveSets: Double get() = directSets + 0.5 * fractionalSets
}

/** Banda sobre series DIRECTAS: LOW < 6, OK 6..20, HIGH > 20. */
enum class VolumeStatus { LOW, OK, HIGH }

/** Aviso de volumen semanal para un músculo. */
data class VolumeAdvice(
    val muscle: String,
    val status: VolumeStatus,
    val directSets: Double,
    val fractionalSets: Double,
    val message: String
) {
    /** Conteo fraccional (directas + 0,5 × sinergistas) para mostrar junto al aviso. */
    val effectiveSets: Double get() = directSets + 0.5 * fractionalSets
}

/** Señales de fatiga acumulada para el deload sistémico (R3). */
data class DeloadSignals(
    val consecutiveFloorFailures: Int,
    val sessionsWithoutProgress: Int,
    val repsDropping: Boolean,
    val rirLow: Boolean,
    val jointPain: Boolean
)

/**
 * Guardarraíl de volumen semanal y deload sistémico, sin Android
 * (docs/research/02-ciencia-sobrecarga.md, R3 y R5 corregidas).
 * Las bandas usan series DIRECTAS; las fraccionales sólo generan un aviso aparte por encima de 24.
 * Un solo criterio no justifica descarga: el estancamiento local lo resuelve la doble progresión.
 */
object WeeklyVolumeAdvisor {

    const val DIRECT_MIN = 6.0
    const val DIRECT_MAX = 20.0
    const val EFFECTIVE_ALERT = 24.0

    /** Recomendación por músculo; el orden de entrada se conserva. */
    fun advise(volumes: List<MuscleWeeklyVolume>): List<VolumeAdvice> = volumes.map { adviseOne(it) }

    private fun adviseOne(volume: MuscleWeeklyVolume): VolumeAdvice {
        val muscle = volume.muscle
        val direct = volume.directSets
        val effective = volume.effectiveSets
        return when {
            direct < DIRECT_MIN -> VolumeAdvice(
                muscle, VolumeStatus.LOW, direct, volume.fractionalSets,
                "$muscle: volumen bajo ($direct series directas < 6); sumá series o una segunda sesión semanal."
            )
            direct > DIRECT_MAX -> VolumeAdvice(
                muscle, VolumeStatus.HIGH, direct, volume.fractionalSets,
                "$muscle: $direct series directas (> 20); sin evidencia de beneficio extra, no hace falta subir más."
            )
            effective > EFFECTIVE_ALERT -> VolumeAdvice(
                muscle, VolumeStatus.HIGH, direct, volume.fractionalSets,
                "$muscle: volumen fraccional alto ($effective series efectivas > 24, " +
                    "aunque las directas están en rango); revisá el volumen indirecto."
            )
            else -> VolumeAdvice(
                muscle, VolumeStatus.OK, direct, volume.fractionalSets,
                "$muscle: volumen en rango ($direct directas, $effective efectivas con conteo fraccional)."
            )
        }
    }

    /** Cantidad de criterios de deload presentes (0..4). */
    fun deloadCriteriaCount(signals: DeloadSignals): Int = listOf(
        signals.consecutiveFloorFailures >= 2,
        signals.sessionsWithoutProgress >= 3,
        signals.repsDropping && signals.rirLow,
        signals.jointPain
    ).count { it }

    /** Deload sistémico sólo con 2+ criterios; una sesión mala aislada no alcanza [SV]. */
    fun shouldDeload(signals: DeloadSignals): Boolean = deloadCriteriaCount(signals) >= 2
}
