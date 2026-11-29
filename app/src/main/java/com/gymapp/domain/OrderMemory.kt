package com.gymapp.domain

/** Orden real de una sesión terminada: millis de fin y ejercicios en el orden en que se completaron. */
data class SessionOrder(val finishedAtMillis: Long, val exerciseIdsInActualOrder: List<Long>)

/** Propuesta para adoptar en la rutina el orden real que se repite (WP4). */
data class OrderSuggestion(
    val routineId: Long,
    val suggestedOrder: List<Long>,
    val message: String
)

/**
 * Memoria del orden real (WP4).
 *
 * Compara el orden realizado en la sesión más reciente (ignorando ejercicios que no están en la
 * rutina) contra [routineOrder]. Si cambió, sugiere adoptarlo para la próxima (pedido del usuario:
 * preguntar al terminar la primera sesión con orden distinto). Un "No" silencia la sugerencia
 * durante [DISMISS_DAYS] días.
 */
object OrderMemory {

    /** Días que dura el silencio después de descartar la sugerencia. */
    const val DISMISS_DAYS = 28L

    private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000
    private const val MAX_SESSIONS = 3
    private const val MESSAGE =
        "Repetiste el mismo orden en las últimas sesiones. ¿Guardar este orden en la rutina?"

    /**
     * @param routineOrder orden guardado en la rutina (sortOrder).
     * @param lastSessions sesiones terminadas; se usan las más recientes por [SessionOrder.finishedAtMillis].
     * @param dismissedAtMillis cuándo se descartó por última vez, o null si nunca.
     * @return la sugerencia, o null sin patrón, con rutina de menos de 3 ejercicios o silenciada.
     */
    fun suggest(
        routineId: Long,
        routineOrder: List<Long>,
        lastSessions: List<SessionOrder>,
        dismissedAtMillis: Long?,
        nowMillis: Long
    ): OrderSuggestion? {
        val current = routineOrder.distinct()
        if (current.size < 3) return null
        if (dismissedAtMillis != null && nowMillis - dismissedAtMillis < DISMISS_DAYS * MILLIS_PER_DAY) return null

        val routineIds = current.toSet()
        val recent = lastSessions.sortedByDescending { it.finishedAtMillis }.take(MAX_SESSIONS)
        if (recent.isEmpty()) return null

        fun actualOrder(session: SessionOrder) =
            session.exerciseIdsInActualOrder.filter { it in routineIds }.distinct()

        fun changed(session: SessionOrder): Boolean {
            val actual = actualOrder(session)
            return actual.size >= 2 && actual != current.filter { it in actual.toSet() }
        }

        val latest = recent.first()
        if (!changed(latest)) return null
        // Alcanza con una sesión con orden distinto: el usuario espera poder guardarlo al terminar.
        val pattern = actualOrder(latest)

        // Los ejercicios que la sesión más reciente no hizo se conservan al final, en orden de rutina.
        val missing = current.filter { it !in pattern.toSet() }
        return OrderSuggestion(routineId, pattern + missing, MESSAGE)
    }
}
