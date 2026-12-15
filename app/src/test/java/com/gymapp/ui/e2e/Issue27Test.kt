package com.gymapp.ui.e2e

import android.graphics.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Port JVM/Robolectric del E2E de issue #27: reordenar ejercicios del carrusel con
 * long-press drag (pointer input real de Compose), persistencia tras recrear el
 * ViewModel sobre la misma DB, y gap compacto entre cards.
 */
class Issue27Test : RobolectricE2eBase() {
    private val addCard = "agregar\\s+ejercicio|add\\s+exercise"
    private val skipWarmups = "saltear|skip\\s+warmups?"
    private val setCount = Regex("^\\d+\\s*/\\s*\\d+$")

    private data class CardEntry(val bounds: Rect, val name: String)

    private fun rawNodes(): List<SemanticsNode> {
        waitForIdle()
        return compose.onAllNodes(SemanticsMatcher("all") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
    }

    private fun rawText(n: SemanticsNode): String =
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } ?: ""

    private fun rawDesc(n: SemanticsNode): String =
        n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ") ?: ""

    private fun rectOf(n: SemanticsNode): Rect {
        val b = n.boundsInRoot
        return Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
    }

    private fun clickableAncestor(n: SemanticsNode): SemanticsNode? {
        var cur: SemanticsNode? = n
        var guard = 0
        while (cur != null && guard++ < 12) {
            if (cur.config.contains(SemanticsActions.OnClick)) return cur
            cur = cur.parent
        }
        return null
    }

    private fun startsWithTime(text: String): Boolean {
        val t = text.trim().lowercase()
        return t.startsWith("tiempo") || t.startsWith("time")
    }

    private fun area(r: Rect) = r.width() * r.height()

    /** Cards del carrusel con su nombre; ancla en '+ Agregar' o en la fila 'tiempo'. */
    private fun cards(): List<CardEntry> {
        val raw = rawNodes()
        val addRe = patternFor(addCard)
        val addClickables = raw
            .filter { addRe.matches(rawText(it)) || addRe.matches(rawDesc(it)) }
            .mapNotNull { clickableAncestor(it) }
            .filter { area(rectOf(it)) > 0 }
        val rowCy: Int
        val rowH: Int
        val minW: Int
        val maxW: Int
        var addRect: Rect? = null
        if (addClickables.isNotEmpty()) {
            val add = addClickables.maxBy { it.boundsInRoot.center.y }
            addRect = rectOf(add)
            rowCy = addRect.centerY()
            rowH = maxOf(48, addRect.height())
            minW = (0.5 * addRect.width()).toInt()
            maxW = 3 * addRect.width()
        } else {
            val clickables = raw.filter { it.config.contains(SemanticsActions.OnClick) }
                .map { it to rectOf(it) }
                .filter { (_, r) -> area(r) > 0 && r.width() > 0 && r.height() > 0 }
            val timeNodes = raw.filter { startsWithTime(rawText(it)) }
            if (timeNodes.isNotEmpty()) {
                val anchorRaw = clickableAncestor(timeNodes.maxBy { it.boundsInRoot.center.y })
                    ?: timeNodes.maxBy { it.boundsInRoot.center.y }
                val anchor = rectOf(anchorRaw)
                rowCy = anchor.centerY()
                rowH = maxOf(48, anchor.height())
            } else {
                val anchor = clickables.maxByOrNull { it.second.centerY() }
                assertTrue("No encontre cards en el carrusel", anchor != null)
                rowCy = anchor!!.second.centerY()
                rowH = maxOf(48, anchor.second.height())
            }
            minW = (0.12 * displayWidth).toInt()
            maxW = (0.95 * displayWidth).toInt()
        }
        val cardRects = raw
            .filter { it.config.contains(SemanticsActions.OnClick) }
            .map { rectOf(it) }
            .filter { r ->
                area(r) > 0 &&
                    r != addRect &&
                    abs(r.centerY() - rowCy) <= rowH &&
                    r.width() >= minW && r.width() <= maxW
            }
            .sortedBy { it.left }

        return cardRects.map { card ->
            val labels = raw.filter { t ->
                val text = rawText(t)
                text.isNotBlank() &&
                    t.boundsInRoot.center.x >= card.left && t.boundsInRoot.center.x <= card.right &&
                    t.boundsInRoot.center.y >= card.top && t.boundsInRoot.center.y <= card.bottom &&
                    !setCount.matches(text.trim()) &&
                    !startsWithTime(text)
            }
            CardEntry(card, labels.firstOrNull()?.let { rawText(it).trim() } ?: "")
        }
    }

