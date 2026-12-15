package com.gymapp.ui.e2e

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Port JVM del E2E de issues #26 y #29.
 *
 * #26: la card de la serie actual debe entrar completa sin scroll vertical.
 * #29: al enfocar peso/reps el campo queda arriba del teclado, con un scrim suave,
 *      y RIR/Quitar siguen visibles y tapeables.
 */
class Issue2629Test : RobolectricE2eBase() {
    private val cardAltAnchor = "alternativa|alternative"
    private val cardRemove = "^quitar$|^remove$"
    private val scrim = "fondo atenuado|dimmed background"
    private val verticalScrollMinPx = 120
    private val rirChips = "rir\\s*[0-4]|borrar\\s+rir"

    private fun area(n: Nodo) = n.bounds.width() * n.bounds.height()

    private fun ensureActiveWorkout() {
        val hasComplete = anyMatch(Sel.COMPLETE_SET).isNotEmpty()
        val hasSkipRest = anyMatch(Sel.SKIP_REST).isNotEmpty()
        if (hasComplete || hasSkipRest) {
            if (hasSkipRest) tapAny(Sel.SKIP_REST)
            return
        }
        tapAny(Sel.HERO_START)
        // La hoja "Antes de arrancar" aparece con delay: esperar card o hoja, no un chequeo unico.
        awaitWorkoutCard(15_000)
    }

    /** Limites verticales de la card enfocada usando Alternativa y Quitar como anclas. */
    private fun cardRegion(): Pair<Int, Int> {
        val alt = nodes().filter { Regex(cardAltAnchor, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }
        val remove = anyMatch(cardRemove)
        assertTrue(
            "No se encontro el boton Alternativa de la card de la serie actual",
            alt.isNotEmpty()
        )
        assertTrue(
            "No se encontro el boton Quitar de la card de la serie actual",
            remove.isNotEmpty()
        )
        val top = alt.minOf { it.bounds.top } - 8
        val bottom = remove.maxOf { it.bounds.bottom } + 8
        return top to bottom
    }

    private fun assertNoCardVerticalScroll() {
        val (top, bottom) = cardRegion()
        val offenders = nodes().filter { n ->
            n.scrollable &&
                n.bounds.centerY() >= top && n.bounds.centerY() <= bottom &&
                n.bounds.height() >= verticalScrollMinPx
        }
        assertTrue(
            "Issue #26: la card de la serie actual todavia tiene un contenedor scrollable " +
                "alto (>= " + verticalScrollMinPx + "px): " +
                offenders.joinToString(", ") { (it.desc.ifBlank { it.text }) + it.bounds },
            offenders.isEmpty()
        )
    }

    private fun ancestorChain(n: Nodo, byId: Map<Int, Nodo>): List<Nodo> {
        val chain = mutableListOf<Nodo>()
        var cur: Nodo? = n
        var guard = 0
        while (cur != null && guard++ < 64) {
            chain.add(cur)
            cur = cur.parentId?.let { byId[it] }
        }
        return chain
    }

    private fun commonAncestorOf(a: Nodo, b: Nodo, byId: Map<Int, Nodo>): Nodo? {
        val chain = ancestorChain(a, byId)
        var cur: Nodo? = b
        var guard = 0
        while (cur != null && guard++ < 64) {
            if (chain.any { it.id == cur!!.id }) return cur
            cur = cur.parentId?.let { byId[it] }
        }
        return null
    }

    /** Inputs de la card del ancla: agrupa por ancestro comun y cae a bounds si Compose aplana. */
    private fun findCardInputs(anchor: Nodo, minCount: Int = 2): List<Nodo> {
        val inputs = nodes().filter { it.editable && it.enabled && area(it) > 0 }
        if (inputs.size <= minCount) return inputs.sortedBy { it.bounds.left }

        val screenArea = displayWidth * displayHeight
        val byId = nodes().associateBy { it.id }
        val tight = inputs.filter { n ->
            val ca = commonAncestorOf(anchor, n, byId)
            ca != null && area(ca) < 0.75 * screenArea
        }
        if (tight.size >= minCount) return tight.sortedBy { it.bounds.left }

        return inputs
            .sortedBy { abs(it.bounds.centerY() - anchor.bounds.centerY()) }
            .take(minCount)
            .sortedBy { it.bounds.left }
    }

    private fun findComposeView(v: View): View? {
        if (v.javaClass.name.contains("AndroidComposeView")) return v
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                findComposeView(v.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    /**
     * Ejercita el IME real de Compose despachando insets de tipo ime al AndroidComposeView.
     * Devuelve false si no se pudo aplicar (Robolectric sin view/sin efecto).
     */
    private fun applyImeInsets(bottomPx: Int): Boolean {
        val root = compose.activity.window.decorView
        val target = findComposeView(root) ?: root
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, bottomPx))
            .build()
        compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(target, insets)
        }
        waitForIdle()
        // Comprobar que Compose efectivamente ve IME > 0: si el scrim aparece, el insets llego.
        return anyMatch(scrim).isNotEmpty()
    }

