package com.example.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.repository.MedicationRepository
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.model.DoseStatus
import com.example.domain.model.HealthEvent
import java.util.Calendar

object ReminderScheduler {

    const val ACTION_DAILY_REMINDER = "com.example.action.DAILY_REMINDER"
    const val ACTION_SNOOZE_REMINDER = "com.example.action.SNOOZE_REMINDER"
    const val ACTION_SMART_REMINDER = "com.example.action.SMART_REMINDER"
    const val ACTION_HEALTH_EVENT_REMINDER = "com.example.action.HEALTH_EVENT_REMINDER"
    const val ACTION_NOTIFICATION_MARK_TAKEN = "com.example.action.NOTIFICATION_MARK_TAKEN"
    const val ACTION_NOTIFICATION_SNOOZE = "com.example.action.NOTIFICATION_SNOOZE"
    const val ACTION_HOURLY_ALARM = "com.example.action.HOURLY_ALARM"
    const val ACTION_HOURLY_ALARM_DISMISS = "com.example.action.HOURLY_ALARM_DISMISS"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_DOSE_ID = "extra_dose_id"
    const val EXTRA_EPOCH_DAY = "extra_epoch_day"
    const val EXTRA_SMART_EXPECTED_TRIGGER = "extra_smart_expected_trigger"
    const val EXTRA_HOURLY_DOSE_ID = "extra_hourly_dose_id"
    const val EXTRA_HOURLY_EXPECTED_TRIGGER = "extra_hourly_expected_trigger"
    const val HOURLY_REPEAT_INTERVAL_MILLIS = 5 * 60_000L

    private const val REQUEST_CODE_DAILY = 2001
    private const val REQUEST_CODE_SNOOZE = 2002
    private const val REQUEST_CODE_SMART = 2003
    private const val ID_BAND_SPAN = 900_000L
    private const val REQUEST_CODE_EVENT_BASE = 10_000_000
    private const val REQUEST_CODE_HOURLY_ALARM_BASE = 11_000_000
    private const val REQUEST_CODE_HOURLY_SHOW_BASE = 12_000_000

