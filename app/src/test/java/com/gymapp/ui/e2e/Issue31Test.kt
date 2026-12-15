package com.gymapp.ui.e2e

import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * E2E de issue #31 (port 1:1 de tools/e2e/cases/issue_31.py): en el constructor de
 * rutinas el dialogo de ejercicio propio debe mostrar el checkbox "Enviar como idea".
 *
 * Sin backend mock tras confirmar corre el envio real; el caso verifica lo visible:
 * checkbox presente, marcable, y confirmar cierra el dialogo sin perder el ejercicio.
 *
 * @Config sin qualifier de ancho: en Robolectric 4.14.1 un OutlinedTextField dentro de
 * AlertDialog deja el Recomposer sin llegar a idle cuando se fija w* (robolectric#8460);
 * el layout sigue en h891dp-xhdpi (320dp por defecto) y el flujo/aserciones no cambian.
 */
@Config(qualifiers = "h891dp-xhdpi")
class Issue31Test : RobolectricE2eBase() {
    private val createExerciseLink = "\\+\\s*crear\\s+ejercicio|create\\s+exercise"
    private val createDialogTitle = "ejercicio\\s+personalizado|custom\\s+exercise"
    private val ideaCheckboxRe = "enviar\\s+como\\s+idea|send\\s+as\\s+idea"
    private val addButton = "^agregar$|^add$"
    private val customName = "E2E Idea 31"

    private fun area(n: Nodo): Int = n.bounds.width() * n.bounds.height()

    /** Control marcable del checkbox, no el texto de la etiqueta (mismo contenedor del dialogo). */
    private fun ideaCheckbox(label: Nodo): Nodo? {
        if (label.clickable || label.checked) return label
        val tol = maxOf(64, label.bounds.height() * 2)
        val stateful = nodes().filter { n ->
            n.parentId == label.parentId &&
                abs(n.bounds.centerY() - label.bounds.centerY()) <= tol &&
                (n.checked || n.clickable) && area(n) > 0
        }
        if (stateful.isNotEmpty()) return stateful.maxBy { area(it) }
        val left = nodes().filter { n ->
            n.parentId == label.parentId && n.clickable && area(n) > 0 &&
                abs(n.bounds.centerY() - label.bounds.centerY()) <= tol &&
                n.bounds.left < label.bounds.left &&
                n.bounds.right <= label.bounds.left + 8
        }
        return left.maxByOrNull { area(it) }
    }

    private fun ideaIsChecked(label: Nodo): Boolean {
        val tol = maxOf(64, label.bounds.height() * 2)
        return nodes().any { n ->
            n.parentId == label.parentId &&
                abs(n.bounds.centerY() - label.bounds.centerY()) <= tol && n.checked
        }
    }

    private fun goHomeFor31() {
        repeat(5) {
            if (anyMatch(Sel.HERO_TODAY).isNotEmpty()) return
            if (anyMatch(Sel.DISCARD).isNotEmpty()) {
                tap(anyMatch(Sel.DISCARD)[0])
            } else {
                pressBack()
            }
            sleep(400)
        }
        requireAny(Sel.HERO_TODAY, 10_000, "rutina de hoy")
    }

    @Test
    fun flowIssue31() {
        // resetApp() equivalente: RobolectricE2eBase @Before deja onboarding completo y Home.
        goHomeFor31()
        tapAny("constructor|nueva\\s+rutina|crear\\s+rutina|armar\\s+rutina")
        // El builder puede retomar un borrador en el paso 2/3 y no mostrar el nombre.
        waitForAny("nombre\\s+de(\\s+la)?\\s+rutina|nombre", 4_000)

        // Elegir un musculo activo para que aparezca el acceso "+ Crear ejercicio".
        if (anyMatch("^pecho$").isNotEmpty()) tapIfAny("^pecho$")
        tapAny(createExerciseLink)
        requireAny(createDialogTitle, 8_000, createDialogTitle)

        val editables = nodes().filter { it.editable }
        assertTrue("El dialogo de ejercicio personalizado no tiene campos editables", editables.isNotEmpty())
        enterText(editables[0], customName)

        val ideaNodes = anyMatch(ideaCheckboxRe)
        assertTrue(
            "El dialogo abierto desde el builder no muestra el checkbox 'Enviar como idea' (issue #31)",
            ideaNodes.isNotEmpty()
        )

        // Tocar el texto no marca el Checkbox: hay que tocar el control.
        val label = ideaNodes[0]
        val checkbox = ideaCheckbox(label)
        assertTrue(
            "El checkbox 'Enviar como idea' no expone un control marcable junto a su etiqueta",
            checkbox != null
        )
        tap(checkbox!!)
        assertTrue(
            "El checkbox 'Enviar como idea' no quedo marcado al tocarlo (issue #31); " +
                "confirmar asi no dispara el envio de la idea",
            ideaIsChecked(label)
        )
        tapAny(addButton)

        // El dialogo se cierra y el ejercicio se crea; el envio corre en background.
        var dialogStillOpen = anyMatch(createDialogTitle).isNotEmpty()
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline && dialogStillOpen) {
            sleep(300)
            dialogStillOpen = anyMatch(createDialogTitle).isNotEmpty()
        }
        assertTrue(
            "El dialogo siguio abierto despues de confirmar con la idea marcada",
            !dialogStillOpen
        )
    }
}
