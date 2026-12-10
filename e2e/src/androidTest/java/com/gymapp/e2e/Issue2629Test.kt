package com.gymapp.e2e

import androidx.test.uiautomator.UiObject2
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * UiObject2 no expone isEditable: mismo criterio que el dump XML del harness
 * (attr editable o clase EditText).
 */
internal val UiObject2.isEditable: Boolean
    get() = className.contains("EditText", ignoreCase = true)

/**
 * E2E de issues #26 y #29 (port 1:1 de tools/e2e/cases/issue_26_29.py).
 *
 * #26: la card de la serie actual debe entrar completa sin scroll vertical.
 * #29: al enfocar peso/reps el campo queda arriba del teclado, con un scrim suave,
 *      y RIR/Quitar siguen visibles y tapeables.
 */
class Issue2629Test : E2EBase() {
    private val cardAltAnchor = "alternativa|alternative"
    private val cardRemove = "^quitar$|^remove$"
    private val scrim = "fondo atenuado|dimmed background"
    private val preWorkoutSkip = "omitir|skip"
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
            n.obj.isScrollable &&
                n.bounds.centerY() >= top && n.bounds.centerY() <= bottom &&
                n.bounds.height() >= verticalScrollMinPx
        }
        assertTrue(
            "Issue #26: la card de la serie actual todavia tiene un contenedor scrollable " +
                "alto (>= $verticalScrollMinPx" + "px): " +
                offenders.joinToString(", ") { it.obj.className + it.bounds },
            offenders.isEmpty()
        )
    }

    private fun commonAncestorOf(a: UiObject2, b: UiObject2): UiObject2? {
        val chain = mutableListOf<UiObject2>()
        var cur: UiObject2? = a
        while (cur != null) {
            chain.add(cur)
            cur = cur.parent
        }
        cur = b
        while (cur != null) {
            if (chain.any { it === cur }) return cur
            cur = cur.parent
        }
        return null
    }

    /** Inputs de la card del ancla: agrupa por ancestro comun y cae a bounds si Compose aplana. */
    private fun findCardInputs(anchor: Nodo, minCount: Int = 2): List<Nodo> {
        val inputs = nodes().filter { it.obj.isEditable && it.obj.isEnabled && area(it) > 0 }
        if (inputs.size <= minCount) return inputs.sortedBy { it.bounds.left }

        val screenArea = device.displayWidth * device.displayHeight
        val tight = inputs.filter { n ->
            val ca = commonAncestorOf(anchor.obj, n.obj)
            ca != null && area(Nodo(ca, "", "", ca.visibleBounds)) < 0.75 * screenArea
        }
        if (tight.size >= minCount) return tight.sortedBy { it.bounds.left }

        return inputs
            .sortedBy { abs(it.bounds.centerY() - anchor.bounds.centerY()) }
            .take(minCount)
            .sortedBy { it.bounds.left }
    }

    /** Borde superior del IME en px, o null si el dispositivo no lo publica. */
    private fun imeTopPx(): Int? {
        val screenH = device.displayHeight
        val rectRx = Regex("mImeSourceFrame=Rect\\(\\s*(-?\\d+),\\s*(-?\\d+)\\s*-\\s*(-?\\d+),\\s*(-?\\d+)\\s*\\)")
        for (cmd in listOf("dumpsys window displays", "dumpsys window")) {
            val m = rectRx.find(shell(cmd))
            if (m != null) {
                val top = m.groupValues[2].toInt()
                val bottom = m.groupValues[4].toInt()
                if (top > 0 && top < bottom && bottom <= screenH + 1) return top
            }
        }
        val frameRx = Regex("frame=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]")
        for (line in shell("dumpsys window").lines()) {
            if (!line.lowercase().contains("ime")) continue
            val m = frameRx.find(line) ?: continue
            val top = m.groupValues[2].toInt()
            val bottom = m.groupValues[4].toInt()
            if (top > 0 && top < bottom && bottom <= screenH + 1) return top
        }
        return null
    }

    private fun assertFieldAboveIme(field: Nodo) {
        val screenH = device.displayHeight
        val imeTop = imeTopPx()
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
                "(falta helper que exponga mImeSourceFrame); el campo termina en y=" +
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

        val editing = nodes().filter { it.obj.isEditable && it.obj.isFocused }
        assertTrue(
            "Issue #29: el campo de peso no tomo foco o no quedo visible con el teclado",
            editing.isNotEmpty()
        )
        val field = editing[0]
        assertFieldAboveIme(field)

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

        val visibleLimit = imeTopPx() ?: (device.displayHeight * 0.60).toInt()
        for (node in listOf(remove[0], rirOrFailure[0])) {
            var target: UiObject2? = node.obj
            while (target != null && !target.isClickable) target = target.parent
            assertTrue(
                "Nodo no tapeable: " + (if (node.text.isNotBlank()) node.text else node.desc),
                target != null
            )
            assertTrue(
                "Issue #26: nodo fuera del area visible sobre el teclado: " +
                    (if (node.text.isNotBlank()) node.text else node.desc) + " " + node.bounds,
                node.bounds.top >= 0 && node.bounds.bottom <= visibleLimit
            )
        }

        device.pressBack()
    }
}
