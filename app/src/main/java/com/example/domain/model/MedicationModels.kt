package com.example.domain.model

enum class DoseStatus(val persianLabel: String) {
    PENDING("در انتظار مصرف"),
    TAKEN("مصرف‌شده"),
    MISSED("مصرف‌نشده"),
    SCHEDULED("برنامه‌ریزی‌شده")
}

enum class ThemeMode(val persianLabel: String) {
    LIGHT("روشن"),
    DARK("تاریک"),
    SYSTEM("هماهنگ با سیستم")
}

enum class AppFontFamily(val persianLabel: String, val description: String) {
    VAZIRMATN("وزیر", "پیش‌فرض برنامه — متعادل، خوانا و استاندارد برای متون روزانه"),
    IRAN_YEKAN("ایران یکان", "مدرن و مهندسی‌شده با خوانایی بالا در صفحات و فهرست‌ها"),
    LALEZAR("لاله‌زار", "چشم‌نواز، پرقدرت و امروزی با شخصیت بصری خاص"),
    TITR("تیتر", "رسمی، درشت و شاخص برای خوانایی سریع عنوان‌ها و اعداد"),
    KOODAK("کودک", "نرم، صمیمی و گرد برای حس دوستانه در مطالعه"),
    ORDIBEHESHT("اردبیهشت", "شاخص و زیبا با خوانایی مناسب در متون فارسی")
}

enum class NotificationSoundSource(val persianLabel: String) {
    DEFAULT("صدای پیش‌فرض گوشی"),
    SYSTEM("صدای سیستمی"),
    CUSTOM_FILE("فایل صوتی شخصی")
}

enum class HealthEventType(val persianLabel: String) {
    MEDICATION("مصرف دارو"),
    DOCTOR_VISIT("وقت دکتر"),
    FACIAL_APPOINTMENT("وقت فیشیال"),
    LASER_APPOINTMENT("وقت لیزر"),
    LAB_TEST("آزمایش"),
    INJECTION_VACCINE("تزریق و واکسن"),
    PHARMACY_PURCHASE("خرید دارو"),
    OTHER("سایر رویدادها")
}

enum class EventReminderOption(val persianLabel: String) {
    CUSTOM_TIME("در زمان دلخواه"),
    FIFTEEN_MIN_BEFORE("۱۵ دقیقه قبل"),
    THIRTY_MIN_BEFORE("۳۰ دقیقه قبل"),
    ONE_HOUR_BEFORE("یک ساعت قبل"),
    TWO_HOURS_BEFORE("دو ساعت قبل"),
    ONE_DAY_BEFORE("یک روز قبل")
}

data class Medication(
    val id: Long = 0,
    val name: String,
    val isUnlimited: Boolean,
    val totalQuantity: Int,
    val remainingQuantity: Int,
    val intervalDays: Int,
    val startEpochDay: Long,
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val consumedCount: Int
        get() = if (isUnlimited) 0 else (totalQuantity - remainingQuantity).coerceAtLeast(0)
}

data class DoseItem(
    val id: Long, // 0 if projected (future/past unmaterialized), > 0 if persisted in Room
    val medicationId: Long?,
    val medicationName: String,
    val isManual: Boolean,
    val isUnlimited: Boolean,
    val remainingQuantity: Int,
    val doseQuantity: Int,
    val scheduledEpochDay: Long,
    val status: DoseStatus,
    val reminderHour: Int,
    val reminderMinute: Int,
    val snoozeUntilMillis: Long?,
    val takenCount: Int,
    val takenAtMillis: Long?,
    val notes: String = ""
)

data class MissedPastDoseItem(
    val doseRecordId: Long, // 0 if unmaterialized past scheduled day, > 0 if stored in dose_records
    val medicationId: Long,
    val medicationName: String,
    val scheduledEpochDay: Long,
    val intervalDays: Int,
    val isUnlimited: Boolean,
    val remainingQuantity: Int,
    val totalQuantity: Int,
    val reminderHour: Int,
    val reminderMinute: Int
)

