package com.gymapp.domain

/** Ejercicio con los datos de catálogo que necesita el análisis de cobertura. */
data class ExercisePattern(
    val exerciseId: Long,
    val name: String,
    val slot: String,
    val plane: String,
    val length: String,
    val unilateral: Boolean,
    val primaryMuscles: Set<String>,
    val isCompound: Boolean
)

/** Tipo de aviso del panel de cobertura (WP6). */
enum class CoverageAlertType { REDUNDANT, MISSING_SLOT }

/**
 * Aviso de cobertura: [slot] es el bucket redundante detectado y [missingSlots] los slots sin cubrir.
 */
data class CoverageAlert(
    val type: CoverageAlertType,
    val muscle: String,
    val slot: String?,
    val exerciseIds: List<Long>,
    val missingSlots: List<String>,
    val message: String
)

/**
 * Cobertura de patrones/ángulos por músculo primario (03 R1-R3, reglas corregidas).
 *
 * Bucket = slot|plano|longitud|unilateral: unilateral y bilateral nunca son redundantes entre sí.
 * Con 3+ ejercicios en el mismo bucket se avisa redundancia (con 2 idénticos no se alerta: es ruido).
 * El slot faltante sólo se sugiere si además hay redundancia real; sin redundancia no se marca
 * "rutina incompleta". Los slots opcionales (p. ej. SH_EXT en dorsal) sólo se proponen con redundancia.
 */
object PatternCoverage {

    /** Umbral de redundancia: 3+ en el mismo bucket. */
    private const val REDUNDANCY_THRESHOLD = 3

    /** Slots que se espera cubrir por músculo; guía informativa, no requisito de rutina. */
    private val EXPECTED_SLOTS: Map<String, List<String>> = mapOf(
        "CHEST" to listOf("PUSH_H", "PUSH_H_INC"),
        "BACK" to listOf("PULL_V", "PULL_H"), // SH_EXT opcional: el tirón vertical ya lo cubre
        "SHOULDERS" to listOf("PUSH_V", "SH_ABD", "SH_HABD"),
        "BICEPS" to listOf("ELBOW_FLEX_SUP", "ELBOW_FLEX_NEU"),
        "TRICEPS" to listOf("ELBOW_EXT_OVER", "ELBOW_EXT_PUSH"),
        "QUADS" to listOf("KNEE_PUSH", "KNEE_EXT"),
        "HAMSTRINGS" to listOf("HIP_HINGE", "KNEE_FLEX"),
        "GLUTES" to listOf("HIP_HINGE", "HIP_EXT"),
        "CALVES" to listOf("PLANTARFLEX"), // no se exige PLANTARFLEX_SEAT: el gemelo de pie alcanza
        "CORE" to listOf("CORE_EXT", "CORE_FLEX")
    )

    /** Slots que suelen omitirse y sólo se sugieren cuando ya hay redundancia (03 R3). */
    private val OPTIONAL_SLOTS: Map<String, List<String>> = mapOf(
        "BACK" to listOf("SH_EXT")
    )

    private val SLOT_LABELS_ES: Map<String, String> = mapOf(
        "PUSH_H" to "Empuje horizontal",
        "PUSH_H_INC" to "Empuje horizontal inclinado",
        "PUSH_V" to "Empuje vertical",
        "PULL_V" to "Tirón vertical",
        "PULL_H" to "Tirón horizontal",
        "SH_EXT" to "Extensión de hombro",
        "SH_ABD" to "Abducción de hombro",
        "SH_HABD" to "Rotación externa / face pull",
        "ELBOW_FLEX_SUP" to "Flexión de codo supinada",
        "ELBOW_FLEX_NEU" to "Flexión de codo neutra",
        "ELBOW_EXT_OVER" to "Extensión de codo sobre la cabeza",
        "ELBOW_EXT_PUSH" to "Extensión de codo empujando",
        "KNEE_PUSH" to "Empuje de rodilla",
        "KNEE_EXT" to "Extensión de rodilla",
        "HIP_HINGE" to "Bisagra de cadera",
        "HIP_EXT" to "Extensión de cadera",
        "KNEE_FLEX" to "Flexión de rodilla",
        "PLANTARFLEX" to "Flexión plantar",
        "CORE_EXT" to "Core anti-extensión",
        "CORE_FLEX" to "Flexión de core",
        "CORE_ROT" to "Rotación de core"
    )

