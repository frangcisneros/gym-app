package com.gymapp.ui.e2e

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Port JVM (Robolectric + Compose + Room in-memory) de e2e Issue35WarmupTest.
 * Reemplaza UiAutomator por la API de RobolectricE2eBase y dumpsys notification por
 * NotificationManager real (canal rest_timer_v2 + titulo de descanso).
 */
class Issue35WarmupTest : RobolectricE2eBase() {

    private val warmupPill = "^calent\\.$|^warmup$"
    private val posWarmup = "^calent\\.\\s*\\d+\\s+de\\s+\\d+$|^warmup\\s+\\d+\\s+of\\s+\\d+$"
    private val posWorking = "^serie\\s+\\d+\\s+de\\s+\\d+$|^set\\s+\\d+\\s+of\\s+\\d+$"
    private val logWarmupTitle = "anotar\\s+calentamientos|log\\s+warm-?up"
    private val channelOngoing = "rest_timer_v2"
    private val accept = "^aceptar$|^accept$"
    private val nextSet = "serie\\s+siguiente|next\\s+set"
    private val prevSet = "serie\\s+anterior|previous\\s+set"
    private val cardSettings = "ajustes|configuraci[oó]n"

    private fun area(n: Nodo): Int = n.bounds.width() * n.bounds.height()

    private fun nowSet() {
        repeat(3) {
            val hits = anyMatch(accept)
            if (hits.isEmpty()) return
            tap(hits[0])
            sleep(800)
        }
    }

    private fun swipeDown() {
        swipeContentDown()
        sleep(300)
    }

    private fun scrollToFind(pattern: String, maxSwipes: Int = 6): Boolean {
        for (swipeIdx in 0..maxSwipes) {
            if (anyMatch(pattern).isNotEmpty()) return true
            if (swipeIdx < maxSwipes) swipeDown()
        }
        return anyMatch(pattern).isNotEmpty()
    }

    private fun tapTextScrolling(pattern: String, maxSwipes: Int = 6): Nodo {
        if (!scrollToFind(pattern, maxSwipes)) {
            throw AssertionError("Could not find tappable node matching /$pattern/")
        }
        return tapAny(pattern)
    }

