package com.gymapp.data

import android.content.Context
import android.os.Build
import android.util.Base64
import com.gymapp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale
import java.util.UUID

sealed class FeedbackOutcome {
    data class Sent(val issueNumber: Int?, val issueUrl: String?) : FeedbackOutcome()
    data class QueuedOffline(val pendingId: String, val reason: String) : FeedbackOutcome()
    data class Error(val reason: String) : FeedbackOutcome()
}

data class FeedbackRetrySummary(
    val sentCount: Int,
    val remainingCount: Int,
    val lastIssueNumber: Int? = null,
    val lastError: String? = null,
)

data class FeedbackDeviceInfo(
    val appVersion: String,
    val versionCode: Int,
    val deviceModel: String,
    val androidVersion: String,
    val locale: String,
)

data class FeedbackAttachment(
    val mimeType: String,
    val dataBase64: String,
    val caption: String = "",
    val genericScreen: String = "",
    val zoneSummary: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("mimeType", mimeType)
        .put("dataBase64", dataBase64)
        .apply {
            if (caption.isNotBlank()) put("caption", caption)
            if (genericScreen.isNotBlank()) put("genericScreen", genericScreen)
            if (zoneSummary.isNotBlank()) put("zoneSummary", zoneSummary)
        }
}

data class FeedbackPayload(
    val clientId: String,
    val kind: String,
    val title: String,
    val message: String,
    val contact: String,
    val includeDeviceInfo: Boolean,
    val appVersion: String,
    val versionCode: Int,
    val deviceModel: String,
    val androidVersion: String,
    val locale: String,
    val usageStats: String = "",
    val attachment: FeedbackAttachment? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("clientId", clientId)
        .put("kind", kind)
        .put("title", title)
        .put("message", message)
        .put("contact", contact)
        .put("includeDeviceInfo", includeDeviceInfo)
        .put("appVersion", appVersion)
        .put("versionCode", versionCode)
        .put("deviceModel", deviceModel)
        .put("androidVersion", androidVersion)
        .put("locale", locale)
        .apply {
            if (usageStats.isNotBlank()) put("usageStats", usageStats)
            if (attachment != null) put("attachment", attachment.toJson())
        }
}

data class PendingFeedbackItem(
    val id: String,
    val kind: String,
    val title: String,
    val message: String,
    val contact: String,
    val includeDeviceInfo: Boolean,
    val appVersion: String,
    val versionCode: Int,
    val deviceModel: String,
    val androidVersion: String,
    val locale: String,
    val usageStats: String,
    val createdAtEpochMillis: Long,
    val lastError: String? = null,
    val attachmentPath: String = "",
    val attachmentCaption: String = "",
    val attachmentGenericScreen: String = "",
    val attachmentZoneSummary: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("kind", kind)
        .put("title", title)
        .put("message", message)
        .put("contact", contact)
        .put("includeDeviceInfo", includeDeviceInfo)
        .put("appVersion", appVersion)
        .put("versionCode", versionCode)
        .put("deviceModel", deviceModel)
        .put("androidVersion", androidVersion)
        .put("locale", locale)
        .put("usageStats", usageStats)
        .put("createdAtEpochMillis", createdAtEpochMillis)
        .apply {
            if (lastError != null) put("lastError", lastError)
            if (attachmentPath.isNotBlank()) put("attachmentPath", attachmentPath)
            if (attachmentCaption.isNotBlank()) put("attachmentCaption", attachmentCaption)
            if (attachmentGenericScreen.isNotBlank()) put("attachmentGenericScreen", attachmentGenericScreen)
            if (attachmentZoneSummary.isNotBlank()) put("attachmentZoneSummary", attachmentZoneSummary)
        }

    fun toPayload(attachmentBase64: String? = null): FeedbackPayload = FeedbackPayload(
        clientId = id,
        kind = kind,
        title = title,
        message = message,
        contact = contact,
        includeDeviceInfo = includeDeviceInfo,
        appVersion = appVersion,
        versionCode = versionCode,
        deviceModel = if (includeDeviceInfo) deviceModel else "",
        androidVersion = if (includeDeviceInfo) androidVersion else "",
        locale = if (includeDeviceInfo) locale else "",
        usageStats = usageStats,
        attachment = attachmentBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
            FeedbackAttachment(
                mimeType = "image/jpeg",
                dataBase64 = b64,
                caption = attachmentCaption,
                genericScreen = attachmentGenericScreen,
                zoneSummary = attachmentZoneSummary,
            )
        },
    )

    companion object {
        fun fromJson(obj: JSONObject): PendingFeedbackItem? {
            val id = obj.optString("id").trim()
            val message = obj.optString("message").trim()
            if (id.isBlank() || message.isBlank()) return null
            return PendingFeedbackItem(
                id = id,
                kind = obj.optString("kind", "other"),
                title = obj.optString("title", ""),
                message = message,
                contact = obj.optString("contact", ""),
                includeDeviceInfo = obj.optBoolean("includeDeviceInfo", true),
                appVersion = obj.optString("appVersion", ""),
                versionCode = obj.optInt("versionCode", 0),
                deviceModel = obj.optString("deviceModel", ""),
                androidVersion = obj.optString("androidVersion", ""),
                locale = obj.optString("locale", ""),
                usageStats = obj.optString("usageStats", ""),
                createdAtEpochMillis = obj.optLong("createdAtEpochMillis", 0L),
                lastError = obj.optString("lastError", "").takeIf { it.isNotBlank() },
                attachmentPath = obj.optString("attachmentPath", ""),
                attachmentCaption = obj.optString("attachmentCaption", ""),
                attachmentGenericScreen = obj.optString("attachmentGenericScreen", ""),
                attachmentZoneSummary = obj.optString("attachmentZoneSummary", ""),
            )
        }
    }
}

