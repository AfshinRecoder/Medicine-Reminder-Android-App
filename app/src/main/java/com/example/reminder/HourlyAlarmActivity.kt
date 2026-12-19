package com.example.reminder

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.MedReminderApp
import com.example.domain.jalali.formatPersianTime
import com.example.domain.jalali.toPersianString
import androidx.compose.runtime.remember
import com.example.domain.model.UserSettings
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.theme.YadavarDarooTheme
import com.example.util.RtlLocaleHelper
import com.example.util.SettingsStartupSnapshot

class HourlyAlarmActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(
            RtlLocaleHelper.applyPersianRtlConfiguration(newBase.resources.configuration)
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(RtlLocaleHelper.applyPersianRtlConfiguration(newConfig))
        RtlLocaleHelper.applyRtlToWindow(window)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RtlLocaleHelper.applyRtlToWindow(window)
        configureLockScreenBehavior()

        val doseId = intent?.getLongExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, -1L) ?: -1L
        val medName = intent?.getStringExtra(HourlyAlarmService.EXTRA_MED_NAME).orEmpty().ifBlank { "داروی ساعتی" }
        val scheduledHour = intent?.getIntExtra(HourlyAlarmService.EXTRA_SCHEDULED_HOUR, 0) ?: 0
        val scheduledMinute = intent?.getIntExtra(HourlyAlarmService.EXTRA_SCHEDULED_MINUTE, 0) ?: 0
        val attemptCount = intent?.getIntExtra(HourlyAlarmService.EXTRA_ATTEMPT_COUNT, 1) ?: 1

        val app = application as MedReminderApp
        val settingsFlow = app.repository.settingsFlow

        setContent {
            val initialSettings = remember { SettingsStartupSnapshot.read(this@HourlyAlarmActivity) }
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = initialSettings)
            val isDark = when (settings.themeMode) {
                com.example.domain.model.ThemeMode.LIGHT -> false
                com.example.domain.model.ThemeMode.DARK -> true
                com.example.domain.model.ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                YadavarDarooTheme(
                    themeMode = settings.themeMode,
                    appFont = settings.appFont
                ) {
                    LiquidGlassBackground {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 480.dp),
                                shape = RoundedCornerShape(28.dp),
                                elevation = 8.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.size(68.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Alarm,
                                            contentDescription = "آلارم مصرف ساعتی دارو",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Text(
                                        text = "آلارم مصرف ساعتی دارو",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = medName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = "نوبت ساعت ${formatPersianTime(scheduledHour, scheduledMinute)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    if (attemptCount > 1) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "تکرار مجدد هر ۵ دقیقه • زنگ شماره ${attemptCount.toPersianString()}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "تا زمانی که وارد برنامه نشوید و دکمه «خوردم» را نزنید، این آلارم هر ۵ دقیقه یک‌بار دوباره زنگ می‌زند.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(22.dp))

                                    Button(
                                        onClick = {
                                            silenceCurrentRingOnly(doseId)
                                            val openApp = Intent(this@HourlyAlarmActivity, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                                                putExtra(NotificationHelper.EXTRA_OPEN_TODAY, true)
                                            }
                                            startActivity(openApp)
                                            finish()
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("hourly_alarm_open_app_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Medication,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("ورود به برنامه برای ثبت «خوردم»")
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    OutlinedButton(
                                        onClick = {
                                            silenceCurrentRingOnly(doseId)
                                            finish()
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("hourly_alarm_dismiss_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsOff,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("قطع موقت زنگ (تکرار ۵ دقیقه بعد)")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun silenceCurrentRingOnly(doseId: Long) {
        HourlyAlarmService.stop(this)
        if (doseId > 0L) {
            NotificationHelper.cancelHourlyAlarmNotification(this, doseId)
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }
}
