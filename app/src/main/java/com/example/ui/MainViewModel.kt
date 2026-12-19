package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MedReminderApp
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupSnapshot
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.toPersianString
import com.example.domain.model.AppFontFamily
import com.example.domain.model.DayScheduleSummary
import com.example.domain.model.DoseItem
import com.example.domain.model.HealthEvent
import com.example.domain.model.HistoryEntry
import com.example.domain.model.HourlyDoseItem
import com.example.domain.model.HourlyMedication
import com.example.domain.model.Medication
import com.example.domain.model.MissedPastDoseItem
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.reminder.NotificationHelper
import com.example.reminder.NotificationSoundManager
import com.example.reminder.ReminderScheduler
import com.example.reminder.SoundSelection
import com.example.reminder.SystemNotificationAudioStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.util.SettingsStartupSnapshot

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MedReminderApp
    private val repository = app.repository

    private val _todayEpochDay = MutableStateFlow(JalaliCalendar.todayEpochDay())
    val todayEpochDay: StateFlow<Long> = _todayEpochDay.asStateFlow()

    private val initialJalali = JalaliCalendar.todayJalali()
    private val _selectedCalendarMonth = MutableStateFlow(initialJalali.year to initialJalali.month)
    val selectedCalendarMonth: StateFlow<Pair<Int, Int>> = _selectedCalendarMonth.asStateFlow()

    private val _selectedCalendarEpochDay = MutableStateFlow(_todayEpochDay.value)
    val selectedCalendarEpochDay: StateFlow<Long> = _selectedCalendarEpochDay.asStateFlow()

    private val _uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val uiMessage = _uiMessage.asSharedFlow()

    private val _promptNextReminderAfterTake = MutableStateFlow(false)
    val promptNextReminderAfterTake: StateFlow<Boolean> = _promptNextReminderAfterTake.asStateFlow()

    private val _deepLinkEvent = MutableStateFlow<HealthEvent?>(null)
    val deepLinkEvent: StateFlow<HealthEvent?> = _deepLinkEvent.asStateFlow()

    private val _pendingRestoreSnapshot = MutableStateFlow<BackupSnapshot?>(null)
    val pendingRestoreSnapshot: StateFlow<BackupSnapshot?> = _pendingRestoreSnapshot.asStateFlow()

    private val _systemAudioStatus = MutableStateFlow(SystemNotificationAudioStatus())
    val systemAudioStatus: StateFlow<SystemNotificationAudioStatus> = _systemAudioStatus.asStateFlow()

    private val _soundFallbackNoticeTitle = MutableStateFlow<String?>(null)
    val soundFallbackNoticeTitle: StateFlow<String?> = _soundFallbackNoticeTitle.asStateFlow()

    val settings: StateFlow<UserSettings> = repository.settingsFlow
        .onEach { current ->
            SettingsStartupSnapshot.saveAppearance(app, current.themeMode, current.appFont)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SettingsStartupSnapshot.read(app)
        )

    val medications: StateFlow<List<Medication>> = repository.medicationsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val hourlyMedications: StateFlow<List<HourlyMedication>> = repository.hourlyMedicationsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val todayDoses: StateFlow<List<DoseItem>> = _todayEpochDay
        .flatMapLatest { today -> repository.observeTodayDoses(today) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val todayHourlyDoses: StateFlow<List<HourlyDoseItem>> = _todayEpochDay
        .flatMapLatest { today -> repository.observeTodayHourlyDoses(today) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val missedPastDoses: StateFlow<List<MissedPastDoseItem>> = _todayEpochDay
        .flatMapLatest { today -> repository.observeUnresolvedMissedPastDoses(today) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val calendarMonthSummaries: StateFlow<Map<Long, DayScheduleSummary>> = _todayEpochDay
        .flatMapLatest { today ->
            repository.observeMonthSummaries(_selectedCalendarMonth, today)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val selectedDayDoses: StateFlow<List<DoseItem>> = _todayEpochDay
        .flatMapLatest { today ->
            repository.observeCombinedDayDoses(_selectedCalendarEpochDay, today)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedDayHourlyDoses: StateFlow<List<HourlyDoseItem>> = _todayEpochDay
        .flatMapLatest { today ->
            repository.observeCombinedDayHourlyDoses(_selectedCalendarEpochDay, today)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedDayEvents: StateFlow<List<HealthEvent>> = repository
        .observeEventsForDay(_selectedCalendarEpochDay)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val historyEntries: StateFlow<List<HistoryEntry>> = _todayEpochDay
        .flatMapLatest { today -> repository.observeHistoryEntries(today) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        refreshTodayAndSync()
    }

    fun refreshTodayAndSync() {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            repository.ensureTodayDosesMaterialized(today)
            ReminderScheduler.syncReminders(app, repository)
            refreshAudioStatusAndFallbackNotice()
        }
    }

    fun openEventFromNotification(eventId: Long) {
        viewModelScope.launch {
            val event = repository.getHealthEventById(eventId) ?: return@launch
            val jalali = JalaliCalendar.fromEpochDay(event.scheduledEpochDay)
            _selectedCalendarMonth.value = jalali.year to jalali.month
            _selectedCalendarEpochDay.value = event.scheduledEpochDay
            _deepLinkEvent.value = event
        }
    }

    fun clearDeepLinkEvent() {
        _deepLinkEvent.value = null
    }

    fun markDoseTaken(doseId: Long) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            val marked = repository.markDoseTaken(doseId)
            if (marked) {
                ReminderScheduler.cancelSmartReminderAlarm(app)
                val remaining = repository.getPendingDosesForDay(today)
                if (remaining.isEmpty()) {
                    NotificationHelper.cancelTodayNotification(app)
                    ReminderScheduler.cancelSnoozeAlarm(app)
                    _promptNextReminderAfterTake.value = false
                    _uiMessage.tryEmit("تمام داروهای امروز مصرف شدند.")
                } else {
                    if (settings.value.notificationsEnabled) {
                        NotificationHelper.cancelTodayNotification(app)
                    }
                    _promptNextReminderAfterTake.value = true
                    _uiMessage.tryEmit("مصرف دارو ثبت شد.")
                }
                ReminderScheduler.syncReminders(app, repository)
            }
        }
    }

    fun revertDoseToPending(doseId: Long) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            val reverted = repository.revertDoseToPending(doseId, today)
            if (reverted) {
                _promptNextReminderAfterTake.value = false
                ReminderScheduler.syncReminders(app, repository)
                _uiMessage.tryEmit("وضعیت دارو به حالت در انتظار مصرف بازگشت.")
            }
        }
    }

    fun dismissNextReminderPrompt() {
        _promptNextReminderAfterTake.value = false
    }

    fun takeMissedMedicationToday(item: MissedPastDoseItem) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            repository.takeMissedMedicationToday(
                medicationId = item.medicationId,
                scheduledEpochDay = item.scheduledEpochDay,
                todayEpochDay = today
            )
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("برنامه «${item.medicationName}» از امروز تنظیم شد.")
        }
    }

    fun recordMissedMedicationAlreadyTaken(item: MissedPastDoseItem) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            repository.recordMissedMedicationAlreadyTaken(
                medicationId = item.medicationId,
                scheduledEpochDay = item.scheduledEpochDay,
                todayEpochDay = today
            )
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("مصرف قبلی «${item.medicationName}» ثبت شد.")
        }
    }

    fun continuePreviousScheduleForMissed(item: MissedPastDoseItem) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            repository.continuePreviousScheduleForMissed(
                medicationId = item.medicationId,
                scheduledEpochDay = item.scheduledEpochDay
            )
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("ادامه برنامه «${item.medicationName}» بدون تغییر حفظ شد.")
        }
    }

    fun snoozeTodayPending(hours: Int) {
        viewModelScope.launch {
            val today = _todayEpochDay.value
            val pending = repository.getPendingDosesForDay(today)
            if (pending.isEmpty()) return@launch
            val targetMillis = repository.snoozePendingDosesForDay(today, hours)
            ReminderScheduler.cancelSmartReminderAlarm(app)
            _promptNextReminderAfterTake.value = false
            if (settings.value.notificationsEnabled) {
                ReminderScheduler.scheduleSnoozeAlarm(app, targetMillis)
            }
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("یادآوری مجدد برای ${hours.toPersianString()} ساعت دیگر تنظیم شد.")
        }
    }

    fun addMedication(
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        confirmPastDoses: Boolean
    ) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            repository.addMedication(
                name = name,
                isUnlimited = isUnlimited,
                totalQuantity = totalQuantity,
                intervalDays = intervalDays,
                startEpochDay = startEpochDay,
                confirmPastDoses = confirmPastDoses,
                todayEpochDay = today
            )
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("دارو با موفقیت ثبت شد.")
        }
    }

    fun updateMedication(
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        isActive: Boolean
    ) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            _todayEpochDay.value = today
            repository.updateMedication(
                medicationId = medicationId,
                name = name,
                isUnlimited = isUnlimited,
                totalQuantity = totalQuantity,
                remainingQuantity = remainingQuantity,
                intervalDays = intervalDays,
                startEpochDay = startEpochDay,
                isActive = isActive,
                todayEpochDay = today
            )
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("اطلاعات دارو به‌روزرسانی شد.")
        }
    }

    fun toggleMedicationActive(medicationId: Long) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            repository.toggleMedicationActive(medicationId, today)
            ReminderScheduler.syncReminders(app, repository)
        }
    }

    fun deleteMedication(medicationId: Long) {
        viewModelScope.launch {
            repository.deleteMedication(medicationId)
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("دارو و یادآوری‌های آینده آن به‌طور کامل حذف شدند.")
        }
    }

    // ==================== Hourly Medications & Real Alarm Actions ====================

    fun addHourlyMedication(
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        confirmPastDoses: Boolean
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val today = JalaliCalendar.epochDayFromMillis(now)
            _todayEpochDay.value = today
            repository.addHourlyMedication(
                name = name,
                isUnlimited = isUnlimited,
                totalQuantity = totalQuantity,
                intervalHours = intervalHours,
                startAtMillis = startAtMillis,
                confirmPastDoses = confirmPastDoses,
                nowMillis = now
            )
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("داروی ساعتی و آلارم آن با موفقیت ثبت شد.")
        }
    }

    fun updateHourlyMedication(
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        isActive: Boolean
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            _todayEpochDay.value = JalaliCalendar.epochDayFromMillis(now)
            val cancelledIds = repository.updateHourlyMedication(
                medicationId = medicationId,
                name = name,
                isUnlimited = isUnlimited,
                totalQuantity = totalQuantity,
                remainingQuantity = remainingQuantity,
                intervalHours = intervalHours,
                startAtMillis = startAtMillis,
                isActive = isActive,
                nowMillis = now
            )
            ReminderScheduler.cancelHourlyAlarms(app, cancelledIds)
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("اطلاعات داروی ساعتی به‌روزرسانی شد.")
        }
    }

    fun toggleHourlyMedicationActive(medicationId: Long) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cancelledIds = repository.toggleHourlyMedicationActive(medicationId, now)
            ReminderScheduler.cancelHourlyAlarms(app, cancelledIds)
            ReminderScheduler.syncReminders(app, repository)
        }
    }

    fun deleteHourlyMedication(medicationId: Long) {
        viewModelScope.launch {
            val cancelledIds = repository.deleteHourlyMedication(medicationId)
            ReminderScheduler.cancelHourlyAlarms(app, cancelledIds)
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("داروی ساعتی و آلارم‌های آینده آن به‌طور کامل حذف شدند.")
        }
    }

    fun markHourlyDoseTaken(doseId: Long) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            _todayEpochDay.value = JalaliCalendar.epochDayFromMillis(now)
            val result = repository.markHourlyDoseTaken(doseId, nowMillis = now)
            if (result.changed) {
                ReminderScheduler.cancelHourlyAlarms(app, result.cancelledDoseIds)
                ReminderScheduler.syncReminders(app, repository)
                _uiMessage.tryEmit("مصرف نوبت ساعتی ثبت و آلارم آن متوقف شد.")
            }
        }
    }

    fun revertHourlyDoseToPending(doseId: Long) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val today = JalaliCalendar.epochDayFromMillis(now)
            _todayEpochDay.value = today
            val reverted = repository.revertHourlyDoseToPending(
                doseId = doseId,
                nowMillis = now,
                todayEpochDay = today
            )
            if (reverted) {
                ReminderScheduler.syncReminders(app, repository)
                _uiMessage.tryEmit("وضعیت نوبت ساعتی به حالت در انتظار بازگشت.")
            }
        }
    }

    fun correctHourlyDoseStatus(
        doseId: Long,
        hourlyMedicationId: Long?,
        scheduledAtMillis: Long,
        markAsTaken: Boolean
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val today = JalaliCalendar.epochDayFromMillis(now)
            val result = repository.correctHourlyDoseStatus(
                doseId = doseId,
                hourlyMedicationId = hourlyMedicationId,
                scheduledAtMillis = scheduledAtMillis,
                markAsTaken = markAsTaken,
                nowMillis = now,
                todayEpochDay = today
            )
            if (result.changed) {
                ReminderScheduler.cancelHourlyAlarms(app, result.cancelledDoseIds)
                ReminderScheduler.syncReminders(app, repository)
                _uiMessage.tryEmit("وضعیت نوبت ساعتی با موفقیت اصلاح شد.")
            }
        }
    }

    fun prevCalendarMonth() {
        val (y, m) = _selectedCalendarMonth.value
        _selectedCalendarMonth.value = JalaliCalendar.addMonths(y, m, -1)
    }

    fun nextCalendarMonth() {
        val (y, m) = _selectedCalendarMonth.value
        _selectedCalendarMonth.value = JalaliCalendar.addMonths(y, m, 1)
    }

    fun jumpCalendarToToday() {
        val today = JalaliCalendar.todayEpochDay()
        _todayEpochDay.value = today
        val j = JalaliCalendar.fromEpochDay(today)
        _selectedCalendarMonth.value = j.year to j.month
        _selectedCalendarEpochDay.value = today
    }

    fun selectCalendarDay(epochDay: Long) {
        _selectedCalendarEpochDay.value = epochDay
    }

    fun correctDoseStatus(
        doseId: Long,
        medicationId: Long?,
        scheduledEpochDay: Long,
        markAsTaken: Boolean
    ) {
        viewModelScope.launch {
            val today = JalaliCalendar.todayEpochDay()
            repository.correctDoseStatus(
                doseId = doseId,
                medicationId = medicationId,
                scheduledEpochDay = scheduledEpochDay,
                markAsTaken = markAsTaken,
                todayEpochDay = today
            )
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("وضعیت مصرف با موفقیت اصلاح شد.")
        }
    }

    // ==================== Calendar Health Events (Independent System) ====================

    fun saveHealthEvent(event: HealthEvent) {
        viewModelScope.launch {
            val isEdit = event.id > 0L
            val saved = repository.saveHealthEvent(event)
            if (settings.value.notificationsEnabled) {
                ReminderScheduler.scheduleEventAlarm(app, saved)
            } else {
                ReminderScheduler.cancelEventAlarm(app, saved.id)
            }
            _uiMessage.tryEmit(if (isEdit) "رویداد ویرایش شد." else "رویداد جدید در تقویم ثبت شد.")
        }
    }

    fun toggleHealthEventCompleted(eventId: Long, completed: Boolean? = null) {
        viewModelScope.launch {
            val updated = repository.toggleHealthEventCompleted(eventId, completed) ?: return@launch
            if (updated.isCompleted) {
                ReminderScheduler.cancelEventAlarm(app, updated.id)
                NotificationHelper.cancelHealthEventNotification(app, updated.id)
                _uiMessage.tryEmit("رویداد به‌عنوان انجام‌شده ثبت شد.")
            } else {
                if (settings.value.notificationsEnabled) {
                    ReminderScheduler.scheduleEventAlarm(app, updated)
                }
                _uiMessage.tryEmit("وضعیت رویداد به در انتظار بازگشت.")
            }
        }
    }

    fun deleteHealthEvent(eventId: Long) {
        viewModelScope.launch {
            ReminderScheduler.cancelEventAlarm(app, eventId)
            NotificationHelper.cancelHealthEventNotification(app, eventId)
            repository.deleteHealthEvent(eventId)
            _uiMessage.tryEmit("رویداد حذف شد.")
        }
    }

    fun updateReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateReminderTime(hour, minute)
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("ساعت اولین یادآوری روزانه ذخیره شد.")
        }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateNotificationsEnabled(enabled)
            ReminderScheduler.syncReminders(app, repository)
        }
    }

    fun updateSmartReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSmartReminderEnabled(enabled)
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit(
                if (enabled) "یادآور هوشمند فعال شد." else "یادآور هوشمند غیرفعال شد."
            )
        }
    }

    fun updateSmartReminderIntervalHours(hours: Int) {
        viewModelScope.launch {
            if (!settings.value.smartReminderEnabled) return@launch
            repository.updateSmartReminderIntervalHours(hours)
            ReminderScheduler.syncReminders(app, repository)
            _uiMessage.tryEmit("فاصله یادآور هوشمند روی هر ${hours.coerceIn(1, 8).toPersianString()} ساعت تنظیم شد.")
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        SettingsStartupSnapshot.saveAppearance(app, themeMode, settings.value.appFont)
        viewModelScope.launch {
            repository.updateThemeMode(themeMode)
        }
    }

    fun updateAppFont(appFont: AppFontFamily) {
        SettingsStartupSnapshot.saveAppearance(app, settings.value.themeMode, appFont)
        viewModelScope.launch {
            repository.updateAppFont(appFont)
        }
    }

    fun refreshNotificationAudioStatus() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val verification = NotificationSoundManager.verifyAndHealConfiguredSound(app, repository)
                if (verification.revertedFromTitle != null) {
                    NotificationSoundManager.recordFallbackNotice(app, verification.revertedFromTitle)
                }
            }
            refreshAudioStatusAndFallbackNotice()
        }
    }

    fun saveNotificationSound(selection: SoundSelection, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                NotificationSoundManager.applySoundSelection(app, repository, selection)
            }
            _soundFallbackNoticeTitle.value = null
            NotificationSoundManager.consumeFallbackNotice(app)
            _systemAudioStatus.value = withContext(Dispatchers.IO) {
                NotificationSoundManager.inspectSystemAudioStatus(app, result.settings)
            }
            if (result.channelBlockedInSystem) {
                _uiMessage.tryEmit("صدا ذخیره شد، اما کانال اعلان در تنظیمات گوشی مسدود است.")
            } else {
                _uiMessage.tryEmit("صدای اعلان‌ها با موفقیت ذخیره و اعمال شد.")
            }
            onSaved()
        }
    }

    fun sendTestSoundNotification() {
        viewModelScope.launch {
            val verification = withContext(Dispatchers.IO) {
                val res = NotificationSoundManager.verifyAndHealConfiguredSound(app, repository)
                if (res.revertedFromTitle != null) {
                    NotificationSoundManager.recordFallbackNotice(app, res.revertedFromTitle)
                }
                res
            }
            refreshAudioStatusAndFallbackNotice()
            if (!NotificationHelper.hasNotificationPermission(app)) {
                _uiMessage.tryEmit("برای دریافت اعلان آزمایشی ابتدا مجوز اعلان را فعال کنید.")
                return@launch
            }
            val posted = NotificationHelper.showTestSoundNotification(app, verification.settings)
            if (posted) {
                val status = _systemAudioStatus.value
                when {
                    status.anyChannelBlocked ->
                        _uiMessage.tryEmit("اعلان ارسال شد، اما کانال اعلان در تنظیمات اندروید مسدود است.")
                    status.isRingerSilentOrVibrate || status.isNotificationVolumeZero || status.isDoNotDisturbActive ->
                        _uiMessage.tryEmit("اعلان آزمایشی ارسال شد (توجه: صدای گوشی در حالت بی‌صدا یا کم است).")
                    else ->
                        _uiMessage.tryEmit("اعلان آزمایشی با صدای انتخاب‌شده ارسال شد.")
                }
            } else {
                _uiMessage.tryEmit("امکان ارسال اعلان آزمایشی وجود ندارد.")
            }
        }
    }

    fun dismissSoundFallbackNotice() {
        _soundFallbackNoticeTitle.value = null
    }

    fun emitUiMessage(message: String) {
        _uiMessage.tryEmit(message)
    }

    private suspend fun refreshAudioStatusAndFallbackNotice() {
        val currentSettings = repository.getSettings()
        _systemAudioStatus.value = withContext(Dispatchers.IO) {
            NotificationSoundManager.inspectSystemAudioStatus(app, currentSettings)
        }
        val noticeTitle = NotificationSoundManager.consumeFallbackNotice(app)
        if (noticeTitle != null) {
            _soundFallbackNoticeTitle.value = noticeTitle
            _uiMessage.tryEmit("فایل صوتی «$noticeTitle» در دسترس نبود؛ صدای اعلان به پیش‌فرض گوشی بازگشت.")
        }
    }

    // ==================== Offline Backup, Restore & Full Reset ====================

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val json = buildBackupJson()
                BackupManager.writeTextToUri(app, uri, json)
            }
            if (result.isSuccess) {
                _uiMessage.tryEmit("فایل پشتیبان با موفقیت ذخیره شد.")
            } else {
                _uiMessage.tryEmit("خطا در ذخیره فایل پشتیبان.")
            }
        }
    }

    fun prepareShareBackup(onUriReady: (Uri) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val json = buildBackupJson()
                val fileName = BackupManager.defaultBackupFileName()
                BackupManager.createShareableBackupUri(app, fileName, json)
            }
            result.onSuccess { uri ->
                onUriReady(uri)
            }.onFailure {
                _uiMessage.tryEmit("خطا در آماده‌سازی فایل برای اشتراک‌گذاری.")
            }
        }
    }

    fun inspectBackupFile(uri: Uri) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                val raw = BackupManager.readTextFromUri(app, uri)
                raw.fold(
                    onSuccess = { text -> BackupManager.parseAndValidate(text) },
                    onFailure = { err -> Result.failure(err) }
                )
            }
            parsed.onSuccess { snapshot ->
                _pendingRestoreSnapshot.value = snapshot
            }.onFailure { err ->
                _pendingRestoreSnapshot.value = null
                _uiMessage.tryEmit(err.message ?: "فایل پشتیبان معتبر نیست.")
            }
        }
    }

    fun dismissRestorePreview() {
        _pendingRestoreSnapshot.value = null
    }

    fun confirmRestoreBackup() {
        val snapshot = _pendingRestoreSnapshot.value ?: return
        _pendingRestoreSnapshot.value = null
        viewModelScope.launch {
            try {
                val oldEventIds = repository.getAllEvents().map { it.id }
                val oldHourlyDoseIds = repository.getAllHourlyDoseRecordsRaw().map { it.id }
                ReminderScheduler.cancelAllAlarms(app, oldEventIds, oldHourlyDoseIds)

                val today = JalaliCalendar.todayEpochDay()
                _todayEpochDay.value = today
                repository.replaceAllDataFromBackup(
                    medications = snapshot.medications,
                    doseRecords = snapshot.doseRecords,
                    healthEvents = snapshot.calendarEvents,
                    settings = snapshot.settings,
                    hourlyMedications = snapshot.hourlyMedications,
                    hourlyDoseRecords = snapshot.hourlyDoseRecords,
                    todayEpochDay = today
                )
                SettingsStartupSnapshot.saveAppearance(
                    app,
                    snapshot.settings.themeMode,
                    snapshot.settings.appFont
                )
                ReminderScheduler.syncReminders(app, repository)
                _uiMessage.tryEmit("اطلاعات پشتیبان با موفقیت بازیابی شد.")
            } catch (_: Exception) {
                _uiMessage.tryEmit("بازیابی انجام نشد؛ اطلاعات فعلی بدون تغییر باقی ماند.")
            }
        }
    }

    fun resetAllData(onCompleted: () -> Unit) {
        viewModelScope.launch {
            val oldEventIds = repository.getAllEvents().map { it.id }
            val oldHourlyDoseIds = repository.resetAllData()
            SettingsStartupSnapshot.resetToDefault(app)
            ReminderScheduler.cancelAllAlarms(app, oldEventIds, oldHourlyDoseIds)
            NotificationSoundManager.clearCachedCustomSounds(app)
            NotificationSoundManager.consumeFallbackNotice(app)
            NotificationSoundManager.ensureChannelsForSettings(app, repository.getSettings())
            refreshAudioStatusAndFallbackNotice()

            val today = JalaliCalendar.todayEpochDay()
            val j = JalaliCalendar.fromEpochDay(today)
            _todayEpochDay.value = today
            _selectedCalendarMonth.value = j.year to j.month
            _selectedCalendarEpochDay.value = today
            _promptNextReminderAfterTake.value = false
            _deepLinkEvent.value = null
            _pendingRestoreSnapshot.value = null
            _soundFallbackNoticeTitle.value = null

            _uiMessage.tryEmit("برنامه با موفقیت به حالت اولیه بازنشانی شد.")
            onCompleted()
        }
    }

    private suspend fun buildBackupJson(): String {
        val settings = repository.getSettingsRaw()
        val meds = repository.getAllMedicationsRaw()
        val doses = repository.getAllDoseRecordsRaw()
        val events = repository.getAllHealthEventsRaw()
        val hourlyMeds = repository.getAllHourlyMedicationsRaw()
        val hourlyDoses = repository.getAllHourlyDoseRecordsRaw()
        return BackupManager.serialize(
            settings = settings,
            medications = meds,
            doseRecords = doses,
            calendarEvents = events,
            hourlyMedications = hourlyMeds,
            hourlyDoseRecords = hourlyDoses
        )
    }
}
