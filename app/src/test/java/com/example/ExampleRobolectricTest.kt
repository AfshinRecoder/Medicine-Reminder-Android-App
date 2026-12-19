package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.repository.MedicationRepository
import com.example.domain.jalali.JalaliCalendar
import com.example.domain.jalali.JalaliDate
import com.example.domain.model.AppFontFamily
import com.example.domain.model.DoseStatus
import com.example.domain.model.EventReminderOption
import com.example.domain.model.HealthEvent
import com.example.domain.model.HealthEventType
import com.example.domain.model.HistoryEntry
import com.example.domain.model.ThemeMode
import com.example.reminder.NotificationHelper
import com.example.reminder.ReminderAlarmReceiver
import com.example.reminder.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: MedicationRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MedicationRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches Persian specification`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("یادآور دارو", appName)
    }

    @Test
    fun `adding limited med with past start date deducts confirmed past doses and atomic revert restores inventory`() = runTest {
        val today = 20_000L
        val medId = repository.addMedication(
            name = "قرص آهن",
            isUnlimited = false,
            totalQuantity = 30,
            intervalDays = 1,
            startEpochDay = today - 1,
            confirmPastDoses = true,
            todayEpochDay = today
        )

        val meds = repository.medicationsFlow.first()
        assertEquals(1, meds.size)
        assertEquals(29, meds.first().remainingQuantity)
        assertEquals(1, meds.first().consumedCount)

        val todayDoses = repository.observeTodayDoses(today).first()
        assertEquals(1, todayDoses.size)
        assertEquals(DoseStatus.PENDING, todayDoses.first().status)

        // Atomic markDoseTaken: tapping twice must only decrement once
        val doseId = todayDoses.first().id
        assertTrue(repository.markDoseTaken(doseId))
        assertFalse(repository.markDoseTaken(doseId))

        val updatedMed = repository.medicationsFlow.first().first { it.id == medId }
        assertEquals(28, updatedMed.remainingQuantity)

        // Atomic revertDoseToPending: tapping twice must only restore +1 once
        assertTrue(repository.revertDoseToPending(doseId, today))
        assertFalse(repository.revertDoseToPending(doseId, today))

        val revertedMed = repository.medicationsFlow.first().first { it.id == medId }
        assertEquals(29, revertedMed.remainingQuantity)

        val revertedToday = repository.observeTodayDoses(today).first()
        assertEquals(DoseStatus.PENDING, revertedToday.first().status)
    }

    @Test
    fun `deleting main medication removes it from today, calendar, and future while preserving past consumption history`() = runTest {
        val today = 20_000L
        val medId = repository.addMedication(
            name = "قرص تست حذف",
            isUnlimited = false,
            totalQuantity = 10,
            intervalDays = 1,
            startEpochDay = today - 2,
            confirmPastDoses = true,
            todayEpochDay = today
        )

        // Take today's dose as well so we have past + today TAKEN history
        val todayDosesBeforeDelete = repository.observeTodayDoses(today).first()
        assertEquals(1, todayDosesBeforeDelete.size)
        assertTrue(repository.markDoseTaken(todayDosesBeforeDelete.first().id))

        // Delete the main medication
        repository.deleteMedication(medId)

        // Must be completely gone from active medications, Today, Calendar (today & future), and alarm checks
        assertTrue(repository.medicationsFlow.first().isEmpty())
        assertTrue(repository.observeTodayDoses(today).first().isEmpty())
        assertTrue(repository.observeCombinedDayDoses(kotlinx.coroutines.flow.flowOf(today), today).first().isEmpty())
        assertTrue(repository.observeCombinedDayDoses(kotlinx.coroutines.flow.flowOf(today + 1), today).first().isEmpty())
        assertFalse(repository.hasScheduledDosesOnDay(today, today))
        assertFalse(repository.hasScheduledDosesOnDay(today + 1, today))

        // Re-running materialization (as on app reopen / reboot) must NOT resurrect it
        repository.ensureTodayDosesMaterialized(today)
        repository.ensureTodayDosesMaterialized(today + 1)
        assertTrue(repository.observeTodayDoses(today).first().isEmpty())
        assertTrue(repository.observeTodayDoses(today + 1).first().isEmpty())

        // Past real consumption history must remain intact independently
        val history = repository.observeHistoryEntries(today).first()
            .filterIsInstance<HistoryEntry.DoseEntry>()
        assertEquals(3, history.size)
        assertTrue(history.all { it.dose.medicationName == "قرص تست حذف" && it.dose.medicationId == null })
        assertTrue(history.all { it.status == DoseStatus.TAKEN })
    }

    @Test
    fun `same name vitamin A main medication and calendar medication event stay 100 percent independent`() = runTest {
        val today = 20_000L
        val medId = repository.addMedication(
            name = "ویتامین A",
            isUnlimited = false,
            totalQuantity = 10,
            intervalDays = 1,
            startEpochDay = today,
            confirmPastDoses = false,
            todayEpochDay = today
        )

        val calEvent = repository.saveHealthEvent(
            HealthEvent(
                eventType = HealthEventType.MEDICATION,
                title = "ویتامین A",
                scheduledEpochDay = today,
                eventHour = 18,
                eventMinute = 0,
                doseQuantity = 2,
                notes = "فقط رویداد تقویمی"
            )
        )

        // Completing calendar Vitamin A must NOT affect main Vitamin A inventory or Today dose
        repository.toggleHealthEventCompleted(calEvent.id, true)
        val medAfterEventDone = repository.medicationsFlow.first().first { it.id == medId }
        assertEquals(10, medAfterEventDone.remainingQuantity)
        val todayDoses = repository.observeTodayDoses(today).first()
        assertEquals(1, todayDoses.size)
        assertEquals(DoseStatus.PENDING, todayDoses.first().status)

        // Taking main Vitamin A must NOT change calendar event completion
        assertTrue(repository.markDoseTaken(todayDoses.first().id))
        assertEquals(9, repository.medicationsFlow.first().first { it.id == medId }.remainingQuantity)

        // Deleting main Vitamin A must NOT delete calendar Vitamin A
        repository.deleteMedication(medId)
        val remainingEvents = repository.allEventsFlow.first()
        assertEquals(1, remainingEvents.size)
        assertEquals("ویتامین A", remainingEvents.first().title)
        assertEquals(2, remainingEvents.first().doseQuantity)
    }

    @Test
    fun `offline backup validation and transactional restore roundtrip works and rejects corrupt json`() = runTest {
        val today = 20_000L
        repository.updateReminderTime(9, 30)
        repository.updateThemeMode(ThemeMode.DARK)
        repository.updateNotificationSound(
            source = com.example.domain.model.NotificationSoundSource.SYSTEM,
            uriString = "content://media/internal/audio/media/42",
            title = "Ding",
            channelVersion = 3
        )
        val medId = repository.addMedication(
            name = "امگا ۳",
            isUnlimited = false,
            totalQuantity = 15,
            intervalDays = 1,
            startEpochDay = today - 1,
            confirmPastDoses = true,
            todayEpochDay = today
        )
        val ev = repository.saveHealthEvent(
            HealthEvent(
                eventType = HealthEventType.MEDICATION,
                title = "ویتامین D تقویم",
                scheduledEpochDay = today + 2,
                eventHour = 12,
                eventMinute = 0,
                doseQuantity = 3,
                reminderOption = EventReminderOption.CUSTOM_TIME
            )
        )
        assertTrue(medId > 0L && ev.id > 0L)

        val json = BackupManager.serialize(
            settings = repository.getSettingsRaw(),
            medications = repository.getAllMedicationsRaw(),
            doseRecords = repository.getAllDoseRecordsRaw(),
            calendarEvents = repository.getAllHealthEventsRaw()
        )

        // Legacy v3 backup without sound fields must parse safely with DEFAULT sound
        val legacyJsonWithoutSound = """
            {
              "app": "yadavar_daroo",
              "schemaVersion": 3,
              "exportedAtMillis": 1000,
              "settings": {
                "reminderHour": 10,
                "reminderMinute": 15,
                "notificationsEnabled": true,
                "themeMode": "LIGHT"
              },
              "medications": [],
              "doseRecords": [],
              "calendarEvents": []
            }
        """.trimIndent()
        val legacyParsed = BackupManager.parseAndValidate(legacyJsonWithoutSound).getOrThrow()
        assertEquals(com.example.domain.model.NotificationSoundSource.DEFAULT, legacyParsed.settings.notificationSoundSource)
        assertNull(legacyParsed.settings.notificationSoundUri)
        assertEquals(1, legacyParsed.settings.notificationChannelVersion)

        // Corrupt / foreign JSON must fail validation cleanly
        assertTrue(BackupManager.parseAndValidate("").isFailure)
        assertTrue(BackupManager.parseAndValidate("{not_json").isFailure)
        assertTrue(BackupManager.parseAndValidate("""{"app":"other","schemaVersion":3}""").isFailure)

        // Full reset clears everything
        repository.resetAllData()
        assertTrue(repository.medicationsFlow.first().isEmpty())
        assertTrue(repository.allEventsFlow.first().isEmpty())
        assertEquals(12, repository.settingsFlow.first().reminderHour)
        assertEquals(ThemeMode.LIGHT, repository.settingsFlow.first().themeMode)
        assertEquals(com.example.domain.model.NotificationSoundSource.DEFAULT, repository.settingsFlow.first().notificationSoundSource)

        // Restore from validated snapshot restores every entity and setting
        val snapshot = BackupManager.parseAndValidate(json).getOrThrow()
        repository.replaceAllDataFromBackup(
            medications = snapshot.medications,
            doseRecords = snapshot.doseRecords,
            healthEvents = snapshot.calendarEvents,
            settings = snapshot.settings,
            todayEpochDay = today
        )

        val restoredSettings = repository.settingsFlow.first()
        assertEquals(9, restoredSettings.reminderHour)
        assertEquals(30, restoredSettings.reminderMinute)
        assertEquals(ThemeMode.DARK, restoredSettings.themeMode)
        assertEquals(com.example.domain.model.NotificationSoundSource.SYSTEM, restoredSettings.notificationSoundSource)
        assertEquals("content://media/internal/audio/media/42", restoredSettings.notificationSoundUri)
        assertEquals("Ding", restoredSettings.notificationSoundTitle)
        assertEquals(3, restoredSettings.notificationChannelVersion)

        val restoredMeds = repository.medicationsFlow.first()
        assertEquals(1, restoredMeds.size)
        assertEquals("امگا ۳", restoredMeds.first().name)
        assertEquals(14, restoredMeds.first().remainingQuantity)

        val restoredEvents = repository.allEventsFlow.first()
        assertEquals(1, restoredEvents.size)
        assertEquals("ویتامین D تقویم", restoredEvents.first().title)
        assertEquals(3, restoredEvents.first().doseQuantity)
    }

    @Test
    fun `migration 2 to 3 migrates legacy manual doses into independent health events`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_v2_v3.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE medications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, isUnlimited INTEGER NOT NULL, totalQuantity INTEGER NOT NULL, remainingQuantity INTEGER NOT NULL, intervalDays INTEGER NOT NULL, startEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, createdEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE dose_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicationId INTEGER, medicationNameSnapshot TEXT NOT NULL, isManual INTEGER NOT NULL, doseQuantity INTEGER NOT NULL, scheduledEpochDay INTEGER NOT NULL, status TEXT NOT NULL, initialReminderHour INTEGER NOT NULL, initialReminderMinute INTEGER NOT NULL, snoozeUntilMillis INTEGER, takenCount INTEGER NOT NULL, takenAtMillis INTEGER, autoGeneratedPast INTEGER NOT NULL, notes TEXT NOT NULL DEFAULT '')"
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId ON dose_records (medicationId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_scheduledEpochDay ON dose_records (scheduledEpochDay)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId_scheduledEpochDay_isManual ON dose_records (medicationId, scheduledEpochDay, isManual)")
                        db.execSQL(
                            "CREATE TABLE user_settings (id INTEGER NOT NULL PRIMARY KEY, reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL, notificationsEnabled INTEGER NOT NULL, themeMode TEXT NOT NULL, lastDailyNotificationEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE health_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventType TEXT NOT NULL, title TEXT NOT NULL, scheduledEpochDay INTEGER NOT NULL, eventHour INTEGER NOT NULL, eventMinute INTEGER NOT NULL, location TEXT NOT NULL, notes TEXT NOT NULL, reminderOption TEXT NOT NULL, customReminderHour INTEGER NOT NULL, customReminderMinute INTEGER NOT NULL, reminderTriggerMillis INTEGER NOT NULL, isCompleted INTEGER NOT NULL, completedAtMillis INTEGER, createdAtMillis INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS index_health_events_scheduledEpochDay ON health_events (scheduledEpochDay)"
                        )
                        db.execSQL(
                            "INSERT INTO medications (id, name, isUnlimited, totalQuantity, remainingQuantity, intervalDays, startEpochDay, isActive, createdAtMillis, createdEpochDay) VALUES (1, 'داروی اصلی', 0, 20, 19, 1, 20000, 1, 1000, 20000)"
                        )
                        db.execSQL(
                            "INSERT INTO dose_records (id, medicationId, medicationNameSnapshot, isManual, doseQuantity, scheduledEpochDay, status, initialReminderHour, initialReminderMinute, snoozeUntilMillis, takenCount, takenAtMillis, autoGeneratedPast, notes) VALUES (1, 1, 'داروی اصلی', 0, 1, 20000, 'PENDING', 12, 0, NULL, 0, NULL, 0, '')"
                        )
                        db.execSQL(
                            "INSERT INTO dose_records (id, medicationId, medicationNameSnapshot, isManual, doseQuantity, scheduledEpochDay, status, initialReminderHour, initialReminderMinute, snoozeUntilMillis, takenCount, takenAtMillis, autoGeneratedPast, notes) VALUES (2, NULL, 'مسکن دستی قدیمی', 1, 2, 20001, 'PENDING', 14, 15, NULL, 0, NULL, 0, 'بعد از غذا')"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8
            )
            .allowMainThreadQueries()
            .build()

        runTest {
            val meds = migratedDb.medicationDao().getAllMedications()
            assertEquals(1, meds.size)

            val records = migratedDb.doseRecordDao().getAllRecords()
            assertEquals(1, records.size)
            assertFalse(records.first().isManual)
            assertEquals("داروی اصلی", records.first().medicationNameSnapshot)

            val events = migratedDb.healthEventDao().getAllEvents()
            assertEquals(1, events.size)
            val migratedEvent = events.first()
            assertEquals(HealthEventType.MEDICATION, migratedEvent.eventType)
            assertEquals("مسکن دستی قدیمی", migratedEvent.title)
            assertEquals(2, migratedEvent.doseQuantity)
            assertEquals("بعد از غذا", migratedEvent.notes)
            assertNull(migratedEvent.completedAtMillis)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migration 3 to 4 preserves settings and initializes notification sound defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_v3_v4.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE medications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, isUnlimited INTEGER NOT NULL, totalQuantity INTEGER NOT NULL, remainingQuantity INTEGER NOT NULL, intervalDays INTEGER NOT NULL, startEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, createdEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE dose_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicationId INTEGER, medicationNameSnapshot TEXT NOT NULL, isManual INTEGER NOT NULL, doseQuantity INTEGER NOT NULL, scheduledEpochDay INTEGER NOT NULL, status TEXT NOT NULL, initialReminderHour INTEGER NOT NULL, initialReminderMinute INTEGER NOT NULL, snoozeUntilMillis INTEGER, takenCount INTEGER NOT NULL, takenAtMillis INTEGER, autoGeneratedPast INTEGER NOT NULL, notes TEXT NOT NULL DEFAULT '')"
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId ON dose_records (medicationId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_scheduledEpochDay ON dose_records (scheduledEpochDay)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId_scheduledEpochDay_isManual ON dose_records (medicationId, scheduledEpochDay, isManual)")
                        db.execSQL(
                            "CREATE TABLE user_settings (id INTEGER NOT NULL PRIMARY KEY, reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL, notificationsEnabled INTEGER NOT NULL, themeMode TEXT NOT NULL, lastDailyNotificationEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE health_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventType TEXT NOT NULL, title TEXT NOT NULL, scheduledEpochDay INTEGER NOT NULL, eventHour INTEGER NOT NULL, eventMinute INTEGER NOT NULL, doseQuantity INTEGER NOT NULL DEFAULT 1, location TEXT NOT NULL, notes TEXT NOT NULL, reminderOption TEXT NOT NULL, customReminderHour INTEGER NOT NULL, customReminderMinute INTEGER NOT NULL, reminderTriggerMillis INTEGER NOT NULL, isCompleted INTEGER NOT NULL, completedAtMillis INTEGER, createdAtMillis INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS index_health_events_scheduledEpochDay ON health_events (scheduledEpochDay)"
                        )
                        db.execSQL(
                            "INSERT INTO user_settings (id, reminderHour, reminderMinute, notificationsEnabled, themeMode, lastDailyNotificationEpochDay) VALUES (1, 9, 15, 1, 'DARK', -1)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8
            )
            .allowMainThreadQueries()
            .build()

        runTest {
            val settings = migratedDb.userSettingsDao().getSettings()!!
            assertEquals(9, settings.reminderHour)
            assertEquals(15, settings.reminderMinute)
            assertEquals(ThemeMode.DARK, settings.themeMode)
            assertEquals(com.example.domain.model.NotificationSoundSource.DEFAULT, settings.notificationSoundSource)
            assertNull(settings.notificationSoundUri)
            assertEquals(1, settings.notificationChannelVersion)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `changing notification sound bumps channel version without duplicates and missing file reverts safely to default`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initial = repository.getSettings()
        com.example.reminder.NotificationSoundManager.ensureChannelsForSettings(context, initial)

        val systemTone = com.example.reminder.SoundSelection(
            source = com.example.domain.model.NotificationSoundSource.SYSTEM,
            uriString = "content://media/internal/audio/media/999",
            title = "آهنگ اعلان"
        )
        val applied = com.example.reminder.NotificationSoundManager.applySoundSelection(
            context = context,
            repository = repository,
            selection = systemTone
        )
        assertEquals(2, applied.settings.notificationChannelVersion)
        assertEquals(com.example.domain.model.NotificationSoundSource.SYSTEM, applied.settings.notificationSoundSource)

        // Applying exact same sound again must NOT create duplicate channel version
        val reapplied = com.example.reminder.NotificationSoundManager.applySoundSelection(
            context = context,
            repository = repository,
            selection = systemTone
        )
        assertEquals(2, reapplied.settings.notificationChannelVersion)

        // Missing/deleted custom file must cleanly fall back to DEFAULT without crashing
        repository.updateNotificationSound(
            source = com.example.domain.model.NotificationSoundSource.CUSTOM_FILE,
            uriString = "content://com.example.nonexistent.provider/deleted_tone.mp3",
            title = "deleted_tone.mp3",
            channelVersion = 2
        )
        val verification = com.example.reminder.NotificationSoundManager.verifyAndHealConfiguredSound(context, repository)
        assertEquals("deleted_tone.mp3", verification.revertedFromTitle)
        assertEquals(com.example.domain.model.NotificationSoundSource.DEFAULT, verification.settings.notificationSoundSource)
        assertNull(verification.settings.notificationSoundUri)
        assertTrue(verification.settings.notificationChannelVersion >= 3)
    }

    @Test
    fun `migration 4 to 5 preserves v4 settings and initializes appFont to VAZIRMATN`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_v4_v5.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE medications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, isUnlimited INTEGER NOT NULL, totalQuantity INTEGER NOT NULL, remainingQuantity INTEGER NOT NULL, intervalDays INTEGER NOT NULL, startEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, createdEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE dose_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicationId INTEGER, medicationNameSnapshot TEXT NOT NULL, isManual INTEGER NOT NULL, doseQuantity INTEGER NOT NULL, scheduledEpochDay INTEGER NOT NULL, status TEXT NOT NULL, initialReminderHour INTEGER NOT NULL, initialReminderMinute INTEGER NOT NULL, snoozeUntilMillis INTEGER, takenCount INTEGER NOT NULL, takenAtMillis INTEGER, autoGeneratedPast INTEGER NOT NULL, notes TEXT NOT NULL DEFAULT '')"
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId ON dose_records (medicationId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_scheduledEpochDay ON dose_records (scheduledEpochDay)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId_scheduledEpochDay_isManual ON dose_records (medicationId, scheduledEpochDay, isManual)")
                        db.execSQL(
                            "CREATE TABLE user_settings (id INTEGER NOT NULL PRIMARY KEY, reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL, notificationsEnabled INTEGER NOT NULL, themeMode TEXT NOT NULL, lastDailyNotificationEpochDay INTEGER NOT NULL, notificationSoundSource TEXT NOT NULL DEFAULT 'DEFAULT', notificationSoundUri TEXT, notificationSoundTitle TEXT NOT NULL DEFAULT '', notificationChannelVersion INTEGER NOT NULL DEFAULT 1)"
                        )
                        db.execSQL(
                            "CREATE TABLE health_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventType TEXT NOT NULL, title TEXT NOT NULL, scheduledEpochDay INTEGER NOT NULL, eventHour INTEGER NOT NULL, eventMinute INTEGER NOT NULL, doseQuantity INTEGER NOT NULL DEFAULT 1, location TEXT NOT NULL, notes TEXT NOT NULL, reminderOption TEXT NOT NULL, customReminderHour INTEGER NOT NULL, customReminderMinute INTEGER NOT NULL, reminderTriggerMillis INTEGER NOT NULL, isCompleted INTEGER NOT NULL, completedAtMillis INTEGER, createdAtMillis INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS index_health_events_scheduledEpochDay ON health_events (scheduledEpochDay)"
                        )
                        db.execSQL(
                            "INSERT INTO user_settings (id, reminderHour, reminderMinute, notificationsEnabled, themeMode, lastDailyNotificationEpochDay, notificationSoundSource, notificationSoundUri, notificationSoundTitle, notificationChannelVersion) VALUES (1, 8, 45, 1, 'DARK', -1, 'SYSTEM', 'content://tone/1', 'Chime', 2)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8
            )
            .allowMainThreadQueries()
            .build()

        runTest {
            val settings = migratedDb.userSettingsDao().getSettings()!!
            assertEquals(8, settings.reminderHour)
            assertEquals(ThemeMode.DARK, settings.themeMode)
            assertEquals("Chime", settings.notificationSoundTitle)
            assertEquals(AppFontFamily.VAZIRMATN, settings.appFont)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `appFont and laser facial calendar events persist independently and roundtrip via backup`() = runTest {
        val today = JalaliDate(1405, 9, 21).toEpochDay()
        repository.updateAppFont(AppFontFamily.ORDIBEHESHT)
        assertEquals(AppFontFamily.ORDIBEHESHT, repository.settingsFlow.first().appFont)

        val laser = repository.saveHealthEvent(
            HealthEvent(
                eventType = HealthEventType.LASER_APPOINTMENT,
                title = "جلسه سوم لیزر",
                scheduledEpochDay = today + 3,
                eventHour = 16,
                eventMinute = 30,
                location = "کلینیک مهر",
                notes = "بدون کرم"
            )
        )
        val facial = repository.saveHealthEvent(
            HealthEvent(
                eventType = HealthEventType.FACIAL_APPOINTMENT,
                title = "فیشیال ماهانه",
                scheduledEpochDay = today + 1,
                eventHour = 11,
                eventMinute = 0,
                location = "مرکز رز"
            )
        )
        assertTrue(laser.id > 0L && facial.id > 0L)
        assertTrue(repository.medicationsFlow.first().isEmpty())

        val history = repository.observeHistoryEntries(today).first()
        assertEquals(listOf("فیشیال ماهانه", "جلسه سوم لیزر"), history.map { it.title })

        val json = BackupManager.serialize(
            settings = repository.getSettingsRaw(),
            medications = repository.getAllMedicationsRaw(),
            doseRecords = repository.getAllDoseRecordsRaw(),
            calendarEvents = repository.getAllHealthEventsRaw()
        )
        repository.resetAllData()
        assertEquals(AppFontFamily.VAZIRMATN, repository.settingsFlow.first().appFont)

        val snapshot = BackupManager.parseAndValidate(json).getOrThrow()
        repository.replaceAllDataFromBackup(
            medications = snapshot.medications,
            doseRecords = snapshot.doseRecords,
            healthEvents = snapshot.calendarEvents,
            settings = snapshot.settings,
            todayEpochDay = today
        )
        assertEquals(AppFontFamily.ORDIBEHESHT, repository.settingsFlow.first().appFont)
        assertEquals(2, repository.allEventsFlow.first().size)
    }

    @Test
    fun `migration 5 to 6 preserves dose records and initializes missedPromptResolved to false`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_v5_v6.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE medications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, isUnlimited INTEGER NOT NULL, totalQuantity INTEGER NOT NULL, remainingQuantity INTEGER NOT NULL, intervalDays INTEGER NOT NULL, startEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, createdEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE dose_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicationId INTEGER, medicationNameSnapshot TEXT NOT NULL, isManual INTEGER NOT NULL, doseQuantity INTEGER NOT NULL, scheduledEpochDay INTEGER NOT NULL, status TEXT NOT NULL, initialReminderHour INTEGER NOT NULL, initialReminderMinute INTEGER NOT NULL, snoozeUntilMillis INTEGER, takenCount INTEGER NOT NULL, takenAtMillis INTEGER, autoGeneratedPast INTEGER NOT NULL, notes TEXT NOT NULL DEFAULT '')"
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId ON dose_records (medicationId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_scheduledEpochDay ON dose_records (scheduledEpochDay)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId_scheduledEpochDay_isManual ON dose_records (medicationId, scheduledEpochDay, isManual)")
                        db.execSQL(
                            "CREATE TABLE user_settings (id INTEGER NOT NULL PRIMARY KEY, reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL, notificationsEnabled INTEGER NOT NULL, themeMode TEXT NOT NULL, appFont TEXT NOT NULL DEFAULT 'VAZIRMATN', lastDailyNotificationEpochDay INTEGER NOT NULL, notificationSoundSource TEXT NOT NULL DEFAULT 'DEFAULT', notificationSoundUri TEXT, notificationSoundTitle TEXT NOT NULL DEFAULT '', notificationChannelVersion INTEGER NOT NULL DEFAULT 1)"
                        )
                        db.execSQL(
                            "CREATE TABLE health_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventType TEXT NOT NULL, title TEXT NOT NULL, scheduledEpochDay INTEGER NOT NULL, eventHour INTEGER NOT NULL, eventMinute INTEGER NOT NULL, doseQuantity INTEGER NOT NULL DEFAULT 1, location TEXT NOT NULL, notes TEXT NOT NULL, reminderOption TEXT NOT NULL, customReminderHour INTEGER NOT NULL, customReminderMinute INTEGER NOT NULL, reminderTriggerMillis INTEGER NOT NULL, isCompleted INTEGER NOT NULL, completedAtMillis INTEGER, createdAtMillis INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS index_health_events_scheduledEpochDay ON health_events (scheduledEpochDay)"
                        )
                        db.execSQL(
                            "INSERT INTO dose_records (id, medicationId, medicationNameSnapshot, isManual, doseQuantity, scheduledEpochDay, status, initialReminderHour, initialReminderMinute, snoozeUntilMillis, takenCount, takenAtMillis, autoGeneratedPast, notes) VALUES (1, 10, 'ویتامین D', 0, 1, 19999, 'PENDING', 12, 0, NULL, 0, NULL, 0, '')"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8
            )
            .allowMainThreadQueries()
            .build()

        runTest {
            val rec = migratedDb.doseRecordDao().getRecordById(1)!!
            assertEquals("ویتامین D", rec.medicationNameSnapshot)
            assertFalse(rec.missedPromptResolved)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `missed past dose take today reschedules from today without auto-taking or duplicating`() = runTest {
        val yesterday = 20_000L
        val today = 20_001L
        val medId = repository.addMedication(
            name = "ویتامین D",
            isUnlimited = false,
            totalQuantity = 10,
            intervalDays = 3,
            startEpochDay = yesterday,
            confirmPastDoses = false,
            todayEpochDay = yesterday
        )

        // User did not mark yesterday's dose as taken; now it is today.
        repository.ensureTodayDosesMaterialized(today)
        assertTrue(repository.observeTodayDoses(today).first().isEmpty())

        val unresolved = repository.observeUnresolvedMissedPastDoses(today).first()
        assertEquals(1, unresolved.size)
        assertEquals(yesterday, unresolved.first().scheduledEpochDay)

        // Action 1: "امروز مصرفش می‌کنم"
        repository.takeMissedMedicationToday(
            medicationId = medId,
            scheduledEpochDay = yesterday,
            todayEpochDay = today
        )

        // Must be cleared from unresolved missed list
        assertTrue(repository.observeUnresolvedMissedPastDoses(today).first().isEmpty())

        // Must NOT decrement inventory or mark anything TAKEN automatically
        val updatedMed = repository.medicationsFlow.first().first { it.id == medId }
        assertEquals(10, updatedMed.remainingQuantity)
        assertEquals(today, updatedMed.startEpochDay)

        // Today now has 1 PENDING dose (not TAKEN, not duplicated)
        val todayDoses = repository.observeTodayDoses(today).first()
        assertEquals(1, todayDoses.size)
        assertEquals(DoseStatus.PENDING, todayDoses.first().status)

        // Next scheduled dose is today + 3 (shifted), NOT yesterday + 3
        assertFalse(repository.hasScheduledDosesOnDay(today + 2, today))
        assertTrue(repository.hasScheduledDosesOnDay(today + 3, today))

        // History preserves yesterday accurately as MISSED with no duplicate dose_records
        val allRecords = repository.getAllDoseRecordsRaw().filter { it.medicationId == medId }
        assertEquals(2, allRecords.size)
        assertEquals(DoseStatus.MISSED, allRecords.first { it.scheduledEpochDay == yesterday }.status)
        assertEquals(DoseStatus.PENDING, allRecords.first { it.scheduledEpochDay == today }.status)
    }

    @Test
    fun `missed past dose already taken records consumption once and preserves original schedule`() = runTest {
        val twoDaysAgo = 19_999L
        val today = 20_001L
        // Created twoDaysAgo, every 3 days: past dose = 19_999 (unmaterialized), next future dose = 20_002 (today + 1)
        val medId = repository.addMedication(
            name = "فولیک اسید",
            isUnlimited = false,
            totalQuantity = 5,
            intervalDays = 3,
            startEpochDay = twoDaysAgo,
            confirmPastDoses = false,
            todayEpochDay = twoDaysAgo
        )

        val unresolved = repository.observeUnresolvedMissedPastDoses(today).first()
        assertEquals(1, unresolved.size)
        assertEquals(twoDaysAgo, unresolved.first().scheduledEpochDay)

        // Action 2: "قبلاً مصرف کرده‌ام اما ثبت نکرده‌ام" (calling twice stays idempotent)
        repository.recordMissedMedicationAlreadyTaken(medId, twoDaysAgo, today)
        repository.recordMissedMedicationAlreadyTaken(medId, twoDaysAgo, today)

        assertTrue(repository.observeUnresolvedMissedPastDoses(today).first().isEmpty())
        val med = repository.medicationsFlow.first().first { it.id == medId }
        assertEquals(4, med.remainingQuantity)
        assertEquals(twoDaysAgo, med.startEpochDay)
        assertTrue(repository.hasScheduledDosesOnDay(twoDaysAgo + 3, today))

        val medRecords = repository.getAllDoseRecordsRaw().filter { it.medicationId == medId }
        assertEquals(1, medRecords.size)
        assertEquals(DoseStatus.TAKEN, medRecords.first().status)
    }

    @Test
    fun `missed past dose continue previous schedule resolves prompt without modifying inventory or schedule`() = runTest {
        val yesterday = 20_000L
        val today = 20_001L
        val medId = repository.addMedication(
            name = "قرص روی",
            isUnlimited = false,
            totalQuantity = 8,
            intervalDays = 3,
            startEpochDay = yesterday,
            confirmPastDoses = false,
            todayEpochDay = yesterday
        )

        val unresolved = repository.observeUnresolvedMissedPastDoses(today).first()
        assertEquals(1, unresolved.size)

        // Action 3: "طبق برنامه قبلی ادامه پیدا کند"
        repository.continuePreviousScheduleForMissed(medId, yesterday)

        assertTrue(repository.observeUnresolvedMissedPastDoses(today).first().isEmpty())
        val med = repository.medicationsFlow.first().first { it.id == medId }
        assertEquals(8, med.remainingQuantity)
        assertEquals(yesterday, med.startEpochDay)
        assertTrue(repository.observeTodayDoses(today).first().isEmpty())
        assertTrue(repository.hasScheduledDosesOnDay(yesterday + 3, today))

        val rec = repository.getAllDoseRecordsRaw().single { it.medicationId == medId }
        assertEquals(DoseStatus.MISSED, rec.status)
        assertTrue(rec.missedPromptResolved)
    }

    @Test
    fun `migration 6 to 7 preserves existing settings and initializes smart reminder defaults OFF and 2h`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_v6_v7.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE medications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, isUnlimited INTEGER NOT NULL, totalQuantity INTEGER NOT NULL, remainingQuantity INTEGER NOT NULL, intervalDays INTEGER NOT NULL, startEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, createdEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE dose_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicationId INTEGER, medicationNameSnapshot TEXT NOT NULL, isManual INTEGER NOT NULL, doseQuantity INTEGER NOT NULL, scheduledEpochDay INTEGER NOT NULL, status TEXT NOT NULL, initialReminderHour INTEGER NOT NULL, initialReminderMinute INTEGER NOT NULL, snoozeUntilMillis INTEGER, takenCount INTEGER NOT NULL, takenAtMillis INTEGER, autoGeneratedPast INTEGER NOT NULL, notes TEXT NOT NULL DEFAULT '', missedPromptResolved INTEGER NOT NULL DEFAULT 0)"
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId ON dose_records (medicationId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_scheduledEpochDay ON dose_records (scheduledEpochDay)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId_scheduledEpochDay_isManual ON dose_records (medicationId, scheduledEpochDay, isManual)")
                        db.execSQL(
                            "CREATE TABLE user_settings (id INTEGER NOT NULL PRIMARY KEY, reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL, notificationsEnabled INTEGER NOT NULL, themeMode TEXT NOT NULL, appFont TEXT NOT NULL DEFAULT 'IRAN_YEKAN', lastDailyNotificationEpochDay INTEGER NOT NULL, notificationSoundSource TEXT NOT NULL DEFAULT 'DEFAULT', notificationSoundUri TEXT, notificationSoundTitle TEXT NOT NULL DEFAULT '', notificationChannelVersion INTEGER NOT NULL DEFAULT 1)"
                        )
                        db.execSQL(
                            "CREATE TABLE health_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventType TEXT NOT NULL, title TEXT NOT NULL, scheduledEpochDay INTEGER NOT NULL, eventHour INTEGER NOT NULL, eventMinute INTEGER NOT NULL, doseQuantity INTEGER NOT NULL DEFAULT 1, location TEXT NOT NULL, notes TEXT NOT NULL, reminderOption TEXT NOT NULL, customReminderHour INTEGER NOT NULL, customReminderMinute INTEGER NOT NULL, reminderTriggerMillis INTEGER NOT NULL, isCompleted INTEGER NOT NULL, completedAtMillis INTEGER, createdAtMillis INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS index_health_events_scheduledEpochDay ON health_events (scheduledEpochDay)"
                        )
                        db.execSQL(
                            "INSERT INTO user_settings (id, reminderHour, reminderMinute, notificationsEnabled, themeMode, appFont, lastDailyNotificationEpochDay, notificationSoundSource, notificationSoundUri, notificationSoundTitle, notificationChannelVersion) VALUES (1, 10, 30, 1, 'LIGHT', 'LALEZAR', -1, 'DEFAULT', NULL, '', 1)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8
            )
            .allowMainThreadQueries()
            .build()

        runTest {
            val settings = migratedDb.userSettingsDao().getSettings()!!
            assertEquals(10, settings.reminderHour)
            assertEquals(AppFontFamily.LALEZAR, settings.appFont)
            assertFalse(settings.smartReminderEnabled)
            assertEquals(2, settings.smartReminderIntervalHours)
            assertEquals(-1L, settings.smartReminderActiveEpochDay)
            assertEquals(0L, settings.smartReminderNextTriggerMillis)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `smart reminder settings guard interval when off and persist via backup`() = runTest {
        val today = JalaliCalendar.todayEpochDay()
        // Default OFF, 2h; changing interval while OFF must NOT apply
        assertFalse(repository.getSettings().smartReminderEnabled)
        assertEquals(2, repository.getSettings().smartReminderIntervalHours)
        repository.updateSmartReminderIntervalHours(6, todayEpochDay = today)
        assertEquals(2, repository.getSettings().smartReminderIntervalHours)

        // Enable Smart Reminder and select 5 hours
        repository.updateSmartReminderEnabled(true)
        repository.updateSmartReminderIntervalHours(5, todayEpochDay = today)
        val saved = repository.getSettings()
        assertTrue(saved.smartReminderEnabled)
        assertEquals(5, saved.smartReminderIntervalHours)

        // Verify backup serialization + restore preserves Smart Reminder config
        val json = BackupManager.serialize(
            settings = repository.getSettingsRaw(),
            medications = repository.getAllMedicationsRaw(),
            doseRecords = repository.getAllDoseRecordsRaw(),
            calendarEvents = repository.getAllHealthEventsRaw()
        )
        repository.resetAllData()
        assertFalse(repository.getSettings().smartReminderEnabled)
        assertEquals(2, repository.getSettings().smartReminderIntervalHours)

        val snapshot = BackupManager.parseAndValidate(json).getOrThrow()
        repository.replaceAllDataFromBackup(
            medications = snapshot.medications,
            doseRecords = snapshot.doseRecords,
            healthEvents = snapshot.calendarEvents,
            settings = snapshot.settings,
            todayEpochDay = today
        )
        assertTrue(repository.getSettings().smartReminderEnabled)
        assertEquals(5, repository.getSettings().smartReminderIntervalHours)
    }

    @Test
    fun `smart reminder OFF keeps normal reminder flow unchanged without scheduling smart alarms`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val today = JalaliCalendar.todayEpochDay()
        val now = 1_800_000_000_000L
        repository.addMedication(
            name = "قرص عادی",
            isUnlimited = true,
            totalQuantity = 0,
            intervalDays = 1,
            startEpochDay = today,
            confirmPastDoses = false,
            todayEpochDay = today
        )
        assertFalse(repository.getSettings().smartReminderEnabled)

        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_DAILY_REMINDER
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = now
        )

        // Normal notification posted once, NO smart alarm scheduled
        assertEquals(1, shadowNotificationManager.allNotifications.size)
        assertEquals(
            "یادآوری مصرف دارو",
            shadowNotificationManager.allNotifications.first().extras.getString(Notification.EXTRA_TITLE)
        )
        val smartAlarms = shadowAlarmManager.scheduledAlarms.filter { alarm ->
            Shadows.shadowOf(alarm.operation).savedIntent.action == ReminderScheduler.ACTION_SMART_REMINDER
        }
        assertTrue(smartAlarms.isEmpty())
    }

    @Test
    fun `smart reminder repeats when ignored, avoids duplicates, and recovers across app close and device reboot`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val today = JalaliCalendar.todayEpochDay()
        val t0 = 1_800_000_000_000L
        repository.updateSmartReminderEnabled(true)
        repository.updateSmartReminderIntervalHours(2, todayEpochDay = today, nowMillis = t0)
        repository.addMedication(
            name = "زینک پلاس",
            isUnlimited = false,
            totalQuantity = 10,
            intervalDays = 1,
            startEpochDay = today,
            confirmPastDoses = false,
            todayEpochDay = today
        )

        // 1. Daily notification fires while app is closed -> posts notification & schedules +2h smart alarm
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_DAILY_REMINDER
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = t0
        )

        val firstSmartTrigger = t0 + 2 * 3_600_000L
        assertEquals(1, shadowNotificationManager.allNotifications.size)
        val smartAlarmsAfterDaily = shadowAlarmManager.scheduledAlarms.filter {
            Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_SMART_REMINDER
        }
        assertEquals(1, smartAlarmsAfterDaily.size)
        assertEquals(firstSmartTrigger, smartAlarmsAfterDaily.first().triggerAtTime)

        // 2. Simulate device reboot before firstSmartTrigger: clear AlarmManager, then deliver BOOT_COMPLETED
        shadowAlarmManager.scheduledAlarms.clear()
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = Intent.ACTION_BOOT_COMPLETED
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = t0 + 30 * 60_000L
        )
        val restoredSmartAlarm = shadowAlarmManager.scheduledAlarms.filter {
            Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_SMART_REMINDER
        }
        assertEquals(1, restoredSmartAlarm.size)
        assertEquals(firstSmartTrigger, restoredSmartAlarm.first().triggerAtTime)

        // 3. Stale trigger intent must be ignored (no duplicate fire)
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_SMART_REMINDER
                putExtra(ReminderScheduler.EXTRA_SMART_EXPECTED_TRIGGER, firstSmartTrigger - 999L)
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = firstSmartTrigger
        )
        assertEquals(0, repository.getSettings().smartReminderAttemptCount)

        // 4. First Smart Reminder fires at +2h -> replaces notification (no stacking!) & schedules +2h next
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_SMART_REMINDER
                putExtra(ReminderScheduler.EXTRA_SMART_EXPECTED_TRIGGER, firstSmartTrigger)
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = firstSmartTrigger
        )
        assertEquals(1, shadowNotificationManager.allNotifications.size)
        assertEquals(
            "یادآور هوشمند مصرف دارو",
            shadowNotificationManager.allNotifications.first().extras.getString(Notification.EXTRA_TITLE)
        )
        assertEquals(1, repository.getSettings().smartReminderAttemptCount)
        val secondSmartTrigger = firstSmartTrigger + 2 * 3_600_000L
        assertEquals(secondSmartTrigger, repository.getSettings().smartReminderNextTriggerMillis)

        // 5. User changes interval from 2h to 4h -> applies cleanly to subsequent smart reminders
        repository.updateSmartReminderIntervalHours(
            hours = 4,
            todayEpochDay = today,
            nowMillis = firstSmartTrigger + 10 * 60_000L
        )
        assertEquals(4, repository.getSettings().smartReminderIntervalHours)
        assertEquals(firstSmartTrigger + 4 * 3_600_000L, repository.getSettings().smartReminderNextTriggerMillis)

        // 6. User taps "خوردم" on the notification while app is closed -> marks taken, decrements stock, stops chain
        val pendingDose = repository.getPendingDosesForDay(today).single()
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_NOTIFICATION_MARK_TAKEN
                putExtra(ReminderScheduler.EXTRA_DOSE_ID, pendingDose.id)
                putExtra(ReminderScheduler.EXTRA_EPOCH_DAY, today)
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = firstSmartTrigger + 15 * 60_000L
        )

        assertTrue(repository.getPendingDosesForDay(today).isEmpty())
        assertEquals(9, repository.medicationsFlow.first().single().remainingQuantity)
        assertEquals(-1L, repository.getSettings().smartReminderActiveEpochDay)
        assertEquals(0L, repository.getSettings().smartReminderNextTriggerMillis)
        assertTrue(shadowNotificationManager.allNotifications.isEmpty())
    }

    @Test
    fun `choosing snooze from notification or app stops smart reminder chain and runs normal snooze`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val today = JalaliCalendar.todayEpochDay()
        val t0 = 1_800_000_000_000L
        repository.updateSmartReminderEnabled(true)
        repository.updateSmartReminderIntervalHours(3, todayEpochDay = today, nowMillis = t0)
        repository.addMedication(
            name = "ویتامین B12",
            isUnlimited = true,
            totalQuantity = 0,
            intervalDays = 1,
            startEpochDay = today,
            confirmPastDoses = false,
            todayEpochDay = today
        )

        // Daily reminder fires -> smart chain starts
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_DAILY_REMINDER
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = t0
        )
        assertEquals(today, repository.getSettings().smartReminderActiveEpochDay)

        // User chooses "بعداً یادآوری کن" from notification action
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_NOTIFICATION_SNOOZE
                putExtra(ReminderScheduler.EXTRA_EPOCH_DAY, today)
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = t0 + 5 * 60_000L
        )

        // Smart chain MUST stop, and standard SNOOZE_REMINDER alarm MUST be scheduled
        assertEquals(-1L, repository.getSettings().smartReminderActiveEpochDay)
        assertEquals(0L, repository.getSettings().smartReminderNextTriggerMillis)
        val snoozeAlarms = shadowAlarmManager.scheduledAlarms.filter {
            Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_SNOOZE_REMINDER
        }
        val smartAlarms = shadowAlarmManager.scheduledAlarms.filter {
            Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_SMART_REMINDER
        }
        assertEquals(1, snoozeAlarms.size)
        assertTrue(smartAlarms.isEmpty())

        // Later snooze fires -> normal notification shows without restarting smart chain
        val snoozeFireTime = snoozeAlarms.first().triggerAtTime
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_SNOOZE_REMINDER
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = snoozeFireTime
        )
        assertEquals(1, shadowNotificationManager.allNotifications.size)
        assertEquals(
            "یادآوری مصرف دارو",
            shadowNotificationManager.allNotifications.first().extras.getString(Notification.EXTRA_TITLE)
        )
        assertEquals(-1L, repository.getSettings().smartReminderActiveEpochDay)
    }

    @Test
    fun `in-app markDoseTaken cancels active smart reminder and overdue reboot recovers cleanly`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val today = JalaliCalendar.todayEpochDay()
        val t0 = 1_800_000_000_000L
        repository.updateSmartReminderEnabled(true)
        repository.updateSmartReminderIntervalHours(2, todayEpochDay = today, nowMillis = t0)
        repository.addMedication(
            name = "آسپرین",
            isUnlimited = false,
            totalQuantity = 10,
            intervalDays = 1,
            startEpochDay = today,
            confirmPastDoses = false,
            todayEpochDay = today
        )

        // Daily reminder fires -> smart chain starts for t0 + 2h
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_DAILY_REMINDER
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = t0
        )
        assertEquals(today, repository.getSettings().smartReminderActiveEpochDay)

        // Phone was off past +2h and boots back at t0 + 2.5h -> sends single overdue smart reminder & schedules +2h
        val bootTime = t0 + 150 * 60_000L
        shadowAlarmManager.scheduledAlarms.clear()
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = Intent.ACTION_BOOT_COMPLETED
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = bootTime
        )
        assertEquals(1, shadowNotificationManager.allNotifications.size)
        assertEquals(1, repository.getSettings().smartReminderAttemptCount)
        assertEquals(bootTime + 2 * 3_600_000L, repository.getSettings().smartReminderNextTriggerMillis)

        // User opens app and marks dose TAKEN inside Today tab
        val dose = repository.getPendingDosesForDay(today).single()
        assertTrue(repository.markDoseTaken(dose.id))
        ReminderScheduler.syncReminders(
            context = app,
            repository = repository,
            isSystemWakeUp = false,
            nowMillis = bootTime + 60_000L,
            todayEpochDay = today
        )
        assertEquals(-1L, repository.getSettings().smartReminderActiveEpochDay)
        assertEquals(0L, repository.getSettings().smartReminderNextTriggerMillis)
        assertTrue(
            shadowAlarmManager.scheduledAlarms.none {
                Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_SMART_REMINDER
            }
        )
    }

    @Test
    fun `migration 7 to 8 preserves existing tables and creates hourly medications and dose records tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_v7_v8.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE medications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, isUnlimited INTEGER NOT NULL, totalQuantity INTEGER NOT NULL, remainingQuantity INTEGER NOT NULL, intervalDays INTEGER NOT NULL, startEpochDay INTEGER NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, createdEpochDay INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE dose_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicationId INTEGER, medicationNameSnapshot TEXT NOT NULL, isManual INTEGER NOT NULL, doseQuantity INTEGER NOT NULL, scheduledEpochDay INTEGER NOT NULL, status TEXT NOT NULL, initialReminderHour INTEGER NOT NULL, initialReminderMinute INTEGER NOT NULL, snoozeUntilMillis INTEGER, takenCount INTEGER NOT NULL, takenAtMillis INTEGER, autoGeneratedPast INTEGER NOT NULL, notes TEXT NOT NULL DEFAULT '', missedPromptResolved INTEGER NOT NULL DEFAULT 0)"
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId ON dose_records (medicationId)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_scheduledEpochDay ON dose_records (scheduledEpochDay)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_records_medicationId_scheduledEpochDay_isManual ON dose_records (medicationId, scheduledEpochDay, isManual)")
                        db.execSQL(
                            "CREATE TABLE user_settings (id INTEGER NOT NULL PRIMARY KEY, reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL, notificationsEnabled INTEGER NOT NULL, themeMode TEXT NOT NULL, appFont TEXT NOT NULL DEFAULT 'VAZIRMATN', lastDailyNotificationEpochDay INTEGER NOT NULL, notificationSoundSource TEXT NOT NULL DEFAULT 'DEFAULT', notificationSoundUri TEXT, notificationSoundTitle TEXT NOT NULL DEFAULT '', notificationChannelVersion INTEGER NOT NULL DEFAULT 1, smartReminderEnabled INTEGER NOT NULL DEFAULT 0, smartReminderIntervalHours INTEGER NOT NULL DEFAULT 2, smartReminderActiveEpochDay INTEGER NOT NULL DEFAULT -1, smartReminderNextTriggerMillis INTEGER NOT NULL DEFAULT 0, smartReminderLastShownMillis INTEGER NOT NULL DEFAULT 0, smartReminderAttemptCount INTEGER NOT NULL DEFAULT 0)"
                        )
                        db.execSQL(
                            "CREATE TABLE health_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventType TEXT NOT NULL, title TEXT NOT NULL, scheduledEpochDay INTEGER NOT NULL, eventHour INTEGER NOT NULL, eventMinute INTEGER NOT NULL, doseQuantity INTEGER NOT NULL DEFAULT 1, location TEXT NOT NULL, notes TEXT NOT NULL, reminderOption TEXT NOT NULL, customReminderHour INTEGER NOT NULL, customReminderMinute INTEGER NOT NULL, reminderTriggerMillis INTEGER NOT NULL, isCompleted INTEGER NOT NULL, completedAtMillis INTEGER, createdAtMillis INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS index_health_events_scheduledEpochDay ON health_events (scheduledEpochDay)"
                        )
                        db.execSQL(
                            "INSERT INTO medications (id, name, isUnlimited, totalQuantity, remainingQuantity, intervalDays, startEpochDay, isActive, createdAtMillis, createdEpochDay) VALUES (1, 'قرص روزانه', 0, 10, 8, 1, 20000, 1, 1000, 20000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_7_8)
            .allowMainThreadQueries()
            .build()

        runTest {
            assertEquals(1, migratedDb.medicationDao().getAllMedications().size)
            assertTrue(migratedDb.hourlyMedicationDao().getAllHourlyMedications().isEmpty())
            assertTrue(migratedDb.hourlyDoseRecordDao().getAllHourlyRecords().isEmpty())
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `hourly med past confirmation, atomic mark taken, inventory depletion, and revert work accurately`() = runTest {
        val today = JalaliDate(1405, 9, 21).toEpochDay()
        val startYesterday12 = JalaliCalendar.millisFromEpochDayAndTime(today - 1L, 12, 0)
        val nowToday15 = JalaliCalendar.millisFromEpochDayAndTime(today, 15, 0)

        // Start yesterday 12:00 every 6h -> past at now=today 15:00: yesterday 12:00, 18:00, today 00:00, 06:00, 12:00 = 5 doses
        // Total = 7 -> remaining = 2, next active = today 18:00
        val medId = repository.addHourlyMedication(
            name = "سفالکسین ۵۰۰",
            isUnlimited = false,
            totalQuantity = 7,
            intervalHours = 6,
            startAtMillis = startYesterday12,
            confirmPastDoses = true,
            nowMillis = nowToday15
        )

        val medAfterCreate = repository.hourlyMedicationsFlow.first().single { it.id == medId }
        assertEquals(2, medAfterCreate.remainingQuantity)
        assertTrue(medAfterCreate.isActive)

        val pendingToday = repository.observeTodayHourlyDoses(today).first()
            .filter { it.status == DoseStatus.PENDING }
        assertEquals(1, pendingToday.size)
        assertEquals(18, pendingToday.first().scheduledHour)

        // Take 1st upcoming (today 18:00) -> idempotent double-tap only deducts 1
        val dose1Id = pendingToday.first().id
        val firstTake = repository.markHourlyDoseTaken(dose1Id, nowMillis = nowToday15 + 3 * 3_600_000L)
        assertTrue(firstTake.changed)
        assertFalse(repository.markHourlyDoseTaken(dose1Id, nowMillis = nowToday15 + 3 * 3_600_000L).changed)
        assertEquals(1, repository.hourlyMedicationsFlow.first().single { it.id == medId }.remainingQuantity)

        // Next dose materialized (tomorrow 00:00) -> take it hits remaining=0 -> med auto-deactivates
        val nextPending = repository.getPendingHourlyDosesForAlarms().single { it.hourlyMedicationId == medId }
        val finalTake = repository.markHourlyDoseTaken(nextPending.id, nowMillis = nextPending.scheduledAtMillis + 60_000L)
        assertTrue(finalTake.changed)
        val depletedMed = repository.hourlyMedicationsFlow.first().single { it.id == medId }
        assertEquals(0, depletedMed.remainingQuantity)
        assertFalse(depletedMed.isActive)
        assertTrue(repository.getPendingHourlyDosesForAlarms().isEmpty())

        // Reverting dose1 restores stock +1 and re-activates medication
        assertTrue(repository.revertHourlyDoseToPending(dose1Id, nowMillis = nowToday15 + 3 * 3_600_000L, todayEpochDay = today))
        val revertedMed = repository.hourlyMedicationsFlow.first().single { it.id == medId }
        assertEquals(1, revertedMed.remainingQuantity)
        assertTrue(revertedMed.isActive)
    }

    @Test
    fun `hourly alarm operates independently from daily notifications, repeats every 5 min on dismiss, and stops only on mark taken`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val today = JalaliDate(1405, 9, 21).toEpochDay()
        val now = JalaliCalendar.millisFromEpochDayAndTime(today, 14, 0)
        val firstAlarmAt = JalaliCalendar.millisFromEpochDayAndTime(today, 15, 0)

        // Disable daily notifications completely and enable Smart Reminder -> hourly alarm MUST STILL run
        repository.updateNotificationsEnabled(false)
        repository.addMedication(
            name = "داروی روزانه",
            isUnlimited = true,
            totalQuantity = 0,
            intervalDays = 1,
            startEpochDay = today,
            confirmPastDoses = false,
            todayEpochDay = today
        )
        val hourlyMedId = repository.addHourlyMedication(
            name = "آموکسی‌سیلین",
            isUnlimited = false,
            totalQuantity = 6,
            intervalHours = 6,
            startAtMillis = firstAlarmAt,
            confirmPastDoses = false,
            nowMillis = now
        )
        ReminderScheduler.syncReminders(
            context = app,
            repository = repository,
            isSystemWakeUp = false,
            nowMillis = now,
            todayEpochDay = today
        )

        // Daily alarm must be absent while notificationsEnabled == false, but hourly AlarmClock MUST be scheduled
        assertTrue(
            shadowAlarmManager.scheduledAlarms.none {
                Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_DAILY_REMINDER
            }
        )
        val scheduledHourly = shadowAlarmManager.scheduledAlarms.filter {
            Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_HOURLY_ALARM
        }.sortedBy { it.triggerAtTime }
        assertEquals(
            listOf(
                firstAlarmAt,
                JalaliCalendar.millisFromEpochDayAndTime(today, 21, 0)
            ),
            scheduledHourly.map { it.triggerAtTime }
        )
        val pendingDoseId = Shadows.shadowOf(scheduledHourly.first().operation).savedIntent
            .getLongExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, -1L)
        assertTrue(pendingDoseId > 0L)

        // Fire hourly alarm at 15:00 -> increments attemptCount, marks repeat active, schedules +5 min repeat, posts notification
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_HOURLY_ALARM
                putExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, pendingDoseId)
                putExtra(ReminderScheduler.EXTRA_HOURLY_EXPECTED_TRIGGER, firstAlarmAt)
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = firstAlarmAt
        )

        val afterFireRecord = repository.getHourlyDoseRecordById(pendingDoseId)!!
        assertEquals(1, afterFireRecord.alarmAttemptCount)
        assertTrue(afterFireRecord.isRepeatActive)
        assertEquals(firstAlarmAt + ReminderScheduler.HOURLY_REPEAT_INTERVAL_MILLIS, afterFireRecord.nextAlarmTriggerMillis)
        assertEquals(1, shadowNotificationManager.allNotifications.size)
        assertTrue(
            shadowNotificationManager.allNotifications.first().extras
                .getString(Notification.EXTRA_TITLE)!!
                .contains("آموکسی‌سیلین")
        )

        // Dismiss/silence alarm ring ONLY -> MUST NOT mark TAKEN, MUST NOT decrement stock, MUST keep +5 min repeat alarm!
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = ReminderScheduler.ACTION_HOURLY_ALARM_DISMISS
                putExtra(ReminderScheduler.EXTRA_HOURLY_DOSE_ID, pendingDoseId)
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = firstAlarmAt + 30_000L
        )
        val afterDismiss = repository.getHourlyDoseRecordById(pendingDoseId)!!
        assertEquals(DoseStatus.PENDING, afterDismiss.status)
        assertTrue(afterDismiss.isRepeatActive)
        assertEquals(6, repository.hourlyMedicationsFlow.first().single { it.id == hourlyMedId }.remainingQuantity)
        assertTrue(shadowNotificationManager.allNotifications.isEmpty())
        assertTrue(
            shadowAlarmManager.scheduledAlarms.any {
                val intent = Shadows.shadowOf(it.operation).savedIntent
                intent.action == ReminderScheduler.ACTION_HOURLY_ALARM &&
                    it.triggerAtTime == firstAlarmAt + ReminderScheduler.HOURLY_REPEAT_INTERVAL_MILLIS
            }
        )

        // Mark TAKEN inside app -> stops repeat, cancels alarm, deducts inventory, records TAKEN in History
        val actionResult = repository.markHourlyDoseTaken(pendingDoseId, nowMillis = firstAlarmAt + 2 * 60_000L)
        assertTrue(actionResult.changed)
        ReminderScheduler.cancelHourlyAlarms(app, actionResult.cancelledDoseIds)
        ReminderScheduler.syncHourlyAlarms(app, repository, isSystemWakeUp = false, nowMillis = firstAlarmAt + 2 * 60_000L, todayEpochDay = today)

        val takenRecord = repository.getHourlyDoseRecordById(pendingDoseId)!!
        assertEquals(DoseStatus.TAKEN, takenRecord.status)
        assertFalse(takenRecord.isRepeatActive)
        assertEquals(0L, takenRecord.nextAlarmTriggerMillis)
        assertEquals(5, repository.hourlyMedicationsFlow.first().single { it.id == hourlyMedId }.remainingQuantity)
        assertTrue(
            repository.observeHistoryEntries(today).first()
                .filterIsInstance<HistoryEntry.HourlyDoseEntry>()
                .any { it.dose.id == pendingDoseId && it.status == DoseStatus.TAKEN }
        )
    }

    @Test
    fun `deleting hourly med removes pending alarms while preserving taken history, and boot restores pending hourly alarms`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        val today = JalaliDate(1405, 9, 21).toEpochDay()
        val now = JalaliCalendar.millisFromEpochDayAndTime(today, 10, 0)
        val past08 = JalaliCalendar.millisFromEpochDayAndTime(today, 8, 0)

        val medId = repository.addHourlyMedication(
            name = "استامینوفن کدئین",
            isUnlimited = false,
            totalQuantity = 10,
            intervalHours = 6,
            startAtMillis = past08,
            confirmPastDoses = true,
            nowMillis = now
        )
        ReminderScheduler.syncHourlyAlarms(app, repository, isSystemWakeUp = false, nowMillis = now, todayEpochDay = today)

        // Simulate phone reboot -> AlarmManager wiped -> BOOT_COMPLETED must restore upcoming 14:00 alarm cleanly
        shadowAlarmManager.scheduledAlarms.clear()
        ReminderAlarmReceiver.processIntent(
            context = app,
            intent = Intent(app, ReminderAlarmReceiver::class.java).apply {
                action = Intent.ACTION_BOOT_COMPLETED
            },
            repository = repository,
            todayEpochDay = today,
            nowMillis = now + 60_000L
        )
        val restored = shadowAlarmManager.scheduledAlarms.filter {
            Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_HOURLY_ALARM
        }.sortedBy { it.triggerAtTime }
        assertEquals(
            listOf(
                JalaliCalendar.millisFromEpochDayAndTime(today, 14, 0),
                JalaliCalendar.millisFromEpochDayAndTime(today, 20, 0)
            ),
            restored.map { it.triggerAtTime }
        )

        // Delete hourly med -> cancels pending alarm, removes Today pending items, preserves past 08:00 TAKEN in History
        val cancelledIds = repository.deleteHourlyMedication(medId)
        ReminderScheduler.cancelHourlyAlarms(app, cancelledIds)

        assertTrue(repository.hourlyMedicationsFlow.first().isEmpty())
        assertTrue(repository.observeTodayHourlyDoses(today).first().isEmpty())
        assertTrue(
            shadowAlarmManager.scheduledAlarms.none {
                Shadows.shadowOf(it.operation).savedIntent.action == ReminderScheduler.ACTION_HOURLY_ALARM
            }
        )
        val preservedHistory = repository.observeHistoryEntries(today).first()
            .filterIsInstance<HistoryEntry.HourlyDoseEntry>()
        assertEquals(1, preservedHistory.size)
        assertEquals("استامینوفن کدئین", preservedHistory.first().title)
        assertEquals(DoseStatus.TAKEN, preservedHistory.first().status)
    }

    @Test
    fun `backup manager v4 roundtrips hourly medications and records while validating interval bounds`() = runTest {
        val today = JalaliDate(1405, 9, 21).toEpochDay()
        val now = JalaliCalendar.millisFromEpochDayAndTime(today, 10, 0)
        val medId = repository.addHourlyMedication(
            name = "شربت سرفه",
            isUnlimited = false,
            totalQuantity = 12,
            intervalHours = 8,
            startAtMillis = now,
            confirmPastDoses = false,
            nowMillis = now
        )
        val doseId = repository.getPendingHourlyDosesForAlarms()
            .filter { it.hourlyMedicationId == medId }
            .minBy { it.scheduledAtMillis }
            .id
        repository.markHourlyDoseTaken(doseId, nowMillis = now + 60_000L)

        val json = BackupManager.serialize(
            settings = repository.getSettingsRaw(),
            medications = repository.getAllMedicationsRaw(),
            doseRecords = repository.getAllDoseRecordsRaw(),
            calendarEvents = repository.getAllHealthEventsRaw(),
            hourlyMedications = repository.getAllHourlyMedicationsRaw(),
            hourlyDoseRecords = repository.getAllHourlyDoseRecordsRaw()
        )
        val snapshot = BackupManager.parseAndValidate(json).getOrThrow()
        assertEquals(BackupManager.CURRENT_SCHEMA_VERSION, snapshot.schemaVersion)
        assertEquals(1, snapshot.hourlyMedications.size)
        assertEquals("شربت سرفه", snapshot.hourlyMedications.first().name)
        assertEquals(8, snapshot.hourlyMedications.first().intervalHours)
        assertEquals(11, snapshot.hourlyMedications.first().remainingQuantity)
        assertTrue(snapshot.hourlyDoseRecords.any { it.status == DoseStatus.TAKEN })

        // Restore into empty DB works cleanly
        repository.resetAllData()
        assertTrue(repository.hourlyMedicationsFlow.first().isEmpty())
        repository.replaceAllDataFromBackup(
            medications = snapshot.medications,
            doseRecords = snapshot.doseRecords,
            healthEvents = snapshot.calendarEvents,
            settings = snapshot.settings,
            hourlyMedications = snapshot.hourlyMedications,
            hourlyDoseRecords = snapshot.hourlyDoseRecords,
            todayEpochDay = today,
            nowMillis = now + 120_000L
        )
        val restoredMed = repository.hourlyMedicationsFlow.first().single()
        assertEquals("شربت سرفه", restoredMed.name)
        assertEquals(11, restoredMed.remainingQuantity)

        // Reject invalid hourly interval (>= 24)
        val invalidIntervalJson = json.replace("\"intervalHours\": 8", "\"intervalHours\": 24")
        assertTrue(BackupManager.parseAndValidate(invalidIntervalJson).isFailure)
    }
}
