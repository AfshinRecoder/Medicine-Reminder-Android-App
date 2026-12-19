package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toEnglishDigits
import com.example.domain.jalali.toPersianString
import com.example.domain.model.DoseStatus
import com.example.domain.model.HourlyDoseItem
import com.example.domain.model.HourlyMedication
import com.example.domain.model.HourlyPastSchedulePreview
import com.example.domain.model.HourlyStartMode
import com.example.domain.model.MedicationScheduleCalculator
import com.example.ui.theme.glassColors

@Composable
fun MedicationTypeSelectionDialog(
    onDismiss: () -> Unit,
    onSelectDaily: () -> Unit,
    onSelectHourly: () -> Unit
) {
    RtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "انتخاب نوع مصرف دارو",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "نحوه یادآوری و زمان‌بندی مناسب داروی جدید را انتخاب کنید:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )

                // Option 1: Daily / Periodic Medication
                GlassCard(
                    tintColor = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = MaterialTheme.colorScheme.primary,
                    elevation = 3.dp,
                    onClick = onSelectDaily,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("med_type_daily_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        GlassIconBadge(
                            icon = Icons.Rounded.NotificationsActive,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            size = 46.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مصرف روزانه و دوره‌ای",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "مناسب قرص‌ها و داروهایی که روزانه یا با فاصله چند روز یک‌بار مصرف می‌شوند. یادآوری این حالت از طریق اعلان گوشی انجام می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Option 2: Hourly / Regular Alarm Medication
                GlassCard(
                    tintColor = MaterialTheme.colorScheme.tertiaryContainer,
                    borderColor = MaterialTheme.colorScheme.tertiary,
                    elevation = 3.dp,
                    onClick = onSelectHourly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("med_type_hourly_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        GlassIconBadge(
                            icon = Icons.Rounded.Alarm,
                            tint = MaterialTheme.colorScheme.tertiary,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            size = 46.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مصرف ساعتی و منظم",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "مناسب قرص‌ها و شربت‌هایی که باید در فاصله‌های زمانی مشخص و کمتر از ۲۴ ساعت مصرف شوند. یادآوری این حالت از طریق آلارم انجام می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("med_type_cancel_button")
                    ) {
                        Text("انصراف")
                    }
                }
            }
        }
    }
}

