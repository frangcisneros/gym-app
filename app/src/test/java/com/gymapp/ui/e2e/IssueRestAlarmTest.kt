package com.gymapp.ui.e2e

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Rect
import com.gymapp.ui.RestFinishedReceiver
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowAlarmManager
import kotlin.math.abs

/**
 * Port JVM (Robolectric + Compose + Room in-memory) de e2e IssueRestAlarmTest.
 *
 * Sustituye:
 *  - appops SCHEDULE_EXACT_ALARM -> ShadowAlarmManager.setCanScheduleExactAlarms(...)
 *  - dumpsys alarm -> ShadowAlarmManager.scheduledAlarms
 *  - espera real + pantalla apagada -> disparo real de la PendingIntent con fireAlarm(...)
 *  - dumpsys notification -> NotificationManager.activeNotifications / getNotificationChannel
 *
 * Condiciones device-only que NO se pueden cubrir en JVM (no se borran en silencio):
 *  - apagar pantalla y afirmar wakefulness Asleep (dumpsys power)
 *  - evidencia visual del lockscreen (pressMenu + expand-notifications)
 *  - appops reales del sistema Android
 */
class IssueRestAlarmTest : RobolectricE2eBase() {
    private val restStart = "iniciar\\s+descanso|start\\s+rest"
    private val minus15 = "^\\s*-\\s*15\\s*s\\s*$"
    private val remainingRe = Regex("^\\d{1,2}:\\d{2}$")
    private val channelId = "rest_finished_v2"
    private val targetRemainingS = 25

    private fun alarmManager(): AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun shadowAlarm(): ShadowAlarmManager = Shadows.shadowOf(alarmManager())

    private fun notificationManager(): NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun restAlarms(): List<ShadowAlarmManager.ScheduledAlarm> =
        shadowAlarm().scheduledAlarms.filter { alarm ->
            val op = alarm.operation ?: return@filter false
            Shadows.shadowOf(op).savedIntent?.component?.className == RestFinishedReceiver::class.java.name
        }

    private fun finishedNotification(): Notification? {
        val nm = notificationManager()
        return nm.activeNotifications
            .map { it.notification }
            .firstOrNull { it.channelId == channelId }
    }

