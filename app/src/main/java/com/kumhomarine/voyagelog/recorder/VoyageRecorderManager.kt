package com.kumhomarine.voyagelog.recorder

import android.content.Context
import com.kumhomarine.voyagelog.VoyageLogApplication
import com.kumhomarine.voyagelog.data.database.entity.StayPointEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyageEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyagePointEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.*

/**
 * 항해일지 기록 관리
 * - 항적: 거리 기준(100m)마다 포인트 저장 (너무 세세하지 않게)
 * - 운행거리, 운행시간, 속도 저장
 * - 오차범위(100m) 내 30분 이상 머문 장소 → 정박지 기록
 */
class VoyageRecorderManager(context: Context) {

    private val app = context.applicationContext as VoyageLogApplication
    private val repository = app.voyageRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentVoyage = MutableStateFlow<VoyageEntity?>(null)
    val currentVoyage: StateFlow<VoyageEntity?> = _currentVoyage.asStateFlow()

    /** 현재 속도(kts), 방향(°) - 항해 중 실시간 표시용 */
    private val _lastLocation = MutableStateFlow<Pair<Float, Float>?>(null)
    val lastLocation: StateFlow<Pair<Float, Float>?> = _lastLocation.asStateFlow()

    private var lastLat: Double? = null
    private var lastLon: Double? = null
    private var accumulatedDistanceKm: Double = 0.0
    private var lowSpeedStartTime: Long? = null
    private var maxSpeedKnots: Float = 0f

    // 정박지 감지: 오차범위 내 30분 이상 머물 시 기록
    private var stayCenterLat: Double? = null
    private var stayCenterLon: Double? = null
    private var stayStartTime: Long = 0
    private var stayRecorded: Boolean = false

    // 항적: 마지막으로 DB에 저장한 포인트 (거리 벗어날 때만 새로 기록)
    private var lastRecordedLat: Double? = null
    private var lastRecordedLon: Double? = null

    /** 수동 종료 후 자동 재시작 방지 (ms) */
    private var manuallyEndedAt: Long = 0

    companion object {
        private const val SPEED_START_THRESHOLD_KNOTS = 3f
        private const val SPEED_STOP_THRESHOLD_KNOTS = 1f
        private const val STOP_DURATION_MS = 5 * 60 * 1000L // 5분
        private const val STAY_RADIUS_M = 200.0  // 오차범위 200m (GPS 드리프트 고려)
        private const val STAY_DURATION_MS = 1 * 60 * 1000L // 테스트용 1분 (운영: 30분)
        private const val MIN_POINT_DISTANCE_M = 5.0
        private const val MAX_POINT_DISTANCE_M = 5000.0
        /** 항적 포인트 저장 거리 기준(m): 이 거리를 벗어나야 새 포인트 기록 */
        private const val TRACK_POINT_INTERVAL_M = 50.0
    }

    init {
        scope.launch {
            val active = repository.getActiveVoyage()
            _currentVoyage.value = active
            active?.let { v ->
                accumulatedDistanceKm = v.totalDistanceKm
                val lastPoint = repository.getPointsByVoyageSync(v.id).lastOrNull()
                lastPoint?.let { p ->
                    lastRecordedLat = p.latitude
                    lastRecordedLon = p.longitude
                }
            }
        }
    }

