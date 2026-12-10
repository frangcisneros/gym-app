package com.gymapp.e2e

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.UiObject2
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * E2E issue #35 (card): el hueco del recuadro en la card activa.
 * Port 1:1 de tools/e2e/cases/issue_35_card.py.
 */
@RunWith(AndroidJUnit4::class)
class Issue35CardTest : E2EBase() {

    private val altAnchor = "alternativa|alternative"
    private val headerAnchor = "superserie|superset"
    private val preWorkoutSkip = "omitir|skip"
    private val accept = "^aceptar$|^accept$"

    private val maxGapTopDp = 26.0
    private val maxGapBottomDp = 20.0
    private val maxGapInternalDp = 14.0
    private val minGapInternalDp = -6.0
    private val headerFallbackDp = 4.0

    // ---------- helpers (mismos pasos que el caso Python) ----------

    private fun area(n: Nodo): Int = n.bounds.width() * n.bounds.height()

    private fun settle() {
        repeat(3) {
            if (anyMatch(accept).isEmpty()) return
            tap(anyMatch(accept)[0])
        }
    }

    private fun startSession() {
        if (anyMatch(Sel.COMPLETE_SET).isNotEmpty()) return
        tapAny(Sel.HERO_START)
        // La hoja "Antes de arrancar" aparece con delay: esperar card o hoja.
        awaitWorkoutCard(15_000)
    }

    /** Densidad real del dispositivo (px por dp), leida de wm; nunca hardcodeada. */
    private fun density(): Float {
        val out = shell("wm density")
        val matches = Regex("(?:Physical|Override) density:\\s*(\\d+)").findAll(out).toList()
        assertTrue("No se pudo leer 'wm density' (salida: '$out')", matches.isNotEmpty())
        return matches.last().groupValues[1].toInt() / 160f
    }

    /** Valida que el dump de UI coincide con 'wm size', igual que el caso Python. */
    private fun assertWmSizeMatchesScreen() {
        val sizeOut = shell("wm size")
        val sizes = Regex("(?:Physical|Override) size:\\s*(\\d+)x(\\d+)").findAll(sizeOut).toList()
        assertTrue("No se pudo leer 'wm size' (salida: '$sizeOut')", sizes.isNotEmpty())
        val (width, height) = sizes.last().destructured.let { (w, h) -> w.toInt() to h.toInt() }
        assertTrue(
            "El dump de UI no coincide con 'wm size': dump=${device.displayWidth}x${device.displayHeight} wm=${width}x${height}",
            width == device.displayWidth && height == device.displayHeight
        )
    }

    /** El nodo clickable mas cercano: el propio (Compose Surface) o un ancestro. */
    private fun clickableTarget(obj: UiObject2): UiObject2? {
        var cur: UiObject2? = obj
        var guard = 0
        while (cur != null && guard++ < 64) {
            if (runCatching { cur!!.isClickable }.getOrDefault(false)) return cur
            cur = runCatching { cur!!.parent }.getOrNull()
        }
        return null
    }

