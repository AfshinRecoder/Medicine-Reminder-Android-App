package com.example.domain.model

import com.example.domain.jalali.toPersianString

object MedicationScheduleCalculator {

    /**
     * Calculates past occurrences strictly before [todayEpochDay] starting from [startEpochDay]
     * every [intervalDays] days, and computes remaining inventory for limited medications.
     */
    fun calculatePastPreview(
        totalQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        todayEpochDay: Long
    ): PastSchedulePreview {
        val safeInterval = intervalDays.coerceAtLeast(1)
        if (startEpochDay >= todayEpochDay) {
            return PastSchedulePreview(
                totalQuantity = totalQuantity,
                pastScheduledDosesCount = 0,
                pastDosesToConsume = 0,
                remainingAfterPast = totalQuantity,
                pastEpochDays = emptyList()
            )
        }
        val pastDays = mutableListOf<Long>()
        var day = startEpochDay
        while (day < todayEpochDay) {
            pastDays.add(day)
            day += safeInterval
        }
        val totalPast = pastDays.size
        val toConsume = totalPast.coerceAtMost(totalQuantity.coerceAtLeast(0))
        val remaining = (totalQuantity - toConsume).coerceAtLeast(0)
        return PastSchedulePreview(
            totalQuantity = totalQuantity,
            pastScheduledDosesCount = totalPast,
            pastDosesToConsume = toConsume,
            remainingAfterPast = remaining,
            pastEpochDays = pastDays.take(toConsume)
        )
    }

    /**
     * Checks whether a periodic [medication] has an unmaterialized (projected) occurrence on [targetEpochDay].
     *
     * Rules:
     * - If a stored record already exists for (medication.id, targetEpochDay), caller uses that stored record instead.
     * - For [targetEpochDay] >= [todayEpochDay]:
     *   - Medication must be active.
     *   - If limited, only up to [medication.remainingQuantity] unrecorded scheduled occurrences >= [todayEpochDay]
     *     are scheduled (starting from max(startEpochDay, todayEpochDay) aligned with intervalDays).
     * - For [targetEpochDay] < [todayEpochDay]:
     *   - Only unlimited active medications (or past dates already stored) show if no stored record exists;
     *     limited medications have their confirmed past doses stored in Room, or if missed in the past without
     *     a record, caller checks stored records + missed past days since creation.
     */
    fun isProjectedFutureOrTodayOccurrence(
        medication: Medication,
        targetEpochDay: Long,
        todayEpochDay: Long,
        recordedEpochDaysFromToday: Set<Long>
    ): Boolean {
        if (!medication.isActive) return false
        val safeInterval = medication.intervalDays.coerceAtLeast(1)
        if (targetEpochDay < medication.startEpochDay) return false
        if ((targetEpochDay - medication.startEpochDay) % safeInterval != 0L) return false
        if (targetEpochDay < todayEpochDay) return false

        if (medication.isUnlimited) return true
        if (medication.remainingQuantity <= 0) return false
        if (targetEpochDay in recordedEpochDaysFromToday) return false

        // Count how many unrecorded scheduled occurrences fall in [todayEpochDay .. targetEpochDay]
        val firstCandidate = firstOccurrenceOnOrAfter(
            startEpochDay = medication.startEpochDay,
            intervalDays = safeInterval,
            minEpochDay = todayEpochDay
        )
        var unrecordedCount = 0
        var cursor = firstCandidate
        while (cursor <= targetEpochDay) {
            if (cursor !in recordedEpochDaysFromToday) {
                unrecordedCount++
                if (unrecordedCount > medication.remainingQuantity) {
                    return false
                }
            }
            cursor += safeInterval
        }
        return unrecordedCount in 1..medication.remainingQuantity
    }

    fun firstOccurrenceOnOrAfter(
        startEpochDay: Long,
        intervalDays: Int,
        minEpochDay: Long
    ): Long {
        val safeInterval = intervalDays.coerceAtLeast(1).toLong()
        if (minEpochDay <= startEpochDay) return startEpochDay
        val diff = minEpochDay - startEpochDay
        val steps = (diff + safeInterval - 1) / safeInterval
        return startEpochDay + steps * safeInterval
    }

    /**
     * Returns all projected unrecorded occurrence days within [rangeStartEpochDay..rangeEndEpochDay]
     * for [medication] when target >= [todayEpochDay].
     */
    fun projectedOccurrencesInRange(
        medication: Medication,
        rangeStartEpochDay: Long,
        rangeEndEpochDay: Long,
        todayEpochDay: Long,
        recordedEpochDaysFromToday: Set<Long>
    ): List<Long> {
        if (!medication.isActive) return emptyList()
        val safeInterval = medication.intervalDays.coerceAtLeast(1)
        val effectiveStart = maxOf(rangeStartEpochDay, todayEpochDay, medication.startEpochDay)
        if (effectiveStart > rangeEndEpochDay) return emptyList()

        if (!medication.isUnlimited && medication.remainingQuantity <= 0) return emptyList()

        val firstGlobal = firstOccurrenceOnOrAfter(
            startEpochDay = medication.startEpochDay,
            intervalDays = safeInterval,
            minEpochDay = todayEpochDay
        )

        val result = mutableListOf<Long>()
        var unrecordedSeen = 0
        var cursor = firstGlobal
        val maxLimit = if (medication.isUnlimited) Int.MAX_VALUE else medication.remainingQuantity

        while (cursor <= rangeEndEpochDay) {
            if (cursor !in recordedEpochDaysFromToday) {
                unrecordedSeen++
                if (unrecordedSeen > maxLimit) break
                if (cursor >= effectiveStart) {
                    result.add(cursor)
                }
            }
            cursor += safeInterval
        }
        return result
    }

