package com.gymapp.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.UiObject2
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * E2E de calentamientos (P0 2026-12-09).
 * Port 1:1 de tools/e2e/cases/issue_35_warmup.py.
 */
@RunWith(AndroidJUnit4::class)
class Issue35WarmupTest : E2EBase() {

    private val warmupPill = "^calent\\.$|^warmup$"
    // Etiqueta central de la serie enfocada (incluye "de N"); las pills de navegacion no.
    // Sin anclas: el arbol que sirve findObjects expone el texto de la card con sufijo, asi que
    // un patron anclado con "$" nunca matchea (By.text anclado devuelve 0 con el nodo presente;
    // medido con el label "Calent. 1 de 1" en pantalla).
    private val posWarmup = "^calent\\.\\s*\\d+\\s+de\\s+\\d+$|^warmup\\s+\\d+\\s+of\\s+\\d+$"
    private val posWorking = "^serie\\s+\\d+\\s+de\\s+\\d+$|^set\\s+\\d+\\s+of\\s+\\d+$"
    private val logWarmupTitle = "anotar\\s+calentamientos|log\\s+warm-?up"
    private val preWorkoutSkip = "omitir|skip"
    private val channelOngoing = "rest_timer_v2"
    private val accept = "^aceptar$|^accept$"
    private val nextSet = "serie\\s+siguiente|next\\s+set"
    private val prevSet = "serie\\s+anterior|previous\\s+set"
    private val cardSettings = "ajustes|configuraci[oó]n"

    // ---------- helpers (mismos pasos que el caso Python) ----------

    private fun area(n: Nodo): Int = n.bounds.width() * n.bounds.height()

    private fun isField(obj: UiObject2): Boolean =
        runCatching { obj.className }.getOrNull().orEmpty().contains("EditText", ignoreCase = true)

    private fun isEnabled(nodo: Nodo): Boolean = runCatching { nodo.obj.isEnabled }.getOrDefault(false)

    private fun nowSet() {
        repeat(3) {
            val hits = anyMatch(accept)
            if (hits.isEmpty()) return
            tap(hits[0])
            sleep(800)
        }
    }

    private fun swipeDown() {
        val x = device.displayWidth / 2
        val y1 = (device.displayHeight * 0.78).toInt()
        val y2 = (device.displayHeight * 0.25).toInt()
        device.swipe(x, y1, x, y2, 30)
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

    private fun isChecked(nodo: Nodo): Boolean = runCatching { nodo.obj.isChecked }.getOrDefault(false)

    /**
     * Etiqueta central de la serie ya cargada y estable en dos lecturas. Tras iniciar el entreno
     * la card se dibuja antes de que Room entregue la lista de series: [awaitWorkoutCard] puede
     * volver con el label aun vacio y la siguiente lectura (marcar calentamiento) leeria la card
     * a medio componer. Esperar dos lecturas iguales ata la espera al estado real, no a un reloj.
     */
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

    /** Primer ejercicio con series pendientes: el que enfoca la card al abrir la sesion. */
    private val firstPendingExercise =
        "(select exerciseId from workout_sets where isCompleted = 0 order by id limit 1)"

    /** Los tres conteos en UNA copia de la DB y UNA query: antes eran 3 copias de 3 `run-as`. */
    private data class WarmupCounts(val all: Int, val focused: Int, val focusedSets: Int)

    private fun warmupCounts(): WarmupCounts = runCatching {
        withAppDb { db ->
            db.rawQuery(
                "select (select count(*) from workout_sets where isWarmup = 1 and isCompleted = 0)," +
                    " (select count(*) from workout_sets where isWarmup = 1 and isCompleted = 0" +
                    " and exerciseId = " + firstPendingExercise + ")," +
                    " (select count(*) from workout_sets where isCompleted = 0" +
                    " and exerciseId = " + firstPendingExercise + ")",
                null
            ).use { c ->
                if (c.moveToFirst()) WarmupCounts(c.getInt(0), c.getInt(1), c.getInt(2))
                else WarmupCounts(-1, -1, -1)
            }
        }
    }.getOrDefault(WarmupCounts(-1, -1, -1))

    /** Series en calentamiento pendientes de TODA la sesion (el toggle apagado las borra todas). */
    private fun pendingWarmups(): Int = warmupCounts().all

    /**
     * Calentamientos pendientes del ejercicio ENFOCADO. Contar los de toda la sesion hace pasar
     * el marcado aunque el toque no haya reescrito el set que muestra la card.
     */
    private fun focusedWarmups(): Int = warmupCounts().focused

    private fun focusedPendingSets(): Int = warmupCounts().focusedSets

    /** Espera por estado real en Room; nunca por el texto de un nodo que puede quedar cacheado. */
    private fun awaitWarmups(focused: Boolean, expected: Int, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val counts = warmupCounts()
            val got = if (focused) counts.focused else counts.all
            if (got == expected || System.currentTimeMillis() >= deadline) return got == expected
            sleep(400)
        }
    }

