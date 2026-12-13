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
 * Port 1:1 de tools/e2e/cases/issue_35_card.py, extendido para medir
 * el reparto del alto por filas y el piso tactil de 48 dp.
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

    // Filas y tacto.
    private val minTouchDp = 48.0
    private val maxGapBetweenBandsDp = 12.0
    private val maxEdgeAirDp = 14.0
    private val maxLeftoverDp = 20.0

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
        assertTrue("No se pudo leer 'wm density' (salida: '" + out + "')", matches.isNotEmpty())
        return matches.last().groupValues[1].toInt() / 160f
    }

    /** Valida que el dump de UI coincide con 'wm size', igual que el caso Python. */
    private fun assertWmSizeMatchesScreen() {
        val sizeOut = shell("wm size")
        val sizes = Regex("(?:Physical|Override) size:\\s*(\\d+)x(\\d+)").findAll(sizeOut).toList()
        assertTrue("No se pudo leer 'wm size' (salida: '" + sizeOut + "')", sizes.isNotEmpty())
        val (width, height) = sizes.last().destructured.let { (w, h) -> w.toInt() to h.toInt() }
        assertTrue(
            "El dump de UI no coincide con 'wm size': dump=" + device.displayWidth + "x" + device.displayHeight +
                " wm=" + width + "x" + height,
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

    private fun clickable(n: Nodo): Boolean = runCatching { n.obj.isClickable }.getOrDefault(false)
    private fun scrollable(n: Nodo): Boolean = runCatching { n.obj.isScrollable }.getOrDefault(false)

    /** Nodos de contenido dentro de la card (texto, desc, clickables o scrollers). */
    private fun contentInside(nodes: List<Nodo>, cardNode: Nodo, card: Rect): List<Nodo> =
        nodes.filter { n ->
            n.obj !== cardNode.obj &&
                n.bounds != card &&
                card.left <= n.bounds.centerX() && n.bounds.centerX() <= card.right &&
                card.top <= n.bounds.centerY() && n.bounds.centerY() <= card.bottom &&
                n.bounds.height() > 0 &&
                (n.text.trim().isNotEmpty() || n.desc.trim().isNotEmpty() || clickable(n) || scrollable(n))
        }

    /** Banda vertical de fila: nodos cuyo rango vertical solapa el de la banda. */
    private class Band(var top: Int, var bottom: Int) {
        val nodes = mutableListOf<Nodo>()
        fun merge(n: Nodo) {
            nodes.add(n)
            if (n.bounds.top < top) top = n.bounds.top
            if (n.bounds.bottom > bottom) bottom = n.bounds.bottom
        }
    }

    /**
     * Dos nodos comparten banda solo si el solape vertical es >= 60% del alto del menor.
     * Tocarse 1-2 px no alcanza: el campo editable y la fila de extras son filas distintas.
     */
    private val mergeOverlapRatio = 0.6

    private fun groupBands(content: List<Nodo>): List<Band> {
        val sorted = content.sortedWith(compareBy({ it.bounds.top }, { it.bounds.bottom }))
        val bands = mutableListOf<Band>()
        for (n in sorted) {
            val last = bands.lastOrNull()
            val overlap = if (last == null) 0 else
                minOf(last.bottom, n.bounds.bottom) - maxOf(last.top, n.bounds.top)
            val smaller = if (last == null) 0 else
                minOf(last.bottom - last.top, n.bounds.height())
            if (last != null && smaller > 0 && overlap >= mergeOverlapRatio * smaller) last.merge(n)
            else bands.add(Band(n.bounds.top, n.bounds.bottom).also { it.merge(n) })
        }
        return bands
    }

    private fun bandLabel(band: Band): String {
        val parts = band.nodes
            .flatMap { listOf(it.desc.trim(), it.text.trim()) }
            .filter { it.isNotEmpty() }
            .distinct()
        val joined = parts.joinToString(" / ")
        return if (joined.length > 60) joined.substring(0, 57) + "..." else joined
    }

    @Test
    @Smoke
    fun flowIssue35Card() {
        settle()
        startSession()
        assertTextsLegible("sesion/card")
        assertNoDeadSpace("sesion/card")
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

        // ---------- reparto por filas ----------
        val content = contentInside(nodes(), cardNode, card)
        assertTrue("La card activa no tiene nodos de contenido", content.isNotEmpty())
        val bands = groupBands(content)
        val cardHeightDp = (card.bottom - card.top).toDouble() / density

        data class Row(val altoDp: Double, val gapPrevDp: Double, val clickable: Boolean, val desc: String)

        val clickableNodes = content.filter { clickable(it) }
        val rows = bands.mapIndexed { index, band ->
            val alto = (band.bottom - band.top).toDouble() / density
            val gapPrev = if (index == 0) (band.top - card.top).toDouble() / density
            else (band.top - bands[index - 1].bottom).toDouble() / density
            val isClick = band.nodes.any { clickable(it) } ||
                clickableNodes.any { c ->
                    val cy = c.bounds.centerY()
                    band.top <= cy && cy <= band.bottom
                }
            Row(alto, gapPrev, isClick, bandLabel(band))
        }

        for ((i, row) in rows.withIndex()) {
            println(
                "[issue_35_card] fila " + (i + 1) + " alto=" + "%.1f".format(row.altoDp) +
                    " dp gap_prev=" + "%.1f".format(row.gapPrevDp) +
                    " dp clickable=" + (if (row.clickable) "si" else "no") +
                    " desc=\"" + row.desc + "\""
            )
        }

        val sumBandsDp = rows.sumOf { it.altoDp }
        val sumGapsDp = rows.drop(1).sumOf { it.gapPrevDp } // solo huecos entre bandas
        val sobranteDp = cardHeightDp - (sumBandsDp + sumGapsDp)
        val minTouch = clickableNodes.minOfOrNull { it.bounds.height() / density } ?: 0.0

        println(
            "[issue_35_card] filas=" + rows.size +
                " sobrante=" + "%.1f".format(sobranteDp) +
                " dp min_alto_tactil=" + "%.1f".format(minTouch) + " dp"
        )
        // Tabla completa de bandas para evidencia.
        for ((i, band) in bands.withIndex()) {
            println(
                "[issue_35_card] banda " + (i + 1) + " y=" + band.top + ".." + band.bottom +
                    " alto=" + "%.1f".format((band.bottom - band.top) / density) +
                    " dp nodos=" + band.nodes.size
            )
        }

        val infractores = clickableNodes.filter { it.bounds.height() / density < minTouchDp - 0.5 }
            .map { n ->
                val cy = n.bounds.centerY()
                val banda = bands.indexOfFirst { it.top <= cy && cy <= it.bottom } + 1
                val d = n.desc.trim().ifEmpty { n.text.trim() }.ifEmpty { "(sin texto)" }
                "desc=\"" + d + "\" alto=" + "%.1f".format(n.bounds.height() / density) + " dp banda=" + banda
            }

        val aireErrores = mutableListOf<String>()
        for ((i, row) in rows.withIndex()) {
            if (row.gapPrevDp > maxGapBetweenBandsDp + 0.5) {
                aireErrores.add("fila " + (i + 1) + " gap_prev=" + "%.1f".format(row.gapPrevDp) + " dp")
            }
        }
        if (rows[0].gapPrevDp > maxEdgeAirDp + 0.5) {
            aireErrores.add("aire superior=" + "%.1f".format(rows[0].gapPrevDp) + " dp")
        }
        val lastBand = bands.last()
        val aireInferiorDp = (card.bottom - lastBand.bottom).toDouble() / density
        if (aireInferiorDp > maxEdgeAirDp + 0.5) {
            aireErrores.add("aire inferior=" + "%.1f".format(aireInferiorDp) + " dp")
        }

        assertTrue(
            "Issue #35 piso tactil: " + infractores.size + " control(es) clickable(s) bajo " +
                minTouchDp.roundToInt() + " dp en la card. Infractores: " + infractores.joinToString("; "),
            infractores.isEmpty()
        )
        // Piso tactil de los campos: el EditText de PESO/REPS es el target principal de la fila.
        val editTexts = nodes().filter { n ->
            runCatching { n.obj.className }.getOrNull() == "android.widget.EditText" &&
                runCatching { n.obj.isEnabled }.getOrDefault(true) &&
                card.left <= n.bounds.centerX() && n.bounds.centerX() <= card.right &&
                card.top <= n.bounds.centerY() && n.bounds.centerY() <= card.bottom
        }
        assertTrue("La card activa no expone ningun EditText habilitado", editTexts.isNotEmpty())
        val editInfractores = editTexts.filter { it.bounds.height() / density < minTouchDp - 0.5 }
            .map { n ->
                val d = n.desc.trim().ifEmpty { n.text.trim() }.ifEmpty { "(sin texto)" }
                "desc=\"" + d + "\" alto=" + "%.1f".format(n.bounds.height() / density) + " dp"
            }
        assertTrue(
            "Issue #35 piso tactil: " + editInfractores.size + " EditText habilitado(s) bajo " +
                minTouchDp.roundToInt() + " dp en la card. Infractores: " + editInfractores.joinToString("; "),
            editInfractores.isEmpty()
        )

        assertTrue(
            "Issue #35 aire entre filas: huecos fuera de tope " +
                "(inter-fila<=" + maxGapBetweenBandsDp + " dp, bordes<=" + maxEdgeAirDp + " dp). " +
                "Errores: " + aireErrores.joinToString("; "),
            aireErrores.isEmpty()
        )
        assertTrue(
            "Issue #35 reparto: sobrante=" + "%.1f".format(sobranteDp) +
                " dp (alto_card=" + "%.1f".format(cardHeightDp) +
                " dp, suma_bandas=" + "%.1f".format(sumBandsDp) +
                " dp, suma_huecos=" + "%.1f".format(sumGapsDp) +
                " dp). Maximo " + maxLeftoverDp + " dp.",
            sobranteDp <= maxLeftoverDp + 0.5
        )

        // ---------- chequeos de gaps originales ----------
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
