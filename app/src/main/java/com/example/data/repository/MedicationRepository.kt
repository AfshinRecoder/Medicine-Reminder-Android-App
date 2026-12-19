package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.DoseRecordEntity
import com.example.data.local.HealthEventEntity
import com.example.data.local.HourlyDoseRecordEntity
import com.example.data.local.HourlyMedicationEntity
import com.example.data.local.MedicationEntity
import com.example.data.local.UserSettingsEntity
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.JalaliDate
import com.example.domain.model.AppFontFamily
import com.example.domain.model.DayScheduleSummary
import com.example.domain.model.DoseItem
import com.example.domain.model.DoseStatus
import com.example.domain.model.EventReminderOption
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.HistoryEntry
import com.example.domain.model.HistorySorter
import com.example.domain.model.HourlyDoseItem
import com.example.domain.model.HourlyMedication
import com.example.domain.model.Medication
import com.example.domain.model.MedicationScheduleCalculator
import com.example.domain.model.MissedPastDoseItem
import com.example.domain.model.NotificationSoundSource
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.Calendar

data class HourlyActionResult(
    val changed: Boolean,
    val cancelledDoseIds: List<Long> = emptyList()
)

class MedicationRepository(private val database: AppDatabase) {

    private val medicationDao = database.medicationDao()
    private val doseRecordDao = database.doseRecordDao()
    private val healthEventDao = database.healthEventDao()
    private val settingsDao = database.userSettingsDao()
    private val hourlyMedicationDao = database.hourlyMedicationDao()
    private val hourlyDoseRecordDao = database.hourlyDoseRecordDao()

    val medicationsFlow: Flow<List<Medication>> =
        medicationDao.observeAllMedications().map { list -> list.map { it.toDomain() } }

    val hourlyMedicationsFlow: Flow<List<HourlyMedication>> =
        hourlyMedicationDao.observeAllHourlyMedications().map { list -> list.map { it.toDomain() } }

    val settingsFlow: Flow<UserSettings> =
        settingsDao.observeSettings().map { it?.toDomain() ?: UserSettings() }

    val allEventsFlow: Flow<List<HealthEvent>> =
        healthEventDao.observeAllEvents().map { list -> list.map { it.toDomain() } }

    suspend fun getSettings(): UserSettings {
        return settingsDao.getSettings()?.toDomain() ?: UserSettings().also {
            settingsDao.upsertSettings(UserSettingsEntity.fromDomain(it))
        }
    }

