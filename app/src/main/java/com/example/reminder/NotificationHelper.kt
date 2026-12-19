package com.example.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toPersianString
import com.example.domain.model.DoseItem
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.UserSettings

object NotificationHelper {

    const val CHANNEL_ID = NotificationSoundManager.BASE_MED_CHANNEL_ID
    const val EVENT_CHANNEL_ID = NotificationSoundManager.BASE_EVENT_CHANNEL_ID
    const val NOTIFICATION_ID_TODAY = 1001
    const val NOTIFICATION_ID_TEST_SOUND = 1099
    private const val ID_BAND_SPAN = 900_000L
    private const val NOTIFICATION_ID_EVENT_BASE = 1_000_000
    private const val REQUEST_CODE_EVENT_CONTENT_BASE = 2_000_000
    private const val NOTIFICATION_ID_HOURLY_ALARM_BASE = 3_000_000
    private const val REQUEST_CODE_HOURLY_CONTENT_BASE = 4_000_000
    private const val REQUEST_CODE_HOURLY_FULLSCREEN_BASE = 5_000_000
    private const val REQUEST_CODE_HOURLY_DISMISS_BASE = 6_000_000
    const val EXTRA_OPEN_TODAY = "extra_open_today"
    const val EXTRA_OPEN_EVENT_ID = "extra_open_event_id"

    private fun boundedOffset(id: Long): Int = ((id % ID_BAND_SPAN) + ID_BAND_SPAN).toInt() % ID_BAND_SPAN.toInt()

    fun hourlyNotificationId(doseId: Long): Int = NOTIFICATION_ID_HOURLY_ALARM_BASE + boundedOffset(doseId)

    fun eventNotificationId(eventId: Long): Int = NOTIFICATION_ID_EVENT_BASE + boundedOffset(eventId)

