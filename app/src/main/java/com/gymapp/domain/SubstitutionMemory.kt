package com.gymapp.domain

/** Registro de una sustitución: el usuario cambió fromExerciseId por toExerciseId. */
data class SubstitutionRecord(
    val fromExerciseId: Long,
    val toExerciseId: Long,
    val atMillis: Long,
    val completedSets: Int
)

/** Consejo para un par (from -> to): cuántas veces se repitió y si conviene hacerlo permanente. */
data class SubstitutionAdvice(
    val fromExerciseId: Long,
    val toExerciseId: Long,
    val count: Int,
    val suggestPermanent: Boolean
)

/**
 * Memoria pura de sustituciones (WP5 / 03 R4): aprende de los reemplazos repetidos.
 *
 * Un par se sugiere como cambio permanente al llegar a THRESHOLD sustituciones dentro de los
 * últimos WINDOW_DAYS días. SubstitutionRecord.completedSets no afecta la cuenta: la regla
 * sólo mide repetición del par (el ranking fino depende de WP11b).
 */
object SubstitutionMemory {

    /** Ventana de aprendizaje en días: 90 días, como pide la regla. */
    const val WINDOW_DAYS = 90L

    /** Repeticiones necesarias para sugerir el cambio permanente. */
    const val THRESHOLD = 3

    private const val MILLIS_PER_DAY = 86_400_000L

    /**
     * Cuenta las veces que se sustituyó fromExerciseId por toExerciseId dentro de la ventana
     * y marca si ya alcanza THRESHOLD. Pares sin historial devuelven count 0.
     *
     * @param nowMillis instante actual; la ventana empieza en nowMillis - WINDOW_DAYS días.
     */
    fun advise(
        history: List<SubstitutionRecord>,
        fromExerciseId: Long,
        toExerciseId: Long,
        nowMillis: Long
    ): SubstitutionAdvice {
        val cutoff = cutoff(nowMillis)
        val count = history.count { it.matches(fromExerciseId, toExerciseId, cutoff, nowMillis) }
        return SubstitutionAdvice(fromExerciseId, toExerciseId, count, count >= THRESHOLD)
    }

    /**
     * Pares que ya alcanzaron THRESHOLD en la ventana, uno por par, ordenados por cantidad de
     * cambios (descendente). En caso de empate gana el par con el cambio más reciente; si persiste,
     * el id menor, para que el resultado sea estable.
     */
    fun suggestedPermanentChanges(
        history: List<SubstitutionRecord>,
        nowMillis: Long
    ): List<SubstitutionAdvice> {
        val cutoff = cutoff(nowMillis)
        return history
            .filter { it.atMillis in cutoff..nowMillis }
            .groupBy { it.fromExerciseId to it.toExerciseId }
            .map { (pair, records) ->
                Triple(pair, records.size, records.maxOf { it.atMillis })
            }
            .filter { it.second >= THRESHOLD }
            .sortedWith(
                compareByDescending<Triple<Pair<Long, Long>, Int, Long>> { it.second }
                    .thenByDescending { it.third }
                    .thenBy { it.first.first }
                    .thenBy { it.first.second }
            )
            .map { (pair, count, _) -> SubstitutionAdvice(pair.first, pair.second, count, true) }
    }

    private fun cutoff(nowMillis: Long): Long = nowMillis - WINDOW_DAYS * MILLIS_PER_DAY

    private fun SubstitutionRecord.matches(
        fromExerciseId: Long,
        toExerciseId: Long,
        cutoff: Long,
        nowMillis: Long
    ): Boolean =
        this.fromExerciseId == fromExerciseId &&
            this.toExerciseId == toExerciseId &&
            atMillis in cutoff..nowMillis
}