    suspend fun updateReminderTime(hour: Int, minute: Int) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val today = JalaliCalendar.todayEpochDay()
            val resetLastNotified = if (cal.timeInMillis > System.currentTimeMillis()) {
                -1L
            } else {
                current.lastDailyNotificationEpochDay
            }
            val resetSmartChain = cal.timeInMillis > System.currentTimeMillis()
            settingsDao.upsertSettings(
                current.copy(
                    reminderHour = hour,
                    reminderMinute = minute,
                    lastDailyNotificationEpochDay = resetLastNotified,
                    smartReminderActiveEpochDay = if (resetSmartChain) -1L else current.smartReminderActiveEpochDay,
                    smartReminderNextTriggerMillis = if (resetSmartChain) 0L else current.smartReminderNextTriggerMillis,
                    smartReminderLastShownMillis = if (resetSmartChain) 0L else current.smartReminderLastShownMillis,
                    smartReminderAttemptCount = if (resetSmartChain) 0 else current.smartReminderAttemptCount
                )
            )
            val todayRecords = doseRecordDao.getRecordsForDay(today)
            todayRecords.filter { !it.isManual && it.medicationId != null && it.status == DoseStatus.PENDING }.forEach { record ->
                doseRecordDao.updateRecord(
                    record.copy(initialReminderHour = hour, initialReminderMinute = minute)
                )
            }
        }
    }

    suspend fun clearSnoozeForDay(epochDay: Long) {
        database.withTransaction {
            doseRecordDao.updatePendingSnoozeForDay(epochDay = epochDay, snoozeUntilMillis = null)
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            settingsDao.upsertSettings(current.copy(notificationsEnabled = enabled))
        }
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            settingsDao.upsertSettings(current.copy(themeMode = themeMode))
        }
    }

    suspend fun updateAppFont(appFont: AppFontFamily) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            settingsDao.upsertSettings(current.copy(appFont = appFont))
        }
    }

    suspend fun updateNotificationSound(
        source: NotificationSoundSource,
        uriString: String?,
        title: String,
        channelVersion: Int
    ) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            settingsDao.upsertSettings(
                current.copy(
                    notificationSoundSource = source,
                    notificationSoundUri = uriString,
                    notificationSoundTitle = title,
                    notificationChannelVersion = channelVersion.coerceAtLeast(1)
                )
            )
        }
    }

    suspend fun markDailyNotificationSent(epochDay: Long) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            settingsDao.upsertSettings(current.copy(lastDailyNotificationEpochDay = epochDay))
        }
    }

    suspend fun updateSmartReminderEnabled(enabled: Boolean) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            settingsDao.upsertSettings(
                if (enabled) {
                    current.copy(smartReminderEnabled = true)
                } else {
                    current.copy(
                        smartReminderEnabled = false,
                        smartReminderActiveEpochDay = -1L,
                        smartReminderNextTriggerMillis = 0L,
                        smartReminderLastShownMillis = 0L,
                        smartReminderAttemptCount = 0
                    )
                }
            )
        }
    }

    suspend fun updateSmartReminderIntervalHours(
        hours: Int,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay(),
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val safeHours = hours.coerceIn(1, 8)
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            if (!current.smartReminderEnabled) {
                return@withTransaction
            }
            val updatedNextTrigger = if (
                current.smartReminderActiveEpochDay == todayEpochDay &&
                current.smartReminderNextTriggerMillis > 0L
            ) {
                val base = if (current.smartReminderLastShownMillis > 0L) {
                    current.smartReminderLastShownMillis
                } else {
                    nowMillis
                }
                maxOf(nowMillis + 60_000L, base + safeHours * 3_600_000L)
            } else {
                current.smartReminderNextTriggerMillis
            }
            settingsDao.upsertSettings(
                current.copy(
                    smartReminderIntervalHours = safeHours,
                    smartReminderNextTriggerMillis = updatedNextTrigger
                )
            )
        }
    }

    suspend fun startSmartReminderChain(
        epochDay: Long,
        shownAtMillis: Long,
        nextTriggerMillis: Long
    ) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            if (!current.notificationsEnabled || !current.smartReminderEnabled) return@withTransaction
            settingsDao.upsertSettings(
                current.copy(
                    smartReminderActiveEpochDay = epochDay,
                    smartReminderLastShownMillis = shownAtMillis,
                    smartReminderNextTriggerMillis = nextTriggerMillis,
                    smartReminderAttemptCount = 0
                )
            )
        }
    }

    suspend fun advanceSmartReminderChain(
        epochDay: Long,
        firedAtMillis: Long,
        nextTriggerMillis: Long,
        attemptCount: Int
    ) {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            if (!current.notificationsEnabled || !current.smartReminderEnabled) return@withTransaction
            settingsDao.upsertSettings(
                current.copy(
                    smartReminderActiveEpochDay = epochDay,
                    smartReminderLastShownMillis = firedAtMillis,
                    smartReminderNextTriggerMillis = nextTriggerMillis,
                    smartReminderAttemptCount = attemptCount.coerceAtLeast(1)
                )
            )
        }
    }

    suspend fun clearSmartReminderChain() {
        database.withTransaction {
            val current = settingsDao.getSettings() ?: UserSettingsEntity()
            if (current.smartReminderActiveEpochDay != -1L ||
                current.smartReminderNextTriggerMillis != 0L ||
                current.smartReminderLastShownMillis != 0L ||
                current.smartReminderAttemptCount != 0
            ) {
                settingsDao.upsertSettings(
                    current.copy(
                        smartReminderActiveEpochDay = -1L,
                        smartReminderNextTriggerMillis = 0L,
                        smartReminderLastShownMillis = 0L,
                        smartReminderAttemptCount = 0
                    )
                )
            }
        }
    }

    suspend fun addMedication(
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        confirmPastDoses: Boolean,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ): Long {
        return database.withTransaction {
            val settings = settingsDao.getSettings() ?: UserSettingsEntity()
            val safeInterval = intervalDays.coerceAtLeast(1)
            val cleanName = name.trim()

            val preview = if (!isUnlimited && confirmPastDoses && startEpochDay < todayEpochDay) {
                MedicationScheduleCalculator.calculatePastPreview(
                    totalQuantity = totalQuantity,
                    intervalDays = safeInterval,
                    startEpochDay = startEpochDay,
                    todayEpochDay = todayEpochDay
                )
            } else {
                null
            }

            val initialRemaining = when {
                isUnlimited -> 0
                preview != null -> preview.remainingAfterPast
                else -> totalQuantity.coerceAtLeast(0)
            }
            val active = isUnlimited || initialRemaining > 0

            val medId = medicationDao.insertMedication(
                MedicationEntity(
                    name = cleanName,
                    isUnlimited = isUnlimited,
                    totalQuantity = if (isUnlimited) 0 else totalQuantity.coerceAtLeast(0),
                    remainingQuantity = initialRemaining,
                    intervalDays = safeInterval,
                    startEpochDay = startEpochDay,
                    isActive = active,
                    createdAtMillis = System.currentTimeMillis(),
                    createdEpochDay = todayEpochDay
                )
            )

            if (preview != null && preview.pastEpochDays.isNotEmpty()) {
                val pastRecords = preview.pastEpochDays.map { pastDay ->
                    DoseRecordEntity(
                        medicationId = medId,
                        medicationNameSnapshot = cleanName,
                        isManual = false,
                        doseQuantity = 1,
                        scheduledEpochDay = pastDay,
                        status = DoseStatus.TAKEN,
                        initialReminderHour = settings.reminderHour,
                        initialReminderMinute = settings.reminderMinute,
                        snoozeUntilMillis = null,
                        takenCount = 1,
                        takenAtMillis = System.currentTimeMillis(),
                        autoGeneratedPast = true
                    )
                }
                doseRecordDao.insertRecords(pastRecords)
            }

            ensureTodayDosesMaterializedInternal(todayEpochDay)
            medId
        }
    }

    suspend fun updateMedication(
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalDays: Int,
        startEpochDay: Long,
        isActive: Boolean,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ) {
        database.withTransaction {
            val existing = medicationDao.getMedicationById(medicationId) ?: return@withTransaction
            val cleanName = name.trim()
            val safeRemaining = if (isUnlimited) 0 else remainingQuantity.coerceIn(0, totalQuantity.coerceAtLeast(0))
            val effectiveActive = isActive && (isUnlimited || safeRemaining > 0)

            medicationDao.updateMedication(
                existing.copy(
                    name = cleanName,
                    isUnlimited = isUnlimited,
                    totalQuantity = if (isUnlimited) 0 else totalQuantity.coerceAtLeast(0),
                    remainingQuantity = safeRemaining,
                    intervalDays = intervalDays.coerceAtLeast(1),
                    startEpochDay = startEpochDay,
                    isActive = effectiveActive
                )
            )
            doseRecordDao.updatePendingNameForMedication(medicationId, cleanName)
            val allForMed = doseRecordDao.getAllPeriodicRecordsForMedication(medicationId)
            allForMed.filter { it.status != DoseStatus.TAKEN && it.scheduledEpochDay >= todayEpochDay }
                .forEach { doseRecordDao.deleteRecordById(it.id) }

            ensureTodayDosesMaterializedInternal(todayEpochDay)
        }
    }

    suspend fun toggleMedicationActive(
        medicationId: Long,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ) {
        database.withTransaction {
            val existing = medicationDao.getMedicationById(medicationId) ?: return@withTransaction
            val targetActive = !existing.isActive
            if (targetActive && !existing.isUnlimited && existing.remainingQuantity <= 0) {
                return@withTransaction
            }
            medicationDao.updateMedication(existing.copy(isActive = targetActive))
            if (!targetActive) {
                val allForMed = doseRecordDao.getAllPeriodicRecordsForMedication(medicationId)
                allForMed.filter { it.status == DoseStatus.PENDING && it.scheduledEpochDay >= todayEpochDay }
                    .forEach { doseRecordDao.deleteRecordById(it.id) }
            } else {
                ensureTodayDosesMaterializedInternal(todayEpochDay)
            }
        }
    }

    suspend fun deleteMedication(medicationId: Long) {
        database.withTransaction {
            doseRecordDao.deleteNonTakenRecordsForMedication(medicationId)
            doseRecordDao.detachTakenRecordsForMedication(medicationId)
            medicationDao.deleteMedicationById(medicationId)
        }
    }

    suspend fun ensureTodayDosesMaterialized(todayEpochDay: Long = JalaliCalendar.todayEpochDay()) {
        database.withTransaction {
            ensureTodayDosesMaterializedInternal(todayEpochDay)
        }
    }

    private suspend fun ensureTodayDosesMaterializedInternal(todayEpochDay: Long) {
        val settings = settingsDao.getSettings() ?: UserSettingsEntity().also {
            settingsDao.upsertSettings(it)
        }
        val activeMeds = medicationDao.getActiveMedications()
        val allRecords = doseRecordDao.getAllRecords().filter { !it.isManual && it.medicationId != null }

        val activeSnoozeForToday = allRecords
            .firstOrNull { it.scheduledEpochDay == todayEpochDay && it.status == DoseStatus.PENDING && it.snoozeUntilMillis != null }
            ?.snoozeUntilMillis

        for (medEntity in activeMeds) {
            val med = medEntity.toDomain()
            val medRecords = allRecords.filter { it.medicationId == med.id }
            val alreadyExistsToday = medRecords.any { it.scheduledEpochDay == todayEpochDay }
            if (alreadyExistsToday) continue

            val recordedFromToday = medRecords
                .filter { it.scheduledEpochDay >= todayEpochDay }
                .map { it.scheduledEpochDay }
                .toSet()

            val shouldScheduleToday = MedicationScheduleCalculator.isProjectedFutureOrTodayOccurrence(
                medication = med,
                targetEpochDay = todayEpochDay,
                todayEpochDay = todayEpochDay,
                recordedEpochDaysFromToday = recordedFromToday
            )

            if (shouldScheduleToday) {
                doseRecordDao.insertRecord(
                    DoseRecordEntity(
                        medicationId = med.id,
                        medicationNameSnapshot = med.name,
                        isManual = false,
                        doseQuantity = 1,
                        scheduledEpochDay = todayEpochDay,
                        status = DoseStatus.PENDING,
                        initialReminderHour = settings.reminderHour,
                        initialReminderMinute = settings.reminderMinute,
                        snoozeUntilMillis = activeSnoozeForToday,
                        takenCount = 0,
                        takenAtMillis = null
                    )
                )
            }
        }
    }

    /**
     * Atomically marks a dose as TAKEN and decrements limited medication inventory exactly once.
     */
    suspend fun markDoseTaken(doseId: Long): Boolean {
        return database.withTransaction {
            val record = doseRecordDao.getRecordById(doseId) ?: return@withTransaction false
            if (record.status == DoseStatus.TAKEN) {
                return@withTransaction false
            }

            doseRecordDao.updateRecord(
                record.copy(
                    status = DoseStatus.TAKEN,
                    takenCount = record.doseQuantity,
                    takenAtMillis = System.currentTimeMillis(),
                    snoozeUntilMillis = null,
                    missedPromptResolved = true
                )
            )

            if (!record.isManual && record.medicationId != null) {
                val med = medicationDao.getMedicationById(record.medicationId)
                if (med != null && !med.isUnlimited) {
                    val newRemaining = (med.remainingQuantity - 1).coerceAtLeast(0)
                    val newActive = if (newRemaining == 0) false else med.isActive
                    medicationDao.updateMedication(
                        med.copy(remainingQuantity = newRemaining, isActive = newActive)
                    )
                }
            }

            // Stopping Smart Reminder chain whenever the user records dose consumption for the active reminder day
            val currentSettings = settingsDao.getSettings()
            if (currentSettings != null &&
                currentSettings.smartReminderActiveEpochDay == record.scheduledEpochDay && (
                    currentSettings.smartReminderActiveEpochDay != -1L ||
                        currentSettings.smartReminderNextTriggerMillis != 0L
                )
            ) {
                settingsDao.upsertSettings(
                    currentSettings.copy(
                        smartReminderActiveEpochDay = -1L,
                        smartReminderNextTriggerMillis = 0L,
                        smartReminderLastShownMillis = 0L,
                        smartReminderAttemptCount = 0
                    )
                )
            }
            true
        }
    }

    /**
     * Atomically reverts a TAKEN dose back to PENDING (or MISSED if past date) and restores
     * 1 unit to limited periodic medication inventory. Strictly idempotent.
     */
    suspend fun revertDoseToPending(
        doseId: Long,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ): Boolean {
        return database.withTransaction {
            val record = doseRecordDao.getRecordById(doseId) ?: return@withTransaction false
            if (record.status != DoseStatus.TAKEN) {
                return@withTransaction false
            }

            val targetStatus = if (record.scheduledEpochDay < todayEpochDay) {
                DoseStatus.MISSED
            } else {
                DoseStatus.PENDING
            }

            doseRecordDao.updateRecord(
                record.copy(
                    status = targetStatus,
                    takenCount = 0,
                    takenAtMillis = null,
                    snoozeUntilMillis = null
                )
            )

            if (!record.isManual && record.medicationId != null) {
                val med = medicationDao.getMedicationById(record.medicationId)
                if (med != null && !med.isUnlimited) {
                    val newRemaining = (med.remainingQuantity + 1).coerceAtMost(med.totalQuantity)
                    val newActive = if (newRemaining > 0) true else med.isActive
                    medicationDao.updateMedication(
                        med.copy(remainingQuantity = newRemaining, isActive = newActive)
                    )
                }
            }

            // If reverted for today and daily reminder time is still in the future, allow re-notifying
            if (record.scheduledEpochDay == todayEpochDay) {
                val settings = settingsDao.getSettings()
                if (settings != null && settings.lastDailyNotificationEpochDay == todayEpochDay) {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, settings.reminderHour)
                        set(Calendar.MINUTE, settings.reminderMinute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (cal.timeInMillis > System.currentTimeMillis()) {
                        settingsDao.upsertSettings(settings.copy(lastDailyNotificationEpochDay = -1L))
                    }
                }
            }

            true
        }
    }

    suspend fun snoozePendingDosesForDay(
        epochDay: Long,
        snoozeHours: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val targetMillis = nowMillis + snoozeHours.coerceAtLeast(1) * 3_600_000L
        database.withTransaction {
            doseRecordDao.updatePendingSnoozeForDay(
                epochDay = epochDay,
                snoozeUntilMillis = targetMillis
            )
            // Selecting "بعداً یادآوری کن" stops any active Smart Reminder chain for that day
            val currentSettings = settingsDao.getSettings()
            if (currentSettings != null &&
                currentSettings.smartReminderActiveEpochDay == epochDay && (
                    currentSettings.smartReminderActiveEpochDay != -1L ||
                        currentSettings.smartReminderNextTriggerMillis != 0L
                )
            ) {
                settingsDao.upsertSettings(
                    currentSettings.copy(
                        smartReminderActiveEpochDay = -1L,
                        smartReminderNextTriggerMillis = 0L,
                        smartReminderLastShownMillis = 0L,
                        smartReminderAttemptCount = 0
                    )
                )
            }
        }
        return targetMillis
    }

    suspend fun resetAllData(): List<Long> {
        return database.withTransaction {
            val hourlyDoseIds = hourlyDoseRecordDao.getAllHourlyRecords().map { it.id }
            doseRecordDao.deleteAllRecords()
            medicationDao.deleteAllMedications()
            hourlyDoseRecordDao.deleteAllHourlyRecords()
            hourlyMedicationDao.deleteAllHourlyMedications()
            healthEventDao.deleteAllEvents()
            settingsDao.deleteAllSettings()
            settingsDao.upsertSettings(UserSettingsEntity())
            hourlyDoseIds
        }
    }

    suspend fun getAllMedicationsRaw(): List<MedicationEntity> = medicationDao.getAllMedications()
    suspend fun getAllDoseRecordsRaw(): List<DoseRecordEntity> =
        doseRecordDao.getAllRecords().filter { !it.isManual }
    suspend fun getAllHealthEventsRaw(): List<HealthEventEntity> = healthEventDao.getAllEvents()
    suspend fun getAllHourlyMedicationsRaw(): List<HourlyMedicationEntity> =
        hourlyMedicationDao.getAllHourlyMedications()
    suspend fun getAllHourlyDoseRecordsRaw(): List<HourlyDoseRecordEntity> =
        hourlyDoseRecordDao.getAllHourlyRecords()
    suspend fun getSettingsRaw(): UserSettingsEntity =
        settingsDao.getSettings() ?: UserSettingsEntity()

    suspend fun replaceAllDataFromBackup(
        medications: List<MedicationEntity>,
        doseRecords: List<DoseRecordEntity>,
        healthEvents: List<HealthEventEntity>,
        settings: UserSettingsEntity,
        hourlyMedications: List<HourlyMedicationEntity> = emptyList(),
        hourlyDoseRecords: List<HourlyDoseRecordEntity> = emptyList(),
        todayEpochDay: Long = JalaliCalendar.todayEpochDay(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<Long> {
        return database.withTransaction {
            val oldHourlyDoseIds = hourlyDoseRecordDao.getAllHourlyRecords().map { it.id }
            doseRecordDao.deleteAllRecords()
            medicationDao.deleteAllMedications()
            hourlyDoseRecordDao.deleteAllHourlyRecords()
            hourlyMedicationDao.deleteAllHourlyMedications()
            healthEventDao.deleteAllEvents()
            settingsDao.deleteAllSettings()

            settingsDao.upsertSettings(
                settings.copy(
                    id = 1,
                    smartReminderActiveEpochDay = -1L,
                    smartReminderNextTriggerMillis = 0L,
                    smartReminderLastShownMillis = 0L,
                    smartReminderAttemptCount = 0
                )
            )
            if (medications.isNotEmpty()) {
                medicationDao.insertMedications(medications)
            }
            if (doseRecords.isNotEmpty()) {
                doseRecordDao.insertRecords(doseRecords.map { it.copy(isManual = false) })
            }
            if (hourlyMedications.isNotEmpty()) {
                hourlyMedicationDao.insertHourlyMedications(hourlyMedications)
            }
            if (hourlyDoseRecords.isNotEmpty()) {
                hourlyDoseRecordDao.insertHourlyRecords(
                    hourlyDoseRecords.map { rec ->
                        rec.copy(
                            alarmAttemptCount = 0,
                            isRepeatActive = false,
                            nextAlarmTriggerMillis = if (rec.status == DoseStatus.PENDING) {
                                maxOf(rec.scheduledAtMillis, nowMillis + 60_000L)
                            } else {
                                0L
                            }
                        )
                    }
                )
            }
            if (healthEvents.isNotEmpty()) {
                val recomputedEvents = healthEvents.map { ev ->
                    val trigger = computeEventReminderMillis(
                        scheduledEpochDay = ev.scheduledEpochDay,
                        eventHour = ev.eventHour,
                        eventMinute = ev.eventMinute,
                        reminderOption = ev.reminderOption,
                        customHour = ev.customReminderHour,
                        customMinute = ev.customReminderMinute
                    )
                    ev.copy(reminderTriggerMillis = trigger)
                }
                healthEventDao.insertEvents(recomputedEvents)
            }
            ensureTodayDosesMaterializedInternal(todayEpochDay)
            syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
            oldHourlyDoseIds
        }
    }

    suspend fun correctDoseStatus(
        doseId: Long,
        medicationId: Long?,
        scheduledEpochDay: Long,
        markAsTaken: Boolean,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ) {
        database.withTransaction {
            val settings = settingsDao.getSettings() ?: UserSettingsEntity()
            val existing = if (doseId > 0L) {
                doseRecordDao.getRecordById(doseId)
            } else if (medicationId != null) {
                doseRecordDao.getPeriodicRecord(medicationId, scheduledEpochDay)
            } else null

            if (existing != null) {
                if (existing.medicationId == null) return@withTransaction
                val wasTaken = existing.status == DoseStatus.TAKEN
                if (wasTaken == markAsTaken) return@withTransaction

                val targetStatus = when {
                    markAsTaken -> DoseStatus.TAKEN
                    scheduledEpochDay < todayEpochDay -> DoseStatus.MISSED
                    else -> DoseStatus.PENDING
                }

                doseRecordDao.updateRecord(
                    existing.copy(
                        status = targetStatus,
                        takenCount = if (markAsTaken) existing.doseQuantity else 0,
                        takenAtMillis = if (markAsTaken) System.currentTimeMillis() else null,
                        snoozeUntilMillis = null,
                        missedPromptResolved = true
                    )
                )

                if (!existing.isManual) {
                    val med = medicationDao.getMedicationById(existing.medicationId)
                    if (med != null && !med.isUnlimited) {
                        val delta = if (markAsTaken) -1 else +1
                        val newRemaining = (med.remainingQuantity + delta).coerceIn(0, med.totalQuantity)
                        val newActive = when {
                            newRemaining == 0 -> false
                            !markAsTaken && newRemaining > 0 -> true
                            else -> med.isActive
                        }
                        medicationDao.updateMedication(
                            med.copy(remainingQuantity = newRemaining, isActive = newActive)
                        )
                    }
                }
            } else if (medicationId != null && markAsTaken) {
                val med = medicationDao.getMedicationById(medicationId) ?: return@withTransaction
                if (!med.isUnlimited && med.remainingQuantity <= 0) return@withTransaction

                doseRecordDao.insertRecord(
                    DoseRecordEntity(
                        medicationId = med.id,
                        medicationNameSnapshot = med.name,
                        isManual = false,
                        doseQuantity = 1,
                        scheduledEpochDay = scheduledEpochDay,
                        status = DoseStatus.TAKEN,
                        initialReminderHour = settings.reminderHour,
                        initialReminderMinute = settings.reminderMinute,
                        snoozeUntilMillis = null,
                        takenCount = 1,
                        takenAtMillis = System.currentTimeMillis(),
                        missedPromptResolved = true
                    )
                )
                if (!med.isUnlimited) {
                    val newRemaining = (med.remainingQuantity - 1).coerceAtLeast(0)
                    medicationDao.updateMedication(
                        med.copy(
                            remainingQuantity = newRemaining,
                            isActive = if (newRemaining == 0) false else med.isActive
                        )
                    )
                }
            }
        }
    }

    // ==================== Health Events CRUD ====================

    suspend fun saveHealthEvent(event: HealthEvent): HealthEvent {
        val triggerMillis = computeEventReminderMillis(
            scheduledEpochDay = event.scheduledEpochDay,
            eventHour = event.eventHour,
            eventMinute = event.eventMinute,
            reminderOption = event.reminderOption,
            customHour = event.customReminderHour,
            customMinute = event.customReminderMinute
        )
        val normalized = event.copy(
            title = event.title.trim(),
            location = event.location.trim(),
            notes = event.notes.trim(),
            reminderTriggerMillis = triggerMillis
        )
        return database.withTransaction {
            val entity = HealthEventEntity.fromDomain(normalized)
            if (entity.id == 0L) {
                val newId = healthEventDao.insertEvent(entity)
                normalized.copy(id = newId)
            } else {
                healthEventDao.updateEvent(entity)
                normalized
            }
        }
    }

    suspend fun toggleHealthEventCompleted(eventId: Long, completed: Boolean? = null): HealthEvent? {
        return database.withTransaction {
            val entity = healthEventDao.getEventById(eventId) ?: return@withTransaction null
            val targetCompleted = completed ?: !entity.isCompleted
            val updated = entity.copy(
                isCompleted = targetCompleted,
                completedAtMillis = if (targetCompleted) System.currentTimeMillis() else null
            )
            healthEventDao.updateEvent(updated)
            updated.toDomain()
        }
    }

    suspend fun deleteHealthEvent(eventId: Long) {
        database.withTransaction {
            healthEventDao.deleteEventById(eventId)
        }
    }

    suspend fun getHealthEventById(eventId: Long): HealthEvent? {
        return healthEventDao.getEventById(eventId)?.toDomain()
    }

    suspend fun getUpcomingUncompletedEvents(afterMillis: Long): List<HealthEvent> {
        return healthEventDao.getUpcomingUncompletedEvents(afterMillis).map { it.toDomain() }
    }

    suspend fun getAllEvents(): List<HealthEvent> {
        return healthEventDao.getAllEvents().map { it.toDomain() }
    }

    fun observeEventsForDay(epochDayFlow: Flow<Long>): Flow<List<HealthEvent>> {
        return combine(epochDayFlow, allEventsFlow) { day, events ->
            events.filter { it.scheduledEpochDay == day }
                .sortedWith(compareBy<HealthEvent> { it.isCompleted }.thenBy { it.eventHour }.thenBy { it.eventMinute })
        }
    }

    // ==================== Queries & Projections ====================

    fun observeTodayDoses(todayEpochDay: Long): Flow<List<DoseItem>> {
        return combine(
            medicationDao.observeAllMedications(),
            doseRecordDao.observeRecordsForDay(todayEpochDay),
            settingsFlow
        ) { meds, records, settings ->
            val medMap = meds.associateBy { it.id }
            records.mapNotNull { rec ->
                if (rec.isManual) return@mapNotNull null
                val med = rec.medicationId?.let { medMap[it] } ?: return@mapNotNull null
                DoseItem(
                    id = rec.id,
                    medicationId = med.id,
                    medicationName = med.name,
                    isManual = false,
                    isUnlimited = med.isUnlimited,
                    remainingQuantity = med.remainingQuantity,
                    doseQuantity = rec.doseQuantity,
                    scheduledEpochDay = rec.scheduledEpochDay,
                    status = rec.status,
                    reminderHour = rec.initialReminderHour.takeIf { it in 0..23 } ?: settings.reminderHour,
                    reminderMinute = rec.initialReminderMinute.takeIf { it in 0..59 } ?: settings.reminderMinute,
                    snoozeUntilMillis = rec.snoozeUntilMillis,
                    takenCount = rec.takenCount,
                    takenAtMillis = rec.takenAtMillis,
                    notes = rec.notes
                )
            }
        }
    }

    fun observeUnresolvedMissedPastDoses(todayEpochDay: Long): Flow<List<MissedPastDoseItem>> {
        return combine(
            medicationDao.observeAllMedications(),
            doseRecordDao.observeAllRecords(),
            settingsFlow
        ) { meds, records, settings ->
            val items = mutableListOf<MissedPastDoseItem>()
            val lookbackFloor = todayEpochDay - 30L
            for (medEntity in meds) {
                if (!medEntity.isActive) continue
                if (!medEntity.isUnlimited && medEntity.remainingQuantity <= 0) continue

                val med = medEntity.toDomain()
                val safeInterval = med.intervalDays.coerceAtLeast(1)
                val medRecords = records.filter {
                    !it.isManual && it.medicationId == med.id && it.scheduledEpochDay < todayEpochDay
                }
                val recordsByDay = medRecords.groupBy { it.scheduledEpochDay }

                // 1) Stored past non-taken records that haven't been resolved yet
                for ((day, dayRecs) in recordsByDay) {
                    if (dayRecs.any { it.status == DoseStatus.TAKEN || it.missedPromptResolved }) continue
                    val rec = dayRecs.first()
                    items.add(
                        MissedPastDoseItem(
                            doseRecordId = rec.id,
                            medicationId = med.id,
                            medicationName = med.name,
                            scheduledEpochDay = day,
                            intervalDays = safeInterval,
                            isUnlimited = med.isUnlimited,
                            remainingQuantity = med.remainingQuantity,
                            totalQuantity = med.totalQuantity,
                            reminderHour = rec.initialReminderHour.takeIf { it in 0..23 } ?: settings.reminderHour,
                            reminderMinute = rec.initialReminderMinute.takeIf { it in 0..59 } ?: settings.reminderMinute
                        )
                    )
                }

                // 2) Unmaterialized past scheduled occurrences since creation/start
                val pastFloor = maxOf(med.startEpochDay, medEntity.createdEpochDay, lookbackFloor)
                var day = MedicationScheduleCalculator.firstOccurrenceOnOrAfter(
                    startEpochDay = med.startEpochDay,
                    intervalDays = safeInterval,
                    minEpochDay = pastFloor
                )
                while (day < todayEpochDay) {
                    if (!recordsByDay.containsKey(day)) {
                        items.add(
                            MissedPastDoseItem(
                                doseRecordId = 0L,
                                medicationId = med.id,
                                medicationName = med.name,
                                scheduledEpochDay = day,
                                intervalDays = safeInterval,
                                isUnlimited = med.isUnlimited,
                                remainingQuantity = med.remainingQuantity,
                                totalQuantity = med.totalQuantity,
                                reminderHour = settings.reminderHour,
                                reminderMinute = settings.reminderMinute
                            )
                        )
                    }
                    day += safeInterval
                }
            }
            items.sortedWith(
                compareByDescending<MissedPastDoseItem> { it.scheduledEpochDay }
                    .thenBy { it.medicationName }
            )
        }
    }

    /**
     * Option 1: "امروز مصرفش می‌کنم"
     * Keeps past missed occurrences accurately recorded as MISSED (never auto-TAKEN, no inventory deduction),
     * marks them resolved so they stop prompting, and shifts the medication schedule to start from today.
     */
    suspend fun takeMissedMedicationToday(
        medicationId: Long,
        scheduledEpochDay: Long,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ) {
        database.withTransaction {
            val medEntity = medicationDao.getMedicationById(medicationId) ?: return@withTransaction
            val settings = settingsDao.getSettings() ?: UserSettingsEntity()
            val safeInterval = medEntity.intervalDays.coerceAtLeast(1)
            val allMedRecords = doseRecordDao.getAllPeriodicRecordsForMedication(medicationId)

            // Mark all unresolved stored past non-TAKEN records for this med as resolved MISSED
            allMedRecords
                .filter { it.scheduledEpochDay < todayEpochDay && it.status != DoseStatus.TAKEN }
                .forEach { rec ->
                    if (!rec.missedPromptResolved || rec.status != DoseStatus.MISSED || rec.snoozeUntilMillis != null) {
                        doseRecordDao.updateRecord(
                            rec.copy(
                                status = DoseStatus.MISSED,
                                snoozeUntilMillis = null,
                                missedPromptResolved = true
                            )
                        )
                    }
                }

            // Persist unmaterialized past missed days (including target scheduledEpochDay) as resolved MISSED
            // before shifting startEpochDay so History remains 100% accurate and no duplicates are created.
            val pastFloor = maxOf(medEntity.startEpochDay, medEntity.createdEpochDay, todayEpochDay - 30L)
            var cursor = MedicationScheduleCalculator.firstOccurrenceOnOrAfter(
                startEpochDay = medEntity.startEpochDay,
                intervalDays = safeInterval,
                minEpochDay = pastFloor
            )
            val daysToResolve = mutableSetOf<Long>()
            while (cursor < todayEpochDay) {
                daysToResolve.add(cursor)
                cursor += safeInterval
            }
            if (scheduledEpochDay < todayEpochDay) {
                daysToResolve.add(scheduledEpochDay)
            }
            for (day in daysToResolve) {
                val existing = doseRecordDao.getPeriodicRecord(medicationId, day)
                if (existing == null) {
                    doseRecordDao.insertRecord(
                        DoseRecordEntity(
                            medicationId = medicationId,
                            medicationNameSnapshot = medEntity.name,
                            isManual = false,
                            doseQuantity = 1,
                            scheduledEpochDay = day,
                            status = DoseStatus.MISSED,
                            initialReminderHour = settings.reminderHour,
                            initialReminderMinute = settings.reminderMinute,
                            snoozeUntilMillis = null,
                            takenCount = 0,
                            takenAtMillis = null,
                            autoGeneratedPast = false,
                            missedPromptResolved = true
                        )
                    )
                }
            }

            // Remove any non-TAKEN future records strictly after today so the shifted cadence is clean
            allMedRecords
                .filter { it.scheduledEpochDay > todayEpochDay && it.status != DoseStatus.TAKEN }
                .forEach { doseRecordDao.deleteRecordById(it.id) }

            // Shift startEpochDay to today (leaving remainingQuantity & createdEpochDay untouched)
            medicationDao.updateMedication(medEntity.copy(startEpochDay = todayEpochDay))

            // Ensure today has a PENDING record if not already present (never auto-marked TAKEN)
            ensureTodayDosesMaterializedInternal(todayEpochDay)
        }
    }

    /**
     * Option 2: "قبلاً مصرف کرده‌ام اما ثبت نکرده‌ام"
     * Idempotently marks the past occurrence as TAKEN, updates inventory cleanly once,
     * and leaves the existing periodic schedule untouched.
     */
    suspend fun recordMissedMedicationAlreadyTaken(
        medicationId: Long,
        scheduledEpochDay: Long,
        todayEpochDay: Long = JalaliCalendar.todayEpochDay()
    ) {
        database.withTransaction {
            val medEntity = medicationDao.getMedicationById(medicationId) ?: return@withTransaction
            val settings = settingsDao.getSettings() ?: UserSettingsEntity()
            val existing = doseRecordDao.getPeriodicRecord(medicationId, scheduledEpochDay)

            if (existing != null) {
                if (existing.status == DoseStatus.TAKEN) {
                    if (!existing.missedPromptResolved) {
                        doseRecordDao.updateRecord(existing.copy(missedPromptResolved = true))
                    }
                    return@withTransaction
                }
                doseRecordDao.updateRecord(
                    existing.copy(
                        status = DoseStatus.TAKEN,
                        takenCount = existing.doseQuantity,
                        takenAtMillis = System.currentTimeMillis(),
                        snoozeUntilMillis = null,
                        missedPromptResolved = true
                    )
                )
            } else {
                doseRecordDao.insertRecord(
                    DoseRecordEntity(
                        medicationId = medicationId,
                        medicationNameSnapshot = medEntity.name,
                        isManual = false,
                        doseQuantity = 1,
                        scheduledEpochDay = scheduledEpochDay,
                        status = DoseStatus.TAKEN,
                        initialReminderHour = settings.reminderHour,
                        initialReminderMinute = settings.reminderMinute,
                        snoozeUntilMillis = null,
                        takenCount = 1,
                        takenAtMillis = System.currentTimeMillis(),
                        autoGeneratedPast = false,
                        missedPromptResolved = true
                    )
                )
            }

            if (!medEntity.isUnlimited) {
                val newRemaining = (medEntity.remainingQuantity - 1).coerceAtLeast(0)
                val newActive = if (newRemaining == 0) false else medEntity.isActive
                medicationDao.updateMedication(
                    medEntity.copy(remainingQuantity = newRemaining, isActive = newActive)
                )
                if (newRemaining == 0) {
                    val allMedRecords = doseRecordDao.getAllPeriodicRecordsForMedication(medicationId)
                    allMedRecords
                        .filter { it.scheduledEpochDay >= todayEpochDay && it.status != DoseStatus.TAKEN }
                        .forEach { doseRecordDao.deleteRecordById(it.id) }
                }
            }
        }
    }

    /**
     * Option 3: "طبق برنامه قبلی ادامه پیدا کند"
     * Marks the past missed dose prompt as resolved (staying MISSED in History & Calendar),
     * without changing schedule, startEpochDay, interval, or inventory.
     */
    suspend fun continuePreviousScheduleForMissed(
        medicationId: Long,
        scheduledEpochDay: Long
    ) {
        database.withTransaction {
            val medEntity = medicationDao.getMedicationById(medicationId) ?: return@withTransaction
            val settings = settingsDao.getSettings() ?: UserSettingsEntity()
            val existing = doseRecordDao.getPeriodicRecord(medicationId, scheduledEpochDay)

            if (existing != null) {
                if (existing.status == DoseStatus.TAKEN) {
                    if (!existing.missedPromptResolved) {
                        doseRecordDao.updateRecord(existing.copy(missedPromptResolved = true))
                    }
                    return@withTransaction
                }
                doseRecordDao.updateRecord(
                    existing.copy(
                        status = DoseStatus.MISSED,
                        snoozeUntilMillis = null,
                        missedPromptResolved = true
                    )
                )
            } else {
                doseRecordDao.insertRecord(
                    DoseRecordEntity(
                        medicationId = medicationId,
                        medicationNameSnapshot = medEntity.name,
                        isManual = false,
                        doseQuantity = 1,
                        scheduledEpochDay = scheduledEpochDay,
                        status = DoseStatus.MISSED,
                        initialReminderHour = settings.reminderHour,
                        initialReminderMinute = settings.reminderMinute,
                        snoozeUntilMillis = null,
                        takenCount = 0,
                        takenAtMillis = null,
                        autoGeneratedPast = false,
                        missedPromptResolved = true
                    )
                )
            }
        }
    }

    suspend fun getPendingDosesForDay(epochDay: Long): List<DoseItem> {
        val meds = medicationDao.getAllMedications().associateBy { it.id }
        val records = doseRecordDao.getRecordsForDay(epochDay)
        val settings = getSettings()
        return records
            .filter { !it.isManual && it.status == DoseStatus.PENDING && it.medicationId != null && meds.containsKey(it.medicationId) }
            .mapNotNull { rec ->
                val med = rec.medicationId?.let { meds[it] } ?: return@mapNotNull null
                DoseItem(
                    id = rec.id,
                    medicationId = med.id,
                    medicationName = med.name,
                    isManual = false,
                    isUnlimited = med.isUnlimited,
                    remainingQuantity = med.remainingQuantity,
                    doseQuantity = rec.doseQuantity,
                    scheduledEpochDay = rec.scheduledEpochDay,
                    status = rec.status,
                    reminderHour = rec.initialReminderHour.takeIf { it in 0..23 } ?: settings.reminderHour,
                    reminderMinute = rec.initialReminderMinute.takeIf { it in 0..59 } ?: settings.reminderMinute,
                    snoozeUntilMillis = rec.snoozeUntilMillis,
                    takenCount = rec.takenCount,
                    takenAtMillis = rec.takenAtMillis,
                    notes = rec.notes
                )
            }
    }

    suspend fun hasScheduledDosesOnDay(epochDay: Long, todayEpochDay: Long): Boolean {
        val meds = medicationDao.getAllMedications().associateBy { it.id }
        val records = doseRecordDao.getRecordsForDay(epochDay)
        if (records.any { !it.isManual && it.status == DoseStatus.PENDING && it.medicationId != null && meds.containsKey(it.medicationId) }) {
            return true
        }
        val activeMeds = medicationDao.getActiveMedications()
        val allRecords = doseRecordDao.getAllRecords().filter { !it.isManual && it.medicationId != null }
        for (medEntity in activeMeds) {
            val med = medEntity.toDomain()
            val medRecords = allRecords.filter { it.medicationId == med.id }
            if (medRecords.any { it.scheduledEpochDay == epochDay }) {
                if (medRecords.any { it.scheduledEpochDay == epochDay && it.status == DoseStatus.PENDING }) {
                    return true
                }
                continue
            }
            val recordedFromToday = medRecords
                .filter { it.scheduledEpochDay >= todayEpochDay }
                .map { it.scheduledEpochDay }
                .toSet()
            if (MedicationScheduleCalculator.isProjectedFutureOrTodayOccurrence(
                    medication = med,
                    targetEpochDay = epochDay,
                    todayEpochDay = todayEpochDay,
                    recordedEpochDaysFromToday = recordedFromToday
                )
            ) {
                return true
            }
        }
        return false
    }

    fun observeCombinedDayDoses(
        epochDayFlow: Flow<Long>,
        todayEpochDay: Long
    ): Flow<List<DoseItem>> {
        return combine(
            epochDayFlow,
            medicationDao.observeAllMedications(),
            doseRecordDao.observeAllRecords(),
            settingsFlow
        ) { targetDay, meds, records, settings ->
            buildDosesForDay(targetDay, todayEpochDay, meds, records, settings)
        }
    }

    fun observeMonthSummaries(
        yearMonthFlow: Flow<Pair<Int, Int>>,
        todayEpochDay: Long,
        nowMillisProvider: () -> Long = { System.currentTimeMillis() }
    ): Flow<Map<Long, DayScheduleSummary>> {
        return combine(
            yearMonthFlow,
            medicationDao.observeAllMedications(),
            doseRecordDao.observeAllRecords(),
            hourlyMedicationDao.observeAllHourlyMedications(),
            hourlyDoseRecordDao.observeAllHourlyRecords(),
            healthEventDao.observeAllEvents(),
            settingsFlow
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val (year, month) = values[0] as Pair<Int, Int>
            @Suppress("UNCHECKED_CAST")
            val meds = values[1] as List<MedicationEntity>
            @Suppress("UNCHECKED_CAST")
            val records = values[2] as List<DoseRecordEntity>
            @Suppress("UNCHECKED_CAST")
            val hourlyMeds = values[3] as List<HourlyMedicationEntity>
            @Suppress("UNCHECKED_CAST")
            val hourlyRecords = values[4] as List<HourlyDoseRecordEntity>
            @Suppress("UNCHECKED_CAST")
            val events = values[5] as List<HealthEventEntity>
            val settings = values[6] as UserSettings

            val daysCount = JalaliCalendar.daysInMonth(year, month)
            val startDay = JalaliCalendar.toEpochDay(JalaliDate(year, month, 1))
            val endDay = startDay + daysCount - 1
            buildRangeSummaries(
                startDay = startDay,
                endDay = endDay,
                todayEpochDay = todayEpochDay,
                meds = meds,
                records = records,
                hourlyMeds = hourlyMeds,
                hourlyRecords = hourlyRecords,
                events = events,
                settings = settings,
                nowMillis = nowMillisProvider()
            )
        }
    }

    fun observeHistoryEntries(
        todayEpochDay: Long,
        nowMillisProvider: () -> Long = { System.currentTimeMillis() }
    ): Flow<List<HistoryEntry>> {
        return combine(
            medicationDao.observeAllMedications(),
            doseRecordDao.observeAllRecords(),
            hourlyMedicationDao.observeAllHourlyMedications(),
            hourlyDoseRecordDao.observeAllHourlyRecords(),
            healthEventDao.observeAllEvents(),
            settingsFlow
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val meds = values[0] as List<MedicationEntity>
            @Suppress("UNCHECKED_CAST")
            val records = values[1] as List<DoseRecordEntity>
            @Suppress("UNCHECKED_CAST")
            val hourlyMeds = values[2] as List<HourlyMedicationEntity>
            @Suppress("UNCHECKED_CAST")
            val hourlyRecords = values[3] as List<HourlyDoseRecordEntity>
            @Suppress("UNCHECKED_CAST")
            val events = values[4] as List<HealthEventEntity>
            val settings = values[5] as UserSettings
            val nowMillis = nowMillisProvider()

            val doseItems = buildHistoryDoseItems(todayEpochDay, meds, records, settings)
            val hourlyDoseItems = buildHistoryHourlyDoseItems(todayEpochDay, nowMillis, hourlyMeds, hourlyRecords)
            val entries = mutableListOf<HistoryEntry>()
            doseItems.forEach { entries.add(HistoryEntry.DoseEntry(it)) }
            hourlyDoseItems.forEach { entries.add(HistoryEntry.HourlyDoseEntry(it)) }
            events.forEach { entity ->
                val event = entity.toDomain()
                val status = when {
                    event.isCompleted -> DoseStatus.TAKEN
                    event.scheduledEpochDay < todayEpochDay -> DoseStatus.MISSED
                    event.scheduledEpochDay == todayEpochDay -> DoseStatus.PENDING
                    else -> DoseStatus.SCHEDULED
                }
                entries.add(HistoryEntry.EventEntry(event, status))
            }
            HistorySorter.sortEntries(
                entries = entries,
                todayEpochDay = todayEpochDay,
                statusFilter = null
            )
        }
    }

    private fun buildHistoryDoseItems(
        todayEpochDay: Long,
        meds: List<MedicationEntity>,
        records: List<DoseRecordEntity>,
        settings: UserSettings
    ): List<DoseItem> {
        val rangeStart = minOf(
            todayEpochDay - 365,
            records.minOfOrNull { it.scheduledEpochDay } ?: (todayEpochDay - 30),
            meds.minOfOrNull { it.startEpochDay } ?: (todayEpochDay - 30)
        )
        val rangeEnd = todayEpochDay + 180
        val medMap = meds.associateBy { it.id }
        val result = mutableListOf<DoseItem>()

        val storedKeys = HashSet<Pair<Long, Long>>()
        for (rec in records) {
            if (rec.isManual) continue
            val med = rec.medicationId?.let { medMap[it] }
            // For deleted medications, only real past/completed TAKEN records are preserved in History
            if (med == null && rec.status != DoseStatus.TAKEN) continue

            if (med != null) {
                storedKeys.add(med.id to rec.scheduledEpochDay)
            }
            val displayStatus = when {
                rec.status == DoseStatus.TAKEN -> DoseStatus.TAKEN
                rec.scheduledEpochDay < todayEpochDay -> DoseStatus.MISSED
                rec.scheduledEpochDay == todayEpochDay -> DoseStatus.PENDING
                else -> DoseStatus.SCHEDULED
            }
            result.add(
                DoseItem(
                    id = rec.id,
                    medicationId = med?.id,
                    medicationName = med?.name ?: rec.medicationNameSnapshot,
                    isManual = false,
                    isUnlimited = med?.isUnlimited ?: true,
                    remainingQuantity = med?.remainingQuantity ?: 0,
                    doseQuantity = rec.doseQuantity,
                    scheduledEpochDay = rec.scheduledEpochDay,
                    status = displayStatus,
                    reminderHour = rec.initialReminderHour.takeIf { it in 0..23 } ?: settings.reminderHour,
                    reminderMinute = rec.initialReminderMinute.takeIf { it in 0..59 } ?: settings.reminderMinute,
                    snoozeUntilMillis = rec.snoozeUntilMillis,
                    takenCount = rec.takenCount,
                    takenAtMillis = rec.takenAtMillis,
                    notes = rec.notes
                )
            )
        }

        for (medEntity in meds) {
            val med = medEntity.toDomain()
            val medRecords = records.filter { !it.isManual && it.medicationId == med.id }
            val recordedFromToday = medRecords
                .filter { it.scheduledEpochDay >= todayEpochDay }
                .map { it.scheduledEpochDay }
                .toSet()

            if (med.isActive) {
                val pastFloor = maxOf(med.startEpochDay, medEntity.createdEpochDay, rangeStart)
                var day = MedicationScheduleCalculator.firstOccurrenceOnOrAfter(
                    startEpochDay = med.startEpochDay,
                    intervalDays = med.intervalDays,
                    minEpochDay = pastFloor
                )
                while (day < todayEpochDay) {
                    if ((med.id to day) !in storedKeys) {
                        result.add(
                            DoseItem(
                                id = 0L,
                                medicationId = med.id,
                                medicationName = med.name,
                                isManual = false,
                                isUnlimited = med.isUnlimited,
                                remainingQuantity = med.remainingQuantity,
                                doseQuantity = 1,
                                scheduledEpochDay = day,
                                status = DoseStatus.MISSED,
                                reminderHour = settings.reminderHour,
                                reminderMinute = settings.reminderMinute,
                                snoozeUntilMillis = null,
                                takenCount = 0,
                                takenAtMillis = null
                            )
                        )
                    }
                    day += med.intervalDays.coerceAtLeast(1)
                }
            }

            val futureDays = MedicationScheduleCalculator.projectedOccurrencesInRange(
                medication = med,
                rangeStartEpochDay = todayEpochDay,
                rangeEndEpochDay = rangeEnd,
                todayEpochDay = todayEpochDay,
                recordedEpochDaysFromToday = recordedFromToday
            )
            for (futureDay in futureDays) {
                if ((med.id to futureDay) !in storedKeys) {
                    result.add(
                        DoseItem(
                            id = 0L,
                            medicationId = med.id,
                            medicationName = med.name,
                            isManual = false,
                            isUnlimited = med.isUnlimited,
                            remainingQuantity = med.remainingQuantity,
                            doseQuantity = 1,
                            scheduledEpochDay = futureDay,
                            status = if (futureDay == todayEpochDay) DoseStatus.PENDING else DoseStatus.SCHEDULED,
                            reminderHour = settings.reminderHour,
                            reminderMinute = settings.reminderMinute,
                            snoozeUntilMillis = null,
                            takenCount = 0,
                            takenAtMillis = null
                        )
                    )
                }
            }
        }
        return result
    }

    private fun buildDosesForDay(
        targetDay: Long,
        todayEpochDay: Long,
        meds: List<MedicationEntity>,
        records: List<DoseRecordEntity>,
        settings: UserSettings
    ): List<DoseItem> {
        val medMap = meds.associateBy { it.id }
        val dayRecords = records.filter { !it.isManual && it.scheduledEpochDay == targetDay }
        val result = mutableListOf<DoseItem>()
        val storedPeriodicMedIds = HashSet<Long>()

        for (rec in dayRecords) {
            val med = rec.medicationId?.let { medMap[it] }
            // Deleted medications must NEVER appear on today or future days in Calendar,
            // and never show un-taken rows on past days either.
            if (med == null) {
                if (targetDay >= todayEpochDay || rec.status != DoseStatus.TAKEN) {
                    continue
                }
            }
            if (med != null) {
                storedPeriodicMedIds.add(med.id)
            }
            val displayStatus = when {
                rec.status == DoseStatus.TAKEN -> DoseStatus.TAKEN
                rec.scheduledEpochDay < todayEpochDay -> DoseStatus.MISSED
                rec.scheduledEpochDay == todayEpochDay -> DoseStatus.PENDING
                else -> DoseStatus.SCHEDULED
            }
            result.add(
                DoseItem(
                    id = rec.id,
                    medicationId = med?.id,
                    medicationName = med?.name ?: rec.medicationNameSnapshot,
                    isManual = false,
                    isUnlimited = med?.isUnlimited ?: true,
                    remainingQuantity = med?.remainingQuantity ?: 0,
                    doseQuantity = rec.doseQuantity,
                    scheduledEpochDay = rec.scheduledEpochDay,
                    status = displayStatus,
                    reminderHour = rec.initialReminderHour.takeIf { it in 0..23 } ?: settings.reminderHour,
                    reminderMinute = rec.initialReminderMinute.takeIf { it in 0..59 } ?: settings.reminderMinute,
                    snoozeUntilMillis = rec.snoozeUntilMillis,
                    takenCount = rec.takenCount,
                    takenAtMillis = rec.takenAtMillis,
                    notes = rec.notes
                )
            )
        }

        for (medEntity in meds) {
            if (medEntity.id in storedPeriodicMedIds) continue
            val med = medEntity.toDomain()
            val safeInterval = med.intervalDays.coerceAtLeast(1)
            if (targetDay < med.startEpochDay) continue
            if ((targetDay - med.startEpochDay) % safeInterval != 0L) continue

            if (targetDay >= todayEpochDay) {
                val recordedFromToday = records
                    .filter { !it.isManual && it.medicationId == med.id && it.scheduledEpochDay >= todayEpochDay }
                    .map { it.scheduledEpochDay }
                    .toSet()

                if (MedicationScheduleCalculator.isProjectedFutureOrTodayOccurrence(
                        medication = med,
                        targetEpochDay = targetDay,
                        todayEpochDay = todayEpochDay,
                        recordedEpochDaysFromToday = recordedFromToday
                    )
                ) {
                    result.add(
                        DoseItem(
                            id = 0L,
                            medicationId = med.id,
                            medicationName = med.name,
                            isManual = false,
                            isUnlimited = med.isUnlimited,
                            remainingQuantity = med.remainingQuantity,
                            doseQuantity = 1,
                            scheduledEpochDay = targetDay,
                            status = if (targetDay == todayEpochDay) DoseStatus.PENDING else DoseStatus.SCHEDULED,
                            reminderHour = settings.reminderHour,
                            reminderMinute = settings.reminderMinute,
                            snoozeUntilMillis = null,
                            takenCount = 0,
                            takenAtMillis = null
                        )
                    )
                }
            } else if (med.isActive && targetDay >= medEntity.createdEpochDay) {
                result.add(
                    DoseItem(
                        id = 0L,
                        medicationId = med.id,
                        medicationName = med.name,
                        isManual = false,
                        isUnlimited = med.isUnlimited,
                        remainingQuantity = med.remainingQuantity,
                        doseQuantity = 1,
                        scheduledEpochDay = targetDay,
                        status = DoseStatus.MISSED,
                        reminderHour = settings.reminderHour,
                        reminderMinute = settings.reminderMinute,
                        snoozeUntilMillis = null,
                        takenCount = 0,
                        takenAtMillis = null
                    )
                )
            }
        }

        return result.sortedWith(compareBy<DoseItem> { it.isManual }.thenBy { it.medicationName })
    }

    private fun buildRangeSummaries(
        startDay: Long,
        endDay: Long,
        todayEpochDay: Long,
        meds: List<MedicationEntity>,
        records: List<DoseRecordEntity>,
        hourlyMeds: List<HourlyMedicationEntity>,
        hourlyRecords: List<HourlyDoseRecordEntity>,
        events: List<HealthEventEntity>,
        settings: UserSettings,
        nowMillis: Long
    ): Map<Long, DayScheduleSummary> {
        val eventsByDay = events.groupBy { it.scheduledEpochDay }
        val hourlyByDay = buildHourlyDosesForRange(
            startDay = startDay,
            endDay = endDay,
            todayEpochDay = todayEpochDay,
            nowMillis = nowMillis,
            hourlyMeds = hourlyMeds,
            hourlyRecords = hourlyRecords
        ).groupBy { it.scheduledEpochDay }

        val map = HashMap<Long, DayScheduleSummary>()
        for (day in startDay..endDay) {
            val doseItems = buildDosesForDay(day, todayEpochDay, meds, records, settings)
            val hourlyItems = hourlyByDay[day].orEmpty()
            val dayEvents = eventsByDay[day].orEmpty()
            if (doseItems.isNotEmpty() || hourlyItems.isNotEmpty() || dayEvents.isNotEmpty()) {
                val eventTypes = HashSet<HealthEventType>()
                if (doseItems.isNotEmpty() || hourlyItems.isNotEmpty()) {
                    eventTypes.add(HealthEventType.MEDICATION)
                }
                dayEvents.forEach { eventTypes.add(it.eventType) }

                val eventPending = dayEvents.count { !it.isCompleted && day >= todayEpochDay }
                val eventDone = dayEvents.count { it.isCompleted }
                val eventMissed = dayEvents.count { !it.isCompleted && day < todayEpochDay }

                val dosePending = doseItems.count { it.status == DoseStatus.PENDING || it.status == DoseStatus.SCHEDULED }
                val doseDone = doseItems.count { it.status == DoseStatus.TAKEN }
                val doseMissed = doseItems.count { it.status == DoseStatus.MISSED }

                val hourlyPending = hourlyItems.count { it.status == DoseStatus.PENDING || it.status == DoseStatus.SCHEDULED }
                val hourlyDone = hourlyItems.count { it.status == DoseStatus.TAKEN }
                val hourlyMissed = hourlyItems.count { it.status == DoseStatus.MISSED }

                map[day] = DayScheduleSummary(
                    epochDay = day,
                    totalCount = doseItems.size + hourlyItems.size + dayEvents.size,
                    pendingCount = dosePending + hourlyPending + eventPending,
                    takenCount = doseDone + hourlyDone + eventDone,
                    missedCount = doseMissed + hourlyMissed + eventMissed,
                    eventTypesPresent = eventTypes
                )
            }
        }
        return map
    }

    // ==================== Hourly Medications & Real Alarm Doses ====================

    suspend fun addHourlyMedication(
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        confirmPastDoses: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val todayEpochDay = JalaliCalendar.epochDayFromMillis(nowMillis)
        val nowMinute = JalaliCalendar.truncateToMinute(nowMillis)
        val cleanStart = JalaliCalendar.truncateToMinute(startAtMillis)
        val safeInterval = intervalHours.coerceIn(1, 23)
        val cleanName = name.trim()

        return database.withTransaction {
            val preview = if (confirmPastDoses && cleanStart < nowMinute) {
                MedicationScheduleCalculator.calculateHourlyPastPreview(
                    totalQuantity = totalQuantity,
                    isUnlimited = isUnlimited,
                    intervalHours = safeInterval,
                    startAtMillis = cleanStart,
                    nowMinuteMillis = nowMinute
                )
            } else {
                null
            }

            val initialRemaining = when {
                isUnlimited -> 0
                preview != null -> preview.remainingAfterPast
                else -> totalQuantity.coerceAtLeast(0)
            }
            val active = isUnlimited || initialRemaining > 0

            val medId = hourlyMedicationDao.insertHourlyMedication(
                HourlyMedicationEntity(
                    name = cleanName,
                    isUnlimited = isUnlimited,
                    totalQuantity = if (isUnlimited) 0 else totalQuantity.coerceAtLeast(0),
                    remainingQuantity = initialRemaining,
                    intervalHours = safeInterval,
                    startAtMillis = cleanStart,
                    isActive = active,
                    createdAtMillis = nowMillis
                )
            )

            if (preview != null && preview.pastOccurrenceMillis.isNotEmpty()) {
                val pastRecords = preview.pastOccurrenceMillis.map { occMillis ->
                    val (h, m) = JalaliCalendar.hourMinuteFromMillis(occMillis)
                    HourlyDoseRecordEntity(
                        hourlyMedicationId = medId,
                        medicationNameSnapshot = cleanName,
                        intervalHoursSnapshot = safeInterval,
                        scheduledAtMillis = occMillis,
                        scheduledEpochDay = JalaliCalendar.epochDayFromMillis(occMillis),
                        scheduledHour = h,
                        scheduledMinute = m,
                        status = DoseStatus.TAKEN,
                        takenAtMillis = nowMillis,
                        autoGeneratedPast = true,
                        alarmAttemptCount = 0,
                        nextAlarmTriggerMillis = 0L,
                        isRepeatActive = false
                    )
                }
                hourlyDoseRecordDao.insertHourlyRecords(pastRecords)
            }

            syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
            medId
        }
    }

    suspend fun updateHourlyMedication(
        medicationId: Long,
        name: String,
        isUnlimited: Boolean,
        totalQuantity: Int,
        remainingQuantity: Int,
        intervalHours: Int,
        startAtMillis: Long,
        isActive: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Long> {
        val todayEpochDay = JalaliCalendar.epochDayFromMillis(nowMillis)
        val cleanStart = JalaliCalendar.truncateToMinute(startAtMillis)
        val safeInterval = intervalHours.coerceIn(1, 23)
        val cleanName = name.trim()

        return database.withTransaction {
            val existing = hourlyMedicationDao.getHourlyMedicationById(medicationId) ?: return@withTransaction emptyList()
            val safeRemaining = if (isUnlimited) 0 else remainingQuantity.coerceIn(0, totalQuantity.coerceAtLeast(0))
            val effectiveActive = isActive && (isUnlimited || safeRemaining > 0)

            val nonTakenIds = hourlyDoseRecordDao.getNonTakenRecordsForHourlyMedication(medicationId).map { it.id }
            hourlyDoseRecordDao.deleteNonTakenRecordsForHourlyMedication(medicationId)

            hourlyMedicationDao.updateHourlyMedication(
                existing.copy(
                    name = cleanName,
                    isUnlimited = isUnlimited,
                    totalQuantity = if (isUnlimited) 0 else totalQuantity.coerceAtLeast(0),
                    remainingQuantity = safeRemaining,
                    intervalHours = safeInterval,
                    startAtMillis = cleanStart,
                    isActive = effectiveActive
                )
            )
            hourlyDoseRecordDao.updatePendingSnapshotForHourlyMedication(medicationId, cleanName, safeInterval)
            syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
            nonTakenIds
        }
    }

    suspend fun toggleHourlyMedicationActive(
        medicationId: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Long> {
        val todayEpochDay = JalaliCalendar.epochDayFromMillis(nowMillis)
        return database.withTransaction {
            val existing = hourlyMedicationDao.getHourlyMedicationById(medicationId) ?: return@withTransaction emptyList()
            val targetActive = !existing.isActive
            if (targetActive && !existing.isUnlimited && existing.remainingQuantity <= 0) {
                return@withTransaction emptyList()
            }
            hourlyMedicationDao.updateHourlyMedication(existing.copy(isActive = targetActive))
            if (!targetActive) {
                val cancelledIds = hourlyDoseRecordDao.getNonTakenRecordsForHourlyMedication(medicationId).map { it.id }
                hourlyDoseRecordDao.deleteNonTakenRecordsForHourlyMedication(medicationId)
                cancelledIds
            } else {
                syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
                emptyList()
            }
        }
    }

    suspend fun deleteHourlyMedication(medicationId: Long): List<Long> {
        return database.withTransaction {
            val cancelledIds = hourlyDoseRecordDao.getNonTakenRecordsForHourlyMedication(medicationId).map { it.id }
            hourlyDoseRecordDao.deleteNonTakenRecordsForHourlyMedication(medicationId)
            hourlyDoseRecordDao.detachTakenRecordsForHourlyMedication(medicationId)
            hourlyMedicationDao.deleteHourlyMedicationById(medicationId)
            cancelledIds
        }
    }

    suspend fun ensureHourlyDosesSynced(
        nowMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long = JalaliCalendar.epochDayFromMillis(nowMillis)
    ) {
        database.withTransaction {
            syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
        }
    }

    private suspend fun syncHourlyDosesInternal(nowMillis: Long, todayEpochDay: Long) {
        val nowMinute = JalaliCalendar.truncateToMinute(nowMillis)
        val endOfTodayMillis = JalaliCalendar.millisFromEpochDayAndTime(todayEpochDay + 1L, 0, 0) - 1L
        val activeMeds = hourlyMedicationDao.getActiveHourlyMedications()

        for (med in activeMeds) {
            if (!med.isUnlimited && med.remainingQuantity <= 0) continue

            val allForMed = hourlyDoseRecordDao.getRecordsForHourlyMedication(med.id)
            val recordedTimes = allForMed.map { it.scheduledAtMillis }.toSet()
            val pendingCount = allForMed.count { it.status == DoseStatus.PENDING }
            val maxToAdd = if (med.isUnlimited) Int.MAX_VALUE else (med.remainingQuantity - pendingCount).coerceAtLeast(0)
            if (maxToAdd <= 0) continue

            val createdMinute = JalaliCalendar.truncateToMinute(med.createdAtMillis)
            val minFloor = maxOf(med.startAtMillis, createdMinute, nowMinute - 30L * 24 * 3_600_000L)
            val firstCursor = MedicationScheduleCalculator.firstHourlyOccurrenceOnOrAfter(
                startAtMillis = med.startAtMillis,
                intervalHours = med.intervalHours,
                minMillis = minFloor
            )
            val stepMillis = MedicationScheduleCalculator.hourlyIntervalMillis(med.intervalHours)
            var cursor = firstCursor
            var added = 0
            var hasPendingAtOrAfterNow = allForMed.any {
                it.status == DoseStatus.PENDING && it.scheduledAtMillis >= nowMinute
            }

            suspend fun insertPendingOccurrence(occurrenceMillis: Long) {
                val (hour, minute) = JalaliCalendar.hourMinuteFromMillis(occurrenceMillis)
                val initialTrigger = when {
                    occurrenceMillis > nowMillis -> occurrenceMillis
                    nowMillis - occurrenceMillis < 60_000L -> nowMillis + 5 * 60_000L
                    else -> occurrenceMillis
                }
                hourlyDoseRecordDao.insertHourlyRecord(
                    HourlyDoseRecordEntity(
                        hourlyMedicationId = med.id,
                        medicationNameSnapshot = med.name,
                        intervalHoursSnapshot = med.intervalHours.coerceIn(1, 23),
                        scheduledAtMillis = occurrenceMillis,
                        scheduledEpochDay = JalaliCalendar.epochDayFromMillis(occurrenceMillis),
                        scheduledHour = hour,
                        scheduledMinute = minute,
                        status = DoseStatus.PENDING,
                        takenAtMillis = null,
                        autoGeneratedPast = false,
                        alarmAttemptCount = 0,
                        nextAlarmTriggerMillis = initialTrigger,
                        isRepeatActive = false
                    )
                )
                added++
                if (occurrenceMillis >= nowMinute) {
                    hasPendingAtOrAfterNow = true
                }
            }

            while (cursor <= endOfTodayMillis) {
                if (cursor !in recordedTimes) {
                    if (added >= maxToAdd) break
                    insertPendingOccurrence(cursor)
                }
                cursor += stepMillis
            }

            if (!hasPendingAtOrAfterNow && added < maxToAdd) {
                var nextUpcoming = MedicationScheduleCalculator.firstHourlyOccurrenceOnOrAfter(
                    startAtMillis = med.startAtMillis,
                    intervalHours = med.intervalHours,
                    minMillis = nowMinute
                )
                while (nextUpcoming in recordedTimes || nextUpcoming <= endOfTodayMillis) {
                    if (nextUpcoming !in recordedTimes && nextUpcoming >= nowMinute) break
                    nextUpcoming += stepMillis
                }
                if (nextUpcoming !in recordedTimes) {
                    insertPendingOccurrence(nextUpcoming)
                }
            }
        }
    }

    suspend fun getPendingHourlyDosesForAlarms(): List<HourlyDoseRecordEntity> {
        val activeMedIds = hourlyMedicationDao.getActiveHourlyMedications().map { it.id }.toSet()
        return hourlyDoseRecordDao.getPendingHourlyRecords()
            .filter { it.hourlyMedicationId != null && it.hourlyMedicationId in activeMedIds }
    }

    suspend fun getHourlyDoseRecordById(doseId: Long): HourlyDoseRecordEntity? =
        hourlyDoseRecordDao.getHourlyRecordById(doseId)

    suspend fun getHourlyMedicationById(medicationId: Long): HourlyMedicationEntity? =
        hourlyMedicationDao.getHourlyMedicationById(medicationId)

    suspend fun recordHourlyAlarmTriggered(
        doseId: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): HourlyDoseRecordEntity? {
        return database.withTransaction {
            val rec = hourlyDoseRecordDao.getHourlyRecordById(doseId) ?: return@withTransaction null
            if (rec.status != DoseStatus.PENDING) return@withTransaction null
            val medId = rec.hourlyMedicationId ?: return@withTransaction null
            val med = hourlyMedicationDao.getHourlyMedicationById(medId) ?: return@withTransaction null
            if (!med.isActive) return@withTransaction null

            val updated = rec.copy(
                alarmAttemptCount = rec.alarmAttemptCount + 1,
                isRepeatActive = true,
                nextAlarmTriggerMillis = nowMillis + 5 * 60_000L
            )
            hourlyDoseRecordDao.updateHourlyRecord(updated)
            updated
        }
    }

    suspend fun updateHourlyNextAlarmTrigger(doseId: Long, nextTriggerMillis: Long) {
        database.withTransaction {
            val rec = hourlyDoseRecordDao.getHourlyRecordById(doseId) ?: return@withTransaction
            if (rec.status == DoseStatus.PENDING) {
                hourlyDoseRecordDao.updateHourlyRecord(rec.copy(nextAlarmTriggerMillis = nextTriggerMillis))
            }
        }
    }

    suspend fun markHourlyDoseTaken(
        doseId: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): HourlyActionResult {
        val todayEpochDay = JalaliCalendar.epochDayFromMillis(nowMillis)
        return database.withTransaction {
            val record = hourlyDoseRecordDao.getHourlyRecordById(doseId)
                ?: return@withTransaction HourlyActionResult(changed = false)
            if (record.status == DoseStatus.TAKEN) {
                return@withTransaction HourlyActionResult(changed = false)
            }

            hourlyDoseRecordDao.updateHourlyRecord(
                record.copy(
                    status = DoseStatus.TAKEN,
                    takenAtMillis = nowMillis,
                    nextAlarmTriggerMillis = 0L,
                    isRepeatActive = false
                )
            )

            val cancelledIds = mutableListOf(doseId)
            val medId = record.hourlyMedicationId
            if (medId != null) {
                val med = hourlyMedicationDao.getHourlyMedicationById(medId)
                if (med != null && !med.isUnlimited) {
                    val newRemaining = (med.remainingQuantity - 1).coerceAtLeast(0)
                    val newActive = if (newRemaining == 0) false else med.isActive
                    hourlyMedicationDao.updateHourlyMedication(
                        med.copy(remainingQuantity = newRemaining, isActive = newActive)
                    )
                    if (newRemaining == 0) {
                        val remainingPendingIds = hourlyDoseRecordDao
                            .getNonTakenRecordsForHourlyMedication(medId)
                            .map { it.id }
                        cancelledIds.addAll(remainingPendingIds)
                        hourlyDoseRecordDao.deleteNonTakenRecordsForHourlyMedication(medId)
                    }
                }
            }

            syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
            HourlyActionResult(changed = true, cancelledDoseIds = cancelledIds.distinct())
        }
    }

    suspend fun revertHourlyDoseToPending(
        doseId: Long,
        nowMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long = JalaliCalendar.epochDayFromMillis(nowMillis)
    ): Boolean {
        return database.withTransaction {
            val record = hourlyDoseRecordDao.getHourlyRecordById(doseId) ?: return@withTransaction false
            if (record.status != DoseStatus.TAKEN) return@withTransaction false

            val targetStatus = if (record.scheduledEpochDay < todayEpochDay) {
                DoseStatus.MISSED
            } else {
                DoseStatus.PENDING
            }
            val nextTrigger = when {
                targetStatus != DoseStatus.PENDING -> 0L
                record.scheduledAtMillis > nowMillis -> record.scheduledAtMillis
                else -> nowMillis + 5 * 60_000L
            }

            hourlyDoseRecordDao.updateHourlyRecord(
                record.copy(
                    status = targetStatus,
                    takenAtMillis = null,
                    nextAlarmTriggerMillis = nextTrigger,
                    isRepeatActive = false
                )
            )

            val medId = record.hourlyMedicationId
            if (medId != null) {
                val med = hourlyMedicationDao.getHourlyMedicationById(medId)
                if (med != null && !med.isUnlimited) {
                    val newRemaining = (med.remainingQuantity + 1).coerceAtMost(med.totalQuantity)
                    val newActive = if (newRemaining > 0) true else med.isActive
                    hourlyMedicationDao.updateHourlyMedication(
                        med.copy(remainingQuantity = newRemaining, isActive = newActive)
                    )
                }
            }

            syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
            true
        }
    }

    suspend fun correctHourlyDoseStatus(
        doseId: Long,
        hourlyMedicationId: Long?,
        scheduledAtMillis: Long,
        markAsTaken: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        todayEpochDay: Long = JalaliCalendar.epochDayFromMillis(nowMillis)
    ): HourlyActionResult {
        return database.withTransaction {
            val existing = if (doseId > 0L) {
                hourlyDoseRecordDao.getHourlyRecordById(doseId)
            } else if (hourlyMedicationId != null) {
                hourlyDoseRecordDao.getRecordsForHourlyMedication(hourlyMedicationId)
                    .firstOrNull { it.scheduledAtMillis == scheduledAtMillis }
            } else {
                null
            }

            val cancelledIds = mutableListOf<Long>()
            if (existing != null) {
                if (existing.hourlyMedicationId == null) {
                    return@withTransaction HourlyActionResult(changed = false)
                }
                val wasTaken = existing.status == DoseStatus.TAKEN
                if (wasTaken == markAsTaken) {
                    return@withTransaction HourlyActionResult(changed = false)
                }
                val targetStatus = when {
                    markAsTaken -> DoseStatus.TAKEN
                    existing.scheduledEpochDay < todayEpochDay -> DoseStatus.MISSED
                    else -> DoseStatus.PENDING
                }
                val nextTrigger = when {
                    targetStatus != DoseStatus.PENDING -> 0L
                    existing.scheduledAtMillis > nowMillis -> existing.scheduledAtMillis
                    else -> nowMillis + 5 * 60_000L
                }
                hourlyDoseRecordDao.updateHourlyRecord(
                    existing.copy(
                        status = targetStatus,
                        takenAtMillis = if (markAsTaken) nowMillis else null,
                        nextAlarmTriggerMillis = nextTrigger,
                        isRepeatActive = false
                    )
                )
                if (markAsTaken) cancelledIds.add(existing.id)

                val med = hourlyMedicationDao.getHourlyMedicationById(existing.hourlyMedicationId)
                if (med != null && !med.isUnlimited) {
                    val delta = if (markAsTaken) -1 else +1
                    val newRemaining = (med.remainingQuantity + delta).coerceIn(0, med.totalQuantity)
                    val newActive = when {
                        newRemaining == 0 -> false
                        !markAsTaken && newRemaining > 0 -> true
                        else -> med.isActive
                    }
                    hourlyMedicationDao.updateHourlyMedication(
                        med.copy(remainingQuantity = newRemaining, isActive = newActive)
                    )
                    if (newRemaining == 0) {
                        val rest = hourlyDoseRecordDao.getNonTakenRecordsForHourlyMedication(med.id).map { it.id }
                        cancelledIds.addAll(rest)
                        hourlyDoseRecordDao.deleteNonTakenRecordsForHourlyMedication(med.id)
                    }
                }
                syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
                HourlyActionResult(changed = true, cancelledDoseIds = cancelledIds.distinct())
            } else if (hourlyMedicationId != null && markAsTaken) {
                val med = hourlyMedicationDao.getHourlyMedicationById(hourlyMedicationId)
                    ?: return@withTransaction HourlyActionResult(changed = false)
                if (!med.isUnlimited && med.remainingQuantity <= 0) {
                    return@withTransaction HourlyActionResult(changed = false)
                }
                val (h, m) = JalaliCalendar.hourMinuteFromMillis(scheduledAtMillis)
                hourlyDoseRecordDao.insertHourlyRecord(
                    HourlyDoseRecordEntity(
                        hourlyMedicationId = med.id,
                        medicationNameSnapshot = med.name,
                        intervalHoursSnapshot = med.intervalHours,
                        scheduledAtMillis = scheduledAtMillis,
                        scheduledEpochDay = JalaliCalendar.epochDayFromMillis(scheduledAtMillis),
                        scheduledHour = h,
                        scheduledMinute = m,
                        status = DoseStatus.TAKEN,
                        takenAtMillis = nowMillis,
                        autoGeneratedPast = false,
                        alarmAttemptCount = 0,
                        nextAlarmTriggerMillis = 0L,
                        isRepeatActive = false
                    )
                )
                if (!med.isUnlimited) {
                    val newRemaining = (med.remainingQuantity - 1).coerceAtLeast(0)
                    val newActive = if (newRemaining == 0) false else med.isActive
                    hourlyMedicationDao.updateHourlyMedication(
                        med.copy(remainingQuantity = newRemaining, isActive = newActive)
                    )
                    if (newRemaining == 0) {
                        val rest = hourlyDoseRecordDao.getNonTakenRecordsForHourlyMedication(med.id).map { it.id }
                        cancelledIds.addAll(rest)
                        hourlyDoseRecordDao.deleteNonTakenRecordsForHourlyMedication(med.id)
                    }
                }
                syncHourlyDosesInternal(nowMillis = nowMillis, todayEpochDay = todayEpochDay)
                HourlyActionResult(changed = true, cancelledDoseIds = cancelledIds.distinct())
            } else {
                HourlyActionResult(changed = false)
            }
        }
    }

    fun observeTodayHourlyDoses(todayEpochDay: Long): Flow<List<HourlyDoseItem>> {
        return combine(
            hourlyMedicationDao.observeAllHourlyMedications(),
            hourlyDoseRecordDao.observeAllHourlyRecords()
        ) { meds, records ->
            val medMap = meds.associateBy { it.id }
            records.mapNotNull { rec ->
                val med = rec.hourlyMedicationId?.let { medMap[it] } ?: return@mapNotNull null
                val includeOnToday = rec.scheduledEpochDay == todayEpochDay ||
                    (rec.status == DoseStatus.PENDING &&
                        med.isActive &&
                        (rec.isRepeatActive || rec.scheduledEpochDay == todayEpochDay - 1L))
                if (!includeOnToday) return@mapNotNull null
                rec.toDomainItem(med, displayStatus = rec.status)
            }.sortedWith(compareBy<HourlyDoseItem> { it.status == DoseStatus.TAKEN }.thenBy { it.scheduledAtMillis })
        }
    }

    fun observeCombinedDayHourlyDoses(
        epochDayFlow: Flow<Long>,
        todayEpochDay: Long,
        nowMillisProvider: () -> Long = { System.currentTimeMillis() }
    ): Flow<List<HourlyDoseItem>> {
        return combine(
            epochDayFlow,
            hourlyMedicationDao.observeAllHourlyMedications(),
            hourlyDoseRecordDao.observeAllHourlyRecords()
        ) { targetDay, meds, records ->
            buildHourlyDosesForRange(
                startDay = targetDay,
                endDay = targetDay,
                todayEpochDay = todayEpochDay,
                nowMillis = nowMillisProvider(),
                hourlyMeds = meds,
                hourlyRecords = records
            )
        }
    }

    private fun buildHistoryHourlyDoseItems(
        todayEpochDay: Long,
        nowMillis: Long,
        hourlyMeds: List<HourlyMedicationEntity>,
        hourlyRecords: List<HourlyDoseRecordEntity>
    ): List<HourlyDoseItem> {
        val rangeEnd = todayEpochDay + 60L
        val medMap = hourlyMeds.associateBy { it.id }
        val result = mutableListOf<HourlyDoseItem>()
        val storedKeys = HashSet<Pair<Long, Long>>()

        for (rec in hourlyRecords) {
            val med = rec.hourlyMedicationId?.let { medMap[it] }
            if (med == null && rec.status != DoseStatus.TAKEN) continue
            if (med != null) {
                storedKeys.add(med.id to rec.scheduledAtMillis)
            }
            val displayStatus = when {
                rec.status == DoseStatus.TAKEN -> DoseStatus.TAKEN
                rec.scheduledEpochDay < todayEpochDay -> DoseStatus.MISSED
                rec.scheduledEpochDay == todayEpochDay -> DoseStatus.PENDING
                else -> DoseStatus.SCHEDULED
            }
            result.add(rec.toDomainItem(med, displayStatus))
        }

        val nowMinute = JalaliCalendar.truncateToMinute(nowMillis)
        val rangeEndMillis = JalaliCalendar.millisFromEpochDayAndTime(rangeEnd + 1L, 0, 0) - 1L
        for (medEntity in hourlyMeds) {
            val med = medEntity.toDomain()
            val medRecords = hourlyRecords.filter { it.hourlyMedicationId == med.id }
            val activePendingInRoom = medRecords.count { it.status == DoseStatus.PENDING }
            val recordedMillis = medRecords.map { it.scheduledAtMillis }.toSet()

            val projected = MedicationScheduleCalculator.projectedHourlyOccurrencesInRange(
                medication = med,
                rangeStartMillis = nowMinute,
                rangeEndMillis = rangeEndMillis,
                nowMinuteMillis = nowMinute,
                recordedScheduledAtMillis = recordedMillis,
                activePendingCountInRoom = activePendingInRoom
            )
            for (occMillis in projected) {
                if ((med.id to occMillis) in storedKeys) continue
                val epochDay = JalaliCalendar.epochDayFromMillis(occMillis)
                val (h, m) = JalaliCalendar.hourMinuteFromMillis(occMillis)
                result.add(
                    HourlyDoseItem(
                        id = 0L,
                        hourlyMedicationId = med.id,
                        medicationName = med.name,
                        isUnlimited = med.isUnlimited,
                        remainingQuantity = med.remainingQuantity,
                        intervalHours = med.intervalHours,
                        scheduledAtMillis = occMillis,
                        scheduledEpochDay = epochDay,
                        scheduledHour = h,
                        scheduledMinute = m,
                        status = if (epochDay == todayEpochDay) DoseStatus.PENDING else DoseStatus.SCHEDULED,
                        takenAtMillis = null
                    )
                )
            }
        }
        return result
    }

    private fun buildHourlyDosesForRange(
        startDay: Long,
        endDay: Long,
        todayEpochDay: Long,
        nowMillis: Long,
        hourlyMeds: List<HourlyMedicationEntity>,
        hourlyRecords: List<HourlyDoseRecordEntity>
    ): List<HourlyDoseItem> {
        val medMap = hourlyMeds.associateBy { it.id }
        val result = mutableListOf<HourlyDoseItem>()
        val storedKeys = HashSet<Pair<Long, Long>>()

        for (rec in hourlyRecords) {
            if (rec.scheduledEpochDay !in startDay..endDay) continue
            val med = rec.hourlyMedicationId?.let { medMap[it] }
            if (med == null && (rec.scheduledEpochDay >= todayEpochDay || rec.status != DoseStatus.TAKEN)) {
                continue
            }
            if (med != null) {
                storedKeys.add(med.id to rec.scheduledAtMillis)
            }
            val displayStatus = when {
                rec.status == DoseStatus.TAKEN -> DoseStatus.TAKEN
                rec.scheduledEpochDay < todayEpochDay -> DoseStatus.MISSED
                rec.scheduledEpochDay == todayEpochDay -> DoseStatus.PENDING
                else -> DoseStatus.SCHEDULED
            }
            result.add(rec.toDomainItem(med, displayStatus))
        }

        if (endDay >= todayEpochDay) {
            val nowMinute = JalaliCalendar.truncateToMinute(nowMillis)
            val rangeStartMillis = JalaliCalendar.millisFromEpochDayAndTime(maxOf(startDay, todayEpochDay), 0, 0)
            val rangeEndMillis = JalaliCalendar.millisFromEpochDayAndTime(endDay + 1L, 0, 0) - 1L

            for (medEntity in hourlyMeds) {
                val med = medEntity.toDomain()
                val medRecords = hourlyRecords.filter { it.hourlyMedicationId == med.id }
                val activePendingInRoom = medRecords.count { it.status == DoseStatus.PENDING }
                val recordedMillis = medRecords.map { it.scheduledAtMillis }.toSet()

                val projected = MedicationScheduleCalculator.projectedHourlyOccurrencesInRange(
                    medication = med,
                    rangeStartMillis = rangeStartMillis,
                    rangeEndMillis = rangeEndMillis,
                    nowMinuteMillis = nowMinute,
                    recordedScheduledAtMillis = recordedMillis,
                    activePendingCountInRoom = activePendingInRoom
                )
                for (occMillis in projected) {
                    if ((med.id to occMillis) in storedKeys) continue
                    val epochDay = JalaliCalendar.epochDayFromMillis(occMillis)
                    val (h, m) = JalaliCalendar.hourMinuteFromMillis(occMillis)
                    result.add(
                        HourlyDoseItem(
                            id = 0L,
                            hourlyMedicationId = med.id,
                            medicationName = med.name,
                            isUnlimited = med.isUnlimited,
                            remainingQuantity = med.remainingQuantity,
                            intervalHours = med.intervalHours,
                            scheduledAtMillis = occMillis,
                            scheduledEpochDay = epochDay,
                            scheduledHour = h,
                            scheduledMinute = m,
                            status = if (epochDay == todayEpochDay) DoseStatus.PENDING else DoseStatus.SCHEDULED,
                            takenAtMillis = null
                        )
                    )
                }
            }
        }

        return result.sortedWith(compareBy<HourlyDoseItem> { it.scheduledAtMillis }.thenBy { it.medicationName })
    }

    private fun HourlyDoseRecordEntity.toDomainItem(
        med: HourlyMedicationEntity?,
        displayStatus: DoseStatus
    ): HourlyDoseItem {
        return HourlyDoseItem(
            id = id,
            hourlyMedicationId = med?.id,
            medicationName = med?.name ?: medicationNameSnapshot,
            isUnlimited = med?.isUnlimited ?: true,
            remainingQuantity = med?.remainingQuantity ?: 0,
            intervalHours = med?.intervalHours ?: intervalHoursSnapshot,
            scheduledAtMillis = scheduledAtMillis,
            scheduledEpochDay = scheduledEpochDay,
            scheduledHour = scheduledHour,
            scheduledMinute = scheduledMinute,
            status = displayStatus,
            takenAtMillis = takenAtMillis,
            alarmAttemptCount = alarmAttemptCount,
            nextAlarmTriggerMillis = nextAlarmTriggerMillis,
            isRepeatActive = isRepeatActive
        )
    }

    companion object {
        fun computeEventReminderMillis(
            scheduledEpochDay: Long,
            eventHour: Int,
            eventMinute: Int,
            reminderOption: EventReminderOption,
            customHour: Int,
            customMinute: Int
        ): Long {
            val (gy, gm, gd) = JalaliCalendar.jdnToGregorian(scheduledEpochDay + 2440588L)
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, gy)
                set(Calendar.MONTH, gm - 1)
                set(Calendar.DAY_OF_MONTH, gd)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (reminderOption == EventReminderOption.CUSTOM_TIME) {
                cal.set(Calendar.HOUR_OF_DAY, customHour.coerceIn(0, 23))
                cal.set(Calendar.MINUTE, customMinute.coerceIn(0, 59))
                return cal.timeInMillis
            }

            cal.set(Calendar.HOUR_OF_DAY, eventHour.coerceIn(0, 23))
            cal.set(Calendar.MINUTE, eventMinute.coerceIn(0, 59))
            when (reminderOption) {
                EventReminderOption.FIFTEEN_MIN_BEFORE -> cal.add(Calendar.MINUTE, -15)
                EventReminderOption.THIRTY_MIN_BEFORE -> cal.add(Calendar.MINUTE, -30)
                EventReminderOption.ONE_HOUR_BEFORE -> cal.add(Calendar.HOUR_OF_DAY, -1)
                EventReminderOption.TWO_HOURS_BEFORE -> cal.add(Calendar.HOUR_OF_DAY, -2)
                EventReminderOption.ONE_DAY_BEFORE -> cal.add(Calendar.DAY_OF_YEAR, -1)
                EventReminderOption.CUSTOM_TIME -> Unit
            }
            return cal.timeInMillis
        }
    }
}
