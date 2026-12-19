package com.example.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toPersianString
import com.example.domain.model.DoseItem
import com.example.domain.model.DoseStatus
import com.example.domain.model.EventReminderOption
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.HistoryEntry
import com.example.domain.model.HistorySorter
import com.example.domain.model.HourlyDoseItem
import com.example.domain.model.MedicationScheduleCalculator
import com.example.domain.model.ThemeMode
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassHeroCard
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassStatusChip
import com.example.ui.components.RtlDialog
import com.example.ui.components.RtlDropdownMenu
import com.example.ui.components.visualStyle
import com.example.ui.theme.glassColors

private enum class HistoryCategoryFilter(val label: String) {
    ALL("همه موارد"),
    MEDICATIONS("داروهای اصلی"),
    EVENTS("رویدادهای تقویم")
}

@Composable
fun HistoryScreen(
    historyEntries: List<HistoryEntry>,
    todayEpochDay: Long,
    themeMode: ThemeMode,
    onCorrectDoseStatus: (doseId: Long, medicationId: Long?, scheduledEpochDay: Long, markAsTaken: Boolean) -> Unit,
    onCorrectHourlyDoseStatus: (doseId: Long, hourlyMedicationId: Long?, scheduledAtMillis: Long, markAsTaken: Boolean) -> Unit,
    onToggleHealthEventCompleted: (eventId: Long, markCompleted: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(HistoryCategoryFilter.ALL) }
    var selectedStatusFilter by remember { mutableStateOf<DoseStatus?>(null) }
    var selectedTitleFilter by remember { mutableStateOf<String?>(null) }
    var selectedMonthKey by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    var showTitleMenu by remember { mutableStateOf(false) }
    var showMonthMenu by remember { mutableStateOf(false) }
    var doseToCorrect by remember { mutableStateOf<DoseItem?>(null) }
    var hourlyDoseToCorrect by remember { mutableStateOf<HourlyDoseItem?>(null) }
    var eventToCorrect by remember { mutableStateOf<Pair<HealthEvent, DoseStatus>?>(null) }

    val itemTitles = remember(historyEntries, selectedCategory) {
        historyEntries
            .filter { entry ->
                when (selectedCategory) {
                    HistoryCategoryFilter.ALL -> true
                    HistoryCategoryFilter.MEDICATIONS -> entry is HistoryEntry.DoseEntry || entry is HistoryEntry.HourlyDoseEntry
                    HistoryCategoryFilter.EVENTS -> entry is HistoryEntry.EventEntry
                }
            }
            .map { it.title }
            .distinct()
            .sorted()
    }

    val entriesMatchingNonMonthFilters = remember(
        historyEntries,
        selectedCategory,
        selectedStatusFilter,
        selectedTitleFilter
    ) {
        historyEntries.filter { entry ->
            val categoryMatch = when (selectedCategory) {
                HistoryCategoryFilter.ALL -> true
                HistoryCategoryFilter.MEDICATIONS -> entry is HistoryEntry.DoseEntry || entry is HistoryEntry.HourlyDoseEntry
                HistoryCategoryFilter.EVENTS -> entry is HistoryEntry.EventEntry
            }
            val statusMatch = selectedStatusFilter == null || entry.status == selectedStatusFilter
            val titleMatch = selectedTitleFilter == null || entry.title == selectedTitleFilter
            categoryMatch && statusMatch && titleMatch
        }
    }

    val availableMonths = remember(
        entriesMatchingNonMonthFilters,
        todayEpochDay,
        selectedStatusFilter
    ) {
        HistorySorter.sortAvailableMonths(
            entries = entriesMatchingNonMonthFilters,
            todayEpochDay = todayEpochDay,
            statusFilter = selectedStatusFilter
        )
    }

    LaunchedEffect(availableMonths, selectedMonthKey) {
        if (selectedMonthKey != null && selectedMonthKey !in availableMonths) {
            selectedMonthKey = null
        }
    }

    val filteredEntries = remember(
        entriesMatchingNonMonthFilters,
        selectedMonthKey,
        todayEpochDay,
        selectedStatusFilter
    ) {
        val monthFiltered = if (selectedMonthKey == null) {
            entriesMatchingNonMonthFilters
        } else {
            entriesMatchingNonMonthFilters.filter { entry ->
                val j = JalaliCalendar.fromEpochDay(entry.scheduledEpochDay)
                (j.year to j.month) == selectedMonthKey
            }
        }
        HistorySorter.sortEntries(
            entries = monthFiltered,
            todayEpochDay = todayEpochDay,
            statusFilter = selectedStatusFilter
        )
    }

    val takenCountInFilter = remember(filteredEntries) {
        filteredEntries.count { it.status == DoseStatus.TAKEN }
    }
    val missedCountInFilter = remember(filteredEntries) {
        filteredEntries.count { it.status == DoseStatus.MISSED }
    }
    val scheduledCountInFilter = remember(filteredEntries) {
        filteredEntries.count { it.status == DoseStatus.SCHEDULED || it.status == DoseStatus.PENDING }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sky-Blue Liquid Glass Summary Card
            item {
                GlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HistoryStatBlock(
                            label = "انجام / مصرف‌شده",
                            value = takenCountInFilter,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatBlock(
                            label = "انجام / مصرف‌نشده",
                            value = missedCountInFilter,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatBlock(
                            label = "آینده / در انتظار",
                            value = scheduledCountInFilter,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Category Chips (All / Main Medications / Calendar Events)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryCategoryFilter.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                selectedTitleFilter = null
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("history_category_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            // Month & Title Dropdown Filters
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showMonthMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("history_month_filter_button")
                        ) {
                            Text(
                                text = selectedMonthKey?.let { (y, m) ->
                                    "${JalaliCalendar.monthNames[m - 1]} ${y.toPersianString()}"
                                } ?: "همه ماه‌ها",
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(imageVector = Icons.Rounded.ArrowDropDown, contentDescription = null)
                        }
                        RtlDropdownMenu(
                            expanded = showMonthMenu,
                            onDismissRequest = { showMonthMenu = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("همه ماه‌ها", color = MaterialTheme.colorScheme.onSurface) },
                                onClick = {
                                    selectedMonthKey = null
                                    showMonthMenu = false
                                }
                            )
                            availableMonths.forEach { (y, m) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${JalaliCalendar.monthNames[m - 1]} ${y.toPersianString()}",
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        selectedMonthKey = y to m
                                        showMonthMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { showTitleMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("history_med_filter_button")
                        ) {
                            Text(
                                text = selectedTitleFilter ?: "همه عناوین",
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(imageVector = Icons.Rounded.ArrowDropDown, contentDescription = null)
                        }
                        RtlDropdownMenu(
                            expanded = showTitleMenu,
                            onDismissRequest = { showTitleMenu = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("همه عناوین", color = MaterialTheme.colorScheme.onSurface) },
                                onClick = {
                                    selectedTitleFilter = null
                                    showTitleMenu = false
                                }
                            )
                            itemTitles.forEach { title ->
                                DropdownMenuItem(
                                    text = { Text(title, color = MaterialTheme.colorScheme.onSurface) },
                                    onClick = {
                                        selectedTitleFilter = title
                                        showTitleMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Status Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedStatusFilter == null,
                        onClick = { selectedStatusFilter = null },
                        label = { Text("همه") },
                        modifier = Modifier.testTag("history_filter_all")
                    )
                    DoseStatus.entries.forEach { status ->
                        FilterChip(
                            selected = selectedStatusFilter == status,
                            onClick = {
                                selectedStatusFilter = if (selectedStatusFilter == status) null else status
                            },
                            label = { Text(status.persianLabel) },
                            modifier = Modifier.testTag("history_filter_${status.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "موردی در تاریخچه یافت نشد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "با تغییر فیلترها یا ثبت مصرف داروها و رویدادها، سوابق در این بخش نمایش داده می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = filteredEntries,
                    key = { entry ->
                        when (entry) {
                            is HistoryEntry.DoseEntry ->
                                "d_${entry.dose.id}_${entry.dose.medicationId}_${entry.dose.scheduledEpochDay}_${entry.status}"
                            is HistoryEntry.HourlyDoseEntry ->
                                "h_${entry.dose.id}_${entry.dose.hourlyMedicationId}_${entry.dose.scheduledAtMillis}_${entry.status}"
                            is HistoryEntry.EventEntry ->
                                "e_${entry.event.id}_${entry.status}"
                        }
                    }
                ) { entry ->
                    Box(modifier = Modifier.animateItem(fadeInSpec = tween(200), fadeOutSpec = tween(160))) {
                        when (entry) {
                            is HistoryEntry.DoseEntry -> HistoryDoseCard(
                                dose = entry.dose,
                                themeMode = themeMode,
                                onRequestCorrection = { doseToCorrect = entry.dose }
                            )
                            is HistoryEntry.HourlyDoseEntry -> HistoryHourlyDoseCard(
                                dose = entry.dose,
                                onRequestCorrection = { hourlyDoseToCorrect = entry.dose }
                            )
                            is HistoryEntry.EventEntry -> HistoryEventCard(
                                event = entry.event,
                                status = entry.status,
                                themeMode = themeMode,
                                onRequestCorrection = { eventToCorrect = entry.event to entry.status }
                            )
                        }
                    }
                }
            }
        }
    }

    doseToCorrect?.let { dose ->
        val jalaliDate = JalaliCalendar.fromEpochDay(dose.scheduledEpochDay)
        val currentlyTaken = dose.status == DoseStatus.TAKEN
        val targetActionLabel = if (currentlyTaken) "مصرف‌نشده" else "مصرف‌شده"
        val inventoryNote = when {
            dose.isUnlimited -> "این دارو نامحدود است."
            currentlyTaken -> "با این تغییر، ۱ عدد به موجودی باقی‌مانده داروی «${dose.medicationName}» اضافه می‌شود."
            else -> "با این تغییر، ۱ عدد از موجودی باقی‌مانده داروی «${dose.medicationName}» کسر می‌شود."
        }

        RtlDialog(onDismissRequest = { doseToCorrect = null }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "تأیید اصلاح وضعیت تاریخچه",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "آیا مطمئن هستید که وضعیت نوبت «${dose.medicationName}» در تاریخ ${jalaliDate.formatLong()} به «$targetActionLabel» تغییر یابد؟\n\n$inventoryNote",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { doseToCorrect = null }) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onCorrectDoseStatus(
                                    dose.id,
                                    dose.medicationId,
                                    dose.scheduledEpochDay,
                                    !currentlyTaken
                                )
                                doseToCorrect = null
                            },
                            modifier = Modifier.testTag("confirm_history_correction_button")
                        ) {
                            Text("تأیید اصلاح")
                        }
                    }
                }
            }
        }
    }

    hourlyDoseToCorrect?.let { dose ->
        val jalaliDate = JalaliCalendar.fromEpochDay(dose.scheduledEpochDay)
        val currentlyTaken = dose.status == DoseStatus.TAKEN
        val targetActionLabel = if (currentlyTaken) "مصرف‌نشده" else "مصرف‌شده"
        val timeLabel = formatPersianTime(dose.scheduledHour, dose.scheduledMinute)
        val inventoryNote = when {
            dose.isUnlimited -> "این دارو نامحدود است."
            currentlyTaken -> "با این تغییر، ۱ عدد به موجودی باقی‌مانده داروی «${dose.medicationName}» اضافه می‌شود."
            else -> "با این تغییر، ۱ عدد از موجودی باقی‌مانده داروی «${dose.medicationName}» کسر می‌شود."
        }

        RtlDialog(onDismissRequest = { hourlyDoseToCorrect = null }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "تأیید اصلاح وضعیت تاریخچه",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "آیا مطمئن هستید که وضعیت نوبت ساعتی «${dose.medicationName}» در تاریخ ${jalaliDate.formatLong()} ساعت $timeLabel به «$targetActionLabel» تغییر یابد؟\n\n$inventoryNote",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { hourlyDoseToCorrect = null }) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onCorrectHourlyDoseStatus(
                                    dose.id,
                                    dose.hourlyMedicationId,
                                    dose.scheduledAtMillis,
                                    !currentlyTaken
                                )
                                hourlyDoseToCorrect = null
                            },
                            modifier = Modifier.testTag("confirm_hourly_history_correction_button")
                        ) {
                            Text("تأیید اصلاح")
                        }
                    }
                }
            }
        }
    }

    eventToCorrect?.let { (event, currentStatus) ->
        val jalaliDate = JalaliCalendar.fromEpochDay(event.scheduledEpochDay)
        val currentlyDone = currentStatus == DoseStatus.TAKEN
        val targetLabel = if (event.eventType == HealthEventType.MEDICATION) {
            if (currentlyDone) "مصرف‌نشده" else "مصرف‌شده"
        } else {
            if (currentlyDone) "انجام‌نشده" else "انجام‌شده"
        }

        RtlDialog(onDismissRequest = { eventToCorrect = null }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "تغییر وضعیت رویداد",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "آیا وضعیت «${event.title}» در تاریخ ${jalaliDate.formatLong()} به «$targetLabel» تغییر یابد؟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { eventToCorrect = null }) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onToggleHealthEventCompleted(event.id, !currentlyDone)
                                eventToCorrect = null
                            },
                            modifier = Modifier.testTag("confirm_history_event_correction")
                        ) {
                            Text("تأیید")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryStatBlock(
    label: String,
    value: Int,
    modifier: Modifier = Modifier
) {
    val glass = MaterialTheme.glassColors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(glass.heroPillBg)
            .border(1.dp, glass.heroPillBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value.toPersianString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = glass.onHero
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = glass.onHeroMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HistoryDoseCard(
    dose: DoseItem,
    themeMode: ThemeMode,
    onRequestCorrection: () -> Unit
) {
    val visual = HealthEventType.MEDICATION.visualStyle(themeMode)
    val jalaliDate = remember(dose.scheduledEpochDay) {
        JalaliCalendar.fromEpochDay(dose.scheduledEpochDay)
    }
    val weekday = remember(dose.scheduledEpochDay) {
        JalaliCalendar.dayOfWeekName(dose.scheduledEpochDay)
    }
    val (badgeBg, badgeFg) = when (dose.status) {
        DoseStatus.TAKEN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        DoseStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        DoseStatus.MISSED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        DoseStatus.SCHEDULED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    val isDeletedMedication = dose.medicationId == null

    GlassCard(
        elevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassIconBadge(
                        icon = visual.icon,
                        tint = visual.color,
                        containerColor = visual.containerColor,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = dose.medicationName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isDeletedMedication) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                ) {
                                    Text(
                                        text = "داروی حذف‌شده",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "$weekday، ${jalaliDate.formatLong()} • ساعت ${formatPersianTime(dose.reminderHour, dose.reminderMinute)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                GlassStatusChip(
                    text = dose.status.persianLabel,
                    backgroundColor = badgeBg,
                    contentColor = badgeFg,
                    icon = if (dose.status == DoseStatus.TAKEN) Icons.Rounded.CheckCircle else null
                )
            }

            if (dose.status != DoseStatus.SCHEDULED) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val countText = if (dose.status == DoseStatus.TAKEN) {
                        "تعداد مصرف ثبت‌شده: ${dose.takenCount.toPersianString()}"
                    } else {
                        "تعداد نوبت: ${dose.doseQuantity.toPersianString()}"
                    }
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!isDeletedMedication) {
                        TextButton(
                            onClick = onRequestCorrection,
                            modifier = Modifier.testTag("history_correct_button_${dose.id}_${dose.scheduledEpochDay}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("اصلاح وضعیت")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryHourlyDoseCard(
    dose: HourlyDoseItem,
    onRequestCorrection: () -> Unit
) {
    val jalaliDate = remember(dose.scheduledEpochDay) {
        JalaliCalendar.fromEpochDay(dose.scheduledEpochDay)
    }
    val weekday = remember(dose.scheduledEpochDay) {
        JalaliCalendar.dayOfWeekName(dose.scheduledEpochDay)
    }
    val (badgeBg, badgeFg) = when (dose.status) {
        DoseStatus.TAKEN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        DoseStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        DoseStatus.MISSED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        DoseStatus.SCHEDULED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    val isDeletedMedication = dose.hourlyMedicationId == null

    GlassCard(
        borderColor = MaterialTheme.colorScheme.tertiary,
        elevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_hourly_card_${dose.id}_${dose.scheduledAtMillis}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassIconBadge(
                        icon = Icons.Rounded.Alarm,
                        tint = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = dose.medicationName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isDeletedMedication) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                ) {
                                    Text(
                                        text = "داروی حذف‌شده",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "مصرف ساعتی • $weekday، ${jalaliDate.formatLong()} • ساعت ${formatPersianTime(dose.scheduledHour, dose.scheduledMinute)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                GlassStatusChip(
                    text = dose.status.persianLabel,
                    backgroundColor = badgeBg,
                    contentColor = badgeFg,
                    icon = if (dose.status == DoseStatus.TAKEN) Icons.Rounded.CheckCircle else null
                )
            }

            if (dose.status != DoseStatus.SCHEDULED) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = MedicationScheduleCalculator.hourlyIntervalLabel(dose.intervalHours),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!isDeletedMedication) {
                        TextButton(
                            onClick = onRequestCorrection,
                            modifier = Modifier.testTag("history_correct_hourly_button_${dose.id}_${dose.scheduledAtMillis}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("اصلاح وضعیت")
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun HistoryEventCard(
    event: HealthEvent,
    status: DoseStatus,
    themeMode: ThemeMode,
    onRequestCorrection: () -> Unit
) {
    val visual = event.eventType.visualStyle(themeMode)
    val jalaliDate = remember(event.scheduledEpochDay) {
        JalaliCalendar.fromEpochDay(event.scheduledEpochDay)
    }
    val weekday = remember(event.scheduledEpochDay) {
        JalaliCalendar.dayOfWeekName(event.scheduledEpochDay)
    }
    val statusLabel = when (status) {
        DoseStatus.TAKEN -> if (event.eventType == HealthEventType.MEDICATION) "مصرف‌شده" else "انجام‌شده"
        DoseStatus.MISSED -> if (event.eventType == HealthEventType.MEDICATION) "مصرف‌نشده" else "انجام‌نشده"
        DoseStatus.PENDING -> "در انتظار"
        DoseStatus.SCHEDULED -> "برنامه‌ریزی‌شده"
    }
    val (badgeBg, badgeFg) = when (status) {
        DoseStatus.TAKEN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        DoseStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        DoseStatus.MISSED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        DoseStatus.SCHEDULED -> visual.containerColor to visual.color
    }

    GlassCard(
        borderColor = visual.color,
        elevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassIconBadge(
                        icon = visual.icon,
                        tint = visual.color,
                        containerColor = visual.containerColor,
                        size = 40.dp,
                        contentDescription = event.eventType.persianLabel
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (event.eventType == HealthEventType.MEDICATION && event.doseQuantity > 1) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = visual.containerColor
                                ) {
                                    Text(
                                        text = "${event.doseQuantity.toPersianString()} عدد",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = visual.color,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        val timeText = when {
                            event.eventType == HealthEventType.PHARMACY_PURCHASE -> ""
                            event.eventType == HealthEventType.MEDICATION && event.reminderOption == EventReminderOption.CUSTOM_TIME ->
                                " • ساعت ${formatPersianTime(event.customReminderHour, event.customReminderMinute)}"
                            else -> " • ساعت ${formatPersianTime(event.eventHour, event.eventMinute)}"
                        }
                        Text(
                            text = "${event.eventType.persianLabel} • $weekday، ${jalaliDate.formatLong()}$timeText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                GlassStatusChip(
                    text = statusLabel,
                    backgroundColor = badgeBg,
                    contentColor = badgeFg,
                    icon = if (status == DoseStatus.TAKEN) Icons.Rounded.CheckCircle else null
                )
            }

            if (status != DoseStatus.SCHEDULED) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onRequestCorrection,
                        modifier = Modifier.testTag("history_correct_event_${event.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("اصلاح وضعیت")
                    }
                }
            }
        }
    }
}
