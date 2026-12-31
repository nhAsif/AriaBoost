package com.ariaboost.app.component.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.ariaboost.app.component.downloads.ScheduleConfigEntity

object SchedulerAlarmManager {
    const val ACTION_START_SCHEDULE = "com.ariaboost.app.action.SCHEDULER_START"
    const val ACTION_STOP_SCHEDULE = "com.ariaboost.app.action.SCHEDULER_STOP"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"

    private const val REQ_CODE_START = 4101
    private const val REQ_CODE_STOP = 4102

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    fun exactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun batteryOptimizationSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun scheduleNext(
        context: Context,
        config: ScheduleConfigEntity,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Long? {
        val appContext = context.applicationContext
        if (!config.enabled) {
            cancel(appContext, config.id)
            return null
        }

        val recurrence = config.toRecurrence()
        val nextStart = RecurrenceCalculator.nextTriggerEpochMs(recurrence, nowEpochMs)
        if (nextStart == null) {
            cancel(appContext, config.id)
            return null
        }

        scheduleExact(
            context = appContext,
            triggerAtMs = nextStart,
            pendingIntent = buildPendingIntent(appContext, ACTION_START_SCHEDULE, config.id, REQ_CODE_START),
            useAlarmClock = config.useAlarmClock,
        )

        if (config.stopEnabled) {
            val nextStop = RecurrenceCalculator.nextStopEpochMs(nextStart, config.stopHour, config.stopMinute)
            scheduleExact(
                context = appContext,
                triggerAtMs = nextStop,
                pendingIntent = buildPendingIntent(appContext, ACTION_STOP_SCHEDULE, config.id, REQ_CODE_STOP),
                useAlarmClock = config.useAlarmClock,
            )
        } else {
            cancelIntent(appContext, ACTION_STOP_SCHEDULE, config.id, REQ_CODE_STOP)
        }
        return nextStart
    }

    fun cancel(context: Context, scheduleId: String = "default") {
        val appContext = context.applicationContext
        cancelIntent(appContext, ACTION_START_SCHEDULE, scheduleId, REQ_CODE_START)
        cancelIntent(appContext, ACTION_STOP_SCHEDULE, scheduleId, REQ_CODE_STOP)
    }

    private fun scheduleExact(
        context: Context,
        triggerAtMs: Long,
        pendingIntent: PendingIntent,
        useAlarmClock: Boolean,
    ) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching {
            if (useAlarmClock) {
                val showIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                val showPi = showIntent?.let {
                    PendingIntent.getActivity(
                        context,
                        0,
                        it,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                }
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMs, showPi), pendingIntent)
            } else if (canScheduleExactAlarms(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            }
        }
    }

    private fun buildPendingIntent(
        context: Context,
        action: String,
        scheduleId: String,
        reqCode: Int,
    ): PendingIntent {
        val intent = Intent(context, SchedulerReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode + scheduleId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancelIntent(
        context: Context,
        action: String,
        scheduleId: String,
        reqCode: Int,
    ) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = buildPendingIntent(context, action, scheduleId, reqCode)
        am.cancel(pi)
        pi.cancel()
    }
}

fun ScheduleConfigEntity.toRecurrence(): ScheduleRecurrence {
    val type = runCatching { RecurrenceType.valueOf(recurrenceType) }.getOrDefault(RecurrenceType.DAILY)
    val endType = runCatching { RecurrenceEndType.valueOf(endType) }.getOrDefault(RecurrenceEndType.FOREVER)
    val days = daysOfWeekCsv
        .split(',')
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..7 }
        .toSet()
    return ScheduleRecurrence(
        type = type,
        startHour = startHour,
        startMinute = startMinute,
        interval = interval,
        daysOfWeek = days,
        monthlyDay = monthlyDay,
        monthlyNthWeek = monthlyNthWeek,
        monthlyWeekday = monthlyWeekday,
        endType = endType,
        endMaxEvents = endMaxEvents,
        endUntilEpochMs = endUntilEpochMs,
        eventsFired = eventsFired,
    )
}
