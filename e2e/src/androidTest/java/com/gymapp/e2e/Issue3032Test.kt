package com.gymapp.e2e

import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor

/**
 * Port 1:1 de tools/e2e/cases/issue_30_32.py.
 *
 * Las coordenadas salen de visibleBounds (equivale a bounds del dump). El caso no
 * compara colores, asi que no hace falta dumpear XML a mano; el banner y el switch
 * se leen de los nodos vivos (text/desc/checked).
 */
class Issue3032Test : E2EBase() {

    companion object {
        private const val BANNER_SELECTOR = """sugerencia:|suggested:"""
        private const val START_ROUTINE = """iniciar\s+rutina|start\s+routine"""
        private const val SKIP = """omitir|skip"""
        private const val NEXT_SET = """serie\s+siguiente|next\s+set"""
        private const val FINISH = """finalizar"""
        private const val SAVE_BTN = """^guardar$|guardar\s+rutina|guardar"""
        private const val SUMMARY_TITLE = """resumen\s+de\s+ses[ió]on|volumen\s+(total|por\s+m[uú]sculo)"""
        private const val ENTRENO_IDLE = """iniciar\s+entreno\s+libre|start\s+empty\s+workout"""
        private const val MIGRATION = """c[oó]mo\s+cargabas|cargabas\s+tus\s+pesos"""
        private const val APPLY = """^aplicar$"""
        private const val UPDATE_ROUTINE = """actualizar\s+rutina\?"""
        private const val ONCE = """solo\s+por\s+esta\s+vez|just\s+this\s+time"""
        private const val CLOSE_BTN = """cerrar"""
        private val BANNER_REGEX = Regex("""([0-9]+(?:[.,][0-9]+)?)\s*kg\s*[x×]\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val SET_LABEL = Regex("""^(serie|calent\.?|warmup)\s+\d+\s+de\s+\d+$""", RegexOption.IGNORE_CASE)
        private val DIGIT = Regex("""\d""")
    }

    @Test
    fun flowIssue3032() {
        // reset_app del Python equivale al resetApp() automatico de @Before.
        ensureSession()
        // Sin historial no hay sugerencia. Si el banner no aparece, se completa y guarda
        // una sesion previa y se vuelve a arrancar la MISMA rutina (el hero cambia al finalizar).
        val title = sessionTitle()
        if (bannerValues() == null) {
            completeOneSet()
            finishAndHome()
            startNamedRoutine(title)
            ensureSession()
        }
        // 1) Valores visibles antes de tocar nada.
        val before = bannerValues()

        // 2) Serie desviada: peso real distinto al sugerido y reps fuera del rango mostrado.
        val doneButtons = anyMatch(Sel.COMPLETE_SET)
        if (doneButtons.isEmpty()) throw AssertionError("No hay serie incompleta en la sesion activa")
        var inputs = cardInputs(doneButtons.first())
        if (inputs.size < 2) {
            throw AssertionError("Se esperaban inputs de peso y reps, hay ${inputs.size}")
        }

        val performedWeight = if (before != null) before.first + 10.0 else 50.0
        val performedReps = 11

        val weightText =
            if (performedWeight == floor(performedWeight)) performedWeight.toInt().toString()
            else performedWeight.toString()
        enterText(inputs[0], weightText)
        enterText(inputs[1], performedReps.toString())
        val ready = anyMatch(Sel.COMPLETE_SET)
        if (ready.isEmpty()) throw AssertionError("No hay boton de completar serie")
        tap(ready.first())
        if (waitForAny(Sel.SKIP_REST, 5_000) != null) {
            tapIfAny(Sel.SKIP_REST, 3_000)
        }

        // 3) El banner de la siguiente serie debe anclarse a lo hecho, no al target guardado.
        // Puede quedar debajo del fold o tardar en recomponerse tras el descanso.
        // Estado real: el banner tiene que estar presente y verse igual en dos lecturas
        // seguidas (recomposicion terminada). Si no esta a la vista, se scrollea el contenido.
        waitAny(Sel.COMPLETE_SET, 10_000)
        var prevBanner: String? = null
        var stable = 0
        val bannerDeadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < bannerDeadline && stable < 2) {
            runCatching { device.waitForIdle(500) }
            val hit = anyMatch(BANNER_SELECTOR).firstOrNull()
            val key = hit?.let { it.bounds.toString() + it.text }
            if (key != null && key == prevBanner) stable++ else stable = 0
            prevBanner = key
            sleep(250)
        }
        if (stable < 2) {
            throw AssertionError("El banner de sugerencia no quedo visible ni estable. Visibles: " + allTexts().joinToString("; "))
        }
        val after = bannerValues()
            ?: throw AssertionError("El banner de sugerencia no muestra peso/reps")
        val weightAfter = after.first
        val repsAfter = after.second

        if (abs(weightAfter - performedWeight) >= 0.01) {
            throw AssertionError(
                "El banner muestra $weightAfter kg de display; se hizo $performedWeight kg " +
                    "(bug de unidades o target viejo)"
            )
        }
        if (repsAfter != performedReps) {
            throw AssertionError("El banner muestra $repsAfter reps; se hicieron $performedReps reps")
        }
        if (before != null && abs(before.first - performedWeight) > 0.01) {
            if (abs(weightAfter - before.first) <= 0.01) {
                throw AssertionError(
                    "El banner sigue mostrando el target viejo (${before.first} kg) pese a la serie real"
                )
            }
        }
    }

    // ---------- helpers portados del Python ----------

    private fun ensureSession() {
        if (anyMatch(Sel.COMPLETE_SET).isEmpty()) {
            // Arrancar siempre una rutina de la LISTA (no el hero): el hero cambia de rutina
            // al terminar y la segunda sesion no tendria historial del mismo ejercicio.
            val tapped = runCatching {
                tapText(START_ROUTINE, scrollIfNeeded = true, timeoutMs = 5_000, minYFraction = 0.35f)
            }.isSuccess
            if (!tapped) tapAny(Sel.HERO_START)
            // La hoja "Antes de arrancar" aparece con delay: esperar card o hoja.
            awaitWorkoutCard(15_000)
        }
        // Saltar calentamientos con la flecha si la card actual no es una Serie real.
        repeat(6) {
            val labels = anyMatch(Sel.SET_LABEL)
            if (labels.isNotEmpty() && labels.first().text.trim().lowercase().startsWith("serie")) return
            val nexts = nodes().filter { n ->
                Regex(NEXT_SET, RegexOption.IGNORE_CASE).containsMatchIn(n.desc)
            }
            if (nexts.isEmpty()) return
            tap(nexts.first())
        }
    }

    /** Lee (peso, reps) del banner de sugerencia en unidad de display. */
    private fun bannerValues(): Pair<Double, Int>? {
        for (node in anyMatch(BANNER_SELECTOR)) {
            val text = node.text.ifBlank { node.desc }
            val match = BANNER_REGEX.find(text) ?: continue
            val weight = match.groupValues[1].replace(",", ".").toDouble()
            return weight to match.groupValues[2].toInt()
        }
        return null
    }

    private fun completeOneSet() {
        val done = anyMatch(Sel.COMPLETE_SET)
        if (done.isEmpty()) throw AssertionError("No hay serie incompleta para sembrar historial")
        val inputs = cardInputs(done.first())
        if (inputs.size < 2) throw AssertionError("La card no expone peso/reps")
        enterText(inputs[0], "50")
        enterText(inputs[1], "10")
        val completes = anyMatch(Sel.COMPLETE_SET)
        if (completes.isEmpty()) throw AssertionError("No hay boton de completar serie")
        tap(completes.first())
        if (waitForAny(Sel.SKIP_REST, 5_000) != null) {
            tapIfAny(Sel.SKIP_REST, 3_000)
        }
    }

    private fun finishAndHome() {
        tapAny(FINISH)
        if (anyMatch(SAVE_BTN).isNotEmpty()) tapIfAny(SAVE_BTN, 3_000)
        waitAny(Sel.SESSION_SUMMARY, 10_000)
        // El selector generico session_summary ("series") tambien matchea el header de Home:
        // para decidir si quedo el resumen abierto usar solo el titulo/seccion del resumen.
        val deadline = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < deadline) {
            val summaryOpen = anyMatch(SUMMARY_TITLE).isNotEmpty()
            val migrationOpen = anyMatch(MIGRATION).isNotEmpty()
            val updateOpen = anyMatch(UPDATE_ROUTINE).isNotEmpty()
            val entrenoIdle = anyMatch(ENTRENO_IDLE).isNotEmpty()
            if ((anyMatch(Sel.HERO_TODAY).isNotEmpty() || entrenoIdle) && !summaryOpen && !migrationOpen && !updateOpen) return
            if (anyMatch(MIGRATION).isNotEmpty()) {
                val apply = anyMatch(APPLY)
                if (apply.isNotEmpty()) {
                    tap(apply.first())
                    continue
                }
            }
            if (anyMatch(UPDATE_ROUTINE).isNotEmpty()) {
                val once = anyMatch(ONCE)
                if (once.isNotEmpty()) {
                    tap(once.first())
                    continue
                }
            }
            if (summaryOpen) {
                val close = anyMatch(CLOSE_BTN)
                if (close.isNotEmpty()) {
                    tap(close.first())
                    continue
                }
            }
            // Nunca Back a ciegas: puede salir a la launcher. Esperar a que recomponga.
            sleep(400)
        }
        throw AssertionError("El resumen de fin de sesion no volvio a Home en 30 s")
    }

    private fun sessionTitle(): String {
        val limit = (device.displayHeight * 0.12).toInt()
        val cands = nodes().filter { n ->
            n.text.trim().isNotEmpty() && n.bounds.top < limit && !DIGIT.containsMatchIn(n.text)
        }
        if (cands.isEmpty()) throw AssertionError("No se pudo leer el titulo de la rutina en la sesion")
        return cands.maxBy { it.text.trim().length }.text.trim()
    }

    /** Arranca la MISMA rutina desde la lista (el hero puede cambiar despues de finalizar). */
    private fun startNamedRoutine(title: String) {
        // Home puede quedar scrolleado al fondo (historial): volver arriba antes de buscar.
        repeat(6) { swipeContentUp() }
        val escaped = Regex.escape(title)
        val exact = "^$escaped$"
        val btnPat = "^iniciar\\s+rutina\\s+$escaped$|^start\\s+routine\\s+$escaped$"
        val safeBottom = device.displayHeight - 160
        var started = false
        for (attempt in 0 until 8) {
            runCatching { device.waitForIdle(1_000) }
            val byDesc = anyMatch(btnPat).firstOrNull { it.bounds.bottom <= safeBottom && it.bounds.height() >= 40 }
            if (byDesc != null) {
                device.click(byDesc.bounds.centerX(), byDesc.bounds.centerY())
                sleep(300)
                started = true
                break
            }
            val titleNode = anyMatch(exact).maxByOrNull { it.bounds.centerY() }
            if (titleNode != null) {
                val byText = anyMatch(START_ROUTINE).filter { n ->
                    n.bounds.bottom <= safeBottom &&
                        (n.bounds.centerY() - titleNode.bounds.centerY()) in 40..420
                }.minByOrNull { it.bounds.centerY() }
                if (byText != null) {
                    device.click(byText.bounds.centerX(), byText.bounds.centerY())
                    sleep(300)
                    started = true
                    break
                }
                val clickableBtn = nodes().filter { n ->
                    n.obj.isClickable &&
                        n.bounds.bottom <= safeBottom &&
                        n.bounds.top in (titleNode.bounds.bottom + 20)..(titleNode.bounds.bottom + 240) &&
                        n.bounds.left < device.displayWidth / 2 &&
                        n.bounds.width() > device.displayWidth / 3
                }.minByOrNull { it.bounds.top }
                if (clickableBtn != null) {
                    device.click(clickableBtn.bounds.centerX(), clickableBtn.bounds.centerY())
                    sleep(300)
                    started = true
                    break
                }
            }
            swipeContentDown()
            sleep(300)
        }
        if (!started) {
            throw AssertionError(
                "No se pudo arrancar la rutina '$title'. Visibles: " +
                    nodes().joinToString(" | ") { "${it.text}/${it.desc}@${it.bounds.top}" }
            )
        }
        awaitWorkoutCard(15_000)
    }

    /** Inputs de la card del ancla. Compose aplana: tomar los 2 editables mas cercanos por cy. */
    private fun cardInputs(anchor: Nodo): List<Nodo> {
        val inputs = nodes().filter {
            it.obj.isEditable && it.obj.isEnabled &&
                it.bounds.width() > 0 && it.bounds.height() > 0
        }
        if (inputs.size <= 2) return inputs.sortedBy { it.bounds.left }
        val near = inputs.sortedBy {
            abs(it.bounds.centerY() - anchor.bounds.centerY())
        }.take(2)
        return near.sortedBy { it.bounds.left }
    }

    // ---------- utilidades locales ----------

    private fun scrollToFind(pattern: String, maxSwipes: Int): List<Nodo> {
        repeat(maxSwipes + 1) { idx ->
            val hits = anyMatch(pattern)
            if (hits.isNotEmpty()) return hits
            if (idx < maxSwipes) {
                swipeContentDown()
                sleep(300)
            }
        }
        throw AssertionError(
            "No se encontro el nodo /$pattern/ tras $maxSwipes swipes. Visibles: " +
                nodes().joinToString(" | ") { "${it.text}/${it.desc}@${it.bounds.top}" }
        )
    }

    private fun tapText(
        pattern: String,
        scrollIfNeeded: Boolean,
        timeoutMs: Long = 6_000,
        minYFraction: Float = 0.0f,
    ): Nodo {
        val deadline = System.currentTimeMillis() + timeoutMs
        var swipes = 0
        while (true) {
            val hits = anyMatch(pattern).filter { centerYFraction(it) >= minYFraction }
            if (hits.isNotEmpty()) {
                tap(hits.first())
                return hits.first()
            }
            if (scrollIfNeeded && swipes < 6) {
                swipeContentDown()
                swipes++
                continue
            }
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError("No se encontro el nodo tappable /$pattern/")
            }
            sleep(400)
        }
    }

    private fun enterText(nodo: Nodo, value: String) {
        // Escritura directa por accesibilidad: reemplaza el contenido sin shell("input ...").
        nodo.obj.click()
        nodo.obj.text = value
        if (shell("dumpsys input_method").contains("mInputShown=true")) device.pressBack()
    }

    private fun centerYFraction(n: Nodo): Float = n.bounds.centerY().toFloat() / device.displayHeight

    private fun swipeContentUp() {
        val x = device.displayWidth / 2
        device.swipe(x, (device.displayHeight * 0.28).toInt(), x, (device.displayHeight * 0.78).toInt(), 30)
        sleep(250)
    }

    private fun swipeContentDown() {
        val x = device.displayWidth / 2
        device.swipe(x, (device.displayHeight * 0.78).toInt(), x, (device.displayHeight * 0.25).toInt(), 30)
        sleep(250)
    }
}
