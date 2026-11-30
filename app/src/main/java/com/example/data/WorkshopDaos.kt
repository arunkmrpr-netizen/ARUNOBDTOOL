package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun getAllCustomers(): Flow<List<CustomerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteCustomer(id: Long)
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles ORDER BY createdAt DESC")
    fun getAllVehicles(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun getVehiclesForCustomer(customerId: Long): Flow<List<VehicleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVehicle(vehicle: VehicleEntity): Long

    @Query("DELETE FROM vehicles WHERE id = :id")
    suspend fun deleteVehicle(id: Long)
}

@Dao
interface DiagnosticSessionDao {
    @Query("SELECT * FROM diagnostic_sessions ORDER BY createdAt DESC")
    fun getAllSessions(): Flow<List<DiagnosticSessionEntity>>

    @Query("SELECT * FROM diagnostic_sessions WHERE vehicleId = :vehicleId ORDER BY createdAt DESC")
    fun getSessionsForVehicle(vehicleId: Long): Flow<List<DiagnosticSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: DiagnosticSessionEntity): Long

    @Update
    suspend fun updateSession(session: DiagnosticSessionEntity)

    @Query("DELETE FROM diagnostic_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)
}

@Dao
interface DtcRecordDao {
    @Query("SELECT * FROM dtc_records WHERE sessionId = :sessionId ORDER BY id ASC")
    fun getRecordsForSession(sessionId: Long): Flow<List<DtcRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<DtcRecordEntity>)

    @Query("UPDATE dtc_records SET technicianNote = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)
}

@Dao
interface ServiceRecordDao {
    @Query("SELECT * FROM service_records ORDER BY serviceDateMs DESC")
    fun getAllServiceRecords(): Flow<List<ServiceRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceRecord(record: ServiceRecordEntity): Long

    @Query("DELETE FROM service_records WHERE id = :id")
    suspend fun deleteServiceRecord(id: Long)
}

@Dao
interface ServiceReminderDao {
    @Query("SELECT * FROM service_reminders ORDER BY isCompleted ASC, id DESC")
    fun getAllReminders(): Flow<List<ServiceReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ServiceReminderEntity): Long

    @Query("UPDATE service_reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM service_reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)
}

@Dao
interface WorkshopSettingsDao {
    @Query("SELECT * FROM workshop_settings WHERE id = 1")
    fun observeSettings(): Flow<WorkshopSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: WorkshopSettingsEntity)
}