sealed class FeedbackTransportResult {
    data class Success(val issueNumber: Int?, val issueUrl: String?) : FeedbackTransportResult()
    data class RetryableFailure(val reason: String) : FeedbackTransportResult()
    data class PermanentFailure(val reason: String, val isPayloadTooLarge: Boolean = false) : FeedbackTransportResult()
}

interface FeedbackTransport {
    suspend fun send(payload: FeedbackPayload): FeedbackTransportResult
}

interface PendingFeedbackStore {
    fun getAll(): List<PendingFeedbackItem>
    fun enqueue(item: PendingFeedbackItem)
    fun remove(id: String)
    fun updateError(id: String, error: String?)
}

class HttpFeedbackTransport(
    private val endpoint: String,
    private val token: String = "",
    private val allowCleartextLocal: Boolean = false,
) : FeedbackTransport {

    override suspend fun send(payload: FeedbackPayload): FeedbackTransportResult {
        val trimmedEndpoint = endpoint.trim()
        if (!isValidEndpoint(trimmedEndpoint)) {
            return FeedbackTransportResult.PermanentFailure(
                "La URL de feedback no es válida o no está configurada."
            )
        }

        val bodyBytes = payload.toJson().toString().toByteArray(Charsets.UTF_8)

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(trimmedEndpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                    if (token.isNotBlank()) {
                        setRequestProperty("X-Feedback-Token", token.trim())
                    }
                }
                connection.outputStream.use { it.write(bodyBytes) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching {
                    if (response.isNotBlank()) JSONObject(response) else null
                }.getOrNull()
                val errorMsg = json?.optString("error").orEmpty().ifBlank {
                    json?.optString("message").orEmpty()
                }

                when {
                    code in 200..299 && json?.optBoolean("ok") == true -> {
                        val issueNum = if (json.has("issueNumber") && !json.isNull("issueNumber")) {
                            json.optInt("issueNumber")
                        } else {
                            null
                        }
                        val issueUrl = json.optString("issueUrl", "").takeIf { it.isNotBlank() }
                        FeedbackTransportResult.Success(issueNum, issueUrl)
                    }
                    code in 200..299 -> {
                        FeedbackTransportResult.RetryableFailure(
                            errorMsg.ifBlank { "Respuesta inesperada del servidor" }
                        )
                    }
                    code == 408 || code == 429 || code >= 500 -> {
                        FeedbackTransportResult.RetryableFailure(
                            errorMsg.ifBlank { "Error temporal del servidor ($code)" }
                        )
                    }
                    else -> {
                        FeedbackTransportResult.PermanentFailure(
                            reason = errorMsg.ifBlank { "HTTP $code" },
                            isPayloadTooLarge = code == 413
                        )
                    }
                }
            } catch (_: UnknownHostException) {
                FeedbackTransportResult.RetryableFailure("Sin conexión a Internet")
            } catch (_: ConnectException) {
                FeedbackTransportResult.RetryableFailure("Sin conexión a Internet")
            } catch (_: SocketTimeoutException) {
                FeedbackTransportResult.RetryableFailure("Tiempo de espera agotado")
            } catch (e: IOException) {
                FeedbackTransportResult.RetryableFailure(
                    e.message?.takeIf { it.isNotBlank() } ?: "Sin conexión a Internet"
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun isValidEndpoint(url: String): Boolean {
        if (url.isBlank()) return false
        if (url.startsWith("https://", ignoreCase = true)) return true
        if (allowCleartextLocal) {
            return url.startsWith("http://localhost", ignoreCase = true) ||
                url.startsWith("http://10.0.2.2", ignoreCase = true) ||
                url.startsWith("http://127.0.0.1", ignoreCase = true)
        }
        return false
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 15_000
    }
}

/**
 * Cola persistente en SharedPreferences para feedback enviado sin conexión;
 * evita tocar el esquema Room y sobrevive cierres de la app.
 */
class SharedPreferencesPendingFeedbackStore(context: Context) : PendingFeedbackStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    override fun getAll(): List<PendingFeedbackItem> = synchronized(lock) {
        decode(prefs.getString(KEY_ITEMS, null))
    }

    override fun enqueue(item: PendingFeedbackItem) = synchronized(lock) {
        val current = decode(prefs.getString(KEY_ITEMS, null)).filterNot { it.id == item.id }
        val updated = (current + item).takeLast(MAX_ITEMS)
        prefs.edit().putString(KEY_ITEMS, encode(updated)).apply()
    }

    override fun remove(id: String) = synchronized(lock) {
        val updated = decode(prefs.getString(KEY_ITEMS, null)).filterNot { it.id == id }
        prefs.edit().putString(KEY_ITEMS, encode(updated)).apply()
    }

    override fun updateError(id: String, error: String?) = synchronized(lock) {
        val updated = decode(prefs.getString(KEY_ITEMS, null)).map { item ->
            if (item.id == id) item.copy(lastError = error) else item
        }
        prefs.edit().putString(KEY_ITEMS, encode(updated)).apply()
    }

    private fun decode(raw: String?): List<PendingFeedbackItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { idx ->
                array.optJSONObject(idx)?.let { PendingFeedbackItem.fromJson(it) }
            }
        }.getOrDefault(emptyList())
    }

    private fun encode(items: List<PendingFeedbackItem>): String {
        val array = JSONArray()
        items.forEach { array.put(it.toJson()) }
        return array.toString()
    }

    private companion object {
        const val PREFS_NAME = "feedback_queue"
        const val KEY_ITEMS = "pending_items_json"
        const val MAX_ITEMS = 50
    }
}

