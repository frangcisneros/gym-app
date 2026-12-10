package com.gymapp.e2e

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * E2E del aviso de fin de descanso con pantalla bloqueada
 * (port 1:1 de tools/e2e/cases/issue_rest_alarm.py).
 *
 * Al programar el descanso, GymViewModel agenda RestFinishedAlarm ->
 * RestFinishedReceiver -> notificacion en el canal "rest_finished_v1"
 * (IMPORTANCE_HIGH con sonido corto). El caso apaga la pantalla, espera el fin y
 * comprueba: notificacion en el canal, canal con sonido, dispositivo Asleep con
 * pantalla apagada y sin alarma pendiente de RestFinishedReceiver.
 *
 * Cubre las dos ramas del appop SCHEDULE_EXACT_ALARM forzandolo desde el caso:
 * rama A (allow) exacta con tolerance remaining+45 s; rama B (ignore) fallback
 * setAndAllowWhileIdle con tolerance remaining+120 s. El appop se restaura al
 * valor original en finally.
 */
class IssueRestAlarmTest : E2EBase() {
    private val restStart = "iniciar\\s+descanso|start\\s+rest"
    private val minus15 = "^\\s*-\\s*15\\s*s\\s*$"
    private val remainingRe = Regex("^\\d{1,2}:\\d{2}$")
    private val channelId = "rest_finished_v1"
    private val exactAlarmOp = "SCHEDULE_EXACT_ALARM"
    private val targetRemainingS = 25
    private val blockStop = Regex(
        "^\\S|^  (LazyAlarmStore stats|Pending user blocked background alarms|Scheduled user wakeups|" +
            "App Alarm history|Temporary Quota Reserves|Allow while idle|Removal history|Top Alarms|" +
            "Alarm Stats|Alarm manager stats)"
    )

    // ---------- appops ----------

    /** Modo actual del appop SCHEDULE_EXACT_ALARM (allow/ignore/default). */
    private fun appopsMode(): String {
        for (cmd in listOf(
            "appops get $pkg $exactAlarmOp",
            "cmd appops get $pkg $exactAlarmOp"
        )) {
            val out = shell(cmd)
            for (line in out.lines()) {
                if (line.startsWith("$exactAlarmOp:")) return line.substringAfter(":").trim()
            }
        }
        return "default"
    }

    /** Fija el appop probando 'appops set' y, si no existe, 'cmd appops set'. */
    private fun setAppops(mode: String) {
        shell("appops set $pkg $exactAlarmOp $mode")
        if (!readAppops().contains(mode, ignoreCase = true)) {
            shell("cmd appops set $pkg $exactAlarmOp $mode")
        }
        if (!readAppops().contains(mode, ignoreCase = true)) {
            throw AssertionError("No se pudo fijar el appop $exactAlarmOp=$mode")
        }
    }

    private fun readAppops(): String = shell("appops get $pkg $exactAlarmOp")

    // ---------- dumpsys ----------

    /** Bloque de lineas de 'pending alarms:' (sin historial ni stats). */
    private fun pendingAlarmBlock(): List<String> {
        val lines = shell("dumpsys alarm").lines()
        val start = lines.indexOfFirst { it.contains("pending alarms:") }
        if (start < 0) return emptyList()
        val block = mutableListOf<String>()
        for (line in lines.drop(start + 1)) {
            if (blockStop.containsMatchIn(line)) break
            block.add(line)
        }
        return block
    }

    private fun pendingAlarmLines(): List<String> =
        pendingAlarmBlock().map { it.trim() }.filter { it.contains("RestFinishedReceiver") }

    private fun wakefulness(): String {
        for (line in shell("dumpsys power").lines()) {
            if (line.contains("mWakefulness=")) return line.substringAfter("mWakefulness=").trim()
        }
        return "unknown"
    }

    private fun channelLine(): String {
        for (line in shell("dumpsys notification --noredact").lines()) {
            if (line.contains("mId='$channelId'")) return line
        }
        return ""
    }

    // ---------- flujo ----------

    private fun resetToHomeForRest() {
        resetApp()
        // El onboarding 0.3.8 agrega la pantalla de telemetria justo despues del idioma.
        repeat(3) {
            val accept = anyMatch(Sel.ACCEPT)
            if (accept.isEmpty()) return@repeat
            tap(accept[0])
            sleep(1_000)
        }
        waitAny(Sel.HERO_TODAY, 20_000)
    }

