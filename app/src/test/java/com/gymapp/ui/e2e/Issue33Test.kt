package com.gymapp.ui.e2e

import org.junit.Assert.assertFalse
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Port JVM/Robolectric del E2E de issue #33: al cerrar una ronda de superserie el foco
 * vuelve al primero del grupo (camino OK y camino OK+plus). La seleccion de ejercicios
 * usa semantics de Compose en el constructor del dialogo (sin UiAutomator).
 */
@Config(qualifiers = "h891dp-xhdpi")
class Issue33Test : RobolectricE2eBase() {

    private val supersetChip = "superserie|superset"
    private val dialogTitle = "crear\\s+superserie|create\\s+superset"
    private val createSupersetBtn = "unir\\s+superserie|create\\s+superset"
    private val supersetHeader = "superserie|superset"
    private val altButton = "alternativa|alternative"
    private val mixingList = "mezclar\\s+ejercicios|mix\\s+exercises"

    /** Filas del constructor y textos de la card que no son nombres de ejercicios. */
    private val nonExerciseRow = Regex(
        "superserie|superset|guardar|save|cancelar|cancel|descanso|rest|predeterminado|personalizado" +
            "|mezclar|mix|tus\\s+superseries|past\\s+supersets|recomendadas|recommended|\\+15|-15" +
            "|antagonist|antagonista|fatiga|cross|m[uú]sculos|muscles|en\\s+tu\\s+rutina|in\\s+your\\s+routine" +
            "|hecha|done|veces|sumar|agregar|add|buscar|catalog" +
            "|^(serie|set|calent\\.?|warmup)\\s+\\d+(\\s+(de|of)\\s+\\d+)?$" +
            "|^(peso|weight|reps|rir|fallo|fail|drop|quitar|remove|calent\\.?|warmup|plaquitas|plates|kg|u)$" +
            "|^rm\\s|^ant\\.|^last\\s|^sugerencia|^suggested|^total\\s|^tiempo\\s|^\\d+[.,]?\\d*$|^[-—+✓⚡]$",
        RegexOption.IGNORE_CASE
    )

    private fun norm(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()

    private fun ensureSession() {
        goHome()
        if (anyMatch(Sel.COMPLETE_SET).isEmpty()) {
            tapAny(Sel.HERO_START)
            awaitWorkoutCard(15_000)
        }
        // La ronda de superserie se prueba sobre series efectivas, no calentamientos.
        repeat(6) {
            val labels = anyMatch(Sel.SET_LABEL)
            val first = labels.firstOrNull()
            if (first != null && first.text.trim().lowercase().startsWith("serie")) return
            val nextRe = Regex(Sel.NEXT_SET, RegexOption.IGNORE_CASE)
            val nexts = anyMatch(Sel.NEXT_SET).filter { nextRe.containsMatchIn(it.desc) }
            if (nexts.isEmpty()) return
            tap(nexts[0])
        }
    }

    /** Titulo de la card enfocada, ubicado en la misma fila horizontal que el boton Alternativa. */
    private fun focusedExercise(): String? {
        val anchors = nodes().filter { Regex(altButton, RegexOption.IGNORE_CASE).containsMatchIn(it.desc) }
        val all = nodes()
        for (anchor in anchors) {
            val cy = anchor.bounds.centerY()
            val candidate = all.filter { n ->
                val text = n.text.trim()
                text.isNotEmpty() &&
                    n.bounds.right <= anchor.bounds.left + 20 &&
                    kotlin.math.abs(n.bounds.centerY() - cy) <= 140 &&
                    !nonExerciseRow.containsMatchIn(text)
            }.minByOrNull { kotlin.math.abs(it.bounds.centerY() - cy) }
            if (candidate != null) return candidate.text.trim()
        }
        return null
    }

    private fun waitFocused(expected: String, timeoutMs: Long = 6_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        val seen = mutableListOf<String>()
        while (true) {
            val current = focusedExercise()
            if (current != null) {
                seen.add(current)
                if (norm(current) == norm(expected)) return
            }
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError(
                    "El foco no volvió a \"$expected\" (issue #33). Visto: ${seen.takeLast(5)}"
                )
            }
            sleep(350)
        }
    }

