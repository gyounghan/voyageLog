package com.kumhomarine.voyagelog.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 정박지 - 오차범위 내 30분 이상 머문 장소
 */
@Entity(
    tableName = "stay_points",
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
data class StayPointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val voyageId: Long,
    val latitude: Double,
    val longitude: Double,
    val startTime: Long,
    val endTime: Long,
    val durationMinutes: Long
)
