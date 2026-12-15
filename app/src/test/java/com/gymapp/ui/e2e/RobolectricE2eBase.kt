package com.gymapp.ui.e2e

import android.Manifest
import android.app.Application
import android.content.Context
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.up
import androidx.compose.ui.test.advanceEventTime
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymapp.data.AppLanguage
import com.gymapp.data.GymDatabase
import com.gymapp.data.TelemetryLevel
import com.gymapp.data.UsageLogger
import com.gymapp.data.UserPreferencesEntity
import com.gymapp.ui.GymApp
import com.gymapp.ui.GymTheme
import com.gymapp.ui.GymViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Base de la suite UI en JVM (Robolectric + Compose UI + Room in-memory).
 * Expone una API equivalente a E2EBase para portar los casos de :e2e sin device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class RobolectricE2eBase {

    data class Nodo(
        val id: Int,
        val text: String,
        val desc: String,
        val bounds: Rect,
        val clickable: Boolean,
        val editable: Boolean,
        val enabled: Boolean,
        val focused: Boolean,
        val checked: Boolean,
        val scrollable: Boolean,
        val parentId: Int?
    )

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected lateinit var context: Context
    protected lateinit var db: GymDatabase
    private var vmState by mutableStateOf<GymViewModel?>(null)
    protected val vm: GymViewModel get() = vmState ?: error("vm no inicializado")

    protected val displayWidth: Int get() = context.resources.displayMetrics.widthPixels
    protected val displayHeight: Int get() = context.resources.displayMetrics.heightPixels
    protected val uiDensity: Float get() = context.resources.displayMetrics.density

    @Before
    fun setUpBase() {
        context = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        UsageLogger.markPromptSeen(context, TelemetryLevel.NONE)
        db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.seedIfEmpty()
            val dao = db.gymDao()
            val prefs = dao.getPreferencesOnce() ?: UserPreferencesEntity()
            dao.upsertPreferences(
                prefs.copy(
                    language = AppLanguage.ES,
                    onboardingCompleted = true,
                    trackingStartEpochDay = LocalDate.now().toEpochDay()
                )
            )
        }
        vmState = GymViewModel(db.gymDao(), db, appContext = context)
        compose.setContent {
            val current = vmState ?: return@setContent
            key(current) {
                GymTheme { GymApp(viewModel = current) }
            }
        }
        waitForIdle()
    }

    @After
    fun tearDownBase() {
        runCatching { db.close() }
    }

    protected fun waitForIdle() {
        // Sin runCatching: un Composition/animacion que no llega a idle debe fallar, no ocultarse.
        compose.waitForIdle()
        Thread.sleep(20)
        compose.waitForIdle()
    }

    protected fun relaunchApp() {
        // Proceso nuevo sobre la misma DB: nuevo ViewModel y arbol de UI desde Home.
        vmState = GymViewModel(db.gymDao(), db, appContext = context)
        waitForIdle()
    }

    protected fun sleep(ms: Long) {
        Thread.sleep(ms)
        waitForIdle()
    }

    private fun collect(node: SemanticsNode, parentIdx: Int?, counter: IntArray, out: MutableList<Nodo>) {
        val idx = counter[0]++
        val b = node.boundsInRoot
        val rect = if (node.parent == null) {
            Rect(0, 0, displayWidth, displayHeight)
        } else {
            Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
        }
        val texts = node.config.getOrNull(SemanticsProperties.Text)
            ?.joinToString(" ") { it.text } ?: ""
        val editableText = node.config.getOrNull(SemanticsProperties.EditableText)?.text ?: ""
        val descs = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ") ?: ""
        val editable = node.config.contains(SemanticsActions.SetText) || editableText.isNotEmpty()
        val text = texts.ifBlank { editableText }
        val toggleable = node.config.getOrNull(SemanticsProperties.ToggleableState)
        val checked = toggleable == androidx.compose.ui.state.ToggleableState.On
        val scrollable = node.config.contains(SemanticsActions.ScrollBy) ||
            node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null ||
            node.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null
        if (text.isNotBlank() || descs.isNotBlank() || editable ||
            node.config.contains(SemanticsActions.OnClick) || scrollable || toggleable != null
        ) {
            out.add(
                Nodo(
                    id = idx,
                    text = text,
                    desc = descs,
                    bounds = rect,
                    clickable = node.config.contains(SemanticsActions.OnClick),
                    editable = editable,
                    enabled = !node.config.contains(SemanticsProperties.Disabled),
                    focused = node.config.getOrNull(SemanticsProperties.Focused) == true,
                    checked = checked,
                    scrollable = scrollable,
                    parentId = parentIdx
                )
            )
        }
        node.children.forEach { collect(it, idx, counter, out) }
    }

    protected fun nodes(): List<Nodo> {
        waitForIdle()
        val all = compose.onAllNodes(SemanticsMatcher("all") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
        if (all.isEmpty()) return emptyList()
        val out = mutableListOf<Nodo>()
        val roots = all.filter { it.parent == null }.ifEmpty { listOf(all.first()) }
        val counter = intArrayOf(0)
        roots.forEach { collect(it, null, counter, out) }
        return out
    }

    protected fun allTexts(): List<String> = nodes().flatMap { listOf(it.text, it.desc) }.filter { it.isNotBlank() }

    private fun topLevelBranches(re: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var depth = 0
        for (ch in re) {
            when (ch) {
                '(' -> { if (depth > 0) cur.append(ch); depth++ }
                ')' -> { depth--; if (depth > 0) cur.append(ch) }
                '|' -> if (depth == 0) { out.add(cur.toString()); cur.clear() } else cur.append(ch)
                else -> cur.append(ch)
            }
        }
        out.add(cur.toString())
        return out
    }

    protected fun patternFor(re: String): Regex {
        val allAnchored = topLevelBranches(re).all {
            it.trim().startsWith("^") && it.trim().endsWith("$")
        }
        val body = if (allAnchored) re else ".*?(?:$re).*"
        return Regex(body, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    }

    protected val sel: Sel get() = Sel

    protected fun anyMatch(re: String): List<Nodo> {
        val p = patternFor(re)
        return nodes().filter { p.matches(it.text) || p.matches(it.desc) }
            .distinctBy { "${it.bounds}|${it.text}|${it.desc}" }
    }

    protected fun hasAny(re: String, timeoutMs: Long = 0): Boolean = waitForAny(re, timeoutMs) != null

    protected fun waitForAny(re: String, timeoutMs: Long = 8_000): Nodo? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            anyMatch(re).firstOrNull()?.let { return it }
            if (System.currentTimeMillis() >= deadline) return null
            Thread.sleep(100)
            waitForIdle()
        }
    }

    protected fun waitAny(re: String, timeoutMs: Long = 8_000): Nodo = requireAny(re, timeoutMs)

    protected fun requireAny(re: String, timeoutMs: Long = 8_000, what: String = re): Nodo =
        waitForAny(re, timeoutMs) ?: throw AssertionError("No aparecio /$what/ en ${timeoutMs}ms. Visibles: " + allTexts().take(40))

    private fun distance2(a: Rect, b: Rect): Long {
        val dx = (a.centerX() - b.centerX()).toLong()
        val dy = (a.centerY() - b.centerY()).toLong()
        return dx * dx + dy * dy
    }

    /** Sube hasta el ancestro clickable (en semantics unmerged el parent tiene OnClick). */
    protected fun clickableTargetOf(n: Nodo): Nodo? {
        if (n.clickable) return n
        val map = nodes().associateBy { it.id }
        var cur: Nodo? = map[n.id]
        var hops = 0
        while (cur != null && !cur.clickable && hops < 8) {
            cur = cur.parentId?.let { map[it] }
            hops++
        }
        return cur?.takeIf { it.clickable } ?: n
    }

    protected fun tapAt(x: Int, y: Int) {
        val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        // Overlay (sheet/dialog) vive en su propia root: elegir la root mas chica que contiene el punto.
        // La ultima root que contiene el punto es la ventana en frente (dialogo/sheet sobre la app).
        // Si dos roots ocupan toda la pantalla (AlertDialog), la primera es la app de fondo.
        val idx = roots.indices
            .filter { i ->
                val b = roots[i].boundsInRoot
                x >= b.left && x <= b.right && y >= b.top && y <= b.bottom
            }
            .lastOrNull() ?: (roots.indices.maxByOrNull { i -> roots[i].boundsInRoot.width * roots[i].boundsInRoot.height } ?: 0)
        compose.onAllNodes(isRoot(), useUnmergedTree = true)[idx].performTouchInput {
            click(Offset(x.toFloat(), y.toFloat()))
        }
        waitForIdle()
    }

    protected fun tap(nodo: Nodo) {
        val target = clickableTargetOf(nodo) ?: nodo
        val b = target.bounds
        tapAt(b.centerX(), b.centerY())
    }

    protected fun tapAny(re: String, timeoutMs: Long = 8_000): Nodo {
        val nodo = requireAny(re, timeoutMs)
        tap(nodo)
        return nodo
    }

    protected fun tapIfAny(re: String, timeoutMs: Long = 0): Boolean {
        val nodo = waitForAny(re, timeoutMs) ?: return false
        tap(nodo)
        return true
    }

    protected fun enterText(nodo: Nodo, value: String) {
        tapAt(nodo.bounds.centerX(), nodo.bounds.centerY())
        val node = compose.onAllNodes(SemanticsMatcher("focusedEditable") {
            it.config.getOrNull(SemanticsProperties.Focused) == true &&
                it.config.contains(SemanticsActions.SetText)
        }, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
            ?: throw AssertionError("El campo no tomo foco o no es editable tras tocar '${nodo.text.ifBlank { nodo.desc }}'")
        val action = node.config.getOrNull(SemanticsActions.SetText)
            ?: throw AssertionError("El campo enfocado no expone SetText")
        var ok = false
        compose.runOnUiThread {
            ok = action.action?.invoke(androidx.compose.ui.text.AnnotatedString(value)) ?: false
        }
        if (!ok) throw AssertionError("No se pudo escribir '$value' en el campo enfocado")
        waitForIdle()
    }

    protected fun typeText(value: String) {
        val focused = nodes().firstOrNull { it.editable && it.focused }
            ?: throw AssertionError("No hay campo enfocado para escribir '$value'")
        val node = compose.onAllNodes(SemanticsMatcher("focusedEditable") {
            it.config.getOrNull(SemanticsProperties.Focused) == true &&
                it.config.contains(SemanticsActions.SetText)
        }, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
            ?: throw AssertionError("No se encontro el nodo enfocado")
        compose.runOnUiThread {
            node.config.getOrNull(SemanticsActions.SetText)?.action?.invoke(androidx.compose.ui.text.AnnotatedString(value))
        }
        waitForIdle()
    }

    protected fun pressBack() {
        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        waitForIdle()
    }

    protected fun swipePx(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Long = 200) {
        val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        val idx = roots.indices.maxByOrNull { i -> roots[i].boundsInRoot.width * roots[i].boundsInRoot.height } ?: 0
        compose.onAllNodes(isRoot(), useUnmergedTree = true)[idx].performTouchInput {
            swipe(Offset(x1.toFloat(), y1.toFloat()), Offset(x2.toFloat(), y2.toFloat()), durationMs)
        }
        waitForIdle()
    }

    protected fun swipeUp() = swipePx(
        displayWidth / 2, (displayHeight * 0.78).toInt(),
        displayWidth / 2, (displayHeight * 0.25).toInt(), 30
    )

    protected fun swipeContentUp() {
        swipePx(displayWidth / 2, (displayHeight * 0.28).toInt(), displayWidth / 2, (displayHeight * 0.78).toInt(), 30)
    }

    protected fun swipeContentDown() {
        swipePx(displayWidth / 2, (displayHeight * 0.78).toInt(), displayWidth / 2, (displayHeight * 0.25).toInt(), 30)
    }

    protected fun awaitWorkoutCard(timeoutMs: Long = 15_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val hit = anyMatch(sel.PRE_START_SHEET).firstOrNull()
            if (hit != null) {
                tapIfAny(sel.PRE_START_SKIP, 3_000)
                continue
            }
            if (anyMatch(sel.COMPLETE_SET).isNotEmpty()) return
            Thread.sleep(100)
            waitForIdle()
        }
        requireAny(sel.COMPLETE_SET, 5_000, "completar serie")
    }

    protected fun stableCardLabel(timeoutMs: Long = 6_000): String {
        var prev = ""
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val label = anyMatch(sel.SET_LABEL).firstOrNull()?.let { it.text.ifBlank { it.desc } } ?: ""
            if (label.isNotBlank() && label.equals(prev, true)) return label
            prev = label
            Thread.sleep(150)
            waitForIdle()
        }
        throw AssertionError("Card sin label de serie estable. Estado: ${allTexts().joinToString("; ")}")
    }

    protected fun skipRestIfAny(): Boolean {
        if (anyMatch(sel.SKIP_REST).isEmpty() && anyMatch(sel.REST_OVERLAY).isEmpty()) return false
        tapIfAny(sel.SKIP_REST, 3_000)
        Thread.sleep(150)
        waitForIdle()
        return true
    }

    protected fun goHome() {
        var backs = 0
        while (backs < 4 && !isHomeActive()) {
            if (!tapIfAny(sel.ACCEPT, 300)) {
                pressBack()
                backs++
            }
            Thread.sleep(150)
        }
        if (!isHomeActive()) {
            throw AssertionError("No se llego a Home activo. Visibles: ${allTexts().joinToString("; ")}")
        }
    }

    protected fun isSubscreen(): Boolean = anyMatch("^volver$|^back$").isNotEmpty()

    protected fun isHomeActive(): Boolean = !isSubscreen() && anyMatch(sel.HERO_TODAY).isNotEmpty()

    protected fun screenSignature(): Int = allTexts().joinToString("|").hashCode()

    // ---------- DB ----------
    protected fun dbQueryInt(sql: String, fallback: Int = 0): Int =
        db.openHelper.readableDatabase.query(sql).use { c -> if (c.moveToFirst()) c.getInt(0) else fallback }

    protected fun dbQueryString(sql: String, fallback: String = ""): String =
        db.openHelper.readableDatabase.query(sql).use { c -> if (c.moveToFirst()) c.getString(0) ?: fallback else fallback }

    protected fun dbQueryFloat(sql: String, fallback: Float = 0f): Float =
        db.openHelper.readableDatabase.query(sql).use { c -> if (c.moveToFirst()) c.getFloat(0) else fallback }

    protected fun dbRawUpdate(sql: String) {
        db.openHelper.writableDatabase.execSQL(sql)
        waitForIdle()
    }

    protected fun seedPreferenceBool(column: String, value: Boolean) {
        dbRawUpdate("update user_preferences set $column = " + (if (value) 1 else 0))
        relaunchApp()
        if (!isHomeActive()) {
            throw AssertionError("Tras sembrar $column=$value no se llego a Home. Visibles: ${allTexts().joinToString("; ")}")
        }
    }

    // ---------- legibilidad / dead space (port de E2EBase) ----------
    protected fun pxToDp(px: Int): Float = px / uiDensity

    private val navOrSystem = Regex(
        "^\\s*(volver|back|cerrar|close|cancelar|cancel|aceptar|accept|omitir|skip|" +
            "descartar|discard|finalizar|finish|guardar|save|iniciar|start|siguiente|next|" +
            "anterior|previous|men[uú]|menu|ajustes|settings|ejercicios|exercises|buscar|search|" +
            "agregar|add|editar|edit|borrar|delete|m[aá]s|more|expandir|expand|collapse|" +
            "compartir|share|nota|note|estad[ií]sticas|stats|feedback|abrir|open|" +
            "cerrar sesi[oó]n|end session)\\s*$",
        RegexOption.IGNORE_CASE
    )

    protected fun assertTextsLegible(scope: String, allowEllipsis: Boolean = false): List<String> {
        val visibles = nodes().filter {
            (it.text.isNotBlank() || it.desc.isNotBlank()) && it.bounds.width() > 0 && it.bounds.height() > 0
        }
        val problems = mutableListOf<String>()
        for (n in visibles) {
            val label = n.text.ifBlank { n.desc }
            val wDp = pxToDp(n.bounds.width())
            val hDp = pxToDp(n.bounds.height())
            val where = "\"${label.take(60)}\" ${String.format("%.1f", wDp)}x${String.format("%.1f", hDp)} dp"
            if (!allowEllipsis && (n.text.contains("…") || n.text.contains("..."))) {
                problems.add("ellipsis: $where")
            }
            if (label.trim().length > 1 && hDp > 1.6 * wDp) problems.add("apilado: $where")
            if (n.bounds.height() > displayHeight * 0.35) problems.add("desbordado: $where")
            val atEdge = n.bounds.left <= 1 || n.bounds.right >= displayWidth - 1
            if (atEdge && !navOrSystem.matches(label.trim())) problems.add("borde: $where")
        }
        println("[legible] $scope: ${visibles.size - problems.size} nodos ok")
        if (problems.isNotEmpty()) {
            throw AssertionError("[legible] $scope: ${problems.size} problema(s):\n" + problems.joinToString("\n"))
        }
        return problems
    }

    protected fun assertTextUnico(patron: String, scope: String) {
        val re = Regex(patron, RegexOption.IGNORE_CASE)
        val hits = nodes().filter { it.text.trim().isNotEmpty() && re.matches(it.text.trim()) }
        if (hits.size != 1) {
            val seen = hits.joinToString("; ") { "\"${it.text}\" ${it.bounds}" }
            throw AssertionError("[legible] $scope: /$patron/ debe vivir en un solo nodo, hay ${hits.size}: $seen")
        }
        println("[legible] $scope: texto unico \"${hits[0].text}\"")
    }

    protected fun assertNoDeadSpace(
        scope: String,
        minBandDp: Double = 40.0,
        minWidthRatio: Double = 0.30,
        allowTrailingEmpty: Boolean = false
    ): List<String> {
        val window = Rect(0, 0, displayWidth, displayHeight)
        val all = nodes().filter { it.bounds.width() > 0 && it.bounds.height() > 0 }
        val content = all.filter { it.text.isNotBlank() || it.desc.isNotBlank() || it.clickable }
        val width = (window.right - window.left).coerceAtLeast(1)
        val minBandPx = (minBandDp * uiDensity).toInt()
        val chromePx = (96 * uiDensity).toInt()
        val surfaces = all.filter {
            it.bounds.left > window.left + 1 && it.bounds.right < window.right - 1 &&
                it.bounds.width() < (width * 0.97).toInt() &&
                it.text.isBlank() && it.desc.isBlank() && !it.clickable
        }
        val cover = content + surfaces
        val cuts = sortedSetOf(window.top, window.bottom)
        cover.forEach {
            cuts.add(it.bounds.top.coerceIn(window.top, window.bottom))
            cuts.add(it.bounds.bottom.coerceIn(window.top, window.bottom))
        }
        val ys = cuts.toList()
        data class Gap(val top: Int, val bottom: Int, val empty: Int, val frac: Double)
        val holes = mutableListOf<Gap>()
        var runTop = -1
        var runBottom = -1
        fun largestEmpty(top: Int, bottom: Int): Int {
            val spans = cover.filter { it.bounds.bottom > top && it.bounds.top < bottom }
                .mapNotNull { n ->
                    val l = maxOf(n.bounds.left, window.left)
                    val r = minOf(n.bounds.right, window.right)
                    if (r > l) l to r else null
                }.sortedBy { it.first }
            var cursor = window.left
            var best = 0
            for ((l, r) in spans) {
                if (l > cursor) best = maxOf(best, l - cursor)
                if (r > cursor) cursor = r
            }
            return maxOf(best, window.right - cursor)
        }
        fun flush() {
            if (runTop >= 0) {
                val labels = content.filter { it.bounds.bottom > runTop && it.bounds.top < runBottom }
                val labelBand = labels.isNotEmpty() && labels.all { it.text.isNotBlank() && !it.clickable }
                val inBand = content.filter { it.bounds.bottom > runTop && it.bounds.top < runBottom }
                val rightAction = inBand.isNotEmpty() &&
                    inBand.all { it.bounds.centerX() >= window.left + width * 0.5 } &&
                    inBand.any { it.clickable }
                val trailingEmpty = allowTrailingEmpty && runBottom >= window.bottom - 2
                val empty = largestEmpty(runTop, runBottom)
                if (!labelBand && !rightAction && !trailingEmpty && empty.toDouble() / width >= minWidthRatio) {
                    holes.add(Gap(runTop, runBottom, empty, empty.toDouble() / width))
                }
                runTop = -1
                runBottom = -1
            }
        }
        for (i in 0 until ys.size - 1) {
            val top = ys[i]
            val bottom = ys[i + 1]
            if (bottom <= top) continue
            if (bottom <= window.top + chromePx || top >= window.bottom - chromePx) {
                flush()
                continue
            }
            val spans = cover.mapNotNull { n ->
                if (n.bounds.bottom <= top || n.bounds.top >= bottom) return@mapNotNull null
                val l = maxOf(n.bounds.left, window.left)
                val r = minOf(n.bounds.right, window.right)
                if (r > l) l to r else null
            }.sortedBy { it.first }
            var covered = 0
            var curL = -1
            var curR = -1
            for ((l, r) in spans) {
                if (l > curR) {
                    if (curR > curL) covered += curR - curL
                    curL = l
                    curR = r
                } else if (r > curR) {
                    curR = r
                }
            }
            if (curR > curL) covered += curR - curL
            val empty = width - covered
            val frac = empty.toDouble() / width
            if (frac >= minWidthRatio) {
                if (runTop < 0) runTop = top
                runBottom = bottom
            } else flush()
        }
        flush()
        val bands = holes.filter { it.bottom - it.top >= minBandPx }
        val worst = bands.maxByOrNull { it.bottom - it.top }
        val worstDp = worst?.let { pxToDp(it.bottom - it.top) } ?: 0f
        println("[deadspace] $scope: ${bands.size} franjas, peor hueco ${String.format("%.1f", worstDp)} dp (y=${worst?.top ?: 0})")
        if (bands.isNotEmpty()) {
            val detail = bands.joinToString("\n") {
                "  " + String.format("%.1f", pxToDp(it.bottom - it.top)) + " dp (y=" + it.top + ".." + it.bottom +
                    "), vacio lateral " + String.format("%.0f", it.frac * 100) + "%"
            }
            throw AssertionError("[deadspace] $scope: ${bands.size} hueco(s) muerto(s):\n$detail")
        }
        return bands.map { String.format("%.1f", pxToDp(it.bottom - it.top)) + " dp (y=" + it.top + ")" }
    }

    /** Long-press drag (para reordenamiento con pointer input real de Compose). */
    protected fun longPressDrag(x1: Int, y1: Int, x2: Int, y2: Int) {
        val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        val idx = roots.indices.maxByOrNull { i -> roots[i].boundsInRoot.width * roots[i].boundsInRoot.height } ?: 0
        compose.onAllNodes(isRoot(), useUnmergedTree = true)[idx].performTouchInput {
            down(Offset(x1.toFloat(), y1.toFloat()))
            advanceEventTime(900)
            for (i in 1..20) {
                moveTo(Offset(x1 + (x2 - x1) * i / 20f, y1 + (y2 - y1) * i / 20f))
                advanceEventTime(20)
            }
            up()
        }
        waitForIdle()
    }

    protected fun waitDb(timeoutMs: Long = 5_000, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            waitForIdle()
            if (runCatching(predicate).getOrDefault(false)) return
            Thread.sleep(80)
        }
        waitForIdle()
        if (!predicate()) throw AssertionError("Condicion de DB no se cumplio en ${timeoutMs}ms")
    }

}

