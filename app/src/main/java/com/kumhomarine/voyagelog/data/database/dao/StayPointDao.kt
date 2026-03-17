package com.kumhomarine.voyagelog.data.database.dao

import androidx.room.*
import com.kumhomarine.voyagelog.data.database.entity.StayPointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StayPointDao {
    @Insert
    suspend fun insert(stayPoint: StayPointEntity)

    @Query("SELECT * FROM stay_points WHERE voyageId = :voyageId ORDER BY startTime ASC")
    fun getByVoyage(voyageId: Long): Flow<List<StayPointEntity>>

    @Query("SELECT * FROM stay_points WHERE voyageId = :voyageId ORDER BY startTime ASC")
    suspend fun getByVoyageSync(voyageId: Long): List<StayPointEntity>

    @Query("SELECT * FROM stay_points ORDER BY startTime DESC")
    fun getAll(): Flow<List<StayPointEntity>>

    @Query("SELECT * FROM stay_points ORDER BY startTime DESC")
    suspend fun getAllSync(): List<StayPointEntity>
}