    /**
     * Label de la card que acaba de cambiar. Se relee el arbol con findObjects: el finder de
     * waitForAny devuelve la jerarquia cacheada y puede tardar decenas de segundos en ver un
     * texto nuevo (medido en corrida completa: label presente y `waitForAny` sin verlo 20 s).
     */
    private fun awaitLabel(re: String, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            if (anyMatch(re).isNotEmpty() || System.currentTimeMillis() >= deadline) {
                return anyMatch(re).isNotEmpty()
            }
            sleep(250)
        }
    }

    /** Primer nodo que matchea, releido con findObjects (el finder de waitForAny cachea). */
    private fun awaitNode(re: String, timeoutMs: Long): Nodo? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            anyMatch(re).firstOrNull()?.let { return it }
            if (System.currentTimeMillis() >= deadline) return null
            sleep(250)
        }
    }

    /** Contexto para los fallos: labels, pills y series del ejercicio enfocado. */
    private fun warmupState(): String = runCatching {
        val counts = warmupCounts()
        "labels=" + anyMatch("^calent\\.?|^warmup|^serie\\s|^set\\s").joinToString("|") {
            it.text.ifBlank { it.desc }.trim()
        } + " pillsOn=" + anyMatch(Sel.WARMUP_ON).size +
            " pillsOff=" + anyMatch(Sel.WARMUP_OFF).size +
            " pendingAll=" + counts.all +
            " pendingFocused=" + counts.focused +
            " setsFocused=" + counts.focusedSets +
            " visibles=" + allTexts().joinToString("; ")
    }.getOrDefault("estado ilegible")

    /** Flecha 'Serie siguiente' compuesta; se espera en vez de leerla en el mismo frame del tap. */
    private fun waitNextNav(timeoutMs: Long = 4_000): Nodo? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            nodes().firstOrNull { Regex(nextSet, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }?.let { return it }
            sleep(200)
        }
        return null
    }


    /** Desplaza ~35% de pantalla sin fling: un swipe rapido saltea el bloque de Entrenamiento. */
    private fun scrollStep(down: Boolean) {
        val x = device.displayWidth / 2
        val from = (device.displayHeight * if (down) 0.75 else 0.35).toInt()
        val to = (device.displayHeight * if (down) 0.40 else 0.70).toInt()
        device.swipe(x, from, x, to, 120)
        sleep(250)
    }

    /** Switch de 'Anotar calentamientos', con los mismos fallbacks que el caso Python. */
    /** Ajustes se abre desde la barra superior (content-desc Ajustes/Settings), no desde la lista. */
    private fun openSettings() {
        goHome()
        ensureAppFocused()
        val entry = waitForAny("^ajustes$|^settings$", 10_000)
            ?: throw AssertionError(
                "No hay acceso a Ajustes en Home. Visibles: " + allTexts().joinToString("; ")
            )
        tap(entry)
        // El deadline es del NODO, no del primer snapshot: se consulta por evento y, si el
        // snapshot previo vencio el tope, se relee la jerarquia antes de fallar.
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
            // Estado de Ajustes compuesta (no tiempo fijo): recien se scrollea cuando la lista
            // tiene filas reales; si la pantalla esta vacia se reabre desde Home.
            if (anyMatch("feedback|backup|datos y privacidad").isEmpty()) {
                openSettings()
            }
            val ready = System.currentTimeMillis() + 15_000
            while (System.currentTimeMillis() < ready &&
                anyMatch("feedback|backup|datos y privacidad").isEmpty()
            ) {
                sleep(250)
            }
            // Barrido de arriba hacia abajo y de vuelta, paso corto con chequeo en cada paso.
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
        var switches = nodes().filter {
            it.obj.className.lowercase().contains("switch") &&
                abs(it.bounds.centerY() - title.bounds.centerY()) <= tol &&
                it.bounds.width() > 0
        }
        if (switches.isEmpty()) {
            val xMin = (device.displayWidth * 0.6).toInt()
            switches = nodes().filter {
                runCatching { it.obj.isClickable }.getOrDefault(false) &&
                    abs(it.bounds.centerY() - title.bounds.centerY()) <= tol &&
                    it.bounds.left >= xMin
            }
        }
        assertTrue("No se encontro el Switch de 'Anotar calentamientos'", switches.isNotEmpty())
        return switches.maxBy { area(it) }
    }

    private fun ancestorChain(obj: UiObject2): List<Pair<String, android.graphics.Rect>> {
        val chain = mutableListOf<Pair<String, android.graphics.Rect>>()
        var current: UiObject2? = obj
        var guard = 0
        while (current != null && guard++ < 64) {
            val node = current
            val bounds = runCatching { node.visibleBounds }.getOrNull() ?: break
            val cls = runCatching { node.className }.getOrNull().orEmpty()
            chain.add(cls to android.graphics.Rect(bounds))
            current = runCatching { node.parent }.getOrNull()
        }
        return chain
    }

    private fun commonAncestorArea(a: UiObject2, b: UiObject2): Long? {
        val chainA = ancestorChain(a)
        for ((cls, rect) in ancestorChain(b)) {
            val hit = chainA.firstOrNull { it.first == cls && it.second == rect } ?: continue
            return hit.second.width().toLong() * hit.second.height().toLong()
        }
        return null
    }

    /** Inputs de la card del ancla: agrupa por ancestro comun y cae a bounds si Compose aplana. */
    private fun cardInputs(): List<Nodo> {
        val completes = anyMatch(Sel.COMPLETE_SET)
        assertTrue("Falta el boton Completar serie", completes.isNotEmpty())
        val anchor = completes[0]
        val inputs = nodes().filter {
            isField(it.obj) && isEnabled(it) && it.bounds.width() > 0 && it.bounds.height() > 0
        }
        if (inputs.size <= 2) return inputs.sortedBy { it.bounds.left }

        val screenArea = device.displayWidth.toLong() * device.displayHeight.toLong()
        val tight = inputs.filter { nodo ->
            val area = commonAncestorArea(anchor.obj, nodo.obj)
            area != null && area < (screenArea * 0.75).toLong()
        }
        if (tight.size >= 2) return tight.sortedBy { it.bounds.left }

        return inputs
            .sortedBy { abs(it.bounds.centerY() - anchor.bounds.centerY()) }
            .take(2)
            .sortedBy { it.bounds.left }
    }

    /** tap + borrar texto previo + input text + cerrar IME, igual que enter_text del harness. */
    private fun enterText(nodo: Nodo, value: String) {
        // Escritura directa por accesibilidad: reemplaza el contenido sin shell("input ...").
        nodo.obj.click()
        nodo.obj.text = value
        if (shell("dumpsys input_method").contains("mInputShown=true")) device.pressBack()
    }

    /** content-desc numericos dentro del area del input (fantasma del plan). */
    private fun numericGhosts(field: Nodo): List<String> {
        val rx = Regex("^\\d+(?:[.,]\\d+)?$")
        return nodes().filter { n ->
            rx.matches(n.desc.trim()) &&
                field.bounds.left <= n.bounds.centerX() && n.bounds.centerX() <= field.bounds.right &&
                field.bounds.top <= n.bounds.centerY() && n.bounds.centerY() <= field.bounds.bottom
        }.map { it.desc.trim() }
    }

    /** True si el descanso EN CURSO posteo su notificacion (canal + titulo "Descanso"). */
    private fun restNotificationPosted(): Boolean {
        val out = shell("dumpsys notification --noredact")
        val titleRx = Regex("android\\.title=.*(descanso|\\brest\\b)", RegexOption.IGNORE_CASE)
        return out.split("NotificationRecord(").any { block ->
            block.contains(pkg) && block.contains(channelOngoing) && titleRx.containsMatchIn(block)
        }
    }

    /** El content-desc del toggle refleja el MODO global; el tipo real esta en la etiqueta central. */
    private fun currentIsWarmup(): Boolean = anyMatch(posWarmup).isNotEmpty()

    private fun focusOtherSetThenBack() {
        val nexts = nodes().filter { Regex(nextSet, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }
        assertTrue("No hay flecha 'Serie siguiente' para recomponer la card", nexts.isNotEmpty())
        tap(nexts[0])
        assertTrue(
            "Tras 'Serie siguiente' la card no mostro una serie efectiva. " + warmupState(),
            awaitLabel(posWorking, 6_000)
        )
        // La pill "Serie anterior" se recompone un frame despues de la etiqueta: esperarla
        // con timeout en vez de leerla en el mismo dump.
        // Medido: con la serie 1 ya en WARMUP en Room, "Serie anterior" vuelve al calentamiento
        // en un solo paso. El reintento cubre un toque perdido, no una cadena de retrocesos.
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
                awaitLabel(posWarmup, 12_000) // tope medido: label ~6,5 s bajo carga (Room)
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
        // La hoja "Antes de arrancar" aparece con delay: esperar card o hoja.
        awaitWorkoutCard(15_000)
        println("[TIMING] warmup card=" + (System.currentTimeMillis() - tStart) + "ms")
        // La card se dibuja antes de que Room entregue las series; sin esto el toque del toggle
        // puede caer con currentSet nulo y no reescribir el set actual.
        awaitStableSetLabel()
        println("[TIMING] warmup label=" + (System.currentTimeMillis() - tStart) + "ms")

        // 1) La serie actual debe ser calentamiento: la rutina sembrada trae solo series
        // efectivas, asi que se prende el modo y el set actual se reescribe en Room.
        if (!currentIsWarmup()) {
            // El toque necesita la card respaldada por Room (si cae con currentSet nulo solo
            // cambia el modo y no reescribe el set).
            assertTrue(
                "La card no tiene series cargadas en Room antes de tocar el toggle. " + warmupState(),
                focusedPendingSets() > 0 || run {
                    val deadline = System.currentTimeMillis() + 2_000
                    while (focusedPendingSets() <= 0 && System.currentTimeMillis() < deadline) sleep(200)
                    focusedPendingSets() > 0
                }
            )
            tapAny(warmupPill)
            // Verificacion por la DB del ejercicio enfocado: si el toque no reescribio el set,
            // se reintenta una vez.
            if (!awaitWarmups(true, 1, 6_000)) tapIfAny(warmupPill, 3_000)
            assertTrue(
                "El toggle de calentamiento no dejo la serie actual en WARMUP en Room. " + warmupState(),
                awaitWarmups(true, 1, 8_000)
            )
        }
        assertTrue(
            "La card no mostro el calentamiento tras marcarlo. " + warmupState(),
            awaitLabel(posWarmup, 20_000) // medido >12 s en corrida completa (Room bajo carga)
        )

        // Guardar un plan real en la serie y recomponer la card: el estado inicial vuelve
        // a leer la serie con peso/reps > 0; el fantasma debe vivir solo en content-desc.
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

        // skip_rest_btn confirma que el descanso arranco en pantalla; el dump confirma el aviso.
        waitAny(Sel.SKIP_REST, 6_000)
        assertTrue(
            "Issue P0: completar un calentamiento no posteo la notificacion del descanso " +
                "(falto canal $channelOngoing con titulo de descanso en un NotificationRecord de $pkg)",
            restNotificationPosted()
        )
        tapAny(Sel.SKIP_REST)
        sleep(500)

        // Apagar el modo devuelve la serie enfocada a efectiva. Se decide por Room (el desc del
        // toggle y el label pueden quedar cacheados) y se verifica ahi mismo.
        if (focusedWarmups() == 1) {
            tapAny(warmupPill)
            assertTrue(
                "Apagar el modo calentamiento no devolvio la serie enfocada a efectiva en Room. " +
                    warmupState(),
                awaitWarmups(true, 0, 8_000)
            )
        }

        for (i in 0 until 6) {
            // El toggle y el avance reescriben el set en Room y recomponen la card con latencia
            // variable: esperar el estado objetivo en vez de un sleep fijo.
            if (awaitLabel(posWorking, 8_000)) break
            // Si la card quedo sin label, el foco puede estar en un set borrado por el toggle:
            // se falla con el estado en ese instante (no con un timeout mudo).
            if (anyMatch(Sel.SET_LABEL).isEmpty()) {
                throw AssertionError(
                    "Card sin label tras apagar el modo calentamiento. " +
                        "warmupOff=" + anyMatch(Sel.WARMUP_OFF).size +
                        " warmupOn=" + anyMatch(Sel.WARMUP_ON).size +
                        " visibles=" + allTexts().joinToString("; ")
                )
            }
            // La flecha se recompone un frame despues del tap: esperarla en vez de leer vacio.
            val next = waitNextNav()
            if (next == null) break
            tap(next)
            // Tras avanzar, la card recompone el label: esperarlo antes de decidir.
            awaitLabel(Sel.SET_LABEL, 4_000)
        }
        assertTrue(
            "Tras el descanso no se encontro una serie efectiva pendiente. " + warmupState(),
            awaitLabel(posWorking, 8_000)
        )

        // Marcar la serie efectiva actual como calentamiento PENDIENTE: es la que el toggle
        // apagado debe borrar. Se guia por Room, no por el label cacheado.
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
        device.pressBack()
        sleep(800)
        tapTextScrolling(cardSettings)
        var switch = settingsSwitch()
        if (isChecked(switch)) {
            tap(switch)
            sleep(600)
        }
        device.pressBack()
        sleep(800)
        // resumeToSession() replica el assert del caso Python sobre "continuar".
        resumeToSession()

        // Prueba real del toggle apagado: Room no debe quedar con calentamientos pendientes.
        assertTrue(
            "Issue P0: con 'Anotar calentamientos' apagado quedan " + pendingWarmups() +
                " series WARMUP pendientes en Room",
            awaitWarmups(false, 0, 8_000)
        )

        // Un calentamiento ya completado sigue en el historial; lo que no puede quedar es
        // la serie ACTUAL en calentamiento (la etiqueta central incluye "de N").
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
        device.pressBack()
        sleep(600)
        tapTextScrolling(cardSettings)
        switch = settingsSwitch()
        if (!isChecked(switch)) {
            tap(switch)
            sleep(400)
        }
        device.pressBack()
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
