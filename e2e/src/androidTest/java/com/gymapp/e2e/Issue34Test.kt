package com.gymapp.e2e

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.UiObject2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * E2E issue #34: dropset desde la card de serie actual.
 * Port 1:1 de tools/e2e/cases/issue_34.py.
 */
@RunWith(AndroidJUnit4::class)
class Issue34Test : E2EBase() {

    private val dropPill = "^drop$"
    private val dropDialogTitle = "drop\\s+set"
    private val addDropBtn = "agregar\\s+drop|add\\s+drop"
    private val preWorkoutSkip = "omitir|skip"
    private val preStartSheet = "antes\\s+de\\s+arrancar|before\\s+you\\s+start"
    private val skipWarmups = "saltear|skip\\s+warmups?"
    private val workingSetLabel = "^serie\\s+\\d+\\s+de\\s+\\d+"
    private val liveVolumeBar = "volumen|kg|series"
    private val cardHistory = "historial|gr[aá]ficos"
    private val chartMetrics = "gr[aá]fico|1rm|peso\\s+m[aá]x|volumen"
    private val saveBtn = "^guardar$|guardar\\s+rutina|guardar"
    private val closeBtn = "cerrar"
    private val howYouLoaded = "c[oó]mo\\s+cargabas|cargabas\\s+tus\\s+pesos"
    private val updateRoutine = "actualizar\\s+rutina\\?"

    // ---------- helpers (mismos pasos que el caso Python) ----------

    private fun isField(obj: UiObject2): Boolean {
        val cls = runCatching { obj.className }.getOrNull() ?: return false
        return cls.endsWith("EditText")
    }

    private fun isEnabled(nodo: Nodo): Boolean = runCatching { nodo.obj.isEnabled }.getOrDefault(false)

    private fun discardActiveWorkout(): Boolean {
        if (anyMatch("^descartar$").isEmpty()) return false
        tapAny("^descartar$")
        sleep(800)
        return true
    }

    private fun resumeAndDiscardIfNeeded() {
        if (anyMatch("^continuar|^resume").isEmpty()) return
        tapAny("^continuar|^resume")
        sleep(800)
        discardActiveWorkout()
        goHomeFlow()
    }

