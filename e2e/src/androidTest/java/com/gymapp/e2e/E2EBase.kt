package com.gymapp.e2e

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/** Hook de reset por fixture (app/src/debug/java/com/gymapp/debug/E2EStateReceiver.kt). */
private const val E2E_RESET_ACTION = "com.gymapp.DEBUG_E2E_SET_STATE"
private const val E2E_RESET_EXTRA = "resetDb"
private const val E2E_RESET_MARKER = "e2e_reset.txt"


/** Selectores ES/EN, portados 1:1 de tools/e2e/adb_e2e_verify.py (SELECTORS). */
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

/** Referencia a un nodo de com.gymapp con su texto/desc/bounds ya resueltos. */
data class Nodo(val obj: UiObject2, val text: String, val desc: String, val bounds: Rect)

/**
 * Base de la suite E2E nativa. La instrumentacion corre en com.gymapp.e2e, asi que
 * `pm clear` y `am force-stop com.gymapp` (casos de persistencia) no matan al test.
 */
@RunWith(AndroidJUnit4::class)
abstract class E2EBase {
    protected val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val device: UiDevice = UiDevice.getInstance(instrumentation)
    protected val pkg: String = "com.gymapp"
    protected val mainActivity: String = "com.gymapp/.MainActivity"

    // --- cache de arbol: una enumeracion por paso (ver nodes()) ---
    private var nodeCache: List<Nodo>? = null
    private var nodeCacheAt = 0L
    private var treeDumps = 0
    private val NODE_CACHE_TTL_MS = 300L

    // --- reset por fixture ---
    private var pristine = false
    private var lastResetAt = 0L

    private fun perf(label: String, since: Long) {
        println("[perf] " + label + ": " + (System.currentTimeMillis() - since) + " ms")
    }

    @get:Rule
    val artifacts: TestWatcher = object : TestWatcher() {
        private var startedAt = 0L

        override fun starting(description: Description) {
            startedAt = System.currentTimeMillis()
            treeDumps = 0
        }

        /** Wall del caso y lecturas del arbol que costo: mide reset + finders sin instrumentar. */
        override fun finished(description: Description) {
            perf("caso " + description.methodName + " (dumps=" + treeDumps + ")", startedAt)
        }

        override fun failed(e: Throwable, description: Description) {
            try {
                // context (no targetContext): el proceso de test corre en com.gymapp.e2e y no
                // puede escribir en el sandbox de com.gymapp, por eso files/fallos nunca existia.
                val dir = File(instrumentation.context.filesDir, "fallos").apply { mkdirs() }
                device.takeScreenshot(File(dir, "${description.methodName}.png"))
                File(dir, "${description.methodName}.txt").writeText(
                    nodes().joinToString("\n") { "${it.text} | ${it.desc} | ${it.bounds}" }
                )
            } catch (_: Throwable) {
            }
        }
    }

    @Before
    fun resetToHome() {
        resetApp()
    }

    // ---------- shell ----------
    protected fun shell(cmd: String): String {
        invalidateNodes()
        pristine = false
        val pfd = instrumentation.uiAutomation.executeShellCommand(cmd)
        return pfd.fileDescriptor.let { fd ->
            java.io.FileInputStream(fd).bufferedReader().use { it.readText() }
        }.also { pfd.close() }
    }

    /**
     * Reset por fixture: el APK de test lleva una DB plantilla ya onboardeada (ES, catalogo
     * sembrado, cero entrenos) y el reset la escribe con dd. Antes se navegaba el onboarding
     * (idioma, telemetria, permiso): 9,5-14,7 s medidos por caso.
     *
     * `pm clear` sigue adelante a proposito: es lo unico que tira las notificaciones vivas, las
     * alarmas pendientes y las SharedPreferences. Medido en API 36: la alarma de
     * RestFinishedReceiver sobrevive a `am force-stop` y el aviso del caso anterior quedaria en
     * el panel, asi que IssueRestAlarmTest pasaria con el estado de la corrida previa.
     */
    protected fun resetApp() {
        if (isAlreadyPristine()) return
        val t0 = System.currentTimeMillis()
        device.wakeUp()
        // El panel de notificaciones queda abierto tras probar alarmas y tapa la app:
        // sin cerrarlo, el reset no ve Home y el caso falla a los ~20 s.
        shell("cmd statusbar collapse")
        shell("wm dismiss-keyguard")
        // pm clear borra la DB: si el dd siguiente falla, la app arranca en onboarding y
        // waitAny(HERO_TODAY) nunca matchea, asi que el reset no puede pasar a medias.
        val cleared = shell("pm clear $pkg")
        if (!cleared.contains("Success", ignoreCase = true)) {
            throw AssertionError("Reset incompleto: 'pm clear $pkg' respondio '" + cleared.trim() + "'")
        }
        resetDbFromFixture()
        shell("pm grant $pkg android.permission.POST_NOTIFICATIONS")
        shell("am start -W -n $mainActivity")
        waitAny(Sel.HERO_TODAY, 25_000)
        lastResetAt = System.currentTimeMillis()
        pristine = true
        perf("reset", t0)
    }

