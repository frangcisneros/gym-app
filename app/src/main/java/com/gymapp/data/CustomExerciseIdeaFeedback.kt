package com.gymapp.data

import android.content.Context

/** Envía la idea de un ejercicio personalizado al repositorio como issue, con cola offline. */
suspend fun sendCustomExerciseIdea(
    name: String,
    muscle: String,
    equipment: String,
    context: Context,
): FeedbackOutcome {
    if (com.gymapp.BuildConfig.DEBUG && name.trim().startsWith("E2E ", ignoreCase = true)) {
        return FeedbackOutcome.Sent(null, null)
    }
    return FeedbackSender.submit(
        context = context,
        kind = "idea",
        title = "Ejercicio personalizado: $name",
        message = "Ejercicio personalizado: $name ($muscle, $equipment). Sumarlo al catálogo y generar su gif.",
        contact = "",
        usageStats = "",
        includeDeviceInfo = false,
    )
}
