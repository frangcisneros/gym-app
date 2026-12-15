package com.gymapp.ui.e2e

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * E2E del deficit fantasma de #19 (port 1:1 de tools/e2e/cases/issue_home_19.py).
 *
 * Bug: AdaptiveScheduler planificaba slots de la semana anteriores al inicio del
 * tracking. Un usuario nuevo veia "faltan N sesion(es)" e "Imposible completar la
 * semana ... deficit de M" en Home aunque recien arrancaba.
 *
 * Chequeo negativo: reset limpio + onboarding -> Home muestra el hero y NO muestra
 * el aviso de sesiones faltantes, ni "Imposible completar la semana", ni "deficit".
 */
class IssueHome19Test : RobolectricE2eBase() {
    private val forbidden = listOf(
        "faltan\\s+\\d+\\s+sesi[oó]n",
        "imposible\\s+completar\\s+la\\s+semana",
        "d[eé]ficit",
        "\\d+\\s+session\\(es\\)\\s+pending",
        "atrasad[ao]s?|(sesi[oó]n|sesiones)\\s+pendiente",
        "impossible\\s+to\\s+finish\\s+this\\s+week",
        "deficit"
    )
    // Textos del resumen del scheduler: esperar uno evita un PASS por pantalla aun vacia.
    private val summaryReady = listOf(
        "al\\s+d[ií]a|on\\s+track",
        "recuperable|recoverable",
        "sin\\s+descanso|rest\\s+day",
        "gym\\s+cerrado|gym\\s+closed",
        "sin\\s+d[ií]as|no\\s+open\\s+days",
        "d[ií]a\\s+de\\s+descanso\\s+programado|sin\\s+sesiones\\s+atrasadas"
    )

    @Test
    fun flowIssueHome19() {
        // Reset limpio + onboarding ES + telemetria: tracking empieza hoy. Lo hace RobolectricE2eBase @Before.
        waitAny(Sel.HERO_TODAY, 25_000)

        assertTrue(
            "Issue #19: falta el hero 'Rutina de Hoy' en Home tras el onboarding",
            anyMatch(Sel.HERO_TODAY).isNotEmpty()
        )

        // Esperar a que el scheduler pinte su resumen (DB asincrona) antes de leer.
        val ready = summaryReady.joinToString("|")
        val deadline = System.currentTimeMillis() + 15_000
        while (anyMatch(ready).isEmpty()) {
            assertTrue(
                "Issue #19: el resumen adaptativo no aparecio en Home; no se puede validar el deficit",
                System.currentTimeMillis() < deadline
            )
            sleep(500)
        }

        val hits = mutableListOf<Nodo>()
        for (pattern in forbidden) hits.addAll(anyMatch(pattern))
        assertTrue(
            "Issue #19: usuario nuevo con tracking desde hoy no debe ver deficit/sesiones faltantes: " +
                hits.joinToString(", ") { it.text.ifBlank { it.desc } },
            hits.isEmpty()
        )

        // El hero debe ofrecer una accion (empezar o entreno libre), no una pantalla vacia.
        assertTrue(
            "Issue #19: el hero no muestra CTA de inicio/entreno libre",
            anyMatch(Sel.HERO_START).isNotEmpty()
        )

        assertTextsLegible("home", allowEllipsis = true)
        assertNoDeadSpace("home")
    }
}
