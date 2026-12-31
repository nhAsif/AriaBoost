package com.ariaboost.app.component.scheduler

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

object RecurrenceCalculator {
    /**
     * Computes the next trigger timestamp in epoch milliseconds strictly after [afterEpochMs],
     * or null if the recurrence end condition has been reached.
     */
    fun nextTriggerEpochMs(
        recurrence: ScheduleRecurrence,
        afterEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (recurrence.endType == RecurrenceEndType.FOR_N_EVENTS &&
            recurrence.eventsFired >= recurrence.endMaxEvents.coerceAtLeast(1)
        ) {
            return null
        }

        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(afterEpochMs), zoneId)
        val interval = recurrence.interval.coerceAtLeast(1)
        val hour = recurrence.startHour.coerceIn(0, 23)
        val minute = recurrence.startMinute.coerceIn(0, 59)

        val candidate: ZonedDateTime = when (recurrence.type) {
            RecurrenceType.ONE_TIME -> {
                if (recurrence.eventsFired > 0) return null
                val todayTarget = atLocalTime(now.toLocalDate(), hour, minute, zoneId)
                if (todayTarget.isAfter(now)) todayTarget
                else atLocalTime(now.toLocalDate().plusDays(1), hour, minute, zoneId)
            }

            RecurrenceType.HOURLY -> {
                val base = now.withMinute(minute).withSecond(0).withNano(0)
                if (base.isAfter(now)) base else base.plusHours(interval.toLong())
            }

            RecurrenceType.DAILY -> {
                val todayTarget = atLocalTime(now.toLocalDate(), hour, minute, zoneId)
                if (todayTarget.isAfter(now)) todayTarget
                else atLocalTime(now.toLocalDate().plusDays(interval.toLong()), hour, minute, zoneId)
            }

            RecurrenceType.WEEKLY -> {
                val targetDays = recurrence.daysOfWeek
                    .filter { it in 1..7 }
                    .toSortedSet()
                    .ifEmpty { sortedSetOf(now.dayOfWeek.value) }
                findNextWeekly(now, hour, minute, interval, targetDays, zoneId)
            }

            RecurrenceType.MONTHLY_DAY -> {
                nextMonthlyDay(now, hour, minute, interval, recurrence.monthlyDay, zoneId) ?: return null
            }

            RecurrenceType.MONTHLY_NTH_WEEKDAY -> {
                nextMonthlyNthWeekday(now, hour, minute, interval, recurrence.monthlyNthWeek, recurrence.monthlyWeekday, zoneId)
                    ?: return null
            }

            RecurrenceType.YEARLY -> {
                nextYearly(now, hour, minute, interval, zoneId) ?: return null
            }
        }

        val epochMs = candidate.toInstant().toEpochMilli()
        if (recurrence.endType == RecurrenceEndType.UNTIL_DATE) {
            val until = recurrence.endUntilEpochMs
            if (until != null && epochMs > until) return null
        }
        return epochMs
    }

    /**
     * Computes the next stop time after [startEpochMs] for a daily stop window ([stopHour]:[stopMinute]).
     * If stop time is earlier than or equal to start time-of-day, it rolls to the next day.
     */
    fun nextStopEpochMs(
        startEpochMs: Long,
        stopHour: Int,
        stopMinute: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val start = ZonedDateTime.ofInstant(Instant.ofEpochMilli(startEpochMs), zoneId)
        val sameDay = atLocalTime(start.toLocalDate(), stopHour.coerceIn(0, 23), stopMinute.coerceIn(0, 59), zoneId)
        val stop = if (sameDay.isAfter(start)) sameDay
        else atLocalTime(start.toLocalDate().plusDays(1), stopHour.coerceIn(0, 23), stopMinute.coerceIn(0, 59), zoneId)
        return stop.toInstant().toEpochMilli()
    }

    private fun findNextWeekly(
        now: ZonedDateTime,
        hour: Int,
        minute: Int,
        intervalWeeks: Int,
        targetDays: Set<Int>,
        zoneId: ZoneId,
    ): ZonedDateTime {
        // Check remaining days in current week first.
        val currentIso = now.dayOfWeek.value
        for (iso in targetDays) {
            if (iso >= currentIso) {
                val date = now.toLocalDate().plusDays((iso - currentIso).toLong())
                val dt = atLocalTime(date, hour, minute, zoneId)
                if (dt.isAfter(now)) return dt
            }
        }
        // Otherwise jump to the start of the week + intervalWeeks.
        val mondayOfThisWeek = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val targetWeekMonday = mondayOfThisWeek.plusWeeks(intervalWeeks.toLong())
        val firstDay = targetDays.first()
        return atLocalTime(targetWeekMonday.plusDays((firstDay - 1).toLong()), hour, minute, zoneId)
    }

    private fun nthWeekdayOfMonth(ym: YearMonth, nth: Int, dow: DayOfWeek): LocalDate? {
        return if (nth == -1) {
            ym.atEndOfMonth().with(TemporalAdjusters.previousOrSame(dow))
        } else {
            val safeNth = nth.coerceIn(1, 5)
            val date = ym.atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(safeNth, dow))
            if (date.month == ym.month) date else null
        }
    }

    private fun nextMonthlyDay(
        now: ZonedDateTime,
        hour: Int,
        minute: Int,
        interval: Int,
        targetDayRaw: Int,
        zoneId: ZoneId,
    ): ZonedDateTime? {
        val targetDay = targetDayRaw.coerceIn(1, 31)
        var ym = YearMonth.from(now)
        repeat(24) {
            val day = targetDay.coerceAtMost(ym.lengthOfMonth())
            val dt = atLocalTime(ym.atDay(day), hour, minute, zoneId)
            if (dt.isAfter(now)) return dt
            ym = ym.plusMonths(interval.toLong())
        }
        return null
    }

    private fun nextMonthlyNthWeekday(
        now: ZonedDateTime,
        hour: Int,
        minute: Int,
        interval: Int,
        nthWeek: Int,
        weekdayIso: Int,
        zoneId: ZoneId,
    ): ZonedDateTime? {
        val dow = DayOfWeek.of(weekdayIso.coerceIn(1, 7))
        var ym = YearMonth.from(now)
        repeat(24) {
            val date = nthWeekdayOfMonth(ym, nthWeek, dow)
            if (date != null) {
                val dt = atLocalTime(date, hour, minute, zoneId)
                if (dt.isAfter(now)) return dt
            }
            ym = ym.plusMonths(interval.toLong())
        }
        return null
    }

    private fun nextYearly(
        now: ZonedDateTime,
        hour: Int,
        minute: Int,
        interval: Int,
        zoneId: ZoneId,
    ): ZonedDateTime? {
        val month = now.monthValue
        val day = now.dayOfMonth
        var year = now.year
        repeat(10) {
            val ym = YearMonth.of(year, month)
            val safeDay = day.coerceAtMost(ym.lengthOfMonth())
            val dt = atLocalTime(LocalDate.of(year, month, safeDay), hour, minute, zoneId)
            if (dt.isAfter(now)) return dt
            year += interval
        }
        return null
    }

    private fun atLocalTime(date: LocalDate, hour: Int, minute: Int, zoneId: ZoneId): ZonedDateTime {
        return date.atTime(hour, minute).atZone(zoneId)
    }
}
