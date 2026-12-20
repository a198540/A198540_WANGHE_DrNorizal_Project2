package com.example.a198540_wanghe_drnorizal_project2

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [HealthRecordEntity::class], version = 1, exportSchema = false)
abstract class FitPulseDatabase : RoomDatabase() {

    abstract fun healthRecordDao(): HealthRecordDao

    companion object {
        @Volatile
        private var Instance: FitPulseDatabase? = null

        fun getDatabase(context: Context): FitPulseDatabase {
            return Instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    FitPulseDatabase::class.java,
                    "fitpulse_project2_db"
                ).fallbackToDestructiveMigration().build().also { Instance = it }
            }
        }
    }
}