private data class ValidatedHourlyDraft(
    val name: String,
    val isUnlimited: Boolean,
    val totalQuantity: Int,
    val intervalHours: Int,
    val startAtMillis: Long
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HourlyMedicationFormDialog(
    existingMedication: HourlyMedication?,
    nowMillis: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onSaveNew: (
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        confirmPastDoses: Boolean
    ) -> Unit,
    onUpdateExisting: (
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        isActive: Boolean
    ) -> Unit
) {
    val isEditing = existingMedication != null
    val initialTodayEpoch = remember(nowMillis) { JalaliCalendar.epochDayFromMillis(nowMillis) }
    val (nowHour, nowMinute) = remember(nowMillis) { JalaliCalendar.hourMinuteFromMillis(nowMillis) }

    val existingEpochDay = remember(existingMedication) {
        existingMedication?.let { JalaliCalendar.epochDayFromMillis(it.startAtMillis) }
    }
    val (existingHour, existingMinute) = remember(existingMedication, nowHour, nowMinute) {
        if (existingMedication != null) {
            JalaliCalendar.hourMinuteFromMillis(existingMedication.startAtMillis)
        } else {
            nowHour to nowMinute
        }
    }

    var name by remember { mutableStateOf(existingMedication?.name ?: "") }
    var isUnlimited by remember { mutableStateOf(existingMedication?.isUnlimited ?: false) }
    var totalQuantityText by remember {
        mutableStateOf(
            if (existingMedication != null && !existingMedication.isUnlimited) {
                existingMedication.totalQuantity.toString()
            } else ""
        )
    }
    var remainingQuantityText by remember {
        mutableStateOf(
            if (existingMedication != null && !existingMedication.isUnlimited) {
                existingMedication.remainingQuantity.toString()
            } else ""
        )
    }

    val presetIntervals = listOf(4, 6, 8, 12)
    var selectedInterval by remember {
        mutableIntStateOf(existingMedication?.intervalHours ?: 6)
    }
    var isCustomInterval by remember {
        mutableStateOf(existingMedication != null && existingMedication.intervalHours !in presetIntervals)
    }
    var customIntervalText by remember {
        mutableStateOf(
            if (existingMedication != null && existingMedication.intervalHours !in presetIntervals) {
                existingMedication.intervalHours.toString()
            } else ""
        )
    }

    var selectedStartMode by remember {
        mutableStateOf(
            when {
                existingEpochDay == null -> HourlyStartMode.NOW
                existingEpochDay == initialTodayEpoch -> HourlyStartMode.TODAY_AT_TIME
                existingEpochDay == initialTodayEpoch + 1L -> HourlyStartMode.TOMORROW_AT_TIME
                existingEpochDay == initialTodayEpoch - 1L -> HourlyStartMode.YESTERDAY_AT_TIME
                else -> HourlyStartMode.TODAY_AT_TIME
            }
        )
    }
    var keepOriginalEditEpochDay by remember {
        mutableStateOf(
            existingEpochDay != null &&
                existingEpochDay !in listOf(initialTodayEpoch, initialTodayEpoch + 1L, initialTodayEpoch - 1L)
        )
    }
    var selectedHour by remember { mutableIntStateOf(existingHour) }
    var selectedMinute by remember { mutableIntStateOf(existingMinute) }
    var isActive by remember { mutableStateOf(existingMedication?.isActive ?: true) }
    var showTimePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var pastPreview by remember { mutableStateOf<HourlyPastSchedulePreview?>(null) }
    var pendingDraft by remember { mutableStateOf<ValidatedHourlyDraft?>(null) }

    RtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            AnimatedContent(
                targetState = pastPreview != null,
                modifier = Modifier.fillMaxWidth(),
                label = "hourly_form_step"
            ) { showingConfirm ->
                if (showingConfirm && pastPreview != null && pendingDraft != null) {
                    val preview = pastPreview!!
                    val draft = pendingDraft!!
                    val (startH, startM) = JalaliCalendar.hourMinuteFromMillis(draft.startAtMillis)
                    val startJalali = JalaliCalendar.fromEpochDay(JalaliCalendar.epochDayFromMillis(draft.startAtMillis))
                    val nextMillis = preview.firstActiveOccurrenceMillis
                    val nextAlarmText = if (nextMillis != null) {
                        val (nextH, nextM) = JalaliCalendar.hourMinuteFromMillis(nextMillis)
                        val nextJalali = JalaliCalendar.fromEpochDay(JalaliCalendar.epochDayFromMillis(nextMillis))
                        "${nextJalali.formatNumeric()} • ساعت ${formatPersianTime(nextH, nextM)}"
                    } else {
                        "موجودی به اتمام می‌رسد"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تأیید محاسبه نوبت‌های گذشته",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "زمان شروع «${draft.name}» (${startJalali.formatNumeric()} ساعت ${formatPersianTime(startH, startM)}) قبل از زمان فعلی است. بر اساس فاصله ${MedicationScheduleCalculator.hourlyIntervalLabel(draft.intervalHours)}، نوبت‌های گذشته تا این لحظه محاسبه شدند:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        GlassCard(
                            tintColor = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            elevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HourlySummaryRow(
                                    label = "موجودی کل",
                                    value = if (draft.isUnlimited) "نامحدود" else "${preview.totalQuantity.toPersianString()} عدد"
                                )
                                GlassDivider()
                                HourlySummaryRow(
                                    label = "نوبت‌های گذشته ثبت‌شده",
                                    value = "${preview.pastDosesToConsume.toPersianString()} نوبت"
                                )
                                if (!draft.isUnlimited) {
                                    GlassDivider()
                                    HourlySummaryRow(
                                        label = "موجودی باقی‌مانده",
                                        value = "${preview.remainingAfterPast.toPersianString()} عدد",
                                        highlight = true
                                    )
                                }
                                GlassDivider()
                                HourlySummaryRow(
                                    label = "آلارم بعدی",
                                    value = nextAlarmText,
                                    highlight = draft.isUnlimited
                                )
                            }
                        }

                        if (!draft.isUnlimited && preview.pastScheduledDosesCount > draft.totalQuantity) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "توجه: تعداد نوبت‌های گذشته (${preview.pastScheduledDosesCount.toPersianString()}) بیشتر از موجودی کل است؛ بنابراین تمام موجودی در نوبت‌های گذشته مصرف‌شده محسوب می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "با تأیید، نوبت‌های گذشته به‌عنوان مصرف‌شده ثبت می‌شوند${if (!draft.isUnlimited) " و از موجودی کسر می‌گردند" else ""} و آلارم بعدی در زمان دقیق خود تنظیم خواهد شد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pastPreview = null },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hourly_past_confirm_back_button")
                            ) {
                                Text("بازگشت")
                            }
                            Button(
                                onClick = {
                                    onSaveNew(
                                        draft.name,
                                        draft.isUnlimited,
                                        draft.totalQuantity,
                                        draft.intervalHours,
                                        draft.startAtMillis,
                                        true
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hourly_past_confirm_submit_button")
                            ) {
                                Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تأیید و ثبت")
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isEditing) "ویرایش داروی ساعتی" else "ثبت داروی ساعتی و منظم",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "یادآوری در این حالت با آلارم گوشی انجام می‌شود و در صورت ثبت‌نشدن مصرف، هر ۵ دقیقه تکرار می‌گردد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // 1. Medication name
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                errorMessage = null
                            },
                            label = { Text("نام دارو") },
                            placeholder = { Text("مثلاً شربت سرفه یا آموکسی‌سیلین") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hourly_form_name_input")
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // 2. Inventory mode
                        Text(
                            text = "موجودی کل دارو",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = !isUnlimited,
                                onClick = {
                                    isUnlimited = false
                                    errorMessage = null
                                },
                                label = { Text("تعداد مشخص") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hourly_form_limited_chip")
                            )
                            FilterChip(
                                selected = isUnlimited,
                                onClick = {
                                    isUnlimited = true
                                    errorMessage = null
                                },
                                label = { Text("نامحدود") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hourly_form_unlimited_chip")
                            )
                        }

                        if (!isUnlimited) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = totalQuantityText,
                                onValueChange = {
                                    totalQuantityText = it
                                    if (!isEditing) {
                                        remainingQuantityText = it
                                    }
                                    errorMessage = null
                                },
                                label = { Text("تعداد کل نوبت‌ها / قرص‌ها") },
                                placeholder = { Text("مثلاً ۲۰") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hourly_form_total_qty_input")
                            )
                            if (isEditing) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = remainingQuantityText,
                                    onValueChange = {
                                        remainingQuantityText = it
                                        errorMessage = null
                                    },
                                    label = { Text("تعداد باقی‌مانده") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("hourly_form_remaining_qty_input")
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "داروی ساعتی نامحدود تا زمانی که متوقف یا حذف نشود به‌صورت منظم آلارم می‌زند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 3. Interval (< 24 hours)
                        Text(
                            text = "فاصله مصرف (کمتر از ۲۴ ساعت)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            presetIntervals.forEach { hours ->
                                FilterChip(
                                    selected = !isCustomInterval && selectedInterval == hours,
                                    onClick = {
                                        isCustomInterval = false
                                        selectedInterval = hours
                                        errorMessage = null
                                    },
                                    label = { Text("هر ${hours.toPersianString()} ساعت") },
                                    modifier = Modifier.testTag("hourly_form_interval_$hours")
                                )
                            }
                            FilterChip(
                                selected = isCustomInterval,
                                onClick = {
                                    isCustomInterval = true
                                    errorMessage = null
                                },
                                label = { Text("ساعت دلخواه") },
                                modifier = Modifier.testTag("hourly_form_interval_custom")
                            )
                        }

                        if (isCustomInterval) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customIntervalText,
                                onValueChange = {
                                    customIntervalText = it
                                    errorMessage = null
                                },
                                label = { Text("فاصله مصرف برحسب ساعت (۱ تا ۲۳)") },
                                placeholder = { Text("مثلاً ۵") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hourly_form_custom_interval_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 4. Start Time Selection (4 options)
                        Text(
                            text = "زمان شروع مصرف",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HourlyStartMode.entries.forEach { mode ->
                                val selected = !keepOriginalEditEpochDay && selectedStartMode == mode
                                Surface(
                                    onClick = {
                                        keepOriginalEditEpochDay = false
                                        selectedStartMode = mode
                                        errorMessage = null
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                    },
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = if (selected) 1.3.dp else 0.8.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("hourly_start_mode_${mode.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = mode.persianLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (keepOriginalEditEpochDay || selectedStartMode != HourlyStartMode.NOW) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { showTimePicker = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("hourly_form_time_button")
                            ) {
                                Icon(imageVector = Icons.Rounded.AccessTime, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                val prefix = if (keepOriginalEditEpochDay && existingEpochDay != null) {
                                    "${JalaliCalendar.fromEpochDay(existingEpochDay).formatNumeric()} • ساعت"
                                } else {
                                    "ساعت شروع انتخابی:"
                                }
                                Text("$prefix ${formatPersianTime(selectedHour, selectedMinute)}")
                            }
                        }

                        if (isEditing) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "وضعیت دارو (فعال / متوقف)",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Switch(
                                    checked = isActive,
                                    onCheckedChange = { isActive = it },
                                    modifier = Modifier.testTag("hourly_form_active_switch")
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "توجه: ویرایش دارو سوابق مصرف‌شده قبلی در تاریخچه را تغییر نمی‌دهد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (errorMessage != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hourly_form_cancel_button")
                            ) {
                                Text("انصراف")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val cleanName = name.trim()
                                    if (cleanName.isEmpty()) {
                                        errorMessage = "لطفاً نام دارو را وارد کنید."
                                        return@Button
                                    }

                                    val effectiveInterval = if (isCustomInterval) {
                                        customIntervalText.trim().toEnglishDigits().toIntOrNull()
                                    } else {
                                        selectedInterval
                                    }
                                    if (effectiveInterval == null || effectiveInterval !in 1..23) {
                                        errorMessage = "فاصله مصرف ساعتی باید بین ۱ تا ۲۳ ساعت باشد."
                                        return@Button
                                    }

                                    val parsedTotal = if (isUnlimited) {
                                        0
                                    } else {
                                        totalQuantityText.trim().toEnglishDigits().toIntOrNull()
                                    }
                                    if (!isUnlimited && (parsedTotal == null || parsedTotal <= 0)) {
                                        errorMessage = "لطفاً موجودی کل دارو را به‌درستی وارد کنید."
                                        return@Button
                                    }

                                    val currentNow = System.currentTimeMillis()
                                    val currentNowMinute = JalaliCalendar.truncateToMinute(currentNow)
                                    val currentTodayEpoch = JalaliCalendar.epochDayFromMillis(currentNow)

                                    val computedStartAtMillis = if (keepOriginalEditEpochDay && existingEpochDay != null) {
                                        JalaliCalendar.millisFromEpochDayAndTime(
                                            epochDay = existingEpochDay,
                                            hour = selectedHour,
                                            minute = selectedMinute
                                        )
                                    } else {
                                        when (selectedStartMode) {
                                            HourlyStartMode.NOW -> currentNowMinute
                                            HourlyStartMode.TODAY_AT_TIME -> JalaliCalendar.millisFromEpochDayAndTime(
                                                epochDay = currentTodayEpoch,
                                                hour = selectedHour,
                                                minute = selectedMinute
                                            )
                                            HourlyStartMode.TOMORROW_AT_TIME -> JalaliCalendar.millisFromEpochDayAndTime(
                                                epochDay = currentTodayEpoch + 1L,
                                                hour = selectedHour,
                                                minute = selectedMinute
                                            )
                                            HourlyStartMode.YESTERDAY_AT_TIME -> JalaliCalendar.millisFromEpochDayAndTime(
                                                epochDay = currentTodayEpoch - 1L,
                                                hour = selectedHour,
                                                minute = selectedMinute
                                            )
                                        }
                                    }

                                    if (existingMedication != null) {
                                        val parsedRemaining = if (isUnlimited) {
                                            0
                                        } else {
                                            remainingQuantityText.trim().toEnglishDigits().toIntOrNull()
                                        }
                                        if (!isUnlimited && (parsedRemaining == null || parsedRemaining < 0 || parsedRemaining > parsedTotal!!)) {
                                            errorMessage = "تعداد باقی‌مانده باید بین ۰ تا موجودی کل باشد."
                                            return@Button
                                        }
                                        onUpdateExisting(
                                            existingMedication.id,
                                            cleanName,
                                            isUnlimited,
                                            parsedTotal!!,
                                            parsedRemaining!!,
                                            effectiveInterval,
                                            computedStartAtMillis,
                                            isActive
                                        )
                                    } else {
                                        if (computedStartAtMillis < currentNowMinute) {
                                            val preview = MedicationScheduleCalculator.calculateHourlyPastPreview(
                                                totalQuantity = parsedTotal!!,
                                                isUnlimited = isUnlimited,
                                                intervalHours = effectiveInterval,
                                                startAtMillis = computedStartAtMillis,
                                                nowMinuteMillis = currentNowMinute
                                            )
                                            pendingDraft = ValidatedHourlyDraft(
                                                name = cleanName,
                                                isUnlimited = isUnlimited,
                                                totalQuantity = parsedTotal,
                                                intervalHours = effectiveInterval,
                                                startAtMillis = computedStartAtMillis
                                            )
                                            pastPreview = preview
                                        } else {
                                            onSaveNew(
                                                cleanName,
                                                isUnlimited,
                                                parsedTotal!!,
                                                effectiveInterval,
                                                computedStartAtMillis,
                                                false
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("hourly_form_save_button")
                            ) {
                                Text(if (isEditing) "ذخیره تغییرات" else "ادامه و ثبت")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = true
        )
        RtlDialog(onDismissRequest = { showTimePicker = false }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "انتخاب ساعت شروع مصرف",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            clockDialColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            clockDialSelectedContentColor = MaterialTheme.colorScheme.onPrimary,
                            clockDialUnselectedContentColor = MaterialTheme.colorScheme.onSurface,
                            selectorColor = MaterialTheme.colorScheme.primary,
                            periodSelectorBorderColor = MaterialTheme.colorScheme.outline,
                            timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            timeSelectorSelectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            timeSelectorUnselectedContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showTimePicker = false }) { Text("انصراف") }
                        Button(
                            onClick = {
                                selectedHour = pickerState.hour
                                selectedMinute = pickerState.minute
                                showTimePicker = false
                            },
                            modifier = Modifier.testTag("hourly_time_picker_confirm")
                        ) { Text("تأیید") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HourlyDoseDetailBottomSheet(
    dose: HourlyDoseItem,
    onDismiss: () -> Unit,
    onMarkTaken: (() -> Unit)? = null,
    onRevertToPending: (() -> Unit)? = null
) {
    val jalaliDate = remember(dose.scheduledEpochDay) {
        JalaliCalendar.fromEpochDay(dose.scheduledEpochDay)
    }
    val weekday = remember(dose.scheduledEpochDay) {
        JalaliCalendar.dayOfWeekName(dose.scheduledEpochDay)
    }

    RtlModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassIconBadge(
                    icon = Icons.Rounded.Alarm,
                    tint = MaterialTheme.colorScheme.tertiary,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dose.medicationName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "مصرف ساعتی و منظم • ${MedicationScheduleCalculator.hourlyIntervalLabel(dose.intervalHours)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                val (bg, fg) = when (dose.status) {
                    DoseStatus.TAKEN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    DoseStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                    DoseStatus.MISSED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                    DoseStatus.SCHEDULED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                }
                GlassStatusChip(text = dose.status.persianLabel, backgroundColor = bg, contentColor = fg)
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(14.dp))

            HourlySheetRow(
                icon = Icons.Rounded.CalendarMonth,
                label = "تاریخ نوبت",
                value = "$weekday، ${jalaliDate.formatLong()}"
            )
            Spacer(modifier = Modifier.height(10.dp))
            HourlySheetRow(
                icon = Icons.Rounded.AccessTime,
                label = "ساعت آلارم",
                value = formatPersianTime(dose.scheduledHour, dose.scheduledMinute)
            )
            Spacer(modifier = Modifier.height(10.dp))
            HourlySheetRow(
                icon = Icons.Rounded.Medication,
                label = "موجودی",
                value = if (dose.isUnlimited) "نامحدود" else "${dose.remainingQuantity.toPersianString()} عدد باقی‌مانده"
            )

            if (dose.isRepeatActive && dose.status == DoseStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f))
                        .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "تکرار آلارم هر ۵ دقیقه برای این نوبت فعال است و تنها با ثبت «خوردم» متوقف می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (dose.status == DoseStatus.TAKEN && onRevertToPending != null) {
                Button(
                    onClick = {
                        onRevertToPending()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("hourly_revert_dose_button_${dose.id}")
                ) {
                    Icon(imageVector = Icons.Rounded.Replay, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تغییر به مصرف‌نشده")
                }
            } else if ((dose.status == DoseStatus.PENDING || dose.status == DoseStatus.MISSED) && onMarkTaken != null) {
                Button(
                    onClick = {
                        onMarkTaken()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("hourly_sheet_take_dose_button_${dose.id}")
                ) {
                    Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("خوردم")
                }
            }
        }
    }
}

@Composable
private fun HourlySummaryRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HourlySheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
