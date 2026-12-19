package com.example.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.repository.MedicationRepository
import com.example.domain.model.NotificationSoundSource
import com.example.domain.model.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

data class SoundSelection(
    val source: NotificationSoundSource,
    val uriString: String? = null,
    val title: String = ""
)

data class SystemToneOption(
    val title: String,
    val uriString: String?
)

data class SystemNotificationAudioStatus(
    val notificationsEnabledInSystem: Boolean = true,
    val isMedChannelBlocked: Boolean = false,
    val isEventChannelBlocked: Boolean = false,
    val isMedChannelUserModified: Boolean = false,
    val isEventChannelUserModified: Boolean = false,
    val isRingerSilentOrVibrate: Boolean = false,
    val isNotificationVolumeZero: Boolean = false,
    val isDoNotDisturbActive: Boolean = false,
    val activeMedChannelId: String = NotificationSoundManager.BASE_MED_CHANNEL_ID,
    val activeEventChannelId: String = NotificationSoundManager.BASE_EVENT_CHANNEL_ID
) {
    val anyChannelBlocked: Boolean
        get() = isMedChannelBlocked || isEventChannelBlocked

    val anyChannelUserModified: Boolean
        get() = isMedChannelUserModified || isEventChannelUserModified

    val hasAnyBlocker: Boolean
        get() = !notificationsEnabledInSystem ||
            anyChannelBlocked ||
            anyChannelUserModified ||
            isRingerSilentOrVibrate ||
            isNotificationVolumeZero ||
            isDoNotDisturbActive
}

data class SoundVerificationResult(
    val settings: UserSettings,
    val revertedFromTitle: String? = null
)

data class ApplySoundResult(
    val settings: UserSettings,
    val channelBlockedInSystem: Boolean = false
)

object NotificationSoundManager {

    const val BASE_MED_CHANNEL_ID = "med_reminder_channel"
    const val BASE_EVENT_CHANNEL_ID = "health_event_reminder_channel"
    const val BASE_HOURLY_ALARM_CHANNEL_ID = "hourly_med_alarm_channel"
    private const val SOUND_CACHE_DIR = "notification_sounds"
    private const val MAX_AUDIO_BYTES = 25 * 1024 * 1024L
    private const val SOUND_PREFS_NAME = "notification_sound_prefs"
    private const val KEY_FALLBACK_NOTICE_TITLE = "fallback_notice_title"

