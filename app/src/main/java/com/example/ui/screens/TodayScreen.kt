package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toPersianString
import com.example.domain.model.DoseItem
import com.example.domain.model.DoseStatus
import com.example.domain.model.HourlyDoseItem
import com.example.domain.model.MedicationScheduleCalculator
import com.example.domain.model.MissedPastDoseItem
import com.example.domain.model.UserSettings
import com.example.ui.components.DoseDetailBottomSheet
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassHeroCard
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassStatusChip
import com.example.ui.components.HourlyDoseDetailBottomSheet
import com.example.ui.components.SnoozeSelectionDialog
import com.example.ui.theme.glassColors
import java.util.Calendar

@Composable
fun TodayScreen(
    todayEpochDay: Long,
    doses: List<DoseItem>,
    hourlyDoses: List<HourlyDoseItem>,
    missedPastDoses: List<MissedPastDoseItem>,
    settings: UserSettings,
    hasNotificationPermission: Boolean,
    promptNextReminderAfterTake: Boolean,
    onMarkTaken: (Long) -> Unit,
    onRevertToPending: (Long) -> Unit,
    onMarkHourlyTaken: (Long) -> Unit,
    onRevertHourlyToPending: (Long) -> Unit,
    onSnoozeHours: (Int) -> Unit,
    onDismissNextReminderPrompt: () -> Unit,
    onTakeMissedToday: (MissedPastDoseItem) -> Unit,
    onRecordMissedAlreadyTaken: (MissedPastDoseItem) -> Unit,
    onContinuePreviousSchedule: (MissedPastDoseItem) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onNavigateToMedications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayJalali = remember(todayEpochDay) { JalaliCalendar.fromEpochDay(todayEpochDay) }
    val weekdayName = remember(todayEpochDay) { JalaliCalendar.dayOfWeekName(todayEpochDay) }

    val pendingDoses = remember(doses) { doses.filter { it.status != DoseStatus.TAKEN } }
    val takenDoses = remember(doses) { doses.filter { it.status == DoseStatus.TAKEN } }
    val pendingHourlyDoses = remember(hourlyDoses) { hourlyDoses.filter { it.status != DoseStatus.TAKEN } }
    val takenHourlyDoses = remember(hourlyDoses) { hourlyDoses.filter { it.status == DoseStatus.TAKEN } }

    val totalPlannedCount = doses.size + hourlyDoses.size
    val totalTakenCount = takenDoses.size + takenHourlyDoses.size
    val totalPendingCount = pendingDoses.size + pendingHourlyDoses.size

    val rawProgress = if (totalPlannedCount == 0) 0f else totalTakenCount.toFloat() / totalPlannedCount.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "daily_progress"
    )
    val progressPercent = (rawProgress * 100).toInt()

    var showSnoozeDialog by remember { mutableStateOf(false) }
    var selectedDoseForSheet by remember { mutableStateOf<DoseItem?>(null) }
    var selectedHourlyDoseForSheet by remember { mutableStateOf<HourlyDoseItem?>(null) }

    val activeSnoozeMillis = remember(pendingDoses) {
        val now = System.currentTimeMillis()
        pendingDoses.mapNotNull { it.snoozeUntilMillis }.filter { it > now }.maxOrNull()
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
            // Sky-Blue Liquid Glass Hero Card
            item {
                val glass = MaterialTheme.glassColors
                GlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = CircleShape,
                                    color = glass.heroPillBg
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = glass.onHero,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "یادآور روزانه ${formatPersianTime(settings.reminderHour, settings.reminderMinute)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.onHero
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = weekdayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onHeroMuted
                                )
                                Text(
                                    text = todayJalali.formatLong(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = glass.onHero
                                )
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(72.dp)
                            ) {
                                CircularProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier.size(72.dp),
                                    color = glass.onHero,
                                    trackColor = glass.heroTrack,
                                    strokeWidth = 6.dp,
                                    strokeCap = StrokeCap.Round
                                )
                                Text(
                                    text = "${progressPercent.toPersianString()}٪",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = glass.onHero
                                )
                            }
                        }

                        if (totalPlannedCount > 0) {
                            Spacer(modifier = Modifier.height(14.dp))
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = glass.onHero,
                                trackColor = glass.heroTrack
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TodayStatPill(
                                label = "برنامه‌ریزی‌شده",
                                count = totalPlannedCount,
                                modifier = Modifier.weight(1f)
                            )
                            TodayStatPill(
                                label = "مصرف‌شده",
                                count = totalTakenCount,
                                modifier = Modifier.weight(1f)
                            )
                            TodayStatPill(
                                label = "باقی‌مانده",
                                count = totalPendingCount,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (settings.notificationsEnabled && !hasNotificationPermission) {
                item {
                    GlassCard(
                        tintColor = MaterialTheme.colorScheme.tertiaryContainer,
                        borderColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "مجوز اعلان‌ها فعال نیست؛ برای دریافت یادآورهای دارو آن را فعال کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = onRequestNotificationPermission,
                                modifier = Modifier.testTag("today_grant_notification_button")
                            ) {
                                Text("فعال‌سازی")
                            }
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(
                    visible = promptNextReminderAfterTake && pendingDoses.isNotEmpty(),
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180))
                ) {
                    GlassCard(
                        tintColor = MaterialTheme.colorScheme.secondaryContainer,
                        borderColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${pendingDoses.size.toPersianString()} داروی دیگر برای امروز باقی مانده است. می‌خواهید زمان یادآوری بعدی آن‌ها را تنظیم کنید؟",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = onDismissNextReminderPrompt,
                                    modifier = Modifier.testTag("today_dismiss_next_reminder")
                                ) {
                                    Text("فعلاً نیازی نیست")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        onDismissNextReminderPrompt()
                                        showSnoozeDialog = true
                                    },
                                    modifier = Modifier.testTag("today_set_next_reminder_button")
                                ) {
                                    Text("انتخاب زمان یادآوری")
                                }
                            }
                        }
                    }
                }
            }

            if (activeSnoozeMillis != null && pendingDoses.isNotEmpty()) {
                item {
                    val cal = Calendar.getInstance().apply { timeInMillis = activeSnoozeMillis }
                    val timeLabel = formatPersianTime(
                        cal.get(Calendar.HOUR_OF_DAY),
                        cal.get(Calendar.MINUTE)
                    )
                    GlassCard(
                        tintColor = MaterialTheme.colorScheme.tertiaryContainer,
                        borderColor = MaterialTheme.colorScheme.tertiary,
                        elevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Snooze,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "یادآوری مجدد برای داروهای باقی‌مانده در ساعت $timeLabel تنظیم شده است.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (missedPastDoses.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "نوبت‌های مصرف‌نشده روزهای قبل (${missedPastDoses.size.toPersianString()})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                items(
                    items = missedPastDoses,
                    key = { "missed_${it.medicationId}_${it.scheduledEpochDay}" }
                ) { missed ->
                    Box(modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(180))) {
                        MissedPastDoseCard(
                            item = missed,
                            todayEpochDay = todayEpochDay,
                            onTakeToday = { onTakeMissedToday(missed) },
                            onAlreadyTaken = { onRecordMissedAlreadyTaken(missed) },
                            onContinuePrevious = { onContinuePreviousSchedule(missed) }
                        )
                    }
                }
            }

            if (totalPlannedCount == 0) {
                if (missedPastDoses.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.med_empty_illustration_1797115302230),
                                    contentDescription = "تصویر یادآور دارو",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(18.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "امروز دارویی برنامه‌ریزی نشده است",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "برای ثبت برنامه مصرف روزانه یا ساعتی داروها به بخش «داروها» مراجعه کنید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                FilledTonalButton(
                                    onClick = onNavigateToMedications,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("today_empty_add_med_button")
                                ) {
                                    Text("مدیریت داروها")
                                }
                            }
                        }
                    }
                }
            } else {
                if (pendingHourlyDoses.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "داروهای ساعتی امروز (${pendingHourlyDoses.size.toPersianString()})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "یادآوری با آلارم",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    items(pendingHourlyDoses, key = { "hourly_pending_${it.id}" }) { hourlyDose ->
                        Box(modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(180))) {
                            TodayHourlyDoseCard(
                                dose = hourlyDose,
                                todayEpochDay = todayEpochDay,
                                onCardClick = { selectedHourlyDoseForSheet = hourlyDose },
                                onMarkTaken = { onMarkHourlyTaken(hourlyDose.id) }
                            )
                        }
                    }
                }

                if (pendingDoses.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "داروهای باقی‌مانده امروز (${pendingDoses.size.toPersianString()})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (pendingDoses.size > 1) {
                                TextButton(
                                    onClick = { showSnoozeDialog = true },
                                    modifier = Modifier.testTag("today_snooze_all_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Snooze,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("یادآوری مجدد همه")
                                }
                            }
                        }
                    }

                    items(pendingDoses, key = { "daily_pending_${it.id}" }) { dose ->
                        Box(modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(180))) {
                            TodayDoseCard(
                                dose = dose,
                                activeSnoozeMillis = activeSnoozeMillis,
                                onCardClick = { selectedDoseForSheet = dose },
                                onMarkTaken = { onMarkTaken(dose.id) },
                                onSnoozeClick = { showSnoozeDialog = true }
                            )
                        }
                    }
                }

                if (totalPendingCount == 0 && totalTakenCount > 0) {
                    item {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.96f)
                        ) {
                            GlassCard(
                                tintColor = MaterialTheme.colorScheme.secondaryContainer,
                                borderColor = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column {
                                        Text(
                                            text = "آفرین! تمام داروهای امروز مصرف شدند",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "یادآورها و آلارم‌های این نوبت‌ها متوقف شدند. برای اصلاح وضعیت، روی هر دارو بزنید.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (totalTakenCount > 0) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "مصرف‌شده‌های امروز (${totalTakenCount.toPersianString()})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "برای تغییر وضعیت لمس کنید",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    items(takenHourlyDoses, key = { "hourly_taken_${it.id}" }) { hourlyDose ->
                        Box(modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(180))) {
                            TakenHourlyDoseCard(
                                dose = hourlyDose,
                                onClick = { selectedHourlyDoseForSheet = hourlyDose }
                            )
                        }
                    }
                    items(takenDoses, key = { "daily_taken_${it.id}" }) { dose ->
                        Box(modifier = Modifier.animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(180))) {
                            TakenDoseCard(
                                dose = dose,
                                onClick = { selectedDoseForSheet = dose }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSnoozeDialog) {
        SnoozeSelectionDialog(
            pendingCount = pendingDoses.size,
            onDismiss = { showSnoozeDialog = false },
            onSelectHours = { hours ->
                showSnoozeDialog = false
                onSnoozeHours(hours)
            }
        )
    }

    selectedDoseForSheet?.let { dose ->
        val liveDose = doses.find { it.id == dose.id } ?: dose
        DoseDetailBottomSheet(
            dose = liveDose,
            themeMode = settings.themeMode,
            onDismiss = { selectedDoseForSheet = null },
            onMarkTaken = { onMarkTaken(liveDose.id) },
            onRevertToPending = { onRevertToPending(liveDose.id) },
            onSnoozeClick = { showSnoozeDialog = true }
        )
    }

    selectedHourlyDoseForSheet?.let { hourlyDose ->
        val liveDose = hourlyDoses.find { it.id == hourlyDose.id } ?: hourlyDose
        HourlyDoseDetailBottomSheet(
            dose = liveDose,
            onDismiss = { selectedHourlyDoseForSheet = null },
            onMarkTaken = { onMarkHourlyTaken(liveDose.id) },
            onRevertToPending = { onRevertHourlyToPending(liveDose.id) }
        )
    }
}

@Composable
private fun TodayStatPill(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    val glass = MaterialTheme.glassColors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(glass.heroPillBg)
            .border(1.dp, glass.heroPillBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = count,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                label = "stat_count"
            ) { animatedCount ->
                Text(
                    text = animatedCount.toPersianString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = glass.onHero
                )
            }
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
private fun TodayDoseCard(
    dose: DoseItem,
    activeSnoozeMillis: Long?,
    onCardClick: () -> Unit,
    onMarkTaken: () -> Unit,
    onSnoozeClick: () -> Unit
) {
    val timeText = remember(dose, activeSnoozeMillis) {
        val snooze = activeSnoozeMillis
        if (snooze != null && snooze > System.currentTimeMillis()) {
            val cal = Calendar.getInstance().apply { timeInMillis = snooze }
            "${formatPersianTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))} (یادآوری مجدد)"
        } else {
            formatPersianTime(dose.reminderHour, dose.reminderMinute)
        }
    }

    GlassCard(
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("today_dose_card_${dose.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconBadge(
                        icon = Icons.Rounded.Medication,
                        tint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                        size = 46.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = dose.medicationName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val quantityLabel = if (dose.isUnlimited) {
                            "نامحدود"
                        } else {
                            "${dose.remainingQuantity.toPersianString()} عدد باقی‌مانده"
                        }
                        Text(
                            text = quantityLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                GlassStatusChip(
                    text = dose.status.persianLabel,
                    backgroundColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AccessTime,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ساعت یادآوری: $timeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onMarkTaken,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("take_dose_button_${dose.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("خوردم")
                }

                OutlinedButton(
                    onClick = onSnoozeClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("snooze_dose_button_${dose.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Snooze,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("بعداً یادآوری کن")
                }
            }
        }
    }
}

@Composable
private fun TakenDoseCard(
    dose: DoseItem,
    onClick: () -> Unit
) {
    val takenTimeText = remember(dose.takenAtMillis) {
        dose.takenAtMillis?.let { millis ->
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            "ساعت ${formatPersianTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))}"
        } ?: ""
    }

    GlassCard(
        tintColor = MaterialTheme.colorScheme.secondaryContainer,
        borderColor = MaterialTheme.colorScheme.secondary,
        elevation = 2.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("taken_dose_card_${dose.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "مصرف‌شده",
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = dose.medicationName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val detail = buildString {
                        if (dose.isUnlimited) append("نامحدود")
                        else append("${dose.remainingQuantity.toPersianString()} عدد باقی‌مانده")
                        if (takenTimeText.isNotEmpty()) append(" • $takenTimeText")
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassStatusChip(
                    text = "مصرف‌شده",
                    backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = "تغییر وضعیت",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MissedPastDoseCard(
    item: MissedPastDoseItem,
    todayEpochDay: Long,
    onTakeToday: () -> Unit,
    onAlreadyTaken: () -> Unit,
    onContinuePrevious: () -> Unit
) {
    val dateLabel = remember(item.scheduledEpochDay, todayEpochDay) {
        if (item.scheduledEpochDay == todayEpochDay - 1L) {
            "دیروز (${JalaliCalendar.fromEpochDay(item.scheduledEpochDay).formatLong()})"
        } else {
            val j = JalaliCalendar.fromEpochDay(item.scheduledEpochDay)
            "${JalaliCalendar.dayOfWeekName(item.scheduledEpochDay)}، ${j.formatLong()}"
        }
    }
    val intervalText = remember(item.intervalDays) {
        MedicationScheduleCalculator.intervalLabel(item.intervalDays)
    }

    GlassCard(
        tintColor = MaterialTheme.colorScheme.tertiaryContainer,
        borderColor = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("missed_dose_card_${item.medicationId}_${item.scheduledEpochDay}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconBadge(
                        icon = Icons.Rounded.WarningAmber,
                        tint = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = item.medicationName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "نوبت ثبت‌نشده از $dateLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val stockLabel = if (item.isUnlimited) "نامحدود" else "${item.remainingQuantity.toPersianString()} عدد باقی‌مانده"
                        Text(
                            text = "$intervalText • $stockLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                GlassStatusChip(
                    text = "مصرف‌نشده",
                    backgroundColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "وضعیت این نوبت جاافتاده را مشخص کنید:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onTakeToday,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("missed_take_today_button_${item.medicationId}_${item.scheduledEpochDay}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("امروز مصرفش می‌کنم")
                }

                FilledTonalButton(
                    onClick = onAlreadyTaken,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("missed_already_taken_button_${item.medicationId}_${item.scheduledEpochDay}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HistoryEdu,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("قبلاً مصرف کرده‌ام اما ثبت نکرده‌ام")
                }

                OutlinedButton(
                    onClick = onContinuePrevious,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("missed_continue_schedule_button_${item.medicationId}_${item.scheduledEpochDay}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventRepeat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("طبق برنامه قبلی ادامه پیدا کند")
                }
            }
        }
    }
}

@Composable
private fun TodayHourlyDoseCard(
    dose: HourlyDoseItem,
    todayEpochDay: Long,
    onCardClick: () -> Unit,
    onMarkTaken: () -> Unit
) {
    val intervalText = remember(dose.intervalHours) {
        MedicationScheduleCalculator.hourlyIntervalLabel(dose.intervalHours)
    }
    val timeText = formatPersianTime(dose.scheduledHour, dose.scheduledMinute)
    val dayPrefix = if (dose.scheduledEpochDay < todayEpochDay) "نوبت معوق • " else ""

    GlassCard(
        borderColor = MaterialTheme.colorScheme.tertiary,
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("today_hourly_dose_card_${dose.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconBadge(
                        icon = Icons.Rounded.Alarm,
                        tint = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                        size = 46.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = dose.medicationName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val quantityLabel = if (dose.isUnlimited) {
                            "نامحدود"
                        } else {
                            "${dose.remainingQuantity.toPersianString()} عدد باقی‌مانده"
                        }
                        Text(
                            text = "مصرف ساعتی ($intervalText) • $quantityLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                GlassStatusChip(
                    text = if (dose.isRepeatActive) "تکرار ۵ دقیقه‌ای" else "آلارم",
                    backgroundColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AccessTime,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${dayPrefix}ساعت آلارم: $timeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (dose.isRepeatActive) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "آلارم این نوبت تا ثبت «خوردم» هر ۵ دقیقه تکرار می‌شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onMarkTaken,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("take_hourly_dose_button_${dose.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("خوردم")
            }
        }
    }
}

@Composable
private fun TakenHourlyDoseCard(
    dose: HourlyDoseItem,
    onClick: () -> Unit
) {
    val scheduledTime = formatPersianTime(dose.scheduledHour, dose.scheduledMinute)
    GlassCard(
        tintColor = MaterialTheme.colorScheme.secondaryContainer,
        borderColor = MaterialTheme.colorScheme.secondary,
        elevation = 2.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("taken_hourly_dose_card_${dose.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "مصرف‌شده",
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = dose.medicationName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val detail = buildString {
                        append("ساعتی • نوبت $scheduledTime")
                        if (!dose.isUnlimited) {
                            append(" • ${dose.remainingQuantity.toPersianString()} باقی‌مانده")
                        }
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassStatusChip(
                    text = "مصرف‌شده",
                    backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = "تغییر وضعیت",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
