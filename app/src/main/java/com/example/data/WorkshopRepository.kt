package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WorkshopRepository(private val db: AppDatabase) {
    val customers: Flow<List<CustomerEntity>> = db.customerDao().getAllCustomers()
    val vehicles: Flow<List<VehicleEntity>> = db.vehicleDao().getAllVehicles()
    val diagnosticSessions: Flow<List<DiagnosticSessionEntity>> = db.diagnosticSessionDao().getAllSessions()
    val serviceRecords: Flow<List<ServiceRecordEntity>> = db.serviceRecordDao().getAllServiceRecords()
    val serviceReminders: Flow<List<ServiceReminderEntity>> = db.serviceReminderDao().getAllReminders()
    val workshopSettings: Flow<WorkshopSettingsEntity> = db.workshopSettingsDao().observeSettings().map {
        it ?: WorkshopSettingsEntity()
    }

    suspend fun saveCustomer(customer: CustomerEntity): Long = db.customerDao().insertCustomer(customer)
    suspend fun deleteCustomer(id: Long) = db.customerDao().deleteCustomer(id)

    suspend fun saveVehicle(vehicle: VehicleEntity): Long = db.vehicleDao().insertVehicle(vehicle)
    suspend fun deleteVehicle(id: Long) = db.vehicleDao().deleteVehicle(id)

    suspend fun saveSession(
        session: DiagnosticSessionEntity,
        dtcs: List<DtcRecordEntity> = emptyList()
    ): Long {
        val sessionId = db.diagnosticSessionDao().insertSession(session)
        if (dtcs.isNotEmpty()) {
            db.dtcRecordDao().insertAll(dtcs.map { it.copy(sessionId = sessionId) })
        }
        return sessionId
    }

    suspend fun updateSession(session: DiagnosticSessionEntity) = db.diagnosticSessionDao().updateSession(session)
    suspend fun deleteSession(id: Long) = db.diagnosticSessionDao().deleteSession(id)

    suspend fun saveServiceRecord(record: ServiceRecordEntity): Long = db.serviceRecordDao().insertServiceRecord(record)
    suspend fun deleteServiceRecord(id: Long) = db.serviceRecordDao().deleteServiceRecord(id)

    suspend fun saveReminder(reminder: ServiceReminderEntity): Long = db.serviceReminderDao().insertReminder(reminder)
    suspend fun toggleReminder(id: Long, completed: Boolean) = db.serviceReminderDao().setCompleted(id, completed)
    suspend fun deleteReminder(id: Long) = db.serviceReminderDao().deleteReminder(id)

    suspend fun saveWorkshopSettings(settings: WorkshopSettingsEntity) = db.workshopSettingsDao().upsertSettings(settings)
}
