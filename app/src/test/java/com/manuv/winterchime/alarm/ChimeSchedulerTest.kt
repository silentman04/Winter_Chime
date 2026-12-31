package com.manuv.winterchime.alarm

import com.manuv.winterchime.data.ChimeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ChimeSchedulerTest {

    private val zone = ZoneId.of("UTC")

    @Test
    fun fromNowAddsIntervalMinutes() {
        val now = ZonedDateTime.of(2026, 12, 23, 14, 17, 30, 0, zone)
        val settings = ChimeSettings(intervalMinutes = 30, alignToClock = false)
        val plan = ChimeScheduler.computeNextTrigger(now, settings)

        val expected = now.plusMinutes(30).toInstant().toEpochMilli()
        assertEquals(expected, plan.triggerAtMs)
        assertFalse(plan.isQuietSleeping)
    }

    @Test
    fun withClockAlignsToBoundaryAndSkipsUnder60Seconds() {
        val now = ZonedDateTime.of(2026, 12, 23, 14, 29, 20, 0, zone)
        val settings = ChimeSettings(intervalMinutes = 30, alignToClock = true)
        val plan = ChimeScheduler.computeNextTrigger(now, settings)

        val expected = ZonedDateTime.of(2026, 12, 23, 15, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expected, plan.triggerAtMs)
        assertFalse(plan.isQuietSleeping)
    }

    @Test
    fun quietHoursOvernightWrapsToMorningEnd() {
        val now = ZonedDateTime.of(2026, 12, 23, 21, 50, 0, 0, zone)
        val settings = ChimeSettings(
            intervalMinutes = 30,
            alignToClock = false,
            quietHoursEnabled = true,
            quietStartMinuteOfDay = 22 * 60,
            quietEndMinuteOfDay = 8 * 60
        )
        val plan = ChimeScheduler.computeNextTrigger(now, settings)

        val expected = ZonedDateTime.of(2026, 12, 24, 8, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expected, plan.triggerAtMs)
        assertTrue(plan.isQuietSleeping)
    }

    @Test
    fun quietHoursEndSnapsToClockWhenWithClockEnabled() {
        val now = ZonedDateTime.of(2026, 12, 23, 22, 10, 0, 0, zone)
        val settings = ChimeSettings(
            intervalMinutes = 60,
            alignToClock = true,
            quietHoursEnabled = true,
            quietStartMinuteOfDay = 22 * 60,
            quietEndMinuteOfDay = 7 * 60 + 45
        )
        val plan = ChimeScheduler.computeNextTrigger(now, settings)

        val expected = ZonedDateTime.of(2026, 12, 24, 8, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expected, plan.triggerAtMs)
        assertTrue(plan.isQuietSleeping)
    }

    @Test
    fun withClockSupportsNonDividingAndMultiHourIntervalsFromMidnight() {
        val now25 = ZonedDateTime.of(2026, 12, 23, 0, 30, 0, 0, zone)
        val plan25 = ChimeScheduler.computeNextTrigger(
            now25,
            ChimeSettings(intervalMinutes = 25, alignToClock = true)
        )
        val expected25 = ZonedDateTime.of(2026, 12, 23, 0, 50, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expected25, plan25.triggerAtMs)

        val now2h = ZonedDateTime.of(2026, 12, 23, 1, 15, 0, 0, zone)
        val plan2h = ChimeScheduler.computeNextTrigger(
            now2h,
            ChimeSettings(intervalMinutes = 120, alignToClock = true)
        )
        val expected2h = ZonedDateTime.of(2026, 12, 23, 2, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expected2h, plan2h.triggerAtMs)
    }

    @Test
    fun withClockResetsCleanlyAtMidnight() {
        val nowLate = ZonedDateTime.of(2026, 12, 23, 23, 50, 0, 0, zone)
        val plan = ChimeScheduler.computeNextTrigger(
            nowLate,
            ChimeSettings(intervalMinutes = 25, alignToClock = true)
        )
        val expected = ZonedDateTime.of(2026, 12, 24, 0, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expected, plan.triggerAtMs)
    }
}