    /**
     * @Before resetea y varios casos vuelven a llamar resetApp() como primer paso del flujo:
     * si no hubo ninguna accion desde el reset, el segundo es el mismo fixture.
     */
    private fun isAlreadyPristine(): Boolean {
        if (!pristine) return false
        if (System.currentTimeMillis() - lastResetAt > 8_000) return false
        if (!isHomeActive()) return false
        perf("reset-skip (ya en fixture)", System.currentTimeMillis())
        return true
    }

    protected fun relaunchApp() {
        shell("am force-stop $pkg")
        sleep(400)
        shell("am start -W -n $mainActivity")
        waitAppWindow()
    }

    protected fun waitAppWindow(timeoutMs: Long = 15_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (shell("dumpsys window windows").contains("com.gymapp/com.gymapp.MainActivity")) return
            sleep(200)
        }
        throw AssertionError("com.gymapp no tiene ventana: no se lee sin ventana")
    }

    /**
     * El dump solo vale si la ventana activa es la app. Si el foco es otro (dialogo del sistema,
     * launcher, otra app), los nodos salen vacios y el artefacto queda en 0 bytes.
     */
    protected fun ensureAppFocused(timeoutMs: Long = 10_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        var last = "?"
        while (System.currentTimeMillis() < deadline) {
            last = runCatching { device.currentPackageName }.getOrDefault("?")
            if (last == pkg) return
            sleep(200)
        }
        throw AssertionError("El foco no es $pkg (es '$last'): se leeria una ventana ajena")
    }

    /** Huella del contenido visible: sirve para verificar que un Back cambio de pantalla. */
    protected fun screenSignature(): Int = allTexts().joinToString("|").hashCode()

    protected fun isSubscreen(): Boolean = anyMatch("^volver$|^back$").isNotEmpty()

    /** Home activo: sin barra Volver (subpantalla) y con la rutina de hoy en la pantalla. */
    protected fun isHomeActive(): Boolean = !isSubscreen() && anyMatch(Sel.HERO_TODAY).isNotEmpty()

    /** La app tiene que estar en foco y exponer contenido antes de leer estado. */
    protected fun waitAppContent(timeoutMs: Long = 10_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val focused = runCatching { device.currentPackageName }.getOrDefault("?")
            if (focused == pkg && allTexts().isNotEmpty()) return
            sleep(200)
        }
        val focus = shell("dumpsys window | grep -m3 -E 'mCurrentFocus|mFocusedApp'").trim()
        throw AssertionError("La app no expuso contenido (foco/vacio). $focus")
    }

    protected fun goHome() {
        ensureAppFocused()
        var backs = 0
        while (backs < 3 && !isHomeActive()) {
            val before = screenSignature()
            if (!tapIfAny(Sel.ACCEPT, 500)) {
                device.pressBack()
                backs++
            }
            sleep(350)
            if (screenSignature() == before && !isHomeActive()) {
                throw AssertionError(
                    "Back no cambio de pantalla y no es Home activo. Visibles: " +
                        allTexts().joinToString("; ")
                )
            }
        }
        if (!isHomeActive()) {
            throw AssertionError(
                "No se llego a Home activo (queda subpantalla o dialogo). Visibles: " +
                    allTexts().joinToString("; ")
            )
        }
    }

    // ---------- lectura ----------
    /**
     * Arbol de com.gymapp cacheado por paso: todas las aserciones del mismo paso leen la misma
     * enumeracion mientras tenga menos de [NODE_CACHE_TTL_MS]. Se sigue enumerando (nunca
     * By.text/Until: la copia cacheada del nodo devuelve 0 con el texto ya en pantalla) y toda
     * accion invalida la cache en [invalidateNodes], asi que un paso nunca mezcla dos arboles.
     */
    protected fun nodes(): List<Nodo> {
        val now = System.currentTimeMillis()
        nodeCache?.let { if (now - nodeCacheAt <= NODE_CACHE_TTL_MS) return it }
        val fresh = device.findObjects(By.pkg(pkg)).mapNotNull { obj ->
            runCatching {
                Nodo(obj, obj.text ?: "", obj.contentDescription ?: "", obj.visibleBounds)
            }.getOrNull()
        }
        nodeCache = fresh
        nodeCacheAt = now
        treeDumps++
        return fresh
    }

    /** Invalida la cache de arbol: obligatorio tras cualquier accion que cambie la pantalla. */
    protected fun invalidateNodes() {
        nodeCache = null
    }

    protected fun allTexts(): List<String> = nodes().flatMap { listOf(it.text, it.desc) }.filter { it.isNotBlank() }

    // ---------- legibilidad (U13) ----------
    protected val uiDensity: Float
        get() = instrumentation.targetContext.resources.displayMetrics.density

    protected fun pxToDp(px: Int): Float = px / uiDensity

    // Navegacion y estado del sistema: pueden tocar el borde sin ser contenido cortado.
    private val navOrSystem = Regex(
        "^\\s*(volver|back|cerrar|close|cancelar|cancel|aceptar|accept|omitir|skip|" +
            "descartar|discard|finalizar|finish|guardar|save|iniciar|start|siguiente|next|" +
            "anterior|previous|men[uú]|menu|ajustes|settings|ejercicios|exercises|buscar|search|" +
            "agregar|add|editar|edit|borrar|delete|m[aá]s|more|expandir|expand|collapse|" +
            "compartir|share|nota|note|estad[ií]sticas|stats|feedback|abrir|open|" +
            "cerrar sesi[oó]n|end session)\\s*$",
        RegexOption.IGNORE_CASE
    )

    /**
     * Audita la legibilidad del arbol vivo. Falla (AssertionError con el detalle) si:
     *  1. el texto tiene ellipsis ("…" o "...") y no se permite (texto libre);
     *  2. el nodo esta apilado por caracter (alto > 1.6 * ancho, p.ej. header 31x243 dp);
     *  3. el bloque de texto desborda (> 35% del alto de pantalla);
     *  4. un nodo de contenido toca el borde lateral de pantalla.
     * Devuelve la lista de problemas (vacia si todo esta ok) y registra el conteo.
     */
    protected fun assertTextsLegible(scope: String, allowEllipsis: Boolean = false): List<String> {
        val visibles = nodes().filter {
            (it.text.isNotBlank() || it.desc.isNotBlank()) && it.bounds.width() > 0 && it.bounds.height() > 0
        }
        val problems = mutableListOf<String>()
        for (n in visibles) {
            val label = n.text.ifBlank { n.desc }
            val wDp = pxToDp(n.bounds.width())
            val hDp = pxToDp(n.bounds.height())
            val where = "\"${label.take(60)}\" ${"%.1f".format(wDp)}x${"%.1f".format(hDp)} dp"
            if (!allowEllipsis && (n.text.contains("…") || n.text.contains("..."))) {
                problems.add("ellipsis: $where")
            }
            // Un glifo suelto (L, X, J de la tira de dias) es angosto por naturaleza; el caso
            // real es una palabra multi-caracter apilada una letra por linea.
            if (label.trim().length > 1 && hDp > 1.6 * wDp) problems.add("apilado: $where")
            if (n.bounds.height() > device.displayHeight * 0.35) problems.add("desbordado: $where")
            val atEdge = n.bounds.left <= 1 || n.bounds.right >= device.displayWidth - 1
            if (atEdge && !navOrSystem.matches(label.trim())) problems.add("borde: $where")
        }
        println("[legible] $scope: ${visibles.size - problems.size} nodos ok")
        if (problems.isNotEmpty()) {
            throw AssertionError(
                "[legible] $scope: ${problems.size} problema(s):\n" + problems.joinToString("\n")
            )
        }
        return problems
    }

    /** Exige que el texto exista en UN solo nodo cuyo texto matchee completo (header, totales). */
    protected fun assertTextUnico(patron: String, scope: String) {
        val re = Regex(patron, RegexOption.IGNORE_CASE)
        val hits = nodes().filter { it.text.trim().isNotEmpty() && re.matches(it.text.trim()) }
        if (hits.size != 1) {
            val seen = hits.joinToString("; ") { "\"${it.text}\" ${it.bounds}" }
            throw AssertionError(
                "[legible] $scope: /$patron/ debe vivir en un solo nodo, hay ${hits.size}: $seen"
            )
        }
        println("[legible] $scope: texto unico \"${hits[0].text}\"")
    }

    /**
     * Huecos muertos (U16): franjas horizontales sin contenido util.
     *
     * Umbrales: minBandDp = 40 y minWidthRatio = 0.30.
     * Justificacion medida: las separaciones legitimas del diseno son 8-16 dp; 40 dp es 2.5x
     * ese maximo, asi que nunca marca un gap de diseno. Una pantalla sana (Home o Ajustes)
     * llena el ancho con tarjetas y filas a ~16 dp entre bloques; el 30% tolera columnas
     * angostas (badges, labels, iconos) que dejan aire lateral legitimo. La captura de
     * Francisco mostro iconos apilados con un hueco lateral/bloque de 100+ dp: 40 dp lo
     * detecta y 30% lo confirma. Si en device aparecen falsos positivos en pantallas
     * correctas, subir minBandDp al hueco medido (la corrida imprime el peor hueco).
     *
     * Ignora status bar, la barra superior y la barra de navegacion inferior, y todo lo que
     * caiga fuera de la ventana. El TopAppBar medido a font_scale 1.3 ocupa 70 dp (franja
     * y=63..247 px); se descartan las franjas con borde inferior dentro de los primeros
     * 96 dp de la ventana (margen para 1.0-1.5) y las que empiezan en los ultimos 96 dp.
     * Las superficies de tarjeta cuentan como ocupadas (ver [surfaces]): hueco muerto es
     * zona sin contenido NI superficie, no el aire interno de una card.
     */
    protected fun assertNoDeadSpace(
        scope: String,
        minBandDp: Double = 40.0,
        minWidthRatio: Double = 0.30,
        // Estado vacio: medido en Historial sin entrenos, 705 dp libres bajo el texto.
        // No hay contenido que llenar, asi que se permite el hueco que llega al fondo.
        allowTrailingEmpty: Boolean = false
    ): List<String> {
        val window = appWindow()
        val all = nodes().filter { it.bounds.width() > 0 && it.bounds.height() > 0 }
        val content = all.filter {
            it.text.isNotBlank() || it.desc.isNotBlank() ||
                runCatching { it.obj.isClickable }.getOrDefault(false)
        }
        val width = (window.right - window.left).coerceAtLeast(1)
        val minBandPx = (minBandDp * uiDensity).toInt()
        val chromePx = (96 * uiDensity).toInt()
        // Solo la ventana completa tiene chrome (TopAppBar/nav bar). Un dialogo trae su
        // propia raiz ajustada al panel: no se le recorta el titulo.
        val fullWindow = window.width() >= device.displayWidth * 0.9 &&
            window.height() >= device.displayHeight * 0.8
        // Una tarjeta/superficie ocupa su rectangulo aunque no tenga texto: sin esto, el aire
        // interno de una card se reportaba como hueco (medido en Home: franjas de 50-67 dp
        // dentro de la hero card). Se excluyen los contenedores estructurales que ocupan todo
        // el ancho (root, LazyColumn): esos no son superficie visible.
        val surfaces = all.filter {
            it.bounds.left > window.left + 1 && it.bounds.right < window.right - 1 &&
                it.bounds.width() < (width * 0.97).toInt() &&
                it.text.isBlank() && it.desc.isBlank() &&
                !runCatching { it.obj.isClickable }.getOrDefault(false)
        }
        val cover = content + surfaces

        // Franjas cortadas por cada borde vertical de nodo: dentro de cada una el solape
        // horizontal es constante, asi que el ancho vacio se mide exacto.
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

        /** Mayor tramo horizontal sin cobertura dentro de [top, bottom]. */
        fun largestEmpty(top: Int, bottom: Int): Int {
            val spans = cover.filter { it.bounds.bottom > top && it.bounds.top < bottom }
                .mapNotNull { n ->
                    val l = maxOf(n.bounds.left, window.left)
                    val r = minOf(n.bounds.right, window.right)
                    if (r > l) l to r else null
                }
                .sortedBy { it.first }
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
                // Una franja que solo tiene texto no clickable es una etiqueta/titulo, no un
                // hueco: encabezado de seccion ("ENTRENAMIENTO", 32% de ancho medido en Ajustes)
                // y titulo de dialogo ("Agregar Ejercicio", 62% medido en el picker).
                val labels = content.filter { it.bounds.bottom > runTop && it.bounds.top < runBottom }
                val labelBand = labels.isNotEmpty() && labels.all {
                    it.text.isNotBlank() && !runCatching { it.obj.isClickable }.getOrDefault(false)
                }
                // Se mide el MAYOR tramo vacio de la franja, no la suma de huecos: el aire
                // entre un titulo a la izquierda y una pill a la derecha (medido 28% en
                // Ejercicios) es reparto, no un bloque muerto de un solo lado.
                // Fila de accion alineada a la derecha (boton "Cerrar" del detalle, medido
                // 96 dp de alto y 69% libre a la izquierda): el aire a la izquierda es diseno.
                val inBand = content.filter { it.bounds.bottom > runTop && it.bounds.top < runBottom }
                val rightAction = inBand.isNotEmpty() &&
                    inBand.all { it.bounds.centerX() >= window.left + width * 0.5 } &&
                    inBand.any { runCatching { it.obj.isClickable }.getOrDefault(false) }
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
            // Chrome de navegacion, no hueco muerto (TopAppBar 70 dp medido; margen 96 dp).
            if (fullWindow && (bottom <= window.top + chromePx || top >= window.bottom - chromePx)) {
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
            } else {
                flush()
            }
        }
        flush()

        val bands = holes.filter { it.bottom - it.top >= minBandPx }
        val worst = bands.maxByOrNull { it.bottom - it.top }
        val worstDp = worst?.let { pxToDp(it.bottom - it.top) } ?: 0f
        println(
            "[deadspace] $scope: ${bands.size} franjas, peor hueco " +
                "%.1f".format(worstDp) + " dp (y=" + (worst?.top ?: 0) + ")"
        )
        if (bands.isNotEmpty()) {
            val detail = bands.joinToString("\n") {
                "  " + "%.1f".format(pxToDp(it.bottom - it.top)) + " dp (y=" +
                    it.top + ".." + it.bottom + "), vacio lateral " +
                    "%.0f".format(it.frac * 100) + "%"
            }
            throw AssertionError("[deadspace] $scope: ${bands.size} hueco(s) muerto(s):\n$detail")
        }
        return bands.map {
            "%.1f".format(pxToDp(it.bottom - it.top)) + " dp (y=" + it.top + ")"
        }
    }

    /** Ventana util de la app: su raiz mas ancha, recortada por status bar y nav bar. */
    private fun appWindow(): Rect {
        val res = instrumentation.targetContext.resources
        fun dimen(name: String): Int {
            val id = res.getIdentifier(name, "dimen", "android")
            return if (id != 0) res.getDimensionPixelSize(id) else 0
        }
        val full = Rect(0, 0, device.displayWidth, device.displayHeight)
        val safe = Rect(0, dimen("status_bar_height"), device.displayWidth, device.displayHeight - dimen("navigation_bar_height"))
        // La raiz de la ventana activa: en un dialogo es el panel [120,379][960,2020]
        // medido en Ejercicios/detalle, no la pantalla completa.
        val root = nodes().filter { it.bounds.width() > 0 && it.bounds.height() > 0 }
            .maxByOrNull { it.bounds.width().toLong() * it.bounds.height() }?.bounds
        val out = Rect(root ?: full)
        if (!out.intersect(safe)) return safe
        return out
    }
    /** Unico lugar donde se traduce un patron a By.text/By.desc. By.* matchea el texto
     *  completo, asi que un patron no anclado se envuelve para conservar re.search.
     *  Si el patron ya viene anclado (^...$), se respeta tal cual. */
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

    protected fun patternFor(re: String): java.util.regex.Pattern {
        // By.text/By.desc matchean el texto completo. Si TODAS las ramas de primer nivel estan
        // ancladas (^...$), se respeta el patron; si no, se envuelve para conservar re.search.
        // Un patron mixto como "^guardar$|guardar rutina|guardar" no puede quedar anclado.
        val allAnchored = topLevelBranches(re).all {
            it.trim().startsWith("^") && it.trim().endsWith("$")
        }
        val body = if (allAnchored) re else ".*?(?:$re).*"
        return java.util.regex.Pattern.compile(
            body,
            java.util.regex.Pattern.CASE_INSENSITIVE or java.util.regex.Pattern.DOTALL
        )
    }

    protected fun anyMatch(re: String): List<Nodo> {
        // Enumera y compara en proceso: los selectores By.text/By.desc matchean contra la copia
        // cacheada del nodo y devuelven 0 aunque el label nuevo ya este en pantalla (medido:
        // nodo con "Calent. 1 de 1" enumerado y By.text anclado en 0 durante 20 s).
        val pattern = patternFor(re)
        return nodes().filter { pattern.matcher(it.text).matches() || pattern.matcher(it.desc).matches() }
            .distinctBy { it.bounds.toString() + "|" + it.text + "|" + it.desc }
    }

    /**
     * Busca el patron en TODAS las ventanas: los dialogos del sistema (permiso de
     * notificaciones, "no responde") no son de com.gymapp y [anyMatch] filtra por paquete.
     * Usa los matchers de UiAutomator, que alcanzan esas ventanas.
     */
    protected fun anyMatchGlobal(re: String): List<Nodo> {
        val pattern = patternFor(re)
        val hits = device.findObjects(By.text(pattern)) + device.findObjects(By.desc(pattern))
        return hits.mapNotNull { obj ->
            runCatching { Nodo(obj, obj.text ?: "", obj.contentDescription ?: "", obj.visibleBounds) }.getOrNull()
        }.distinctBy { it.bounds.toString() + "|" + it.text + "|" + it.desc }
    }

    protected fun hasAny(re: String, timeoutMs: Long = 0): Boolean = waitForAny(re, timeoutMs) != null

    protected fun waitForAny(re: String, timeoutMs: Long = 8_000): Nodo? {
        // Poll sobre el arbol enumerado: Until.findObject/By.text matchean contra la copia
        // cacheada del nodo y pueden no ver un texto nuevo durante decenas de segundos (medido:
        // "Calent. 1 de 1" en pantalla y el finder sin verlo 20 s).
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            anyMatch(re).firstOrNull()?.let { return it }
            if (System.currentTimeMillis() >= deadline) return null
            sleep(200)
        }
    }

    protected fun waitAny(re: String, timeoutMs: Long = 8_000): Nodo = requireAny(re, timeoutMs)

    protected fun requireAny(re: String, timeoutMs: Long = 8_000, what: String = re): Nodo =
        waitForAny(re, timeoutMs) ?: throw AssertionError("No aparecio /$what/ en ${timeoutMs}ms")

    // ---------- acciones ----------
    protected fun tapAny(re: String, timeoutMs: Long = 8_000): Nodo {
        val nodo = requireAny(re, timeoutMs)
        tapResilient(nodo, re)
        return nodo
    }

    protected fun tapIfAny(re: String, timeoutMs: Long = 0): Boolean {
        val nodo = waitForAny(re, timeoutMs) ?: return false
        runCatching { clickableTargetOf(nodo.obj).click() }
        sleep(250)
        return true
    }

    /** Sube hasta el ancestro clickable: tocar un hijo (texto/icono) no dispara el onClick. */
    protected fun clickableTargetOf(obj: androidx.test.uiautomator.UiObject2): androidx.test.uiautomator.UiObject2 {
        var current = obj
        var hops = 0
        while (!current.isClickable && hops < 5) {
            current = current.parent ?: break
            hops++
        }
        return current
    }

    protected fun tap(nodo: Nodo) {
        tapResilient(nodo, null)
    }

    /**
     * Hallazgo P0 del gate: entre leer un nodo y tocarlo el arbol puede recomponerse y el
     * toque cae en otro control. Antes de tocar se re-enumera y se exige el mismo texto/desc
     * (o, sin texto, el mismo bounds ±2 dp). Si desaparecio, se re-lee por el patron y se
     * toca ese nodo; si tampoco existe, no se toca nada.
     */
    private fun tapResilient(nodo: Nodo, re: String?) {
        val fresh = freshNodeFor(nodo) ?: run {
            val pattern = re ?: java.util.regex.Pattern.quote(nodo.text.ifBlank { nodo.desc })
            anyMatch(pattern).minByOrNull { dist2(it.bounds, nodo.bounds) }
        } ?: throw AssertionError(
            "El nodo \"${nodo.text.ifBlank { nodo.desc }}\" ya no esta en pantalla: no se toca a ciegas"
        )
        clickableTargetOf(fresh.obj).click()
        sleep(250)
    }

    private fun freshNodeFor(nodo: Nodo): Nodo? {
        val fresh = nodes()
        if (nodo.text.isBlank() && nodo.desc.isBlank()) {
            return fresh.filter { boundsNear(it.bounds, nodo.bounds, tapTolerancePx) }
                .minByOrNull { dist2(it.bounds, nodo.bounds) }
        }
        return fresh.filter { it.text == nodo.text && it.desc == nodo.desc }
            .minByOrNull { dist2(it.bounds, nodo.bounds) }
    }

    private val tapTolerancePx: Int get() = (2 * uiDensity).roundToInt()

    private fun boundsNear(a: Rect, b: Rect, tolerance: Int): Boolean =
        abs(a.left - b.left) <= tolerance && abs(a.top - b.top) <= tolerance &&
            abs(a.right - b.right) <= tolerance && abs(a.bottom - b.bottom) <= tolerance

    private fun dist2(a: Rect, b: Rect): Long {
        val dx = (a.centerX() - b.centerX()).toLong()
        val dy = (a.centerY() - b.centerY()).toLong()
        return dx * dx + dy * dy
    }

    protected fun swipeUp() {
        invalidateNodes()
        device.swipe(
            device.displayWidth / 2, (device.displayHeight * 0.78).toInt(),
            device.displayWidth / 2, (device.displayHeight * 0.25).toInt(), 30
        )
    }

    protected fun typeText(value: String) {
        // Escritura directa por accesibilidad: cero shell("input ...").
        val focused = device.wait(androidx.test.uiautomator.Until.findObject(By.focused(true)), 3_000)
            ?: throw AssertionError("No hay campo enfocado para escribir '$value'")
        focused.text = value
        invalidateNodes()
        pristine = false
    }

    protected fun sleep(ms: Long) {
        invalidateNodes()
        Thread.sleep(ms)
    }

    // ---------- base de datos de la app ----------
    /** Copia databases/gymapp.db (+wal/-shm) al cache del APK de test para consultarla. */
    protected fun copyAppDb(): File {
        val out = File(instrumentation.targetContext.cacheDir, "gymapp.db")
        listOf("", "-wal", "-shm").forEach { suffix ->
            val pfd = instrumentation.uiAutomation.executeShellCommand("run-as $pkg cat databases/gymapp.db$suffix")
            java.io.FileInputStream(pfd.fileDescriptor).use { input ->
                java.io.FileOutputStream(File(out.path + suffix)).use { output -> input.copyTo(output) }
            }
            pfd.close()
        }
        return out
    }

    /**
     * Una sola copia de la DB por muestra: [copyAppDb] cuesta 3 `run-as cat` (~70 ms cada uno),
     * asi que las queries de un mismo paso comparten copia en vez de copiar por query.
     */
    protected fun <T> withAppDb(block: (android.database.sqlite.SQLiteDatabase) -> T): T =
        android.database.sqlite.SQLiteDatabase
            .openDatabase(copyAppDb().path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
            .use(block)

    protected fun dbQueryInt(sql: String, fallback: Int = 0): Int = runCatching {
        withAppDb { db -> db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getInt(0) else fallback } }
    }.getOrDefault(fallback)

    protected fun dbQueryString(sql: String, fallback: String = ""): String = runCatching {
        withAppDb { db -> db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getString(0) ?: fallback else fallback } }
    }.getOrDefault(fallback)

    protected fun dbQueryFloat(sql: String, fallback: Float = 0f): Float = runCatching {
        withAppDb { db -> db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getFloat(0) else fallback } }
    }.getOrDefault(fallback)

    // ---------- reset por fixture ----------
    /**
     * Reset de la DB por fixture: la app (hook de debug, src/debug) copia su asset
     * e2e_fixture.db sobre databases/gymapp.db y deja un marcador con el resultado.
     *
     * Por que el hook y no el test: el shell de UiAutomation no interpreta comillas, pipes ni
     * redirecciones (medido: `run-as pkg sh -c 'echo hola'` devuelve vacio y `run-as pkg echo
     * hola` funciona), y `executeShellCommandRw` + dd tira EBADF, asi que mandar 156 KB de
     * bytes desde la instrumentacion no era viable.
     */
    private fun resetDbFromFixture() {
        val t0 = System.currentTimeMillis()
        shell(
            "am broadcast -a " + E2E_RESET_ACTION + " -n $pkg/com.gymapp.debug.E2EStateReceiver" +
                " --ez " + E2E_RESET_EXTRA + " true"
        )
        // El marcador lo escribe la app despues del rename atomico: su presencia (con el dia de
        // hoy) es la prueba de que el reset corrio entero, sin abrir la DB desde el test.
        val today = java.time.LocalDate.now().toEpochDay()
        val deadline = System.currentTimeMillis() + 6_000
        var marker = ""
        while (System.currentTimeMillis() < deadline) {
            marker = shell("run-as $pkg cat files/" + E2E_RESET_MARKER).trim()
            if (marker.isNotBlank()) break
            sleep(50)
        }
        if (marker.isBlank()) {
            throw AssertionError("La app no dejo marcador de reset (" + E2E_RESET_MARKER + "): el hook no corrio")
        }
        if (marker.startsWith("err")) {
            throw AssertionError("El hook de reset fallo: " + marker)
        }
        val parts = marker.split(" ")
        val bytes = parts.getOrNull(1)?.toIntOrNull() ?: -1
        val day = parts.getOrNull(2)?.toLongOrNull() ?: Long.MIN_VALUE
        if (bytes <= 0 || day != today) {
            throw AssertionError("Marcador de reset invalido ('" + marker + "'): esperaba bytes>0 y dia " + today)
        }
        perf("  reset db (hook)", t0)
    }

    // ---------- estados de la app ----------
    /** Tras tocar el CTA: resuelve la hoja "Antes de arrancar" y espera la card de sesion. */
    protected fun awaitWorkoutCard(timeoutMs: Long = 15_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val hit = anyMatch(Sel.PRE_START_SHEET).firstOrNull()
            if (hit != null) {
                tapIfAny(Sel.PRE_START_SKIP, 3_000)
                continue
            }
            if (anyMatch(Sel.COMPLETE_SET).isNotEmpty()) return
            sleep(250)
        }
        requireAny(Sel.COMPLETE_SET, 5_000, "completar serie")
    }

    /** Label de serie estable (mismo valor en dos lecturas) o falla con el estado actual. */
    protected fun stableCardLabel(timeoutMs: Long = 6_000): String {
        var prev = ""
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val label = anyMatch(Sel.SET_LABEL).firstOrNull()?.let { it.text.ifBlank { it.desc } } ?: ""
            if (label.isNotBlank() && label.equals(prev, true)) return label
            prev = label
            sleep(250)
        }
        throw AssertionError("Card sin label de serie estable. Estado: ${allTexts().joinToString("; ")}")
    }

    protected fun skipRestIfAny(): Boolean {
        if (anyMatch(Sel.SKIP_REST).isEmpty() && anyMatch(Sel.REST_OVERLAY).isEmpty()) return false
        tapIfAny(Sel.SKIP_REST, 3_000)
        sleep(300)
        return true
    }
}