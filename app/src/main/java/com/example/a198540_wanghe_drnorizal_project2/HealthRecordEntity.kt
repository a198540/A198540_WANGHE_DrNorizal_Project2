package com.example.a198540_wanghe_drnorizal_project2

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "health_records")
data class HealthRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val userName: String,
    val waterIntake: Float,
    val targetWater: Float,
    val isGoalReached: Boolean,
    val source: String // "Manual" 或 "Shake Sensor"
)
