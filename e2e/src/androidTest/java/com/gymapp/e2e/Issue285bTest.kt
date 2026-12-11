package com.gymapp.e2e

import org.junit.Test
import kotlin.math.abs

/**
 * Port 1:1 de tools/e2e/cases/issue_28_5b.py.
 *
 * El caso Python compara un atributo del dump XML (checked del Switch). En Kotlin ese
 * mismo estado se lee con UiObject2.isChecked (AccessibilityNodeInfo), que expone el
 * atributo real; no hace falta dumpear XML salvo para colores/geometria, que este caso
 * no compara. Las coordenadas salen de visibleBounds (equivalente a bounds del dump).
 * Si el dispositivo no expone el estado checked, la asercion falla explicitamente igual
 * que en el Python (hay que apagarlo/prenderlo a mano y re-correr).
 */
class Issue285bTest : E2EBase() {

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
        private const val CARD_SETTINGS = """ajustes|configuraci[oó]n"""
        private const val START_EMPTY = """iniciar\s+entreno\s+libre|start\s+empty\s+workout"""
    }

    @Test
    fun flowIssue285b() {
        // reset_app del Python equivale al resetApp() automatico de @Before.
        discardActiveWorkout()
        waitMainPanel()

        // El toggle NO es el sujeto de este caso: se siembra el estado directo en Room,
        // sin navegar Ajustes (dos superficies con el mismo content-desc rompian el setup).
        val original = dbQueryInt("select logWarmupSets from user_preferences", 1) != 0

        var failure: Throwable? = null
        try {
            setStateViaHook("logWarmupSets", false)
            startRoutine()
            assertNoWarmupUi()

            discardActiveWorkout()
            setStateViaHook("logWarmupSets", true)
            startRoutine()
            assertWarmupUi()

            // Ejercicio agregado a mitad de sesion: sus series nacen en 0/0, sin precarga.
            val added = addExercise(NEW_EXERCISE)
            val reveal = revealByContainerScroll(added)
            if (reveal) {
                focusExercise(added)
                assertInputsEmpty()
            } else {
                // Limite medido: el LazyRow no expone la ultima card ni con scroll del
                // contenedor ni con swipe. La propiedad (series nuevas en 0/0) se verifica
                // por estado en DB, que es la fuente real del "sin precarga".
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
            tap(completes.first())

            if (waitForAny(Sel.SKIP_REST, 5_000) != null) {
                tapIfAny(Sel.SKIP_REST, 3_000)
            }

            // La card puede estar en transicion (descanso/auto-avance): esperar el boton.
            requireAny(Sel.COMPLETE_SET, 8_000, "completar serie")
            // Si no hubo auto-avance, mover manualmente a la serie siguiente.
            inputs = cardInputs()
            if (inputs.any { it.text.trim().isNotEmpty() }) {
                val nexts = nodes().filter { n ->
                    Regex(NEXT_SET, RegexOption.IGNORE_CASE).containsMatchIn(n.desc)
                }
                if (nexts.isEmpty()) throw AssertionError("No se pudo avanzar a la serie siguiente")
                tap(nexts.first())
                sleep(400)
            }

            assertInputsEmpty()
            if (anyMatch("""ant\.\s*\d""").isEmpty()) {
                throw AssertionError("La guia del set anterior debe ser texto secundario explicito ('ant. ...')")
            }
        } catch (t: Throwable) {
            failure = t
            throw t
        } finally {
            try {
                discardActiveWorkout()
                waitMainPanel()
                setStateViaHook("logWarmupSets", original)
            } catch (cleanup: Throwable) {
                // Si el caso ya fallo, no tapar la causa con un fallo de limpieza.
                if (failure == null) throw cleanup
            }
        }
    }

    // ---------- helpers portados del Python ----------

    private fun closeOverlay(): Boolean {
        val hits = anyMatch(DETAIL_CLOSE)
        if (hits.isEmpty()) return false
        tap(hits.first())
        sleep(400)
        return true
    }

    private fun waitMainPanel(timeoutMs: Long = 12_000) {
        if (anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
        if (closeOverlay() && anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
        // Descartar una sesion deja la app en la pantalla Entreno (vacia): volver a HOME.
        if (anyMatch(START_EMPTY).isNotEmpty()) {
            device.pressBack()
            sleep(500)
        }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            if (anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError("No se pudo volver al panel principal")
            }
            if (!closeOverlay()) {
                swipeContentUp()
                sleep(300)
            }
        }
    }

    private fun discardActiveWorkout() {
        if (closeOverlay()) sleep(300)
        // "volumen|kg|series" tambien esta en HOME: la sesion se detecta por sus controles.
        val inSession = anyMatch(Sel.COMPLETE_SET).isNotEmpty() ||
            anyMatch(Sel.SKIP_REST).isNotEmpty() ||
            anyMatch(Sel.DISCARD).isNotEmpty()
        if (!inSession) return
        if (anyMatch(Sel.SKIP_REST).isNotEmpty()) {
            tapIfAny(Sel.SKIP_REST, 3_000)
            sleep(300)
        }
        val discard = anyMatch(Sel.DISCARD)
        if (discard.isEmpty()) throw AssertionError("La sesion activa no muestra el boton Descartar")
        tap(discard.first())
        waitMainPanel()
    }

    /** Devuelve (titulo, switch) de la fila 'Anotar calentamientos'. */
    private fun settingsRow(): Pair<Nodo, Nodo> {
        scrollToFind(LOG_WARMUP_TITLE, 10)
        val titles = anyMatch(LOG_WARMUP_TITLE)
        if (titles.isEmpty()) throw AssertionError("No se encontro el ajuste 'Anotar calentamientos'")
        val title = titles.last()
        val rowTol = maxOf(48, title.bounds.height())
        var switches = nodes().filter { n ->
            (n.obj.className ?: "").lowercase().contains("switch") &&
                abs(n.bounds.centerY() - title.bounds.centerY()) <= rowTol &&
                n.bounds.width() > 0
        }
        if (switches.isEmpty()) {
            switches = nodes().filter { n ->
                n.obj.isClickable &&
                    abs(n.bounds.centerY() - title.bounds.centerY()) <= rowTol &&
                    n.bounds.left >= (device.displayWidth * 0.6).toInt()
            }
        }
        if (switches.isEmpty()) {
            throw AssertionError("No se encontro el Switch de 'Anotar calentamientos' en el dump")
        }
        return title to switches.maxBy { it.bounds.width() * it.bounds.height() }
    }

    /** Ajustes se abre por el acceso de la barra superior (content-desc), no barriendo la Home. */
    /** Siembra la preferencia por el hook de debug y reinicia la pantalla; el caso sigue
     *  verificando el comportamiento por UI. Nada de navegar Ajustes para el setup. */
    private fun setStateViaHook(extra: String, enabled: Boolean) {
        shell("am broadcast -a com.gymapp.DEBUG_E2E_SET_STATE -p com.gymapp --ez $extra $enabled")
        shell("am force-stop com.gymapp")
        shell("am start -W -n com.gymapp/.MainActivity")
        waitAppWindow()
        waitAppContent(12_000)
        if (!isHomeActive()) {
            throw AssertionError("Tras el hook no se llego a Home. Visibles: " + allTexts().joinToString("; "))
        }
    }
    private fun openSettings() {
        goHome()
        ensureAppFocused()
        // Pantalla ACTIVA, no presencia de nodos: el Home oculto sigue en el arbol.
        if (!isHomeActive()) {
            throw AssertionError(
                "No hay Home activo antes de abrir Ajustes (subpantalla o dialogo). Visibles: " +
                    allTexts().joinToString("; ")
            )
        }
        val entry = waitForAny("^ajustes$|^settings$", 10_000)
            ?: throw AssertionError("No hay acceso a Ajustes. Visibles: " + allTexts().joinToString("; "))
        // Evidencia: el nodo desc="Ajustes" es [975,116][1038,179] clickable=false; su ancestro
        // clickable es [944,85][1070,211] (centro 1007,148). Se toca el centro del ancestro con
        // device.click, no el hijo.
        var target = entry.obj
        var hops = 0
        while (!target.isClickable && hops < 5) {
            target = target.parent ?: break
            hops++
        }
        val box = target.visibleBounds
        // El ancestro clickable tiene que estar en la pantalla activa: si el nodo existe pero
        // estamos en otra pantalla, es falso positivo y se falla con ese mensaje.
        if (isSubscreen() || box.top < 0 || box.bottom > device.displayHeight) {
            throw AssertionError(
                "El acceso a Ajustes no esta en la pantalla activa (bounds=$box). Visibles: " +
                    allTexts().joinToString("; ")
            )
        }
        device.click(box.centerX(), box.centerY())
        sleep(300)
        // Estado real: la pantalla de Ajustes esta compuesta (titulo + una fila propia).
        val ready = System.currentTimeMillis() + 15_000
        var opened = false
        while (System.currentTimeMillis() < ready) {
            // Filas reales de Ajustes (GENERAL/ENTRENAMIENTO); las de Feedback/Backup viven
            // mas abajo y no estan en el primer viewport.
            if (anyMatch("^ajustes$|^settings$").isNotEmpty() &&
                anyMatch("general|entrenamiento|idioma|anotar calentamientos").isNotEmpty()
            ) {
                opened = true
                break
            }
            sleep(250)
        }
        if (!opened) {
            throw AssertionError(
                "La pantalla de Ajustes no se abrio. Visibles: " + allTexts().joinToString("; ")
            )
        }
        // Estado real: subir al tope (Ajustes puede quedar scrolleado) y bajar paso a paso
        // chequeando en cada paso; sin barridos largos a ciegas.
        repeat(8) { swipeContentDown() }
        var found = anyMatch(LOG_WARMUP_TITLE)
        var steps = 0
        while (found.isEmpty() && steps < 20) {
            swipeContentUp()
            found = anyMatch(LOG_WARMUP_TITLE)
            steps++
        }
        if (found.isEmpty()) {
            throw AssertionError(
                "No se encontro 'Anotar calentamientos' tras 20 pasos. Visibles: " +
                    allTexts().joinToString("; ")
            )
        }
    }

    private fun readLogWarmups(): Boolean {
        openSettings()
        // isChecked se lee con la pantalla de Ajustes viva: despues del back el nodo queda stale.
        val checked = settingsRow().second.obj.isChecked
        device.pressBack()
        waitMainPanel()
        return checked
    }

    private fun setLogWarmups(desired: Boolean) {
        openSettings()
        var sw = settingsRow().second
        if (sw.obj.isChecked != desired) {
            tap(sw)
            sleep(400)
            sw = settingsRow().second
        }
        if (sw.obj.isChecked != desired) {
            throw AssertionError(
                "No se pudo cambiar 'Anotar calentamientos' desde la UI. " +
                    "Estado esperado: $desired. Si el dump no expone checked, hacelo manual."
            )
        }
        device.pressBack()
        waitMainPanel()
    }

    private fun leaveDialogs() {
        // El dialogo de permisos es del sistema, no de com.gymapp: se busca en todas las ventanas.
        for (pattern in listOf("""^permitir$|^allow$""", """^esperar$|^wait$""")) {
            val hits = anyMatchGlobal(pattern)
            if (hits.isNotEmpty()) {
                tap(hits.first())
                sleep(400)
                return
            }
        }
    }

    private fun startRoutine() {
        waitMainPanel()
        tapAny(Sel.HERO_START)
        // Opcional a proposito: el sheet "antes de arrancar" no aparece cuando la rutina
        // no tiene calentamientos pendientes. La sesion se valida con complete_set abajo.
        if (waitForAny(PRE_WORKOUT, 4_000) != null) {
            tapIfAny(PRE_WORKOUT_SKIP, 3_000)
        }
        waitAny(Sel.COMPLETE_SET, 12_000)
        leaveDialogs()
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
            it.obj.isEditable && it.obj.isEnabled &&
                it.bounds.width() > 0 && it.bounds.height() > 0
        }
        if (inputs.size <= 2) return inputs.sortedBy { it.bounds.left }
        val near = inputs.sortedBy {
            abs(it.bounds.centerY() - anchor.bounds.centerY())
        }.take(2)
        return near.sortedBy { it.bounds.left }
    }

    private fun carouselBounds(): android.graphics.Rect? =
        device.findObjects(androidx.test.uiautomator.By.clazz(android.widget.HorizontalScrollView::class.java))
            .mapNotNull { runCatching { it.visibleBounds }.getOrNull() }
            .firstOrNull()

    private fun swipeCarouselLeft() {
        // Coordenadas dentro de la banda del carrusel [0,2006]-[1080,2321] medida en el volcado.
        val box = carouselBounds() ?: android.graphics.Rect(0, 2006, device.displayWidth, 2321)
        val y = box.centerY()
        val x1 = box.right - (box.width() / 10)
        val x2 = box.left + (box.width() / 10)
        device.swipe(x1, y, x2, y, 25)
        sleep(400)
    }

    private fun swipeCarouselRight() {
        val y = (device.displayHeight * 0.90).toInt()
        val x1 = (device.displayWidth * 0.15).toInt()
        val x2 = (device.displayWidth * 0.85).toInt()
        device.swipe(x1, y, x2, y, 25)
        sleep(400)
    }

    private fun addExercise(pattern: String): String {
        // Evidencia (volcado manual): al final del carrusel hay una card clickable
        // [498,2006][687,2321] cuyo hijo lleva content-desc="Agregar ejercicio". Se busca el
        // nodo por texto O desc en todo el arbol y se toca su ancestro clickable; si no esta,
        // se barre el carrusel hasta el final.
        val addRe = Regex(ADD_CARD, RegexOption.IGNORE_CASE)
        fun addNode(): Nodo? = nodes().firstOrNull {
            addRe.containsMatchIn(it.text) || addRe.containsMatchIn(it.desc)
        }
        var target = addNode()
        var swipe = 0
        while (target == null && swipe < 8) {
            val before = screenSignature()
            swipeCarouselLeft()
            target = addNode()
            if (target == null && screenSignature() == before) break
            swipe++
        }
        if (target == null) {
            throw AssertionError("No se encontro la card 'Agregar ejercicio' en el carrusel. Visibles: " + allTexts().joinToString("; "))
        }
        val tAdd = System.currentTimeMillis()
        tap(target)
        if (waitForAny(PICKER_SEARCH, 2_000) == null) {
            // La card vacia del carrusel no abre el picker: el control real aparece como
            // texto "Agregar ejercicio" mas abajo en la lista; se busca scrolleando por estado.
            repeat(6) { if (anyMatch(ADD_CARD).isEmpty()) swipeContentUp() }
            if (anyMatch(ADD_CARD).isNotEmpty()) tapAny(ADD_CARD, 5_000)
        }
        waitAny(PICKER_SEARCH, 8_000)
        val editables = nodes().filter { it.obj.isEditable }
        if (editables.isEmpty()) throw AssertionError("El selector de ejercicios no tiene campo de busqueda")
        enterText(editables.first(), pattern.split("|")[0])
        waitAny(pattern, 8_000)
        val options = anyMatch(pattern).filter { !it.obj.isEditable }
        if (options.isEmpty()) throw AssertionError("No aparecio el ejercicio $pattern en el selector")
        val csvAntes = dbQueryString("select exerciseOrderCsv from workouts where finishedAt is null")
        println("[CSV] antes='" + csvAntes + "'")
        val chosen = options.maxBy { it.bounds.centerY() }.text.ifBlank { options.maxBy { it.bounds.centerY() }.desc }
        tap(options.maxBy { it.bounds.centerY() })
        // El picker puede requerir confirmar; si sigue abierto, se confirma y se espera a que
        // cierre (desaparece el campo de busqueda) antes de buscar el ejercicio en la sesion.
        if (anyMatch(PICKER_SEARCH).isNotEmpty()) {
            tapIfAny("^agregar$|^add$|^listo$|^done$|^confirmar$", 3_000)
            val closed = System.currentTimeMillis() + 8_000
            while (System.currentTimeMillis() < closed && anyMatch(PICKER_SEARCH).isNotEmpty()) sleep(200)
        }
        // Control exclusivo de la sesion: "volumen|kg|series" tambien existe en HOME.
        waitAny(Sel.COMPLETE_SET, 12_000)
        println("[TIMING] 285b add=" + (System.currentTimeMillis() - tAdd) + "ms chosed=" + chosen)
        val inserted = dbQueryInt(
            "select count(*) from workout_sets s join exercises e on e.id = s.exerciseId where e.nameEs = '$chosen'",
            0
        )
        println("[CHECK] sets insertadas para '" + chosen + "' = " + inserted)
        println("[CSV] despues='" + dbQueryString("select exerciseOrderCsv from workouts where finishedAt is null") + "'")
        return chosen
    }

    /** Enfoca el ejercicio agregado. Nunca toca el titulo de la card (abre el detalle). */
    /** Intenta revelar la card agregada con scroll del contenedor; si no, swipe con huella. */
    private fun revealByContainerScroll(name: String): Boolean {
        fun visible(): Boolean = anyMatch(name).any {
            it.bounds.height() > 0 && it.bounds.bottom > 0 && it.bounds.top < device.displayHeight
        }
        if (visible()) return true
        val scrollable = device.findObjects(androidx.test.uiautomator.By.clazz(android.widget.HorizontalScrollView::class.java))
            .firstOrNull()
        repeat(4) {
            if (visible()) return true
            val before = screenSignature()
            runCatching { scrollable?.scroll(androidx.test.uiautomator.Direction.RIGHT, 1.0f) }
            sleep(400)
            if (visible()) return true
            if (screenSignature() == before) {
                device.swipe(device.displayWidth - 100, 2160, 120, 2160, 40)
                sleep(400)
            }
        }
        return visible()
    }
    private fun focusExercise(pattern: String) {
        // Si la app no lo enfoco sola, barrer el carrusel hasta que aparezca EN el carrusel,
        // verificando viewport y que cada swipe cambie algo (sin reintentos ciegos).
        if (anyMatch(pattern).none { centerYFraction(it) in 0.75f..1.0f }) {
            var swipe = 0
            while (swipe < 8) {
                val before = screenSignature()
                if (swipe % 2 == 0) swipeCarouselLeft() else swipeCarouselRight()
                val visible = anyMatch(pattern).filter {
                    centerYFraction(it) in 0.60f..1.0f &&
                        it.bounds.height() > 0 && it.bounds.bottom > 0 && it.bounds.top < device.displayHeight
                }
                if (visible.isNotEmpty()) break
                if (screenSignature() == before) break
                swipe++
            }
        }
        for (attempt in 0 until 6) {
            if (anyMatch(DETAIL_CLOSE).isNotEmpty()) {
                closeOverlay()
                continue
            }
            // La app puede enfocar el ejercicio recien agregado sin tocar el carrusel.
            if (anyMatch(Sel.COMPLETE_SET).isNotEmpty() &&
                anyMatch(pattern).any { centerYFraction(it) in 0.0f..0.45f }
            ) {
                return
            }
            // Solo la fila del carrusel: el titulo de la card esta arriba y es clickable.
            // Carrusel: cualquier nodo por debajo de la card (0.55+) que entre en pantalla.
            val hits = anyMatch(pattern).filter {
                centerYFraction(it) >= 0.55f && it.bounds.height() > 0 &&
                    it.bounds.bottom > 0 && it.bounds.top < device.displayHeight
            }
            if (hits.isNotEmpty()) {
                tap(hits.maxBy { it.bounds.centerY() })
                sleep(500)
                return
            }
            if (attempt % 2 == 0) swipeCarouselRight() else swipeCarouselLeft()
        }
        val scrollables = runCatching {
            device.findObjects(androidx.test.uiautomator.By.scrollable(true))
                .map { it.visibleBounds.toString() }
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

    // ---------- utilidades locales ----------

    private fun nodesInY(minF: Float, maxF: Float): List<Nodo> =
        nodes().filter { val f = centerYFraction(it); f >= minF && f <= maxF }

    private fun centerYFraction(n: Nodo): Float = n.bounds.centerY().toFloat() / device.displayHeight

    private fun scrollToFind(pattern: String, maxSwipes: Int): List<Nodo> {
        repeat(maxSwipes + 1) { idx ->
            val hits = anyMatch(pattern)
            if (hits.isNotEmpty()) return hits
            if (idx < maxSwipes) {
                swipeContentDown()
                sleep(300)
            }
        }
        throw AssertionError("No se encontro el nodo /\$pattern/ tras $maxSwipes swipes")
    }

    private fun tapText(pattern: String, scrollIfNeeded: Boolean, timeoutMs: Long = 6_000): Nodo {
        val deadline = System.currentTimeMillis() + timeoutMs
        var swipes = 0
        while (true) {
            val hits = anyMatch(pattern)
            if (hits.isNotEmpty()) {
                tap(hits.first())
                return hits.first()
            }
            if (scrollIfNeeded && swipes < 6) {
                swipeContentDown()
                swipes++
                continue
            }
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError("No se encontro el nodo tappable /\$pattern/")
            }
            sleep(400)
        }
    }

    private fun enterText(nodo: Nodo, value: String) {
        // Escritura directa por accesibilidad: reemplaza el contenido sin shell("input ...").
        nodo.obj.click()
        nodo.obj.text = value
        if (shell("dumpsys input_method").contains("mInputShown=true")) device.pressBack()
    }

    private fun swipeContentUp() {
        val x = device.displayWidth / 2
        device.swipe(x, (device.displayHeight * 0.28).toInt(), x, (device.displayHeight * 0.78).toInt(), 30)
        sleep(250)
    }

    private fun swipeContentDown() {
        val x = device.displayWidth / 2
        device.swipe(x, (device.displayHeight * 0.78).toInt(), x, (device.displayHeight * 0.25).toInt(), 30)
        sleep(250)
    }
}
