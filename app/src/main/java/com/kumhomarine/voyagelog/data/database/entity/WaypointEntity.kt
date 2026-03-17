package com.kumhomarine.voyagelog.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 사용자가 지도에 찍은 포인트 (자주 가는 곳, 중간 경유지 등)
 */
@Entity(tableName = "waypoints")
data class WaypointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long = System.currentTimeMillis()
)
