package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CustomerEntity::class,
        VehicleEntity::class,
        DiagnosticSessionEntity::class,
        DtcRecordEntity::class,
        ServiceRecordEntity::class,
        ServiceReminderEntity::class,
        WorkshopSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun diagnosticSessionDao(): DiagnosticSessionDao
    abstract fun dtcRecordDao(): DtcRecordDao
    abstract fun serviceRecordDao(): ServiceRecordDao
    abstract fun serviceReminderDao(): ServiceReminderDao
    abstract fun workshopSettingsDao(): WorkshopSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "arun_obd_pro_workshop.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