    /** Contenedor: menor nodo sin texto/content-desc, ancho >= 80% y alto > 15% de pantalla. */
    private fun cardBounds(): Pair<Nodo, Rect> {
        val alt = nodes().filter { Regex(altAnchor, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }
        assertTrue("No se encontro el boton Alternativa de la card activa", alt.isNotEmpty())
        val anchor = alt[0]
        val sw = device.displayWidth.toDouble()
        val sh = device.displayHeight.toDouble()
        val candidates = nodes().filter { n ->
            !runCatching { n.obj.isClickable }.getOrDefault(true) &&
                n.text.trim().isEmpty() &&
                n.desc.trim().isEmpty() &&
                n.bounds.width() >= sw * 0.8 &&
                n.bounds.height() > sh * 0.15 &&
                n.bounds.left <= anchor.bounds.centerX() && anchor.bounds.centerX() <= n.bounds.right &&
                n.bounds.top <= anchor.bounds.centerY() && anchor.bounds.centerY() <= n.bounds.bottom
        }
        assertTrue("No se encontro el contenedor de la card activa", candidates.isNotEmpty())
        val card = candidates.minBy { area(it) }
        return card to card.bounds
    }

    /** Borde inferior del header: chip de Superserie. Fallback: texto y2 + 4 dp. */
    private fun headerBottom(card: Rect, density: Float): Pair<Int, String> {
        val hits = anyMatch(headerAnchor).filter { it.bounds.bottom <= card.top }
        assertTrue("No se encontro el chip de Superserie en el header", hits.isNotEmpty())
        val node = hits.maxBy { it.bounds.bottom }
        val clickable = clickableTarget(node.obj)
        if (clickable != null) {
            return runCatching { clickable.visibleBounds.bottom }.getOrElse { node.bounds.bottom } to "nodo clickable del chip"
        }
        return (node.bounds.bottom + (headerFallbackDp * density).roundToInt()) to "texto y2 + 4 dp"
    }

    /** Borde superior del carrusel, sin depender de un content-desc que puede faltar. */
    private fun carouselTop(card: Rect): Pair<Int, String> {
        val sw = device.displayWidth.toDouble()
        val sh = device.displayHeight.toDouble()
        val all = nodes()
        val scrollers = all.filter {
            runCatching { it.obj.isScrollable }.getOrDefault(false) &&
                it.bounds.top >= card.bottom &&
                it.bounds.width() >= sw * 0.9
        }
        if (scrollers.isNotEmpty()) return scrollers.minBy { it.bounds.top }.bounds.top to "scrollable horizontal"

        val cards = all.filter {
            runCatching { it.obj.isClickable }.getOrDefault(false) &&
                it.bounds.top >= card.bottom &&
                it.bounds.height() >= sh * 0.03 &&
                it.bounds.width() >= sw * 0.06 && it.bounds.width() <= sw * 0.14
        }
        if (cards.isNotEmpty()) return cards.minBy { it.bounds.top }.bounds.top to "fila de cards del carrusel"

        val wide = all.filter {
            it.bounds.top >= card.bottom && it.bounds.width() >= sw * 0.9 && it.bounds.height() > 0
        }
        assertTrue("No se encontro el carrusel debajo de la card", wide.isNotEmpty())
        return wide.minBy { it.bounds.top }.bounds.top to "contenedor ancho debajo de la card"
    }

    @Test
    fun flowIssue35Card() {
        settle()
        startSession()
        assertWmSizeMatchesScreen()
        val density = density()

        val (cardNode, card) = cardBounds()
        val inside = nodes().filter { n ->
            n.obj !== cardNode.obj &&
                n.bounds != card &&
                card.left <= n.bounds.centerX() && n.bounds.centerX() <= card.right &&
                card.top <= n.bounds.centerY() && n.bounds.centerY() <= card.bottom &&
                (n.text.trim().isNotEmpty() || n.desc.trim().isNotEmpty())
        }
        assertTrue("La card activa no tiene contenido en el arbol de UI", inside.isNotEmpty())
        val lastBottom = inside.maxOf { it.bounds.bottom }

        val (headerBottom, headerSrc) = headerBottom(card, density)
        val (carouselTop, carouselSrc) = carouselTop(card)

        val gapTopDp = (card.top - headerBottom).toDouble() / density
        val gapBottomDp = (carouselTop - card.bottom).toDouble() / density
        val gapInternoDp = (card.bottom - lastBottom).toDouble() / density

        println(
            "[issue_35_card] gaps dp: top=" + "%.1f".format(gapTopDp) +
                " bottom=" + "%.1f".format(gapBottomDp) +
                " interno=" + "%.1f".format(gapInternoDp) +
                " (card y1..y2=" + card.top + ".." + card.bottom +
                ", header_bottom=" + headerBottom + " [" + headerSrc + "]" +
                ", carousel_top=" + carouselTop + " [" + carouselSrc + "])"
        )

        assertTrue(
            "Issue #35 gap interno: %.1f dp entre el ultimo control y el borde " +
                "inferior de la card (card %s, ultimo contenido hasta y=%d). " +
                "Rango esperado [%s, %s] dp.".format(
                    gapInternoDp, card, lastBottom, minGapInternalDp, maxGapInternalDp
                ),
            gapInternoDp >= minGapInternalDp && gapInternoDp <= maxGapInternalDp
        )
        assertTrue(
            "Issue #35 gap superior: %.1f dp entre header y card " +
                "(header_bottom=%d, card y1=%d, card %s). " +
                "Maximo %s dp.".format(gapTopDp, headerBottom, card.top, card, maxGapTopDp),
            gapTopDp <= maxGapTopDp
        )
        assertTrue(
            "Issue #35 gap inferior: %.1f dp entre card y carrusel " +
                "(card y2=%d, carousel_top=%d, card %s). " +
                "Maximo %s dp.".format(gapBottomDp, card.bottom, carouselTop, card, maxGapBottomDp),
            gapBottomDp <= maxGapBottomDp
        )
    }
}