    private fun ensureSession() {
        if (anyMatch(Sel.COMPLETE_SET).isNotEmpty()) return
        tapAny(Sel.HERO_START)
        awaitWorkoutCard(15_000)
        if (anyMatch(skipWarmups).isNotEmpty()) {
            tap(anyMatch(skipWarmups)[0])
            requireAny(Sel.COMPLETE_SET, 8_000, "completar serie")
        }
    }

    @Test
    fun flowIssue27() {
        ensureSession()

        val before = cards()
        assertTrue(
            "Carrusel con menos de 2 ejercicios: " + before.map { it.name },
            before.size >= 2
        )
        val namesBefore = before.map { it.name }
        // Sin nombres no hay forma de probar el reordenamiento: dos "" compararian igual.
        assertTrue(
            "No se pudo leer el nombre de las cards del carrusel: " + namesBefore +
                "; el assert de orden seria vacio",
            namesBefore.all { it.isNotBlank() }
        )
        assertTrue(
            "Las dos primeras cards comparten nombre (" + namesBefore[0] +
                "); el orden no es observable",
            namesBefore[0] != namesBefore[1]
        )
        val firstBefore = before[0].name
        val secondBefore = before[1].name
        val cardA = before[0].bounds
        val cardB = before[1].bounds

        // Gap compacto: medido entre bounds de cards consecutivas.
        val gapPx = cardB.left - cardA.right
        assertTrue("Cards superpuestas: gap " + gapPx + "px", gapPx >= 0)
        assertTrue(
            "Gap no compacto: " + gapPx + "px sobre card de " + cardA.width() +
                "px (esperado <= 12%)",
            gapPx <= 0.12 * cardA.width()
        )

        // Arrastrar la primera card una posicion a la derecha con pointer input real.
        longPressDrag(
            cardA.centerX(),
            cardA.centerY(),
            cardA.centerX() + (cardB.centerX() - cardA.centerX()),
            cardA.centerY()
        )
        sleep(800)

        val after = cards()
        assertTrue("El carrusel perdio cards despues del drag", after.size >= 2)
        val orderAfter = after.map { it.name }
        assertTrue(
            "El long-press drag no reordeno: antes=" + listOf(firstBefore, secondBefore) +
                ", despues=" + orderAfter.take(2),
            orderAfter[0] == secondBefore && orderAfter[1] == firstBefore
        )

        // Persistencia: recrear el ViewModel sobre la misma DB y volver a la sesion activa.
        relaunchApp()
        requireAny(Sel.HERO_TODAY, 20_000, "rutina de hoy")
        if (anyMatch(Sel.DISCARD).isEmpty()) tapIfAny("continuar|reanudar|resume")
        requireAny(Sel.DISCARD, 15_000, "descartar")
        if (anyMatch(Sel.SKIP_REST).isNotEmpty()) tapIfAny(Sel.SKIP_REST)

        // Esperar a que el carrusel vuelva a componerse tras restaurar la sesion.
        var persisted: List<String> = emptyList()
        val deadline = System.currentTimeMillis() + 12_000
        while (System.currentTimeMillis() < deadline) {
            val cardsNow = runCatching { cards() }.getOrDefault(emptyList())
            if (cardsNow.size >= 2) {
                persisted = cardsNow.map { it.name }
                break
            }
            sleep(400)
        }
        assertTrue(
            "El orden no persistio tras relanzar: esperado=" + orderAfter.take(2) +
                ", obtenido=" + persisted.take(2),
            persisted.take(2) == orderAfter.take(2)
        )
    }
}
