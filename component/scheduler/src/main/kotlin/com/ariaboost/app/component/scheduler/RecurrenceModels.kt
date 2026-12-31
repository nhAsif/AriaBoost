package com.ariaboost.app.component.scheduler

enum class RecurrenceType(val label: String) {
    ONE_TIME("One-time"),
    HOURLY("Hourly"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY_DAY("Monthly (by day)"),
    MONTHLY_NTH_WEEKDAY("Monthly (by weekday)"),
    YEARLY("Yearly"),
}

enum class RecurrenceEndType(val label: String) {
    FOREVER("Forever"),
    FOR_N_EVENTS("For N events"),
    UNTIL_DATE("Until date"),
}

data class ScheduleRecurrence(
    val type: RecurrenceType = RecurrenceType.DAILY,
    val startHour: Int = 2,
    val startMinute: Int = 0,
    val interval: Int = 1,
    /** ISO-8601 day of week values: 1 = Monday .. 7 = Sunday. */
    val daysOfWeek: Set<Int> = emptySet(),
    /** 1..31 for MONTHLY_DAY. Clamped to month length (e.g., 28/29 for Feb). */
    val monthlyDay: Int = 1,
    /** 1..4 for 1st..4th, or -1 for last weekday of month. */
    val monthlyNthWeek: Int = 1,
    /** ISO-8601 day of week: 1 = Monday .. 7 = Sunday. */
    val monthlyWeekday: Int = 1,
    val endType: RecurrenceEndType = RecurrenceEndType.FOREVER,
    val endMaxEvents: Int = 1,
    val endUntilEpochMs: Long? = null,
    val eventsFired: Int = 0,
)
