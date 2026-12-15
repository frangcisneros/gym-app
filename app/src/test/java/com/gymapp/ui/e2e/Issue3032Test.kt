package com.gymapp.ui.e2e

import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Port JVM (Robolectric + Compose + Room in-memory) de e2e Issue3032Test / issue_30_32.py.
 * Mismo flujo y aserciones; reemplaza UiAutomator/shell por la API de RobolectricE2eBase.
 */
@Config(sdk = [35], qualifiers = "h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Issue3032Test : RobolectricE2eBase() {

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
        ensureSession()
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
        tapSafe(ready.first())
        if (waitForAny(Sel.SKIP_REST, 5_000) != null) {
            tapIfAnySafe(Sel.SKIP_REST, 3_000)
        }

        // 3) El banner de la siguiente serie debe anclarse a lo hecho, no al target guardado.
        waitAny(Sel.COMPLETE_SET, 10_000)
        var prevBanner: String? = null
        var stable = 0
        val bannerDeadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < bannerDeadline && stable < 2) {
            waitForIdle()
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

    // ---------- helpers portados ----------

    private fun ensureSession() {
        if (anyMatch(Sel.COMPLETE_SET).isEmpty()) {
            val tapped = runCatching {
                tapText(START_ROUTINE, scrollIfNeeded = true, timeoutMs = 5_000, minYFraction = 0.35f)
            }.isSuccess
            if (!tapped) tapAnySafe(Sel.HERO_START)
            if (waitForAny(Sel.PRE_START_SHEET, 2_000) != null) {
                waitForAny(Sel.PRE_START_SKIP, 3_000)?.let { tapSafe(it) }
            }
            awaitWorkoutCard(15_000)
        }
        repeat(6) {
            val labels = anyMatch(Sel.SET_LABEL)
            if (labels.isNotEmpty() && labels.first().text.trim().lowercase().startsWith("serie")) return
            val nexts = nodes().filter { n ->
                Regex(NEXT_SET, RegexOption.IGNORE_CASE).containsMatchIn(n.desc)
            }
            if (nexts.isEmpty()) return
            tapSafe(nexts.first())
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
        tapSafe(completes.first())
        if (waitForAny(Sel.SKIP_REST, 5_000) != null) {
            tapIfAnySafe(Sel.SKIP_REST, 3_000)
        }
    }

    private fun finishAndHome() {
        tapAnySafe(FINISH)
        if (anyMatch(SAVE_BTN).isNotEmpty()) tapIfAnySafe(SAVE_BTN, 3_000)
        waitAny(Sel.SESSION_SUMMARY, 10_000)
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
                    tapSafe(apply.first())
                    continue
                }
            }
            if (anyMatch(UPDATE_ROUTINE).isNotEmpty()) {
                val once = anyMatch(ONCE)
                if (once.isNotEmpty()) {
                    tapSafe(once.first())
                    continue
                }
            }
            if (summaryOpen) {
                val close = anyMatch(CLOSE_BTN)
                if (close.isNotEmpty()) {
                    tapSafe(close.first())
                    continue
                }
            }
            sleep(400)
        }
        throw AssertionError("El resumen de fin de sesion no volvio a Home en 30 s. Visibles: " + allTexts().joinToString("; "))
    }

    private fun sessionTitle(): String {
        val limit = (displayHeight * 0.12).toInt()
        val cands = nodes().filter { n ->
            n.text.trim().isNotEmpty() &&
                n.bounds.width() > 0 && n.bounds.height() > 0 &&
                n.bounds.top < limit && !DIGIT.containsMatchIn(n.text)
        }
        if (cands.isEmpty()) throw AssertionError("No se pudo leer el titulo de la rutina en la sesion")
        return cands.maxBy { it.text.trim().length }.text.trim()
    }

    /** Arranca la MISMA rutina desde la lista (el hero puede cambiar despues de finalizar). */
    private fun startNamedRoutine(title: String) {
        repeat(6) { swipeContentUp(); sleep(250) }
        val escaped = Regex.escape(title)
        val dollar = "\$"
        val exact = "^$escaped$dollar"
        val btnPat = "^iniciar\\s+rutina\\s+$escaped$dollar|^start\\s+routine\\s+$escaped$dollar"
        val safeBottom = displayHeight - 160
        var started = false
        for (attempt in 0 until 8) {
            waitForIdle()
            val byDesc = anyMatch(btnPat).firstOrNull { it.bounds.bottom <= safeBottom && it.bounds.height() >= 40 }
            if (byDesc != null) {
                tapSafe(byDesc)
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
                    tapSafe(byText)
                    sleep(300)
                    started = true
                    break
                }
                val clickableBtn = nodes().filter { n ->
                    n.clickable &&
                        n.bounds.bottom <= safeBottom &&
                        n.bounds.top in (titleNode.bounds.bottom + 20)..(titleNode.bounds.bottom + 240) &&
                        n.bounds.left < displayWidth / 2 &&
                        n.bounds.width() > displayWidth / 3
                }.minByOrNull { it.bounds.top }
                if (clickableBtn != null) {
                    tapSafe(clickableBtn)
                    sleep(300)
                    started = true
                    break
                }
            }
            swipeContentDown(); sleep(300)
        }
        if (!started) {
            throw AssertionError(
                "No se pudo arrancar la rutina '$title'. Visibles: " +
                    nodes().joinToString(" | ") { "${it.text}/${it.desc}@${it.bounds.top}" }
            )
        }
        if (waitForAny(Sel.PRE_START_SHEET, 2_000) != null) {
            waitForAny(Sel.PRE_START_SKIP, 3_000)?.let { tapSafe(it) }
        }
        awaitWorkoutCard(15_000)
    }

    /** Inputs de la card del ancla. Compose aplana: tomar los 2 editables mas cercanos por cy. */
    private fun cardInputs(anchor: Nodo): List<Nodo> {
        val inputs = nodes().filter {
            it.editable && it.enabled &&
                it.bounds.width() > 0 && it.bounds.height() > 0
        }
        if (inputs.size <= 2) return inputs.sortedBy { it.bounds.left }
        val near = inputs.sortedBy {
            abs(it.bounds.centerY() - anchor.bounds.centerY())
        }.take(2)
        return near.sortedBy { it.bounds.left }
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
                tapSafe(hits.first())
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

    private fun centerYFraction(n: Nodo): Float = n.bounds.centerY().toFloat() / displayHeight

    private fun collectSem(node: SemanticsNode, out: MutableList<SemanticsNode>) {
        out.add(node)
        node.children.forEach { collectSem(it, out) }
    }

    private fun semRect(node: SemanticsNode): Rect {
        if (node.parent == null) return Rect(0, 0, displayWidth, displayHeight)
        val b = node.boundsInRoot
        return Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
    }

    /** Click via accion semantica OnClick del root que realmente contiene el nodo (evita cruzar Dialog). */
    private fun tapSafe(nodo: Nodo) {
        val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        for (root in roots) {
            val list = mutableListOf<SemanticsNode>()
            collectSem(root, list)
            val match = list.firstOrNull { sem ->
                val texts = sem.config.getOrNull(SemanticsProperties.Text)
                    ?.joinToString(" ") { it.text } ?: ""
                val editable = sem.config.getOrNull(SemanticsProperties.EditableText)?.text ?: ""
                val text = texts.ifBlank { editable }
                val desc = sem.config.getOrNull(SemanticsProperties.ContentDescription)
                    ?.joinToString(" ") ?: ""
                semRect(sem) == nodo.bounds &&
                    ((nodo.text.isNotBlank() && text == nodo.text) ||
                        (nodo.desc.isNotBlank() && desc == nodo.desc))
            } ?: continue
            var cur: SemanticsNode? = match
            while (cur != null) {
                val action = cur.config.getOrNull(SemanticsActions.OnClick)
                if (action != null) {
                    compose.runOnUiThread { action.action?.invoke() }
                    waitForIdle()
                    return
                }
                cur = cur.parent
            }
            val cx = nodo.bounds.centerX().toFloat()
            val cy = nodo.bounds.centerY().toFloat()
            val hit = list.filter {
                it.config.contains(SemanticsActions.OnClick) && it.boundsInRoot.contains(Offset(cx, cy))
            }.minByOrNull { it.boundsInRoot.width * it.boundsInRoot.height }
            val action = hit?.config?.getOrNull(SemanticsActions.OnClick)
            if (action != null) {
                compose.runOnUiThread { action.action?.invoke() }
                waitForIdle()
                return
            }
        }
        tap(nodo)
    }

    private fun tapAnySafe(re: String, timeoutMs: Long = 8_000): Nodo {
        val nodo = requireAny(re, timeoutMs)
        tapSafe(nodo)
        return nodo
    }

    private fun tapIfAnySafe(re: String, timeoutMs: Long = 0): Boolean {
        val nodo = waitForAny(re, timeoutMs) ?: return false
        tapSafe(nodo)
        return true
    }
}
