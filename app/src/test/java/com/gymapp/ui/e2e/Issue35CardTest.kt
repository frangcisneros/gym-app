package com.gymapp.ui.e2e

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import android.graphics.Rect
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Port JVM del E2E issue #35 (card): el hueco del recuadro en la card activa.
 * Misma semantica que el caso Python: reparto del alto por filas, piso tactil de 48 dp,
 * gaps, legibilidad y dead space.
 */
class Issue35CardTest : RobolectricE2eBase() {

    private val altAnchor = "alternativa|alternative"
    private val headerAnchor = "superserie|superset"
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

    /** Densidad real del dispositivo, tomada del entorno (Robolectric xhdpi = 2.0). */
    private fun density(): Float {
        val d = uiDensity
        assertTrue("Densidad invalida: " + d, d > 0f)
        return d
    }

    /** Valida que la pantalla del harness coincide con los recursos configurados. */
    private fun assertScreenSizeMatchesResources() {
        val dm = context.resources.displayMetrics
        assertTrue(
            "El tamano de pantalla no coincide con Resources: dump=" + displayWidth + "x" + displayHeight +
                " res=" + dm.widthPixels + "x" + dm.heightPixels,
            dm.widthPixels == displayWidth && dm.heightPixels == displayHeight
        )
        val cfg = context.resources.configuration
        val fromDpW = cfg.screenWidthDp * uiDensity
        assertTrue(
            "El ancho en dp no coincide con displayWidth: dp=" + cfg.screenWidthDp +
                " densidad=" + uiDensity + " ancho=" + displayWidth,
            abs(fromDpW - displayWidth) <= 1f
        )
    }

    // Nodos crudos de la semantica de Compose (incluye contenedores sin texto que el Nodo filtrado omite).
    private fun rawSemanticsNodes(): List<SemanticsNode> =
        compose.onAllNodes(SemanticsMatcher("all") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)

    private fun rawRect(n: SemanticsNode): Rect {
        val b = n.boundsInRoot
        return if (n.parent == null) {
            Rect(0, 0, displayWidth, displayHeight)
        } else {
            Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
        }
    }

    private fun rawText(n: SemanticsNode): String =
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } ?: ""

    private fun rawEditableText(n: SemanticsNode): String =
        n.config.getOrNull(SemanticsProperties.EditableText)?.text ?: ""

    private fun rawDesc(n: SemanticsNode): String =
        n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ") ?: ""

    private fun rawClickable(n: SemanticsNode): Boolean =
        n.config.contains(SemanticsActions.OnClick)

    /** Contenedor: menor nodo sin texto/content-desc, ancho >= 80% y alto > 15% de pantalla. */
    private fun cardBounds(): Rect {
        val alt = nodes().filter { Regex(altAnchor, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }
        assertTrue("No se encontro el boton Alternativa de la card activa", alt.isNotEmpty())
        val anchor = alt[0]
        val sw = displayWidth.toDouble()
        val sh = displayHeight.toDouble()
        val candidates = rawSemanticsNodes().filter { n ->
            val b = rawRect(n)
            !rawClickable(n) &&
                rawText(n).trim().isEmpty() &&
                rawEditableText(n).trim().isEmpty() &&
                rawDesc(n).trim().isEmpty() &&
                b.width() >= sw * 0.8 &&
                b.height() > sh * 0.15 &&
                b.left <= anchor.bounds.centerX() && anchor.bounds.centerX() <= b.right &&
                b.top <= anchor.bounds.centerY() && anchor.bounds.centerY() <= b.bottom
        }.map { rawRect(it) }
        assertTrue("No se encontro el contenedor de la card activa", candidates.isNotEmpty())
        return candidates.minBy { it.width() * it.height() }
    }

    private fun findClickableAncestor(n: Nodo): Nodo? {
        val byId = nodes().associateBy { it.id }
        if (n.clickable) return n
        var cur: Nodo? = n
        var hops = 0
        while (cur != null && hops++ < 64) {
            if (cur.clickable) return cur
            cur = cur.parentId?.let { byId[it] }
        }
        return null
    }

    /** Borde inferior del header: chip de Superserie. Fallback: texto y2 + 4 dp. */
    private fun headerBottom(card: Rect, density: Float): Pair<Int, String> {
        val hits = anyMatch(headerAnchor).filter { it.bounds.bottom <= card.top }
        assertTrue("No se encontro el chip de Superserie en el header", hits.isNotEmpty())
        val node = hits.maxBy { it.bounds.bottom }
        val clickable = findClickableAncestor(node)
        if (clickable != null) {
            return clickable.bounds.bottom to "nodo clickable del chip"
        }
        return (node.bounds.bottom + (headerFallbackDp * density).roundToInt()) to "texto y2 + 4 dp"
    }

    /** Borde superior del carrusel, sin depender de un content-desc que puede faltar. */
    private fun carouselTop(card: Rect): Pair<Int, String> {
        val sw = displayWidth.toDouble()
        val sh = displayHeight.toDouble()
        val all = nodes()
        val scrollers = all.filter {
            it.scrollable &&
                it.bounds.top >= card.bottom &&
                it.bounds.width() >= sw * 0.9
        }
        if (scrollers.isNotEmpty()) return scrollers.minBy { it.bounds.top }.bounds.top to "scrollable horizontal"

        val cards = all.filter {
            it.clickable &&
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

    private fun clickable(n: Nodo): Boolean = n.clickable
    private fun scrollable(n: Nodo): Boolean = n.scrollable

    /** Nodos de contenido dentro de la card (texto, desc, clickables o scrollers). */
    private fun contentInside(nodes: List<Nodo>, card: Rect): List<Nodo> =
        nodes.filter { n ->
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
    fun flowIssue35Card() {
        settle()
        startSession()
        assertTextsLegible("sesion/card")
        assertNoDeadSpace("sesion/card")
        assertScreenSizeMatchesResources()
        val density = density()

        val card = cardBounds()
        val inside = nodes().filter { n ->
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
        val content = contentInside(nodes(), card)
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
        // Piso tactil de los campos: los BasicTextField de PESO/REPS son el target principal de la fila.
        val editTexts = nodes().filter { n ->
            n.editable && n.enabled &&
                card.left <= n.bounds.centerX() && n.bounds.centerX() <= card.right &&
                card.top <= n.bounds.centerY() && n.bounds.centerY() <= card.bottom
        }
        assertTrue("La card activa no expone ningun campo editable habilitado", editTexts.isNotEmpty())
        val editInfractores = editTexts.filter { it.bounds.height() / density < minTouchDp - 0.5 }
            .map { n ->
                val d = n.desc.trim().ifEmpty { n.text.trim() }.ifEmpty { "(sin texto)" }
                "desc=\"" + d + "\" alto=" + "%.1f".format(n.bounds.height() / density) + " dp"
            }
        assertTrue(
            "Issue #35 piso tactil: " + editInfractores.size + " campo(s) habilitado(s) bajo " +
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
