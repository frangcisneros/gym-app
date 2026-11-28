package com.gymapp.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class AppClockTest {

    @Test
    fun offsetAppClock_zeroPositiveAndNegativeOffsetsAcrossYearBoundary() {
        val dec30Instant = Instant.parse("2026-12-30T15:30:00Z")
        val fixedClock = Clock.fixed(dec30Instant, ZoneOffset.UTC)
        val appClock = OffsetAppClock(dayOffsetDays = 0, clock = fixedClock)

        assertEquals(LocalDate.of(2026, 12, 30), appClock.today())
        assertEquals(LocalDate.of(2026, 12, 30).toEpochDay(), appClock.todayEpochDay())
        assertEquals(dec30Instant.toEpochMilli(), appClock.nowMillis())

        appClock.setDayOffset(3)
        assertEquals(LocalDate.of(2027, 1, 2), appClock.today())
        assertEquals(LocalDate.of(2027, 1, 2).toEpochDay(), appClock.todayEpochDay())
        assertEquals(
            dec30Instant.toEpochMilli() + 3L * OffsetAppClock.MILLIS_PER_DAY,
            appClock.nowMillis()
        )

        appClock.setDayOffset(-2)
        assertEquals(LocalDate.of(2026, 12, 28), appClock.today())
        assertEquals(LocalDate.of(2026, 12, 28).toEpochDay(), appClock.todayEpochDay())
        assertEquals(
            dec30Instant.toEpochMilli() - 2L * OffsetAppClock.MILLIS_PER_DAY,
            appClock.nowMillis()
        )
    }

    @Test
    fun offsetAppClock_respectsDynamicOffsetProviderAndFixedHelper() {
        var offset = 1
        val base = OffsetAppClock.fixed(LocalDate.of(2026, 11, 28))
        val dynamicClock = OffsetAppClock(baseClock = base, dayOffsetProvider = { offset })

        assertEquals(LocalDate.of(2026, 11, 29), dynamicClock.today())
        offset = 5
        assertEquals(LocalDate.of(2026, 12, 3), dynamicClock.today())
        assertEquals(LocalDate.of(2026, 12, 3).toEpochDay(), dynamicClock.todayEpochDay())
    }

    @Test
    fun offsetAppClock_nowMillisMatchesTodayAcrossDstSpringForwardAndFallBack() {
        val nyZone = ZoneId.of("America/New_York")
        val beforeSpringForward = ZonedDateTime.of(2026, 3, 7, 23, 30, 0, 0, nyZone).toInstant()
        val springClock = OffsetAppClock(dayOffsetDays = 1, clock = Clock.fixed(beforeSpringForward, nyZone))

        assertEquals(LocalDate.of(2026, 3, 8), springClock.today())
        val springDateFromMillis = Instant.ofEpochMilli(springClock.nowMillis()).atZone(nyZone).toLocalDate()
        assertEquals(springClock.today(), springDateFromMillis)

        val beforeFallBack = ZonedDateTime.of(2026, 10, 31, 23, 30, 0, 0, nyZone).toInstant()
        val fallClock = OffsetAppClock(dayOffsetDays = 1, clock = Clock.fixed(beforeFallBack, nyZone))

        assertEquals(LocalDate.of(2026, 11, 1), fallClock.today())
        val fallDateFromMillis = Instant.ofEpochMilli(fallClock.nowMillis()).atZone(nyZone).toLocalDate()
        assertEquals(fallClock.today(), fallDateFromMillis)
    }
}
