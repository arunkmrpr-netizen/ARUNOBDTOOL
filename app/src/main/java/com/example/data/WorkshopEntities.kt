package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long? = null,
    val registrationNumber: String,
    val vin: String = "",
    val manufacturer: String,
    val model: String,
    val modelYear: Int = 2022,
    val engineType: String = "",
    val fuelType: String = "Petrol / Gasoline",
    val transmission: String = "Manual (MT)",
    val marketRegion: String = "India (BS4 / BS6)",
    val odometerKm: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_sessions")
data class DiagnosticSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long?,
    val vehicleDisplayTitle: String,
    val registrationNumber: String,
    val vin: String,
    val odometerKm: Int,
    val jobNumber: String,
    val technicianName: String,
    val scannerModel: String,
    val connectionType: String,
    val protocolName: String,
    val sessionPhase: String = "STANDARD", // BEFORE_REPAIR, AFTER_REPAIR, STANDARD
    val batteryVoltage: String = "N/A",
    val accessibleEcusSummary: String = "",
    val inaccessibleEcusSummary: String = "",
    val dtcCount: Int = 0,
    val dtcSummaryText: String = "",
    val freezeFrameSummary: String = "",
    val readinessSummary: String = "",
    val liveDataSnapshotSummary: String = "",
    val customerComplaint: String = "",
    val technicianFindings: String = "",
    val recommendedRepairs: String = "",
    val partsAndLabourNotes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dtc_records")
data class DtcRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val vehicleId: Long?,
    val code: String,
    val category: String,
    val ecuId: String,
    val description: String,
    val technicianNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "service_records")
data class ServiceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long?,
    val vehicleDisplayTitle: String,
    val jobNumber: String,
    val serviceTitle: String,
    val odometerKm: Int,
    val technicianName: String,
    val customerComplaint: String = "",
    val technicianFindings: String = "",
    val recommendedRepairs: String = "",
    val partsAndLabourNotes: String = "",
    val serviceDateMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "service_reminders")
data class ServiceReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long?,
    val vehicleDisplayTitle: String,
    val title: String,
    val dueDateText: String,
    val dueOdometerKm: Int,
    val isCompleted: Boolean = false,
    val notes: String = ""
)

@Entity(tableName = "workshop_settings")
data class WorkshopSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val workshopName: String = "ARUN AUTO DIAGNOSTICS",
    val address: String = "Service Bay 1, Automotive Workshop",
    val phone: String = "",
    val email: String = "",
    val vatNumber: String = "",
    val reportFormat: String = "Detailed A4 Workshop Report",
    val defaultTechnician: String = "Arun",
    val logoUri: String? = null
)
