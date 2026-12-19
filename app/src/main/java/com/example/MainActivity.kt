package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.jalali.JalaliCalendar
import com.example.reminder.NotificationHelper
import com.example.reminder.ReminderScheduler
import com.example.ui.MainViewModel
import com.example.ui.components.GlassFloatingNavBar
import com.example.ui.components.GlassNavItem
import com.example.ui.components.GlassTopHeader
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MedicationsScreen
import com.example.ui.screens.NotificationSoundScreen
import com.example.ui.screens.ResetAppScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartReminderScreen
import com.example.ui.screens.TodayScreen
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Snackbar
import com.example.ui.theme.YadavarDarooTheme
import com.example.ui.theme.glassColors
import com.example.util.RtlLocaleHelper

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("today", "امروز", Icons.Rounded.Today, Icons.Outlined.Today),
    MEDICATIONS("medications", "داروها", Icons.Rounded.Medication, Icons.Outlined.Medication),
    CALENDAR("calendar", "تقویم", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    HISTORY("history", "تاریخچه", Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS("settings", "تنظیمات", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var openTodayTrigger by mutableIntStateOf(0)
    private var openEventIdTrigger by mutableLongStateOf(-1L)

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
        handleIntentExtras(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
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
                    MedReminderRoot(
                        viewModel = viewModel,
                        openTodayTrigger = openTodayTrigger,
                        openEventIdTrigger = openEventIdTrigger,
                        onConsumedEventDeepLink = { openEventIdTrigger = -1L }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent == null) return
        val eventId = intent.getLongExtra(NotificationHelper.EXTRA_OPEN_EVENT_ID, -1L)
        if (eventId > 0L) {
            openEventIdTrigger = eventId
            return
        }
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_TODAY, false)) {
            openTodayTrigger++
        }
    }
}