    fun intervalLabel(intervalDays: Int): String {
        return when (intervalDays) {
            1 -> "هر روز"
            7 -> "هر هفته"
            else -> "هر ${intervalDays.toPersianString()} روز"
        }
    }

    const val MILLIS_PER_HOUR = 3_600_000L

    fun hourlyIntervalMillis(intervalHours: Int): Long =
        intervalHours.coerceIn(1, 23).toLong() * MILLIS_PER_HOUR

    /**
     * Calculates past occurrences strictly before [nowMinuteMillis] starting from [startAtMillis]
     * every [intervalHours] hours, and computes remaining inventory.
     */
    fun calculateHourlyPastPreview(
        totalQuantity: Int,
        isUnlimited: Boolean,
        intervalHours: Int,
        startAtMillis: Long,
        nowMinuteMillis: Long
    ): HourlyPastSchedulePreview {
        val stepMillis = hourlyIntervalMillis(intervalHours)
        if (startAtMillis >= nowMinuteMillis) {
            return HourlyPastSchedulePreview(
                totalQuantity = totalQuantity,
                pastScheduledDosesCount = 0,
                pastDosesToConsume = 0,
                remainingAfterPast = totalQuantity,
                pastOccurrenceMillis = emptyList(),
                firstActiveOccurrenceMillis = startAtMillis
            )
        }
        val pastTimes = mutableListOf<Long>()
        var cursor = startAtMillis
        while (cursor < nowMinuteMillis) {
            pastTimes.add(cursor)
            cursor += stepMillis
        }
        val totalPast = pastTimes.size
        val toConsume = if (isUnlimited) totalPast else totalPast.coerceAtMost(totalQuantity.coerceAtLeast(0))
        val remaining = if (isUnlimited) totalQuantity else (totalQuantity - toConsume).coerceAtLeast(0)
        val firstActive = if (isUnlimited || remaining > 0) cursor else null
        return HourlyPastSchedulePreview(
            totalQuantity = totalQuantity,
            pastScheduledDosesCount = totalPast,
            pastDosesToConsume = toConsume,
            remainingAfterPast = remaining,
            pastOccurrenceMillis = pastTimes.take(toConsume),
            firstActiveOccurrenceMillis = firstActive
        )
    }

    fun firstHourlyOccurrenceOnOrAfter(
        startAtMillis: Long,
        intervalHours: Int,
        minMillis: Long
    ): Long {
        val stepMillis = hourlyIntervalMillis(intervalHours)
        if (minMillis <= startAtMillis) return startAtMillis
        val diff = minMillis - startAtMillis
        val steps = (diff + stepMillis - 1L) / stepMillis
        return startAtMillis + steps * stepMillis
    }

    /**
     * Projects unmaterialized future hourly occurrence timestamps within [rangeStartMillis..rangeEndMillis],
     * respecting limited remaining inventory after subtracting already-materialized untaken doses.
     */
    fun projectedHourlyOccurrencesInRange(
        medication: HourlyMedication,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        nowMinuteMillis: Long,
        recordedScheduledAtMillis: Set<Long>,
        activePendingCountInRoom: Int
    ): List<Long> {
        if (!medication.isActive) return emptyList()
        if (!medication.isUnlimited && medication.remainingQuantity <= 0) return emptyList()
        val remainingUnmaterialized = if (medication.isUnlimited) {
            Int.MAX_VALUE
        } else {
            (medication.remainingQuantity - activePendingCountInRoom).coerceAtLeast(0)
        }
        if (remainingUnmaterialized <= 0) return emptyList()

        val stepMillis = hourlyIntervalMillis(medication.intervalHours)
        val effectiveStart = maxOf(rangeStartMillis, nowMinuteMillis, medication.startAtMillis)
        if (effectiveStart > rangeEndMillis) return emptyList()

        val firstGlobal = firstHourlyOccurrenceOnOrAfter(
            startAtMillis = medication.startAtMillis,
            intervalHours = medication.intervalHours,
            minMillis = maxOf(nowMinuteMillis, medication.startAtMillis)
        )

        val result = mutableListOf<Long>()
        var unrecordedSeen = 0
        var cursor = firstGlobal
        while (cursor <= rangeEndMillis) {
            if (cursor !in recordedScheduledAtMillis) {
                unrecordedSeen++
                if (unrecordedSeen > remainingUnmaterialized) break
                if (cursor >= effectiveStart) {
                    result.add(cursor)
                }
            }
            cursor += stepMillis
        }
        return result
    }

    fun hourlyIntervalLabel(intervalHours: Int): String {
        val safe = intervalHours.coerceIn(1, 23)
        return "هر ${safe.toPersianString()} ساعت"
    }
}
