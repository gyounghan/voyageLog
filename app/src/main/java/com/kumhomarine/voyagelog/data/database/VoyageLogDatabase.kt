package com.kumhomarine.voyagelog.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.kumhomarine.voyagelog.data.database.dao.ManualLogDao
import com.kumhomarine.voyagelog.data.database.dao.StayPointDao
import com.kumhomarine.voyagelog.data.database.dao.VoyageDao
import com.kumhomarine.voyagelog.data.database.dao.VoyagePointDao
import com.kumhomarine.voyagelog.data.database.dao.WaypointDao
import com.kumhomarine.voyagelog.data.database.entity.ManualLogEntity
import com.kumhomarine.voyagelog.data.database.entity.StayPointEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyageEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyagePointEntity
import com.kumhomarine.voyagelog.data.database.entity.WaypointEntity

@Database(
    entities = [
        VoyageEntity::class,
        VoyagePointEntity::class,
        ManualLogEntity::class,
        WaypointEntity::class,
        StayPointEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class VoyageLogDatabase : RoomDatabase() {
    abstract fun voyageDao(): VoyageDao
    abstract fun voyagePointDao(): VoyagePointDao
    abstract fun manualLogDao(): ManualLogDao
    abstract fun waypointDao(): WaypointDao
    abstract fun stayPointDao(): StayPointDao

    companion object {
        @Volatile
        private var INSTANCE: VoyageLogDatabase? = null

        fun getInstance(context: Context): VoyageLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoyageLogDatabase::class.java,
                    "voyage_log_db"
                )
                .fallbackToDestructiveMigration()
                .build().also { INSTANCE = it }
            }
        }
    }
}
