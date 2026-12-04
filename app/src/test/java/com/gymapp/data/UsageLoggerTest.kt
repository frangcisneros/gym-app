package com.gymapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class UsageLoggerTest {

    @Test
    fun telemetryLevel_defaultsToFullOnUnknownOrNull() {
        assertEquals(TelemetryLevel.FULL, TelemetryLevel.fromKey(null))
        assertEquals(TelemetryLevel.FULL, TelemetryLevel.fromKey(""))
        assertEquals(TelemetryLevel.FULL, TelemetryLevel.fromKey("invalid"))
        assertEquals(TelemetryLevel.FULL, TelemetryLevel.fromKey("full"))
        assertEquals(TelemetryLevel.MEDIUM, TelemetryLevel.fromKey("medium"))
        assertEquals(TelemetryLevel.NONE, TelemetryLevel.fromKey("none"))
    }

    @Test
    fun sanitize_stripsJsonBracesForWeb3Forms() {
        val raw = "err={code:400, msg:{bad}}"
        val clean = UsageLogger.sanitize(raw)
        assertFalse(clean.contains('{'))
        assertFalse(clean.contains('}'))
        assertEquals("err=(code:400, msg:(bad))", clean)
    }

    @Test
    fun log_withNullContext_doesNotThrow() {
        UsageLogger.log(null, "rest_end", "reason=natural_countdown")
    }
}