    private val MUSCLE_LABELS_ES: Map<String, String> = mapOf(
        "CHEST" to "Pecho",
        "BACK" to "Espalda",
        "QUADS" to "Cuádriceps",
        "HAMSTRINGS" to "Isquiotibiales",
        "GLUTES" to "Glúteos",
        "CALVES" to "Gemelos",
        "SHOULDERS" to "Hombros",
        "BICEPS" to "Bíceps",
        "TRICEPS" to "Tríceps",
        "CORE" to "Abdomen"
    )

    /**
     * Devuelve las alertas de redundancia y de slots faltantes por músculo primario.
     *
     * @param exercises ejercicios de la rutina (el orden no importa).
     * @return avisos REDUNDANT y MISSING_SLOT; vacío si no hay redundancia ni faltantes con redundancia.
     */
    fun analyze(exercises: List<ExercisePattern>): List<CoverageAlert> {
        val alerts = mutableListOf<CoverageAlert>()
        val muscles = exercises.flatMap { it.primaryMuscles }.distinct().sorted()
        for (muscle in muscles) {
            val groups = exercises.filter { muscle in it.primaryMuscles }
                .groupBy { Bucket(it.slot, it.plane, it.length, it.unilateral) }

            for ((bucket, group) in groups) {
                if (group.size >= REDUNDANCY_THRESHOLD) {
                    alerts += CoverageAlert(
                        type = CoverageAlertType.REDUNDANT,
                        muscle = muscle,
                        slot = bucket.slot,
                        exerciseIds = group.map { it.exerciseId },
                        missingSlots = emptyList(),
                        message = "${group.size} ejercicios de ${muscleLabelEs(muscle)} en el mismo " +
                            "patrón/ángulo (${slotLabelEs(bucket.slot)}); probable redundancia: no agrega cobertura."
                    )
                }
            }

            // Sin redundancia no hay alerta de faltante: sólo panel informativo pasivo.
            val redundantGroup = groups.entries.firstOrNull { it.value.size >= REDUNDANCY_THRESHOLD }
            if (redundantGroup == null) continue
            val coveredSlots = groups.keys.map { it.slot }.toSet()
            val missingSlots = (EXPECTED_SLOTS[muscle].orEmpty() + OPTIONAL_SLOTS[muscle].orEmpty())
                .filterNot { it in coveredSlots }
            if (missingSlots.isEmpty()) continue

            alerts += CoverageAlert(
                type = CoverageAlertType.MISSING_SLOT,
                muscle = muscle,
                slot = redundantGroup.key.slot,
                exerciseIds = redundantGroup.value.map { it.exerciseId },
                missingSlots = missingSlots,
                message = "Cubrís ${muscleLabelEs(muscle)} con poco ángulo " +
                    "(${redundantGroup.value.size} en ${slotLabelEs(redundantGroup.key.slot)}): " +
                    "probá ${missingSlots.joinToString { slotLabelEs(it) }} para variar el estímulo sin sumar volumen."
            )
        }
        return alerts
    }

    /** Etiqueta en español del slot; si es desconocido devuelve el identificador tal cual. */
    fun slotLabelEs(slot: String): String = SLOT_LABELS_ES[slot] ?: slot

    private fun muscleLabelEs(muscle: String): String = MUSCLE_LABELS_ES[muscle] ?: muscle

    private data class Bucket(val slot: String, val plane: String, val length: String, val unilateral: Boolean)
}
