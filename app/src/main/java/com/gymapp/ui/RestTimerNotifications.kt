package com.gymapp.ui

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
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
    const val CHANNEL_ID_FINISHED = "rest_finished_v1"
    private const val NOTIFICATION_ID_FINISHED = 43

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

    /**
     * Aviso de fin de descanso. Suena con la pantalla bloqueada porque el audio sale del
     * canal de notificación (no del proceso): lo postea una alarma exacta vía receiver.
     */
    fun showFinished(context: Context, isEs: Boolean, exerciseName: String = "") {
        ensureFinishedChannel(context)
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
        val title = if (isEs) "Descanso terminado" else "Rest finished"
        val text = when {
            exerciseName.isNotBlank() -> exerciseName
            isEs -> "Tocá para volver al entreno"
            else -> "Tap to return to the workout"
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID_FINISHED)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setTimeoutAfter(10_000L)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_FINISHED, builder.build())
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

    private fun ensureFinishedChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID_FINISHED) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID_FINISHED,
            "Fin de descanso / Rest finished",
            NotificationManager.IMPORTANCE_HIGH
        )
        channel.description = "Aviso corto al terminar el descanso"
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        channel.setSound(
            soundUri,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        channel.enableVibration(true)
        channel.vibrationPattern = longArrayOf(0L, 200L)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }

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

/** Alarma de fin de descanso: postea la notificación con sonido aunque el proceso esté dormido. */
class RestFinishedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RestTimerNotifications.showFinished(
            context = context.applicationContext,
            isEs = intent.getBooleanExtra(RestFinishedAlarm.EXTRA_IS_ES, true),
            exerciseName = intent.getStringExtra(RestFinishedAlarm.EXTRA_EXERCISE_NAME).orEmpty()
        )
    }
}

/** Programa/cancela la alarma exacta que dispara [RestFinishedReceiver] al terminar el descanso. */
object RestFinishedAlarm {

    private const val REQUEST_CODE = 7712
    const val EXTRA_IS_ES = "com.gymapp.REST_FINISHED_IS_ES"
    const val EXTRA_EXERCISE_NAME = "com.gymapp.REST_FINISHED_EXERCISE"

    private fun pendingIntent(context: Context, isEs: Boolean, exerciseName: String): PendingIntent {
        val intent = Intent(context, RestFinishedReceiver::class.java).apply {
            putExtra(EXTRA_IS_ES, isEs)
            putExtra(EXTRA_EXERCISE_NAME, exerciseName)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context, triggerAtMillis: Long, isEs: Boolean, exerciseName: String) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
        val pi = pendingIntent(context, isEs, exerciseName)
        try {
            val exactAllowed = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
            if (exactAllowed) {
                manager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                manager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            runCatching {
                manager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
        manager.cancel(pendingIntent(context, true, ""))
    }
}
