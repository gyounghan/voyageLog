package com.kumhomarine.voyagelog.data.database.dao

import androidx.room.*
import com.kumhomarine.voyagelog.data.database.entity.VoyagePointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VoyagePointDao {
    @Insert
    suspend fun insert(point: VoyagePointEntity)

    @Insert
    suspend fun insertAll(points: List<VoyagePointEntity>)

    @Query("SELECT * FROM voyage_points WHERE voyageId = :voyageId ORDER BY timestamp ASC")
    fun getPointsByVoyage(voyageId: Long): Flow<List<VoyagePointEntity>>

    @Query("SELECT * FROM voyage_points WHERE voyageId = :voyageId ORDER BY timestamp ASC")
    suspend fun getPointsByVoyageSync(voyageId: Long): List<VoyagePointEntity>

    @Query("SELECT * FROM voyage_points WHERE voyageId = :voyageId ORDER BY timestamp ASC")
    fun getPointsForPlayback(voyageId: Long): Flow<List<VoyagePointEntity>>
}