data class HealthEvent(
    val id: Long = 0,
    val eventType: HealthEventType,
    val title: String,
    val scheduledEpochDay: Long,
    val eventHour: Int,
    val eventMinute: Int,
    val doseQuantity: Int = 1,
    val location: String = "",
    val notes: String = "",
    val reminderOption: EventReminderOption = EventReminderOption.CUSTOM_TIME,
    val customReminderHour: Int = 12,
    val customReminderMinute: Int = 0,
    val reminderTriggerMillis: Long = 0L,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class HourlyStartMode(val persianLabel: String) {
    NOW("شروع از همین الان"),
    TODAY_AT_TIME("شروع از امروز در ساعت انتخابی"),
    TOMORROW_AT_TIME("شروع از فردا در ساعت انتخابی"),
    YESTERDAY_AT_TIME("شروع از روز قبل در ساعت انتخابی")
}

data class HourlyMedication(
    val id: Long = 0,
    val name: String,
    val isUnlimited: Boolean,
    val totalQuantity: Int,
    val remainingQuantity: Int,
    val intervalHours: Int,
    val startAtMillis: Long,
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val consumedCount: Int
        get() = if (isUnlimited) 0 else (totalQuantity - remainingQuantity).coerceAtLeast(0)
}

data class HourlyDoseItem(
    val id: Long, // 0 if projected, > 0 if persisted in Room
    val hourlyMedicationId: Long?,
    val medicationName: String,
    val isUnlimited: Boolean,
    val remainingQuantity: Int,
    val intervalHours: Int,
    val scheduledAtMillis: Long,
    val scheduledEpochDay: Long,
    val scheduledHour: Int,
    val scheduledMinute: Int,
    val status: DoseStatus,
    val takenAtMillis: Long?,
    val alarmAttemptCount: Int = 0,
    val nextAlarmTriggerMillis: Long = 0L,
    val isRepeatActive: Boolean = false
)

data class HourlyPastSchedulePreview(
    val totalQuantity: Int,
    val pastScheduledDosesCount: Int,
    val pastDosesToConsume: Int,
    val remainingAfterPast: Int,
    val pastOccurrenceMillis: List<Long>,
    val firstActiveOccurrenceMillis: Long?
)

data class PastSchedulePreview(
    val totalQuantity: Int,
    val pastScheduledDosesCount: Int,
    val pastDosesToConsume: Int,
    val remainingAfterPast: Int,
    val pastEpochDays: List<Long>
)

data class UserSettings(
    val reminderHour: Int = 12,
    val reminderMinute: Int = 0,
    val notificationsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val appFont: AppFontFamily = AppFontFamily.VAZIRMATN,
    val lastDailyNotificationEpochDay: Long = -1L,
    val notificationSoundSource: NotificationSoundSource = NotificationSoundSource.DEFAULT,
    val notificationSoundUri: String? = null,
    val notificationSoundTitle: String = "",
    val notificationChannelVersion: Int = 1,
    val smartReminderEnabled: Boolean = false,
    val smartReminderIntervalHours: Int = 2,
    val smartReminderActiveEpochDay: Long = -1L,
    val smartReminderNextTriggerMillis: Long = 0L,
    val smartReminderLastShownMillis: Long = 0L,
    val smartReminderAttemptCount: Int = 0
)

data class DayScheduleSummary(
    val epochDay: Long,
    val totalCount: Int,
    val pendingCount: Int,
    val takenCount: Int,
    val missedCount: Int,
    val eventTypesPresent: Set<HealthEventType> = emptySet()
)

sealed interface HistoryEntry {
    val scheduledEpochDay: Long
    val title: String
    val status: DoseStatus
    val effectiveTimeMinutes: Int
    val actionTimestampMillis: Long?

    data class DoseEntry(val dose: DoseItem) : HistoryEntry {
        override val scheduledEpochDay: Long get() = dose.scheduledEpochDay
        override val title: String get() = dose.medicationName
        override val status: DoseStatus get() = dose.status
        override val effectiveTimeMinutes: Int
            get() = dose.reminderHour.coerceIn(0, 23) * 60 + dose.reminderMinute.coerceIn(0, 59)
        override val actionTimestampMillis: Long? get() = dose.takenAtMillis
    }

    data class HourlyDoseEntry(val dose: HourlyDoseItem) : HistoryEntry {
        override val scheduledEpochDay: Long get() = dose.scheduledEpochDay
        override val title: String get() = dose.medicationName
        override val status: DoseStatus get() = dose.status
        override val effectiveTimeMinutes: Int
            get() = dose.scheduledHour.coerceIn(0, 23) * 60 + dose.scheduledMinute.coerceIn(0, 59)
        override val actionTimestampMillis: Long? get() = dose.takenAtMillis
    }

    data class EventEntry(
        val event: HealthEvent,
        override val status: DoseStatus
    ) : HistoryEntry {
        override val scheduledEpochDay: Long get() = event.scheduledEpochDay
        override val title: String get() = event.title
        override val effectiveTimeMinutes: Int
            get() {
                val (h, m) = if (
                    event.eventType == HealthEventType.PHARMACY_PURCHASE ||
                    (event.eventType == HealthEventType.MEDICATION && event.reminderOption == EventReminderOption.CUSTOM_TIME)
                ) {
                    event.customReminderHour to event.customReminderMinute
                } else {
                    event.eventHour to event.eventMinute
                }
                return h.coerceIn(0, 23) * 60 + m.coerceIn(0, 59)
            }
        override val actionTimestampMillis: Long? get() = event.completedAtMillis
    }
}
