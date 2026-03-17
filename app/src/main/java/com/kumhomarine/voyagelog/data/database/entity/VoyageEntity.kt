package com.kumhomarine.voyagelog.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 항해(출항~귀항) 엔티티
 */
@Entity(tableName = "voyages")
data class VoyageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val departureTime: Long,
    val arrivalTime: Long? = null,
    val totalDistanceKm: Double = 0.0,
    val avgSpeedKnots: Float = 0f,
    val maxSpeedKnots: Float = 0f,
    val isAutoStarted: Boolean = true,
    val isAutoEnded: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