    private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
        "mp3", "wav", "ogg", "m4a", "aac", "flac", "opus", "amr", "3gp", "mid", "midi", "webm"
    )

    fun recordFallbackNotice(context: Context, previousTitle: String) {
        runCatching {
            context.getSharedPreferences(SOUND_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FALLBACK_NOTICE_TITLE, previousTitle)
                .apply()
        }
    }

    fun peekFallbackNotice(context: Context): String? {
        return runCatching {
            context.getSharedPreferences(SOUND_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_FALLBACK_NOTICE_TITLE, null)
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun consumeFallbackNotice(context: Context): String? {
        val value = peekFallbackNotice(context)
        if (value != null) {
            runCatching {
                context.getSharedPreferences(SOUND_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_FALLBACK_NOTICE_TITLE)
                    .apply()
            }
        }
        return value
    }

    fun medChannelId(version: Int): String {
        val safe = version.coerceAtLeast(1)
        return if (safe == 1) BASE_MED_CHANNEL_ID else "${BASE_MED_CHANNEL_ID}_v$safe"
    }

    fun eventChannelId(version: Int): String {
        val safe = version.coerceAtLeast(1)
        return if (safe == 1) BASE_EVENT_CHANNEL_ID else "${BASE_EVENT_CHANNEL_ID}_v$safe"
    }

    fun isAppManagedChannelId(channelId: String): Boolean {
        return channelId == BASE_MED_CHANNEL_ID ||
            channelId.startsWith("${BASE_MED_CHANNEL_ID}_v") ||
            channelId == BASE_EVENT_CHANNEL_ID ||
            channelId.startsWith("${BASE_EVENT_CHANNEL_ID}_v")
    }

    fun displayTitleFor(settings: UserSettings): String {
        return when (settings.notificationSoundSource) {
            NotificationSoundSource.DEFAULT -> "صدای پیش‌فرض گوشی"
            NotificationSoundSource.SYSTEM -> settings.notificationSoundTitle.ifBlank { "صدای سیستمی" }
            NotificationSoundSource.CUSTOM_FILE -> settings.notificationSoundTitle.ifBlank { "فایل صوتی شخصی" }
        }
    }

    fun displayTitleFor(selection: SoundSelection): String {
        return when (selection.source) {
            NotificationSoundSource.DEFAULT -> "صدای پیش‌فرض گوشی"
            NotificationSoundSource.SYSTEM -> selection.title.ifBlank { "صدای سیستمی" }
            NotificationSoundSource.CUSTOM_FILE -> selection.title.ifBlank { "فایل صوتی شخصی" }
        }
    }

    fun resolveSystemRingtonePick(context: Context, pickedUri: Uri?): SoundSelection {
        if (pickedUri == null || pickedUri == Settings.System.DEFAULT_NOTIFICATION_URI) {
            return SoundSelection(
                source = NotificationSoundSource.DEFAULT,
                uriString = null,
                title = "صدای پیش‌فرض گوشی"
            )
        }
        val title = runCatching {
            RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)?.trim()
        }.getOrNull().orEmpty().ifBlank { "صدای سیستمی" }

        return SoundSelection(
            source = NotificationSoundSource.SYSTEM,
            uriString = pickedUri.toString(),
            title = title
        )
    }

    fun validateAndInspectPickedAudioFile(context: Context, uri: Uri): Result<SoundSelection> {
        return runCatching {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Virtual providers may not support persistable permission; local cached copy still handles playback
            } catch (_: IllegalArgumentException) {
                // URI may not carry persistable flag
            }

            var displayName = ""
            var reportedSize = -1L
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx).orEmpty().trim()
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }

            if (displayName.isBlank()) {
                displayName = uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty()
                    .ifBlank { "فایل صوتی انتخابی" }
            }

            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
            val extension = displayName.substringAfterLast('.', "").lowercase()
            val isSupportedFormat = mimeType.startsWith("audio/") ||
                mimeType == "application/ogg" ||
                extension in SUPPORTED_AUDIO_EXTENSIONS

            require(isSupportedFormat) {
                "فرمت فایل انتخاب‌شده پشتیبانی نمی‌شود. لطفاً فایل صوتی (مانند MP3، WAV یا OGG) انتخاب کنید."
            }

            if (reportedSize == 0L) {
                error("فایل صوتی انتخاب‌شده خالی است.")
            }
            if (reportedSize > MAX_AUDIO_BYTES) {
                error("حجم فایل صوتی نباید بیشتر از ۲۵ مگابایت باشد.")
            }

            val readable = verifyReadableNonEmptyStream(context, uri)
            require(readable) {
                "امکان خواندن فایل صوتی انتخاب‌شده وجود ندارد."
            }

            SoundSelection(
                source = NotificationSoundSource.CUSTOM_FILE,
                uriString = uri.toString(),
                title = displayName
            )
        }
    }

    private fun verifyReadableNonEmptyStream(context: Context, uri: Uri): Boolean {
        val afdCheck = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length != 0L
            } ?: false
        }.getOrDefault(false)
        if (afdCheck) return true

        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(1024)
                stream.read(buffer) > 0
            } ?: false
        }.getOrDefault(false)
    }

    fun isSoundUriAccessible(
        context: Context,
        source: NotificationSoundSource,
        uriString: String?
    ): Boolean {
        if (source == NotificationSoundSource.DEFAULT) return true
        if (uriString.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false

        return when (source) {
            NotificationSoundSource.DEFAULT -> true
            NotificationSoundSource.SYSTEM -> {
                if (uri == Settings.System.DEFAULT_NOTIFICATION_URI) return true
                val fdOk = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
                if (fdOk) return true
                runCatching {
                    RingtoneManager.getRingtone(context, uri)?.getTitle(context)?.isNotBlank() == true
                }.getOrDefault(false)
            }
            NotificationSoundSource.CUSTOM_FILE -> verifyReadableNonEmptyStream(context, uri)
        }
    }

    fun listSystemNotificationTones(context: Context): List<SystemToneOption> {
        val list = mutableListOf(
            SystemToneOption(title = "صدای پیش‌فرض گوشی", uriString = null)
        )
        runCatching {
            val manager = RingtoneManager(context).apply {
                setType(RingtoneManager.TYPE_NOTIFICATION)
            }
            manager.cursor?.use { cursor ->
                while (cursor.moveToNext()) {
                    val pos = cursor.position
                    val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)?.trim().orEmpty()
                    val uri = runCatching { manager.getRingtoneUri(pos) }.getOrNull()
                    if (title.isNotEmpty() && uri != null) {
                        list.add(SystemToneOption(title = title, uriString = uri.toString()))
                    }
                }
            }
        }
        return list.distinctBy { it.uriString }
    }

    suspend fun verifyAndHealConfiguredSound(
        context: Context,
        repository: MedicationRepository
    ): SoundVerificationResult {
        val current = repository.getSettings()
        if (current.notificationSoundSource == NotificationSoundSource.DEFAULT) {
            ensureChannelsForSettings(context, current)
            return SoundVerificationResult(settings = current)
        }

        val accessible = isSoundUriAccessible(
            context = context,
            source = current.notificationSoundSource,
            uriString = current.notificationSoundUri
        )

        if (!accessible) {
            val previousTitle = displayTitleFor(current)
            clearCachedCustomSounds(context)
            val applyResult = applySoundSelection(
                context = context,
                repository = repository,
                selection = SoundSelection(
                    source = NotificationSoundSource.DEFAULT,
                    uriString = null,
                    title = ""
                )
            )
            return SoundVerificationResult(
                settings = applyResult.settings,
                revertedFromTitle = previousTitle
            )
        }

        if (current.notificationSoundSource == NotificationSoundSource.CUSTOM_FILE &&
            !current.notificationSoundUri.isNullOrBlank()
        ) {
            // Ensure internal FileProvider copy exists for SystemUI / reboot reliability
            getOrCreateCachedProviderUri(
                context = context,
                safUri = Uri.parse(current.notificationSoundUri),
                version = current.notificationChannelVersion,
                displayName = current.notificationSoundTitle
            )
        }

        ensureChannelsForSettings(context, current)
        return SoundVerificationResult(settings = current)
    }

    suspend fun applySoundSelection(
        context: Context,
        repository: MedicationRepository,
        selection: SoundSelection
    ): ApplySoundResult {
        val current = repository.getSettings()
        val normalized = when (selection.source) {
            NotificationSoundSource.DEFAULT -> SoundSelection(NotificationSoundSource.DEFAULT, null, "")
            NotificationSoundSource.SYSTEM -> {
                val uri = selection.uriString?.takeIf {
                    it.isNotBlank() && it != Settings.System.DEFAULT_NOTIFICATION_URI.toString()
                }
                if (uri == null) {
                    SoundSelection(NotificationSoundSource.DEFAULT, null, "")
                } else {
                    SoundSelection(
                        NotificationSoundSource.SYSTEM,
                        uri,
                        selection.title.ifBlank { "صدای سیستمی" }
                    )
                }
            }
            NotificationSoundSource.CUSTOM_FILE -> {
                val uri = selection.uriString?.takeIf { it.isNotBlank() }
                if (uri == null) {
                    SoundSelection(NotificationSoundSource.DEFAULT, null, "")
                } else {
                    SoundSelection(
                        NotificationSoundSource.CUSTOM_FILE,
                        uri,
                        selection.title.ifBlank { "فایل صوتی شخصی" }
                    )
                }
            }
        }

        val sameConfig = current.notificationSoundSource == normalized.source &&
            current.notificationSoundUri == normalized.uriString

        if (sameConfig) {
            if (normalized.source == NotificationSoundSource.CUSTOM_FILE && normalized.uriString != null) {
                getOrCreateCachedProviderUri(
                    context = context,
                    safUri = Uri.parse(normalized.uriString),
                    version = current.notificationChannelVersion,
                    displayName = normalized.title
                )
            }
            ensureChannelsForSettings(context, current)
            return ApplySoundResult(settings = current, channelBlockedInSystem = isAnyActiveChannelBlocked(context, current))
        }

        val anyBlocked = isAnyActiveChannelBlocked(context, current)
        val hasExistingChannels = hasAnyExistingActiveChannel(context, current)

        // On Android 8+, channel sound cannot be mutated once created.
        // We create a new versioned channel ONLY when the existing channel is not blocked by the user in OS Settings,
        // and clean up older unblocked app-managed channels to prevent duplicate/infinite channels.
        val nextVersion = when {
            anyBlocked -> current.notificationChannelVersion
            hasExistingChannels -> current.notificationChannelVersion + 1
            else -> current.notificationChannelVersion.coerceAtLeast(1)
        }

        if (normalized.source == NotificationSoundSource.CUSTOM_FILE && normalized.uriString != null) {
            getOrCreateCachedProviderUri(
                context = context,
                safUri = Uri.parse(normalized.uriString),
                version = nextVersion,
                displayName = normalized.title
            )
        } else {
            clearCachedCustomSounds(context)
        }

        repository.updateNotificationSound(
            source = normalized.source,
            uriString = normalized.uriString,
            title = normalized.title,
            channelVersion = nextVersion
        )

        val updated = repository.getSettings()

        if (!anyBlocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val keepMed = medChannelId(nextVersion)
            val keepEvent = eventChannelId(nextVersion)
            manager.notificationChannels.orEmpty().forEach { channel ->
                if (isAppManagedChannelId(channel.id) &&
                    channel.id != keepMed &&
                    channel.id != keepEvent &&
                    channel.importance != NotificationManager.IMPORTANCE_NONE
                ) {
                    runCatching { manager.deleteNotificationChannel(channel.id) }
                }
            }
        }

        ensureChannelsForSettings(context, updated)
        return ApplySoundResult(settings = updated, channelBlockedInSystem = anyBlocked)
    }

    fun resolveChannelSoundUri(context: Context, settings: UserSettings): Uri {
        return when (settings.notificationSoundSource) {
            NotificationSoundSource.DEFAULT -> Settings.System.DEFAULT_NOTIFICATION_URI
            NotificationSoundSource.SYSTEM -> {
                val parsed = settings.notificationSoundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                parsed ?: Settings.System.DEFAULT_NOTIFICATION_URI
            }
            NotificationSoundSource.CUSTOM_FILE -> {
                val safUri = settings.notificationSoundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                if (safUri == null) {
                    Settings.System.DEFAULT_NOTIFICATION_URI
                } else {
                    getOrCreateCachedProviderUri(
                        context = context,
                        safUri = safUri,
                        version = settings.notificationChannelVersion,
                        displayName = settings.notificationSoundTitle
                    ) ?: Settings.System.DEFAULT_NOTIFICATION_URI
                }
            }
        }
    }

    fun ensureChannelsForSettings(context: Context, settings: UserSettings) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        ensureHourlyAlarmChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val medId = medChannelId(settings.notificationChannelVersion)
        val eventId = eventChannelId(settings.notificationChannelVersion)

        val existingMed = manager.getNotificationChannel(medId)
        val existingEvent = manager.getNotificationChannel(eventId)
        if (existingMed != null && existingEvent != null) {
            // Respect existing OS-managed channels (do not overwrite/bypass user system overrides)
            return
        }

        val soundUri = resolveChannelSoundUri(context, settings)
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()

        if (existingMed == null) {
            val medChannel = NotificationChannel(
                medId,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(soundUri, audioAttributes)
            }
            manager.createNotificationChannel(medChannel)
        }

        if (existingEvent == null) {
            val eventChannel = NotificationChannel(
                eventId,
                "یادآوری رویدادهای سلامت",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان‌های مستقل برای وقت دکتر، آزمایش، تزریق، خرید دارو و سایر رویدادها"
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(soundUri, audioAttributes)
            }
            manager.createNotificationChannel(eventChannel)
        }

        ensureHourlyAlarmChannel(context)
    }

    fun ensureHourlyAlarmChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(BASE_HOURLY_ALARM_CHANNEL_ID) != null) return
        val alarmChannel = NotificationChannel(
            BASE_HOURLY_ALARM_CHANNEL_ID,
            "آلارم مصرف ساعتی دارو",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "آلارم مداوم برای داروهای مصرف ساعتی تا زمان ثبت مصرف"
            enableVibration(true)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        manager.createNotificationChannel(alarmChannel)
    }

    fun ensureInitialChannelsIfAbsent(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val hasMed = manager.notificationChannels.orEmpty().any {
            it.id == BASE_MED_CHANNEL_ID || it.id.startsWith("${BASE_MED_CHANNEL_ID}_v")
        }
        val hasEvent = manager.notificationChannels.orEmpty().any {
            it.id == BASE_EVENT_CHANNEL_ID || it.id.startsWith("${BASE_EVENT_CHANNEL_ID}_v")
        }
        val hasHourly = manager.getNotificationChannel(BASE_HOURLY_ALARM_CHANNEL_ID) != null
        if (!hasMed || !hasEvent || !hasHourly) {
            ensureChannelsForSettings(context, UserSettings())
        }
    }

    fun inspectSystemAudioStatus(
        context: Context,
        settings: UserSettings
    ): SystemNotificationAudioStatus {
        val medId = medChannelId(settings.notificationChannelVersion)
        val eventId = eventChannelId(settings.notificationChannelVersion)

        val notificationsEnabled = NotificationHelper.hasNotificationPermission(context)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerSilentOrVibrate = audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL
        val volumeZero = (audioManager?.getStreamVolume(AudioManager.STREAM_NOTIFICATION) ?: 1) == 0

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && manager != null) {
            manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        } else {
            false
        }

        var medBlocked = false
        var eventBlocked = false
        var medModified = false
        var eventModified = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
            val expectedSound = resolveChannelSoundUri(context, settings)
            val actualDefaultUri = runCatching {
                RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()

            val medChannel = manager.getNotificationChannel(medId)
            if (medChannel != null) {
                medBlocked = medChannel.importance == NotificationManager.IMPORTANCE_NONE
                medModified = isChannelSoundModifiedByUser(medChannel.sound, expectedSound, actualDefaultUri, settings)
            }

            val eventChannel = manager.getNotificationChannel(eventId)
            if (eventChannel != null) {
                eventBlocked = eventChannel.importance == NotificationManager.IMPORTANCE_NONE
                eventModified = isChannelSoundModifiedByUser(eventChannel.sound, expectedSound, actualDefaultUri, settings)
            }
        }

        return SystemNotificationAudioStatus(
            notificationsEnabledInSystem = notificationsEnabled,
            isMedChannelBlocked = medBlocked,
            isEventChannelBlocked = eventBlocked,
            isMedChannelUserModified = medModified,
            isEventChannelUserModified = eventModified,
            isRingerSilentOrVibrate = ringerSilentOrVibrate,
            isNotificationVolumeZero = volumeZero,
            isDoNotDisturbActive = dndActive,
            activeMedChannelId = medId,
            activeEventChannelId = eventId
        )
    }

    private fun isChannelSoundModifiedByUser(
        channelSound: Uri?,
        expectedSound: Uri,
        actualDefaultUri: Uri?,
        settings: UserSettings
    ): Boolean {
        if (channelSound == null) return true
        if (channelSound == expectedSound) return false
        if (settings.notificationSoundSource == NotificationSoundSource.DEFAULT &&
            (channelSound == Settings.System.DEFAULT_NOTIFICATION_URI || channelSound == actualDefaultUri)
        ) {
            return false
        }
        return true
    }

    private fun isAnyActiveChannelBlocked(context: Context, settings: UserSettings): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val med = manager.getNotificationChannel(medChannelId(settings.notificationChannelVersion))
        val event = manager.getNotificationChannel(eventChannelId(settings.notificationChannelVersion))
        return med?.importance == NotificationManager.IMPORTANCE_NONE ||
            event?.importance == NotificationManager.IMPORTANCE_NONE
    }

    private fun hasAnyExistingActiveChannel(context: Context, settings: UserSettings): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return manager.getNotificationChannel(medChannelId(settings.notificationChannelVersion)) != null ||
            manager.getNotificationChannel(eventChannelId(settings.notificationChannelVersion)) != null
    }

    fun getOrCreateCachedProviderUri(
        context: Context,
        safUri: Uri,
        version: Int,
        displayName: String
    ): Uri? {
        return runCatching {
            val dir = File(context.filesDir, SOUND_CACHE_DIR).apply { mkdirs() }
            val ext = resolveAudioExtension(context, safUri, displayName)
            val targetFile = File(dir, "custom_sound_v${version.coerceAtLeast(1)}.$ext")

            if (!targetFile.exists() || targetFile.length() <= 0L) {
                dir.listFiles()?.forEach { existing ->
                    if (existing.name != targetFile.name) {
                        existing.delete()
                    }
                }
                val tempFile = File(dir, "tmp_${targetFile.name}")
                var totalCopied = 0L
                context.contentResolver.openInputStream(safUri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalCopied += read
                            if (totalCopied > MAX_AUDIO_BYTES) {
                                error("Audio file exceeds max allowed size")
                            }
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                } ?: return null

                if (totalCopied <= 0L) {
                    tempFile.delete()
                    return null
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
            }

            val providerUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            listOf("com.android.systemui", "android").forEach { pkg ->
                runCatching {
                    context.grantUriPermission(
                        pkg,
                        providerUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            providerUri
        }.getOrNull()
    }

    fun clearCachedCustomSounds(context: Context) {
        runCatching {
            val dir = File(context.filesDir, SOUND_CACHE_DIR)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    private fun resolveAudioExtension(context: Context, uri: Uri, displayName: String): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
        if (fromName in SUPPORTED_AUDIO_EXTENSIONS) return fromName

        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()
        if (!fromMime.isNullOrBlank() && fromMime in SUPPORTED_AUDIO_EXTENSIONS) return fromMime
        if (mime == "application/ogg" || mime == "audio/ogg") return "ogg"
        if (mime.contains("wav")) return "wav"
        return "mp3"
    }
}

class NotificationSoundPreviewPlayer(
    private val context: Context,
    private val onPlayingStateChanged: (Boolean) -> Unit,
    private val onPlaybackError: (String) -> Unit
) {
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var ringtoneMonitorJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    fun play(selection: SoundSelection) {
        stop()

        val targetUri: Uri = when (selection.source) {
            NotificationSoundSource.DEFAULT -> {
                runCatching {
                    RingtoneManager.getActualDefaultRingtoneUri(
                        context,
                        RingtoneManager.TYPE_NOTIFICATION
                    )
                }.getOrNull() ?: Settings.System.DEFAULT_NOTIFICATION_URI
            }
            NotificationSoundSource.SYSTEM,
            NotificationSoundSource.CUSTOM_FILE -> {
                val parsed = selection.uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
                if (parsed == null) {
                    onPlaybackError("فایل یا صدای انتخاب‌شده معتبر نیست.")
                    return
                }
                parsed
            }
        }

        val playerStarted = runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .build()
                )
                setDataSource(context, targetUri)
                setOnPreparedListener { mp ->
                    runCatching {
                        mp.start()
                        onPlayingStateChanged(true)
                    }.onFailure {
                        stop()
                        onPlaybackError("امکان پخش پیش‌نمایش این صدا وجود ندارد.")
                    }
                }
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    tryRingtoneFallback(targetUri)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
            true
        }.getOrDefault(false)

        if (!playerStarted) {
            tryRingtoneFallback(targetUri)
        }
    }

    private fun tryRingtoneFallback(uri: Uri) {
        val started = runCatching {
            val rt = RingtoneManager.getRingtone(context, uri) ?: return@runCatching false
            rt.audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            rt.play()
            ringtone = rt
            onPlayingStateChanged(true)
            ringtoneMonitorJob?.cancel()
            ringtoneMonitorJob = scope.launch {
                while (ringtone?.isPlaying == true) {
                    delay(200L)
                }
                stop()
            }
            true
        }.getOrDefault(false)

        if (!started) {
            stop()
            onPlaybackError("فایل صوتی قابل پخش نیست یا از دسترس خارج شده است.")
        }
    }

    fun stop() {
        ringtoneMonitorJob?.cancel()
        ringtoneMonitorJob = null
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
        runCatching {
            ringtone?.stop()
        }
        ringtone = null
        onPlayingStateChanged(false)
    }

    fun release() {
        stop()
    }
}
