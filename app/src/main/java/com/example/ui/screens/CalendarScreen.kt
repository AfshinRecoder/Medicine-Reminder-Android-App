package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.JalaliDate
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toPersianString
import com.example.domain.model.DayScheduleSummary
import com.example.domain.model.DoseItem
import com.example.domain.model.DoseStatus
import com.example.domain.model.EventReminderOption
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.HourlyDoseItem
import com.example.domain.model.Medication
import com.example.domain.model.MedicationScheduleCalculator
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.ui.components.DoseDetailBottomSheet
import com.example.ui.components.EventTypePickerBottomSheet
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassStatusChip
import com.example.ui.components.HealthEventDetailBottomSheet
import com.example.ui.components.HealthEventFormDialog
import com.example.ui.components.HourlyDoseDetailBottomSheet
import com.example.ui.components.formatEventReminderLabel
import com.example.ui.components.visualStyle
import com.example.ui.theme.LocalAppDarkTheme
import com.example.ui.theme.calendarTypography
import com.example.ui.theme.glassColors

@Composable
fun CalendarScreen(
    todayEpochDay: Long,
    selectedMonth: Pair<Int, Int>,
    selectedEpochDay: Long,
    monthSummaries: Map<Long, DayScheduleSummary>,
    selectedDayDoses: List<DoseItem>,
    selectedDayHourlyDoses: List<HourlyDoseItem>,
    selectedDayEvents: List<HealthEvent>,
    existingMedications: List<Medication>,
    settings: UserSettings,
    deepLinkEvent: HealthEvent?,
    onClearDeepLinkEvent: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDay: (Long) -> Unit,
    onMarkDoseTaken: (Long) -> Unit,
    onRevertDoseToPending: (Long) -> Unit,
    onMarkHourlyDoseTaken: (Long) -> Unit,
    onRevertHourlyDoseToPending: (Long) -> Unit,
    onSaveHealthEvent: (HealthEvent) -> Unit,
    onToggleHealthEventCompleted: (Long) -> Unit,
    onDeleteHealthEvent: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalAppDarkTheme.current
    val glass = MaterialTheme.glassColors
    val (year, month) = selectedMonth
    var monthNavDirection by remember { mutableIntStateOf(1) }
    val selectedJalali = remember(selectedEpochDay) { JalaliCalendar.fromEpochDay(selectedEpochDay) }
    val selectedDateLabel = remember(selectedEpochDay) {
        "${JalaliCalendar.dayOfWeekName(selectedEpochDay)}، ${selectedJalali.formatLong()}"
    }
    val relativeDayTag = remember(selectedEpochDay, todayEpochDay) {
        when (selectedEpochDay - todayEpochDay) {
            0L -> "امروز"
            1L -> "فردا"
            -1L -> "دیروز"
            else -> null
        }
    }

    val activeMonthDaysCount = remember(monthSummaries) {
        monthSummaries.values.count { it.totalCount > 0 }
    }
    val totalMonthItemsCount = remember(monthSummaries) {
        monthSummaries.values.sumOf { it.totalCount }
    }

    var showEventTypePicker by remember { mutableStateOf(false) }
    var activeEventFormType by remember { mutableStateOf<HealthEventType?>(null) }
    var editingHealthEvent by remember { mutableStateOf<HealthEvent?>(null) }

    var selectedDoseForSheet by remember { mutableStateOf<DoseItem?>(null) }
    var selectedHourlyDoseForSheet by remember { mutableStateOf<HourlyDoseItem?>(null) }
    var selectedEventForSheet by remember { mutableStateOf<HealthEvent?>(null) }

    LaunchedEffect(deepLinkEvent) {
        if (deepLinkEvent != null) {
            selectedEventForSheet = deepLinkEvent
            onClearDeepLinkEvent()
        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Redesigned Modern Visual Liquid Glass Calendar Card
            item {
                GlassCard(
                    shape = RoundedCornerShape(28.dp),
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Luminous Atmospheric Month Header Banner
                        val headerBrush = Brush.linearGradient(
                            colors = listOf(glass.heroStart, glass.heroMid, glass.heroEnd)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 28.dp,
                                        topEnd = 28.dp,
                                        bottomStart = 20.dp,
                                        bottomEnd = 20.dp
                                    )
                                )
                                .background(headerBrush)
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(glass.heroSheen, Color.Transparent),
                                            center = Offset(size.width * 0.14f, size.height * 0.12f),
                                            radius = size.width * 0.6f
                                        ),
                                        radius = size.width * 0.6f,
                                        center = Offset(size.width * 0.14f, size.height * 0.12f)
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(glass.heroPillBg)
                                            .border(1.dp, glass.heroPillBorder, CircleShape)
                                            .clickable {
                                                monthNavDirection = -1
                                                onPrevMonth()
                                            }
                                            .testTag("calendar_prev_month"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "ماه قبل",
                                            tint = glass.onHero
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 6.dp)
                                    ) {
                                        Text(
                                            text = "${JalaliCalendar.monthNames[month - 1]} ${year.toPersianString()}",
                                            style = MaterialTheme.calendarTypography.monthTitle,
                                            color = glass.onHero,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = if (totalMonthItemsCount == 0) {
                                                "بدون برنامه ثبت‌شده در این ماه"
                                            } else {
                                                "${activeMonthDaysCount.toPersianString()} روز فعال • ${totalMonthItemsCount.toPersianString()} برنامه"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.onHeroMuted,
                                            maxLines = 1
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            onClick = onJumpToToday,
                                            shape = CircleShape,
                                            color = glass.heroPillBg,
                                            contentColor = glass.onHero,
                                            border = androidx.compose.foundation.BorderStroke(1.dp, glass.heroPillBorder),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("calendar_today_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Today,
                                                    contentDescription = null,
                                                    tint = glass.onHero,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "امروز",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = glass.onHero
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(glass.heroPillBg)
                                                .border(1.dp, glass.heroPillBorder, CircleShape)
                                                .clickable {
                                                    monthNavDirection = 1
                                                    onNextMonth()
                                                }
                                                .testTag("calendar_next_month"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = "ماه بعد",
                                                tint = glass.onHero
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            // Frosted Weekday Header Pill Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant.copy(
                                            alpha = if (isDark) 0.42f else 0.56f
                                        )
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                JalaliCalendar.weekDayShortNames.forEachIndexed { index, shortName ->
                                    val isFriday = index == 6
                                    Text(
                                        text = shortName,
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.calendarTypography.weekdayHeader,
                                        color = if (isFriday) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            AnimatedContent(
                                targetState = year to month,
                                transitionSpec = {
                                    val enter = slideInHorizontally(tween(220)) { width ->
                                        if (monthNavDirection >= 0) -width / 4 else width / 4
                                    } + fadeIn(tween(200))
                                    val exit = slideOutHorizontally(tween(180)) { width ->
                                        if (monthNavDirection >= 0) width / 4 else -width / 4
                                    } + fadeOut(tween(150))
                                    enter togetherWith exit
                                },
                                label = "calendar_month_transition"
                            ) { (animYear, animMonth) ->
                                val daysInMonth = JalaliCalendar.daysInMonth(animYear, animMonth)
                                val firstDayEpoch = JalaliCalendar.toEpochDay(JalaliDate(animYear, animMonth, 1))
                                val startOffset = JalaliCalendar.dayOfWeekIndex(firstDayEpoch)
                                val totalCells = startOffset + daysInMonth
                                val rows = (totalCells + 6) / 7

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (row in 0 until rows) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            for (col in 0 until 7) {
                                                val cellIndex = row * 7 + col
                                                val dayNum = cellIndex - startOffset + 1
                                                if (dayNum in 1..daysInMonth) {
                                                    val cellEpoch = firstDayEpoch + (dayNum - 1)
                                                    val summary = monthSummaries[cellEpoch]
                                                    CalendarDayCell(
                                                        dayNum = dayNum,
                                                        summary = summary,
                                                        isSelected = cellEpoch == selectedEpochDay,
                                                        isToday = cellEpoch == todayEpochDay,
                                                        isFriday = col == 6,
                                                        themeMode = settings.themeMode,
                                                        onClick = { onSelectDay(cellEpoch) },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("calendar_day_$dayNum")
                                                    )
                                                } else {
                                                    Spacer(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .defaultMinSize(minHeight = 50.dp)
                                                            .aspectRatio(0.84f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day Visual Spotlight Card + Quick Add Action
            val totalItemsToday = selectedDayDoses.size + selectedDayHourlyDoses.size + selectedDayEvents.size
            item {
                GlassCard(
                    tintColor = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = MaterialTheme.colorScheme.primary,
                    elevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            // Jalali Day Squircle Badge
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .shadow(
                                        elevation = 4.dp,
                                        shape = RoundedCornerShape(16.dp),
                                        ambientColor = glass.heroShadow,
                                        spotColor = glass.heroShadow
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(glass.heroStart, glass.heroEnd)
                                        )
                                    )
                                    .border(1.dp, glass.heroBorderTop, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = selectedJalali.day.toPersianString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = glass.onHero
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${JalaliCalendar.dayOfWeekName(selectedEpochDay)}، ${JalaliCalendar.monthNames[selectedJalali.month - 1]} ${selectedJalali.year.toPersianString()}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (relativeDayTag != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.25f else 0.14f)
                                        ) {
                                            Text(
                                                text = relativeDayTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (totalItemsToday == 0) {
                                        "برنامه‌ای برای این روز ثبت نشده است"
                                    } else {
                                        "${totalItemsToday.toPersianString()} مورد ثبت‌شده در این تاریخ"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = { showEventTypePicker = true },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("calendar_add_event_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "افزودن رویداد",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (totalItemsToday == 0) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f),
                                                Color.Transparent
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f))
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventAvailable,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "این روز کاملاً آزاد است",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "می‌توانید وقت پزشک، آزمایش، فیشیال، لیزر یا خرید دارو را در این تاریخ ثبت کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            FilledTonalButton(
                                onClick = { showEventTypePicker = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.EventNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ثبت رویداد در این تاریخ")
                            }
                        }
                    }
                }
            } else {
                if (selectedDayEvents.isNotEmpty()) {
                    item {
                        CalendarSectionHeader(
                            title = "رویدادهای مستقل تقویم",
                            count = selectedDayEvents.size
                        )
                    }
                    items(selectedDayEvents, key = { "event_${it.id}" }) { event ->
                        CalendarHealthEventCard(
                            event = event,
                            todayEpochDay = todayEpochDay,
                            themeMode = settings.themeMode,
                            onClick = { selectedEventForSheet = event }
                        )
                    }
                }

                if (selectedDayHourlyDoses.isNotEmpty()) {
                    item {
                        CalendarSectionHeader(
                            title = "داروهای ساعتی و منظم",
                            count = selectedDayHourlyDoses.size
                        )
                    }
                    items(
                        items = selectedDayHourlyDoses,
                        key = { "hourly_cal_${it.id}_${it.hourlyMedicationId}_${it.scheduledAtMillis}" }
                    ) { hourlyDose ->
                        CalendarHourlyDoseCard(
                            dose = hourlyDose,
                            onClick = { selectedHourlyDoseForSheet = hourlyDose }
                        )
                    }
                }

                if (selectedDayDoses.isNotEmpty()) {
                    item {
                        CalendarSectionHeader(
                            title = "برنامه داروهای اصلی",
                            count = selectedDayDoses.size
                        )
                    }
                    items(
                        items = selectedDayDoses,
                        key = { "dose_${it.id}_${it.medicationId}_${it.medicationName}" }
                    ) { dose ->
                        CalendarDoseDetailCard(
                            dose = dose,
                            themeMode = settings.themeMode,
                            onClick = { selectedDoseForSheet = dose }
                        )
                    }
                }
            }
        }
    }

    if (showEventTypePicker) {
        EventTypePickerBottomSheet(
            themeMode = settings.themeMode,
            selectedDateLabel = selectedDateLabel,
            onDismiss = { showEventTypePicker = false },
            onSelectType = { type ->
                showEventTypePicker = false
                editingHealthEvent = null
                activeEventFormType = type
            }
        )
    }

    activeEventFormType?.let { type ->
        HealthEventFormDialog(
            eventType = type,
            initialEpochDay = selectedEpochDay,
            todayEpochDay = todayEpochDay,
            dailyReminderHour = settings.reminderHour,
            dailyReminderMinute = settings.reminderMinute,
            existingMedicationNames = existingMedications.map { it.name }.distinct(),
            existingEvent = editingHealthEvent,
            onDismiss = {
                activeEventFormType = null
                editingHealthEvent = null
            },
            onSave = { event ->
                activeEventFormType = null
                editingHealthEvent = null
                onSaveHealthEvent(event)
            }
        )
    }

    selectedDoseForSheet?.let { dose ->
        val liveDose = selectedDayDoses.find {
            it.id == dose.id && it.medicationId == dose.medicationId
        } ?: dose
        DoseDetailBottomSheet(
            dose = liveDose,
            themeMode = settings.themeMode,
            onDismiss = { selectedDoseForSheet = null },
            onMarkTaken = if (liveDose.id > 0L) {
                { onMarkDoseTaken(liveDose.id) }
            } else null,
            onRevertToPending = if (liveDose.id > 0L) {
                { onRevertDoseToPending(liveDose.id) }
            } else null
        )
    }

    selectedHourlyDoseForSheet?.let { hourlyDose ->
        val liveDose = selectedDayHourlyDoses.find {
            it.id == hourlyDose.id && it.scheduledAtMillis == hourlyDose.scheduledAtMillis
        } ?: hourlyDose
        HourlyDoseDetailBottomSheet(
            dose = liveDose,
            onDismiss = { selectedHourlyDoseForSheet = null },
            onMarkTaken = if (liveDose.id > 0L) {
                { onMarkHourlyDoseTaken(liveDose.id) }
            } else null,
            onRevertToPending = if (liveDose.id > 0L) {
                { onRevertHourlyDoseToPending(liveDose.id) }
            } else null
        )
    }

    selectedEventForSheet?.let { event ->
        val liveEvent = selectedDayEvents.find { it.id == event.id } ?: event
        HealthEventDetailBottomSheet(
            event = liveEvent,
            todayEpochDay = todayEpochDay,
            themeMode = settings.themeMode,
            onDismiss = { selectedEventForSheet = null },
            onToggleCompleted = { onToggleHealthEventCompleted(liveEvent.id) },
            onEdit = {
                editingHealthEvent = liveEvent
                activeEventFormType = liveEvent.eventType
            },
            onDelete = { onDeleteHealthEvent(liveEvent.id) }
        )
    }
}

@Composable
private fun CalendarSectionHeader(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        ) {
            Text(
                text = "${count.toPersianString()} مورد",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNum: Int,
    summary: DayScheduleSummary?,
    isSelected: Boolean,
    isToday: Boolean,
    isFriday: Boolean,
    themeMode: ThemeMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalAppDarkTheme.current
    val glass = MaterialTheme.glassColors
    val hasItems = summary != null && summary.totalCount > 0
    val shape = RoundedCornerShape(16.dp)

    val selectedGradient = Brush.linearGradient(
        colors = listOf(glass.heroStart, glass.heroEnd)
    )
    val surfaceBg = when {
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.62f else 0.85f)
        hasItems -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.68f else 0.84f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.22f else 0.36f)
    }

    val borderBrush: Brush? = when {
        isSelected -> Brush.verticalGradient(listOf(glass.heroBorderTop, glass.heroBorderBottom))
        isToday -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            )
        )
        hasItems && summary.missedCount > 0 -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
            )
        )
        hasItems && summary.takenCount == summary.totalCount -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.60f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f)
            )
        )
        hasItems -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
            )
        )
        else -> null
    }

    val textColor = when {
        isSelected -> glass.onHero
        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        isFriday -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    val cellModifier = modifier
        .defaultMinSize(minHeight = 50.dp)
        .aspectRatio(0.84f)
        .then(
            if (isSelected) {
                Modifier.shadow(
                    elevation = 6.dp,
                    shape = shape,
                    ambientColor = glass.heroShadow,
                    spotColor = glass.heroShadow
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .then(
            if (isSelected) {
                Modifier.background(selectedGradient)
            } else {
                Modifier.background(surfaceBg)
            }
        )
        .then(
            if (borderBrush != null) {
                Modifier.border(
                    width = if (isToday && !isSelected) 1.6.dp else 0.9.dp,
                    brush = borderBrush,
                    shape = shape
                )
            } else {
                Modifier
            }
        )
        .clickable(onClick = onClick)
        .padding(vertical = 4.dp, horizontal = 2.dp)

    Column(
        modifier = cellModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(1.dp))

        Text(
            text = dayNum.toPersianString(),
            style = if (isSelected || isToday) {
                MaterialTheme.calendarTypography.dayNumberSelected
            } else {
                MaterialTheme.calendarTypography.dayNumber
            },
            color = textColor,
            maxLines = 1
        )

        if (hasItems) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(bottom = 2.dp)
            ) {
                summary.eventTypesPresent.take(3).forEach { type ->
                    val dotColor = if (isSelected) {
                        glass.onHero
                    } else {
                        type.visualStyle(themeMode).color
                    }
                    Box(
                        modifier = Modifier
                            .size(5.5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                if (summary.totalCount > 1) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (isSelected) {
                                    glass.heroPillBg
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.25f else 0.14f)
                                }
                            )
                            .padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                    ) {
                        Text(
                            text = summary.totalCount.toPersianString(),
                            style = MaterialTheme.calendarTypography.dayCountBadge,
                            color = if (isSelected) glass.onHero else MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        } else if (isToday && !isSelected) {
            Box(
                modifier = Modifier
                    .padding(bottom = 3.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        } else {
            Spacer(modifier = Modifier.height(11.dp))
        }
    }
}

@Composable
private fun CalendarHealthEventCard(
    event: HealthEvent,
    todayEpochDay: Long,
    themeMode: ThemeMode,
    onClick: () -> Unit
) {
    val visual = event.eventType.visualStyle(themeMode)
    val statusText = when {
        event.isCompleted -> if (event.eventType == HealthEventType.MEDICATION) "مصرف‌شده" else "انجام‌شده"
        event.scheduledEpochDay < todayEpochDay -> if (event.eventType == HealthEventType.MEDICATION) "مصرف‌نشده" else "انجام‌نشده"
        else -> "در انتظار"
    }
    val (badgeBg, badgeFg) = if (event.isCompleted) {
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    } else if (event.scheduledEpochDay < todayEpochDay) {
        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    } else {
        visual.containerColor to visual.color
    }

    GlassCard(
        borderColor = visual.color,
        elevation = 3.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_event_card_${event.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(visual.color)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                GlassIconBadge(
                    icon = visual.icon,
                    tint = visual.color,
                    containerColor = visual.containerColor,
                    size = 44.dp,
                    contentDescription = event.eventType.persianLabel
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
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
                                    fontWeight = FontWeight.SemiBold,
                                    color = visual.color,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val timePart = if (event.eventType == HealthEventType.PHARMACY_PURCHASE ||
                        (event.eventType == HealthEventType.MEDICATION && event.reminderOption == EventReminderOption.CUSTOM_TIME)
                    ) {
                        "یادآوری: ${formatEventReminderLabel(event)}"
                    } else {
                        "ساعت ${formatPersianTime(event.eventHour, event.eventMinute)} • یادآوری: ${formatEventReminderLabel(event)}"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = visual.color,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${event.eventType.persianLabel} • $timePart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (event.location.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = visual.color,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = event.location,
                                style = MaterialTheme.typography.labelSmall,
                                color = visual.color
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            GlassStatusChip(text = statusText, backgroundColor = badgeBg, contentColor = badgeFg)
        }
    }
}

@Composable
private fun CalendarDoseDetailCard(
    dose: DoseItem,
    themeMode: ThemeMode,
    onClick: () -> Unit
) {
    val visual = HealthEventType.MEDICATION.visualStyle(themeMode)
    val (badgeBg, badgeText, accentColor) = when (dose.status) {
        DoseStatus.TAKEN -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondary
        )
        DoseStatus.PENDING -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            MaterialTheme.colorScheme.tertiary
        )
        DoseStatus.MISSED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error
        )
        DoseStatus.SCHEDULED -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary
        )
    }

    GlassCard(
        borderColor = accentColor,
        elevation = 3.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_dose_card_${dose.id}_${dose.medicationName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                GlassIconBadge(
                    icon = Icons.Rounded.Medication,
                    tint = visual.color,
                    containerColor = visual.containerColor,
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = dose.medicationName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = "داروی اصلی",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val qtyText = if (dose.isUnlimited) {
                        "نامحدود"
                    } else {
                        "باقی‌مانده: ${dose.remainingQuantity.toPersianString()} عدد"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$qtyText • ساعت یادآوری: ${formatPersianTime(dose.reminderHour, dose.reminderMinute)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            GlassStatusChip(text = dose.status.persianLabel, backgroundColor = badgeBg, contentColor = badgeText)
        }
    }
}

@Composable
private fun CalendarHourlyDoseCard(
    dose: HourlyDoseItem,
    onClick: () -> Unit
) {
    val (badgeBg, badgeText, accentColor) = when (dose.status) {
        DoseStatus.TAKEN -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondary
        )
        DoseStatus.PENDING -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            MaterialTheme.colorScheme.tertiary
        )
        DoseStatus.MISSED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error
        )
        DoseStatus.SCHEDULED -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary
        )
    }

    GlassCard(
        borderColor = accentColor,
        elevation = 3.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_hourly_dose_card_${dose.id}_${dose.scheduledAtMillis}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                GlassIconBadge(
                    icon = Icons.Rounded.Alarm,
                    tint = MaterialTheme.colorScheme.tertiary,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                    size = 44.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = dose.medicationName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = "ساعتی • ${MedicationScheduleCalculator.hourlyIntervalLabel(dose.intervalHours)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val qtyText = if (dose.isUnlimited) {
                        "نامحدود"
                    } else {
                        "باقی‌مانده: ${dose.remainingQuantity.toPersianString()} عدد"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$qtyText • ساعت آلارم: ${formatPersianTime(dose.scheduledHour, dose.scheduledMinute)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            GlassStatusChip(text = dose.status.persianLabel, backgroundColor = badgeBg, contentColor = badgeText)
        }
    }
}

