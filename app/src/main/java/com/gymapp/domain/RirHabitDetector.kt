package com.gymapp.domain

/** Una serie del historial cerrado, con su orden cronológico ya resuelto por el llamador. */
data class RirObservation(
    val exerciseId: Long,
    val workoutId: Long,
    val orderKey: Long,
    val weightKg: Double,
    val reps: Int,
    val rir: Int?,
    val reachedFailure: Boolean,
    val isDrop: Boolean,
    val isWarmup: Boolean
)

/** Hábito de entrenar al fallo en un ejercicio. */
data class RirHabit(
    val enabled: Boolean,
    val sampleSize: Int,
    val sessionCount: Int,
    val failureRate: Double
)

/** RIR con el que debe nacer una serie efectiva de la próxima sesión. */
data class RirPrefill(val rir: Int?, val reachedFailure: Boolean)

/**
 * Detecta, sobre historial ya cerrado, si un ejercicio se entrena al fallo.
 * Puro y determinista: no lee reloj; usa [RirObservation.orderKey] y el orden recibido.
 */
object RirHabitDetector {
    private const val SAMPLE_SIZE = 10
    private const val MIN_SAMPLES = 6
    private const val MIN_SESSIONS = 2
    private const val MIN_FAILURE_RATE = 0.7
    private const val GLOBAL_MIN_EXERCISES = 3

    fun evaluate(observations: List<RirObservation>): RirHabit {
        val effective = observations
            .filter { !it.isWarmup && !it.isDrop }
            .sortedBy { it.orderKey }
            .takeLast(SAMPLE_SIZE)
        val sessionCount = effective.map { it.workoutId }.distinct().size
        val failures = effective.count { it.reachedFailure || it.rir == 0 }
        val failureRate = if (effective.isEmpty()) 0.0 else failures.toDouble() / effective.size
        val enabled = effective.size >= MIN_SAMPLES &&
            sessionCount >= MIN_SESSIONS &&
            failureRate >= MIN_FAILURE_RATE
        return RirHabit(
            enabled = enabled,
            sampleSize = effective.size,
            sessionCount = sessionCount,
            failureRate = failureRate
        )
    }

    /** El hábito global sólo se activa cuando lo superan al menos 3 ejercicios distintos. */
    fun globalEnabled(habits: Collection<RirHabit>): Boolean =
        habits.count { it.enabled } >= GLOBAL_MIN_EXERCISES

    fun prefill(habit: RirHabit, masterEnabled: Boolean): RirPrefill? =
        if (masterEnabled && habit.enabled) RirPrefill(rir = 0, reachedFailure = true) else null
}
