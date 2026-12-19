package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.JalaliDate
import com.example.domain.jalali.toPersianString
import com.example.ui.theme.calendarTypography
import androidx.compose.ui.unit.sp

@Composable
fun JalaliDatePickerDialog(
    initialEpochDay: Long,
    todayEpochDay: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val initialDate = remember(initialEpochDay) { JalaliCalendar.fromEpochDay(initialEpochDay) }
    var displayYear by remember { mutableIntStateOf(initialDate.year) }
    var displayMonth by remember { mutableIntStateOf(initialDate.month) }
    var selectedEpochDay by remember { mutableLongStateOf(initialEpochDay) }

    val selectedJalali = remember(selectedEpochDay) { JalaliCalendar.fromEpochDay(selectedEpochDay) }
    val daysInMonth = remember(displayYear, displayMonth) {
        JalaliCalendar.daysInMonth(displayYear, displayMonth)
    }
    val firstDayEpoch = remember(displayYear, displayMonth) {
        JalaliCalendar.toEpochDay(JalaliDate(displayYear, displayMonth, 1))
    }
    val startOffset = remember(firstDayEpoch) {
        JalaliCalendar.dayOfWeekIndex(firstDayEpoch)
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "انتخاب تاریخ شمسی",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${JalaliCalendar.dayOfWeekName(selectedEpochDay)}، ${selectedJalali.formatLong()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val (ny, nm) = JalaliCalendar.addMonths(displayYear, displayMonth, -1)
                            displayYear = ny
                            displayMonth = nm
                        },
                        modifier = Modifier.testTag("date_picker_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "ماه قبل"
                        )
                    }

                    Text(
                        text = "${JalaliCalendar.monthNames[displayMonth - 1]} ${displayYear.toPersianString()}",
                        style = MaterialTheme.calendarTypography.monthTitle
                    )

                    IconButton(
                        onClick = {
                            val (ny, nm) = JalaliCalendar.addMonths(displayYear, displayMonth, 1)
                            displayYear = ny
                            displayMonth = nm
                        },
                        modifier = Modifier.testTag("date_picker_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "ماه بعد"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    JalaliCalendar.weekDayShortNames.forEach { shortName ->
                        Text(
                            text = shortName,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.calendarTypography.weekdayHeader,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val totalCells = startOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNum = cellIndex - startOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellEpoch = firstDayEpoch + (dayNum - 1)
                                    val isSelected = cellEpoch == selectedEpochDay
                                    val isToday = cellEpoch == todayEpochDay
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { selectedEpochDay = cellEpoch }
                                            .testTag("date_picker_day_$dayNum"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayNum.toPersianString(),
                                            style = if (isSelected || isToday) {
                                                MaterialTheme.calendarTypography.dayNumberSelected.copy(fontSize = 15.5.sp)
                                            } else {
                                                MaterialTheme.calendarTypography.dayNumber.copy(fontSize = 15.sp)
                                            },
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            val todayJ = JalaliCalendar.fromEpochDay(todayEpochDay)
                            displayYear = todayJ.year
                            displayMonth = todayJ.month
                            selectedEpochDay = todayEpochDay
                        },
                        modifier = Modifier.testTag("date_picker_today_button")
                    ) {
                        Text("امروز")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("date_picker_cancel_button")
                        ) {
                            Text("انصراف")
                        }
                        Button(
                            onClick = { onConfirm(selectedEpochDay) },
                            modifier = Modifier.testTag("date_picker_confirm_button")
                        ) {
                            Text("تأیید")
                        }
                    }
                }
            }
        }
    }
}
