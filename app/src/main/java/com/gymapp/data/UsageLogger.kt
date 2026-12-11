package com.gymapp.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.gymapp.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class TelemetryLevel(val key: String) {
    FULL("full"),
    MEDIUM("medium"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): TelemetryLevel =
            entries.firstOrNull { it.key == key } ?: FULL
    }
}

/**
 * Recopila logs de uso y snapshot del dispositivo según el nivel elegido por el usuario.
 * Default: FULL. Todo se guarda localmente y sólo se envía cuando el usuario manda un bug o idea.
 */
object UsageLogger {
    private const val PREFS = "feedback_prefs"
    private const val KEY_LEVEL = "telemetry_level"
    private const val KEY_PROMPT_VERSION = "telemetry_prompt_version"
    private const val CURRENT_PROMPT_VERSION = 1
    private const val LOG_FILE_NAME = "usage_logs.txt"
    private const val MAX_STORED_LINES = 220
    private const val TRIM_TRIGGER_LINES = 260
    private const val MAX_PAYLOAD_LOG_CHARS = 12_000

    private val lock = Any()

    // Nivel cacheado en memoria: getLevel no debe leer SharedPreferences en el hilo principal.
    @Volatile
    private var cachedLevel: TelemetryLevel? = null

    // Unico hilo de I/O para el archivo de logs: el formato de los eventos no cambia.
    private val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "usage-log-io").apply { isDaemon = true }
    }

    private fun loadLevel(context: Context): TelemetryLevel {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return TelemetryLevel.fromKey(prefs.getString(KEY_LEVEL, TelemetryLevel.FULL.key))
    }

    /** Precarga el nivel fuera del hilo principal (se llama desde Application). */
    fun warmUp(context: Context) {
        ioExecutor.execute { runCatching { cachedLevel = loadLevel(context) } }
    }

    /**
     * Nivel cacheado: nunca abre SharedPreferences. Lo precarga [warmUp] en el hilo de I/O;
     * mientras tanto vale FULL, que es el default de la preferencia.
     */
    fun getLevel(context: Context): TelemetryLevel = cachedLevel ?: TelemetryLevel.FULL

    fun setLevel(context: Context, level: TelemetryLevel) {
        cachedLevel = level
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LEVEL, level.key)
            .putBoolean("include_usage", level != TelemetryLevel.NONE)
            .apply()
        if (level != TelemetryLevel.FULL) {
            clearLogs(context)
        } else {
            log(context, "telemetry_level", "level=${level.key}")
        }
    }

    /** Lee SharedPreferences: llamar SOLO fuera del hilo principal. */
    fun shouldShowPrompt(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_PROMPT_VERSION, 0) < CURRENT_PROMPT_VERSION

    fun markPromptSeen(context: Context, level: TelemetryLevel) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_PROMPT_VERSION, CURRENT_PROMPT_VERSION)
            .apply()
        setLevel(context, level)
    }

    fun clearLogs(context: Context) {
        synchronized(lock) {
            runCatching { File(context.filesDir, LOG_FILE_NAME).delete() }
        }
    }

    fun log(context: Context?, event: String, details: String = "") {
        val ctx = context ?: return
        val timestamp = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val cleanEvent = sanitize(event).replace('\n', ' ')
        val cleanDetails = sanitize(details).replace('\n', ' ').take(300)
        val line = if (cleanDetails.isBlank()) "$timestamp | $cleanEvent" else "$timestamp | $cleanEvent | $cleanDetails"
        // Escritura y recorte fuera del hilo principal, serializados en un unico hilo.
        ioExecutor.execute {
            // El nivel se consulta en el hilo de I/O: [warmUp] corre antes en este mismo hilo
            // y [getLevel] ya no abre SharedPreferences.
            if (getLevel(ctx) != TelemetryLevel.FULL) return@execute
            synchronized(lock) {
                runCatching {
                    val file = File(ctx.filesDir, LOG_FILE_NAME)
                    file.appendText(line + "\n")
                    val lines = file.readLines()
                    if (lines.size > TRIM_TRIGGER_LINES) {
                        file.writeText(lines.takeLast(MAX_STORED_LINES).joinToString("\n") + "\n")
                    }
                }
            }
        }
    }

    fun readLogs(context: Context): String = synchronized(lock) {
        runCatching {
            val file = File(context.filesDir, LOG_FILE_NAME)
            if (!file.exists()) return@runCatching ""
            val text = file.readText()
            if (text.length <= MAX_PAYLOAD_LOG_CHARS) text else "...\n" + text.takeLast(MAX_PAYLOAD_LOG_CHARS)
        }.getOrDefault("")
    }

    fun buildDeviceAndAppInfo(context: Context): String {
        val notifGranted = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val metrics = context.resources.displayMetrics
        return sanitize(
            listOf(
                "app=${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})",
                "device=${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})",
                "android=${Build.VERSION.RELEASE}(SDK ${Build.VERSION.SDK_INT})",
                "abi=${Build.SUPPORTED_ABIS.firstOrNull() ?: "?"}",
                "screen=${metrics.widthPixels}x${metrics.heightPixels}@${metrics.densityDpi}dpi",
                "locale=${Locale.getDefault()}",
                "tz=${TimeZone.getDefault().id}",
                "notifPerm=$notifGranted"
            ).joinToString(", ")
        )
    }

    fun buildFeedbackPayload(context: Context, summaryStats: String = ""): String {
        val level = getLevel(context)
        if (level == TelemetryLevel.NONE) return ""
        val summary = sanitize(summaryStats).ifBlank { "summary=none" }
        val deviceInfo = buildDeviceAndAppInfo(context)
        if (level == TelemetryLevel.MEDIUM) {
            return "[level=medium] $summary | $deviceInfo"
        }
        val logs = sanitize(readLogs(context)).trim()
        val header = "[level=full] $summary | $deviceInfo"
        return if (logs.isBlank()) {
            "$header\n--- LOGS (empty) ---"
        } else {
            "$header\n--- LOGS ---\n$logs"
        }
    }

    /** Web3Forms rechaza campos que contengan llaves JSON ({...}). */
    internal fun sanitize(raw: String): String =
        raw.replace('{', '(').replace('}', ')')
}