/** Selectores ES/EN portados 1:1 de E2EBase.Sel. */
object Sel {
    const val LANG_ES = "espa[nñ]ol"
    const val LANG_EN = "english|ingl[eé]s"
    const val ONBOARDING_CONTINUE = "comenzar|continuar|finalizar|guardar|empezar"
    const val HERO_TODAY = "rutina\\s+de\\s+hoy"
    const val HERO_START = "iniciar|entrenar|reanudar|continuar|entreno\\s+libre|resume"
    const val COMPLETE_SET = "^completar\\s+serie$|^complete\\s+set$"
    const val COMPLETE_AND_ADD = "^completar\\s+y\\s+agregar\\s+serie$|^complete\\s+and\\s+add\\s+set$"
    const val SKIP_REST = "saltar\\s+descanso|skip\\s+rest"
    const val REST_OVERLAY = "^descanso$|^rest$"
    const val PRE_START_SHEET = "antes\\s+de\\s+arrancar|before\\s+you\\s+start"
    const val PRE_START_SKIP = "omitir|skip"
    const val WARMUP_ON = "marcar\\s+calentamiento|mark\\s+warmup"
    const val WARMUP_OFF = "quitar\\s+calentamiento|remove\\s+warmup"
    const val ADD_SET = "^\\+\\s*serie$|^serie\\s+extra$|^agregar\\s+serie$|^add\\s+set$"
    const val FAILURE_TOGGLE = "fallo"
    const val NEXT_SET = "serie\\s+siguiente|next\\s+set"
    const val RIR_CHIP_TWO = "rir\\s*2"
    const val FINISH_WORKOUT = "finalizar"
    const val SESSION_SUMMARY = "resumen|volumen\\s+por\\s+m[uú]sculo|series"
    const val SET_LABEL = "^(serie|calent\\.?|warmup)\\s+\\d+\\s+de\\s+\\d+$"
    const val DISCARD = "^descartar$|^discard$"
    const val ACCEPT = "^aceptar$|^accept$"
}
