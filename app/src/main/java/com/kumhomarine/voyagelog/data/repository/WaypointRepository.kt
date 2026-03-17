package com.kumhomarine.voyagelog.data.repository

import com.kumhomarine.voyagelog.data.database.dao.WaypointDao
import com.kumhomarine.voyagelog.data.database.entity.WaypointEntity
import kotlinx.coroutines.flow.Flow

class WaypointRepository(private val waypointDao: WaypointDao) {
    fun getAllWaypoints(): Flow<List<WaypointEntity>> = waypointDao.getAllWaypoints()

    suspend fun getAllWaypointsSync(): List<WaypointEntity> = waypointDao.getAllWaypointsSync()

    suspend fun insertWaypoint(waypoint: WaypointEntity): Long = waypointDao.insert(waypoint)

    suspend fun deleteWaypoint(waypoint: WaypointEntity) = waypointDao.delete(waypoint)
}