class FeedbackRepository(
    endpoint: String,
    private val transport: FeedbackTransport,
    private val store: PendingFeedbackStore,
    private val deviceInfoProvider: () -> FeedbackDeviceInfo,
    private val idProvider: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val attachmentFileReader: (String) -> String? = { null },
    private val attachmentFileDeleter: (String) -> Unit = {},
) {

    val isConfigured: Boolean = endpoint.isNotBlank()

    suspend fun submit(
        kind: String,
        title: String,
        message: String,
        contact: String,
        usageStats: String = "",
        includeDeviceInfo: Boolean = true,
        attachmentPath: String = "",
        attachmentCaption: String = "",
        attachmentGenericScreen: String = "",
        attachmentZoneSummary: String = "",
    ): FeedbackOutcome {
        val trimmedTitle = title.trim()
        val trimmedMessage = message.trim()
        val trimmedContact = contact.trim()
        val trimmedStats = usageStats.trim()
        val trimmedPath = attachmentPath.trim()
        val trimmedCaption = attachmentCaption.trim().take(MAX_CAPTION_LENGTH)
        val trimmedScreen = attachmentGenericScreen.trim().take(40)
        val trimmedZone = attachmentZoneSummary.trim().take(240)

        if (trimmedMessage.length < MIN_MESSAGE_LENGTH) {
            return FeedbackOutcome.Error("Contanos un poco más (mínimo $MIN_MESSAGE_LENGTH caracteres).")
        }
        if (trimmedMessage.length > MAX_MESSAGE_LENGTH) {
            return FeedbackOutcome.Error("El mensaje supera el máximo de $MAX_MESSAGE_LENGTH caracteres.")
        }
        if (trimmedTitle.length > MAX_TITLE_LENGTH) {
            return FeedbackOutcome.Error("El título supera el máximo de $MAX_TITLE_LENGTH caracteres.")
        }
        if (trimmedContact.length > MAX_CONTACT_LENGTH) {
            return FeedbackOutcome.Error("El contacto supera el máximo de $MAX_CONTACT_LENGTH caracteres.")
        }
        if (!isConfigured) {
            return FeedbackOutcome.Error("Falta configurar feedbackEndpoint en gradle.properties.")
        }

        val info = deviceInfoProvider()
        val item = PendingFeedbackItem(
            id = idProvider(),
            kind = kind.trim().lowercase().ifBlank { "other" },
            title = trimmedTitle,
            message = trimmedMessage,
            contact = trimmedContact,
            includeDeviceInfo = includeDeviceInfo,
            appVersion = info.appVersion,
            versionCode = info.versionCode,
            deviceModel = if (includeDeviceInfo) info.deviceModel else "",
            androidVersion = if (includeDeviceInfo) info.androidVersion else "",
            locale = if (includeDeviceInfo) info.locale else "",
            usageStats = trimmedStats,
            createdAtEpochMillis = clock(),
            lastError = null,
            attachmentPath = trimmedPath,
            attachmentCaption = trimmedCaption,
            attachmentGenericScreen = trimmedScreen,
            attachmentZoneSummary = trimmedZone,
        )

        return when (val result = sendWithFallback(item)) {
            is FeedbackTransportResult.Success -> {
                if (trimmedPath.isNotBlank()) attachmentFileDeleter(trimmedPath)
                FeedbackOutcome.Sent(result.issueNumber, result.issueUrl)
            }
            is FeedbackTransportResult.RetryableFailure -> {
                store.enqueue(item.copy(lastError = result.reason))
                FeedbackOutcome.QueuedOffline(item.id, result.reason)
            }
            is FeedbackTransportResult.PermanentFailure -> {
                FeedbackOutcome.Error(result.reason)
            }
        }
    }

    fun getPending(): List<PendingFeedbackItem> = store.getAll()

    suspend fun retryPending(): FeedbackRetrySummary {
        val items = store.getAll()
        if (items.isEmpty()) {
            return FeedbackRetrySummary(sentCount = 0, remainingCount = 0)
        }
        if (!isConfigured) {
            return FeedbackRetrySummary(
                sentCount = 0,
                remainingCount = items.size,
                lastError = "Falta configurar feedbackEndpoint",
            )
        }

        var sentCount = 0
        var remaining = items.size
        var lastIssueNumber: Int? = null
        var lastError: String? = null

        for (item in items) {
            when (val result = sendWithFallback(item)) {
                is FeedbackTransportResult.Success -> {
                    if (item.attachmentPath.isNotBlank()) attachmentFileDeleter(item.attachmentPath)
                    store.remove(item.id)
                    sentCount += 1
                    remaining -= 1
                    lastIssueNumber = result.issueNumber ?: lastIssueNumber
                }
                is FeedbackTransportResult.RetryableFailure -> {
                    store.updateError(item.id, result.reason)
                    lastError = result.reason
                    break
                }
                is FeedbackTransportResult.PermanentFailure -> {
                    store.updateError(item.id, result.reason)
                    lastError = result.reason
                }
            }
        }

        return FeedbackRetrySummary(
            sentCount = sentCount,
            remainingCount = remaining,
            lastIssueNumber = lastIssueNumber,
            lastError = lastError,
        )
    }

    fun deletePending(id: String) {
        val item = store.getAll().firstOrNull { it.id == id }
        if (item != null && item.attachmentPath.isNotBlank()) {
            attachmentFileDeleter(item.attachmentPath)
        }
        store.remove(id)
    }

    private suspend fun sendWithFallback(item: PendingFeedbackItem): FeedbackTransportResult {
        val b64 = item.attachmentPath.takeIf { it.isNotBlank() }?.let { attachmentFileReader(it) }
        val payload = item.toPayload(b64)
        val first = transport.send(payload)
        if (first is FeedbackTransportResult.PermanentFailure && first.isPayloadTooLarge && payload.attachment != null) {
            val noteParts = listOfNotNull(
                item.attachmentZoneSummary.takeIf { it.isNotBlank() },
                item.attachmentCaption.takeIf { it.isNotBlank() }
            ).joinToString(" — ")
            val fallbackMsg = if (noteParts.isNotBlank()) {
                "${payload.message}\n\n[Captura omitida por límite del servidor: $noteParts]".take(MAX_MESSAGE_LENGTH)
            } else {
                payload.message
            }
            return transport.send(payload.copy(message = fallbackMsg, attachment = null))
        }
        return first
    }

    private companion object {
        const val MIN_MESSAGE_LENGTH = 5
        const val MAX_MESSAGE_LENGTH = 4000
        const val MAX_TITLE_LENGTH = 120
        const val MAX_CONTACT_LENGTH = 120
        const val MAX_CAPTION_LENGTH = 160
    }
}