    fun createNotificationChannel(
        context: Context,
        settings: UserSettings = UserSettings()
    ) {
        NotificationSoundManager.ensureChannelsForSettings(context, settings)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showTodayReminderNotification(
        context: Context,
        pendingDoses: List<DoseItem>,
        settings: UserSettings = UserSettings(),
        isSmartFollowUp: Boolean = false,
        attemptNumber: Int = 0
    ) {
        if (pendingDoses.isEmpty()) {
            cancelTodayNotification(context)
            return
        }
        if (!hasNotificationPermission(context)) return

        createNotificationChannel(context, settings)
        val channelId = NotificationSoundManager.medChannelId(settings.notificationChannelVersion)
        val soundUri = NotificationSoundManager.resolveChannelSoundUri(context, settings)
        val today = pendingDoses.first().scheduledEpochDay

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TODAY, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_NOTIFICATION_SNOOZE
            putExtra(ReminderScheduler.EXTRA_EPOCH_DAY, today)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            102,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title: String
        val body: String
        val bigText: String

        if (pendingDoses.size == 1) {
            val dose = pendingDoses.first()
            val qtySuffix = if (dose.isManual && dose.doseQuantity > 1) {
                " (${dose.doseQuantity.toPersianString()} عدد)"
            } else ""
            if (isSmartFollowUp) {
                title = "یادآور هوشمند مصرف دارو"
                body = "نوبت ${dose.medicationName}$qtySuffix هنوز ثبت نشده است."
                val attemptText = if (attemptNumber > 0) " (نوبت ${attemptNumber.toPersianString()})" else ""
                bigText = "$body\nیادآوری مجدد هوشمند$attemptText • در صورت مصرف، «خوردم» یا برای تعویق «بعداً یادآوری کن» را بزنید."
            } else {
                title = "یادآوری مصرف دارو"
                body = "زمان مصرف ${dose.medicationName}$qtySuffix فرارسیده است."
                bigText = "$body\nبرای ثبت مصرف یا یادآوری مجدد لمس کنید."
            }
        } else {
            val names = pendingDoses.joinToString("، ") { it.medicationName }
            if (isSmartFollowUp) {
                title = "یادآور هوشمند ${pendingDoses.size.toPersianString()} داروی امروز"
                body = "داروهای منتظر ثبت مصرف: $names"
                bigText = pendingDoses.joinToString("\n") { "• ${it.medicationName}" } +
                    "\nیادآوری مجدد هوشمند برای نوبت‌های باقی‌مانده امروز."
            } else {
                title = "یادآوری ${pendingDoses.size.toPersianString()} داروی امروز"
                body = "داروهای در انتظار مصرف: $names"
                bigText = pendingDoses.joinToString("\n") { "• ${it.medicationName}" } +
                    "\nبرای مدیریت مصرف داروها لمس کنید."
            }
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setVibrate(longArrayOf(0L, 250L, 150L, 250L))

        if (pendingDoses.size == 1) {
            val singleDose = pendingDoses.first()
            val takeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_NOTIFICATION_MARK_TAKEN
                putExtra(ReminderScheduler.EXTRA_DOSE_ID, singleDose.id)
                putExtra(ReminderScheduler.EXTRA_EPOCH_DAY, singleDose.scheduledEpochDay)
            }
            val takePendingIntent = PendingIntent.getBroadcast(
                context,
                101,
                takeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                R.drawable.ic_notification_pill,
                "خوردم",
                takePendingIntent
            )
        }
        builder.addAction(
            R.drawable.ic_notification_pill,
            "بعداً یادآوری کن",
            snoozePendingIntent
        )

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(soundUri, AudioManager.STREAM_NOTIFICATION)
        }

        try {
            val manager = NotificationManagerCompat.from(context)
            if (isSmartFollowUp) {
                manager.cancel(NOTIFICATION_ID_TODAY)
            }
            manager.notify(NOTIFICATION_ID_TODAY, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun cancelTodayNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_TODAY)
    }

    fun showHealthEventNotification(
        context: Context,
        event: HealthEvent,
        settings: UserSettings = UserSettings()
    ) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannel(context, settings)
        val channelId = NotificationSoundManager.eventChannelId(settings.notificationChannelVersion)
        val soundUri = NotificationSoundManager.resolveChannelSoundUri(context, settings)

        val notificationId = eventNotificationId(event.id)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_EVENT_ID, event.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_EVENT_CONTENT_BASE + boundedOffset(event.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dateLabel = JalaliCalendar.fromEpochDay(event.scheduledEpochDay).formatLong()
        val timeLabel = formatPersianTime(event.eventHour, event.eventMinute)
        val title = "${event.eventType.persianLabel}: ${event.title}"
        val body = buildString {
            append(dateLabel)
            if (event.eventType == HealthEventType.MEDICATION) {
                if (event.doseQuantity > 1) {
                    append(" • ${event.doseQuantity.toPersianString()} عدد")
                }
                append(" • ساعت ${formatPersianTime(event.customReminderHour, event.customReminderMinute)}")
            } else if (event.eventType != HealthEventType.PHARMACY_PURCHASE) {
                append(" • ساعت $timeLabel")
            }
            if (event.location.isNotBlank()) {
                append(" • ${event.location}")
            }
        }
        val expanded = buildString {
            append(body)
            if (event.notes.isNotBlank()) {
                append("\nیادداشت: ${event.notes}")
            }
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setVibrate(longArrayOf(0L, 250L, 150L, 250L))

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(soundUri, AudioManager.STREAM_NOTIFICATION)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showTestSoundNotification(
        context: Context,
        settings: UserSettings
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannel(context, settings)

        val channelId = NotificationSoundManager.medChannelId(settings.notificationChannelVersion)
        val soundUri = NotificationSoundManager.resolveChannelSoundUri(context, settings)
        val soundTitle = NotificationSoundManager.displayTitleFor(settings)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1099,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle("اعلان آزمایشی یادآور دارو")
            .setContentText("صدای فعال: $soundTitle")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "صدای فعال فعلی: $soundTitle\nاین اعلان برای آزمایش پخش صدای واقعی یادآورها ارسال شده است."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setVibrate(longArrayOf(0L, 200L, 120L, 200L))

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(soundUri, AudioManager.STREAM_NOTIFICATION)
        }

        return try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_TEST_SOUND)
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_TEST_SOUND, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun buildHourlyAlarmNotification(
        context: Context,
        doseId: Long,
        medName: String,
        scheduledHour: Int,
        scheduledMinute: Int,
        attemptCount: Int
    ): android.app.Notification {
        NotificationSoundManager.ensureHourlyAlarmChannel(context)
        val timeLabel = formatPersianTime(scheduledHour, scheduledMinute)
        val repeatInfo = if (attemptCount > 1) {
            " • یادآوری مجدد (زنگ ${attemptCount.toPersianString()})"
        } else {
            ""
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TODAY, true)
        }
        val offset = boundedOffset(doseId)
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_HOURLY_CONTENT_BASE + offset,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fullScreenIntent = Intent(context, HourlyAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, doseId)
            putExtra(HourlyAlarmService.EXTRA_MED_NAME, medName)
            putExtra(HourlyAlarmService.EXTRA_SCHEDULED_HOUR, scheduledHour)
            putExtra(HourlyAlarmService.EXTRA_SCHEDULED_MINUTE, scheduledMinute)
            putExtra(HourlyAlarmService.EXTRA_ATTEMPT_COUNT, attemptCount)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_HOURLY_FULLSCREEN_BASE + offset,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_HOURLY_ALARM_DISMISS
            putExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, doseId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_HOURLY_DISMISS_BASE + offset,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, NotificationSoundManager.BASE_HOURLY_ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle("آلارم مصرف ساعتی: $medName")
            .setContentText("نوبت ساعت $timeLabel$repeatInfo — برای ثبت «خوردم» وارد برنامه شوید.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "زمان مصرف داروی «$medName» (ساعت $timeLabel) فرا رسیده است$repeatInfo.\n" +
                        "تا زمانی که وارد برنامه نشوید و دکمه «خوردم» را نزنید، این آلارم هر ۵ دقیقه تکرار می‌شود."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setDeleteIntent(dismissPendingIntent)
            .addAction(
                R.drawable.ic_notification_pill,
                "قطع موقت زنگ",
                dismissPendingIntent
            )
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setVibrate(longArrayOf(0L, 400L, 250L, 400L))
            .build()
    }

    fun showHourlyAlarmNotification(
        context: Context,
        doseId: Long,
        medName: String,
        scheduledHour: Int,
        scheduledMinute: Int,
        attemptCount: Int
    ) {
        if (!hasNotificationPermission(context)) return
        val notification = buildHourlyAlarmNotification(
            context = context,
            doseId = doseId,
            medName = medName,
            scheduledHour = scheduledHour,
            scheduledMinute = scheduledMinute,
            attemptCount = attemptCount
        )
        try {
            NotificationManagerCompat.from(context)
                .notify(hourlyNotificationId(doseId), notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun cancelHourlyAlarmNotification(context: Context, doseId: Long) {
        NotificationManagerCompat.from(context).cancel(hourlyNotificationId(doseId))
    }

    fun cancelHealthEventNotification(context: Context, eventId: Long) {
        NotificationManagerCompat.from(context).cancel(eventNotificationId(eventId))
    }

    fun cancelAllNotifications(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }
}
