package com.gymapp.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.gymapp.BuildConfig
import com.gymapp.data.GYM_DB_VERSION
import com.gymapp.data.GymDatabase
import com.gymapp.data.TelemetryLevel
import com.gymapp.data.UsageLogger
import com.gymapp.data.UserPreferencesEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Hook SOLO de debug para sembrar estado del E2E sin navegar la UI.
 * No existe en release: el manifiesto vive en src/debug y ademas hay guard por BuildConfig.DEBUG.
 * Solo escribe preferencias y la DB plantilla del reset; ninguna asercion del caso se saltea.
 */
class E2EStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.DEBUG) return
        if (intent.getBooleanExtra(EXTRA_RESET_DB, false)) {
            // Sin goAsync: es una copia de 156 KB y el test espera el marcador al volver.
            resetDatabase(context.applicationContext)
            return
        }
        if (!intent.hasExtra(EXTRA_LOG_WARMUPS)) return
        val value = intent.getBooleanExtra(EXTRA_LOG_WARMUPS, true)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = GymDatabase.getInstance(context.applicationContext).gymDao()
                val current = dao.getPreferencesOnce() ?: UserPreferencesEntity()
                dao.upsertPreferences(current.copy(logWarmupSets = value))
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * Reset por fixture del E2E: escribe assets/e2e_fixture.db sobre databases/gymapp.db
     * (onboarding ES hecho, catalogo sembrado, cero entrenos) y deja un marcador para que el
     * test sepa que el reset corrio entero.
     *
     * El shell del test (UiAutomation) no interpreta comillas ni redirecciones, asi que mandar
     * los 156 KB desde la instrumentacion no era viable: la copia la hace la app.
     */
    private fun resetDatabase(context: Context) {
        val marker = File(context.filesDir, MARKER)
        marker.parentFile?.mkdirs()
        val target = context.getDatabasePath("gymapp.db")
        val dir = target.parentFile ?: File(context.filesDir, "databases").apply { mkdirs() }
        dir.mkdirs()
        val result = runCatching {
            File(dir, "gymapp.db-wal").delete()
            File(dir, "gymapp.db-shm").delete()
            val bytes = context.assets.open(FIXTURE_ASSET).use { it.readBytes() }
            // Escritura atomica: una DB a medio copiar haria fallar el reset de forma ilegible.
            val tmp = File(dir, "gymapp.db.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                target.writeBytes(bytes)
                tmp.delete()
            }
            // El dia logico del tracking es el de la corrida: la plantilla se reusa entre dias
            // y, sin esto, IssueHome19 (usuario nuevo sin deficit) veria sesiones faltantes.
            val today = java.time.LocalDate.now().toEpochDay()
            SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                if (db.version != GYM_DB_VERSION) {
                    error("plantilla v${db.version} != app v${GYM_DB_VERSION}: regenerala (docs/OPERACION.md)")
                }
                db.execSQL(
                    "update user_preferences set trackingStartEpochDay = " + today +
                        ", missedPromptDismissedEpochDay = -1"
                )
            }
            // El consentimiento de telemetria vive en SharedPreferences, no en la DB: pm clear lo
            // tira y el dialogo "Nos ayudas a mejorar?" taparia Home en cada reset. Mismo nivel
            // que el boton Aceptar del dialogo (FULL, el seleccionado por defecto).
            UsageLogger.markPromptSeen(context, TelemetryLevel.FULL)
            "ok ${target.length()} $today"
        }
        val text = result.getOrElse { "err " + (it.message ?: it.javaClass.simpleName) }
        marker.writeText(text)
        Log.i(TAG, "reset db: " + text)
    }

    companion object {
        const val ACTION = "com.gymapp.DEBUG_E2E_SET_STATE"
        const val EXTRA_LOG_WARMUPS = "logWarmupSets"
        const val EXTRA_RESET_DB = "resetDb"
        const val MARKER = "e2e_reset.txt"
        private const val FIXTURE_ASSET = "e2e_fixture.db"
        private const val TAG = "E2EState"
    }
}
