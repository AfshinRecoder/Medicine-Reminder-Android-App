package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupSnapshot
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toPersianDigits
import com.example.domain.jalali.toPersianString
import com.example.domain.model.UserSettings
import com.example.reminder.NotificationSoundManager
import androidx.compose.material3.TimePickerDefaults
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassDivider
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.RtlDialog
import com.example.ui.theme.glassColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    pendingRestoreSnapshot: BackupSnapshot?,
    onUpdateReminderTime: (hour: Int, minute: Int) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenSmartReminderScreen: () -> Unit,
    onOpenNotificationSoundScreen: () -> Unit,
    onOpenAppearanceScreen: () -> Unit,
    onManageNotificationPermission: () -> Unit,
    onManageExactAlarmPermission: () -> Unit,
    onExportBackupToUri: (Uri) -> Unit,
    onShareBackup: ((Uri) -> Unit) -> Unit,
    onInspectBackupFile: (Uri) -> Unit,
    onConfirmRestoreBackup: () -> Unit,
    onDismissRestorePreview: () -> Unit,
    onOpenResetScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportBackupToUri(uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectBackupFile(uri)
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("settings_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section 1: Daily Reminder Time & Notification Toggle
            item {
                SettingsSectionHeader("یادآوری روزانه")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTimePickerDialog = true }
                            .padding(16.dp)
                            .testTag("settings_reminder_time_row"),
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
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ساعت اولین یادآوری روزانه",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "فقط برای اولین اعلان روز در روزهای دارای دارو",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = formatPersianTime(settings.reminderHour, settings.reminderMinute),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))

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
                                icon = Icons.Rounded.Notifications,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "فعال بودن اعلان‌ها",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ارسال یادآورهای داروها و رویدادهای تقویم",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.notificationsEnabled,
                            onCheckedChange = onToggleNotifications,
                            modifier = Modifier.testTag("settings_notifications_switch")
                        )
                    }

                    GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSmartReminderScreen)
                            .padding(16.dp)
                            .testTag("settings_smart_reminder_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            GlassIconBadge(
                                icon = Icons.Rounded.AutoAwesome,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "یادآور هوشمند",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (settings.smartReminderEnabled) {
                                        "فعال • هر ${settings.smartReminderIntervalHours.coerceIn(1, 8).toPersianString()} ساعت یک‌بار"
                                    } else {
                                        "غیرفعال • یادآوری مجدد در صورت بی‌پاسخ ماندن اعلان"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "تنظیم یادآور هوشمند",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenNotificationSoundScreen)
                            .padding(16.dp)
                            .testTag("settings_notification_sound_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            GlassIconBadge(
                                icon = Icons.Rounded.MusicNote,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "صدای اعلان‌ها",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "صدای فعلی: ${NotificationSoundManager.displayTitleFor(settings)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "تنظیم صدای اعلان‌ها",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 2: Appearance & Font Independent Screen Entry
            item {
                SettingsSectionHeader("ظاهر و شخصی‌سازی")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    onClick = onOpenAppearanceScreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_appearance_row")
                ) {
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
                                icon = Icons.Rounded.Palette,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ظاهر برنامه و فونت",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "تم ${settings.themeMode.persianLabel} • فونت ${settings.appFont.persianLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "تنظیم ظاهر و فونت",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 3: System Permissions
            item {
                SettingsSectionHeader("مدیریت مجوزهای سیستم")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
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
                                    icon = Icons.Rounded.NotificationsActive,
                                    tint = if (hasNotificationPermission) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    containerColor = if (hasNotificationPermission) {
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    },
                                    size = 40.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "مجوز ارسال اعلان",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (hasNotificationPermission) {
                                            "فعال است"
                                        } else {
                                            "غیرفعال است — برای نمایش اعلان‌ها فعال کنید"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onManageNotificationPermission,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("settings_notification_permission_button")
                            ) {
                                Text(if (hasNotificationPermission) "تنظیمات" else "فعال‌سازی")
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(modifier = Modifier.height(14.dp))
                            GlassDivider()
                            Spacer(modifier = Modifier.height(14.dp))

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
                                        tint = if (canScheduleExactAlarms) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        },
                                        containerColor = if (canScheduleExactAlarms) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                        },
                                        size = 40.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "مجوز اعلان دقیق (Exact Alarm)",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (canScheduleExactAlarms) {
                                                "فعال است؛ یادآورها در زمان دقیق تنظیم می‌شوند."
                                            } else {
                                                "غیرفعال است؛ سیستم‌عامل ممکن است اعلان را با تأخیر ارسال کند."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onManageExactAlarmPermission,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("settings_exact_alarm_permission_button")
                                ) {
                                    Text(if (canScheduleExactAlarms) "بررسی" else "اعطای مجوز")
                                }
                            }
                        }
                    }
                }
            }

            // Section 4: Offline Backup & Restore
            item {
                SettingsSectionHeader("پشتیبان‌گیری و بازیابی آفلاین")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "تمام داروها، سوابق مصرف، رویدادهای تقویم و تنظیمات شما به‌صورت یک فایل کاملاً آفلاین ذخیره و بازیابی می‌شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    createBackupLauncher.launch(BackupManager.defaultBackupFileName())
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_backup_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Backup,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ذخیره فایل", maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    onShareBackup { uri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "اشتراک‌گذاری فایل پشتیبان")
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_backup_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اشتراک‌گذاری", maxLines = 1)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_backup_restore_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("بازیابی از فایل پشتیبان")
                        }
                    }
                }
            }

            // Section 5: About & Version
            item {
                SettingsSectionHeader("اطلاعات برنامه")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAboutDialog = true }
                            .padding(16.dp)
                            .testTag("settings_about_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIconBadge(
                                icon = Icons.Rounded.Info,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                size = 38.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "درباره برنامه",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "مشاهده",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIconBadge(
                                icon = Icons.Rounded.Verified,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                size = 38.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "نسخه برنامه",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = BuildConfig.VERSION_NAME.toPersianDigits(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section 6: Full App Reset Entry
            item {
                SettingsSectionHeader("پاک‌سازی و بازنشانی")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    tintColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error,
                    onClick = onOpenResetScreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_reset_screen")
                ) {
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
                                icon = Icons.Rounded.DeleteForever,
                                tint = MaterialTheme.colorScheme.error,
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                size = 42.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "بازنشانی کامل برنامه",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "حذف تمام داروها، تاریخچه، رویدادها و بازگشت به حالت اولیه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "باز کردن صفحه بازنشانی",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Section 7: Support Us
            item {
                SettingsSectionHeader("حمایت از ما")
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    borderColor = MaterialTheme.glassColors.roseHeart,
                    onClick = { openExternalUrl("https://www.coffeete.ir/AfshinRecoder") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_support_us_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    icon = Icons.Rounded.Favorite,
                                    tint = MaterialTheme.glassColors.roseHeart,
                                    containerColor = MaterialTheme.glassColors.roseHeart.copy(alpha = 0.14f),
                                    size = 40.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "همراهی با ادامه توسعه برنامه",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "باز کردن لینک حمایت از ما",
                                tint = MaterialTheme.glassColors.roseHeart
                            )
                        }

                        Text(
                            text = "اگر از این برنامه استفاده می‌کنید و تجربه خوبی از آن دارید، خوشحال می‌شویم با حمایت خودتان به ادامه مسیر و توسعه بهتر برنامه کمک کنید. حمایت شما، هرچند کوچک، انگیزه بزرگی برای ماست تا با انرژی بیشتری امکانات جدید بسازیم و برنامه را بهتر کنیم. ❤️",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 24.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Section 8: Designer Signature Footer
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(
                        shape = RoundedCornerShape(24.dp),
                        elevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_designer_signature")
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "طراحی شده توسط ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { openExternalUrl("https://atom.per24.ir") }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                    .testTag("settings_designer_signature_link"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "تیم برنامه‌نویسی اتم ATOM Group",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = true
        )
        RtlDialog(onDismissRequest = { showTimePickerDialog = false }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "انتخاب ساعت اولین یادآوری",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    TimePicker(
                        state = timePickerState,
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
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTimePickerDialog = false }) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onUpdateReminderTime(timePickerState.hour, timePickerState.minute)
                                showTimePickerDialog = false
                            },
                            modifier = Modifier.testTag("settings_time_picker_confirm")
                        ) {
                            Text("ذخیره")
                        }
                    }
                }
            }
        }
    }

    if (showAboutDialog) {
        RtlDialog(onDismissRequest = { showAboutDialog = false }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "درباره یادآور دارو",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "اپلیکیشن «یادآور دارو» یک ابزار کاملاً آفلاین و خصوصی برای مدیریت زمان مصرف داروها، پیگیری موجودی قرص‌ها، تقویم کامل شمسی، مدیریت رویدادهای سلامت و پشتیبان‌گیری محلی است.\n\nتمام اطلاعات شما به‌صورت محلی روی دستگاه ذخیره می‌شود و هیچ ارتباطی با اینترنت یا سرور خارجی برقرار نمی‌گردد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(onClick = { showAboutDialog = false }) {
                            Text("بستن")
                        }
                    }
                }
            }
        }
    }

    pendingRestoreSnapshot?.let { snapshot ->
        val exportedDateLabel = if (snapshot.exportedAtMillis > 0L) {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = snapshot.exportedAtMillis }
            val epoch = JalaliCalendar.gregorianToJdn(
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH) + 1,
                cal.get(java.util.Calendar.DAY_OF_MONTH)
            ) - 2440588L
            JalaliCalendar.fromEpochDay(epoch).formatLong()
        } else {
            "نامشخص"
        }

        RtlDialog(onDismissRequest = onDismissRestorePreview) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "تأیید بازیابی فایل پشتیبان",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "فایل پشتیبان معتبر است و شامل اطلاعات زیر می‌باشد:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "• داروهای اصلی: ${snapshot.medications.size.toPersianString()} مورد",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (snapshot.hourlyMedications.isNotEmpty() || snapshot.hourlyDoseRecords.isNotEmpty()) {
                                Text(
                                    text = "• داروهای ساعتی: ${snapshot.hourlyMedications.size.toPersianString()} مورد (${snapshot.hourlyDoseRecords.size.toPersianString()} نوبت)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = "• سوابق مصرف داروها: ${snapshot.doseRecords.size.toPersianString()} رکورد",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "• رویدادهای تقویم: ${snapshot.calendarEvents.size.toPersianString()} رویداد",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "• تاریخ خروجی: $exportedDateLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "با تأیید بازیابی، اطلاعات فعلی جایگزین و تمام یادآورها دوباره تنظیم می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismissRestorePreview) {
                            Text("انصراف")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onConfirmRestoreBackup,
                            modifier = Modifier.testTag("settings_confirm_restore_button")
                        ) {
                            Text("بازیابی اطلاعات")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}
