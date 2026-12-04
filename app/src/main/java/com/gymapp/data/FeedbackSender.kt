package com.gymapp.data

import android.os.Build
import com.gymapp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Manda el feedback a la casilla configurada en gradle.properties, sin backend propio. */
object FeedbackSender {

    suspend fun send(
        kind: String,
        message: String,
        contact: String,
        ids: String = "",
        ownerToken: String = "",
        usageStats: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val key = BuildConfig.FEEDBACK_KEY
            check(key.isNotBlank()) { "Falta configurar feedbackKey" }
            val safeMessage = message.ifBlank { ids.ifBlank { kind } }
            // Campos planos: Web3Forms rechaza con HTTP 400 si un campo contiene JSON ({...}).
            val body = JSONObject()
                .put("access_key", key)
                .put("subject", "GymApp " + kind + ": " + safeMessage.take(60))
                .put("from_name", "GymApp")
                .put("kind", kind)
                .put("message", safeMessage)
                .put("contact", contact.ifBlank { "-" })
                .put("version", BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
                .put("device", Build.MODEL)
                .put("android", Build.VERSION.RELEASE)
                .put("locale", Locale.getDefault().toString())
            if (ids.isNotBlank()) body.put("ids", ids)
            if (ownerToken.isNotBlank()) body.put("owner", ownerToken)
            if (usageStats.isNotBlank()) body.put("usageStats", usageStats)
            if (contact.contains("@")) body.put("replyto", contact)

            val connection = (URL("https://api.web3forms.com/submit").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(response) }.getOrNull()
                val apiError = json?.optString("message").orEmpty()
                check(connection.responseCode in 200..299) {
                    if (apiError.isNotBlank()) "HTTP ${connection.responseCode}: $apiError"
                    else "HTTP ${connection.responseCode}"
                }
                check(json?.optBoolean("success") == true) {
                    apiError.ifBlank { "No se pudo enviar" }
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}