    private fun restVisible(): Boolean = anyMatch(Sel.SKIP_REST).isNotEmpty()

    private fun skipRest() {
        waitAny(Sel.SKIP_REST, 8_000)
        tapAny(Sel.SKIP_REST)
    }

    /** Usa una pareja recomendada o marca dos ejercicios del constructor via semantics Compose. */
    private fun selectTwoExercises(): Pair<String, String> {
        // 1) Pareja sugerida (texto "A + B" clickeable): mismo camino que el E2E.
        val suggestion = nodes().firstOrNull { n ->
            val raw = n.text.trim()
            raw.contains(" + ") && !nonExerciseRow.containsMatchIn(raw) &&
                (clickableTargetOf(n) ?: n).clickable
        }
        if (suggestion != null) {
            val raw = suggestion.text.trim()
            val cut = raw.indexOf(" + ")
            val first = raw.substring(0, cut).trim()
            val second = raw.substring(cut + 3).trim()
            tap(suggestion)
            sleep(300)
            if (anyMatch(dialogTitle).isEmpty()) return first to second
        }

        // 2) Mark two exercises in the builder list.
        val picked = mutableListOf<String>()
        while (picked.size < 2) {
            if (anyMatch(dialogTitle).isEmpty()) {
                throw AssertionError("No se abrió el diálogo de crear superserie")
            }
            val mixing = anyMatch(mixingList)
            if (mixing.isEmpty()) {
                throw AssertionError("El constructor no muestra la lista de ejercicios para mezclar")
            }
            val top = mixing[0].bounds.centerY()

            var candidate: Nodo? = null
            val pickedNorm = picked.map { norm(it) }.toSet()
            for (node in nodes()) {
                val raw = node.text.trim()
                if (raw.isEmpty() || node.bounds.centerY() < top) continue
                val text = norm(raw)
                if (nonExerciseRow.containsMatchIn(raw) || raw.contains("+") || raw.length > 48) continue
                if (text in pickedNorm) continue
                if (!(clickableTargetOf(node) ?: node).clickable) continue
                candidate = node
                break
            }

            if (candidate == null) {
                throw AssertionError(
                    "El constructor de superserie no mostró dos ejercicios seleccionables. " +
                        "El caso necesita una sesión activa con al menos dos ejercicios."
                )
            }
            picked.add(candidate.text.trim())
            tap(candidate)
            sleep(150)
        }
        return picked[0] to picked[1]
    }

    private fun tapCreateSuperset() {
        val candidates = anyMatch(createSupersetBtn).filter { it.enabled }
        val target = candidates.firstOrNull { it.clickable }
            ?: candidates.firstOrNull { (clickableTargetOf(it) ?: it).clickable }
            ?: candidates.firstOrNull()
            ?: throw AssertionError("No aparecio el boton de crear superserie")
        tap(target)
    }

    @Test
    fun supersetRoundReturnsFocusToFirstExercise() {
        goHome()
        ensureSession()

        // Superserie de dos ejercicios de la sesión activa.
        tapAny(supersetChip)
        waitAny(dialogTitle, 8_000)
        val (first, second) = selectTwoExercises()
        if (anyMatch(createSupersetBtn).isNotEmpty()) tapCreateSuperset()
        waitAny(supersetHeader, 8_000)

        // --- Camino OK ---
        waitFocused(first)
        tapAny(Sel.COMPLETE_SET)
        assertFalse(
            "Completar el primero de la ronda no debe disparar descanso",
            restVisible()
        )
        waitFocused(second)

        tapAny(Sel.COMPLETE_SET)
        skipRest()
        waitFocused(first)

        // --- Camino OK+plus (sin autoAdvanceOnComplete) ---
        tapAny(Sel.COMPLETE_AND_ADD)
        assertFalse(
            "OK+plus a mitad de ronda no debe disparar descanso",
            restVisible()
        )
        waitFocused(second)

        tapAny(Sel.COMPLETE_AND_ADD)
        skipRest()
        waitFocused(first)
    }
}