    private fun boundedOffset(id: Long): Int = ((id % ID_BAND_SPAN) + ID_BAND_SPAN).toInt() % ID_BAND_SPAN.toInt()

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    suspend fun syncReminders(
        context: Context,
        repository: MedicationRepository,
        isSystemWakeUp: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ) {
        val verification = NotificationSoundManager.verifyAndHealConfiguredSound(context, repository)
        if (verification.revertedFromTitle != null) {
            NotificationSoundManager.recordFallbackNotice(context, verification.revertedFromTitle)
        }
        val settings = verification.settings
        val now = nowMillis

        // Sync hourly medication real alarms independently of daily notification settings
        syncHourlyAlarms(
            context = context,
            repository = repository,
            isSystemWakeUp = isSystemWakeUp,
            nowMillis = now,
            todayEpochDay = todayEpochDay
        )

        if (!settings.notificationsEnabled) {
            cancelDailyAlarm(context)
            cancelSnoozeAlarm(context)
            cancelSmartReminderAlarm(context)
            repository.clearSmartReminderChain()
            NotificationHelper.cancelTodayNotification(context)
            val upcoming = repository.getUpcomingUncompletedEvents(0L)
            upcoming.forEach { event ->
                cancelEventAlarm(context, event.id)
                NotificationHelper.cancelHealthEventNotification(context, event.id)
            }
            return
        }

        val today = todayEpochDay
        repository.ensureTodayDosesMaterialized(today)

        val pendingToday = repository.getPendingDosesForDay(today)
        if (pendingToday.isEmpty()) {
            NotificationHelper.cancelTodayNotification(context)
            cancelSnoozeAlarm(context)
        } else {
            val activeSnoozeMillis = pendingToday
                .mapNotNull { it.snoozeUntilMillis }
                .maxOrNull()
            if (activeSnoozeMillis != null && activeSnoozeMillis > now) {
                scheduleAlarm(
                    context = context,
                    action = ACTION_SNOOZE_REMINDER,
                    requestCode = REQUEST_CODE_SNOOZE,
                    triggerAtMillis = activeSnoozeMillis
                )
            } else {
                cancelSnoozeAlarm(context)
            }
        }

        var nextTriggerMillis: Long? = null
        val todayTriggerMillis = computeTriggerMillisForDay(
            targetEpochDay = today,
            hour = settings.reminderHour,
            minute = settings.reminderMinute
        )

        val hasActiveSnooze = pendingToday.any { (it.snoozeUntilMillis ?: 0L) > now }
        if (todayTriggerMillis > now &&
            settings.lastDailyNotificationEpochDay != today &&
            !hasActiveSnooze &&
            pendingToday.isNotEmpty()
        ) {
            nextTriggerMillis = todayTriggerMillis
        } else {
            for (offset in 1L..365L) {
                val candidateDay = today + offset
                if (repository.hasScheduledDosesOnDay(candidateDay, today)) {
                    nextTriggerMillis = computeTriggerMillisForDay(
                        targetEpochDay = candidateDay,
                        hour = settings.reminderHour,
                        minute = settings.reminderMinute
                    )
                    break
                }
            }
        }

        if (nextTriggerMillis != null) {
            scheduleAlarm(
                context = context,
                action = ACTION_DAILY_REMINDER,
                requestCode = REQUEST_CODE_DAILY,
                triggerAtMillis = nextTriggerMillis
            )
        } else {
            cancelDailyAlarm(context)
        }

        // Smart Reminder chain synchronization (optional companion layer)
        if (!settings.smartReminderEnabled ||
            pendingToday.isEmpty() ||
            hasActiveSnooze ||
            settings.smartReminderActiveEpochDay != today ||
            settings.smartReminderNextTriggerMillis <= 0L
        ) {
            cancelSmartReminderAlarm(context)
            if (settings.smartReminderActiveEpochDay != -1L || settings.smartReminderNextTriggerMillis != 0L) {
                repository.clearSmartReminderChain()
            }
        } else {
            val smartTrigger = settings.smartReminderNextTriggerMillis
            if (smartTrigger > now) {
                scheduleSmartReminderAlarm(context, smartTrigger)
            } else {
                val intervalMillis = settings.smartReminderIntervalHours.coerceIn(1, 8) * 3_600_000L
                val nextSmartTrigger = now + intervalMillis
                if (isSystemWakeUp) {
                    val nextAttempt = settings.smartReminderAttemptCount + 1
                    repository.advanceSmartReminderChain(
                        epochDay = today,
                        firedAtMillis = now,
                        nextTriggerMillis = nextSmartTrigger,
                        attemptCount = nextAttempt
                    )
                    NotificationHelper.showTodayReminderNotification(
                        context = context,
                        pendingDoses = pendingToday,
                        settings = settings,
                        isSmartFollowUp = true,
                        attemptNumber = nextAttempt
                    )
                    scheduleSmartReminderAlarm(context, nextSmartTrigger)
                } else {
                    val lastShown = settings.smartReminderLastShownMillis.takeIf { it > 0L } ?: now
                    repository.advanceSmartReminderChain(
                        epochDay = today,
                        firedAtMillis = lastShown,
                        nextTriggerMillis = nextSmartTrigger,
                        attemptCount = settings.smartReminderAttemptCount
                    )
                    scheduleSmartReminderAlarm(context, nextSmartTrigger)
                }
            }
        }

        // Sync upcoming health events
        val upcomingEvents = repository.getUpcomingUncompletedEvents(now)
        upcomingEvents.forEach { event ->
            scheduleEventAlarm(context, event)
        }
    }

    fun scheduleEventAlarm(context: Context, event: HealthEvent) {
        cancelEventAlarm(context, event.id)
        if (event.isCompleted || event.reminderTriggerMillis <= System.currentTimeMillis()) {
            return
        }
        scheduleAlarm(
            context = context,
            action = ACTION_HEALTH_EVENT_REMINDER,
            requestCode = REQUEST_CODE_EVENT_BASE + boundedOffset(event.id),
            triggerAtMillis = event.reminderTriggerMillis,
            eventId = event.id
        )
    }

