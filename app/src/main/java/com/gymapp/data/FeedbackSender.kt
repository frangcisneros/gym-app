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
        ownerToken: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val key = BuildConfig.FEEDBACK_KEY
            check(key.isNotBlank()) { "Falta configurar feedbackKey" }
            val payload = JSONObject()
                .put("kind", kind)
                .put("message", message)
                .put("contact", contact)
                .put("ids", ids)
                .put("version", BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
                .put("device", Build.MODEL)
                .put("android", Build.VERSION.RELEASE)
                .put("locale", Locale.getDefault().toString())
            if (ownerToken.isNotBlank()) {
                payload.put("owner", ownerToken)
            }
            // payload es lo que parsea tools/feedback/fetch_feedback.py; el resto es para leer el mail.
            val body = JSONObject()
                .put("access_key", key)
                .put("subject", "GymApp " + kind + ": " + (message.ifBlank { ids }).take(60))
                .put("from_name", "GymApp")
                .put("kind", kind)
                .put("message", message)
                .put("contact", contact.ifBlank { "-" })
                .put("ids", ids)
                .put("payload", payload.toString())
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
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                check(connection.responseCode in 200..299 && response.contains("\"success\":true")) {
                    "HTTP " + connection.responseCode
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}
