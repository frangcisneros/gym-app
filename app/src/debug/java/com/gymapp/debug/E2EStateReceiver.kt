package com.gymapp.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gymapp.BuildConfig
import com.gymapp.data.GymDatabase
import com.gymapp.data.UserPreferencesEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Hook SOLO de debug para sembrar estado del E2E sin navegar la UI.
 * No existe en release: el manifiesto vive en src/debug y ademas hay guard por BuildConfig.DEBUG.
 * Solo escribe preferencias; ninguna asercion del caso se saltea.
 */
class E2EStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.DEBUG) return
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

    companion object {
        const val ACTION = "com.gymapp.DEBUG_E2E_SET_STATE"
        const val EXTRA_LOG_WARMUPS = "logWarmupSets"
    }
}