    fun onLocationUpdate(
        latitude: Double,
        longitude: Double,
        speedMps: Float,
        bearing: Float
    ) {
        scope.launch {
            val speedKnots = speedMps * 1.94384f
            val voyage = _currentVoyage.value

            when {
                voyage == null -> {
                    // 수동 종료 후 60초 이내에는 자동 재시작 안 함
                    val now = System.currentTimeMillis()
                    if (now - manuallyEndedAt < 60_000L) return@launch
                    if (speedKnots >= SPEED_START_THRESHOLD_KNOTS) {
                        startVoyage(autoStarted = true)
                    }
                }
                else -> {
                    val now = System.currentTimeMillis()
                    // 자동 항해 종료 비활성화 - 수동으로만 종료 (기록이 꺼지지 않도록)
                    // lowSpeedStartTime 로직 제거

                    var distanceSinceLast = 0.0
                    lastLat?.let { prevLat ->
                        lastLon?.let { prevLon ->
                            distanceSinceLast = calculateDistanceMeters(prevLat, prevLon, latitude, longitude)
                            if (distanceSinceLast in MIN_POINT_DISTANCE_M..MAX_POINT_DISTANCE_M) {
                                accumulatedDistanceKm += distanceSinceLast / 1000.0
                            }
                        }
                    }

                    // 정박지 감지: 오차범위 내 일정 시간 머물 시 기록
                    if (stayCenterLat == null) {
                        // 첫 진입: 현재 위치를 정박 중심으로 설정
                        stayCenterLat = latitude
                        stayCenterLon = longitude
                        stayStartTime = now
                        stayRecorded = false
                    } else {
                        val distFromStayCenter = calculateDistanceMeters(
                            stayCenterLat!!, stayCenterLon!!, latitude, longitude
                        )
                        if (distFromStayCenter <= STAY_RADIUS_M) {
                            val stayDurationMs = now - stayStartTime
                            if (stayDurationMs >= STAY_DURATION_MS && !stayRecorded) {
                                insertStayPoint(voyage.id, stayCenterLat!!, stayCenterLon!!, stayStartTime, now)
                                stayRecorded = true
                            }
                        } else {
                            // 범위 벗어남: 리셋 후 현재 위치를 새 중심으로
                            stayCenterLat = latitude
                            stayCenterLon = longitude
                            stayStartTime = now
                            stayRecorded = false
                        }
                    }

                    lastLat = latitude
                    lastLon = longitude
                    maxSpeedKnots = maxOf(maxSpeedKnots, speedKnots)
                    _lastLocation.value = Pair(speedKnots, bearing)

                    // 항적: 거리 기준(TRACK_POINT_INTERVAL_M)을 벗어날 때만 포인트 저장
                    val distFromLastRecorded = lastRecordedLat?.let { rLat ->
                        lastRecordedLon?.let { rLon ->
                            calculateDistanceMeters(rLat, rLon, latitude, longitude)
                        }
                    } ?: Double.MAX_VALUE
                    if (distFromLastRecorded >= TRACK_POINT_INTERVAL_M) {
                        insertTrackPoint(voyage.id, latitude, longitude, speedKnots, bearing)
                        lastRecordedLat = latitude
                        lastRecordedLon = longitude
                    }

                    val updated = voyage.copy(
                        totalDistanceKm = accumulatedDistanceKm,
                        maxSpeedKnots = maxSpeedKnots
                    )
                    repository.updateVoyage(updated)
                    _currentVoyage.value = updated
                }
            }
        }
    }

    fun startVoyageManually() {
        scope.launch {
            if (_currentVoyage.value == null) {
                startVoyage(autoStarted = false)
            }
        }
    }

    fun endVoyageManually() {
        scope.launch {
            _currentVoyage.value?.let {
                endVoyage(autoEnded = false)
            }
        }
    }

    private suspend fun startVoyage(autoStarted: Boolean) {
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val voyage = VoyageEntity(
                departureTime = now,
                arrivalTime = null,
                totalDistanceKm = 0.0,
                avgSpeedKnots = 0f,
                maxSpeedKnots = 0f,
                isAutoStarted = autoStarted,
                isAutoEnded = false
            )
            val id = repository.insertVoyage(voyage)
            _currentVoyage.value = voyage.copy(id = id)
            lastLat = null
            lastLon = null
            accumulatedDistanceKm = 0.0
            lowSpeedStartTime = null
            maxSpeedKnots = 0f
            stayCenterLat = null
            stayCenterLon = null
            stayStartTime = 0
            stayRecorded = false
            lastRecordedLat = null
            lastRecordedLon = null
        }
    }

    private suspend fun endVoyage(autoEnded: Boolean) {
        withContext(Dispatchers.IO) {
            val voyage = _currentVoyage.value ?: return@withContext
            val now = System.currentTimeMillis()
            if (!autoEnded) manuallyEndedAt = now
            val durationMs = now - voyage.departureTime
            val avgSpeed = if (durationMs > 0 && voyage.totalDistanceKm > 0) {
                (voyage.totalDistanceKm / (durationMs / 3600000.0)).toFloat() * 0.539957f
            } else 0f
            val updated = voyage.copy(
                arrivalTime = now,
                avgSpeedKnots = avgSpeed,
                isAutoEnded = autoEnded
            )
            repository.updateVoyage(updated)
            _currentVoyage.value = null
            _lastLocation.value = null
            lastLat = null
            lastLon = null
        }
    }

    private suspend fun insertTrackPoint(
        voyageId: Long,
        lat: Double,
        lon: Double,
        speedKnots: Float,
        bearing: Float
    ) {
        val point = VoyagePointEntity(
            voyageId = voyageId,
            latitude = lat,
            longitude = lon,
            speedKnots = speedKnots,
            courseOverGround = bearing
        )
        repository.insertPoint(point)
    }

    private suspend fun insertStayPoint(
        voyageId: Long,
        lat: Double,
        lon: Double,
        startTime: Long,
        endTime: Long
    ) {
        val durationMinutes = (endTime - startTime) / 60000
        val stayPoint = StayPointEntity(
            voyageId = voyageId,
            latitude = lat,
            longitude = lon,
            startTime = startTime,
            endTime = endTime,
            durationMinutes = durationMinutes
        )
        repository.insertStayPoint(stayPoint)
    }

    private fun calculateDistanceMeters(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
