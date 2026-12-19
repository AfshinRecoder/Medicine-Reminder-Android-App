package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.domain.model.DoseStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {

    @Query("SELECT * FROM medications ORDER BY isActive DESC, createdAtMillis DESC")
    fun observeAllMedications(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications ORDER BY isActive DESC, createdAtMillis DESC")
    suspend fun getAllMedications(): List<MedicationEntity>

    @Query("SELECT * FROM medications WHERE isActive = 1")
    suspend fun getActiveMedications(): List<MedicationEntity>

    @Query("SELECT * FROM medications WHERE id = :id LIMIT 1")
    suspend fun getMedicationById(id: Long): MedicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(entity: MedicationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedications(entities: List<MedicationEntity>)

    @Update
    suspend fun updateMedication(entity: MedicationEntity)

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun deleteMedicationById(id: Long)

    @Query("DELETE FROM medications")
    suspend fun deleteAllMedications()
}

@Dao
interface DoseRecordDao {

    @Query("SELECT * FROM dose_records ORDER BY scheduledEpochDay DESC, id DESC")
    fun observeAllRecords(): Flow<List<DoseRecordEntity>>

    @Query("SELECT * FROM dose_records WHERE scheduledEpochDay = :epochDay ORDER BY id ASC")
    fun observeRecordsForDay(epochDay: Long): Flow<List<DoseRecordEntity>>

    @Query("SELECT * FROM dose_records")
    suspend fun getAllRecords(): List<DoseRecordEntity>

    @Query("SELECT * FROM dose_records WHERE scheduledEpochDay = :epochDay ORDER BY id ASC")
    suspend fun getRecordsForDay(epochDay: Long): List<DoseRecordEntity>

    @Query("SELECT * FROM dose_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: Long): DoseRecordEntity?

    @Query(
        "SELECT * FROM dose_records WHERE medicationId = :medicationId AND scheduledEpochDay = :epochDay AND isManual = 0 LIMIT 1"
    )
    suspend fun getPeriodicRecord(medicationId: Long, epochDay: Long): DoseRecordEntity?

    @Query(
        "SELECT * FROM dose_records WHERE medicationId = :medicationId AND isManual = 0"
    )
    suspend fun getAllPeriodicRecordsForMedication(medicationId: Long): List<DoseRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: DoseRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<DoseRecordEntity>)

    @Update
    suspend fun updateRecord(record: DoseRecordEntity)

    @Query("DELETE FROM dose_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("DELETE FROM dose_records WHERE medicationId = :medicationId AND status != :takenStatus")
    suspend fun deleteNonTakenRecordsForMedication(
        medicationId: Long,
        takenStatus: DoseStatus = DoseStatus.TAKEN
    )

    @Query(
        "UPDATE dose_records SET medicationId = NULL WHERE medicationId = :medicationId AND status = :takenStatus"
    )
    suspend fun detachTakenRecordsForMedication(
        medicationId: Long,
        takenStatus: DoseStatus = DoseStatus.TAKEN
    )

    @Query(
        "UPDATE dose_records SET snoozeUntilMillis = :snoozeUntilMillis WHERE scheduledEpochDay = :epochDay AND status = :pendingStatus"
    )
    suspend fun updatePendingSnoozeForDay(
        epochDay: Long,
        snoozeUntilMillis: Long?,
        pendingStatus: DoseStatus = DoseStatus.PENDING
    )

    @Query(
        "UPDATE dose_records SET medicationNameSnapshot = :newName WHERE medicationId = :medicationId AND status != :takenStatus AND isManual = 0"
    )
    suspend fun updatePendingNameForMedication(
        medicationId: Long,
        newName: String,
        takenStatus: DoseStatus = DoseStatus.TAKEN
    )

    @Query("DELETE FROM dose_records")
    suspend fun deleteAllRecords()
}

@Dao
interface HealthEventDao {

    @Query("SELECT * FROM health_events ORDER BY scheduledEpochDay DESC, eventHour ASC, eventMinute ASC")
    fun observeAllEvents(): Flow<List<HealthEventEntity>>

    @Query("SELECT * FROM health_events WHERE scheduledEpochDay = :epochDay ORDER BY eventHour ASC, eventMinute ASC, id ASC")
    fun observeEventsForDay(epochDay: Long): Flow<List<HealthEventEntity>>

    @Query("SELECT * FROM health_events")
    suspend fun getAllEvents(): List<HealthEventEntity>

    @Query("SELECT * FROM health_events WHERE id = :id LIMIT 1")
    suspend fun getEventById(id: Long): HealthEventEntity?

    @Query("SELECT * FROM health_events WHERE isCompleted = 0 AND reminderTriggerMillis > :afterMillis")
    suspend fun getUpcomingUncompletedEvents(afterMillis: Long): List<HealthEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(entity: HealthEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(entities: List<HealthEventEntity>)

    @Update
    suspend fun updateEvent(entity: HealthEventEntity)

    @Query("DELETE FROM health_events WHERE id = :id")
    suspend fun deleteEventById(id: Long)

    @Query("DELETE FROM health_events")
    suspend fun deleteAllEvents()
}

@Dao
interface UserSettingsDao {

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsEntity)

    @Query("DELETE FROM user_settings")
    suspend fun deleteAllSettings()
}

@Dao
interface HourlyMedicationDao {

    @Query("SELECT * FROM hourly_medications ORDER BY isActive DESC, createdAtMillis DESC")
    fun observeAllHourlyMedications(): Flow<List<HourlyMedicationEntity>>

    @Query("SELECT * FROM hourly_medications ORDER BY isActive DESC, createdAtMillis DESC")
    suspend fun getAllHourlyMedications(): List<HourlyMedicationEntity>

    @Query("SELECT * FROM hourly_medications WHERE isActive = 1")
    suspend fun getActiveHourlyMedications(): List<HourlyMedicationEntity>

    @Query("SELECT * FROM hourly_medications WHERE id = :id LIMIT 1")
    suspend fun getHourlyMedicationById(id: Long): HourlyMedicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHourlyMedication(entity: HourlyMedicationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHourlyMedications(entities: List<HourlyMedicationEntity>)

    @Update
    suspend fun updateHourlyMedication(entity: HourlyMedicationEntity)

    @Query("DELETE FROM hourly_medications WHERE id = :id")
    suspend fun deleteHourlyMedicationById(id: Long)

    @Query("DELETE FROM hourly_medications")
    suspend fun deleteAllHourlyMedications()
}

@Dao
interface HourlyDoseRecordDao {

    @Query("SELECT * FROM hourly_dose_records ORDER BY scheduledAtMillis DESC, id DESC")
    fun observeAllHourlyRecords(): Flow<List<HourlyDoseRecordEntity>>

    @Query("SELECT * FROM hourly_dose_records WHERE scheduledEpochDay = :epochDay ORDER BY scheduledAtMillis ASC, id ASC")
    fun observeHourlyRecordsForDay(epochDay: Long): Flow<List<HourlyDoseRecordEntity>>

    @Query("SELECT * FROM hourly_dose_records")
    suspend fun getAllHourlyRecords(): List<HourlyDoseRecordEntity>

    @Query("SELECT * FROM hourly_dose_records WHERE scheduledEpochDay = :epochDay ORDER BY scheduledAtMillis ASC, id ASC")
    suspend fun getHourlyRecordsForDay(epochDay: Long): List<HourlyDoseRecordEntity>

    @Query("SELECT * FROM hourly_dose_records WHERE id = :id LIMIT 1")
    suspend fun getHourlyRecordById(id: Long): HourlyDoseRecordEntity?

    @Query("SELECT * FROM hourly_dose_records WHERE hourlyMedicationId = :hourlyMedicationId ORDER BY scheduledAtMillis ASC")
    suspend fun getRecordsForHourlyMedication(hourlyMedicationId: Long): List<HourlyDoseRecordEntity>

    @Query("SELECT * FROM hourly_dose_records WHERE hourlyMedicationId = :hourlyMedicationId AND status != :takenStatus")
    suspend fun getNonTakenRecordsForHourlyMedication(
        hourlyMedicationId: Long,
        takenStatus: DoseStatus = DoseStatus.TAKEN
    ): List<HourlyDoseRecordEntity>

    @Query("SELECT * FROM hourly_dose_records WHERE status = :pendingStatus ORDER BY scheduledAtMillis ASC")
    suspend fun getPendingHourlyRecords(pendingStatus: DoseStatus = DoseStatus.PENDING): List<HourlyDoseRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHourlyRecord(record: HourlyDoseRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHourlyRecords(records: List<HourlyDoseRecordEntity>)

    @Update
    suspend fun updateHourlyRecord(record: HourlyDoseRecordEntity)

    @Query("DELETE FROM hourly_dose_records WHERE id = :id")
    suspend fun deleteHourlyRecordById(id: Long)

    @Query("DELETE FROM hourly_dose_records WHERE hourlyMedicationId = :hourlyMedicationId AND status != :takenStatus")
    suspend fun deleteNonTakenRecordsForHourlyMedication(
        hourlyMedicationId: Long,
        takenStatus: DoseStatus = DoseStatus.TAKEN
    )

    @Query("UPDATE hourly_dose_records SET hourlyMedicationId = NULL WHERE hourlyMedicationId = :hourlyMedicationId AND status = :takenStatus")
    suspend fun detachTakenRecordsForHourlyMedication(
        hourlyMedicationId: Long,
        takenStatus: DoseStatus = DoseStatus.TAKEN
    )

    @Query("UPDATE hourly_dose_records SET medicationNameSnapshot = :newName, intervalHoursSnapshot = :intervalHours WHERE hourlyMedicationId = :hourlyMedicationId AND status != :takenStatus")
    suspend fun updatePendingSnapshotForHourlyMedication(
        hourlyMedicationId: Long,
        newName: String,
        intervalHours: Int,
        takenStatus: DoseStatus = DoseStatus.TAKEN
    )

    @Query("DELETE FROM hourly_dose_records")
    suspend fun deleteAllHourlyRecords()
}
