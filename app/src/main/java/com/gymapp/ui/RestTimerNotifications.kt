package com.gymapp.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gymapp.MainActivity

/**
 * Puente entre las acciones de la notificación y el ViewModel vivo (WP10).
 * Si el proceso murió, las acciones no hacen nada: la notificación es sólo una vista.
 */
object RestTimerBridge {
    var onSkip: (() -> Unit)? = null
    var onAdjust: ((Int) -> Unit)? = null
}

class RestTimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SKIP -> RestTimerBridge.onSkip?.invoke()
            ACTION_PLUS -> RestTimerBridge.onAdjust?.invoke(15)
            ACTION_MINUS -> RestTimerBridge.onAdjust?.invoke(-15)
        }
    }

    companion object {
        const val ACTION_SKIP = "com.gymapp.REST_SKIP"
        const val ACTION_PLUS = "com.gymapp.REST_PLUS"
        const val ACTION_MINUS = "com.gymapp.REST_MINUS"
    }
}

/** Notificación de descanso con cronómetro y acciones (sin servicio en primer plano). */
object RestTimerNotifications {

    private const val CHANNEL_ID = "rest_timer"
    private const val NOTIFICATION_ID = 42

    fun show(context: Context, remainingSeconds: Int, totalSeconds: Int, isEs: Boolean) {
        if (remainingSeconds <= 0) {
            cancel(context)
            return
        }
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val endTime = System.currentTimeMillis() + remainingSeconds * 1000L
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (isEs) "Descanso" else "Rest")
            .setContentText(
                if (isEs) "Tocá para volver al entreno" else "Tap to return to the workout"
            )
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(endTime)
            .addAction(0, "-15", action(context, RestTimerActionReceiver.ACTION_MINUS, 1))
            .addAction(0, "+15", action(context, RestTimerActionReceiver.ACTION_PLUS, 2))
            .addAction(0, if (isEs) "Saltar" else "Skip", action(context, RestTimerActionReceiver.ACTION_SKIP, 3))
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun action(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, RestTimerActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Descanso / Rest",
            NotificationManager.IMPORTANCE_LOW
        )
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }
}
