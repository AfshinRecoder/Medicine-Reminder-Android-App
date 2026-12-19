package com.example.domain.jalali

import java.util.Calendar
import java.util.Locale

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<JalaliDate> {

    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toEpochDay(): Long = JalaliCalendar.toEpochDay(this)

    fun formatNumeric(usePersianDigits: Boolean = true): String {
        val raw = String.format(Locale.US, "%04d/%02d/%02d", year, month, day)
        return if (usePersianDigits) raw.toPersianDigits() else raw
    }

    fun formatLong(usePersianDigits: Boolean = true): String {
        val monthName = JalaliCalendar.monthNames[month - 1]
        val raw = "$day $monthName $year"
        return if (usePersianDigits) raw.toPersianDigits() else raw
    }

    fun formatDayMonth(usePersianDigits: Boolean = true): String {
        val monthName = JalaliCalendar.monthNames[month - 1]
        val raw = "$day $monthName"
        return if (usePersianDigits) raw.toPersianDigits() else raw
    }

    fun formatMonthYear(usePersianDigits: Boolean = true): String {
        val monthName = JalaliCalendar.monthNames[month - 1]
        val raw = "$monthName $year"
        return if (usePersianDigits) raw.toPersianDigits() else raw
    }
}

object JalaliCalendar {

    private const val UNIX_EPOCH_JDN = 2440588L

    val monthNames = listOf(
        "فروردین",
        "اردیبهشت",
        "خرداد",
        "تیر",
        "مرداد",
        "شهریور",
        "مهر",
        "آبان",
        "آذر",
        "دی",
        "بهمن",
        "اسفند"
    )

    // Starting from Saturday (0 = شنبه ... 6 = جمعه)
    val weekDayNames = listOf(
        "شنبه",
        "یکشنبه",
        "دوشنبه",
        "سه‌شنبه",
        "چهارشنبه",
        "پنج‌شنبه",
        "جمعه"
    )

    val weekDayShortNames = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    // Astronomical break years from jalaali-js (Pournader/Behrang)
    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
        1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    private data class JalCalResult(
        val leap: Int,
        val gy: Int,
        val march: Int
    )

    private fun jalCal(jy: Int, withoutLeap: Boolean = false): JalCalResult {
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += (jump / 33) * 8 + (jump % 33) / 4
            jp = jm
        }
        var n = jy - jp
        leapJ += (n / 33) * 8 + ((n % 33) + 3) / 4
        if ((jump % 33) == 4 && jump - n == 4) {
            leapJ += 1
        }
        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG

        if (withoutLeap) return JalCalResult(0, gy, march)

        if (jump - n < 6) {
            n = n - jump + ((jump + 4) / 33) * 33
        }
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return JalCalResult(leap, gy, march)
    }

    fun isLeapYear(jy: Int): Boolean {
        return jalCal(jy, withoutLeap = false).leap == 0
    }

    fun daysInMonth(jy: Int, jm: Int): Int {
        return when {
            jm <= 6 -> 31
            jm <= 11 -> 30
            isLeapYear(jy) -> 30
            else -> 29
        }
    }

    fun gregorianToJdn(gy: Int, gm: Int, gd: Int): Long {
        val a = (14 - gm) / 12
        val y = gy + 4800 - a
        val m = gm + 12 * a - 3
        return gd.toLong() + (153 * m + 2) / 5 + 365L * y + y / 4 - y / 100 + y / 400 - 32045L
    }

    fun jdnToGregorian(jdn: Long): Triple<Int, Int, Int> {
        val j = jdn + 32044
        val g = j / 146097
        val dg = j % 146097
        val c = (dg / 36524 + 1) * 3 / 4
        val dc = dg - c * 36524
        val b = dc / 1461
        val db = dc % 1461
        val a = (db / 365 + 1) * 3 / 4
        val da = db - a * 365
        val y = g * 400 + c * 100 + b * 4 + a
        val m = (da * 5 + 308) / 153 - 2
        val d = da - (m + 4) * 153 / 5 + 122
        val gy = (y - 4800 + (m + 2) / 12).toInt()
        val gm = ((m + 2) % 12 + 1).toInt()
        val gd = (d + 1).toInt()
        return Triple(gy, gm, gd)
    }

    fun jalaliToJdn(jy: Int, jm: Int, jd: Int): Long {
        val r = jalCal(jy, withoutLeap = true)
        return gregorianToJdn(r.gy, 3, r.march) + (jm - 1) * 31L - (jm / 7) * (jm - 7) + jd - 1
    }

    fun jdnToJalali(jdn: Long): JalaliDate {
        val (gy, _, _) = jdnToGregorian(jdn)
        var jy = gy - 621
        val r = jalCal(jy, withoutLeap = false)
        val jdn1f = gregorianToJdn(gy, 3, r.march)
        var k = (jdn - jdn1f).toInt()
        val jm: Int
        val jd: Int
        if (k >= 0) {
            if (k <= 185) {
                jm = 1 + k / 31
                jd = (k % 31) + 1
                return JalaliDate(jy, jm, jd)
            } else {
                k -= 186
            }
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        jm = 7 + k / 30
        jd = (k % 30) + 1
        return JalaliDate(jy, jm, jd)
    }

    fun toEpochDay(date: JalaliDate): Long {
        return jalaliToJdn(date.year, date.month, date.day) - UNIX_EPOCH_JDN
    }

    fun fromEpochDay(epochDay: Long): JalaliDate {
        return jdnToJalali(epochDay + UNIX_EPOCH_JDN)
    }

    fun todayEpochDay(calendar: Calendar = Calendar.getInstance()): Long {
        val gy = calendar.get(Calendar.YEAR)
        val gm = calendar.get(Calendar.MONTH) + 1
        val gd = calendar.get(Calendar.DAY_OF_MONTH)
        return gregorianToJdn(gy, gm, gd) - UNIX_EPOCH_JDN
    }

    fun todayJalali(calendar: Calendar = Calendar.getInstance()): JalaliDate {
        return fromEpochDay(todayEpochDay(calendar))
    }

    /**
     * Returns 0 for شنبه (Saturday) ... 6 for جمعه (Friday).
     * 1970-01-01 was Thursday (پنج‌شنبه = index 5).
     */
    fun dayOfWeekIndex(epochDay: Long): Int {
        val mod = ((epochDay + 5) % 7 + 7) % 7
        return mod.toInt()
    }

    fun dayOfWeekName(epochDay: Long): String {
        return weekDayNames[dayOfWeekIndex(epochDay)]
    }

    fun addMonths(year: Int, month: Int, deltaMonths: Int): Pair<Int, Int> {
        val totalMonths = (year * 12) + (month - 1) + deltaMonths
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        return newYear to newMonth
    }

    fun truncateToMinute(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun epochDayFromMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return todayEpochDay(cal)
    }

    fun hourMinuteFromMillis(millis: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    fun millisFromEpochDayAndTime(epochDay: Long, hour: Int, minute: Int): Long {
        val gregorian = jdnToGregorian(epochDay + UNIX_EPOCH_JDN)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gregorian.first)
            set(Calendar.MONTH, gregorian.second - 1)
            set(Calendar.DAY_OF_MONTH, gregorian.third)
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}

fun String.toPersianDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        when (ch) {
            in '0'..'9' -> sb.append(('۰'.code + (ch - '0')).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun String.toEnglishDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        when (ch) {
            in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
            in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun Int.toPersianString(): String = toString().toPersianDigits()

fun formatPersianTime(hour: Int, minute: Int): String {
    return String.format(Locale.US, "%02d:%02d", hour, minute).toPersianDigits()
}
