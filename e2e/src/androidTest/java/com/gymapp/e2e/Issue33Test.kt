package com.gymapp.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * E2E issue #33: al cerrar una ronda de superserie el foco vuelve al primero del grupo.
 * Port 1:1 de tools/e2e/cases/issue_33.py (camino OK y camino OK+plus).
 */
@RunWith(AndroidJUnit4::class)
class Issue33Test : E2EBase() {

    private val supersetChip = "superserie|superset"
    private val dialogTitle = "crear\\s+superserie|create\\s+superset"
    private val createSupersetBtn = "unir\\s+superserie|create\\s+superset"
    private val supersetHeader = "superserie|superset"
    private val altButton = "alternativa|alternative"
    private val preWorkoutSkip = "omitir|skip"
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

    private fun goHomeFlow() {
        // Home activo de la base (barra Volver + huella), no Back a ciegas.
        goHome()
    }

    private fun ensureSession() {
        goHomeFlow()
        if (anyMatch(Sel.COMPLETE_SET).isEmpty()) {
            tapAny(Sel.HERO_START)
            // Hoja "Antes de arrancar" con delay: esperar card o hoja por estado.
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

    /** Título de la card enfocada, ubicado en la misma fila horizontal que el botón Alternativa. */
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

    /** Usa una pareja recomendada o marca dos ejercicios del constructor. */
    private fun selectTwoExercises(): Pair<String, String> {
        for (obj in device.findObjects(By.pkg(pkg))) {
            val clickable = runCatching { obj.isClickable }.getOrDefault(false)
            if (!clickable) continue
            val childTexts = runCatching {
                obj.children.mapNotNull { child -> child.text?.trim()?.takeIf { it.isNotEmpty() } }
            }.getOrDefault(emptyList())
            val pair = childTexts.firstOrNull() ?: continue
            if (!pair.contains(" + ")) continue
            val cut = pair.indexOf(" + ")
            val first = pair.substring(0, cut).trim()
            val second = pair.substring(cut + 3).trim()
            runCatching { obj.click() }
            sleep(300)
            return first to second
        }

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
        }
        return picked[0] to picked[1]
    }

    @Test
    fun supersetRoundReturnsFocusToFirstExercise() {
        goHomeFlow()
        ensureSession()

        // Superserie de dos ejercicios de la sesión activa.
        tapAny(supersetChip)
        waitAny(dialogTitle, 8_000)
        val (first, second) = selectTwoExercises()
        if (anyMatch(createSupersetBtn).isNotEmpty()) tapAny(createSupersetBtn)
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