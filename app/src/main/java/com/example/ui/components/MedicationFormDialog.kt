package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.toEnglishDigits
import com.example.domain.jalali.toPersianString
import com.example.domain.model.Medication
import com.example.domain.model.MedicationScheduleCalculator
import com.example.domain.model.PastSchedulePreview

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicationFormDialog(
    existingMedication: Medication?,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onSaveNew: (
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        confirmPastDoses: Boolean
    ) -> Unit,
    onUpdateExisting: (
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        isActive: Boolean
    ) -> Unit
) {
    val isEditing = existingMedication != null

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
    val presetIntervals = listOf(1, 2, 3, 4, 5, 7)
    var selectedInterval by remember {
        mutableIntStateOf(existingMedication?.intervalDays ?: 1)
    }
    var isCustomInterval by remember {
        mutableStateOf(existingMedication != null && existingMedication.intervalDays !in presetIntervals)
    }
    var customIntervalText by remember {
        mutableStateOf(
            if (existingMedication != null && existingMedication.intervalDays !in presetIntervals) {
                existingMedication.intervalDays.toString()
            } else ""
        )
    }
    var startEpochDay by remember {
        mutableLongStateOf(existingMedication?.startEpochDay ?: todayEpochDay)
    }
    var isActive by remember { mutableStateOf(existingMedication?.isActive ?: true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Past confirmation step state for new limited medication starting in the past
    var pastPreview by remember { mutableStateOf<PastSchedulePreview?>(null) }
    var pendingValidatedData by remember {
        mutableStateOf<Triple<String, Int, Int>?>(null) // name, totalQty, intervalDays
    }

    RtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            AnimatedContent(
                targetState = pastPreview != null,
                modifier = Modifier.fillMaxWidth(),
                label = "medication_form_step"
            ) { showingConfirmation ->
                if (showingConfirmation && pastPreview != null && pendingValidatedData != null) {
                    val preview = pastPreview!!
                    val (validName, validTotal, validInterval) = pendingValidatedData!!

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
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تأیید محاسبه نوبت‌های گذشته",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "تاریخ شروع داروی «$validName» در گذشته است. بر اساس فاصله مصرف (${MedicationScheduleCalculator.intervalLabel(validInterval)})، نوبت‌های قبل از امروز به شکل زیر محاسبه شدند:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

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
                                SummaryRow(
                                    label = "تعداد کل قرص‌ها",
                                    value = "${preview.totalQuantity.toPersianString()} عدد"
                                )
                                GlassDivider()
                                SummaryRow(
                                    label = "تعداد نوبت‌های گذشته",
                                    value = "${preview.pastDosesToConsume.toPersianString()} نوبت"
                                )
                                GlassDivider()
                                SummaryRow(
                                    label = "تعداد قرص‌های باقی‌مانده",
                                    value = "${preview.remainingAfterPast.toPersianString()} عدد",
                                    highlight = true
                                )
                            }
                        }

                        if (preview.pastScheduledDosesCount > preview.totalQuantity) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "توجه: تعداد نوبت‌های گذشته (${preview.pastScheduledDosesCount.toPersianString()}) بیشتر از کل موجودی است؛ بنابراین تمام موجودی در نوبت‌های گذشته مصرف‌شده محسوب می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "با تأیید، نوبت‌های گذشته به‌صورت خودکار به‌عنوان مصرف‌شده ثبت و از موجودی کسر می‌شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pastPreview = null },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("past_confirm_back_button")
                            ) {
                                Text("بازگشت")
                            }
                            Button(
                                onClick = {
                                    onSaveNew(
                                        validName,
                                        false,
                                        validTotal,
                                        validInterval,
                                        startEpochDay,
                                        true
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("past_confirm_submit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null
                                )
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
                        Text(
                            text = if (isEditing) "ویرایش دارو" else "افزودن داروی جدید",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // 1. Medication name
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                errorMessage = null
                            },
                            label = { Text("نام دارو") },
                            placeholder = { Text("مثلاً استامینوفن یا ویتامین D") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("med_form_name_input")
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // 2. Quantity mode
                        Text(
                            text = "نوع موجودی دارو",
                            style = MaterialTheme.typography.titleSmall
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
                                    .testTag("med_form_limited_chip")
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
                                    .testTag("med_form_unlimited_chip")
                            )
                        }

                        if (!isUnlimited) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = totalQuantityText,
                                onValueChange = {
                                    totalQuantityText = it
                                    if (!isEditing) {
                                        remainingQuantityText = it
                                    }
                                    errorMessage = null
                                },
                                label = { Text("تعداد کل قرص‌ها") },
                                placeholder = { Text("مثلاً ۳۰") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("med_form_total_qty_input")
                            )

                            if (isEditing) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = remainingQuantityText,
                                    onValueChange = {
                                        remainingQuantityText = it
                                        errorMessage = null
                                    },
                                    label = { Text("تعداد قرص‌های باقی‌مانده") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("med_form_remaining_qty_input")
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "داروی نامحدود تا زمانی که متوقف یا حذف نشود، به‌صورت مستمر یادآوری می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 3. Interval
                        Text(
                            text = "فاصله مصرف",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val chips = listOf(
                                1 to "هر روز",
                                2 to "هر ۲ روز",
                                3 to "هر ۳ روز",
                                4 to "هر ۴ روز",
                                5 to "هر ۵ روز",
                                7 to "هر هفته"
                            )
                            chips.forEach { (days, label) ->
                                FilterChip(
                                    selected = !isCustomInterval && selectedInterval == days,
                                    onClick = {
                                        isCustomInterval = false
                                        selectedInterval = days
                                        errorMessage = null
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("med_form_interval_$days")
                                )
                            }
                            FilterChip(
                                selected = isCustomInterval,
                                onClick = {
                                    isCustomInterval = true
                                    errorMessage = null
                                },
                                label = { Text("تعداد روز دلخواه") },
                                modifier = Modifier.testTag("med_form_interval_custom")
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
                                label = { Text("فاصله به روز (مثلاً ۱۰)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("med_form_custom_interval_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 4. Start Jalali Date
                        Text(
                            text = "تاریخ شروع مصرف (شمسی)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val jalaliStart = JalaliCalendar.fromEpochDay(startEpochDay)
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("med_form_start_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${JalaliCalendar.dayOfWeekName(startEpochDay)}، ${jalaliStart.formatLong()}",
                                style = MaterialTheme.typography.bodyLarge
                            )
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
                                    modifier = Modifier.testTag("med_form_active_switch")
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "توجه: ویرایش دارو تاریخچه مصرف‌های ثبت‌شده قبلی را تغییر نمی‌دهد.",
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
                                modifier = Modifier.testTag("med_form_cancel_button")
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
                                    if (effectiveInterval == null || effectiveInterval < 1) {
                                        errorMessage = "لطفاً فاصله مصرف معتبر (حداقل ۱ روز) وارد کنید."
                                        return@Button
                                    }

                                    val parsedTotal = if (isUnlimited) {
                                        0
                                    } else {
                                        totalQuantityText.trim().toEnglishDigits().toIntOrNull()
                                    }
                                    if (!isUnlimited && (parsedTotal == null || parsedTotal <= 0)) {
                                        errorMessage = "لطفاً تعداد کل قرص‌ها را به‌درستی وارد کنید."
                                        return@Button
                                    }

                                    if (existingMedication != null) {
                                        val parsedRemaining = if (isUnlimited) {
                                            0
                                        } else {
                                            remainingQuantityText.trim().toEnglishDigits().toIntOrNull()
                                        }
                                        if (!isUnlimited && (parsedRemaining == null || parsedRemaining < 0 || parsedRemaining > parsedTotal!!)) {
                                            errorMessage = "تعداد باقی‌مانده باید بین ۰ تا تعداد کل باشد."
                                            return@Button
                                        }
                                        onUpdateExisting(
                                            existingMedication.id,
                                            cleanName,
                                            isUnlimited,
                                            parsedTotal!!,
                                            parsedRemaining!!,
                                            effectiveInterval,
                                            startEpochDay,
                                            isActive
                                        )
                                    } else {
                                        if (!isUnlimited && startEpochDay < todayEpochDay) {
                                            val preview = MedicationScheduleCalculator.calculatePastPreview(
                                                totalQuantity = parsedTotal!!,
                                                intervalDays = effectiveInterval,
                                                startEpochDay = startEpochDay,
                                                todayEpochDay = todayEpochDay
                                            )
                                            pendingValidatedData = Triple(cleanName, parsedTotal, effectiveInterval)
                                            pastPreview = preview
                                        } else {
                                            onSaveNew(
                                                cleanName,
                                                isUnlimited,
                                                parsedTotal!!,
                                                effectiveInterval,
                                                startEpochDay,
                                                false
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("med_form_save_button")
                            ) {
                                Text(if (isEditing) "ذخیره تغییرات" else "ادامه و ثبت")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialEpochDay = startEpochDay,
            todayEpochDay = todayEpochDay,
            onDismiss = { showDatePicker = false },
            onConfirm = { pickedEpochDay ->
                startEpochDay = pickedEpochDay
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun SummaryRow(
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