    private fun assertFieldAboveIme(field: Nodo, simulatedImePx: Int?) {
        val screenH = displayHeight
        // En Robolectric no hay teclado fisico: el borde del IME solo existe si inyectamos
        // insets de tipo ime. Con insets inyectados, imeTop = screenH - imeBottomPx.
        val imeTop = simulatedImePx?.let { screenH - it }
        if (imeTop != null) {
            assertTrue(
                "Issue #29: el campo enfocado llega hasta y=" + field.bounds.bottom +
                    " y el IME empieza en y=" + imeTop +
                    "; el bringIntoView no lo dejo completo arriba del teclado",
                field.bounds.bottom <= imeTop
            )
            return
        }
        val limit = (screenH * 0.60).toInt()
        assertTrue(
            "Issue #29: no se pudo leer el borde del IME en este dispositivo " +
                "(falta un IME real en Robolectric); el campo termina en y=" +
                field.bounds.bottom + " y el limite conservador es y=" + limit,
            field.bounds.bottom <= limit
        )
    }

    @Test
    fun flowIssue2629() {
        ensureActiveWorkout()
        assertNoCardVerticalScroll()

        val complete = anyMatch(Sel.COMPLETE_SET)
        assertTrue("Falta el boton Completar serie en la card activa", complete.isNotEmpty())
        val inputs = findCardInputs(complete[0])
        assertTrue(
            "Issue #29: se esperaban los campos de peso y reps en la card, hay " + inputs.size,
            inputs.size >= 2
        )

        // Enfocar peso sin cerrar el teclado (enter_text lo ocultaria).
        tap(inputs[0])
        sleep(900)

        // Simula el IME real: en Robolectric el teclado no se abre solo al enfocar.
        val imeHeightPx = 600
        val scrimShown = applyImeInsets(imeHeightPx)
        val simulatedImePx = if (scrimShown) imeHeightPx else null

        val editing = nodes().filter { it.editable && it.focused }
        assertTrue(
            "Issue #29: el campo de peso no tomo foco o no quedo visible con el teclado",
            editing.isNotEmpty()
        )
        val field = editing[0]
        assertFieldAboveIme(field, simulatedImePx)

        assertTrue(
            "Issue #29: no aparece el scrim suave mientras el teclado esta abierto",
            anyMatch(scrim).isNotEmpty()
        )

        val remove = anyMatch(cardRemove)
        val rir = anyMatch(rirChips)
        val failure = anyMatch(Sel.FAILURE_TOGGLE)
        assertTrue(
            "Issue #26/#29: el boton Quitar no quedo visible en la card compacta",
            remove.isNotEmpty()
        )
        // Con "Detectar fallo automatico (RIR 0)" prendido, la app oculta los chips de RIR.
        val rirOrFailure = if (rir.isNotEmpty()) rir else failure
        assertTrue(
            "Issue #26/#29: ni los chips de RIR ni la pill Fallo quedaron visibles en la card compacta",
            rir.isNotEmpty() || failure.isNotEmpty()
        )

        val visibleLimit = simulatedImePx?.let { displayHeight - it } ?: (displayHeight * 0.60).toInt()
        for (node in listOf(remove[0], rirOrFailure[0])) {
            val target = clickableTargetOf(node)
            assertTrue(
                "Nodo no tapeable: " + (if (node.text.isNotBlank()) node.text else node.desc),
                target != null && target.clickable
            )
            assertTrue(
                "Issue #26: nodo fuera del area visible sobre el teclado: " +
                    (if (node.text.isNotBlank()) node.text else node.desc) + " " + node.bounds,
                node.bounds.top >= 0 && node.bounds.bottom <= visibleLimit
            )
        }

        pressBack()
    }
}