    private fun resetToHomeForRest() {
        runCatching { vm.skipRestTimer("test_reset") }
        context.getSharedPreferences("rest_timer_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        notificationManager().cancelAll()
        // Equivalente al pm clear del E2E sobre la DB compartida: borrar sesiones del caso previo.
        dbRawUpdate("delete from workout_sets")
        dbRawUpdate("delete from workouts")
        dbRawUpdate("delete from exercise_substitutions")
        dbRawUpdate("delete from session_notes")
        relaunchApp()
        repeat(3) {
            val accept = anyMatch(Sel.ACCEPT)
            if (accept.isEmpty()) return@repeat
            tap(accept[0])
            sleep(1_000)
        }
        waitAny(Sel.HERO_TODAY, 20_000)
        val workouts = dbQueryInt("select count(*) from workouts", 0)
        if (workouts != 0) {
            throw AssertionError("Reset incompleto: la DB trae $workouts entrenos previos al test")
        }
    }

    private fun ensureActiveWorkout() {
        if (anyMatch(Sel.COMPLETE_SET).isNotEmpty() || anyMatch(Sel.SKIP_REST).isNotEmpty()) {
            if (anyMatch(Sel.SKIP_REST).isNotEmpty()) tapIfAny(Sel.SKIP_REST)
            return
        }
        tapAny(Sel.HERO_START)
        awaitWorkoutCard(15_000)
    }

    private fun remainingSeconds(): Int? {
        val candidates = nodes().filter { remainingRe.matches(it.text.trim()) }
        if (candidates.isEmpty()) return null
        val anchor = anyMatch(Sel.SKIP_REST).firstOrNull()
        val chosen = if (anchor != null) candidates.minByOrNull { dist(it.bounds, anchor.bounds) }
        else candidates.first()
        val parts = chosen!!.text.trim().split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    private fun dist(a: Rect, b: Rect): Long {
        val dx = (a.centerX() - b.centerX()).toLong()
        val dy = (a.centerY() - b.centerY()).toLong()
        return dx * dx + dy * dy
    }

    private fun restFlow(exactAllowed: Boolean, label: String) {
        resetToHomeForRest()
        ShadowAlarmManager.setCanScheduleExactAlarms(exactAllowed)
        println("[E2E-JVM] $label: canScheduleExactAlarms=" + alarmManager().canScheduleExactAlarms())
        ensureActiveWorkout()

        val start = anyMatch(restStart).firstOrNull()
        assertTrue("No se encontro el icono Iniciar descanso en la card de la serie", start != null)
        tap(start!!)
        waitAny(Sel.SKIP_REST, 10_000)

        for (intento in 0 until 12) {
            val rem = remainingSeconds()
            if (rem != null && rem <= targetRemainingS) break
            val minus = anyMatch(minus15).firstOrNull()
            assertTrue("No se encontro el boton -15 s del descanso", minus != null)
            tap(minus!!)
            sleep(700)
        }
        val remaining = remainingSeconds()
        assertTrue("No se pudo leer el tiempo restante del descanso", remaining != null)

        val pending = restAlarms()
        assertTrue(
            "Issue P0: no hay alarma pendiente de RestFinishedReceiver tras programar el descanso",
            pending.isNotEmpty()
        )
        val alarm = pending.first()
        println("[E2E-JVM] $label: alarma pendiente triggerAt=" + alarm.triggerAtTime +
            " showIntent=" + (alarm.showIntent != null) +
            " allowWhileIdle=" + alarm.allowWhileIdle)
        if (exactAllowed) {
            assertTrue(
                "Rama A (exacta): se esperaba setAlarmClock con showIntent, pero showIntent es null",
                alarm.showIntent != null
            )
        } else {
            assertTrue(
                "Rama B (fallback): se esperaba setAndAllowWhileIdle sin showIntent " +
                    "(allowWhileIdle=" + alarm.allowWhileIdle +
                    ", showIntent=" + (alarm.showIntent != null) + ")",
                alarm.allowWhileIdle && alarm.showIntent == null
            )
        }
        val now = System.currentTimeMillis()
        val expectedTrigger = now + remaining!! * 1000L
        assertTrue(
            "triggerAtTime=" + alarm.triggerAtTime + " incoherente con restante=" + remaining +
                "s (esperado ~" + expectedTrigger + ")",
            abs(alarm.triggerAtTime - expectedTrigger) <= 3_000L
        )

        // Device-only no cubierto en JVM: device.sleep() + dumpsys power Asleep y evidencia del lockscreen.

        // Circuito real: dispara la PendingIntent programada -> RestFinishedReceiver -> notifyFinishedOnce.
        shadowAlarm().fireAlarm(alarm)
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && finishedNotification() == null) {
            waitForIdle()
            Thread.sleep(50)
        }
        val notif = finishedNotification()
        assertTrue(
            "Issue P0: no aparecio la notificacion del canal $channelId al terminar el descanso",
            notif != null
        )
        val title = notif!!.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        assertTrue(
            "Issue P0: la notificacion de fin de descanso no tiene titulo de descanso terminado: '$title'",
            title.contains("Descanso terminado", ignoreCase = true) || title.contains("Rest finished", ignoreCase = true)
        )

        val channel = notificationManager().getNotificationChannel(channelId)
        assertTrue("Issue P0: falta el canal $channelId en NotificationManager", channel != null)
        assertTrue(
            "Issue P0: el canal $channelId no tiene importance HIGH: " + channel!!.importance,
            channel.importance == NotificationManager.IMPORTANCE_HIGH
        )
        assertTrue("Issue P0: el canal $channelId no tiene sonido", channel.sound != null)

        val cancelDeadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < cancelDeadline && restAlarms().isNotEmpty()) {
            waitForIdle()
            Thread.sleep(50)
        }
        assertTrue(
            "Issue P0: la alarma de RestFinishedReceiver quedo pendiente despues del aviso",
            restAlarms().isEmpty()
        )
        println("[E2E-JVM] $label: aviso OK y sin alarma pendiente")
    }

    @Test
    fun flowIssueRestAlarm() {
        val original = alarmManager().canScheduleExactAlarms()
        println("[E2E-JVM] canScheduleExactAlarms original=$original")
        try {
            restFlow(exactAllowed = true, label = "rama A exacta")
            restFlow(exactAllowed = false, label = "rama B fallback")
        } finally {
            // Restaura el valor original en vez de asumir default.
            ShadowAlarmManager.setCanScheduleExactAlarms(original)
            println("[E2E-JVM] canScheduleExactAlarms restaurado a " +
                (if (original) "allow" else "ignore") +
                " (leido=" + alarmManager().canScheduleExactAlarms() + ")")
        }
    }
}