    private fun goHomeFlow() {
        repeat(8) {
            if (anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
            // El resumen de sesion se cierra con su propio boton, no con Back.
            if (tapIfAny("^listo$|^cerrar$|^volver$|^hecho$|^close$|^done$", 700)) return@repeat
            if (discardActiveWorkout()) return@repeat
            device.pressBack()
            sleep(300)
        }
        waitAny(Sel.HERO_TODAY, 8_000)
    }

    private fun startSession() {
        goHomeFlow()
        resumeAndDiscardIfNeeded()
        tapAny(Sel.HERO_START)
        sleep(600)
        if (anyMatch(preStartSheet).isNotEmpty()) tapAny(preWorkoutSkip)
        // "volumen|kg|series" también aparece en HOME: esperar el control de la card activa.
        waitAny(Sel.COMPLETE_SET, 15_000)
        if (anyMatch(skipWarmups).isNotEmpty()) {
            tapAny(skipWarmups)
            waitAny(Sel.COMPLETE_SET, 12_000)
        }
    }

    private fun workingSetFocused(): Boolean =
        nodes().any { workingSetLabel.toRegex(RegexOption.IGNORE_CASE).containsMatchIn(it.text.trim()) }

    /** Avanza sobre las pills de calentamiento hasta dejar enfocada la primera serie efectiva. */
    private fun ensureWorkingSet() {
        repeat(8) {
            if (workingSetFocused()) return
            val nextRe = Regex(Sel.NEXT_SET, RegexOption.IGNORE_CASE)
            val nexts = anyMatch(Sel.NEXT_SET).filter { nextRe.containsMatchIn(it.desc) }
            if (nexts.isEmpty()) return
            tap(nexts[0])
        }
        assertTrue("No se pudo dejar una serie efectiva enfocada", workingSetFocused())
    }

    private fun ancestorChain(obj: UiObject2): List<Pair<String, Rect>> {
        val chain = mutableListOf<Pair<String, Rect>>()
        var current: UiObject2? = obj
        var guard = 0
        while (current != null && guard++ < 64) {
            val node = current
            val bounds = runCatching { node.visibleBounds }.getOrNull() ?: break
            val cls = runCatching { node.className }.getOrNull().orEmpty()
            chain.add(cls to Rect(bounds))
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

    /** Inputs de la card del ancla: agrupa por ancestro común y cae a bounds si Compose aplana. */
    private fun cardInputs(): List<Nodo> {
        val done = anyMatch(Sel.COMPLETE_SET)
        if (done.isEmpty()) throw AssertionError("No hay card de serie activa")
        val anchor = done[0]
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
            .sortedBy { kotlin.math.abs(it.bounds.centerY() - anchor.bounds.centerY()) }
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

    private fun logParent() {
        val inputs = cardInputs()
        enterText(inputs[0], "40")
        enterText(inputs[1], "10")
        tapAny(Sel.COMPLETE_SET)
        waitAny(Sel.SKIP_REST, 8_000)
        tapAny(Sel.SKIP_REST)
    }

    private fun dialogWeightField(): Nodo {
        val titles = anyMatch(dropDialogTitle)
        if (titles.isEmpty()) throw AssertionError("El diálogo Drop set no se abrió")
        val top = titles[0].bounds.centerY()
        val fields = nodes().filter { nodo ->
            isField(nodo.obj) && isEnabled(nodo) && nodo.bounds.centerY() > top
        }
        if (fields.isEmpty()) throw AssertionError("El diálogo Drop set no tiene campo de peso")
        return fields.minByOrNull { it.bounds.centerY() }!!
    }

    private fun addDrop(newWeight: String, expectedLabel: String, parentWeight: Float) {
        tapAny(dropPill)
        waitAny(dropDialogTitle, 8_000)
        val field = dialogWeightField()
        val raw = runCatching { field.obj.text }.getOrNull().orEmpty().trim().replace(",", ".")
        assertTrue("La recomendación de drop no quedó precargada", raw.isNotEmpty())
        val recommended = raw.toFloat()
        assertTrue(
            "La recomendación $recommended debe ser menor que el padre $parentWeight",
            0.0f < recommended && recommended < parentWeight
        )
        enterText(field, newWeight)
        tapAny(addDropBtn)
        waitAny(expectedLabel, 8_000)
    }

    private fun completeCurrent(reps: String) {
        val inputs = cardInputs()
        assertEquals("El drop nuevo debe tener reps vacías", "", inputs[1].text.trim())
        enterText(inputs[1], reps)
        tapAny(Sel.COMPLETE_SET)
    }

    private fun assertNoRest(waitMs: Long = 1_200) {
        sleep(waitMs)
        assertFalse(
            "Completar un drop no debe abrir descanso",
            anyMatch(Sel.SKIP_REST).isNotEmpty()
        )
    }

    private fun waitHeader(volumes: List<String>, series: String, timeoutMs: Long = 10_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        var last = ""
        while (System.currentTimeMillis() < deadline) {
            val hits = anyMatch(liveVolumeBar)
            last = hits.joinToString(" ") { it.text }
            val volumeOk = volumes.any { v ->
                Regex("\\b" + Regex.escape(v) + "\\b").containsMatchIn(last)
            }
            val seriesOk = Regex("\\b" + Regex.escape(series) + "\\s+series\\b").containsMatchIn(last)
            if (volumeOk && seriesOk) return
            sleep(400)
        }
        throw AssertionError("Header esperado $volumes kg y $series serie(s); visto: [$last]")
    }

    /** Scroll corto: el swipe completo de UiDriver puede saltarse las filas de drops. */
    private fun findBySmallScroll(pattern: String, maxSteps: Int = 10): Boolean {
        repeat(maxSteps) {
            if (anyMatch(pattern).isNotEmpty()) return true
            val x = device.displayWidth / 2
            val y1 = (device.displayHeight * 0.62).toInt()
            val y2 = y1 - (device.displayHeight * 0.18).toInt()
        device.swipe(x, y1, x, y2, 25)
            sleep(300)
        }
        return anyMatch(pattern).isNotEmpty()
    }

    private fun finishAndHome() {
        tapAny(Sel.FINISH_WORKOUT)
        // El dialogo de confirmacion aparece con delay: un chequeo inmediato lo pierde y la
        // sesion queda sin finishedAt (Historial vacio). Se espera el boton, no el reloj.
        if (waitForAny(saveBtn, 6_000) != null) tapAny(saveBtn)
        if (waitForAny(closeBtn, 10_000) != null) tapAny(closeBtn)
        for (step in 0 until 4) {
            if (anyMatch(howYouLoaded).isNotEmpty()) {
                if (tapIfAny("^aplicar$")) continue
            }
            if (anyMatch(updateRoutine).isNotEmpty()) {
                if (tapIfAny("solo\\s+por\\s+esta\\s+vez|just\\s+this\\s+time")) continue
            }
            break
        }
        goHomeFlow()
        // Persistencia real: la sesion tiene que haber quedado finalizada en la DB.
        assertTrue(
            "La sesion no quedo finalizada (Historial vacio): finishedAt nulo",
            dbQueryInt("select count(*) from workouts where finishedAt is not null", 0) >= 1
        )
    }

    @Test
    fun chainedDropsStayOnParentSetWithoutRest() {
        startSession()
        ensureWorkingSet()
        logParent()

        // Volver a la serie padre completada antes de agregar el primer drop.
        if (anyMatch(dropPill).isEmpty()) tapAny("^serie\\s*1$")

        addDrop("30", "drop\\s*1", parentWeight = 40.0f)
        completeCurrent("10")
        assertNoRest()

        addDrop("20", "drop\\s*2", parentWeight = 30.0f)
        completeCurrent("3")
        assertNoRest()

        // 760 kg en modo total; 1520 kg si la carga está en "por mancuerna".
        waitHeader(volumes = listOf("760", "1520"), series = "1")

        finishAndHome()
        tapAny(cardHistory)
        // Estado real: primero la pantalla de Historial compuesta, despues las metricas.
        waitAny("historial", 10_000)
        waitAny(chartMetrics, 10_000)
        // El detalle de series vive detrás de "Expand": la primera tarjeta es la sesión recién hecha.
        tapAny("^expand$|^expandir$")
        assertTrue("El historial debe mostrar el drop", findBySmallScroll("drop"))
    }
}