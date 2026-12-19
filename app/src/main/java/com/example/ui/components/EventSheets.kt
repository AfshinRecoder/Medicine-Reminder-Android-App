package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Snooze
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toEnglishDigits
import com.example.domain.jalali.toPersianString
import com.example.domain.model.DoseItem
import com.example.domain.model.DoseStatus
import com.example.domain.model.EventReminderOption
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.ThemeMode
import androidx.compose.material3.TimePickerDefaults
import com.example.ui.theme.glassColors

val EventTypePickerOrder: List<HealthEventType> = listOf(
    HealthEventType.MEDICATION,
    HealthEventType.DOCTOR_VISIT,
    HealthEventType.FACIAL_APPOINTMENT,
    HealthEventType.LASER_APPOINTMENT,
    HealthEventType.LAB_TEST,
    HealthEventType.INJECTION_VACCINE,
    HealthEventType.PHARMACY_PURCHASE,
    HealthEventType.OTHER
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoseDetailBottomSheet(
    dose: DoseItem,
    themeMode: ThemeMode,
    onDismiss: () -> Unit,
    onMarkTaken: (() -> Unit)? = null,
    onRevertToPending: (() -> Unit)? = null,
    onSnoozeClick: (() -> Unit)? = null
) {
    val style = HealthEventType.MEDICATION.visualStyle(themeMode)
    val dateJalali = remember(dose.scheduledEpochDay) {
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
                    icon = Icons.Rounded.Medication,
                    tint = style.color,
                    containerColor = style.containerColor,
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
                        text = "برنامه مصرف داروی اصلی",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(status = dose.status)
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(14.dp))

            DetailInfoRow(
                icon = Icons.Rounded.CalendarMonth,
                label = "تاریخ نوبت",
                value = "$weekday، ${dateJalali.formatLong()}"
            )
            Spacer(modifier = Modifier.height(10.dp))
            DetailInfoRow(
                icon = Icons.Rounded.AccessTime,
                label = "ساعت یادآوری",
                value = formatPersianTime(dose.reminderHour, dose.reminderMinute)
            )
            Spacer(modifier = Modifier.height(10.dp))
            val qtyValue = if (dose.isUnlimited) {
                "نامحدود"
            } else {
                "${dose.remainingQuantity.toPersianString()} عدد باقی‌مانده"
            }
            DetailInfoRow(
                icon = Icons.Rounded.Medication,
                label = "موجودی",
                value = qtyValue
            )

            if (dose.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "یادداشت: ${dose.notes}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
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
                        .testTag("revert_dose_button_${dose.id}")
                ) {
                    Icon(imageVector = Icons.Rounded.Replay, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تغییر به مصرف‌نشده")
                }
            } else if ((dose.status == DoseStatus.PENDING || dose.status == DoseStatus.MISSED) && onMarkTaken != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onMarkTaken()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("sheet_take_dose_button_${dose.id}")
                    ) {
                        Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خوردم")
                    }
                    if (onSnoozeClick != null && dose.status == DoseStatus.PENDING) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSnoozeClick()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("sheet_snooze_dose_button_${dose.id}")
                        ) {
                            Icon(imageVector = Icons.Rounded.Snooze, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("بعداً یادآوری کن")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventTypePickerBottomSheet(
    themeMode: ThemeMode,
    selectedDateLabel: String,
    onDismiss: () -> Unit,
    onSelectType: (HealthEventType) -> Unit
) {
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
            Text(
                text = "انتخاب نوع رویداد تقویم",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = selectedDateLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))

            val types = EventTypePickerOrder
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                types.chunked(2).forEach { rowTypes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTypes.forEach { eventType ->
                            val visual = eventType.visualStyle(themeMode)
                            GlassCard(
                                tintColor = visual.containerColor,
                                borderColor = visual.color,
                                shape = RoundedCornerShape(20.dp),
                                elevation = 2.dp,
                                onClick = { onSelectType(eventType) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("event_type_${eventType.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(visual.containerColor.copy(alpha = 0.9f))
                                            .border(1.dp, visual.color.copy(alpha = 0.35f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = visual.icon,
                                            contentDescription = eventType.persianLabel,
                                            tint = visual.color
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = eventType.persianLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HealthEventFormDialog(
    eventType: HealthEventType,
    initialEpochDay: Long,
    todayEpochDay: Long,
    dailyReminderHour: Int = 12,
    dailyReminderMinute: Int = 0,
    existingMedicationNames: List<String> = emptyList(),
    existingEvent: HealthEvent? = null,
    onDismiss: () -> Unit,
    onSave: (HealthEvent) -> Unit
) {
    val isPharmacy = eventType == HealthEventType.PHARMACY_PURCHASE
    val isMedEvent = eventType == HealthEventType.MEDICATION

    var title by remember { mutableStateOf(existingEvent?.title ?: "") }
    var scheduledEpochDay by remember {
        mutableLongStateOf(existingEvent?.scheduledEpochDay ?: initialEpochDay)
    }
    var doseQuantityText by remember {
        mutableStateOf((existingEvent?.doseQuantity ?: 1).toString())
    }
    var eventHour by remember {
        mutableIntStateOf(
            existingEvent?.eventHour ?: if (isMedEvent) dailyReminderHour else 17
        )
    }
    var eventMinute by remember {
        mutableIntStateOf(
            existingEvent?.eventMinute ?: if (isMedEvent) dailyReminderMinute else 0
        )
    }
    var location by remember { mutableStateOf(existingEvent?.location ?: "") }
    var notes by remember { mutableStateOf(existingEvent?.notes ?: "") }
    var reminderOption by remember {
        mutableStateOf(existingEvent?.reminderOption ?: EventReminderOption.CUSTOM_TIME)
    }
    var customReminderHour by remember {
        mutableIntStateOf(
            existingEvent?.customReminderHour ?: if (isMedEvent) dailyReminderHour else 12
        )
    }
    var customReminderMinute by remember {
        mutableIntStateOf(
            existingEvent?.customReminderMinute ?: if (isMedEvent) dailyReminderMinute else 0
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showEventTimePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val titleLabel = when (eventType) {
        HealthEventType.MEDICATION -> "نام دارو"
        HealthEventType.DOCTOR_VISIT -> "نام پزشک یا عنوان ویزیت"
        HealthEventType.LAB_TEST -> "عنوان آزمایش"
        HealthEventType.INJECTION_VACCINE -> "عنوان تزریق یا واکسن"
        HealthEventType.PHARMACY_PURCHASE -> "نام دارو یا اقلام موردنیاز"
        HealthEventType.LASER_APPOINTMENT -> "عنوان یا ناحیه وقت لیزر"
        HealthEventType.FACIAL_APPOINTMENT -> "عنوان خدمات فیشیال"
        HealthEventType.OTHER -> "عنوان رویداد"
    }
    val locationLabel = when (eventType) {
        HealthEventType.DOCTOR_VISIT -> "نام مرکز درمانی یا آدرس (اختیاری)"
        HealthEventType.LAB_TEST -> "نام آزمایشگاه (اختیاری)"
        HealthEventType.INJECTION_VACCINE -> "محل مراجعه (اختیاری)"
        HealthEventType.LASER_APPOINTMENT -> "نام کلینیک یا مرکز زیبایی (اختیاری)"
        HealthEventType.FACIAL_APPOINTMENT -> "نام کلینیک یا مرکز پوست و زیبایی (اختیاری)"
        else -> null
    }
    val notesPlaceholder = when (eventType) {
        HealthEventType.MEDICATION -> "مثلاً همراه با غذا یا نوبت تقویمی"
        HealthEventType.LAB_TEST -> "مثلاً ناشتا بودن یا همراه داشتن مدارک"
        HealthEventType.LASER_APPOINTMENT -> "مثلاً شماره جلسه یا نکات قبل و بعد از لیزر"
        HealthEventType.FACIAL_APPOINTMENT -> "مثلاً نوع پاکسازی پوست یا مراقبت‌های پس از فیشیال"
        else -> "یادداشت دلخواه خود را بنویسید"
    }

    RtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = if (existingEvent == null) "ثبت ${eventType.persianLabel}" else "ویرایش ${eventType.persianLabel}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                if (isMedEvent) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "رویداد مستقل تقویم — بدون تغییر در فهرست یا موجودی داروهای اصلی",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text(titleLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_form_title_input")
                )

                if (isMedEvent && existingMedicationNames.isNotEmpty() && existingEvent == null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        existingMedicationNames.take(6).forEach { suggestion ->
                            FilterChip(
                                selected = title == suggestion,
                                onClick = {
                                    title = suggestion
                                    errorMessage = null
                                },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                }

                if (isMedEvent) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = doseQuantityText,
                        onValueChange = {
                            doseQuantityText = it
                            errorMessage = null
                        },
                        label = { Text("تعداد مصرف در این رویداد") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("event_form_dose_qty_input")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                val jalaliDate = JalaliCalendar.fromEpochDay(scheduledEpochDay)
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("event_form_date_button")
                ) {
                    Icon(imageVector = Icons.Rounded.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تاریخ: ${JalaliCalendar.dayOfWeekName(scheduledEpochDay)}، ${jalaliDate.formatLong()}")
                }

                if (!isPharmacy && (!isMedEvent || reminderOption != EventReminderOption.CUSTOM_TIME)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val timeTitle = when (eventType) {
                        HealthEventType.MEDICATION -> "ساعت مصرف"
                        HealthEventType.DOCTOR_VISIT -> "ساعت مراجعه"
                        HealthEventType.LAB_TEST -> "ساعت مراجعه به آزمایشگاه"
                        HealthEventType.LASER_APPOINTMENT -> "ساعت نوبت لیزر"
                        HealthEventType.FACIAL_APPOINTMENT -> "ساعت نوبت فیشیال"
                        else -> "ساعت رویداد"
                    }
                    OutlinedButton(
                        onClick = { showEventTimePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("event_form_time_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.AccessTime, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("$timeTitle: ${formatPersianTime(eventHour, eventMinute)}")
                    }
                }

                if (locationLabel != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text(locationLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("event_form_location_input")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("توضیحات (اختیاری)") },
                    placeholder = { Text(notesPlaceholder) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_form_notes_input")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (isPharmacy) "ساعت یادآوری" else "زمان یادآوری (مستقل از سایر یادآوری‌ها)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (!isPharmacy) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EventReminderOption.entries.forEach { option ->
                            FilterChip(
                                selected = reminderOption == option,
                                onClick = { reminderOption = option },
                                label = { Text(option.persianLabel) },
                                modifier = Modifier.testTag("event_reminder_opt_${option.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (isPharmacy || reminderOption == EventReminderOption.CUSTOM_TIME) {
                    OutlinedButton(
                        onClick = { showReminderTimePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("event_form_reminder_time_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.NotificationsActive, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ساعت اعلان: ${formatPersianTime(customReminderHour, customReminderMinute)}")
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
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
                    TextButton(onClick = onDismiss) {
                        Text("انصراف")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cleanTitle = title.trim()
                            if (cleanTitle.isEmpty()) {
                                errorMessage = if (isMedEvent) "لطفاً نام دارو را وارد کنید." else "لطفاً عنوان رویداد را وارد کنید."
                                return@Button
                            }
                            val parsedQty = if (isMedEvent) {
                                doseQuantityText.trim().toEnglishDigits().toIntOrNull()
                            } else 1
                            if (isMedEvent && (parsedQty == null || parsedQty < 1)) {
                                errorMessage = "لطفاً تعداد معتبر (حداقل ۱) وارد کنید."
                                return@Button
                            }

                            val effectiveOption = if (isPharmacy) {
                                EventReminderOption.CUSTOM_TIME
                            } else {
                                reminderOption
                            }
                            val effectiveEventHour = if (isPharmacy || (isMedEvent && effectiveOption == EventReminderOption.CUSTOM_TIME)) {
                                customReminderHour
                            } else {
                                eventHour
                            }
                            val effectiveEventMinute = if (isPharmacy || (isMedEvent && effectiveOption == EventReminderOption.CUSTOM_TIME)) {
                                customReminderMinute
                            } else {
                                eventMinute
                            }

                            onSave(
                                HealthEvent(
                                    id = existingEvent?.id ?: 0L,
                                    eventType = eventType,
                                    title = cleanTitle,
                                    scheduledEpochDay = scheduledEpochDay,
                                    eventHour = effectiveEventHour,
                                    eventMinute = effectiveEventMinute,
                                    doseQuantity = parsedQty ?: 1,
                                    location = location.trim(),
                                    notes = notes.trim(),
                                    reminderOption = effectiveOption,
                                    customReminderHour = customReminderHour,
                                    customReminderMinute = customReminderMinute,
                                    isCompleted = existingEvent?.isCompleted ?: false,
                                    completedAtMillis = existingEvent?.completedAtMillis,
                                    createdAtMillis = existingEvent?.createdAtMillis ?: System.currentTimeMillis()
                                )
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("event_form_save_button")
                    ) {
                        Text(if (existingEvent == null) "ثبت رویداد" else "ذخیره تغییرات")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialEpochDay = scheduledEpochDay,
            todayEpochDay = todayEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                scheduledEpochDay = picked
                showDatePicker = false
            }
        )
    }

    if (showEventTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = eventHour,
            initialMinute = eventMinute,
            is24Hour = true
        )
        RtlDialog(onDismissRequest = { showEventTimePicker = false }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isMedEvent) "انتخاب ساعت مصرف" else "انتخاب ساعت رویداد",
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
                        TextButton(onClick = { showEventTimePicker = false }) { Text("انصراف") }
                        Button(onClick = {
                            eventHour = pickerState.hour
                            eventMinute = pickerState.minute
                            showEventTimePicker = false
                        }) { Text("تأیید") }
                    }
                }
            }
        }
    }

    if (showReminderTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = customReminderHour,
            initialMinute = customReminderMinute,
            is24Hour = true
        )
        RtlDialog(onDismissRequest = { showReminderTimePicker = false }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "انتخاب ساعت اعلان",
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
                        TextButton(onClick = { showReminderTimePicker = false }) { Text("انصراف") }
                        Button(onClick = {
                            customReminderHour = pickerState.hour
                            customReminderMinute = pickerState.minute
                            showReminderTimePicker = false
                        }) { Text("تأیید") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthEventDetailBottomSheet(
    event: HealthEvent,
    todayEpochDay: Long,
    themeMode: ThemeMode,
    onDismiss: () -> Unit,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val visual = event.eventType.visualStyle(themeMode)
    val jalaliDate = remember(event.scheduledEpochDay) {
        JalaliCalendar.fromEpochDay(event.scheduledEpochDay)
    }
    val weekday = remember(event.scheduledEpochDay) {
        JalaliCalendar.dayOfWeekName(event.scheduledEpochDay)
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                    icon = visual.icon,
                    tint = visual.color,
                    containerColor = visual.containerColor,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${event.eventType.persianLabel} • رویداد تقویم",
                        style = MaterialTheme.typography.bodySmall,
                        color = visual.color,
                        fontWeight = FontWeight.Medium
                    )
                }

                val isMedEvent = event.eventType == HealthEventType.MEDICATION
                val statusText = when {
                    event.isCompleted -> if (isMedEvent) "مصرف‌شده" else "انجام‌شده"
                    event.scheduledEpochDay < todayEpochDay -> if (isMedEvent) "مصرف‌نشده" else "انجام‌نشده"
                    else -> "در انتظار"
                }
                val statusBg = if (event.isCompleted) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else if (event.scheduledEpochDay < todayEpochDay) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
                val statusFg = if (event.isCompleted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else if (event.scheduledEpochDay < todayEpochDay) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
                GlassStatusChip(text = statusText, backgroundColor = statusBg, contentColor = statusFg)
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(14.dp))

            DetailInfoRow(
                icon = Icons.Rounded.CalendarMonth,
                label = "تاریخ",
                value = "$weekday، ${jalaliDate.formatLong()}"
            )
            if (event.eventType == HealthEventType.MEDICATION) {
                Spacer(modifier = Modifier.height(10.dp))
                DetailInfoRow(
                    icon = Icons.Rounded.Medication,
                    label = "تعداد مصرف",
                    value = "${event.doseQuantity.toPersianString()} عدد"
                )
            }
            if (event.eventType != HealthEventType.PHARMACY_PURCHASE &&
                !(event.eventType == HealthEventType.MEDICATION && event.reminderOption == EventReminderOption.CUSTOM_TIME)
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                DetailInfoRow(
                    icon = Icons.Rounded.AccessTime,
                    label = "ساعت رویداد",
                    value = formatPersianTime(event.eventHour, event.eventMinute)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            DetailInfoRow(
                icon = Icons.Rounded.NotificationsActive,
                label = "زمان یادآوری",
                value = formatEventReminderLabel(event)
            )
            if (event.location.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                DetailInfoRow(
                    icon = Icons.Rounded.LocationOn,
                    label = "محل مراجعه",
                    value = event.location
                )
            }
            if (event.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "یادداشت: ${event.notes}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    onToggleCompleted()
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("event_detail_toggle_status")
            ) {
                Icon(
                    imageVector = if (event.isCompleted) Icons.Rounded.Replay else Icons.Rounded.CheckCircle,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                val doneLabel = if (event.eventType == HealthEventType.MEDICATION) {
                    if (event.isCompleted) "تغییر به مصرف‌نشده" else "ثبت مصرف رویداد"
                } else {
                    if (event.isCompleted) "تغییر به انجام‌نشده" else "ثبت به‌عنوان انجام‌شده"
                }
                Text(doneLabel)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onEdit()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("event_detail_edit_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ویرایش")
                }
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("event_detail_delete_button")
                ) {
                    Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حذف")
                }
            }
        }
    }

    if (showDeleteConfirm) {
        RtlDialog(onDismissRequest = { showDeleteConfirm = false }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "حذف رویداد",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "آیا از حذف رویداد «${event.title}» و لغو یادآور آن اطمینان دارید؟",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showDeleteConfirm = false }) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                showDeleteConfirm = false
                                onDelete()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.testTag("confirm_delete_event_button")
                        ) {
                            Text("حذف")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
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

@Composable
private fun StatusBadge(status: DoseStatus) {
    val (bg, fg) = when (status) {
        DoseStatus.TAKEN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        DoseStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        DoseStatus.MISSED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        DoseStatus.SCHEDULED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    GlassStatusChip(text = status.persianLabel, backgroundColor = bg, contentColor = fg)
}
