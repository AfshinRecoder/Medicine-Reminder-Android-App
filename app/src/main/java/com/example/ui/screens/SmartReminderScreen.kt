package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.jalali.toPersianString
import com.example.domain.model.UserSettings
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassHeroCard
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassStatusChip
import com.example.ui.components.GlassTopHeader
import com.example.ui.theme.glassColors

@Composable
fun SmartReminderScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onToggleSmartReminder: (Boolean) -> Unit,
    onSelectIntervalHours: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val intervalHours = settings.smartReminderIntervalHours.coerceIn(1, 8)
    val glass = MaterialTheme.glassColors

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopHeader(
            title = "یادآور هوشمند",
            subtitle = "ارسال یادآوری مجدد هنگام نادیده گرفتن اعلان",
            leadingAction = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("smart_reminder_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "بازگشت به تنظیمات"
                    )
                }
            }
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    GlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = glass.heroPillBg,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = glass.onHero,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (settings.smartReminderEnabled) {
                                            "یادآور هوشمند فعال است"
                                        } else {
                                            "یادآور هوشمند خاموش است"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = glass.onHero
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (settings.smartReminderEnabled) {
                                            "در صورت بی‌توجهی به اعلان، هر ${intervalHours.toPersianString()} ساعت تکرار می‌شود"
                                        } else {
                                            "تنها در صورت فعال‌سازی دستی شما فعال می‌گردد"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.onHeroMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            GlassStatusChip(
                                text = if (settings.smartReminderEnabled) "روشن" else "خاموش",
                                backgroundColor = glass.heroPillBg,
                                contentColor = glass.onHero
                            )
                        }
                    }
                }

                if (!settings.notificationsEnabled) {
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
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "اعلان‌های برنامه در تنظیمات اصلی غیرفعال هستند. برای ارسال یادآور هوشمند، ابتدا گزینه «فعال بودن اعلان‌ها» را روشن کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                // Section 1: Enable / Disable Switch (default OFF)
                item {
                    SmartReminderSectionTitle(title = "فعال‌سازی")
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                GlassIconBadge(
                                    icon = Icons.Rounded.Repeat,
                                    tint = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "یادآور هوشمند",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "اگر اعلان دارو نادیده گرفته شود، اعلان جدیدی در فاصله زمانی مشخص ارسال می‌کند",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = settings.smartReminderEnabled,
                                onCheckedChange = onToggleSmartReminder,
                                modifier = Modifier.testTag("smart_reminder_enabled_switch")
                            )
                        }
                    }
                }

                // Section 2: Interval Picker (1..8 hours, default 2, active only when enabled)
                item {
                    SmartReminderSectionTitle(title = "فاصله زمانی یادآوری")
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (settings.smartReminderEnabled) 1f else 0.56f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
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
                                        icon = Icons.Rounded.Schedule,
                                        tint = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                        size = 40.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "فاصله بین اعلان‌های مجدد",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "بازه‌ی مجاز: ۱ تا ۸ ساعت (پیش‌فرض ۲ ساعت)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (settings.smartReminderEnabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    modifier = Modifier.testTag("smart_reminder_interval_value")
                                ) {
                                    Text(
                                        text = "${intervalHours.toPersianString()} ساعت",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (settings.smartReminderEnabled) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            if (!settings.smartReminderEnabled) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "تنظیم فاصله زمانی فقط زمانی فعال و اعمال می‌شود که یادآور هوشمند روشن باشد.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            val rows = listOf(1..4, 5..8)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                rows.forEach { range ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        range.forEach { hour ->
                                            val isSelected = intervalHours == hour
                                            val enabled = settings.smartReminderEnabled
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = when {
                                                    isSelected && enabled -> MaterialTheme.colorScheme.primary
                                                    isSelected -> MaterialTheme.colorScheme.secondaryContainer
                                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                border = BorderStroke(
                                                    width = if (isSelected) 1.5.dp else 1.dp,
                                                    color = when {
                                                        isSelected && enabled -> MaterialTheme.colorScheme.primary
                                                        isSelected -> MaterialTheme.colorScheme.outline
                                                        else -> MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 52.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .clickable(enabled = enabled) {
                                                        onSelectIntervalHours(hour)
                                                    }
                                                    .testTag("smart_reminder_hour_$hour")
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = "${hour.toPersianString()} ساعت",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = when {
                                                            isSelected && enabled -> MaterialTheme.colorScheme.onPrimary
                                                            isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        },
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1
                                                    )
                                                    if (hour == 2) {
                                                        Text(
                                                            text = "پیش‌فرض",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = when {
                                                                isSelected && enabled -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                            },
                                                            maxLines = 1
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

                // Section 3: How Smart Reminder works
                item {
                    SmartReminderSectionTitle(title = "نحوه عملکرد")
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SmartReminderRuleRow(
                                text = "اگر پس از نمایش اعلان مصرف دارو هیچ اقدامی انجام ندهید، پس از ${intervalHours.toPersianString()} ساعت اعلان یادآوری جدیدی ارسال می‌شود و در صورت بی‌توجهی با همین فاصله ادامه می‌یابد."
                            )
                            SmartReminderRuleRow(
                                text = "با زدن «خوردم» از داخل اعلان یا برنامه، زنجیره یادآور هوشمند برای آن نوبت فوراً لغو می‌شود."
                            )
                            SmartReminderRuleRow(
                                text = "با انتخاب «بعداً یادآوری کن»، زنجیره یادآور هوشمند متوقف شده و منطق تعویق عادی برنامه اجرا می‌شود."
                            )
                            SmartReminderRuleRow(
                                text = "این قابلیت حتی در صورت بسته بودن برنامه یا پس از راه‌اندازی مجدد گوشی نیز فعال باقی می‌ماند."
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartReminderSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SmartReminderRuleRow(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
