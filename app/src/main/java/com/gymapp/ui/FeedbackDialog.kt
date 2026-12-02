package com.gymapp.ui

import android.content.Context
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.launch

private val kinds = listOf("bug", "idea", "other")

@Composable
fun FeedbackDialog(
    isEs: Boolean,
    initialKind: String = "bug",
    usageStats: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val feedbackPrefs = remember(context) { context.getSharedPreferences("feedback_prefs", Context.MODE_PRIVATE) }
    var kind by remember { mutableStateOf(initialKind) }
    var message by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var includeUsage by remember { mutableStateOf(feedbackPrefs.getBoolean("include_usage", true)) }
    var sending by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val configured = BuildConfig.FEEDBACK_KEY.isNotBlank()
    val ownerToken = OwnerMode.token(context)
    val sent = status == (if (isEs) "Enviado. ¡Gracias!" else "Sent. Thanks!")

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
                                    FeedbackSender.send(
                                        kind = kind,
                                        message = message.trim(),
                                        contact = contact.trim(),
                                        ownerToken = ownerToken,
                                        usageStats = if (includeUsage) usageStats else ""
                                    ).fold(
                                        onSuccess = { status = if (isEs) "Enviado. ¡Gracias!" else "Sent. Thanks!" },
                                        onFailure = { status = (if (isEs) "No se pudo enviar: " else "Could not send: ") + it.message }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    includeUsage = !includeUsage
                                    feedbackPrefs.edit().putBoolean("include_usage", includeUsage).apply()
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = includeUsage,
                                onCheckedChange = { checked ->
                                    includeUsage = checked
                                    feedbackPrefs.edit().putBoolean("include_usage", checked).apply()
                                }
                            )
                            Text(
                                if (isEs) "Enviar datos de uso anonimizados (cantidad de rutinas, sesiones y ajustes; sin datos personales)"
                                else "Send anonymized usage data (routine/session counts and settings; no personal data)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            if (isEs) "Se manda tu mensaje con la versión de la app, el modelo de teléfono y el idioma."
                            else "Your message is sent with the app version, phone model and language.",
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