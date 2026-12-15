package com.gymapp.ui.e2e

import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Port JVM (Robolectric + Compose + Room in-memory) de e2e Issue285bTest / issue_28_5b.py.
 * Mismo flujo y aserciones; el estado persistido se verifica recreando el ViewModel sobre la
 * misma DB y la preferencia se siembra directo en Room (como el hook del E2E).
 */
@Config(sdk = [35], qualifiers = "h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Issue285bTest : RobolectricE2eBase() {

    companion object {
        private const val LOG_WARMUP_TITLE = """anotar\s+calentamientos|log\s+warm-?up"""
        private const val WARMUP_UI =
            """marcar\s+calentamiento|quitar\s+calentamiento|calent\.|pending\s+warmups|calentamientos\s+pendientes|saltear\s+calentamientos"""
        private const val PRE_WORKOUT = """antes\s+de\s+arrancar|before\s+you\s+start"""
        private const val PRE_WORKOUT_SKIP = """^omitir$|^skip$"""
        private const val ADD_CARD = """agregar\s+ejercicio|add\s+exercise"""
        private const val PICKER_SEARCH = """buscar|search"""
        private const val NEXT_SET = """serie\s+siguiente|next\s+set"""
        private const val NEW_EXERCISE = """press de banca|bench press"""
        private const val DETAIL_CLOSE = """^cerrar$|^close$"""
        private const val START_EMPTY = """iniciar\s+entreno\s+libre|start\s+empty\s+workout"""
        private const val ANT_PREV = """ant\.\s*\d"""
    }

    @Test
    fun flowIssue285b() {
        discardActiveWorkout()
        waitMainPanel()

        val original = dbQueryInt("select logWarmupSets from user_preferences", 1) != 0

        var failure: Throwable? = null
        try {
            seedPreferenceBool("logWarmupSets", false)
            startRoutine()
            assertNoWarmupUi()

            discardActiveWorkout()
            seedPreferenceBool("logWarmupSets", true)
            startRoutine()
            assertWarmupUi()

            // Ejercicio agregado a mitad de sesion: sus series nacen en 0/0, sin precarga.
            val added = addExercise(NEW_EXERCISE)
            val reveal = revealByContainerScroll(added)
            if (reveal) {
                focusExercise(added)
                assertInputsEmpty()
            } else {
                val nuevas = dbQueryInt(
                    "select count(*) from workout_sets s join exercises e on e.id = s.exerciseId " +
                        "where e.nameEs = '$added' and s.weightKg = 0.0 and s.reps = 0",
                    0
                )
                println("[LIMIT] carrusel no revela '$added'; series 0/0 en DB = $nuevas")
                if (nuevas < 1) {
                    throw AssertionError(
                        "El ejercicio agregado no tiene series 0/0 en DB (posible precarga). Visibles: " +
                            allTexts().joinToString("; ")
                    )
                }
            }

            // Completar la serie y avanzar/saltar descanso.
            var inputs = cardInputs()
            enterText(inputs[0], "60")
            inputs = cardInputs()
            enterText(inputs[1], "8")
            cardInputs()
            val completes = anyMatch(Sel.COMPLETE_SET)
            if (completes.isEmpty()) throw AssertionError("No hay boton de completar serie")
            tapSafe(completes.first())

            if (waitForAny(Sel.SKIP_REST, 5_000) != null) {
                tapIfAnySafe(Sel.SKIP_REST, 3_000)
            }

            requireAny(Sel.COMPLETE_SET, 8_000, "completar serie")
            inputs = cardInputs()
            if (inputs.any { it.text.trim().isNotEmpty() }) {
                val nexts = nodes().filter { n ->
                    Regex(NEXT_SET, RegexOption.IGNORE_CASE).containsMatchIn(n.desc)
                }
                if (nexts.isEmpty()) throw AssertionError("No se pudo avanzar a la serie siguiente")
                tapSafe(nexts.first())
                sleep(400)
            }

            assertInputsEmpty()
            if (anyMatch(ANT_PREV).isEmpty()) {
                throw AssertionError("La guia del set anterior debe ser texto secundario explicito ('ant. ...')")
            }
        } catch (t: Throwable) {
            failure = t
            throw t
        } finally {
            try {
                discardActiveWorkout()
                waitMainPanel()
                seedPreferenceBool("logWarmupSets", original)
            } catch (cleanup: Throwable) {
                if (failure == null) throw cleanup
            }
        }
    }

    // ---------- helpers portados ----------

    private fun closeOverlay(): Boolean {
        val hits = anyMatch(DETAIL_CLOSE)
        if (hits.isEmpty()) return false
        tapSafe(hits.first())
        sleep(400)
        return true
    }

    private fun waitMainPanel(timeoutMs: Long = 12_000) {
        if (anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
        if (closeOverlay() && anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
        if (anyMatch(START_EMPTY).isNotEmpty()) {
            pressBack()
            sleep(500)
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            if (anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError("No se pudo volver al panel principal")
            }
            if (!closeOverlay()) {
                swipeContentUp(); sleep(300)
            }
        }
    }

    private fun discardActiveWorkout() {
        if (closeOverlay()) sleep(300)
        val inSession = anyMatch(Sel.COMPLETE_SET).isNotEmpty() ||
            anyMatch(Sel.SKIP_REST).isNotEmpty() ||
            anyMatch(Sel.DISCARD).isNotEmpty()
        if (!inSession) return
        if (anyMatch(Sel.SKIP_REST).isNotEmpty()) {
            tapIfAnySafe(Sel.SKIP_REST, 3_000)
            sleep(300)
        }
        val discard = anyMatch(Sel.DISCARD)
        if (discard.isEmpty()) throw AssertionError("La sesion activa no muestra el boton Descartar")
        tapSafe(discard.first())
        waitMainPanel()
    }

    private fun startRoutine() {
        waitMainPanel()
        tapAnySafe(Sel.HERO_START)
        if (waitForAny(PRE_WORKOUT, 4_000) != null) {
            tapIfAnySafe(PRE_WORKOUT_SKIP, 3_000)
        }
        waitAny(Sel.COMPLETE_SET, 12_000)
    }

    private fun assertNoWarmupUi() {
        val hits = anyMatch(WARMUP_UI)
        if (hits.isNotEmpty()) {
            throw AssertionError(
                "Con logWarmupSets apagado no debe haber controles/textos de calentamiento: " +
                    hits.joinToString(", ") { it.text.ifBlank { it.desc } }
            )
        }
    }

    private fun assertWarmupUi() {
        if (anyMatch(WARMUP_UI).isEmpty() && anyMatch(Sel.WARMUP_ON).isEmpty()) {
            throw AssertionError("Con logWarmupSets prendido deben volver los controles de calentamiento")
        }
    }

    /** Inputs de la card del ancla. Compose aplana: tomar los 2 editables mas cercanos por cy. */
    private fun cardInputs(): List<Nodo> {
        val completes = anyMatch(Sel.COMPLETE_SET)
        if (completes.isEmpty()) throw AssertionError("No se encontro la card de la serie activa")
        val anchor = completes.first()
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

    private fun isOnScreen(n: Nodo): Boolean =
        n.bounds.width() > 0 && n.bounds.height() > 0 &&
            n.bounds.right > 0 && n.bounds.left < displayWidth &&
            n.bounds.bottom > 0 && n.bounds.top < displayHeight

    private fun carouselBounds(): Rect? =
        nodes().filter {
            it.scrollable &&
                it.bounds.width() > displayWidth * 0.5 &&
                it.bounds.height() in 1..(displayHeight * 0.35).toInt() &&
                it.bounds.centerY() > displayHeight * 0.6
        }.maxByOrNull { it.bounds.width() * it.bounds.height() }?.bounds

    private fun swipeCarouselLeft() {
        val box = carouselBounds()
            ?: Rect(0, (displayHeight * 0.82).toInt(), displayWidth, (displayHeight * 0.96).toInt())
        val y = box.centerY()
        val x1 = box.right - (box.width() / 10)
        val x2 = box.left + (box.width() / 10)
        swipePx(x1, y, x2, y, 25)
        sleep(400)
    }

    private fun swipeCarouselRight() {
        val y = (displayHeight * 0.90).toInt()
        val x1 = (displayWidth * 0.15).toInt()
        val x2 = (displayWidth * 0.85).toInt()
        swipePx(x1, y, x2, y, 25)
        sleep(400)
    }

    private fun addExercise(pattern: String): String {
        val addRe = Regex(ADD_CARD, RegexOption.IGNORE_CASE)
        fun addNode(): Nodo? = nodes().firstOrNull {
            isOnScreen(it) && (addRe.containsMatchIn(it.text) || addRe.containsMatchIn(it.desc))
        }
        var target = addNode()
        var swipe = 0
        while (target == null && swipe < 8) {
            swipeCarouselLeft()
            target = addNode()
            swipe++
        }
        if (target == null) {
            throw AssertionError("No se encontro la card 'Agregar ejercicio' en el carrusel. Visibles: " + allTexts().joinToString("; "))
        }
        val tAdd = System.currentTimeMillis()
        tapSafe(target)
        if (waitForAny(PICKER_SEARCH, 2_000) == null) {
            repeat(6) {
                if (anyMatch(ADD_CARD).isEmpty()) {
                    swipeContentUp(); sleep(250)
                }
            }
            if (anyMatch(ADD_CARD).isNotEmpty()) tapAnySafe(ADD_CARD, 5_000)
        }
        waitAny(PICKER_SEARCH, 8_000)
        val editables = nodes().filter { it.editable }
        if (editables.isEmpty()) throw AssertionError("El selector de ejercicios no tiene campo de busqueda")
        val hint = anyMatch(PICKER_SEARCH).firstOrNull()
        val searchField = if (hint != null) {
            editables.minByOrNull { abs(it.bounds.centerY() - hint.bounds.centerY()) } ?: editables.first()
        } else editables.first()
        enterText(searchField, pattern.split("|")[0])
        waitAny(pattern, 8_000)
        val options = anyMatch(pattern).filter { !it.editable }
        if (options.isEmpty()) throw AssertionError("No aparecio el ejercicio $pattern en el selector")
        val csvAntes = dbQueryString("select exerciseOrderCsv from workouts where finishedAt is null")
        println("[CSV] antes='$csvAntes'")
        val chosen = options.maxBy { it.bounds.centerY() }.text.ifBlank { options.maxBy { it.bounds.centerY() }.desc }
        tapSafe(options.maxBy { it.bounds.centerY() })
        if (anyMatch(PICKER_SEARCH).isNotEmpty()) {
            tapIfAnySafe("^agregar$|^add$|^listo$|^done$|^confirmar$", 3_000)
            val closed = System.currentTimeMillis() + 8_000
            while (System.currentTimeMillis() < closed && anyMatch(PICKER_SEARCH).isNotEmpty()) sleep(200)
        }
        waitAny(Sel.COMPLETE_SET, 12_000)
        println("[TIMING] 285b add=" + (System.currentTimeMillis() - tAdd) + "ms chosed=" + chosen)
        val inserted = dbQueryInt(
            "select count(*) from workout_sets s join exercises e on e.id = s.exerciseId where e.nameEs = '$chosen'",
            0
        )
        println("[CHECK] sets insertadas para '$chosen' = $inserted")
        println("[CSV] despues='" + dbQueryString("select exerciseOrderCsv from workouts where finishedAt is null") + "'")
        return chosen
    }

    private fun revealByContainerScroll(name: String): Boolean {
        fun visible(): Boolean = anyMatch(name).any { isOnScreen(it) }
        if (visible()) return true
        repeat(4) {
            if (visible()) return true
            swipeCarouselLeft()
            if (visible()) return true
        }
        return visible()
    }

    private fun focusExercise(pattern: String) {
        if (anyMatch(pattern).none { centerYFraction(it) in 0.75f..1.0f }) {
            var swipe = 0
            while (swipe < 8) {
                if (swipe % 2 == 0) swipeCarouselLeft() else swipeCarouselRight()
                val visible = anyMatch(pattern).filter {
                    isOnScreen(it) &&
                        centerYFraction(it) in 0.60f..1.0f
                }
                if (visible.isNotEmpty()) break
                swipe++
            }
        }
        for (attempt in 0 until 6) {
            if (anyMatch(DETAIL_CLOSE).isNotEmpty()) {
                closeOverlay()
                continue
            }
            if (anyMatch(Sel.COMPLETE_SET).isNotEmpty() &&
                anyMatch(pattern).any { centerYFraction(it) in 0.0f..0.45f }
            ) {
                return
            }
            val hits = anyMatch(pattern).filter {
                isOnScreen(it) && centerYFraction(it) >= 0.55f
            }
            if (hits.isNotEmpty()) {
                tapSafe(hits.maxBy { it.bounds.centerY() })
                sleep(500)
                return
            }
            if (attempt % 2 == 0) swipeCarouselRight() else swipeCarouselLeft()
        }
        val scrollables = runCatching {
            nodes().filter { it.scrollable }.map { it.bounds.toString() }
        }.getOrDefault(emptyList())
        throw AssertionError(
            "No se encontro ni enfoco el ejercicio $pattern tras agregarlo. " +
                "scrollables=$scrollables | visibles=" + allTexts().joinToString("; ")
        )
    }

    private fun assertInputsEmpty() {
        val inputs = cardInputs()
        if (inputs.size < 2) {
            throw AssertionError("Se esperaban 2 inputs (peso/reps), hay ${inputs.size}")
        }
        val leftovers = inputs.map { it.text.trim() }.filter { it.isNotEmpty() }
        if (leftovers.isNotEmpty()) {
            throw AssertionError("Los inputs deben estar vacios, quedaron: $leftovers")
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