    fun cancelEventAlarm(context: Context, eventId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_HEALTH_EVENT_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_EVENT_BASE + boundedOffset(eventId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun scheduleSnoozeAlarm(context: Context, triggerAtMillis: Long) {
        NotificationHelper.cancelTodayNotification(context)
        scheduleAlarm(
            context = context,
            action = ACTION_SNOOZE_REMINDER,
            requestCode = REQUEST_CODE_SNOOZE,
            triggerAtMillis = triggerAtMillis
        )
    }

    fun cancelDailyAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_DAILY_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_DAILY,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun cancelSnoozeAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun scheduleSmartReminderAlarm(context: Context, triggerAtMillis: Long) {
        scheduleAlarm(
            context = context,
            action = ACTION_SMART_REMINDER,
            requestCode = REQUEST_CODE_SMART,
            triggerAtMillis = triggerAtMillis,
            smartExpectedTrigger = triggerAtMillis
        )
    }

    fun cancelSmartReminderAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_SMART_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SMART,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    suspend fun syncHourlyAlarms(
        context: Context,
        repository: MedicationRepository,
        isSystemWakeUp: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long = JalaliCalendar.epochDayFromMillis(nowMillis)
    ) {
        repository.ensureHourlyDosesSynced(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
        val pendingHourly = repository.getPendingHourlyDosesForAlarms()
        for (dose in pendingHourly) {
            val effectiveTrigger = dose.nextAlarmTriggerMillis.takeIf { it > 0L } ?: dose.scheduledAtMillis
            if (effectiveTrigger > nowMillis) {
                scheduleHourlyAlarm(context, dose.id, effectiveTrigger)
            } else if (isSystemWakeUp) {
                triggerHourlyAlarmNow(
                    context = context,
                    repository = repository,
                    doseId = dose.id,
                    expectedTrigger = effectiveTrigger,
                    nowMillis = nowMillis
                )
            } else {
                val healedTrigger = nowMillis + HOURLY_REPEAT_INTERVAL_MILLIS
                repository.updateHourlyNextAlarmTrigger(dose.id, healedTrigger)
                scheduleHourlyAlarm(context, dose.id, healedTrigger)
            }
        }
    }

    suspend fun triggerHourlyAlarmNow(
        context: Context,
        repository: MedicationRepository,
        doseId: Long,
        expectedTrigger: Long,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (doseId <= 0L) return
        val existing = repository.getHourlyDoseRecordById(doseId) ?: return
        if (existing.status != DoseStatus.PENDING) {
            cancelHourlyAlarm(context, doseId)
            return
        }
        val medId = existing.hourlyMedicationId ?: return
        val med = repository.getHourlyMedicationById(medId)
        if (med == null || !med.isActive) {
            cancelHourlyAlarm(context, doseId)
            return
        }
        if (expectedTrigger > 0L && existing.nextAlarmTriggerMillis > 0L && expectedTrigger != existing.nextAlarmTriggerMillis) {
            return
        }

        val updated = repository.recordHourlyAlarmTriggered(doseId, nowMillis) ?: return
        scheduleHourlyAlarm(context, doseId, updated.nextAlarmTriggerMillis)
        NotificationHelper.showHourlyAlarmNotification(
            context = context,
            doseId = doseId,
            medName = updated.medicationNameSnapshot,
            scheduledHour = updated.scheduledHour,
            scheduledMinute = updated.scheduledMinute,
            attemptCount = updated.alarmAttemptCount
        )
        HourlyAlarmService.start(
            context = context,
            doseId = doseId,
            medName = updated.medicationNameSnapshot,
            scheduledHour = updated.scheduledHour,
            scheduledMinute = updated.scheduledMinute,
            attemptCount = updated.alarmAttemptCount
        )
    }

    fun scheduleHourlyAlarm(context: Context, doseId: Long, triggerAtMillis: Long) {
        if (doseId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_HOURLY_ALARM
            putExtra(EXTRA_HOURLY_DOSE_ID, doseId)
            putExtra(EXTRA_HOURLY_EXPECTED_TRIGGER, triggerAtMillis)
        }
        val offset = boundedOffset(doseId)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_HOURLY_ALARM_BASE + offset,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_HOURLY_SHOW_BASE + offset,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(NotificationHelper.EXTRA_OPEN_TODAY, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val scheduledClock = runCatching {
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                pendingIntent
            )
            true
        }.getOrDefault(false)

        if (!scheduledClock) {
            if (canScheduleExactAlarms(context)) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } catch (_: SecurityException) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }
    }

    fun cancelHourlyAlarm(context: Context, doseId: Long) {
        if (doseId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_HOURLY_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_HOURLY_ALARM_BASE + boundedOffset(doseId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
        NotificationHelper.cancelHourlyAlarmNotification(context, doseId)
    }

    fun cancelHourlyAlarms(context: Context, doseIds: List<Long>) {
        if (doseIds.isEmpty()) return
        doseIds.forEach { cancelHourlyAlarm(context, it) }
        HourlyAlarmService.stop(context)
    }

    fun cancelAllAlarms(
        context: Context,
        eventIds: List<Long>,
        hourlyDoseIds: List<Long> = emptyList()
    ) {
        cancelDailyAlarm(context)
        cancelSnoozeAlarm(context)
        cancelSmartReminderAlarm(context)
        eventIds.forEach { eventId ->
            cancelEventAlarm(context, eventId)
        }
        cancelHourlyAlarms(context, hourlyDoseIds)
        HourlyAlarmService.stop(context)
        NotificationHelper.cancelAllNotifications(context)
    }

    private fun scheduleAlarm(
        context: Context,
        action: String,
        requestCode: Int,
        triggerAtMillis: Long,
        eventId: Long? = null,
        smartExpectedTrigger: Long? = null
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            this.action = action
            if (eventId != null) {
                putExtra(EXTRA_EVENT_ID, eventId)
            }
            if (smartExpectedTrigger != null) {
                putExtra(EXTRA_SMART_EXPECTED_TRIGGER, smartExpectedTrigger)
            }
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (canScheduleExactAlarms(context)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun computeTriggerMillisForDay(
        targetEpochDay: Long,
        hour: Int,
        minute: Int
    ): Long {
        val (gy, gm, gd) = JalaliCalendar.jdnToGregorian(targetEpochDay + 2440588L)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
