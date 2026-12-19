package com.example.reminder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class HourlyAlarmService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var autoSilenceJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_HOURLY_ALARM -> {
                stopAlarmAndService()
                return START_NOT_STICKY
            }
            else -> {
                val doseId = intent?.getLongExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, -1L) ?: -1L
                val medName = intent?.getStringExtra(EXTRA_MED_NAME).orEmpty().ifBlank { "داروی ساعتی" }
                val scheduledHour = intent?.getIntExtra(EXTRA_SCHEDULED_HOUR, 0) ?: 0
                val scheduledMinute = intent?.getIntExtra(EXTRA_SCHEDULED_MINUTE, 0) ?: 0
                val attemptCount = intent?.getIntExtra(EXTRA_ATTEMPT_COUNT, 1) ?: 1

                NotificationSoundManager.ensureHourlyAlarmChannel(this)
                val notification = NotificationHelper.buildHourlyAlarmNotification(
                    context = this,
                    doseId = doseId,
                    medName = medName,
                    scheduledHour = scheduledHour,
                    scheduledMinute = scheduledMinute,
                    attemptCount = attemptCount
                )

                val notifId = NotificationHelper.hourlyNotificationId(doseId)
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            notifId,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                        )
                    } else {
                        startForeground(
                            notifId,
                            notification
                        )
                    }
                }

                startAlarmSound()
                scheduleAutoSilence()
                return START_NOT_STICKY
            }
        }
    }

    private fun startAlarmSound() {
        stopPlayback()
        val alarmUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        val started = runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = true
                setDataSource(this@HourlyAlarmService, alarmUri)
                setOnPreparedListener { mp ->
                    runCatching { mp.start() }
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    tryRingtoneFallback(alarmUri)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
            true
        }.getOrDefault(false)

        if (!started) {
            tryRingtoneFallback(alarmUri)
        }
    }

    private fun tryRingtoneFallback(uri: Uri) {
        runCatching {
            val rt = RingtoneManager.getRingtone(this, uri) ?: return
            rt.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                rt.isLooping = true
            }
            rt.play()
            ringtone = rt
        }
    }

    private fun scheduleAutoSilence() {
        autoSilenceJob?.cancel()
        autoSilenceJob = scope.launch {
            delay(45_000L)
            autoSilenceTimeout()
        }
    }

    private fun stopPlayback() {
        autoSilenceJob?.cancel()
        autoSilenceJob = null
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    private fun autoSilenceTimeout() {
        stopPlayback()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(false)
            }
        }
        stopSelf()
    }

    private fun stopAlarmAndService() {
        stopPlayback()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopPlayback()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_HOURLY_ALARM = "com.example.action.START_HOURLY_ALARM"
        const val ACTION_STOP_HOURLY_ALARM = "com.example.action.STOP_HOURLY_ALARM"
        const val EXTRA_MED_NAME = "extra_hourly_med_name"
        const val EXTRA_SCHEDULED_HOUR = "extra_hourly_scheduled_hour"
        const val EXTRA_SCHEDULED_MINUTE = "extra_hourly_scheduled_minute"
        const val EXTRA_ATTEMPT_COUNT = "extra_hourly_attempt_count"

        fun start(
            context: Context,
            doseId: Long,
            medName: String,
            scheduledHour: Int,
            scheduledMinute: Int,
            attemptCount: Int
        ) {
            val intent = Intent(context, HourlyAlarmService::class.java).apply {
                action = ACTION_START_HOURLY_ALARM
                putExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, doseId)
                putExtra(EXTRA_MED_NAME, medName)
                putExtra(EXTRA_SCHEDULED_HOUR, scheduledHour)
                putExtra(EXTRA_SCHEDULED_MINUTE, scheduledMinute)
                putExtra(EXTRA_ATTEMPT_COUNT, attemptCount)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, HourlyAlarmService::class.java))
            }
        }
    }
}
