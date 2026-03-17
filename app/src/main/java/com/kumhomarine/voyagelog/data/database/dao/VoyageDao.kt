package com.kumhomarine.voyagelog.data.database.dao

import androidx.room.*
import com.kumhomarine.voyagelog.data.database.entity.VoyageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VoyageDao {
    @Insert
    suspend fun insert(voyage: VoyageEntity): Long

    @Update
    suspend fun update(voyage: VoyageEntity)

    @Delete
    suspend fun delete(voyage: VoyageEntity)

    @Query("DELETE FROM voyages")
    suspend fun deleteAll()

    @Query("SELECT * FROM voyages ORDER BY departureTime DESC")
    fun getAllVoyages(): Flow<List<VoyageEntity>>

    @Query("SELECT * FROM voyages WHERE id = :voyageId")
    suspend fun getVoyageById(voyageId: Long): VoyageEntity?

    @Query("SELECT * FROM voyages WHERE arrivalTime IS NULL ORDER BY departureTime DESC LIMIT 1")
    suspend fun getActiveVoyage(): VoyageEntity?

    @Query("SELECT * FROM voyages WHERE departureTime >= :start AND departureTime < :end ORDER BY departureTime DESC")
    fun getVoyagesByDateRange(start: Long, end: Long): Flow<List<VoyageEntity>>
}
