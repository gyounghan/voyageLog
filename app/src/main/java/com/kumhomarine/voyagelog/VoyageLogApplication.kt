package com.kumhomarine.voyagelog

import android.app.Application
import com.kumhomarine.voyagelog.data.database.VoyageLogDatabase
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import com.kumhomarine.voyagelog.data.repository.VoyageRepository
import com.kumhomarine.voyagelog.data.repository.WaypointRepository
import com.kumhomarine.voyagelog.recorder.VoyageRecorderManager

class VoyageLogApplication : Application() {

    val database by lazy { VoyageLogDatabase.getInstance(this) }
    val voyageRecorderManager by lazy { VoyageRecorderManager(this) }
    val voyageRepository by lazy {
        VoyageRepository(
            voyageDao = database.voyageDao(),
            voyagePointDao = database.voyagePointDao(),
            manualLogDao = database.manualLogDao(),
            stayPointDao = database.stayPointDao()
        )
    }
    val waypointRepository by lazy { WaypointRepository(database.waypointDao()) }

    override fun onCreate() {
        super.onCreate()
        // MapLibre 초기화 (MapView 사용 전 필수)
        MapLibre.getInstance(this, "", WellKnownTileServer.MapLibre)
    }
}
