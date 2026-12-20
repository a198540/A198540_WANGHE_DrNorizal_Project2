package com.example.a198540_wanghe_drnorizal_project2

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthRecordDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(record: HealthRecordEntity)

    @Delete
    suspend fun delete(record: HealthRecordEntity)

    @Query("SELECT * FROM health_records ORDER BY id DESC")
    fun getAll(): Flow<List<HealthRecordEntity>>
}
