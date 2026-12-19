package com.example

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.sp
import com.example.data.backup.BackupManager
import com.example.data.local.DatabaseConverters
import com.example.data.local.HourlyDoseRecordEntity
import com.example.data.local.HourlyMedicationEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.repository.MedicationRepository
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.JalaliDate
import com.example.domain.model.AppFontFamily
import com.example.domain.model.DoseItem
import com.example.domain.model.DoseStatus
import com.example.domain.model.EventReminderOption
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.HistoryEntry
import com.example.domain.model.HistorySorter
import com.example.domain.model.HourlyMedication
import com.example.domain.model.Medication
import com.example.domain.model.MedicationScheduleCalculator
import com.example.domain.model.NotificationSoundSource
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.ui.theme.AppTypography
import com.example.ui.theme.CalendarTypography
import com.example.ui.theme.DarkGlassColors
import com.example.ui.theme.IranYekanFontFamily
import com.example.ui.theme.LightGlassColors
import com.example.ui.theme.OnBackgroundDark
import com.example.ui.theme.OnSurfaceDark
import com.example.ui.theme.OnSurfaceVariantDark
import com.example.ui.theme.OrdibeheshtFontFamily
import com.example.ui.theme.VazirmatnFontFamily
import com.example.ui.theme.appTypographyFor
import com.example.ui.theme.calendarTypographyFor
import com.example.ui.theme.composeFontFamilyFor
import com.example.ui.components.EventTypePickerOrder
import com.example.ui.screens.SelectableAppFonts
import com.example.ui.theme.KoodakFontFamily
import com.example.ui.theme.LalezarFontFamily
import com.example.ui.theme.TitrFontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BackupAndDomainTest {

    @Test
    fun `selectable app fonts puts Vazirmatn first includes IranYekan Lalezar Titr Koodak and excludes Ordibehesht`() {
        assertEquals(
            listOf(
                AppFontFamily.VAZIRMATN,
                AppFontFamily.IRAN_YEKAN,
                AppFontFamily.LALEZAR,
                AppFontFamily.TITR,
                AppFontFamily.KOODAK
            ),
            SelectableAppFonts
        )
        assertEquals(AppFontFamily.VAZIRMATN, SelectableAppFonts.first())
        assertFalse(SelectableAppFonts.contains(AppFontFamily.ORDIBEHESHT))
    }

    @Test
    fun `calendar event type picker order matches exact four-row specification`() {
        assertEquals(
            listOf(
                HealthEventType.MEDICATION,
                HealthEventType.DOCTOR_VISIT,
                HealthEventType.FACIAL_APPOINTMENT,
                HealthEventType.LASER_APPOINTMENT,
                HealthEventType.LAB_TEST,
                HealthEventType.INJECTION_VACCINE,
                HealthEventType.PHARMACY_PURCHASE,
                HealthEventType.OTHER
            ),
            EventTypePickerOrder
        )
    }

    @Test
    fun `default backup filename uses formatted Jalali date`() {
        val epochDay = JalaliDate(1405, 9, 21).toEpochDay()
        assertEquals(
            "yadavar_daroo_backup_1405_09_21.json",
            BackupManager.defaultBackupFileName(epochDay)
        )

        val nowruz = JalaliDate(1404, 1, 1).toEpochDay()
        assertEquals(
            "yadavar_daroo_backup_1404_01_01.json",
            BackupManager.defaultBackupFileName(nowruz)
        )
    }

    @Test
    fun `all eight calendar event categories exist including laser facial and independent medication`() {
        val types = HealthEventType.entries
        assertEquals(8, types.size)
        assertTrue(types.contains(HealthEventType.MEDICATION))
        assertTrue(types.contains(HealthEventType.DOCTOR_VISIT))
        assertTrue(types.contains(HealthEventType.LAB_TEST))
        assertTrue(types.contains(HealthEventType.INJECTION_VACCINE))
        assertTrue(types.contains(HealthEventType.PHARMACY_PURCHASE))
        assertTrue(types.contains(HealthEventType.LASER_APPOINTMENT))
        assertTrue(types.contains(HealthEventType.FACIAL_APPOINTMENT))
        assertTrue(types.contains(HealthEventType.OTHER))

        assertEquals("وقت لیزر", HealthEventType.LASER_APPOINTMENT.persianLabel)
        assertEquals("وقت فیشیال", HealthEventType.FACIAL_APPOINTMENT.persianLabel)
        assertTrue(LightGlassColors.eventLaserColor != LightGlassColors.eventFacialColor)
        assertTrue(DarkGlassColors.eventLaserColor != DarkGlassColors.eventFacialColor)

        val event = HealthEvent(
            eventType = HealthEventType.MEDICATION,
            title = "ویتامین A",
            scheduledEpochDay = JalaliDate(1405, 9, 21).toEpochDay(),
            eventHour = 12,
            eventMinute = 0,
            doseQuantity = 2
        )
        assertEquals(2, event.doseQuantity)
    }

    @Test
    fun `computeEventReminderMillis handles all reminder options accurately`() {
        val epochDay = JalaliDate(1405, 9, 21).toEpochDay() // 2026-12-12

        val customTime = MedicationRepository.computeEventReminderMillis(
            scheduledEpochDay = epochDay,
            eventHour = 14,
            eventMinute = 30,
            reminderOption = EventReminderOption.CUSTOM_TIME,
            customHour = 8,
            customMinute = 15
        )
        val calCustom = Calendar.getInstance().apply { timeInMillis = customTime }
        assertEquals(8, calCustom.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, calCustom.get(Calendar.MINUTE))

        val fifteenBefore = MedicationRepository.computeEventReminderMillis(
            scheduledEpochDay = epochDay,
            eventHour = 14,
            eventMinute = 30,
            reminderOption = EventReminderOption.FIFTEEN_MIN_BEFORE,
            customHour = 8,
            customMinute = 0
        )
        val cal15 = Calendar.getInstance().apply { timeInMillis = fifteenBefore }
        assertEquals(14, cal15.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, cal15.get(Calendar.MINUTE))

        val oneHourBefore = MedicationRepository.computeEventReminderMillis(
            scheduledEpochDay = epochDay,
            eventHour = 14,
            eventMinute = 30,
            reminderOption = EventReminderOption.ONE_HOUR_BEFORE,
            customHour = 8,
            customMinute = 0
        )
        val cal1h = Calendar.getInstance().apply { timeInMillis = oneHourBefore }
        assertEquals(13, cal1h.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal1h.get(Calendar.MINUTE))

        val twoHoursBefore = MedicationRepository.computeEventReminderMillis(
            scheduledEpochDay = epochDay,
            eventHour = 14,
            eventMinute = 30,
            reminderOption = EventReminderOption.TWO_HOURS_BEFORE,
            customHour = 8,
            customMinute = 0
        )
        val cal2h = Calendar.getInstance().apply { timeInMillis = twoHoursBefore }
        assertEquals(12, cal2h.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal2h.get(Calendar.MINUTE))
    }

    @Test
    fun `paused or zero-remaining medication stops future projections`() {
        val today = 20_000L
        val pausedMed = Medication(
            id = 1L,
            name = "ویتامین A",
            isUnlimited = false,
            totalQuantity = 10,
            remainingQuantity = 5,
            intervalDays = 1,
            startEpochDay = today,
            isActive = false
        )
        assertTrue(
            MedicationScheduleCalculator.projectedOccurrencesInRange(
                medication = pausedMed,
                rangeStartEpochDay = today,
                rangeEndEpochDay = today + 10,
                todayEpochDay = today,
                recordedEpochDaysFromToday = emptySet()
            ).isEmpty()
        )
        assertFalse(
            MedicationScheduleCalculator.isProjectedFutureOrTodayOccurrence(
                medication = pausedMed,
                targetEpochDay = today + 1,
                todayEpochDay = today,
                recordedEpochDaysFromToday = emptySet()
            )
        )

        val depletedMed = pausedMed.copy(isActive = true, remainingQuantity = 0)
        assertTrue(
            MedicationScheduleCalculator.projectedOccurrencesInRange(
                medication = depletedMed,
                rangeStartEpochDay = today,
                rangeEndEpochDay = today + 10,
                todayEpochDay = today,
                recordedEpochDaysFromToday = emptySet()
            ).isEmpty()
        )
    }

    @Test
    fun `default theme mode is light across domain entity and converters`() {
        val converters = DatabaseConverters()
        assertEquals(ThemeMode.LIGHT, UserSettings().themeMode)
        assertEquals(ThemeMode.LIGHT, UserSettingsEntity().themeMode)
        assertEquals(ThemeMode.LIGHT, converters.toThemeMode("UNKNOWN_VALUE"))
    }

    @Test
    fun `calendar typography uses enlarged Vazirmatn sizes by default and all M3 text styles bind Vazirmatn`() {
        assertTrue(CalendarTypography.monthTitle.fontSize >= 20.sp)
        assertTrue(CalendarTypography.dayNumber.fontSize >= 16.sp)
        assertTrue(CalendarTypography.dayNumberSelected.fontSize >= 16.5.sp)
        assertTrue(CalendarTypography.weekdayHeader.fontSize >= 13.sp)
        assertEquals(VazirmatnFontFamily, CalendarTypography.monthTitle.fontFamily)
        assertEquals(VazirmatnFontFamily, CalendarTypography.dayNumber.fontFamily)

        val styles = listOf(
            AppTypography.displayLarge,
            AppTypography.headlineMedium,
            AppTypography.titleLarge,
            AppTypography.titleMedium,
            AppTypography.bodyLarge,
            AppTypography.bodyMedium,
            AppTypography.bodySmall,
            AppTypography.labelLarge,
            AppTypography.labelMedium,
            AppTypography.labelSmall
        )
        assertTrue(styles.all { it.fontFamily == VazirmatnFontFamily })
    }

    @Test
    fun `dark theme text and hero tokens maintain high luminance contrast against dark backgrounds`() {
        assertTrue(OnBackgroundDark.luminance() > 0.75f)
        assertTrue(OnSurfaceDark.luminance() > 0.75f)
        assertTrue(OnSurfaceVariantDark.luminance() > 0.50f)
        assertTrue(DarkGlassColors.onHero.luminance() > 0.75f)
        assertTrue(DarkGlassColors.sheetSurface.luminance() < 0.05f)
    }

    @Test
    fun `notification sound defaults and versioned channel ids are consistent`() {
        val defaults = UserSettings()
        assertEquals(NotificationSoundSource.DEFAULT, defaults.notificationSoundSource)
        assertEquals(null, defaults.notificationSoundUri)
        assertEquals("", defaults.notificationSoundTitle)
        assertEquals(1, defaults.notificationChannelVersion)

        assertEquals("med_reminder_channel", com.example.reminder.NotificationSoundManager.medChannelId(1))
        assertEquals("med_reminder_channel_v2", com.example.reminder.NotificationSoundManager.medChannelId(2))
        assertEquals("health_event_reminder_channel", com.example.reminder.NotificationSoundManager.eventChannelId(1))
        assertEquals("health_event_reminder_channel_v3", com.example.reminder.NotificationSoundManager.eventChannelId(3))
        assertTrue(com.example.reminder.NotificationSoundManager.isAppManagedChannelId("med_reminder_channel"))
        assertTrue(com.example.reminder.NotificationSoundManager.isAppManagedChannelId("med_reminder_channel_v2"))
        assertTrue(com.example.reminder.NotificationSoundManager.isAppManagedChannelId("health_event_reminder_channel_v3"))
        assertFalse(com.example.reminder.NotificationSoundManager.isAppManagedChannelId("unrelated_channel"))

        assertEquals(
            "صدای پیش‌فرض گوشی",
            com.example.reminder.NotificationSoundManager.displayTitleFor(defaults)
        )
        assertEquals(
            "pill_alert.mp3",
            com.example.reminder.NotificationSoundManager.displayTitleFor(
                defaults.copy(
                    notificationSoundSource = NotificationSoundSource.CUSTOM_FILE,
                    notificationSoundUri = "content://docs/123",
                    notificationSoundTitle = "pill_alert.mp3"
                )
            )
        )
    }

    @Test
    fun `history sorter orders scheduled ascending taken and missed descending and mixed by proximity`() {
        val today = JalaliDate(1405, 9, 21).toEpochDay()

        fun doseEntry(
            dayOffset: Long,
            status: DoseStatus,
            hour: Int = 12,
            name: String = "دارو",
            takenAt: Long? = null
        ): HistoryEntry.DoseEntry = HistoryEntry.DoseEntry(
            DoseItem(
                id = 0L,
                medicationId = 1L,
                medicationName = name,
                isManual = false,
                isUnlimited = true,
                remainingQuantity = 0,
                doseQuantity = 1,
                scheduledEpochDay = today + dayOffset,
                status = status,
                reminderHour = hour,
                reminderMinute = 0,
                snoozeUntilMillis = null,
                takenCount = if (status == DoseStatus.TAKEN) 1 else 0,
                takenAtMillis = takenAt
            )
        )

        // Scheduled: nearest future (day + 1, morning) MUST come before day + 1 evening and far future day + 300
        val scheduledList = listOf(
            doseEntry(dayOffset = 300, status = DoseStatus.SCHEDULED, hour = 8, name = "سال آینده"),
            doseEntry(dayOffset = 1, status = DoseStatus.SCHEDULED, hour = 20, name = "فردا شب"),
            doseEntry(dayOffset = 10, status = DoseStatus.SCHEDULED, hour = 12, name = "ده روز بعد"),
            doseEntry(dayOffset = 1, status = DoseStatus.SCHEDULED, hour = 8, name = "فردا صبح")
        )
        val sortedScheduled = HistorySorter.sortEntries(scheduledList, today, DoseStatus.SCHEDULED)
        assertEquals(listOf("فردا صبح", "فردا شب", "ده روز بعد", "سال آینده"), sortedScheduled.map { it.title })

        // Taken: most recent FIRST, oldest LAST
        val takenList = listOf(
            doseEntry(dayOffset = -30, status = DoseStatus.TAKEN, name = "ماه گذشته", takenAt = 100L),
            doseEntry(dayOffset = 0, status = DoseStatus.TAKEN, name = "امروز", takenAt = 500L),
            doseEntry(dayOffset = -2, status = DoseStatus.TAKEN, name = "پریروز", takenAt = 300L),
            doseEntry(dayOffset = -1, status = DoseStatus.TAKEN, name = "دیروز", takenAt = 400L)
        )
        val sortedTaken = HistorySorter.sortEntries(takenList, today, DoseStatus.TAKEN)
        assertEquals(listOf("امروز", "دیروز", "پریروز", "ماه گذشته"), sortedTaken.map { it.title })

        // Missed: most recent FIRST, oldest LAST
        val missedList = listOf(
            doseEntry(dayOffset = -15, status = DoseStatus.MISSED, name = "قدیمی"),
            doseEntry(dayOffset = -1, status = DoseStatus.MISSED, name = "دیروز"),
            doseEntry(dayOffset = -3, status = DoseStatus.MISSED, name = "سه‌روز قبل")
        )
        val sortedMissed = HistorySorter.sortEntries(missedList, today, DoseStatus.MISSED)
        assertEquals(listOf("دیروز", "سه‌روز قبل", "قدیمی"), sortedMissed.map { it.title })

        // Mixed (ALL): today at top, future subsequence ascending, past subsequence descending
        val mixed = scheduledList + takenList.filter { it.scheduledEpochDay < today } + listOf(
            doseEntry(dayOffset = 0, status = DoseStatus.PENDING, hour = 12, name = "امروز")
        )
        val sortedMixed = HistorySorter.sortEntries(mixed, today, null)
        assertEquals("امروز", sortedMixed.first().title)
        val futureGroup = sortedMixed.filter { it.scheduledEpochDay > today }
        assertTrue(futureGroup.zipWithNext().all { (a, b) -> a.scheduledEpochDay <= b.scheduledEpochDay })
        val pastGroup = sortedMixed.filter { it.scheduledEpochDay < today }
        assertTrue(pastGroup.zipWithNext().all { (a, b) -> a.scheduledEpochDay >= b.scheduledEpochDay })
    }

    @Test
    fun `history month dropdown always puts current month first and orders months chronologically by filter`() {
        val todayDate = JalaliDate(1405, 9, 21) // Azar 1405
        val today = todayDate.toEpochDay()

        fun eventOn(year: Int, month: Int, status: DoseStatus): HistoryEntry.EventEntry =
            HistoryEntry.EventEntry(
                event = HealthEvent(
                    eventType = HealthEventType.LASER_APPOINTMENT,
                    title = "جلسه $year/$month",
                    scheduledEpochDay = JalaliDate(year, month, 10).toEpochDay(),
                    eventHour = 15,
                    eventMinute = 0,
                    isCompleted = status == DoseStatus.TAKEN
                ),
                status = status
            )

        val scheduledEntries = listOf(
            eventOn(1406, 2, DoseStatus.SCHEDULED),
            eventOn(1405, 11, DoseStatus.SCHEDULED),
            eventOn(1405, 9, DoseStatus.PENDING),
            eventOn(1405, 10, DoseStatus.SCHEDULED)
        )
        val scheduledMonths = HistorySorter.sortAvailableMonths(scheduledEntries, today, DoseStatus.SCHEDULED)
        assertEquals(
            listOf(1405 to 9, 1405 to 10, 1405 to 11, 1406 to 2),
            scheduledMonths
        )

        val takenEntries = listOf(
            eventOn(1405, 5, DoseStatus.TAKEN),
            eventOn(1405, 9, DoseStatus.TAKEN),
            eventOn(1405, 8, DoseStatus.TAKEN),
            eventOn(1405, 7, DoseStatus.TAKEN)
        )
        val takenMonths = HistorySorter.sortAvailableMonths(takenEntries, today, DoseStatus.TAKEN)
        assertEquals(
            listOf(1405 to 9, 1405 to 8, 1405 to 7, 1405 to 5),
            takenMonths
        )
    }

    @Test
    fun `app font selection defaults to Vazirmatn and builds distinct Compose typographies for all fonts`() {
        val converters = DatabaseConverters()
        assertEquals(AppFontFamily.VAZIRMATN, UserSettings().appFont)
        assertEquals(AppFontFamily.VAZIRMATN, UserSettingsEntity().appFont)
        assertEquals(AppFontFamily.VAZIRMATN, converters.toAppFontFamily("UNKNOWN_FONT"))
        assertFalse(UserSettings().smartReminderEnabled)
        assertEquals(2, UserSettings().smartReminderIntervalHours)
        assertFalse(UserSettingsEntity().smartReminderEnabled)
        assertEquals(2, UserSettingsEntity().smartReminderIntervalHours)
        assertEquals(AppFontFamily.LALEZAR, converters.toAppFontFamily(AppFontFamily.LALEZAR.name))
        assertEquals(AppFontFamily.TITR, converters.toAppFontFamily(AppFontFamily.TITR.name))
        assertEquals(AppFontFamily.KOODAK, converters.toAppFontFamily(AppFontFamily.KOODAK.name))

        assertEquals(IranYekanFontFamily, composeFontFamilyFor(AppFontFamily.IRAN_YEKAN))
        assertEquals(VazirmatnFontFamily, composeFontFamilyFor(AppFontFamily.VAZIRMATN))
        assertEquals(LalezarFontFamily, composeFontFamilyFor(AppFontFamily.LALEZAR))
        assertEquals(TitrFontFamily, composeFontFamilyFor(AppFontFamily.TITR))
        assertEquals(KoodakFontFamily, composeFontFamilyFor(AppFontFamily.KOODAK))
        assertEquals(OrdibeheshtFontFamily, composeFontFamilyFor(AppFontFamily.ORDIBEHESHT))

        val lalezarTypo = appTypographyFor(AppFontFamily.LALEZAR)
        val titrCalTypo = calendarTypographyFor(AppFontFamily.TITR)
        val koodakTypo = appTypographyFor(AppFontFamily.KOODAK)
        assertEquals(LalezarFontFamily, lalezarTypo.bodyLarge.fontFamily)
        assertEquals(LalezarFontFamily, lalezarTypo.titleLarge.fontFamily)
        assertEquals(TitrFontFamily, titrCalTypo.monthTitle.fontFamily)
        assertEquals(TitrFontFamily, titrCalTypo.dayNumber.fontFamily)
        assertEquals(KoodakFontFamily, koodakTypo.bodyMedium.fontFamily)
    }

    @Test
    fun `hourly past preview calculates exact doses across midnight and caps against limited inventory`() {
        val today = JalaliDate(1405, 9, 21).toEpochDay()
        val yesterday08 = JalaliCalendar.millisFromEpochDayAndTime(today - 1L, 8, 0)
        val today15 = JalaliCalendar.millisFromEpochDayAndTime(today, 15, 0)

        // Yesterday 08:00, 14:00, 20:00 + Today 02:00, 08:00, 14:00 => 6 past doses; next = Today 20:00
        val preview = MedicationScheduleCalculator.calculateHourlyPastPreview(
            totalQuantity = 10,
            isUnlimited = false,
            intervalHours = 6,
            startAtMillis = yesterday08,
            nowMinuteMillis = today15
        )
        assertEquals(6, preview.pastScheduledDosesCount)
        assertEquals(6, preview.pastDosesToConsume)
        assertEquals(4, preview.remainingAfterPast)
        assertEquals(JalaliCalendar.millisFromEpochDayAndTime(today, 20, 0), preview.firstActiveOccurrenceMillis)

        // When past doses exceed totalQuantity, consumption caps cleanly and remaining hits 0
        val capped = MedicationScheduleCalculator.calculateHourlyPastPreview(
            totalQuantity = 4,
            isUnlimited = false,
            intervalHours = 6,
            startAtMillis = yesterday08,
            nowMinuteMillis = today15
        )
        assertEquals(6, capped.pastScheduledDosesCount)
        assertEquals(4, capped.pastDosesToConsume)
        assertEquals(0, capped.remainingAfterPast)
        assertEquals(null, capped.firstActiveOccurrenceMillis)
    }

    @Test
    fun `hourly projections cross midnight cleanly every N hours and respect remaining stock`() {
        val today = JalaliDate(1405, 9, 21).toEpochDay()
        val startAt15 = JalaliCalendar.millisFromEpochDayAndTime(today, 15, 0)
        val rangeEnd = JalaliCalendar.millisFromEpochDayAndTime(today + 2L, 0, 0) - 1L

        val limitedMed = HourlyMedication(
            id = 7L,
            name = "آنتی‌بیوتیک",
            isUnlimited = false,
            totalQuantity = 5,
            remainingQuantity = 5,
            intervalHours = 6,
            startAtMillis = startAt15,
            isActive = true
        )

        // Suppose 15:00 today is already materialized as PENDING in Room -> 4 unmaterialized remain
        val projected = MedicationScheduleCalculator.projectedHourlyOccurrencesInRange(
            medication = limitedMed,
            rangeStartMillis = startAt15,
            rangeEndMillis = rangeEnd,
            nowMinuteMillis = startAt15,
            recordedScheduledAtMillis = setOf(startAt15),
            activePendingCountInRoom = 1
        )
        assertEquals(
            listOf(
                JalaliCalendar.millisFromEpochDayAndTime(today, 21, 0),
                JalaliCalendar.millisFromEpochDayAndTime(today + 1L, 3, 0),
                JalaliCalendar.millisFromEpochDayAndTime(today + 1L, 9, 0),
                JalaliCalendar.millisFromEpochDayAndTime(today + 1L, 15, 0)
            ),
            projected
        )

        // Inactive med produces empty projections
        assertTrue(
            MedicationScheduleCalculator.projectedHourlyOccurrencesInRange(
                medication = limitedMed.copy(isActive = false),
                rangeStartMillis = startAt15,
                rangeEndMillis = rangeEnd,
                nowMinuteMillis = startAt15,
                recordedScheduledAtMillis = emptySet(),
                activePendingCountInRoom = 0
            ).isEmpty()
        )
    }
}
