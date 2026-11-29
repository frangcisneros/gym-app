package com.gymapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.gymapp.data.FeedbackSender
import com.gymapp.data.OwnerMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val FEATURES_URL = "https://raw.githubusercontent.com/frangcisneros/gym-app/main/feedback/features.json"

private data class FeatureRequest(val id: String, val text: String, val from: String, val date: String, val type: String)

private suspend fun loadFeatures(): List<FeatureRequest> = withContext(Dispatchers.IO) {
    val connection = (URL(FEATURES_URL + "?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 15_000
    }
    try {
        val text = connection.inputStream.bufferedReader().use { it.readText() }
        val array: JSONArray = JSONObject(text).optJSONArray("features") ?: JSONArray()
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            if (item.optString("status", "pending") != "pending") return@mapNotNull null
            FeatureRequest(
                id = item.optString("id"),
                text = item.optString("text"),
                from = item.optString("from", "anon"),
                date = item.optString("date"),
                type = item.optString("type", "idea")
            )
        }
    } finally {
        connection.disconnect()
    }
}

@Composable
fun FeaturesScreen(isEs: Boolean) {
    var items by remember { mutableStateOf<List<FeatureRequest>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var status by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var showRequest by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ownerToken = OwnerMode.token(LocalContext.current)

    suspend fun refresh() {
        loading = true
        runCatching { loadFeatures() }
            .onSuccess { items = it }
            .onFailure { status = (if (isEs) "No se pudo leer la cola: " else "Could not load queue: ") + it.message }
        loading = false
    }

    fun dispatch(kind: String, ids: List<String>) {
        scope.launch {
            FeedbackSender.send(kind, "", "", ids.joinToString(","), ownerToken = ownerToken).fold(
                onSuccess = {
                    status = if (isEs) "Enviado al agente." else "Sent to the agent."
                    if (kind == "owner-discard") items = items.filterNot { it.id in ids } else selected = emptySet()
                },
                onFailure = { status = (if (isEs) "No se pudo enviar: " else "Could not send: ") + it.message }
            )
        }
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEs) "Pedidos" else "Requests",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEs) {
                            "Bugs e ideas del resto y tuyas. Los bugs públicos no se tocan hasta que los marques; el agente los desarrolla apenas mandás la orden."
                        } else {
                            "Bugs and ideas from everyone. Public bugs wait for you to tick them; the agent builds them as soon as you send the order."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = selected.isNotEmpty(),
                            onClick = { dispatch("owner-develop", selected.toList()) }
                        ) {
                            Text(
                                if (isEs) "Desarrollar (" + selected.size + ")" else "Develop (" + selected.size + ")"
                            )
                        }
                        OutlinedButton(onClick = { scope.launch { refresh() } }, enabled = !loading) {
                            Text(if (isEs) "Actualizar" else "Refresh")
                        }
                        OutlinedButton(onClick = { showRequest = true }) {
                            Text(if (isEs) "Pedir feature" else "Request feature")
                        }
                    }
                    status?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (!loading && items.isEmpty()) {
            item {
                Text(
                    if (isEs) "No hay features pendientes." else "No pending features.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(items, key = { it.id }) { item ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.id in selected,
                        onCheckedChange = { checked ->
                            selected = if (checked) selected + item.id else selected - item.id
                        }
                    )
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(
                            text = if (item.type == "bug") "BUG" else "IDEA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(item.text, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            item.from + " · " + item.date,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { dispatch("owner-discard", listOf(item.id)) }) {
                        Text(if (isEs) "Descartar" else "Discard")
                    }
                }
            }
        }
    }

    if (showRequest) {
        FeedbackDialog(isEs = isEs, initialKind = "idea", onDismiss = { showRequest = false })
    }
}
