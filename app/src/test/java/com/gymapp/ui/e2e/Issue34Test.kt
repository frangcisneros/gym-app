package com.gymapp.ui.e2e

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Port JVM/Robolectric del E2E de issue #34: dropset desde la card de serie actual.
 * Campos de la card y dialogo via semantics Compose; persistencias verificadas en Room con SQL.
 */
@Config(qualifiers = "h891dp-xhdpi")
class Issue34Test : RobolectricE2eBase() {

    private val dropPill = "^drop$"
    private val dropDialogTitle = "drop\\s+set"
    private val addDropBtn = "agregar\\s+drop|add\\s+drop"
    private val skipWarmups = "saltear|skip\\s+warmups?"
    private val workingSetLabel = "^serie\\s+\\d+\\s+de\\s+\\d+"
    private val liveVolumeBar = "volumen|kg|series"
    private val cardHistory = "historial|gr[aá]ficos"
    private val chartMetrics = "gr[aá]fico|1rm|peso\\s+m[aá]x|volumen"
    private val saveBtn = "^guardar$|guardar\\s+rutina|guardar"
    private val closeBtn = "cerrar"
    private val howYouLoaded = "c[oó]mo\\s+cargabas|cargabas\\s+tus\\s+pesos"
    private val updateRoutine = "actualizar\\s+rutina\\?"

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
        goHome()
    }

    private fun goHomeFlow() {
        discardActiveWorkout()
        goHome()
    }

    private fun startSession() {
        goHomeFlow()
        resumeAndDiscardIfNeeded()
        tapAny(Sel.HERO_START)
        awaitWorkoutCard(15_000)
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

    /** Inputs de la card del ancla: los campos editables habilitados, ordenados por x. */
    private fun cardInputs(): List<Nodo> {
        val done = anyMatch(Sel.COMPLETE_SET)
        if (done.isEmpty()) throw AssertionError("No hay card de serie activa")
        val anchor = done[0]
        val inputs = nodes().filter {
            it.editable && it.enabled && it.bounds.width() > 0 && it.bounds.height() > 0
        }
        if (inputs.size <= 2) return inputs.sortedBy { it.bounds.left }
        return inputs
            .sortedBy { kotlin.math.abs(it.bounds.centerY() - anchor.bounds.centerY()) }
            .take(2)
            .sortedBy { it.bounds.left }
    }

    private fun logParent() {
        val inputs = cardInputs()
        enterText(inputs[0], "40")
        enterText(inputs[1], "10")
        tapAny(Sel.COMPLETE_SET)
        waitAny(Sel.SKIP_REST, 8_000)
        tapAny(Sel.SKIP_REST)
    }

    private fun rawAll(): List<SemanticsNode> =
        compose.onAllNodes(SemanticsMatcher("all") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)

    private fun rawNodeText(n: SemanticsNode): String =
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
            ?: n.config.getOrNull(SemanticsProperties.EditableText)?.text
            ?: ""

    private fun rawNodeDesc(n: SemanticsNode): String =
        n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ") ?: ""

    private fun dialogWeightField(): SemanticsNode {
        val raw = rawAll()
        val titleRe = patternFor(dropDialogTitle)
        val title = raw.firstOrNull { titleRe.matches(rawNodeText(it)) || titleRe.matches(rawNodeDesc(it)) }
            ?: throw AssertionError("El diálogo Drop set no se abrió")
        val titleY = title.boundsInRoot.center.y
        val fields = raw.filter { n ->
            val config = n.config
            val editable = config.contains(SemanticsActions.SetText) ||
                !config.getOrNull(SemanticsProperties.EditableText)?.text.isNullOrEmpty()
            val enabled = !config.contains(SemanticsProperties.Disabled)
            editable && enabled && n.boundsInRoot.center.y > titleY
        }
        if (fields.isEmpty()) throw AssertionError("El diálogo Drop set no tiene campo de peso")
        return fields.minByOrNull { it.boundsInRoot.center.y }!!
    }

    private fun setTextRaw(n: SemanticsNode, value: String) {
        val set = n.config.getOrNull(SemanticsActions.SetText)
        compose.runOnUiThread {
            set?.action?.invoke(AnnotatedString(value))
        }
        waitForIdle()
    }

    private fun addDrop(newWeight: String, expectedLabel: String, parentWeight: Float) {
        tapAny(dropPill)
        waitAny(dropDialogTitle, 8_000)
        val field = dialogWeightField()
        val raw = (field.config.getOrNull(SemanticsProperties.EditableText)?.text ?: "").trim().replace(",", ".")
        assertTrue("La recomendación de drop no quedó precargada: '${raw}'", raw.isNotEmpty())
        val recommended = raw.toFloatOrNull()
            ?: throw AssertionError("Recomendación de drop no numerica: '${raw}'")
        assertTrue(
            "La recomendación $recommended debe ser menor que el padre $parentWeight",
            0.0f < recommended && recommended < parentWeight
        )
        setTextRaw(field, newWeight)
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

    /** Scroll corto: el swipe completo puede saltarse las filas de drops. */
    private fun findBySmallScroll(pattern: String, maxSteps: Int = 10): Boolean {
        waitForAny(pattern, 2_000)
        repeat(maxSteps) {
            if (anyMatch(pattern).isNotEmpty()) return true
            val x = displayWidth / 2
            val y1 = (displayHeight * 0.62).toInt()
            val y2 = y1 - (displayHeight * 0.18).toInt()
            swipePx(x, y1, x, y2, 25)
            sleep(300)
        }
        return anyMatch(pattern).isNotEmpty()
    }

    private fun finishAndHome() {
        tapAny(Sel.FINISH_WORKOUT)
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
        // El detalle de series vive detras de "Expand": la primera tarjeta es la sesion recien hecha.
        tapAny("^expand$|^expandir$")
        assertTrue("El historial debe mostrar el drop", findBySmallScroll("drop"))
    }
}
