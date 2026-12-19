package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.jalali.formatPersianTime
import com.example.domain.model.EventReminderOption
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.ThemeMode
import com.example.ui.theme.glassColors
import java.util.Calendar

data class EventVisualStyle(
    val color: Color,
    val containerColor: Color,
    val icon: ImageVector
)

@Composable
fun HealthEventType.visualStyle(
    @Suppress("UNUSED_PARAMETER") themeMode: ThemeMode = ThemeMode.LIGHT
): EventVisualStyle {
    val glass = MaterialTheme.glassColors
    return when (this) {
        HealthEventType.MEDICATION -> EventVisualStyle(
            color = glass.eventMedColor,
            containerColor = glass.eventMedContainer,
            icon = Icons.Rounded.Medication
        )
        HealthEventType.DOCTOR_VISIT -> EventVisualStyle(
            color = glass.eventDoctorColor,
            containerColor = glass.eventDoctorContainer,
            icon = Icons.Rounded.MedicalServices
        )
        HealthEventType.LAB_TEST -> EventVisualStyle(
            color = glass.eventLabColor,
            containerColor = glass.eventLabContainer,
            icon = Icons.Rounded.Science
        )
        HealthEventType.INJECTION_VACCINE -> EventVisualStyle(
            color = glass.eventVaccineColor,
            containerColor = glass.eventVaccineContainer,
            icon = Icons.Rounded.Vaccines
        )
        HealthEventType.PHARMACY_PURCHASE -> EventVisualStyle(
            color = glass.eventPharmacyColor,
            containerColor = glass.eventPharmacyContainer,
            icon = Icons.Rounded.LocalPharmacy
        )
        HealthEventType.LASER_APPOINTMENT -> EventVisualStyle(
            color = glass.eventLaserColor,
            containerColor = glass.eventLaserContainer,
            icon = Icons.Rounded.AutoFixHigh
        )
        HealthEventType.FACIAL_APPOINTMENT -> EventVisualStyle(
            color = glass.eventFacialColor,
            containerColor = glass.eventFacialContainer,
            icon = Icons.Rounded.FaceRetouchingNatural
        )
        HealthEventType.OTHER -> EventVisualStyle(
            color = glass.eventOtherColor,
            containerColor = glass.eventOtherContainer,
            icon = Icons.AutoMirrored.Rounded.EventNote
        )
    }
}

fun formatEventReminderLabel(event: HealthEvent): String {
    if (event.reminderOption == EventReminderOption.CUSTOM_TIME) {
        return "ساعت ${formatPersianTime(event.customReminderHour, event.customReminderMinute)}"
    }
    val cal = Calendar.getInstance().apply { timeInMillis = event.reminderTriggerMillis }
    val exactTime = formatPersianTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    return "${event.reminderOption.persianLabel} (ساعت $exactTime)"
}