    private fun awaitStableSetLabel(timeoutMs: Long = 15_000): String {
        var prev = ""
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val label = (anyMatch(posWarmup) + anyMatch(posWorking))
                .firstOrNull()?.let { it.text.ifBlank { it.desc } } ?: ""
            if (label.isNotBlank() && label == prev) return label
            prev = label
            sleep(250)
        }
        throw AssertionError("Card sin etiqueta de serie estable. Estado: " + allTexts().joinToString("; "))
    }

    private val firstPendingExercise =
        "(select exerciseId from workout_sets where isCompleted = 0 order by id limit 1)"

    private fun pendingWarmups(): Int =
        dbQueryInt("select count(*) from workout_sets where isWarmup = 1 and isCompleted = 0", -1)

    private fun focusedWarmups(): Int =
        dbQueryInt(
            "select count(*) from workout_sets where isWarmup = 1 and isCompleted = 0 " +
                "and exerciseId = " + firstPendingExercise, -1
        )

    private fun focusedPendingSets(): Int =
        dbQueryInt(
            "select count(*) from workout_sets where isCompleted = 0 and exerciseId = " +
                firstPendingExercise, -1
        )

    private fun awaitWarmups(focused: Boolean, expected: Int, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val got = if (focused) focusedWarmups() else pendingWarmups()
            if (got == expected || System.currentTimeMillis() >= deadline) return got == expected
            sleep(200)
        }
    }

    private fun awaitLabel(re: String, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            if (anyMatch(re).isNotEmpty() || System.currentTimeMillis() >= deadline) {
                return anyMatch(re).isNotEmpty()
            }
            sleep(250)
        }
    }

    private fun awaitNode(re: String, timeoutMs: Long): Nodo? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            anyMatch(re).firstOrNull()?.let { return it }
            if (System.currentTimeMillis() >= deadline) return null
            sleep(250)
        }
    }

    private fun warmupState(): String = runCatching {
        "labels=" + anyMatch("^calent\\.?|^warmup|^serie\\s|^set\\s").joinToString("|") {
            it.text.ifBlank { it.desc }.trim()
        } + " pillsOn=" + anyMatch(Sel.WARMUP_ON).size +
            " pillsOff=" + anyMatch(Sel.WARMUP_OFF).size +
            " pendingAll=" + pendingWarmups() +
            " pendingFocused=" + focusedWarmups() +
            " setsFocused=" + focusedPendingSets() +
            " visibles=" + allTexts().joinToString("; ")
    }.getOrDefault("estado ilegible")

    private fun waitNextNav(timeoutMs: Long = 4_000): Nodo? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            nodes().firstOrNull { Regex(nextSet, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }?.let { return it }
            sleep(200)
        }
        return null
    }

    private fun scrollStep(down: Boolean) {
        val x = displayWidth / 2
        val from = (displayHeight * if (down) 0.75 else 0.35).toInt()
        val to = (displayHeight * if (down) 0.40 else 0.70).toInt()
        swipePx(x, from, x, to, 120)
        sleep(250)
    }

    private fun openSettings() {
        goHome()
        val entry = waitForAny("^ajustes$|^settings$", 10_000)
            ?: throw AssertionError(
                "No hay acceso a Ajustes en Home. Visibles: " + allTexts().joinToString("; ")
            )
        tap(entry)
        if (waitForAny("anotar calentamientos|entrenamiento|idioma|general", 15_000) != null) return
        if (anyMatch("anotar calentamientos|entrenamiento|idioma|general").isNotEmpty()) return
        throw AssertionError(
            "La pantalla de Ajustes no quedo compuesta. Visibles: " + allTexts().joinToString("; ")
        )
    }

    private fun settingsSwitch(): Nodo {
        var titles = anyMatch(logWarmupTitle)
        var intento = 0
        while (titles.isEmpty() && intento < 2) {
            if (anyMatch("feedback|backup|datos y privacidad").isEmpty()) {
                openSettings()
            }
            val ready = System.currentTimeMillis() + 15_000
            while (System.currentTimeMillis() < ready &&
                anyMatch("feedback|backup|datos y privacidad").isEmpty()
            ) {
                sleep(250)
            }
            repeat(8) { scrollStep(down = false) }
            titles = anyMatch(logWarmupTitle)
            var steps = 0
            while (titles.isEmpty() && steps < 20) {
                scrollStep(down = true)
                titles = anyMatch(logWarmupTitle)
                steps++
            }
            steps = 0
            while (titles.isEmpty() && steps < 20) {
                scrollStep(down = false)
                titles = anyMatch(logWarmupTitle)
                steps++
            }
            intento++
        }
        assertTrue("No se encontro el ajuste 'Anotar calentamientos'", titles.isNotEmpty())
        val title = titles.last()
        val tol = maxOf(48, title.bounds.height())
        val xMin = (displayWidth * 0.6).toInt()
        // En Compose no hay className "Switch": el interruptor es el nodo clickable/toggleable
        // a la derecha del titulo y a la misma altura (mismo fallback que el E2E).
        val switches = nodes().filter {
            it.clickable &&
                abs(it.bounds.centerY() - title.bounds.centerY()) <= tol &&
                it.bounds.left >= xMin &&
                it.bounds.width() > 0
        }
        assertTrue("No se encontro el Switch de 'Anotar calentamientos'", switches.isNotEmpty())
        return switches.maxBy { area(it) }
    }

    private fun commonAncestorArea(a: Nodo, b: Nodo, snap: List<Nodo>): Long? {
        val left = minOf(a.bounds.left, b.bounds.left)
        val top = minOf(a.bounds.top, b.bounds.top)
        val right = maxOf(a.bounds.right, b.bounds.right)
        val bottom = maxOf(a.bounds.bottom, b.bounds.bottom)
        return snap.filter {
            it.bounds.left <= left && it.bounds.top <= top &&
                it.bounds.right >= right && it.bounds.bottom >= bottom
        }.minOfOrNull { it.bounds.width().toLong() * it.bounds.height().toLong() }
    }

    private fun cardInputs(): List<Nodo> {
        val snap = nodes()
        val re = patternFor(Sel.COMPLETE_SET)
        val anchor = snap.firstOrNull { re.matches(it.text) || re.matches(it.desc) }
        assertTrue("Falta el boton Completar serie", anchor != null)
        val inputs = snap.filter {
            it.editable && it.enabled && it.bounds.width() > 0 && it.bounds.height() > 0
        }
        if (inputs.size <= 2) return inputs.sortedBy { it.bounds.left }

        val screenArea = displayWidth.toLong() * displayHeight.toLong()
        val tight = inputs.filter { nodo ->
            val area = commonAncestorArea(anchor!!, nodo, snap)
            area != null && area < (screenArea * 0.75).toLong()
        }
        if (tight.size >= 2) return tight.sortedBy { it.bounds.left }

        return inputs
            .sortedBy { abs(it.bounds.centerY() - anchor!!.bounds.centerY()) }
            .take(2)
            .sortedBy { it.bounds.left }
    }

    private fun numericGhosts(field: Nodo): List<String> {
        val rx = Regex("^\\d+(?:[.,]\\d+)?$")
        return nodes().filter { n ->
            rx.matches(n.desc.trim()) &&
                field.bounds.left <= n.bounds.centerX() && n.bounds.centerX() <= field.bounds.right &&
                field.bounds.top <= n.bounds.centerY() && n.bounds.centerY() <= field.bounds.bottom
        }.map { it.desc.trim() }
    }

    private fun restNotificationPosted(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val titleRx = Regex("descanso|\\brest\\b", RegexOption.IGNORE_CASE)
        val active = nm.activeNotifications.any { sbn ->
            sbn.notification.channelId == channelOngoing &&
                sbn.packageName == context.packageName &&
                titleRx.containsMatchIn(
                    sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                )
        }
        return active && nm.getNotificationChannel(channelOngoing) != null
    }

    private fun currentIsWarmup(): Boolean = anyMatch(posWarmup).isNotEmpty()

    private fun focusOtherSetThenBack() {
        val nexts = nodes().filter { Regex(nextSet, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }
        assertTrue("No hay flecha 'Serie siguiente' para recomponer la card", nexts.isNotEmpty())
        tap(nexts[0])
        assertTrue(
            "Tras 'Serie siguiente' la card no mostro una serie efectiva. " + warmupState(),
            awaitLabel(posWorking, 6_000)
        )
        val prevs = awaitNode(prevSet, 6_000)
        assertTrue(
            "No hay flecha 'Serie anterior' tras avanzar de serie. Visibles: " +
                allTexts().joinToString("; "),
            prevs != null
        )
        tap(prevs!!)
        if (!awaitLabel(posWarmup, 12_000)) {
            awaitNode(prevSet, 2_000)?.let { tap(it) }
            assertTrue(
                "Issue #35: 'Serie anterior' no volvio al calentamiento en la card. " + warmupState(),
                awaitLabel(posWarmup, 12_000)
            )
        }
    }

    private fun resumeToSession() {
        val resume = anyMatch("continuar|entreno\\s+en\\s+curso|entreno\\s+libre")
        assertTrue("No se pudo volver a la sesion activa", resume.isNotEmpty())
        tap(resume.maxBy { area(it) })
        waitAny(Sel.COMPLETE_SET, 10_000)
    }

    @Test
    fun flowIssue35Warmup() {
        nowSet()
        waitAny(Sel.HERO_TODAY, 20_000)
        val tStart = System.currentTimeMillis()
        tapAny(Sel.HERO_START)
        awaitWorkoutCard(15_000)
        println("[TIMING] warmup card=" + (System.currentTimeMillis() - tStart) + "ms")
        awaitStableSetLabel()
        println("[TIMING] warmup label=" + (System.currentTimeMillis() - tStart) + "ms")

        // 1) La serie actual debe ser calentamiento.
        if (!currentIsWarmup()) {
            assertTrue(
                "La card no tiene series cargadas en Room antes de tocar el toggle. " + warmupState(),
                focusedPendingSets() > 0 || run {
                    val deadline = System.currentTimeMillis() + 2_000
                    while (focusedPendingSets() <= 0 && System.currentTimeMillis() < deadline) sleep(200)
                    focusedPendingSets() > 0
                }
            )
            tapAny(warmupPill)
            if (!awaitWarmups(true, 1, 6_000)) tapIfAny(warmupPill, 3_000)
            assertTrue(
                "El toggle de calentamiento no dejo la serie actual en WARMUP en Room. " + warmupState(),
                awaitWarmups(true, 1, 8_000)
            )
        }
        assertTrue(
            "La card no mostro el calentamiento tras marcarlo. " + warmupState(),
            awaitLabel(posWarmup, 20_000)
        )

        var inputs = cardInputs()
        enterText(inputs[0], "40")
        inputs = cardInputs()
        enterText(inputs[1], "10")
        focusOtherSetThenBack()

        inputs = cardInputs()
        val weightInput = inputs[0]
        val repsInput = inputs[1]
        val weightText = weightInput.text.trim()
        val repsText = repsInput.text.trim()
        assertTrue(
            "Issue #35: el calentamiento debe abrir con el campo de PESO vacio, " +
                "pero trae texto real precargado: '$weightText'",
            weightText == ""
        )
        assertTrue(
            "Issue #35: el campo de REPS del calentamiento debe estar vacio, trae '$repsText'",
            repsText == ""
        )
        val weightGhosts = numericGhosts(weightInput)
        assertTrue(
            "Issue #35: el fantasma del PESO debe exponer el plan (40) como content-desc numerico, " +
                "visto=$weightGhosts. Sin esto el caso no distingue fantasma de prefill.",
            weightGhosts.contains("40")
        )
        val repsGhosts = numericGhosts(repsInput)
        assertTrue(
            "Issue #35: el fantasma de REPS debe exponer el plan (10) como content-desc numerico, " +
                "visto=$repsGhosts",
            repsGhosts.contains("10")
        )

        // Completar el calentamiento: debe arrancar descanso y postear la notificacion.
        tapAny(Sel.COMPLETE_SET)
        waitAny(Sel.SKIP_REST, 6_000)
        assertTrue(
            "Issue P0: completar un calentamiento no posteo la notificacion del descanso " +
                "(falto canal $channelOngoing con titulo de descanso en NotificationManager de $context.packageName)",
            restNotificationPosted()
        )
        tapAny(Sel.SKIP_REST)
        sleep(500)

        // Apagar el modo devuelve la serie enfocada a efectiva.
        if (focusedWarmups() == 1) {
            tapAny(warmupPill)
            assertTrue(
                "Apagar el modo calentamiento no devolvio la serie enfocada a efectiva en Room. " +
                    warmupState(),
                awaitWarmups(true, 0, 8_000)
            )
        }

        for (i in 0 until 6) {
            if (awaitLabel(posWorking, 8_000)) break
            if (anyMatch(Sel.SET_LABEL).isEmpty()) {
                throw AssertionError(
                    "Card sin label tras apagar el modo calentamiento. " +
                        "warmupOff=" + anyMatch(Sel.WARMUP_OFF).size +
                        " warmupOn=" + anyMatch(Sel.WARMUP_ON).size +
                        " visibles=" + allTexts().joinToString("; ")
                )
            }
            val next = waitNextNav()
            if (next == null) break
            tap(next)
            awaitLabel(Sel.SET_LABEL, 4_000)
        }
        assertTrue(
            "Tras el descanso no se encontro una serie efectiva pendiente. " + warmupState(),
            awaitLabel(posWorking, 8_000)
        )

        repeat(3) {
            if (focusedWarmups() > 0) return@repeat
            tapIfAny(warmupPill, 2_000)
            awaitWarmups(true, 1, 2_000)
        }
        assertTrue(
            "No quedo una serie en calentamiento pendiente para el toggle apagado. " + warmupState(),
            awaitWarmups(true, 1, 4_000)
        )

        // 2) Apagar el toggle con la sesion abierta: no deben quedar calentamientos.
        pressBack()
        sleep(800)
        tapTextScrolling(cardSettings)
        var switch = settingsSwitch()
        if (switch.checked) {
            tap(switch)
            sleep(600)
        }
        pressBack()
        sleep(800)
        resumeToSession()

        assertTrue(
            "Issue P0: con 'Anotar calentamientos' apagado quedan " + pendingWarmups() +
                " series WARMUP pendientes en Room",
            awaitWarmups(false, 0, 8_000)
        )

        val left = anyMatch(posWarmup)
        assertFalse(
            "Issue P0: con 'Anotar calentamientos' apagado la serie actual sigue siendo calentamiento: " +
                left.joinToString(", ") { it.text.ifBlank { it.desc } },
            left.isNotEmpty()
        )
        assertTrue(
            "Issue P0: tras apagar 'Anotar calentamientos' la serie actual deberia volver a efectiva",
            anyMatch(posWorking).isNotEmpty()
        )

        // Restaurar la preferencia y descartar la sesion.
        pressBack()
        sleep(600)
        tapTextScrolling(cardSettings)
        switch = settingsSwitch()
        if (!switch.checked) {
            tap(switch)
            sleep(400)
        }
        pressBack()
        sleep(600)
        val resume = anyMatch("continuar|entreno\\s+en\\s+curso")
        if (resume.isNotEmpty()) {
            tap(resume.maxBy { area(it) })
            sleep(600)
            val discard = anyMatch("^descartar$")
            if (discard.isNotEmpty()) {
                tap(discard[0])
                sleep(600)
                val confirm = anyMatch("^descartar$|^salir$|^si$|^sí$")
                if (confirm.isNotEmpty()) tap(confirm.last())
            }
        }
    }
}
