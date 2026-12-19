package com.example.reminder

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MedReminderApp
import com.example.data.repository.MedicationRepository
import com.example.domain.jalali.JalaliCalendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == null) return
        val pendingResult = goAsync()
        val app = context.applicationContext as MedReminderApp
        val repository = app.repository

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                processIntent(
                    context = context,
                    intent = intent,
                    repository = repository
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        suspend fun processIntent(
            context: Context,
            intent: Intent,
            repository: MedicationRepository,
            todayEpochDay: Long = JalaliCalendar.todayEpochDay(),
            nowMillis: Long = System.currentTimeMillis()
        ) {
            val action = intent.action ?: return
            val verification = NotificationSoundManager.verifyAndHealConfiguredSound(context, repository)
            if (verification.revertedFromTitle != null) {
                NotificationSoundManager.recordFallbackNotice(context, verification.revertedFromTitle)
            }
            val settings = verification.settings

            when (action) {
                ReminderScheduler.ACTION_DAILY_REMINDER -> {
                    if (settings.notificationsEnabled) {
                        repository.ensureTodayDosesMaterialized(todayEpochDay)
                        val pending = repository.getPendingDosesForDay(todayEpochDay)
                        val hasFutureSnooze = pending.any { (it.snoozeUntilMillis ?: 0L) > nowMillis }
                        if (pending.isNotEmpty() &&
                            settings.lastDailyNotificationEpochDay != todayEpochDay &&
                            !hasFutureSnooze
                        ) {
                            NotificationHelper.showTodayReminderNotification(
                                context = context,
                                pendingDoses = pending,
                                settings = settings,
                                isSmartFollowUp = false
                            )
                            repository.markDailyNotificationSent(todayEpochDay)
                            if (settings.smartReminderEnabled) {
                                val intervalMillis = settings.smartReminderIntervalHours.coerceIn(1, 8) * 3_600_000L
                                repository.startSmartReminderChain(
                                    epochDay = todayEpochDay,
                                    shownAtMillis = nowMillis,
                                    nextTriggerMillis = nowMillis + intervalMillis
                                )
                            }
                        }
                    }
                    ReminderScheduler.syncReminders(
                        context = context,
                        repository = repository,
                        isSystemWakeUp = false,
                        nowMillis = nowMillis,
                        todayEpochDay = todayEpochDay
                    )
                }

                ReminderScheduler.ACTION_SMART_REMINDER -> {
                    val expectedTrigger = intent.getLongExtra(ReminderScheduler.EXTRA_SMART_EXPECTED_TRIGGER, -1L)
                    if (!settings.notificationsEnabled ||
                        !settings.smartReminderEnabled ||
                        settings.smartReminderActiveEpochDay != todayEpochDay ||
                        settings.smartReminderNextTriggerMillis <= 0L
                    ) {
                        ReminderScheduler.cancelSmartReminderAlarm(context)
                        repository.clearSmartReminderChain()
                        return
                    }
                    if (expectedTrigger > 0L && expectedTrigger != settings.smartReminderNextTriggerMillis) {
                        return
                    }

                    repository.ensureTodayDosesMaterialized(todayEpochDay)
                    val pending = repository.getPendingDosesForDay(todayEpochDay)
                    val hasFutureSnooze = pending.any { (it.snoozeUntilMillis ?: 0L) > nowMillis }
                    if (pending.isEmpty() || hasFutureSnooze) {
                        ReminderScheduler.cancelSmartReminderAlarm(context)
                        repository.clearSmartReminderChain()
                    } else {
                        val nextAttempt = settings.smartReminderAttemptCount + 1
                        val intervalMillis = settings.smartReminderIntervalHours.coerceIn(1, 8) * 3_600_000L
                        val nextTrigger = nowMillis + intervalMillis
                        repository.advanceSmartReminderChain(
                            epochDay = todayEpochDay,
                            firedAtMillis = nowMillis,
                            nextTriggerMillis = nextTrigger,
                            attemptCount = nextAttempt
                        )
                        NotificationHelper.showTodayReminderNotification(
                            context = context,
                            pendingDoses = pending,
                            settings = settings,
                            isSmartFollowUp = true,
                            attemptNumber = nextAttempt
                        )
                    }
                    ReminderScheduler.syncReminders(
                        context = context,
                        repository = repository,
                        isSystemWakeUp = false,
                        nowMillis = nowMillis,
                        todayEpochDay = todayEpochDay
                    )
                }

                ReminderScheduler.ACTION_SNOOZE_REMINDER -> {
                    repository.clearSnoozeForDay(todayEpochDay)
                    repository.clearSmartReminderChain()
                    ReminderScheduler.cancelSmartReminderAlarm(context)
                    if (settings.notificationsEnabled) {
                        repository.ensureTodayDosesMaterialized(todayEpochDay)
                        val pending = repository.getPendingDosesForDay(todayEpochDay)
                        if (pending.isNotEmpty()) {
                            NotificationHelper.showTodayReminderNotification(
                                context = context,
                                pendingDoses = pending,
                                settings = settings,
                                isSmartFollowUp = false
                            )
                        } else {
                            NotificationHelper.cancelTodayNotification(context)
                        }
                    }
                    ReminderScheduler.syncReminders(
                        context = context,
                        repository = repository,
                        isSystemWakeUp = false,
                        nowMillis = nowMillis,
                        todayEpochDay = todayEpochDay
                    )
                }

                ReminderScheduler.ACTION_NOTIFICATION_MARK_TAKEN -> {
                    val doseId = intent.getLongExtra(ReminderScheduler.EXTRA_DOSE_ID, -1L)
                    if (doseId > 0L) {
                        repository.markDoseTaken(doseId)
                    }
                    repository.clearSmartReminderChain()
                    ReminderScheduler.cancelSmartReminderAlarm(context)
                    val remaining = repository.getPendingDosesForDay(todayEpochDay)
                    if (remaining.isEmpty()) {
                        NotificationHelper.cancelTodayNotification(context)
                        ReminderScheduler.cancelSnoozeAlarm(context)
                    } else {
                        NotificationHelper.cancelTodayNotification(context)
                    }
                    ReminderScheduler.syncReminders(
                        context = context,
                        repository = repository,
                        isSystemWakeUp = false,
                        nowMillis = nowMillis,
                        todayEpochDay = todayEpochDay
                    )
                }

                ReminderScheduler.ACTION_NOTIFICATION_SNOOZE -> {
                    val epochDay = intent.getLongExtra(ReminderScheduler.EXTRA_EPOCH_DAY, todayEpochDay)
                    repository.clearSmartReminderChain()
                    ReminderScheduler.cancelSmartReminderAlarm(context)
                    val pending = repository.getPendingDosesForDay(epochDay)
                    if (pending.isNotEmpty()) {
                        val targetMillis = repository.snoozePendingDosesForDay(
                            epochDay = epochDay,
                            snoozeHours = 1,
                            nowMillis = nowMillis
                        )
                        if (settings.notificationsEnabled) {
                            ReminderScheduler.scheduleSnoozeAlarm(context, targetMillis)
                        } else {
                            NotificationHelper.cancelTodayNotification(context)
                        }
                    } else {
                        NotificationHelper.cancelTodayNotification(context)
                    }
                    ReminderScheduler.syncReminders(
                        context = context,
                        repository = repository,
                        isSystemWakeUp = false,
                        nowMillis = nowMillis,
                        todayEpochDay = todayEpochDay
                    )
                }

                ReminderScheduler.ACTION_HEALTH_EVENT_REMINDER -> {
                    val eventId = intent.getLongExtra(ReminderScheduler.EXTRA_EVENT_ID, -1L)
                    if (eventId > 0L && settings.notificationsEnabled) {
                        val event = repository.getHealthEventById(eventId)
                        if (event != null && !event.isCompleted) {
                            NotificationHelper.showHealthEventNotification(context, event, settings)
                        }
                    }
                }

                ReminderScheduler.ACTION_HOURLY_ALARM -> {
                    val doseId = intent.getLongExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, -1L)
                    val expectedTrigger = intent.getLongExtra(ReminderScheduler.EXTRA_HOURLY_EXPECTED_TRIGGER, -1L)
                    ReminderScheduler.triggerHourlyAlarmNow(
                        context = context,
                        repository = repository,
                        doseId = doseId,
                        expectedTrigger = expectedTrigger,
                        nowMillis = nowMillis
                    )
                    ReminderScheduler.syncHourlyAlarms(
                        context = context,
                        repository = repository,
                        isSystemWakeUp = false,
                        nowMillis = nowMillis,
                        todayEpochDay = todayEpochDay
                    )
                }

                ReminderScheduler.ACTION_HOURLY_ALARM_DISMISS -> {
                    // Only silence current ringtone/notification; keep PENDING, inventory, and +5 min repeat intact!
                    val doseId = intent.getLongExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, -1L)
                    HourlyAlarmService.stop(context)
                    if (doseId > 0L) {
                        NotificationHelper.cancelHourlyAlarmNotification(context, doseId)
                    }
                }

                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_DATE_CHANGED,
                AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                    ReminderScheduler.syncReminders(
                        context = context,
                        repository = repository,
                        isSystemWakeUp = action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED,
                        nowMillis = nowMillis,
                        todayEpochDay = todayEpochDay
                    )
                }
            }
        }
    }
}