    private fun ensureActiveWorkout() {
        if (anyMatch(Sel.COMPLETE_SET).isNotEmpty() || anyMatch(Sel.SKIP_REST).isNotEmpty()) {
            if (anyMatch(Sel.SKIP_REST).isNotEmpty()) tapIfAny(Sel.SKIP_REST)
            return
        }
        tapAny(Sel.HERO_START)
        // La hoja "Antes de arrancar" aparece con delay: esperar card o hoja.
        awaitWorkoutCard(15_000)
    }

    private fun remainingSeconds(): Int? {
        // nodes() no garantiza el orden del dump: puede devolver primero el cronometro
        // de la sesion (mm:ss) y no el descanso. Se elige el mm:ss mas cercano al boton
        // "Saltar descanso", que vive en la misma card que la cuenta del descanso.
        val candidates = nodes().filter { remainingRe.matches(it.text.trim()) }
        if (candidates.isEmpty()) return null
        val anchor = anyMatch(Sel.SKIP_REST).firstOrNull()
        val chosen = if (anchor != null) candidates.minByOrNull { dist(it.bounds, anchor.bounds) }
        else candidates.first()
        val text = chosen!!.text.trim()
        val parts = text.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    private fun dist(a: android.graphics.Rect, b: android.graphics.Rect): Long {
        val dx = (a.centerX() - b.centerX()).toLong()
        val dy = (a.centerY() - b.centerY()).toLong()
        return dx * dx + dy * dy
    }

    /** Programa un descanso corto, apaga la pantalla y verifica el aviso al terminar. */
    private fun restFlow(appops: String, toleranceExtra: Int, label: String) {
        resetToHomeForRest()
        // pm clear puede devolver el appop a default: se fija despues del reset.
        setAppops(appops)
        println("[E2E] $label: appops $exactAlarmOp=${appopsMode()}")
        ensureActiveWorkout()

        val start = anyMatch(restStart).firstOrNull()
        assertTrue("No se encontro el icono Iniciar descanso en la card de la serie", start != null)
        tap(start!!)
        waitAny(Sel.SKIP_REST, 10_000)

        // Bajar el descanso a ~25s para que el caso no espere el minuto y medio completo.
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

        val pending = pendingAlarmLines()
        assertTrue(
            "Issue P0: no hay alarma pendiente de RestFinishedReceiver tras programar el descanso",
            pending.isNotEmpty()
        )
        println("[E2E] $label: alarma pendiente -> ${pending[0]}")

        // Pantalla apagada: el proceso queda en background/doze.
        shell("input keyevent 26")
        sleep(3_000)
        val state = wakefulness()
        assertTrue(
            "Issue P0: la pantalla deberia quedar apagada (Asleep), dumpsys power dice $state",
            state.contains("Asleep")
        )

        val deadline = System.currentTimeMillis() + (remaining!! + toleranceExtra) * 1000L
        var notified = false
        while (System.currentTimeMillis() < deadline) {
            if (shell("dumpsys notification --noredact").contains("channel=$channelId")) {
                notified = true
                break
            }
            sleep(2_000)
        }
        assertTrue(
            "Issue P0: no aparecio la notificacion del canal $channelId al terminar el descanso " +
                "con la pantalla bloqueada",
            notified
        )

        // Evidencia visual del lockscreen (despertar sin desbloquear) mientras la notificacion vive.
        shell("input keyevent 82")
        sleep(600)
        shell("cmd statusbar expand-notifications")
        sleep(1_000)
        shell("input keyevent 26")

        val channel = channelLine()
        assertTrue("Issue P0: falta el canal $channelId en dumpsys notification", channel.isNotEmpty())
        assertTrue("Issue P0: el canal $channelId no tiene sonido: $channel", !channel.contains("mSound=null"))

        assertTrue(
            "Issue P0: la alarma de RestFinishedReceiver quedo pendiente despues del aviso",
            pendingAlarmLines().isEmpty()
        )
        println("[E2E] $label: aviso OK y sin alarma pendiente")
    }

    @Test
    fun flowIssueRestAlarm() {
        val original = appopsMode()
        println("[E2E] appops original $exactAlarmOp=$original")
        try {
            setAppops("allow")
            restFlow("allow", toleranceExtra = 45, label = "rama A exacta")
            setAppops("ignore")
            restFlow("ignore", toleranceExtra = 120, label = "rama B fallback")
        } finally {
            // Si el caso falla con la pantalla apagada, el proximo reset tiene que poder despertarla.
            shell("input keyevent 224")
            shell("wm dismiss-keyguard")
            val restore = if (original in listOf("allow", "ignore", "default")) original else "default"
            setAppops(restore)
            println("[E2E] appops restaurado a $restore (leido=${appopsMode()})")
        }
    }
}