package com.kumhomarine.voyagelog.data.repository

import com.kumhomarine.voyagelog.data.database.dao.ManualLogDao
import com.kumhomarine.voyagelog.data.database.dao.StayPointDao
import com.kumhomarine.voyagelog.data.database.dao.VoyageDao
import com.kumhomarine.voyagelog.data.database.dao.VoyagePointDao
import com.kumhomarine.voyagelog.data.database.entity.ManualLogEntity
import com.kumhomarine.voyagelog.data.database.entity.StayPointEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyageEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyagePointEntity
import kotlinx.coroutines.flow.Flow

class VoyageRepository(
    private val voyageDao: VoyageDao,
    private val voyagePointDao: VoyagePointDao,
    private val manualLogDao: ManualLogDao,
    private val stayPointDao: StayPointDao
) {
    fun getAllVoyages(): Flow<List<VoyageEntity>> = voyageDao.getAllVoyages()

    suspend fun getActiveVoyage(): VoyageEntity? = voyageDao.getActiveVoyage()

    suspend fun getVoyageById(id: Long): VoyageEntity? = voyageDao.getVoyageById(id)

    suspend fun insertVoyage(voyage: VoyageEntity): Long = voyageDao.insert(voyage)

    suspend fun updateVoyage(voyage: VoyageEntity) = voyageDao.update(voyage)

    suspend fun deleteVoyage(voyage: VoyageEntity) = voyageDao.delete(voyage)

    suspend fun deleteAllVoyages() = voyageDao.deleteAll()

    fun getPointsByVoyage(voyageId: Long): Flow<List<VoyagePointEntity>> =
        voyagePointDao.getPointsByVoyage(voyageId)

    suspend fun getPointsByVoyageSync(voyageId: Long): List<VoyagePointEntity> =
        voyagePointDao.getPointsByVoyageSync(voyageId)

    suspend fun insertPoint(point: VoyagePointEntity) = voyagePointDao.insert(point)

    fun getManualLogsByVoyage(voyageId: Long): Flow<List<ManualLogEntity>> =
        manualLogDao.getLogsByVoyage(voyageId)

    suspend fun getManualLogsByVoyageSync(voyageId: Long): List<ManualLogEntity> =
        manualLogDao.getLogsByVoyageSync(voyageId)

    suspend fun insertManualLog(log: ManualLogEntity) = manualLogDao.insert(log)

    fun getStayPointsByVoyage(voyageId: Long): Flow<List<StayPointEntity>> =
        stayPointDao.getByVoyage(voyageId)

    suspend fun getStayPointsByVoyageSync(voyageId: Long): List<StayPointEntity> =
        stayPointDao.getByVoyageSync(voyageId)

    suspend fun insertStayPoint(stayPoint: StayPointEntity) = stayPointDao.insert(stayPoint)

    suspend fun getAllStayPointsSync(): List<StayPointEntity> = stayPointDao.getAllSync()
}
