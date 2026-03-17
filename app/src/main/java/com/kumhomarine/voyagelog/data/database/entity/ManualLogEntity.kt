package com.kumhomarine.voyagelog.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 수동 입력 로그
 * 날씨, 파고, 사고, 어획량, 연료 등
 */
@Entity(
    tableName = "manual_logs",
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
data class ManualLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val voyageId: Long,
    val logType: String, // WEATHER, WAVE, INCIDENT, CATCH, WORK, FUEL, NOTE
    val content: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timestamp: Long = System.currentTimeMillis()
)