/** Fachada para enviar feedback directo a GitHub Issues con cola offline. */
object FeedbackSender {

    fun isConfigured(): Boolean = BuildConfig.FEEDBACK_ENDPOINT.isNotBlank()

    private fun repository(context: Context): FeedbackRepository = FeedbackRepository(
        endpoint = BuildConfig.FEEDBACK_ENDPOINT,
        transport = HttpFeedbackTransport(
            endpoint = BuildConfig.FEEDBACK_ENDPOINT,
            token = BuildConfig.FEEDBACK_TOKEN,
            allowCleartextLocal = BuildConfig.DEBUG,
        ),
        store = SharedPreferencesPendingFeedbackStore(context),
        deviceInfoProvider = {
            FeedbackDeviceInfo(
                appVersion = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                deviceModel = Build.MODEL.orEmpty(),
                androidVersion = Build.VERSION.RELEASE.orEmpty(),
                locale = Locale.getDefault().toString(),
            )
        },
        attachmentFileReader = { path ->
            runCatching {
                val file = File(path)
                if (!file.exists()) null
                else Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            }.getOrNull()
        },
        attachmentFileDeleter = { path ->
            runCatching { File(path).delete() }
        },
    )

    suspend fun submit(
        context: Context,
        kind: String,
        title: String,
        message: String,
        contact: String,
        usageStats: String = "",
        includeDeviceInfo: Boolean = true,
        attachmentPath: String = "",
        attachmentCaption: String = "",
        attachmentGenericScreen: String = "",
        attachmentZoneSummary: String = "",
    ): FeedbackOutcome = repository(context).submit(
        kind = kind,
        title = title,
        message = message,
        contact = contact,
        usageStats = usageStats,
        includeDeviceInfo = includeDeviceInfo,
        attachmentPath = attachmentPath,
        attachmentCaption = attachmentCaption,
        attachmentGenericScreen = attachmentGenericScreen,
        attachmentZoneSummary = attachmentZoneSummary,
    )

    fun pending(context: Context): List<PendingFeedbackItem> =
        SharedPreferencesPendingFeedbackStore(context).getAll()

    suspend fun retryPending(context: Context): FeedbackRetrySummary =
        repository(context).retryPending()

    fun deletePending(context: Context, id: String) {
        repository(context).deletePending(id)
    }
}
