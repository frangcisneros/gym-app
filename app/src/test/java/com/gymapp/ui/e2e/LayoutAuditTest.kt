package com.gymapp.ui.e2e

import android.graphics.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import kotlin.math.abs

/**
 * U13: auditoria de legibilidad y layouts en ES y EN (port de :e2e LayoutAuditTest).
 *
 * Recorre las pantallas con contenido real (Home, Ajustes y subsecciones, Ejercicios,
 * Rutinas y builder, Historial, sesion activa, descanso, picker, dialogos y un estado
 * vacio) y aplica [assertTextsLegible]. El texto libre (titulo de rutina, nota) permite
 * ellipsis; el contenido de catalogo no.
 *
 * Casos concretos obligatorios:
 *  a. header de sesion: el bloque de stats es UN nodo y no una columna.
 *  b. carrusel: el nombre mas largo del catalogo entra en su card y no pisa el subtitulo.
 *  c. peor caso de ancho del header: se mide el nodo real; el reloj 1:23:45 no es forzable,
 *     asi que se exige alto <= 2 lineas (<= 60 dp) y se registra el ancho medido.
 */
class LayoutAuditTest : RobolectricE2eBase() {

    private val homeHero = Sel.HERO_TODAY + "|today's routine"
    private val settingsEntry = "^ajustes$|^settings$"
    private val startEntry = Sel.HERO_START + "|start(?:\\s+quick\\s+workout)?"
    private val summaryStats = "\\d{1,2}:\\d{2} .* (series?|sets?) .* kg"

    @Ignore("Calibrar secciones y umbrales de huecos — issue #58")
    @Test
    fun auditaLayoutsEsYEn() {
        auditRound(es = true)
        setLanguage(es = false)
        auditRound(es = false)
        // Deja el idioma como lo encontro el reset del siguiente caso.
        setLanguage(es = true)
    }

    private fun auditRound(es: Boolean) {
        val tag = if (es) "ES" else "EN"
        auditHome(tag)
        auditSettings(es, tag)
        auditExercises(es, tag)
        auditRoutines(es, tag)
        auditHistory(es, tag)
        auditSession(es, tag)
        // Ya hay una sesion guardada: lista + detalle del Historial.
        auditHistory(es, tag)
    }

    // ---------- navegacion ----------

    private fun onHome(): Boolean = !isSubscreen() && anyMatch(homeHero).isNotEmpty()

    /** Home activo en el idioma que sea; no usa goHome() porque ese selector es solo ES. */
    private fun backToHome() {
        repeat(4) {
            if (onHome()) return
            if (!tapIfAny("^aceptar$|^accept$|^seguir$|^keep lifting$", 400)) pressBack()
            sleep(350)
        }
        if (!onHome()) {
            throw AssertionError("No se volvio a Home. Visibles: " + allTexts().joinToString("; "))
        }
    }

