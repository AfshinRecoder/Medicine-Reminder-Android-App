package com.example.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.domain.model.HourlyMedication
import com.example.domain.model.Medication
import com.example.domain.model.MedicationScheduleCalculator
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassStatusChip
import com.example.ui.components.HourlyMedicationFormDialog
import com.example.ui.components.MedicationFormDialog
import com.example.ui.components.MedicationTypeSelectionDialog
import com.example.ui.components.RtlDialog

@Composable
fun MedicationsScreen(
    medications: List<Medication>,
    hourlyMedications: List<HourlyMedication>,
    todayEpochDay: Long,
    onAddMedication: (
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        confirmPastDoses: Boolean
    ) -> Unit,
    onUpdateMedication: (
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        isActive: Boolean
    ) -> Unit,
    onToggleActive: (Long) -> Unit,
    onDeleteMedication: (Long) -> Unit,
    onAddHourlyMedication: (
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        confirmPastDoses: Boolean
    ) -> Unit,
    onUpdateHourlyMedication: (
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        isActive: Boolean
    ) -> Unit,
    onToggleHourlyActive: (Long) -> Unit,
    onDeleteHourlyMedication: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTypeSelectionDialog by remember { mutableStateOf(false) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingMedication by remember { mutableStateOf<Medication?>(null) }
    var medicationToDelete by remember { mutableStateOf<Medication?>(null) }

    var showHourlyFormDialog by remember { mutableStateOf(false) }
    var editingHourlyMedication by remember { mutableStateOf<HourlyMedication?>(null) }
    var hourlyMedicationToDelete by remember { mutableStateOf<HourlyMedication?>(null) }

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
            item {
                Button(
                    onClick = {
                        editingMedication = null
                        editingHourlyMedication = null
                        showTypeSelectionDialog = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("add_new_medication_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "افزودن داروی جدید",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (medications.isEmpty() && hourlyMedications.isEmpty()) {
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
                                contentDescription = "لیست داروهای خالی",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(18.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "هنوز دارویی ثبت نشده است",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "با زدن دکمه «افزودن داروی جدید»، برنامه مصرف روزانه یا ساعتی داروهای خود را تنظیم کنید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                if (hourlyMedications.isNotEmpty()) {
                    item {
                        Text(
                            text = "داروهای ساعتی و منظم (${hourlyMedications.size.toPersianString()})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(hourlyMedications, key = { "hourly_${it.id}" }) { hourlyMed ->
                        Box(modifier = Modifier.animateItem(fadeInSpec = tween(200), fadeOutSpec = tween(160))) {
                            HourlyMedicationManagementCard(
                                medication = hourlyMed,
                                onEdit = {
                                    editingHourlyMedication = hourlyMed
                                    showHourlyFormDialog = true
                                },
                                onToggleActive = { onToggleHourlyActive(hourlyMed.id) },
                                onDeleteRequest = { hourlyMedicationToDelete = hourlyMed }
                            )
                        }
                    }
                }

                if (medications.isNotEmpty()) {
                    item {
                        Text(
                            text = "داروهای روزانه و دوره‌ای (${medications.size.toPersianString()})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    items(medications, key = { "daily_${it.id}" }) { medication ->
                        Box(modifier = Modifier.animateItem(fadeInSpec = tween(200), fadeOutSpec = tween(160))) {
                            MedicationManagementCard(
                                medication = medication,
                                onEdit = {
                                    editingMedication = medication
                                    showFormDialog = true
                                },
                                onToggleActive = { onToggleActive(medication.id) },
                                onDeleteRequest = { medicationToDelete = medication }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTypeSelectionDialog) {
        MedicationTypeSelectionDialog(
            onDismiss = { showTypeSelectionDialog = false },
            onSelectDaily = {
                showTypeSelectionDialog = false
                editingMedication = null
                showFormDialog = true
            },
            onSelectHourly = {
                showTypeSelectionDialog = false
                editingHourlyMedication = null
                showHourlyFormDialog = true
            }
        )
    }

    if (showFormDialog) {
        MedicationFormDialog(
            existingMedication = editingMedication,
            todayEpochDay = todayEpochDay,
            onDismiss = {
                showFormDialog = false
                editingMedication = null
            },
            onSaveNew = { name, isUnlimited, totalQty, intervalDays, startEpoch, confirmPast ->
                showFormDialog = false
                editingMedication = null
                onAddMedication(name, isUnlimited, totalQty, intervalDays, startEpoch, confirmPast)
            },
            onUpdateExisting = { id, name, isUnlimited, totalQty, remainingQty, intervalDays, startEpoch, isActive ->
                showFormDialog = false
                editingMedication = null
                onUpdateMedication(id, name, isUnlimited, totalQty, remainingQty, intervalDays, startEpoch, isActive)
            }
        )
    }

    if (showHourlyFormDialog) {
        HourlyMedicationFormDialog(
            existingMedication = editingHourlyMedication,
            onDismiss = {
                showHourlyFormDialog = false
                editingHourlyMedication = null
            },
            onSaveNew = { name, isUnlimited, totalQty, intervalHours, startAtMillis, confirmPast ->
                showHourlyFormDialog = false
                editingHourlyMedication = null
                onAddHourlyMedication(name, isUnlimited, totalQty, intervalHours, startAtMillis, confirmPast)
            },
            onUpdateExisting = { id, name, isUnlimited, totalQty, remainingQty, intervalHours, startAtMillis, isActive ->
                showHourlyFormDialog = false
                editingHourlyMedication = null
                onUpdateHourlyMedication(id, name, isUnlimited, totalQty, remainingQty, intervalHours, startAtMillis, isActive)
            }
        )
    }

    medicationToDelete?.let { med ->
        RtlDialog(onDismissRequest = { medicationToDelete = null }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "تأیید حذف دارو",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "آیا از حذف داروی «${med.name}» اطمینان دارید؟ دارو به‌طور کامل از برنامه امروز، تقویم آینده و اعلان‌ها حذف می‌شود؛ اما سوابق مصرف واقعی گذشته در تاریخچه باقی می‌مانند.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { medicationToDelete = null },
                            modifier = Modifier.testTag("cancel_delete_medication_button")
                        ) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onDeleteMedication(med.id)
                                medicationToDelete = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.testTag("confirm_delete_medication_button")
                        ) {
                            Text("حذف")
                        }
                    }
                }
            }
        }
    }

    hourlyMedicationToDelete?.let { hourlyMed ->
        RtlDialog(onDismissRequest = { hourlyMedicationToDelete = null }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "تأیید حذف داروی ساعتی",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "آیا از حذف داروی ساعتی «${hourlyMed.name}» اطمینان دارید؟ تمام آلارم‌های آینده آن لغو می‌شوند؛ اما سوابق مصرف‌شده گذشته در تاریخچه باقی می‌مانند.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { hourlyMedicationToDelete = null },
                            modifier = Modifier.testTag("hourly_cancel_delete_button")
                        ) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onDeleteHourlyMedication(hourlyMed.id)
                                hourlyMedicationToDelete = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.testTag("hourly_confirm_delete_button")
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
private fun MedicationManagementCard(
    medication: Medication,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val startJalali = remember(medication.startEpochDay) {
        JalaliCalendar.fromEpochDay(medication.startEpochDay)
    }
    val intervalText = remember(medication.intervalDays) {
        MedicationScheduleCalculator.intervalLabel(medication.intervalDays)
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("medication_card_${medication.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        icon = Icons.Rounded.Medication,
                        tint = if (medication.isActive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = if (medication.isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = medication.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$intervalText • شروع: ${startJalali.formatNumeric()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                GlassStatusChip(
                    text = if (medication.isActive) "فعال" else "متوقف",
                    backgroundColor = if (medication.isActive) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                    },
                    contentColor = if (medication.isActive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (medication.isUnlimited) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مصرف مستمر (نامحدود)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                val ratio = if (medication.totalQuantity > 0) {
                    medication.remainingQuantity.toFloat() / medication.totalQuantity.toFloat()
                } else 0f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "کل: ${medication.totalQuantity.toPersianString()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "مصرف‌شده: ${medication.consumedCount.toPersianString()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "باقی‌مانده: ${medication.remainingQuantity.toPersianString()}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("edit_med_button_${medication.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ویرایش")
                }

                val canResume = medication.isUnlimited || medication.remainingQuantity > 0
                OutlinedButton(
                    onClick = onToggleActive,
                    enabled = medication.isActive || canResume,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("toggle_med_button_${medication.id}")
                ) {
                    Icon(
                        imageVector = if (medication.isActive) Icons.Rounded.PauseCircleOutline
                        else Icons.Rounded.PlayCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (medication.isActive) "توقف" else "فعال‌سازی")
                }

                OutlinedButton(
                    onClick = onDeleteRequest,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("delete_med_button_${medication.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف دارو"
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyMedicationManagementCard(
    medication: HourlyMedication,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val startEpoch = remember(medication.startAtMillis) {
        JalaliCalendar.epochDayFromMillis(medication.startAtMillis)
    }
    val startJalali = remember(startEpoch) { JalaliCalendar.fromEpochDay(startEpoch) }
    val (startHour, startMinute) = remember(medication.startAtMillis) {
        JalaliCalendar.hourMinuteFromMillis(medication.startAtMillis)
    }
    val intervalText = remember(medication.intervalHours) {
        MedicationScheduleCalculator.hourlyIntervalLabel(medication.intervalHours)
    }

    GlassCard(
        borderColor = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hourly_medication_card_${medication.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        tint = if (medication.isActive) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        containerColor = if (medication.isActive) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = medication.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$intervalText • شروع: ${startJalali.formatNumeric()} ساعت ${formatPersianTime(startHour, startMinute)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                GlassStatusChip(
                    text = if (medication.isActive) "فعال • آلارم" else "متوقف",
                    backgroundColor = if (medication.isActive) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                    },
                    contentColor = if (medication.isActive) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (medication.isUnlimited) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.52f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مصرف ساعتی مستمر (نامحدود)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            } else {
                val ratio = if (medication.totalQuantity > 0) {
                    medication.remainingQuantity.toFloat() / medication.totalQuantity.toFloat()
                } else 0f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "کل: ${medication.totalQuantity.toPersianString()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "مصرف‌شده: ${medication.consumedCount.toPersianString()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "باقی‌مانده: ${medication.remainingQuantity.toPersianString()}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hourly_edit_med_button_${medication.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ویرایش")
                }

                val canResume = medication.isUnlimited || medication.remainingQuantity > 0
                OutlinedButton(
                    onClick = onToggleActive,
                    enabled = medication.isActive || canResume,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hourly_toggle_med_button_${medication.id}")
                ) {
                    Icon(
                        imageVector = if (medication.isActive) Icons.Rounded.PauseCircleOutline
                        else Icons.Rounded.PlayCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (medication.isActive) "توقف" else "فعال‌سازی")
                }

                OutlinedButton(
                    onClick = onDeleteRequest,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hourly_delete_med_button_${medication.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف داروی ساعتی"
                    )
                }
            }
        }
    }
}
