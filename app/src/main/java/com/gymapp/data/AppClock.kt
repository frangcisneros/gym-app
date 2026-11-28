package com.gymapp.data

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

interface AppClock {
    fun today(): LocalDate
    fun todayEpochDay(): Long = today().toEpochDay()
    fun nowMillis(): Long
}

class SystemAppClock(
    private val clock: Clock = Clock.systemDefaultZone()
) : AppClock {
    constructor(zoneId: ZoneId) : this(Clock.system(zoneId))

    internal val zoneId: ZoneId get() = clock.zone

    override fun today(): LocalDate = LocalDate.now(clock)
    override fun nowMillis(): Long = clock.millis()
}

class OffsetAppClock(
    private val baseClock: AppClock = SystemAppClock(),
    private val dayOffsetProvider: (() -> Int)? = null,
    initialDayOffset: Int = 0,
    private val zoneId: ZoneId = (baseClock as? SystemAppClock)?.zoneId ?: ZoneId.systemDefault()
) : AppClock {

    @Volatile
    private var mutableDayOffset: Int = initialDayOffset

    constructor(dayOffsetDays: Int, clock: Clock) :
        this(
            baseClock = SystemAppClock(clock),
            dayOffsetProvider = null,
            initialDayOffset = dayOffsetDays,
            zoneId = clock.zone
        )

    constructor(dayOffsetDays: Int, baseClock: AppClock) :
        this(
            baseClock = baseClock,
            dayOffsetProvider = null,
            initialDayOffset = dayOffsetDays,
            zoneId = (baseClock as? SystemAppClock)?.zoneId ?: ZoneId.systemDefault()
        )

    fun setDayOffset(days: Int) {
        mutableDayOffset = days
    }

    fun currentDayOffset(): Int = dayOffsetProvider?.invoke() ?: mutableDayOffset

    override fun today(): LocalDate =
        baseClock.today().plusDays(currentDayOffset().toLong())

    override fun nowMillis(): Long =
        Instant.ofEpochMilli(baseClock.nowMillis())
            .atZone(zoneId)
            .plusDays(currentDayOffset().toLong())
            .toInstant()
            .toEpochMilli()

    companion object {
        const val MILLIS_PER_DAY = 86_400_000L

        fun fixed(
            date: LocalDate,
            hourOfDay: Int = 12,
            zoneId: ZoneId = ZoneOffset.UTC
        ): AppClock {
            val instant = date.atTime(hourOfDay, 0).atZone(zoneId).toInstant()
            return SystemAppClock(Clock.fixed(instant, zoneId))
        }
    }
}