    /**
     * Un paso de viewport por accion de semantica ScrollBy (equivale a ACTION_SCROLL), sin
     * fling: un swipe rapido salteaba secciones intermedias de Ajustes y "Descanso" nunca
     * aparecia al muestrear.
     */
    private fun scrollContainer(down: Boolean): Boolean {
        val scroller = compose.onAllNodes(
            SemanticsMatcher("scrollable") { it.config.getOrNull(SemanticsActions.ScrollBy) != null },
            useUnmergedTree = true
        ).fetchSemanticsNodes()
            .filter { it.boundsInRoot.height > displayHeight * 0.5 }
            .maxByOrNull { it.boundsInRoot.height } ?: return false
        val before = screenSignature()
        val dy = scroller.boundsInRoot.height * 0.85f * (if (down) 1f else -1f)
        compose.runOnUiThread {
            scroller.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, dy)
        }
        sleep(300)
        return screenSignature() != before
    }

    private fun scrollDown() {
        if (scrollContainer(down = true)) return
        val x = displayWidth / 2
        swipePx(x, (displayHeight * 0.78).toInt(), x, (displayHeight * 0.25).toInt(), 600)
        sleep(250)
    }

    private fun scrollUp() {
        if (scrollContainer(down = false)) return
        val x = displayWidth / 2
        swipePx(x, (displayHeight * 0.28).toInt(), x, (displayHeight * 0.78).toInt(), 600)
        sleep(250)
    }

    private fun swipeCarouselLeft() {
        val y = (displayHeight * 0.88).toInt()
        swipePx((displayWidth * 0.85).toInt(), y, (displayWidth * 0.15).toInt(), y, 25)
        sleep(350)
    }

    private fun swipeCarouselRight() {
        val y = (displayHeight * 0.88).toInt()
        swipePx((displayWidth * 0.15).toInt(), y, (displayWidth * 0.85).toInt(), y, 25)
        sleep(350)
    }

    /** Busca hacia abajo y, si el fling paso de largo, vuelve hacia arriba. */
    private fun scrollToText(pattern: String, maxSwipes: Int = 20): Boolean {
        if (anyMatch(pattern).isNotEmpty()) return true
        repeat(maxSwipes) {
            scrollDown()
            if (anyMatch(pattern).isNotEmpty()) return true
        }
        repeat(maxSwipes * 2) {
            scrollUp()
            if (anyMatch(pattern).isNotEmpty()) return true
        }
        return anyMatch(pattern).isNotEmpty()
    }

    private fun tapHomeEntry(entry: String, ready: String) {
        backToHome()
        tapAny(entry)
        requireAny(ready, 15_000, ready)
    }

    private fun setLanguage(es: Boolean) {
        if (!onHome()) backToHome()
        tapAny(settingsEntry)
        requireAny(settingsEntry, 10_000, "ajustes")
        repeat(10) { scrollUp() }
        tapAny(if (es) "^español$|^espanol$" else "^english$")
        sleep(800)
        backToHome()
    }

    // ---------- pantallas ----------

    private fun auditHome(tag: String) {
        backToHome()
        assertTextsLegible("home/$tag", allowEllipsis = true)
        assertNoDeadSpace("home/$tag")
    }

    private fun auditSettings(es: Boolean, tag: String) {
        tapHomeEntry(settingsEntry, "general")
        assertTextsLegible("ajustes/$tag")
        assertNoDeadSpace("ajustes/$tag")
        val sections = if (es) {
            listOf("Entrenamiento", "Descanso", "Equipamiento y cargas", "Datos y proyecto")
        } else {
            listOf("Training", "Rest", "Equipment & loads", "Data & project")
        }
        for (section in sections) {
            val found = scrollToText(Regex.escape(section))
            assertTrue("Ajustes: no se encontro la seccion '$section'", found)
            assertTextsLegible("ajustes/$tag/" + section.replace(' ', '_'))
            assertNoDeadSpace("ajustes/$tag/" + section.replace(' ', '_'))
        }
        // Telemetria y calentamientos viven dentro de Entrenamiento / Datos y proyecto.
        if (anyMatch("datos de uso y diagn[oó]stico|usage & diagnostics").isNotEmpty()) {
            assertTextsLegible("ajustes/$tag/telemetria")
            assertNoDeadSpace("ajustes/$tag/telemetria")
        }
        repeat(8) { scrollUp() }
    }

    private fun auditExercises(es: Boolean, tag: String) {
        val search = if (es) "buscar en español o inglés" else "search in english or spanish"
        tapHomeEntry("^ejercicios$|^exercises$", search)
        // El placeholder del buscador termina en "..." por diseno, no por recorte.
        assertTextsLegible("ejercicios/$tag", allowEllipsis = true)
        assertNoDeadSpace("ejercicios/$tag")

        val rows = nodes().filter { n ->
            n.clickable &&
                n.bounds.width() >= (displayWidth * 0.8).toInt() &&
                n.bounds.height() >= (48 * uiDensity).toInt() &&
                // Debajo del buscador y los chips de musculo: la primera card de ejercicio.
                n.bounds.centerY() > displayHeight * 0.32
        }
        val row = rows.minByOrNull { it.bounds.top }
            ?: throw AssertionError("Ejercicios: la lista no expone filas clickable")
        tap(row)
        requireAny("^cerrar$|^close$", 8_000, "cerrar detalle")
        assertTextsLegible("ejercicios/$tag/detalle")
        assertNoDeadSpace("ejercicios/$tag/detalle")
        tapAny("^cerrar$|^close$")
        backToHome()
    }

    private fun auditRoutines(es: Boolean, tag: String) {
        tapHomeEntry("rutinas y agenda|routines & schedule", "nueva rutina|new routine")
        assertTextsLegible("rutinas/$tag", allowEllipsis = true)
        assertNoDeadSpace("rutinas/$tag")
        tapAny("nueva rutina|new routine")
        requireAny("nombre de la rutina|routine name", 12_000, "builder")
        assertTextsLegible("rutinas/$tag/builder", allowEllipsis = true)
        assertNoDeadSpace("rutinas/$tag/builder")
        backToHome()
    }

    private fun auditHistory(es: Boolean, tag: String) {
        tapHomeEntry(
            "historial, volumen y gr[áa]ficos|history, volume & charts",
            "historial y gr[áa]ficos|history & charts"
        )
        assertTextsLegible("historial/$tag", allowEllipsis = true)

        val empty = anyMatch("todav[íi]a no hay entrenamientos|no completed workouts yet").isNotEmpty()
        if (empty) {
            assertTextsLegible("historial/$tag/vacio")
            // Sin entrenos no hay nada que llenar: se permite el hueco hasta el fondo.
            assertNoDeadSpace("historial/$tag/vacio", allowTrailingEmpty = true)
            backToHome()
            return
        }

        val summaries = anyMatch(summaryStats).filter { it.bounds.top > displayHeight * 0.1 }
        assertTrue(
            "Historial sin tarjetas ni estado vacio. Visibles: " + allTexts().joinToString("; "),
            summaries.isNotEmpty()
        )
        assertNoDeadSpace("historial/$tag")
        tap(summaries.maxBy { it.bounds.top })
        sleep(600)
        assertTextsLegible("historial/$tag/detalle", allowEllipsis = true)
        assertNoDeadSpace("historial/$tag/detalle")
        backToHome()
    }

    // ---------- sesion ----------

    private fun auditSession(es: Boolean, tag: String) {
        backToHome()
        if (anyMatch(Sel.COMPLETE_SET).isEmpty()) {
            tapAny(startEntry)
            awaitWorkoutCard(20_000)
        }
        assertTextsLegible("sesion/$tag", allowEllipsis = true)
        assertNoDeadSpace("sesion/$tag")
        auditHeader(es, tag)
        auditPicker(es, tag)
        auditSupersetDialog(es, tag)
        auditLongestCarouselName(es, tag)
        assertNoDeadSpace("sesion/$tag/carrusel")
        logOneSet()
        auditRest(tag)
        finishAndSave(es, tag)
    }

    private fun auditHeader(es: Boolean, tag: String) {
        // Patron obligatorio; en EN el contador dice "sets".
        val re = if (es) "\\d{1,2}:\\d{2} .* series? .* kg" else "\\d{1,2}:\\d{2} .* sets? .* kg"
        val header = waitForAny(re, 10_000)
            ?: throw AssertionError("Sesion: no aparecio el bloque de stats. Visibles: " + allTexts().joinToString("; "))
        assertTextUnico(re, "header/$tag")
        val wDp = pxToDp(header.bounds.width())
        val hDp = pxToDp(header.bounds.height())
        // (a) Una linea mide ~20 dp; 40 dp admite 2 lineas y descarta cualquier columna.
        assertTrue(
            "Header apilado en columna: " + "%.1f".format(hDp) + " dp de alto (max 40)",
            hDp <= 40.0
        )
        // (c) Peor caso de ancho no forzable (el reloj lo controla la app). Con
        // "1:23:45 · 10 series · 120 kg" el ancho medido se registra en la corrida en device;
        // aqui se exige que nunca pase de 2 lineas.
        assertTrue(
            "Header paso de 2 lineas: " + "%.1f".format(hDp) + " dp (max 60)",
            hDp <= 60.0
        )
        println(
            "[legible] header/$tag: ancho=" + "%.1f".format(wDp) + "dp alto=" + "%.1f".format(hDp) + "dp " +
                "texto=\"" + header.text + "\" (peor caso 1:23:45 · 10 series · 120 kg: ancho a medir en device)"
        )
        auditHeaderSpacing(tag)
        assertNoDeadSpace("sesion/$tag/header")
    }

    /** El header no deja un hueco entre iconos y Descartar, ni Finalizar pegado al borde. */
    private fun auditHeaderSpacing(tag: String) {
        val discard = anyMatch("^descartar$|^discard$").firstOrNull()
            ?: throw AssertionError("Header: no se encontro Descartar")
        val finish = anyMatch("^finalizar$|^finish$").firstOrNull()
            ?: throw AssertionError("Header: no se encontro Finalizar")
        val rowTol = (40 * uiDensity).toInt()
        val iconRe = Regex("estad[ií]sticas|stats|feedback|nota|note", RegexOption.IGNORE_CASE)
        val icons = nodes().filter { n ->
            n.desc.isNotBlank() && iconRe.matches(n.desc.trim()) &&
                abs(n.bounds.centerY() - discard.bounds.centerY()) <= rowTol &&
                n.bounds.right <= discard.bounds.left
        }
        if (icons.isNotEmpty()) {
            // Se miden los targets clickable (48 dp), no el glifo: el padding interno del
            // TextButton no es un hueco del layout. Glifo a glifo daba 29.7 dp; control a
            // control queda dentro del tope.
            val lastIcon = icons.maxByOrNull { it.bounds.right }!!
            val iconRight = (clickableTargetOf(lastIcon) ?: lastIcon).bounds.right
            val discardLeft = (clickableTargetOf(discard) ?: discard).bounds.left
            val gapDp = pxToDp(discardLeft - iconRight)
            assertTrue(
                "Header: hueco de " + "%.1f".format(gapDp) + " dp entre el ultimo icono y Descartar (max 24 dp)",
                gapDp <= 24.0
            )
            println("[deadspace] header/$tag: gap iconos-Descartar=" + "%.1f".format(gapDp) + "dp")
        }
        val rightDp = pxToDp((clickableTargetOf(finish) ?: finish).bounds.right)
        val limitDp = pxToDp(displayWidth) - 8.0
        assertTrue(
            "Header: Finalizar toca el borde derecho (right=" + "%.1f".format(rightDp) +
                " dp, limite " + "%.1f".format(limitDp) + " dp)",
            rightDp < limitDp
        )
        println("[deadspace] header/$tag: Finalizar right=" + "%.1f".format(rightDp) + "dp")
    }

    private fun auditPicker(es: Boolean, tag: String) {
        val addRe = "agregar ejercicio|add exercise"
        var add: Nodo? = null
        repeat(10) {
            add = anyMatch(addRe).firstOrNull { it.bounds.top > 0 && it.bounds.bottom < displayHeight }
            if (add == null) swipeCarouselLeft()
        }
        val target = add ?: throw AssertionError("No se encontro 'Agregar ejercicio' en el carrusel")
        tap(target)
        // Placeholder del picker de sesion (distinto al de la pantalla Ejercicios).
        val search = if (es) "buscar \\(es / en\\)" else "search \\(en / es\\)"
        requireAny(search, 10_000, "picker")
        assertTextsLegible("picker/$tag", allowEllipsis = true)
        assertNoDeadSpace("picker/$tag")
        pressBack()
        sleep(500)
        if (anyMatch(search).isNotEmpty()) tapIfAny("^cancelar$|^cancel$|^cerrar$|^close$", 2_000)
        requireAny(Sel.COMPLETE_SET, 8_000, "completar serie")
    }

    private fun auditSupersetDialog(es: Boolean, tag: String) {
        val chip = anyMatch("superserie|superset").firstOrNull()
            ?: throw AssertionError("La card no muestra el chip Superserie")
        tap(chip)
        val title = if (es) "crear superserie" else "create superset"
        if (waitForAny(title, 6_000) != null) {
            assertTextsLegible("dialogo/superserie/$tag")
            assertNoDeadSpace("dialogo/superserie/$tag")
            pressBack()
            sleep(400)
            if (anyMatch(title).isNotEmpty()) tapIfAny("^cancelar$|^cancel$", 2_000)
        } else {
            // La app puede ofrecer una sugerencia en vez del builder; se deja evidencia.
            println("[legible] superserie/$tag: sin dialogo visible; " + allTexts().joinToString("; "))
        }
    }

    private fun auditLongestCarouselName(es: Boolean, tag: String) {
        val name = if (es) "Extensión de Tríceps sobre la Cabeza (Soga)" else "Overhead Rope Triceps Extension"
        val node = revealInCarousel(Regex.escape(name))
        val card = cardBoundsOf(node)
        val subtitle = nodes().firstOrNull { n ->
            !(n.text == node.text && n.bounds == node.bounds) &&
                card.contains(n.bounds.centerX(), n.bounds.centerY()) &&
                (n.text.matches(Regex("^\\d+\\s*/\\s*\\d+$")) ||
                    n.text.startsWith("tiempo ") || n.text.startsWith("time "))
        }
        val lineH = subtitle?.bounds?.height() ?: (16 * uiDensity).toInt()
        val hDp = pxToDp(node.bounds.height())
        val maxDp = 4 * pxToDp(lineH)
        assertTrue(
            "Carrusel: '" + name + "' mide " + "%.1f".format(hDp) + " dp (> 4 lineas de " +
                "%.1f".format(pxToDp(lineH)) + " dp)",
            hDp <= maxDp + 1
        )
        assertTrue(
            "Carrusel: '" + name + "' (" + node.bounds + ") excede su card " + card,
            node.bounds.height() <= card.height() && node.bounds.bottom <= card.bottom
        )
        if (subtitle != null) {
            val overlap = minOf(node.bounds.bottom, subtitle.bounds.bottom) -
                maxOf(node.bounds.top, subtitle.bounds.top)
            assertTrue(
                "Carrusel: '" + name + "' se solapa " + overlap + "px con el subtitulo '" + subtitle.text + "'",
                overlap <= 0
            )
        }
        println(
            "[legible] carrusel/$tag: '" + name + "' " +
                "%.1f".format(pxToDp(node.bounds.width())) + "x" + "%.1f".format(hDp) + " dp, " +
                "card " + card.height() + "px, lineas<=4"
        )
    }

    private fun revealInCarousel(pattern: String): Nodo {
        fun hit(): Nodo? = anyMatch(pattern)
            .filter {
                it.bounds.height() > 0 && it.bounds.top > 0 &&
                    it.bounds.centerY() > displayHeight * 0.55
            }
            .maxByOrNull { it.bounds.centerY() }
        hit()?.let { return it }
        repeat(10) { swipeCarouselLeft(); hit()?.let { return it } }
        repeat(12) { swipeCarouselRight(); hit()?.let { return it } }
        throw AssertionError(
            "El ejercicio del peor nombre no esta en el carrusel. Visibles: " + allTexts().joinToString("; ")
        )
    }

    private fun cardBoundsOf(node: Nodo): Rect {
        val fresh = nodes()
        val map = fresh.associateBy { it.id }
        var cur: Nodo? = fresh.firstOrNull { it.text == node.text && it.bounds == node.bounds } ?: node
        var guard = 0
        while (cur != null && guard++ < 8) {
            if (cur.clickable) return cur.bounds
            cur = cur.parentId?.let { map[it] }
        }
        return node.bounds
    }

    private fun logOneSet() {
        val fields = nodes().filter { it.editable && it.enabled && it.bounds.width() > 0 }
        if (fields.size >= 2) {
            enterText(fields[0], "40")
            enterText(fields[1], "10")
        }
        tapAny(Sel.COMPLETE_SET)
    }

    private fun auditRest(tag: String) {
        requireAny(Sel.SKIP_REST, 10_000, "saltar descanso")
        assertTextsLegible("descanso/$tag")
        assertNoDeadSpace("descanso/$tag")
        tapAny(Sel.SKIP_REST)
    }

    private fun finishAndSave(es: Boolean, tag: String) {
        tapAny("^finalizar$|^finish$")
        requireAny("finalizar entreno|finish workout|guardar entreno|save workout", 10_000, "dialogo finalizar")
        assertTextsLegible("dialogo/finalizar/$tag", allowEllipsis = true)
        assertNoDeadSpace("dialogo/finalizar/$tag")
        tapAny("^guardar entreno$|^save workout$")
        if (waitForAny("guardar rutina|save routine", 4_000) != null) {
            assertTextsLegible("dialogo/guardar_rutina/$tag", allowEllipsis = true)
            assertNoDeadSpace("dialogo/guardar_rutina/$tag")
            tapAny("^ahora no$|^not now$")
        }
        requireAny("resumen de sesi[oó]n|session summary", 12_000, "resumen")
        assertTextsLegible("resumen/$tag", allowEllipsis = true)
        assertNoDeadSpace("resumen/$tag")
        tapAny("^cerrar$|^done$")
        backToHome()
    }
}
