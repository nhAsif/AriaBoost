package com.ariaboost.app.component.scheduler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class RecurrenceCalculatorTest {
    private val nyZone = ZoneId.of("America/New_York")
    private val utc = ZoneId.of("UTC")

    @Test
    fun daily_sameDayBeforeTrigger_picksToday() {
        val now = ZonedDateTime.of(2026, 5, 10, 1, 30, 0, 0, utc)
        val rec = ScheduleRecurrence(type = RecurrenceType.DAILY, startHour = 2, startMinute = 0)
        val next = RecurrenceCalculator.nextTriggerEpochMs(rec, now.toInstant().toEpochMilli(), utc)!!
        val nextDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(next), utc)
        assertEquals(2026, nextDt.year)
        assertEquals(5, nextDt.monthValue)
        assertEquals(10, nextDt.dayOfMonth)
        assertEquals(2, nextDt.hour)
    }

    @Test
    fun daily_afterTrigger_skipsByInterval() {
        val now = ZonedDateTime.of(2026, 5, 10, 3, 0, 0, 0, utc)
        val rec = ScheduleRecurrence(type = RecurrenceType.DAILY, startHour = 2, startMinute = 0, interval = 2)
        val next = RecurrenceCalculator.nextTriggerEpochMs(rec, now.toInstant().toEpochMilli(), utc)!!
        val nextDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(next), utc)
        assertEquals(12, nextDt.dayOfMonth)
        assertEquals(2, nextDt.hour)
    }

    @Test
    fun weekly_picksNextMatchingDayAndRespectsInterval() {
        // 2026-05-11 is Monday (1)
        val now = ZonedDateTime.of(2026, 5, 11, 10, 0, 0, 0, utc)
        val rec = ScheduleRecurrence(
            type = RecurrenceType.WEEKLY,
            startHour = 8,
            startMinute = 0,
            interval = 2,
            daysOfWeek = setOf(1, 5), // Mon, Fri
        )
        val next = RecurrenceCalculator.nextTriggerEpochMs(rec, now.toInstant().toEpochMilli(), utc)!!
        val nextDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(next), utc)
        assertEquals(15, nextDt.dayOfMonth) // Friday same week

        val afterFriday = ZonedDateTime.of(2026, 5, 15, 9, 0, 0, 0, utc)
        val nextAfterFri = RecurrenceCalculator.nextTriggerEpochMs(rec, afterFriday.toInstant().toEpochMilli(), utc)!!
        val nextAfterFriDt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nextAfterFri), utc)
        assertEquals(25, nextAfterFriDt.dayOfMonth) // Monday +2 weeks
    }

    @Test
    fun monthlyDay_clampsLeapYearFebruary() {
        // 2024 is a leap year; 2025 is not.
        val leap = ZonedDateTime.of(2024, 2, 1, 0, 0, 0, 0, utc)
        val rec = ScheduleRecurrence(type = RecurrenceType.MONTHLY_DAY, startHour = 12, startMinute = 0, monthlyDay = 31)
        val nextLeap = RecurrenceCalculator.nextTriggerEpochMs(rec, leap.toInstant().toEpochMilli(), utc)!!
        assertEquals(29, ZonedDateTime.ofInstant(Instant.ofEpochMilli(nextLeap), utc).dayOfMonth)

        val nonLeap = ZonedDateTime.of(2025, 2, 1, 0, 0, 0, 0, utc)
        val nextNonLeap = RecurrenceCalculator.nextTriggerEpochMs(rec, nonLeap.toInstant().toEpochMilli(), utc)!!
        assertEquals(28, ZonedDateTime.ofInstant(Instant.ofEpochMilli(nextNonLeap), utc).dayOfMonth)
    }

    @Test
    fun monthlyNthWeekday_supportsLastFriday() {
        // May 2026 last Friday is May 29
        val now = ZonedDateTime.of(2026, 5, 1, 0, 0, 0, 0, utc)
        val rec = ScheduleRecurrence(
            type = RecurrenceType.MONTHLY_NTH_WEEKDAY,
            startHour = 9,
            startMinute = 0,
            monthlyNthWeek = -1,
            monthlyWeekday = 5, // Friday
        )
        val next = RecurrenceCalculator.nextTriggerEpochMs(rec, now.toInstant().toEpochMilli(), utc)!!
        val dt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(next), utc)
        assertEquals(5, dt.monthValue)
        assertEquals(29, dt.dayOfMonth)
    }

    @Test
    fun dstSpringForward_producesValidInstant() {
        // US DST starts 2026-03-08 at 02:00 -> 03:00
        val before = ZonedDateTime.of(2026, 3, 8, 1, 0, 0, 0, nyZone)
        val rec = ScheduleRecurrence(type = RecurrenceType.DAILY, startHour = 2, startMinute = 30)
        val next = RecurrenceCalculator.nextTriggerEpochMs(rec, before.toInstant().toEpochMilli(), nyZone)
        assertNotNull(next)
        val dt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(next!!), nyZone)
        assertEquals(8, dt.dayOfMonth)
        assertEquals(3, dt.hour)
        assertEquals(30, dt.minute)
    }

    @Test
    fun endConditions_stopWhenExhaustedOrPastUntilDate() {
        val now = ZonedDateTime.of(2026, 5, 10, 1, 0, 0, 0, utc)
        val forN = ScheduleRecurrence(
            type = RecurrenceType.DAILY,
            startHour = 2,
            startMinute = 0,
            endType = RecurrenceEndType.FOR_N_EVENTS,
            endMaxEvents = 3,
            eventsFired = 3,
        )
        assertNull(RecurrenceCalculator.nextTriggerEpochMs(forN, now.toInstant().toEpochMilli(), utc))

        val untilPast = ScheduleRecurrence(
            type = RecurrenceType.DAILY,
            startHour = 2,
            startMinute = 0,
            endType = RecurrenceEndType.UNTIL_DATE,
            endUntilEpochMs = now.toInstant().toEpochMilli(),
        )
        assertNull(RecurrenceCalculator.nextTriggerEpochMs(untilPast, now.toInstant().toEpochMilli(), utc))
    }

    @Test
    fun oneTime_firesOnceThenStops() {
        val now = ZonedDateTime.of(2026, 5, 10, 1, 0, 0, 0, utc)
        val rec = ScheduleRecurrence(type = RecurrenceType.ONE_TIME, startHour = 2, startMinute = 0, eventsFired = 0)
        assertNotNull(RecurrenceCalculator.nextTriggerEpochMs(rec, now.toInstant().toEpochMilli(), utc))
        assertNull(RecurrenceCalculator.nextTriggerEpochMs(rec.copy(eventsFired = 1), now.toInstant().toEpochMilli(), utc))
    }
}
