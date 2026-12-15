package com.gymapp.ui

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gymapp.BuildConfig
import com.gymapp.data.FeedbackOutcome
import com.gymapp.data.FeedbackSender
import com.gymapp.data.TelemetryLevel
import com.gymapp.data.UsageLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
    onResult: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(initialKind) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var telemetryLevel by remember { mutableStateOf(UsageLogger.getLevel(context)) }
    var attachmentDraft by remember { mutableStateOf<FeedbackAttachmentDraft?>(null) }
    var attachmentSource by remember { mutableStateOf<FeedbackAttachmentSource?>(null) }
    var attachmentCaption by remember { mutableStateOf("") }
    var showGenericPicker by remember { mutableStateOf(false) }
    var activeAnnotatorSource by remember { mutableStateOf<FeedbackAttachmentSource?>(null) }
    var sending by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val configured = BuildConfig.FEEDBACK_ENDPOINT.isNotBlank()

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val src = FeedbackAttachmentSource.UserUri(uri)
            attachmentSource = src
            activeAnnotatorSource = src
        }
    }

    fun clearAttachment(deleteFile: Boolean = true) {
        if (deleteFile) {
            attachmentDraft?.filePath?.let { path -> runCatching { File(path).delete() } }
        }
        attachmentDraft = null
        attachmentSource = null
        attachmentCaption = ""
    }

    LaunchedEffect(Unit) {
        UsageLogger.log(context, "feedback_open", "kind=$initialKind")
    }

    Dialog(
        onDismissRequest = {
            if (!sending) {
                clearAttachment(deleteFile = true)
                onDismiss()
            }
        },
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
                    TextButton(
                        enabled = !sending,
                        onClick = {
                            clearAttachment(deleteFile = true)
                            onDismiss()
                        }
                    ) {
                        Text(if (!configured) (if (isEs) "Cerrar" else "Close") else (if (isEs) "Cancelar" else "Cancel"))
                    }
                    if (configured) {
                        Button(
                            enabled = !sending,
                            onClick = {
                                if (message.trim().length < 5) {
                                    status = if (isEs) {
                                        "Contanos un poco más (mínimo 5 caracteres)."
                                    } else {
                                        "Write at least 5 characters."
                                    }
                                    return@Button
                                }
                                sending = true
                                status = null
                                scope.launch {
                                    UsageLogger.log(context, "feedback_send", "kind=$kind level=${telemetryLevel.key}")
                                    val payload = UsageLogger.buildFeedbackPayload(context, usageStats)
                                    val draft = attachmentDraft
                                    val outcome = FeedbackSender.submit(
                                        context = context,
                                        kind = kind,
                                        title = title,
                                        message = message,
                                        contact = contact,
                                        usageStats = payload,
                                        includeDeviceInfo = telemetryLevel != TelemetryLevel.NONE,
                                        attachmentPath = draft?.filePath.orEmpty(),
                                        attachmentCaption = attachmentCaption,
                                        attachmentGenericScreen = draft?.genericScreen.orEmpty(),
                                        attachmentZoneSummary = draft?.zoneSummary.orEmpty(),
                                    )
                                    sending = false
                                    when (outcome) {
                                        is FeedbackOutcome.Sent -> {
                                            UsageLogger.log(context, "feedback_result", "ok=true issue=${outcome.issueNumber}")
                                            clearAttachment(deleteFile = false)
                                            val suffix = outcome.issueNumber?.let { " (#$it)" }.orEmpty()
                                            val okMsg = if (isEs) "Feedback enviado. ¡Gracias!$suffix" else "Feedback sent. Thanks!$suffix"
                                            Toast.makeText(context, okMsg, Toast.LENGTH_SHORT).show()
                                            onResult(okMsg)
                                            onDismiss()
                                        }
                                        is FeedbackOutcome.QueuedOffline -> {
                                            UsageLogger.log(context, "feedback_result", "queued=true")
                                            clearAttachment(deleteFile = false)
                                            val queuedMsg = if (isEs) {
                                                "Sin conexión: guardado en pendientes para reenviar luego."
                                            } else {
                                                "Offline: saved to pending queue to retry later."
                                            }
                                            Toast.makeText(context, queuedMsg, Toast.LENGTH_SHORT).show()
                                            onResult(queuedMsg)
                                            onDismiss()
                                        }
                                        is FeedbackOutcome.Error -> {
                                            UsageLogger.log(context, "feedback_result", "ok=false err=${outcome.reason}")
                                            status = (if (isEs) "No se pudo enviar: " else "Could not send: ") + outcome.reason
                                        }
                                    }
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
                            if (isEs) "Falta configurar feedbackEndpoint en gradle.properties."
                            else "feedbackEndpoint is not configured in gradle.properties.",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            kinds.forEach { option ->
                                FilterChip(
                                    selected = kind == option,
                                    enabled = !sending,
                                    onClick = {
                                        kind = option
                                        if (option != "bug" && attachmentDraft?.genericScreen?.isNotBlank() == true) {
                                            clearAttachment(deleteFile = true)
                                        }
                                    },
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
                            value = title,
                            onValueChange = { if (it.length <= 120) title = it },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(if (isEs) "Título (opcional)" else "Title (optional)") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                        )
                        OutlinedTextField(
                            value = message,
                            onValueChange = {
                                if (it.length <= 4000) message = it
                                if (status != null) status = null
                            },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (isEs) "¿Qué pasó o qué te falta?" else "What happened or what is missing?") },
                            minLines = 5
                        )
                        OutlinedTextField(
                            value = contact,
                            onValueChange = { if (it.length <= 120) contact = it },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(if (isEs) "Contacto (opcional)" else "Contact (optional)") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                        )
                        Text(
                            if (isEs) "Captura (opcional)" else "Screenshot (optional)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (kind == "bug") {
                                OutlinedButton(
                                    enabled = !sending,
                                    onClick = { showGenericPicker = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isEs) "Captura genérica" else "Generic screen")
                                }
                            }
                            OutlinedButton(
                                enabled = !sending,
                                onClick = {
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isEs) "Adjuntar captura" else "Attach screenshot")
                            }
                        }
                        attachmentDraft?.let { draft ->
                            val previewBmp by produceState<ImageBitmap?>(initialValue = null, key1 = draft.filePath) {
                                value = withContext(Dispatchers.IO) {
                                    runCatching { BitmapFactory.decodeFile(draft.filePath)?.asImageBitmap() }.getOrNull()
                                }
                            }
                            Surface(
                                color = GymColors.SurfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp, 96.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(GymColors.Background),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            previewBmp?.let { bmp ->
                                                Image(
                                                    bitmap = bmp,
                                                    contentDescription = if (isEs) "Vista previa de captura" else "Screenshot preview",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = draft.zoneSummary.ifBlank {
                                                    if (isEs) "Captura lista" else "Screenshot ready"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                TextButton(
                                                    enabled = !sending && attachmentSource != null,
                                                    onClick = { activeAnnotatorSource = attachmentSource }
                                                ) {
                                                    Text(if (isEs) "Editar" else "Edit")
                                                }
                                                TextButton(
                                                    enabled = !sending,
                                                    onClick = { clearAttachment(deleteFile = true) }
                                                ) {
                                                    Text(if (isEs) "Quitar" else "Remove")
                                                }
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = attachmentCaption,
                                        onValueChange = { if (it.length <= 160) attachmentCaption = it },
                                        enabled = !sending,
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(if (isEs) "Nota sobre la captura (opcional)" else "Note about screenshot (optional)") }
                                    )
                                }
                            }
                        }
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
                                    enabled = !sending,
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
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGenericPicker) {
        GenericScreenPickerDialog(
            isEs = isEs,
            onSelect = { screen ->
                showGenericPicker = false
                val src = FeedbackAttachmentSource.GenericScreen(screen)
                attachmentSource = src
                activeAnnotatorSource = src
            },
            onDismiss = { showGenericPicker = false }
        )
    }

    activeAnnotatorSource?.let { src ->
        ImageAnnotatorDialog(
            source = src,
            isEs = isEs,
            onDone = { newDraft ->
                val oldPath = attachmentDraft?.filePath
                if (oldPath != null && oldPath != newDraft.filePath) {
                    runCatching { File(oldPath).delete() }
                }
                attachmentDraft = newDraft
                activeAnnotatorSource = null
            },
            onDismiss = { activeAnnotatorSource = null }
        )
    }
}
