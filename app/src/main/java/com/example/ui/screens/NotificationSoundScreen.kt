package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.NotificationSoundSource
import com.example.domain.model.UserSettings
import com.example.reminder.NotificationSoundManager
import com.example.reminder.NotificationSoundPreviewPlayer
import com.example.reminder.SoundSelection
import com.example.reminder.SystemNotificationAudioStatus
import com.example.reminder.SystemToneOption
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassDivider
import com.example.ui.components.GlassHeroCard
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassStatusChip
import com.example.ui.components.GlassTopHeader
import com.example.ui.components.RtlDialog
import com.example.ui.theme.glassColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NotificationSoundScreen(
    settings: UserSettings,
    systemAudioStatus: SystemNotificationAudioStatus,
    fallbackNoticeTitle: String?,
    onBack: () -> Unit,
    onRefreshStatus: () -> Unit,
    onSaveSoundSelection: (SoundSelection) -> Unit,
    onSendTestNotification: () -> Unit,
    onDismissFallbackNotice: () -> Unit,
    onEmitMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var draftSelection by remember {
        mutableStateOf(
            SoundSelection(
                source = settings.notificationSoundSource,
                uriString = settings.notificationSoundUri,
                title = settings.notificationSoundTitle
            )
        )
    }

    // Keep draft synced when persisted settings change (e.g. after save or fallback reset)
    LaunchedEffect(
        settings.notificationSoundSource,
        settings.notificationSoundUri,
        settings.notificationSoundTitle
    ) {
        draftSelection = SoundSelection(
            source = settings.notificationSoundSource,
            uriString = settings.notificationSoundUri,
            title = settings.notificationSoundTitle
        )
    }

    var isPreviewPlaying by remember { mutableStateOf(false) }
    var showUnsavedConfirmDialog by remember { mutableStateOf(false) }
    var showFallbackToneListDialog by remember { mutableStateOf(false) }
    var fallbackSystemTones by remember { mutableStateOf<List<SystemToneOption>>(emptyList()) }

    val previewPlayer = remember(context) {
        NotificationSoundPreviewPlayer(
            context = context,
            onPlayingStateChanged = { playing -> isPreviewPlaying = playing },
            onPlaybackError = { message -> onEmitMessage(message) }
        )
    }

    DisposableEffect(Unit) {
        onRefreshStatus()
        onDispose {
            previewPlayer.release()
        }
    }

    val hasUnsavedChanges = remember(draftSelection, settings) {
        draftSelection.source != settings.notificationSoundSource ||
            draftSelection.uriString != settings.notificationSoundUri
    }

    fun handleNavigateBack() {
        previewPlayer.stop()
        if (hasUnsavedChanges) {
            showUnsavedConfirmDialog = true
        } else {
            onBack()
        }
    }

    BackHandler {
        handleNavigateBack()
    }

    val systemRingtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            previewPlayer.stop()
            val resolved = NotificationSoundManager.resolveSystemRingtonePick(context, pickedUri)
            draftSelection = resolved
            onEmitMessage("صدای «${NotificationSoundManager.displayTitleFor(resolved)}» انتخاب شد؛ برای پیش‌نمایش یا ذخیره از دکمه‌های زیر استفاده کنید.")
        }
    }

    val openAudioFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            previewPlayer.stop()
            coroutineScope.launch {
                val inspected = withContext(Dispatchers.IO) {
                    NotificationSoundManager.validateAndInspectPickedAudioFile(context, uri)
                }
                inspected.onSuccess { selection ->
                    draftSelection = selection
                    onEmitMessage("فایل «${selection.title}» آماده پیش‌نمایش و ذخیره است.")
                }.onFailure { err ->
                    onEmitMessage(err.message ?: "فایل انتخاب‌شده قابل استفاده نیست.")
                }
            }
        }
    }

    fun launchSystemSoundPicker() {
        previewPlayer.stop()
        val existingUri = when (draftSelection.source) {
            NotificationSoundSource.DEFAULT -> Settings.System.DEFAULT_NOTIFICATION_URI
            NotificationSoundSource.SYSTEM -> draftSelection.uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            NotificationSoundSource.CUSTOM_FILE -> null
        }
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, Settings.System.DEFAULT_NOTIFICATION_URI)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "انتخاب صدای اعلان سیستمی")
            if (existingUri != null) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
            }
        }
        val canResolve = intent.resolveActivity(context.packageManager) != null
        if (canResolve) {
            runCatching {
                systemRingtonePickerLauncher.launch(intent)
            }.onFailure {
                coroutineScope.launch {
                    fallbackSystemTones = withContext(Dispatchers.IO) {
                        NotificationSoundManager.listSystemNotificationTones(context)
                    }
                    showFallbackToneListDialog = true
                }
            }
        } else {
            coroutineScope.launch {
                fallbackSystemTones = withContext(Dispatchers.IO) {
                    NotificationSoundManager.listSystemNotificationTones(context)
                }
                showFallbackToneListDialog = true
            }
        }
    }

    fun openChannelOrAppNotificationSettings(channelId: String? = null) {
        val intent = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !channelId.isNullOrBlank() -> {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
            else -> {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDeviceSoundSettings() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopHeader(
            title = "صدای اعلان‌ها",
            subtitle = "انتخاب صدای سیستمی یا فایل صوتی شخصی",
            leadingAction = {
                IconButton(
                    onClick = { handleNavigateBack() },
                    modifier = Modifier.testTag("sound_screen_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "بازگشت"
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Fallback Notice Banner (shown if a previously chosen audio file was deleted/moved)
                AnimatedVisibility(visible = !fallbackNoticeTitle.isNullOrBlank()) {
                    GlassCard(
                        tintColor = MaterialTheme.colorScheme.tertiaryContainer,
                        borderColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sound_fallback_notice_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "بازگشت خودکار به صدای پیش‌فرض",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Text(
                                text = "فایل صوتی قبلی (${fallbackNoticeTitle.orEmpty()}) حذف یا جابه‌جا شده و در دسترس نبود. برنامه برای جلوگیری از خطا به‌صورت ایمن به صدای پیش‌فرض گوشی بازگشت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onDismissFallbackNotice) {
                                    Text("متوجه شدم")
                                }
                            }
                        }
                    }
                }

                // System Channel / Device Sound Restriction Banner (Honest status disclosure)
                AnimatedVisibility(visible = systemAudioStatus.hasAnyBlocker) {
                    GlassCard(
                        tintColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sound_system_blocker_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "محدودیت صدای اعلان در تنظیمات سیستم",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }

                            val reasons = buildList {
                                if (!systemAudioStatus.notificationsEnabledInSystem) {
                                    add("اعلان‌های برنامه در تنظیمات اندروید مسدود یا غیرفعال شده‌اند.")
                                }
                                if (systemAudioStatus.anyChannelBlocked) {
                                    add("یکی از کانال‌های اعلان برنامه در تنظیمات سیستم مسدود شده است؛ تا زمان فعال‌سازی، صدا پخش نخواهد شد.")
                                }
                                if (systemAudioStatus.anyChannelUserModified && !systemAudioStatus.anyChannelBlocked) {
                                    add("تنظیمات صدای کانال اعلان در بخش تنظیمات اندروید به‌صورت دستی تغییر داده شده یا بی‌صدا شده است.")
                                }
                                if (systemAudioStatus.isRingerSilentOrVibrate) {
                                    add("گوشی در حالت بی‌صدا (Silent) یا ویبره قرار دارد.")
                                }
                                if (systemAudioStatus.isNotificationVolumeZero) {
                                    add("حجم صدای اعلان‌های گوشی روی صفر تنظیم شده است.")
                                }
                                if (systemAudioStatus.isDoNotDisturbActive) {
                                    add("حالت مزاحم نشوید (Do Not Disturb) فعال است و ممکن است صدای اعلان را قطع کند.")
                                }
                            }
                            reasons.forEach { line ->
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!systemAudioStatus.notificationsEnabledInSystem ||
                                    systemAudioStatus.anyChannelBlocked ||
                                    systemAudioStatus.anyChannelUserModified
                                ) {
                                    val targetChannelId = when {
                                        systemAudioStatus.isMedChannelBlocked || systemAudioStatus.isMedChannelUserModified ->
                                            systemAudioStatus.activeMedChannelId
                                        systemAudioStatus.isEventChannelBlocked || systemAudioStatus.isEventChannelUserModified ->
                                            systemAudioStatus.activeEventChannelId
                                        else -> null
                                    }
                                    OutlinedButton(
                                        onClick = { openChannelOrAppNotificationSettings(targetChannelId) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("تنظیمات کانال اندروید", maxLines = 1)
                                    }
                                }
                                if (systemAudioStatus.isRingerSilentOrVibrate ||
                                    systemAudioStatus.isNotificationVolumeZero ||
                                    systemAudioStatus.isDoNotDisturbActive
                                ) {
                                    OutlinedButton(
                                        onClick = { openDeviceSoundSettings() },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("صدای گوشی", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 1: Currently Active Saved Sound (Hero)
                GlassHeroCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassIconBadge(
                                    icon = Icons.Rounded.NotificationsActive,
                                    tint = MaterialTheme.glassColors.onHero,
                                    containerColor = MaterialTheme.glassColors.heroPillBg,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "صدای فعلی اعلان‌ها",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.glassColors.onHeroMuted
                                    )
                                    Text(
                                        text = NotificationSoundManager.displayTitleFor(settings),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.glassColors.onHero,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("sound_current_saved_title")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassStatusChip(
                                text = settings.notificationSoundSource.persianLabel,
                                backgroundColor = MaterialTheme.glassColors.heroPillBg,
                                contentColor = MaterialTheme.glassColors.onHero
                            )

                            OutlinedButton(
                                onClick = onSendTestNotification,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.glassColors.heroPillBg,
                                    contentColor = MaterialTheme.glassColors.onHero
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("sound_send_test_notification_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ارسال اعلان آزمایشی", maxLines = 1)
                            }
                        }

                        if (settings.notificationSoundSource == NotificationSoundSource.CUSTOM_FILE &&
                            settings.notificationSoundTitle.isNotBlank()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.glassColors.heroPillBg)
                                    .border(1.dp, MaterialTheme.glassColors.heroPillBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AudioFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.glassColors.onHero,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "فایل شخصی فعال: ${settings.notificationSoundTitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.glassColors.onHero,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("sound_active_custom_filename")
                                    )
                                }
                            }
                        }
                    }
                }

                // Card 2: Choose Sound Source
                Text(
                    text = "انتخاب منبع صدای اعلان",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Option A: System Notification Tones
                        SoundSourceActionRow(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "انتخاب صدای سیستمی گوشی",
                            subtitle = "باز کردن فهرست صداهای اعلان استاندارد اندروید با پیش‌فرض گوشی",
                            isActive = draftSelection.source == NotificationSoundSource.SYSTEM,
                            onClick = { launchSystemSoundPicker() },
                            testTag = "sound_pick_system_button"
                        )

                        GlassDivider()

                        // Option B: Pick Audio File via SAF
                        SoundSourceActionRow(
                            icon = Icons.Rounded.AudioFile,
                            title = "انتخاب فایل صوتی",
                            subtitle = "انتخاب فایل دلخواه (MP3، WAV، OGG و...) از فایل‌منیجر بدون نیاز به دسترسی اضافه",
                            isActive = draftSelection.source == NotificationSoundSource.CUSTOM_FILE,
                            onClick = {
                                previewPlayer.stop()
                                openAudioFileLauncher.launch(
                                    arrayOf(
                                        "audio/mpeg",
                                        "audio/wav",
                                        "audio/x-wav",
                                        "audio/wave",
                                        "audio/ogg",
                                        "application/ogg",
                                        "audio/mp4",
                                        "audio/aac",
                                        "audio/flac",
                                        "audio/*"
                                    )
                                )
                            },
                            testTag = "sound_pick_file_button"
                        )

                        GlassDivider()

                        // Option C: Revert to Default System Sound
                        SoundSourceActionRow(
                            icon = Icons.Rounded.RestartAlt,
                            title = "بازگشت به صدای پیش‌فرض گوشی",
                            subtitle = "استفاده از صدای پیش‌فرض اعلان تنظیم‌شده روی دستگاه",
                            isActive = draftSelection.source == NotificationSoundSource.DEFAULT,
                            onClick = {
                                previewPlayer.stop()
                                draftSelection = SoundSelection(
                                    source = NotificationSoundSource.DEFAULT,
                                    uriString = null,
                                    title = "صدای پیش‌فرض گوشی"
                                )
                            },
                            testTag = "sound_select_default_button"
                        )
                    }
                }

                // Card 3: Preview & Confirm Selection
                Text(
                    text = "پیش‌نمایش و ثبت نهایی",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                GlassCard(
                    borderColor = if (hasUnsavedChanges) MaterialTheme.colorScheme.primary else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    icon = Icons.Rounded.MusicNote,
                                    tint = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = NotificationSoundManager.displayTitleFor(draftSelection),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("sound_draft_title")
                                    )
                                    Text(
                                        text = if (draftSelection.source == NotificationSoundSource.CUSTOM_FILE) {
                                            "فایل شخصی انتخاب‌شده: ${draftSelection.title}"
                                        } else {
                                            draftSelection.source.persianLabel
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            GlassStatusChip(
                                text = if (hasUnsavedChanges) "آماده ذخیره" else "فعال",
                                backgroundColor = if (hasUnsavedChanges) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (hasUnsavedChanges) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { previewPlayer.play(draftSelection) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sound_play_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPreviewPlaying) "پخش مجدد" else "پخش پیش‌نمایش",
                                    maxLines = 1
                                )
                            }

                            OutlinedButton(
                                onClick = { previewPlayer.stop() },
                                enabled = isPreviewPlaying,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sound_stop_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("توقف پیش‌نمایش", maxLines = 1)
                            }
                        }

                        Button(
                            onClick = {
                                previewPlayer.stop()
                                onSaveSoundSelection(draftSelection)
                            },
                            enabled = hasUnsavedChanges,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sound_save_selection_button")
                        ) {
                            Icon(
                                imageVector = if (hasUnsavedChanges) Icons.Rounded.Save else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasUnsavedChanges) {
                                    "ذخیره و اعمال صدای انتخاب‌شده"
                                } else {
                                    "این صدا هم‌اکنون فعال است"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "تغییر صدا تمام یادآورهای آینده (داروهای اصلی، نوبت‌های باقی‌مانده، یادآوری مجدد و رویدادهای تقویم) را بدون اختلال در زمان‌بندی به‌روز می‌کند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showUnsavedConfirmDialog) {
        RtlDialog(onDismissRequest = { showUnsavedConfirmDialog = false }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "ذخیره انتخاب جدید؟",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "شما صدای «${NotificationSoundManager.displayTitleFor(draftSelection)}» را انتخاب کرده‌اید اما هنوز ذخیره نکرده‌اید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showUnsavedConfirmDialog = false
                                onBack()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("صرف‌نظر", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                showUnsavedConfirmDialog = false
                                onSaveSoundSelection(draftSelection)
                                onBack()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ذخیره و خروج", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showFallbackToneListDialog) {
        RtlDialog(onDismissRequest = {
            previewPlayer.stop()
            showFallbackToneListDialog = false
        }) {
            GlassDialogSurface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "انتخاب صدای سیستمی",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "برای شنیدن پیش‌نمایش و انتخاب روی هر صدا ضربه بزنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = fallbackSystemTones,
                            key = { it.uriString ?: "default_tone" }
                        ) { option ->
                            val isSelected = if (option.uriString == null) {
                                draftSelection.source == NotificationSoundSource.DEFAULT
                            } else {
                                draftSelection.source == NotificationSoundSource.SYSTEM &&
                                    draftSelection.uriString == option.uriString
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .clickable {
                                        val selection = if (option.uriString == null) {
                                            SoundSelection(
                                                source = NotificationSoundSource.DEFAULT,
                                                uriString = null,
                                                title = "صدای پیش‌فرض گوشی"
                                            )
                                        } else {
                                            SoundSelection(
                                                source = NotificationSoundSource.SYSTEM,
                                                uriString = option.uriString,
                                                title = option.title
                                            )
                                        }
                                        draftSelection = selection
                                        previewPlayer.play(selection)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = MaterialTheme.colorScheme.primary,
                                        unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(onClick = {
                            previewPlayer.stop()
                            showFallbackToneListDialog = false
                        }) {
                            Text("تأیید")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundSourceActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
            )
            .border(
                width = if (isActive) 1.4.dp else 1.dp,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                },
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            GlassIconBadge(
                icon = icon,
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        RadioButton(
            selected = isActive,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}
