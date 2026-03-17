package com.kumhomarine.voyagelog.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 항해 경로 포인트 (자동 기록)
 * 시간/거리 간격으로 자동 저장
 */
@Entity(
    tableName = "voyage_points",
    foreignKeys = [
        ForeignKey(
            entity = VoyageEntity::class,
            parentColumns = ["id"],
            childColumns = ["voyageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("voyageId")]
)
data class VoyagePointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val voyageId: Long,
    val latitude: Double,
    val longitude: Double,
    val speedKnots: Float,
    val courseOverGround: Float,
    val depthMeters: Float? = null,
    val waterTempCelsius: Float? = null,
    val engineRpm: Int? = null,
    val timestamp: Long = System.currentTimeMillis()
)
