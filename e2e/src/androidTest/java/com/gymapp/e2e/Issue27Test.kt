package com.gymapp.e2e

import androidx.test.uiautomator.UiObject2
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * E2E de issue #27 (port 1:1 de tools/e2e/cases/issue_27.py): reordenar ejercicios
 * del carrusel con long-press drag.
 *
 * 1. El long-press drag mueve un ejercicio a otra posicion (orden leido de la jerarquia).
 * 2. El orden sobrevive un force-stop + relanzamiento de la app.
 * 3. El gap entre cards del carrusel es compacto (medido por bounds).
 */
class Issue27Test : E2EBase() {
    private val addCard = "agregar\\s+ejercicio|add\\s+exercise"
    private val preStartSkip = "omitir|skip"
    private val skipWarmups = "saltear|skip\\s+warmups?"
    private val setCount = Regex("^\\d+\\s*/\\s*\\d+$")

    private fun area(n: Nodo) = n.bounds.width() * n.bounds.height()

    private fun startsWithTime(text: String): Boolean {
        val t = text.trim().lowercase()
        return t.startsWith("tiempo") || t.startsWith("time")
    }

    /** Cards del carrusel con su nombre; ancla en '+ Agregar' o en la fila 'tiempo'. */
    private fun cards(): List<Pair<Nodo, String>> {
        val addNodes = anyMatch(addCard)
        val rowCy: Int
        val rowH: Int
        val minW: Int
        val maxW: Int
        if (addNodes.isNotEmpty()) {
            val add = addNodes.maxBy { it.bounds.centerY() }
            rowCy = add.bounds.centerY()
            rowH = maxOf(48, add.bounds.height())
            minW = (0.5 * add.bounds.width()).toInt()
            maxW = 3 * add.bounds.width()
        } else {
            val timeNodes = nodes().filter { it.text.isNotBlank() && startsWithTime(it.text) }
            if (timeNodes.isNotEmpty()) {
                var anchor = timeNodes.maxBy { it.bounds.centerY() }
                var cur: UiObject2? = anchor.obj
                while (cur != null && !cur.isClickable) cur = cur.parent
                if (cur != null) {
                    anchor = Nodo(cur, cur.text ?: "", cur.contentDescription ?: "", cur.visibleBounds)
                }
                rowCy = anchor.bounds.centerY()
                rowH = maxOf(48, anchor.bounds.height())
            } else {
                val clickable = nodes().filter { it.obj.isClickable && area(it) > 0 }
                assertTrue("No encontre cards en el carrusel", clickable.isNotEmpty())
                val anchor = clickable.maxBy { it.bounds.centerY() }
                rowCy = anchor.bounds.centerY()
                rowH = maxOf(48, anchor.bounds.height())
            }
            minW = (0.12 * device.displayWidth).toInt()
            maxW = (0.95 * device.displayWidth).toInt()
        }
        val cardsN = nodes().filter { n ->
            n.obj.isClickable && area(n) > 0 &&
                abs(n.bounds.centerY() - rowCy) <= rowH &&
                n.bounds.width() >= minW && n.bounds.width() <= maxW
        }.sortedBy { it.bounds.left }

        return cardsN.map { card ->
            val labels = nodes().filter { t ->
                t.text.isNotBlank() &&
                    t.bounds.centerX() >= card.bounds.left && t.bounds.centerX() <= card.bounds.right &&
                    t.bounds.centerY() >= card.bounds.top && t.bounds.centerY() <= card.bounds.bottom &&
                    !setCount.matches(t.text.trim()) &&
                    !startsWithTime(t.text)
            }
            card to (labels.firstOrNull()?.text?.trim() ?: "")
        }
    }

    /**
     * Long-press drag por inyeccion de MotionEvents (sin shell): DOWN, mantener 900 ms,
     * MOVE en pasos y UP. UiObject2.drag no mantiene presionado y el reorden no dispara.
     */
    private fun longPressDrag(x1: Int, y1: Int, x2: Int, y2: Int): String {
        val ua = instrumentation.uiAutomation
        val t0 = android.os.SystemClock.uptimeMillis()
        fun ev(action: Int, x: Int, y: Int, whenMs: Long) = android.view.MotionEvent.obtain(
            t0, whenMs, action, x.toFloat(), y.toFloat(), 0
        )
        ua.injectInputEvent(ev(android.view.MotionEvent.ACTION_DOWN, x1, y1, t0), true)
        Thread.sleep(900)
        for (i in 1..30) {
            val x = x1 + (x2 - x1) * i / 30
            val y = y1 + (y2 - y1) * i / 30
            ua.injectInputEvent(
                ev(android.view.MotionEvent.ACTION_MOVE, x, y, android.os.SystemClock.uptimeMillis()), true
            )
            Thread.sleep(15)
        }
        ua.injectInputEvent(
            ev(android.view.MotionEvent.ACTION_UP, x2, y2, android.os.SystemClock.uptimeMillis()), true
        )
        return "inject"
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
            "Carrusel con menos de 2 ejercicios: " + before.map { it.second },
            before.size >= 2
        )
        val namesBefore = before.map { it.second }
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
        val firstBefore = before[0].second
        val secondBefore = before[1].second
        val cardA = before[0].first
        val cardB = before[1].first

        // Gap compacto: medido entre bounds de cards consecutivas.
        val gapPx = cardB.bounds.left - cardA.bounds.right
        assertTrue("Cards superpuestas: gap " + gapPx + "px", gapPx >= 0)
        assertTrue(
            "Gap no compacto: " + gapPx + "px sobre card de " + cardA.bounds.width() +
                "px (esperado <= 12%)",
            gapPx <= 0.12 * cardA.bounds.width()
        )

        // Arrastrar la primera card una posicion a la derecha.
        longPressDrag(
            cardA.bounds.centerX(),
            cardA.bounds.centerY(),
            cardA.bounds.centerX() + (cardB.bounds.centerX() - cardA.bounds.centerX()),
            cardA.bounds.centerY()
        )
        sleep(800)

        val after = cards()
        assertTrue("El carrusel perdio cards despues del drag", after.size >= 2)
        val orderAfter = after.map { it.second }
        assertTrue(
            "El long-press drag no reordeno: antes=" + listOf(firstBefore, secondBefore) +
                ", despues=" + orderAfter.take(2),
            orderAfter[0] == secondBefore && orderAfter[1] == firstBefore
        )

        // Persistencia: force-stop + relanzar y volver a la sesion activa.
        relaunchApp()
        requireAny(Sel.HERO_TODAY, 20_000, "rutina de hoy")
        if (anyMatch(Sel.DISCARD).isEmpty()) tapIfAny("continuar|reanudar|resume")
        requireAny(Sel.DISCARD, 15_000, "descartar")
        if (anyMatch(Sel.SKIP_REST).isNotEmpty()) tapIfAny(Sel.SKIP_REST)

        // Esperar a que el carrusel vuelva a componerse tras restaurar la sesion.
        var persisted: List<String> = emptyList()
        val deadline = System.currentTimeMillis() + 12_000
        while (System.currentTimeMillis() < deadline) {
            // Reintento de sondeo: tras relanzar, el carrusel puede no estar compuesto aun.
            val cardsNow = runCatching { cards() }.getOrDefault(emptyList())
            if (cardsNow.size >= 2) {
                persisted = cardsNow.map { it.second }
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
