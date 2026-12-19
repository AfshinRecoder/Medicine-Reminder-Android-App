package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MedicationEntity::class,
        DoseRecordEntity::class,
        HealthEventEntity::class,
        UserSettingsEntity::class,
        HourlyMedicationEntity::class,
        HourlyDoseRecordEntity::class
    ],
    version = 8,
    exportSchema = false
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun medicationDao(): MedicationDao
    abstract fun doseRecordDao(): DoseRecordDao
    abstract fun healthEventDao(): HealthEventDao
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun hourlyMedicationDao(): HourlyMedicationDao
    abstract fun hourlyDoseRecordDao(): HourlyDoseRecordDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE dose_records ADD COLUMN notes TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS health_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        scheduledEpochDay INTEGER NOT NULL,
                        eventHour INTEGER NOT NULL,
                        eventMinute INTEGER NOT NULL,
                        location TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        reminderOption TEXT NOT NULL,
                        customReminderHour INTEGER NOT NULL,
                        customReminderMinute INTEGER NOT NULL,
                        reminderTriggerMillis INTEGER NOT NULL,
                        isCompleted INTEGER NOT NULL,
                        completedAtMillis INTEGER,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_health_events_scheduledEpochDay ON health_events (scheduledEpochDay)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE health_events ADD COLUMN doseQuantity INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    """
                    INSERT INTO health_events (
                        eventType,
                        title,
                        scheduledEpochDay,
                        eventHour,
                        eventMinute,
                        doseQuantity,
                        location,
                        notes,
                        reminderOption,
                        customReminderHour,
                        customReminderMinute,
                        reminderTriggerMillis,
                        isCompleted,
                        completedAtMillis,
                        createdAtMillis
                    )
                    SELECT
                        'MEDICATION',
                        medicationNameSnapshot,
                        scheduledEpochDay,
                        initialReminderHour,
                        initialReminderMinute,
                        CASE WHEN doseQuantity < 1 THEN 1 ELSE doseQuantity END,
                        '',
                        notes,
                        'CUSTOM_TIME',
                        initialReminderHour,
                        initialReminderMinute,
                        0,
                        CASE WHEN status = 'TAKEN' THEN 1 ELSE 0 END,
                        takenAtMillis,
                        COALESCE(takenAtMillis, 0)
                    FROM dose_records
                    WHERE isManual = 1
                    """.trimIndent()
                )
                db.execSQL("DELETE FROM dose_records WHERE isManual = 1")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN notificationSoundSource TEXT NOT NULL DEFAULT 'DEFAULT'"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN notificationSoundUri TEXT"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN notificationSoundTitle TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN notificationChannelVersion INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN appFont TEXT NOT NULL DEFAULT 'VAZIRMATN'"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE dose_records ADD COLUMN missedPromptResolved INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN smartReminderEnabled INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN smartReminderIntervalHours INTEGER NOT NULL DEFAULT 2"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN smartReminderActiveEpochDay INTEGER NOT NULL DEFAULT -1"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN smartReminderNextTriggerMillis INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN smartReminderLastShownMillis INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE user_settings ADD COLUMN smartReminderAttemptCount INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS hourly_medications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        isUnlimited INTEGER NOT NULL,
                        totalQuantity INTEGER NOT NULL,
                        remainingQuantity INTEGER NOT NULL,
                        intervalHours INTEGER NOT NULL,
                        startAtMillis INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS hourly_dose_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        hourlyMedicationId INTEGER,
                        medicationNameSnapshot TEXT NOT NULL,
                        intervalHoursSnapshot INTEGER NOT NULL,
                        scheduledAtMillis INTEGER NOT NULL,
                        scheduledEpochDay INTEGER NOT NULL,
                        scheduledHour INTEGER NOT NULL,
                        scheduledMinute INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        takenAtMillis INTEGER,
                        autoGeneratedPast INTEGER NOT NULL,
                        alarmAttemptCount INTEGER NOT NULL,
                        nextAlarmTriggerMillis INTEGER NOT NULL,
                        isRepeatActive INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_hourly_dose_records_hourlyMedicationId ON hourly_dose_records (hourlyMedicationId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_hourly_dose_records_scheduledEpochDay ON hourly_dose_records (scheduledEpochDay)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_hourly_dose_records_scheduledAtMillis ON hourly_dose_records (scheduledAtMillis)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_hourly_dose_records_hourlyMedicationId_scheduledAtMillis ON hourly_dose_records (hourlyMedicationId, scheduledAtMillis)"
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "yadavar_daroo_db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
