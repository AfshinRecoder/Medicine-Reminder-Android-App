package com.example.domain.model

import com.example.domain.jalali.JalaliCalendar
import kotlin.math.abs

object HistorySorter {

    fun sortEntries(
        entries: List<HistoryEntry>,
        todayEpochDay: Long,
        statusFilter: DoseStatus?
    ): List<HistoryEntry> {
        if (entries.size <= 1) return entries
        return when (statusFilter) {
            DoseStatus.SCHEDULED, DoseStatus.PENDING -> entries.sortedWith(upcomingComparator)
            DoseStatus.TAKEN -> entries.sortedWith(takenDescendingComparator)
            DoseStatus.MISSED -> entries.sortedWith(missedDescendingComparator)
            null -> entries.sortedWith(mixedProximityComparator(todayEpochDay))
        }
    }

    fun sortAvailableMonths(
        entries: List<HistoryEntry>,
        todayEpochDay: Long,
        statusFilter: DoseStatus?
    ): List<Pair<Int, Int>> {
        if (entries.isEmpty()) return emptyList()
        val todayJalali = JalaliCalendar.fromEpochDay(todayEpochDay)
        val currentMonthKey = todayJalali.year to todayJalali.month
        val currentMonthIndex = monthIndex(currentMonthKey)

        val distinctMonths = entries
            .map { entry ->
                val j = JalaliCalendar.fromEpochDay(entry.scheduledEpochDay)
                j.year to j.month
            }
            .distinct()

        return distinctMonths.sortedWith { a, b ->
            val aIsCurrent = a == currentMonthKey
            val bIsCurrent = b == currentMonthKey
            if (aIsCurrent != bIsCurrent) {
                return@sortedWith if (aIsCurrent) -1 else 1
            }

            val aIdx = monthIndex(a)
            val bIdx = monthIndex(b)
            when (statusFilter) {
                DoseStatus.SCHEDULED, DoseStatus.PENDING -> {
                    val aFuture = aIdx > currentMonthIndex
                    val bFuture = bIdx > currentMonthIndex
                    if (aFuture != bFuture) {
                        if (aFuture) -1 else 1
                    } else if (aFuture) {
                        aIdx.compareTo(bIdx) // nearest upcoming month first
                    } else {
                        bIdx.compareTo(aIdx) // recent past month first
                    }
                }
                DoseStatus.TAKEN, DoseStatus.MISSED -> {
                    val aPast = aIdx < currentMonthIndex
                    val bPast = bIdx < currentMonthIndex
                    if (aPast != bPast) {
                        if (aPast) -1 else 1
                    } else if (aPast) {
                        bIdx.compareTo(aIdx) // most recent past month first
                    } else {
                        aIdx.compareTo(bIdx)
                    }
                }
                null -> {
                    val distCmp = abs(aIdx - currentMonthIndex).compareTo(abs(bIdx - currentMonthIndex))
                    if (distCmp != 0) distCmp else bIdx.compareTo(aIdx)
                }
            }
        }
    }

    private fun monthIndex(yearMonth: Pair<Int, Int>): Int =
        yearMonth.first * 12 + (yearMonth.second - 1)

    private val upcomingComparator = compareBy<HistoryEntry>(
        { it.scheduledEpochDay },
        { it.effectiveTimeMinutes },
        { it is HistoryEntry.EventEntry },
        { it.title }
    )

    private val takenDescendingComparator = compareByDescending<HistoryEntry> {
        it.scheduledEpochDay
    }.thenByDescending {
        it.actionTimestampMillis ?: (it.effectiveTimeMinutes.toLong())
    }.thenByDescending {
        it.effectiveTimeMinutes
    }.thenBy {
        it.title
    }

    private val missedDescendingComparator = compareByDescending<HistoryEntry> {
        it.scheduledEpochDay
    }.thenByDescending {
        it.effectiveTimeMinutes
    }.thenBy {
        it.title
    }

    private fun mixedProximityComparator(todayEpochDay: Long): Comparator<HistoryEntry> {
        return Comparator { a, b ->
            val distA = abs(a.scheduledEpochDay - todayEpochDay)
            val distB = abs(b.scheduledEpochDay - todayEpochDay)
            if (distA != distB) {
                return@Comparator distA.compareTo(distB)
            }

            // Equal distance from today: today / upcoming precedes past when ties occur (e.g. tomorrow vs yesterday)
            val aFutureOrToday = a.scheduledEpochDay >= todayEpochDay
            val bFutureOrToday = b.scheduledEpochDay >= todayEpochDay
            if (aFutureOrToday != bFutureOrToday) {
                return@Comparator if (aFutureOrToday) -1 else 1
            }

            if (aFutureOrToday) {
                upcomingComparator.compare(a, b)
            } else {
                // Both are past on the same day: most recent consumption/time first
                if (a.status == DoseStatus.TAKEN && b.status == DoseStatus.TAKEN) {
                    takenDescendingComparator.compare(a, b)
                } else {
                    missedDescendingComparator.compare(a, b)
                }
            }
        }
    }
}