@Composable
fun MedReminderRoot(
    viewModel: MainViewModel,
    openTodayTrigger: Int,
    openEventIdTrigger: Long,
    onConsumedEventDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.TODAY) }
    var showingResetScreen by rememberSaveable { mutableStateOf(false) }
    var showingSmartReminderScreen by rememberSaveable { mutableStateOf(false) }
    var showingNotificationSoundScreen by rememberSaveable { mutableStateOf(false) }
    var showingAppearanceScreen by rememberSaveable { mutableStateOf(false) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val todayEpochDay by viewModel.todayEpochDay.collectAsStateWithLifecycle()
    val todayDoses by viewModel.todayDoses.collectAsStateWithLifecycle()
    val todayHourlyDoses by viewModel.todayHourlyDoses.collectAsStateWithLifecycle()
    val missedPastDoses by viewModel.missedPastDoses.collectAsStateWithLifecycle()
    val medications by viewModel.medications.collectAsStateWithLifecycle()
    val hourlyMedications by viewModel.hourlyMedications.collectAsStateWithLifecycle()
    val selectedCalendarMonth by viewModel.selectedCalendarMonth.collectAsStateWithLifecycle()
    val selectedCalendarEpochDay by viewModel.selectedCalendarEpochDay.collectAsStateWithLifecycle()
    val monthSummaries by viewModel.calendarMonthSummaries.collectAsStateWithLifecycle()
    val selectedDayDoses by viewModel.selectedDayDoses.collectAsStateWithLifecycle()
    val selectedDayHourlyDoses by viewModel.selectedDayHourlyDoses.collectAsStateWithLifecycle()
    val selectedDayEvents by viewModel.selectedDayEvents.collectAsStateWithLifecycle()
    val historyEntries by viewModel.historyEntries.collectAsStateWithLifecycle()
    val promptNextReminder by viewModel.promptNextReminderAfterTake.collectAsStateWithLifecycle()
    val deepLinkEvent by viewModel.deepLinkEvent.collectAsStateWithLifecycle()
    val pendingRestoreSnapshot by viewModel.pendingRestoreSnapshot.collectAsStateWithLifecycle()
    val systemAudioStatus by viewModel.systemAudioStatus.collectAsStateWithLifecycle()
    val soundFallbackNoticeTitle by viewModel.soundFallbackNoticeTitle.collectAsStateWithLifecycle()

    var hasNotificationPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var canScheduleExactAlarms by remember {
        mutableStateOf(ReminderScheduler.canScheduleExactAlarms(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted && NotificationHelper.hasNotificationPermission(context)
        viewModel.refreshTodayAndSync()
    }

    fun openAppNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        context.startActivity(intent)
    }

    fun requestNotificationPermissionOrOpenSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings()
        }
    }

    fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = NotificationHelper.hasNotificationPermission(context)
                canScheduleExactAlarms = ReminderScheduler.canScheduleExactAlarms(context)
                viewModel.refreshTodayAndSync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(openTodayTrigger) {
        if (openTodayTrigger > 0) {
            showingResetScreen = false
            showingSmartReminderScreen = false
            showingNotificationSoundScreen = false
            showingAppearanceScreen = false
            currentTab = AppTab.TODAY
            viewModel.refreshTodayAndSync()
        }
    }

    LaunchedEffect(openEventIdTrigger) {
        if (openEventIdTrigger > 0L) {
            showingResetScreen = false
            showingSmartReminderScreen = false
            showingNotificationSoundScreen = false
            showingAppearanceScreen = false
            currentTab = AppTab.CALENDAR
            viewModel.openEventFromNotification(openEventIdTrigger)
            onConsumedEventDeepLink()
        }
    }

    val navItems = remember {
        AppTab.entries.map { tab ->
            GlassNavItem(
                route = tab.route,
                label = tab.label,
                selectedIcon = tab.selectedIcon,
                unselectedIcon = tab.unselectedIcon
            )
        }
    }

    LiquidGlassBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            if (showingResetScreen) {
                ResetAppScreen(
                    onBack = { showingResetScreen = false },
                    onConfirmFullReset = {
                        viewModel.resetAllData {
                            showingResetScreen = false
                            showingSmartReminderScreen = false
                            showingNotificationSoundScreen = false
                            showingAppearanceScreen = false
                            currentTab = AppTab.TODAY
                        }
                    }
                )
            } else if (showingSmartReminderScreen) {
                SmartReminderScreen(
                    settings = settings,
                    onBack = { showingSmartReminderScreen = false },
                    onToggleSmartReminder = { enabled ->
                        viewModel.updateSmartReminderEnabled(enabled)
                    },
                    onSelectIntervalHours = { hours ->
                        viewModel.updateSmartReminderIntervalHours(hours)
                    }
                )
            } else if (showingNotificationSoundScreen) {
                NotificationSoundScreen(
                    settings = settings,
                    systemAudioStatus = systemAudioStatus,
                    fallbackNoticeTitle = soundFallbackNoticeTitle,
                    onBack = { showingNotificationSoundScreen = false },
                    onRefreshStatus = { viewModel.refreshNotificationAudioStatus() },
                    onSaveSoundSelection = { selection -> viewModel.saveNotificationSound(selection) },
                    onSendTestNotification = { viewModel.sendTestSoundNotification() },
                    onDismissFallbackNotice = { viewModel.dismissSoundFallbackNotice() },
                    onEmitMessage = { msg -> viewModel.emitUiMessage(msg) }
                )
            } else if (showingAppearanceScreen) {
                AppearanceScreen(
                    settings = settings,
                    onBack = { showingAppearanceScreen = false },
                    onSelectThemeMode = { mode -> viewModel.updateThemeMode(mode) },
                    onSelectAppFont = { font -> viewModel.updateAppFont(font) }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.glassColors.railSurface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("rail_tab_${tab.route}")
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        ) {
                            val headerTitle = if (currentTab == AppTab.TODAY) "یادآور دارو" else currentTab.label
                            val headerSubtitle = remember(currentTab, todayEpochDay) {
                                when (currentTab) {
                                    AppTab.TODAY -> {
                                        val j = JalaliCalendar.fromEpochDay(todayEpochDay)
                                        "${JalaliCalendar.dayOfWeekName(todayEpochDay)}، ${j.formatLong()}"
                                    }
                                    AppTab.MEDICATIONS -> "برنامه منظم و موجودی داروها"
                                    AppTab.CALENDAR -> "تقویم شمسی و رویدادهای مستقل"
                                    AppTab.HISTORY -> "سوابق کامل داروها و رویدادها"
                                    AppTab.SETTINGS -> "شخصی‌سازی، پشتیبان و مدیریت برنامه"
                                }
                            }

                            GlassTopHeader(
                                title = headerTitle,
                                subtitle = headerSubtitle
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = {
                                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                                    },
                                    label = "bottom_tab_transition"
                                ) { tab ->
                                    when (tab) {
                                        AppTab.TODAY -> TodayScreen(
                                            todayEpochDay = todayEpochDay,
                                            doses = todayDoses,
                                            hourlyDoses = todayHourlyDoses,
                                            missedPastDoses = missedPastDoses,
                                            settings = settings,
                                            hasNotificationPermission = hasNotificationPermission,
                                            promptNextReminderAfterTake = promptNextReminder,
                                            onMarkTaken = { doseId -> viewModel.markDoseTaken(doseId) },
                                            onRevertToPending = { doseId -> viewModel.revertDoseToPending(doseId) },
                                            onMarkHourlyTaken = { doseId -> viewModel.markHourlyDoseTaken(doseId) },
                                            onRevertHourlyToPending = { doseId -> viewModel.revertHourlyDoseToPending(doseId) },
                                            onSnoozeHours = { hours -> viewModel.snoozeTodayPending(hours) },
                                            onDismissNextReminderPrompt = { viewModel.dismissNextReminderPrompt() },
                                            onTakeMissedToday = { item -> viewModel.takeMissedMedicationToday(item) },
                                            onRecordMissedAlreadyTaken = { item -> viewModel.recordMissedMedicationAlreadyTaken(item) },
                                            onContinuePreviousSchedule = { item -> viewModel.continuePreviousScheduleForMissed(item) },
                                            onRequestNotificationPermission = { requestNotificationPermissionOrOpenSettings() },
                                            onNavigateToMedications = { currentTab = AppTab.MEDICATIONS }
                                        )

                                        AppTab.MEDICATIONS -> MedicationsScreen(
                                            medications = medications,
                                            hourlyMedications = hourlyMedications,
                                            todayEpochDay = todayEpochDay,
                                            onAddMedication = { name, isUnlimited, totalQty, intervalDays, startEpoch, confirmPast ->
                                                viewModel.addMedication(
                                                    name = name,
                                                    isUnlimited = isUnlimited,
                                                    totalQuantity = totalQty,
                                                    intervalDays = intervalDays,
                                                    startEpochDay = startEpoch,
                                                    confirmPastDoses = confirmPast
                                                )
                                            },
                                            onUpdateMedication = { id, name, isUnlimited, totalQty, remainingQty, intervalDays, startEpoch, isActive ->
                                                viewModel.updateMedication(
                                                    medicationId = id,
                                                    name = name,
                                                    isUnlimited = isUnlimited,
                                                    totalQuantity = totalQty,
                                                    remainingQuantity = remainingQty,
                                                    intervalDays = intervalDays,
                                                    startEpochDay = startEpoch,
                                                    isActive = isActive
                                                )
                                            },
                                            onToggleActive = { medId -> viewModel.toggleMedicationActive(medId) },
                                            onDeleteMedication = { medId -> viewModel.deleteMedication(medId) },
                                            onAddHourlyMedication = { name, isUnlimited, totalQty, intervalHours, startAtMillis, confirmPast ->
                                                viewModel.addHourlyMedication(
                                                    name = name,
                                                    isUnlimited = isUnlimited,
                                                    totalQuantity = totalQty,
                                                    intervalHours = intervalHours,
                                                    startAtMillis = startAtMillis,
                                                    confirmPastDoses = confirmPast
                                                )
                                            },
                                            onUpdateHourlyMedication = { id, name, isUnlimited, totalQty, remainingQty, intervalHours, startAtMillis, isActive ->
                                                viewModel.updateHourlyMedication(
                                                    medicationId = id,
                                                    name = name,
                                                    isUnlimited = isUnlimited,
                                                    totalQuantity = totalQty,
                                                    remainingQuantity = remainingQty,
                                                    intervalHours = intervalHours,
                                                    startAtMillis = startAtMillis,
                                                    isActive = isActive
                                                )
                                            },
                                            onToggleHourlyActive = { medId -> viewModel.toggleHourlyMedicationActive(medId) },
                                            onDeleteHourlyMedication = { medId -> viewModel.deleteHourlyMedication(medId) }
                                        )

                                        AppTab.CALENDAR -> CalendarScreen(
                                            todayEpochDay = todayEpochDay,
                                            selectedMonth = selectedCalendarMonth,
                                            selectedEpochDay = selectedCalendarEpochDay,
                                            monthSummaries = monthSummaries,
                                            selectedDayDoses = selectedDayDoses,
                                            selectedDayHourlyDoses = selectedDayHourlyDoses,
                                            selectedDayEvents = selectedDayEvents,
                                            existingMedications = medications,
                                            settings = settings,
                                            deepLinkEvent = deepLinkEvent,
                                            onClearDeepLinkEvent = { viewModel.clearDeepLinkEvent() },
                                            onPrevMonth = { viewModel.prevCalendarMonth() },
                                            onNextMonth = { viewModel.nextCalendarMonth() },
                                            onJumpToToday = { viewModel.jumpCalendarToToday() },
                                            onSelectDay = { epochDay -> viewModel.selectCalendarDay(epochDay) },
                                            onMarkDoseTaken = { doseId -> viewModel.markDoseTaken(doseId) },
                                            onRevertDoseToPending = { doseId -> viewModel.revertDoseToPending(doseId) },
                                            onMarkHourlyDoseTaken = { doseId -> viewModel.markHourlyDoseTaken(doseId) },
                                            onRevertHourlyDoseToPending = { doseId -> viewModel.revertHourlyDoseToPending(doseId) },
                                            onSaveHealthEvent = { event -> viewModel.saveHealthEvent(event) },
                                            onToggleHealthEventCompleted = { eventId ->
                                                viewModel.toggleHealthEventCompleted(eventId)
                                            },
                                            onDeleteHealthEvent = { eventId -> viewModel.deleteHealthEvent(eventId) }
                                        )

                                        AppTab.HISTORY -> HistoryScreen(
                                            historyEntries = historyEntries,
                                            todayEpochDay = todayEpochDay,
                                            themeMode = settings.themeMode,
                                            onCorrectDoseStatus = { doseId, medId, epochDay, markAsTaken ->
                                                viewModel.correctDoseStatus(doseId, medId, epochDay, markAsTaken)
                                            },
                                            onCorrectHourlyDoseStatus = { doseId, hourlyMedId, scheduledAtMillis, markAsTaken ->
                                                viewModel.correctHourlyDoseStatus(doseId, hourlyMedId, scheduledAtMillis, markAsTaken)
                                            },
                                            onToggleHealthEventCompleted = { eventId, markCompleted ->
                                                viewModel.toggleHealthEventCompleted(eventId, markCompleted)
                                            }
                                        )

                                        AppTab.SETTINGS -> SettingsScreen(
                                            settings = settings,
                                            hasNotificationPermission = hasNotificationPermission,
                                            canScheduleExactAlarms = canScheduleExactAlarms,
                                            pendingRestoreSnapshot = pendingRestoreSnapshot,
                                            onUpdateReminderTime = { hour, minute ->
                                                viewModel.updateReminderTime(hour, minute)
                                            },
                                            onToggleNotifications = { enabled ->
                                                viewModel.updateNotificationsEnabled(enabled)
                                            },
                                            onOpenSmartReminderScreen = {
                                                showingSmartReminderScreen = true
                                            },
                                            onOpenNotificationSoundScreen = {
                                                showingNotificationSoundScreen = true
                                            },
                                            onOpenAppearanceScreen = {
                                                showingAppearanceScreen = true
                                            },
                                            onManageNotificationPermission = {
                                                requestNotificationPermissionOrOpenSettings()
                                            },
                                            onManageExactAlarmPermission = {
                                                openExactAlarmSettings()
                                            },
                                            onExportBackupToUri = { uri ->
                                                viewModel.exportBackupToUri(uri)
                                            },
                                            onShareBackup = { onReady ->
                                                viewModel.prepareShareBackup(onReady)
                                            },
                                            onInspectBackupFile = { uri ->
                                                viewModel.inspectBackupFile(uri)
                                            },
                                            onConfirmRestoreBackup = {
                                                viewModel.confirmRestoreBackup()
                                            },
                                            onDismissRestorePreview = {
                                                viewModel.dismissRestorePreview()
                                            },
                                            onOpenResetScreen = {
                                                showingResetScreen = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!useNavigationRail) {
                        GlassFloatingNavBar(
                            items = navItems,
                            selectedIndex = AppTab.entries.indexOf(currentTab),
                            onSelect = { index -> currentTab = AppTab.entries[index] },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        horizontal = 16.dp,
                        vertical = if (useNavigationRail || showingResetScreen || showingSmartReminderScreen || showingNotificationSoundScreen || showingAppearanceScreen) 16.dp else 94.dp
                    )
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
    }
}
