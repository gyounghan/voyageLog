package com.kumhomarine.voyagelog.data.database.dao

import androidx.room.*
import com.kumhomarine.voyagelog.data.database.entity.ManualLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ManualLogDao {
    @Insert
    suspend fun insert(log: ManualLogEntity)

    @Query("SELECT * FROM manual_logs WHERE voyageId = :voyageId ORDER BY timestamp ASC")
    fun getLogsByVoyage(voyageId: Long): Flow<List<ManualLogEntity>>

    @Query("SELECT * FROM manual_logs WHERE voyageId = :voyageId ORDER BY timestamp ASC")
    suspend fun getLogsByVoyageSync(voyageId: Long): List<ManualLogEntity>
}
