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
    var onCompleteSet: (() -> Unit)? = null
}

class RestTimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SKIP -> RestTimerBridge.onSkip?.invoke()
            ACTION_PLUS -> RestTimerBridge.onAdjust?.invoke(15)
            ACTION_MINUS -> RestTimerBridge.onAdjust?.invoke(-15)
            ACTION_COMPLETE_SET -> RestTimerBridge.onCompleteSet?.invoke()
        }
    }

    companion object {
        const val ACTION_SKIP = "com.gymapp.REST_SKIP"
        const val ACTION_PLUS = "com.gymapp.REST_PLUS"
        const val ACTION_MINUS = "com.gymapp.REST_MINUS"
        const val ACTION_COMPLETE_SET = "com.gymapp.REST_COMPLETE_SET"
    }
}

/** Notificación de entreno/descanso visible e interactiva desde la pantalla de bloqueo. */
object RestTimerNotifications {

    private const val CHANNEL_ID = "rest_timer_v2"
    private const val NOTIFICATION_ID = 42

    fun show(
        context: Context,
        endTimeMillis: Long,
        remainingSeconds: Int,
        isEs: Boolean,
        exerciseName: String = "",
        setSummary: String = ""
    ) {
        if (remainingSeconds <= 0 && exerciseName.isBlank()) {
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
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val isResting = remainingSeconds > 0 && endTimeMillis > System.currentTimeMillis()
        val title = when {
            isResting && exerciseName.isNotBlank() ->
                (if (isEs) "Descanso" else "Rest") + " • " + exerciseName
            isResting -> if (isEs) "Descanso" else "Rest"
            exerciseName.isNotBlank() -> exerciseName
            else -> if (isEs) "Entreno activo" else "Active workout"
        }
        val text = when {
            setSummary.isNotBlank() -> setSummary
            isEs -> "Tocá para volver al entreno"
            else -> "Tap to return to the workout"
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)

        if (isResting) {
            builder
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(endTimeMillis)
                .addAction(0, "-15", action(context, RestTimerActionReceiver.ACTION_MINUS, 1))
                .addAction(0, "+15", action(context, RestTimerActionReceiver.ACTION_PLUS, 2))
                .addAction(0, if (isEs) "Saltar" else "Skip", action(context, RestTimerActionReceiver.ACTION_SKIP, 3))
        } else {
            builder.addAction(
                0,
                if (isEs) "✓ Completar serie" else "✓ Complete set",
                action(context, RestTimerActionReceiver.ACTION_COMPLETE_SET, 4)
            )
        }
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
            "Entreno y descanso / Workout & Rest",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        channel.setSound(null, null)
        channel.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }
}
