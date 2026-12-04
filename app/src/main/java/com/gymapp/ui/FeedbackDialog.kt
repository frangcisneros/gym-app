package com.gymapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gymapp.BuildConfig
import com.gymapp.data.FeedbackSender
import com.gymapp.data.OwnerMode
import com.gymapp.data.TelemetryLevel
import com.gymapp.data.UsageLogger
import kotlinx.coroutines.launch

private val kinds = listOf("bug", "idea", "other")

@Composable
fun TelemetryLevelSelector(
    selected: TelemetryLevel,
    isEs: Boolean,
    onSelect: (TelemetryLevel) -> Unit
) {
    val options = listOf(
        Triple(
            TelemetryLevel.FULL,
            if (isEs) "Full (recomendado)" else "Full (recommended)",
            if (isEs) {
                "Guarda logs detallados de uso (timers, entrenos, pantallas, errores) y datos del dispositivo (modelo, Android, versión). Se envían solo al mandar un bug o idea; nunca datos personales."
            } else {
                "Saves detailed usage logs (timers, workouts, screens, errors) and device info (model, Android, version). Sent only when you submit a bug or idea; no personal data."
            }
        ),
        Triple(
            TelemetryLevel.MEDIUM,
            if (isEs) "Media" else "Medium",
            if (isEs) {
                "Solo estadísticas generales (rutinas, sesiones, ajustes) y datos básicos del dispositivo. Sin registro detallado de eventos."
            } else {
                "Summary stats only (routines, sessions, settings) and basic device info. No detailed event log."
            }
        ),
        Triple(
            TelemetryLevel.NONE,
            if (isEs) "Sin mandar" else "None",
            if (isEs) {
                "No guarda ni envía datos de uso ni detalles extra del dispositivo."
            } else {
                "Does not save or send usage data or extra device details."
            }
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (level, title, desc) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(level) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                RadioButton(
                    selected = selected == level,
                    onClick = { onSelect(level) }
                )
                Column(modifier = Modifier.padding(start = 6.dp, top = 6.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun FeedbackDialog(
    isEs: Boolean,
    initialKind: String = "bug",
    usageStats: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(initialKind) }
    var message by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var telemetryLevel by remember { mutableStateOf(UsageLogger.getLevel(context)) }
    var sending by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val configured = BuildConfig.FEEDBACK_KEY.isNotBlank()
    val ownerToken = OwnerMode.token(context)
    val sent = status == (if (isEs) "Enviado. ¡Gracias!" else "Sent. Thanks!")

    LaunchedEffect(Unit) {
        UsageLogger.log(context, "feedback_open", "kind=$initialKind")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEs) "Enviar feedback" else "Send feedback",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text(if (sent || !configured) (if (isEs) "Cerrar" else "Close") else (if (isEs) "Cancelar" else "Cancel"))
                    }
                    if (configured && sent) {
                        Button(
                            onClick = {
                                message = ""
                                status = null
                            }
                        ) {
                            Text(if (isEs) "Enviar otro" else "Send another")
                        }
                    } else if (configured) {
                        Button(
                            enabled = !sending,
                            onClick = {
                                if (message.isBlank()) {
                                    status = if (isEs) "Escribí un mensaje primero." else "Write a message first."
                                    return@Button
                                }
                                sending = true
                                status = null
                                scope.launch {
                                    UsageLogger.log(context, "feedback_send", "kind=$kind level=${telemetryLevel.key}")
                                    val payload = UsageLogger.buildFeedbackPayload(context, usageStats)
                                    FeedbackSender.send(
                                        kind = kind,
                                        message = message.trim(),
                                        contact = contact.trim(),
                                        ownerToken = ownerToken,
                                        usageStats = payload
                                    ).fold(
                                        onSuccess = {
                                            UsageLogger.log(context, "feedback_result", "ok=true")
                                            onDismiss()
                                        },
                                        onFailure = {
                                            UsageLogger.log(context, "feedback_result", "ok=false err=${it.message.orEmpty()}")
                                            status = (if (isEs) "No se pudo enviar: " else "Could not send: ") + it.message
                                        }
                                    )
                                    sending = false
                                }
                            }
                        ) {
                            Text(if (sending) (if (isEs) "Enviando…" else "Sending…") else (if (isEs) "Enviar" else "Send"))
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!configured) {
                        Text(
                            if (isEs) "Falta configurar la casilla de feedback en gradle.properties."
                            else "The feedback inbox is not configured in gradle.properties.",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            kinds.forEach { option ->
                                FilterChip(
                                    selected = kind == option,
                                    onClick = { kind = option },
                                    label = {
                                        Text(
                                            when (option) {
                                                "bug" -> "Bug"
                                                "idea" -> "Idea"
                                                else -> if (isEs) "Otro" else "Other"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (isEs) "¿Qué pasó o qué te falta?" else "What happened or what is missing?") },
                            minLines = 5
                        )
                        OutlinedTextField(
                            value = contact,
                            onValueChange = { contact = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (isEs) "Contacto (opcional)" else "Contact (optional)") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                        )
                        Text(
                            if (isEs) "Datos de uso y dispositivo adjuntos" else "Attached usage & device data",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                TelemetryLevel.FULL to "Full",
                                TelemetryLevel.MEDIUM to (if (isEs) "Media" else "Medium"),
                                TelemetryLevel.NONE to (if (isEs) "Sin mandar" else "None")
                            ).forEach { (level, label) ->
                                FilterChip(
                                    selected = telemetryLevel == level,
                                    onClick = {
                                        telemetryLevel = level
                                        UsageLogger.setLevel(context, level)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text(
                            when (telemetryLevel) {
                                TelemetryLevel.FULL -> if (isEs) {
                                    "Incluye logs detallados de uso (timers, entrenos, errores), estadísticas, modelo de teléfono y versión de Android."
                                } else {
                                    "Includes detailed usage logs (timers, workouts, errors), stats, phone model and Android version."
                                }
                                TelemetryLevel.MEDIUM -> if (isEs) {
                                    "Incluye estadísticas generales y datos básicos del dispositivo (sin logs paso a paso)."
                                } else {
                                    "Includes summary stats and basic device info (no step-by-step logs)."
                                }
                                TelemetryLevel.NONE -> if (isEs) {
                                    "No se adjuntan logs ni estadísticas extra de uso."
                                } else {
                                    "No extra usage logs or stats attached."
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        status?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (it.startsWith(if (isEs) "Enviado" else "Sent")) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}