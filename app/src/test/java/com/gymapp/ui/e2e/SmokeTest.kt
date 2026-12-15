package com.gymapp.ui.e2e

import org.junit.Assert.assertTrue
import org.junit.Test

/** Smoke de la infraestructura: reset real (pm clear + onboarding) y Home visible. */
class SmokeTest : RobolectricE2eBase() {
    @Test
    fun resetLlegaAHome() {
        assertTrue("Home sin rutina de hoy: " + allTexts().joinToString("; "), hasAny(Sel.HERO_TODAY, 5_000))
        assertTextsLegible("home", allowEllipsis = true)
        assertNoDeadSpace("home")
    }
}
