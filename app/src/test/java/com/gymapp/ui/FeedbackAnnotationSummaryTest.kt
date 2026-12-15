package com.gymapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FeedbackAnnotationSummaryTest {

    @Test
    fun build_formatsScreenZonesAndStrokeCount() {
        val summary = FeedbackAnnotationSummary.build(
            genericScreenLabel = "Sesión activa",
            zones = listOf(NormalizedRect(0.12f, 0.42f, 0.88f, 0.65f)),
            strokeCount = 2,
            isEs = true
        )
        assertEquals("Sesión activa · 1 zona (12%,42%–88%,65%) · 2 trazos", summary)
    }

    @Test
    fun build_handlesReversedCoordinatesAndEnglish() {
        val summary = FeedbackAnnotationSummary.build(
            genericScreenLabel = null,
            zones = listOf(NormalizedRect(0.8f, 0.9f, 0.2f, 0.3f)),
            strokeCount = 1,
            isEs = false
        )
        assertEquals("1 zone (20%,30%–80%,90%) · 1 stroke", summary)
    }
}
