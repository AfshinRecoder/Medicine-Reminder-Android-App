package com.example

import com.example.data.repository.MedicationRepository
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.JalaliDate
import com.example.domain.jalali.toEnglishDigits
import com.example.domain.jalali.toPersianDigits
import com.example.domain.model.EventReminderOption
import com.example.domain.model.Medication
import com.example.domain.model.MedicationScheduleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class JalaliAndScheduleTest {

    @Test
    fun `jalali conversion matches known astronomical dates`() {
        val jdn2024Mar20 = JalaliCalendar.gregorianToJdn(2024, 3, 20)
        assertEquals(JalaliDate(1403, 1, 1), JalaliCalendar.jdnToJalali(jdn2024Mar20))

        assertTrue(JalaliCalendar.isLeapYear(1403))
        assertEquals(30, JalaliCalendar.daysInMonth(1403, 12))
        val jdn1403Esfand30 = JalaliCalendar.jalaliToJdn(1403, 12, 30)
        assertEquals(Triple(2025, 3, 20), JalaliCalendar.jdnToGregorian(jdn1403Esfand30))

        assertFalse(JalaliCalendar.isLeapYear(1404))
        assertEquals(29, JalaliCalendar.daysInMonth(1404, 12))
        val jdn2025Mar21 = JalaliCalendar.gregorianToJdn(2025, 3, 21)
        assertEquals(JalaliDate(1404, 1, 1), JalaliCalendar.jdnToJalali(jdn2025Mar21))

        val jdn2026Dec12 = JalaliCalendar.gregorianToJdn(2026, 12, 12)
        val jalali2026Dec12 = JalaliCalendar.jdnToJalali(jdn2026Dec12)
        assertEquals(JalaliDate(1405, 9, 21), jalali2026Dec12)
        assertEquals(0, JalaliCalendar.dayOfWeekIndex(jalali2026Dec12.toEpochDay()))
        assertEquals("شنبه", JalaliCalendar.dayOfWeekName(jalali2026Dec12.toEpochDay()))
    }

    @Test
    fun `past schedule preview matches specification example`() {
        val today = 20_000L
        val preview = MedicationScheduleCalculator.calculatePastPreview(
            totalQuantity = 30,
            intervalDays = 1,
            startEpochDay = today - 1,
            todayEpochDay = today
        )
        assertEquals(30, preview.totalQuantity)
        assertEquals(1, preview.pastDosesToConsume)
        assertEquals(29, preview.remainingAfterPast)
        assertEquals(listOf(today - 1), preview.pastEpochDays)
    }

    @Test
    fun `past schedule preview caps consumption at total quantity`() {
        val today = 20_000L
        val preview = MedicationScheduleCalculator.calculatePastPreview(
            totalQuantity = 3,
            intervalDays = 2,
            startEpochDay = today - 10,
            todayEpochDay = today
        )
        assertEquals(5, preview.pastScheduledDosesCount)
        assertEquals(3, preview.pastDosesToConsume)
        assertEquals(0, preview.remainingAfterPast)
    }

    @Test
    fun `limited medication only projects up to remaining quantity`() {
        val today = 20_000L
        val med = Medication(
            id = 1L,
            name = "ویتامین",
            isUnlimited = false,
            totalQuantity = 3,
            remainingQuantity = 2,
            intervalDays = 2,
            startEpochDay = today,
            isActive = true
        )
        val projected = MedicationScheduleCalculator.projectedOccurrencesInRange(
            medication = med,
            rangeStartEpochDay = today,
            rangeEndEpochDay = today + 20,
            todayEpochDay = today,
            recordedEpochDaysFromToday = emptySet()
        )
        assertEquals(listOf(today, today + 2), projected)
    }

    @Test
    fun `event reminder trigger computes custom and relative offsets accurately`() {
        val epochDay = JalaliDate(1405, 9, 21).toEpochDay() // 2026-12-12

        // Example: Doctor visit at 17:00, custom reminder at 12:00
        val customMillis = MedicationRepository.computeEventReminderMillis(
            scheduledEpochDay = epochDay,
            eventHour = 17,
            eventMinute = 0,
            reminderOption = EventReminderOption.CUSTOM_TIME,
            customHour = 12,
            customMinute = 0
        )
        val customCal = Calendar.getInstance().apply { timeInMillis = customMillis }
        assertEquals(2026, customCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, customCal.get(Calendar.MONTH))
        assertEquals(12, customCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(12, customCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, customCal.get(Calendar.MINUTE))

        // 30 minutes before 17:00 -> 16:30
        val thirtyMinMillis = MedicationRepository.computeEventReminderMillis(
            scheduledEpochDay = epochDay,
            eventHour = 17,
            eventMinute = 0,
            reminderOption = EventReminderOption.THIRTY_MIN_BEFORE,
            customHour = 12,
            customMinute = 0
        )
        val thirtyCal = Calendar.getInstance().apply { timeInMillis = thirtyMinMillis }
        assertEquals(16, thirtyCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, thirtyCal.get(Calendar.MINUTE))

        // 1 day before -> Dec 11 at 17:00
        val oneDayMillis = MedicationRepository.computeEventReminderMillis(
            scheduledEpochDay = epochDay,
            eventHour = 17,
            eventMinute = 0,
            reminderOption = EventReminderOption.ONE_DAY_BEFORE,
            customHour = 12,
            customMinute = 0
        )
        val oneDayCal = Calendar.getInstance().apply { timeInMillis = oneDayMillis }
        assertEquals(11, oneDayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(17, oneDayCal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun `persian and english digit conversions round trip`() {
        assertEquals("۱۲۳۴۵", "12345".toPersianDigits())
        assertEquals("12345", "۱۲۳۴۵".toEnglishDigits())
    }
}
