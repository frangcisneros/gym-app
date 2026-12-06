package com.gymapp.data

import android.content.Context

/** Envía al dueño la idea de un ejercicio personalizado, sin acoplar la UI al FeedbackSender. */
suspend fun sendCustomExerciseIdea(
    name: String,
    muscle: String,
    equipment: String,
    context: Context
): Boolean = FeedbackSender.send(
    kind = "idea",
    message = "Ejercicio personalizado: $name ($muscle, $equipment). Sumarlo al catálogo y generar su gif.",
    contact = "",
    ownerToken = OwnerMode.token(context)
).isSuccess
