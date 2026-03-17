package com.kumhomarine.voyagelog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kumhomarine.voyagelog.VoyageLogApplication
import com.kumhomarine.voyagelog.data.database.entity.StayPointEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyageEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyagePointEntity
import com.kumhomarine.voyagelog.data.repository.VoyageRepository
import com.kumhomarine.voyagelog.map.AreaMapLoader
import com.kumhomarine.voyagelog.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Color
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.Polyline
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.OnMapReadyCallback
import org.maplibre.android.maps.Style
import java.text.SimpleDateFormat
import java.util.*

private const val STYLE_URL = "https://demotiles.maplibre.org/style.json"
private const val DEFAULT_LAT = 35.1796
private const val DEFAULT_LON = 129.0756
private const val DEFAULT_ZOOM = 10.0
private val ROUTE_COLORS = listOf(
    "#4a9eff", "#ff6b6b", "#51cf66", "#ffd43b", "#a78bfa", "#f783ac"
)

private const val KM_TO_NM = 1.0 / 1.852

private fun formatDurationShort(minutes: Long): String {
    val h = minutes / 60
    val m = minutes % 60
    return "${h}h ${m}m"
}

/**
 * design/home.tsx - 다크 테마, 지도 + 우측 사이드바 (개요/항해기록/정박지)
 */
@Composable
fun HomeMapScreen(
    selectedVoyageIdToShowOnMap: Long? = null,
    onVoyageShownOnMap: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as VoyageLogApplication
    val repository = app.voyageRepository
    val recorder = app.voyageRecorderManager

    val voyages by repository.getAllVoyages().collectAsState(initial = emptyList())
    val currentVoyage by recorder.currentVoyage.collectAsState()
    val completedVoyages = remember(voyages) {
        voyages.filter { it.arrivalTime != null }.sortedByDescending { it.departureTime }
    }

    var selectedVoyageIds by remember { mutableStateOf(setOf<Long>()) }
    var activeTab by remember { mutableStateOf(0) }  // 0: 개요, 1: 항해기록, 2: 정박지
    LaunchedEffect(completedVoyages) {
        if (selectedVoyageIds.isEmpty() && completedVoyages.isNotEmpty()) {
            selectedVoyageIds = completedVoyages.take(5).map { it.id }.toSet()
        }
    }
    LaunchedEffect(selectedVoyageIdToShowOnMap) {
        selectedVoyageIdToShowOnMap?.let { id ->
            selectedVoyageIds = selectedVoyageIds + id
            activeTab = 1
            onVoyageShownOnMap()
        }
    }
    var showStayPoints by remember { mutableStateOf(true) }

    var stayPointsCount by remember { mutableStateOf(0) }
    var stayPointsForTab by remember { mutableStateOf<List<StayPointEntity>>(emptyList()) }
    LaunchedEffect(completedVoyages, selectedVoyageIds) {
        withContext(Dispatchers.IO) {
            stayPointsCount = repository.getAllStayPointsSync().size
            stayPointsForTab = if (selectedVoyageIds.isEmpty()) {
                repository.getAllStayPointsSync()
            } else {
                selectedVoyageIds.flatMap { repository.getStayPointsByVoyageSync(it) }
                    .sortedByDescending { it.startTime }
            }
        }
    }

    val totalDistance = completedVoyages.sumOf { it.totalDistanceKm }
    val totalDuration = completedVoyages.sumOf { (it.arrivalTime ?: 0L) - it.departureTime } / 60000

    Row(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        // 지도 영역 - 항해 중이면 MapScreenContent, 아니면 HomeMapContent
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            if (currentVoyage != null) {
                MapScreenContent(onNavigateBack = {})
            } else {
                HomeMapContent(
                    selectedVoyageIds = selectedVoyageIds,
                    currentVoyageId = null,
                    voyages = completedVoyages,
                    repository = repository,
                    showStayPoints = showStayPoints
                )

                // 좌측 맵 컨트롤 (항해 시작 전에만)
                Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { /* zoom in - MapLibre doesn't expose easily */ },
                    modifier = Modifier.background(CardDark, RoundedCornerShape(8.dp)).border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Add, null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { /* zoom out */ },
                    modifier = Modifier.background(CardDark, RoundedCornerShape(8.dp)).border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Remove, null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showStayPoints = !showStayPoints },
                    modifier = Modifier
                        .background(if (showStayPoints) AccentBlue else CardDark, RoundedCornerShape(8.dp))
                        .border(1.dp, if (showStayPoints) AccentBlue else BorderDark, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Anchor, null, tint = if (showStayPoints) ComposeColor.White else TextSecondary, modifier = Modifier.size(20.dp))
                }
            }

                // 우하단 항해 시작 버튼 (지도와 겹침 방지)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { recorder.startVoyageManually() },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentBlue),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AccentBlue),
                        shape = RoundedCornerShape(4.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp), tint = AccentBlue)
                        Spacer(Modifier.width(6.dp))
                        Text("항해 시작", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AccentBlue)
                    }
                }

                // 우상단 GPS 정보 (항해 시작 전에만)
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .widthIn(max = 160.dp),
                    color = CardDark,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Place, null, Modifier.size(12.dp), tint = TextSecondary)
                            Spacer(Modifier.width(4.dp))
                            Text("GPS", fontSize = 10.sp, color = TextSecondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("위도", fontSize = 10.sp, color = TextSecondary)
                            Text("35.18 N", fontSize = 10.sp, color = TextPrimary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("경도", fontSize = 10.sp, color = TextSecondary)
                            Text("129.08 E", fontSize = 10.sp, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // 우측 사이드바 - design/home.tsx w-80 (320dp)
        Surface(
            modifier = Modifier
                .width(320.dp)
                .fillMaxHeight(),
            color = SurfaceDark,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 탭 - design: flex border-b border-gray-800
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    listOf("개요", "항해기록", "정박지").forEachIndexed { index, label ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .fillMaxWidth()
                                .clickable { activeTab = index },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (activeTab == index) AccentBlue else TextSecondary
                                )
                                if (activeTab == index) {
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(AccentBlue)
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(BorderDark)
                )

                // 탭 콘텐츠 - flex-1 overflow-y-auto, LazyColumn은 부모 scroll 없이 별도 영역
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (activeTab) {
                        0 -> OverviewTab(
                            completedVoyages = completedVoyages,
                            totalDistance = totalDistance,
                            totalDuration = totalDuration,
                            stayPointsCount = stayPointsCount
                        )
                        1 -> VoyagesTab(
                            voyages = completedVoyages,
                            selectedIds = selectedVoyageIds,
                            onToggle = { id ->
                                selectedVoyageIds = if (id in selectedVoyageIds) selectedVoyageIds - id
                                else selectedVoyageIds + id
                            },
                            onClearAll = { selectedVoyageIds = emptySet() }
                        )
                        2 -> LocationsTab(stayPointsForTab)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewTab(
    completedVoyages: List<VoyageEntity>,
    totalDistance: Double,
    totalDuration: Long,
    stayPointsCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 통계 카드 - design: full width
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CardDark,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Route, null, Modifier.size(16.dp), tint = TextSecondary)
                    Spacer(Modifier.width(8.dp))
                    Text("통계", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                }
                Spacer(Modifier.height(12.dp))
                StatRowDark("총 항해", "${completedVoyages.size}", AccentBlue)
                StatRowDark("총 거리", "%.1f nm".format(totalDistance * KM_TO_NM), TextPrimary)
                StatRowDark("총 시간", "${totalDuration / 60} h", TextPrimary)
                StatRowDark("정박지", "$stayPointsCount", AccentGreen)
            }
        }

        // 최근 항해 - design: full width, border-b last:border-0
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CardDark,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("최근 항해", fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                completedVoyages.take(3).forEachIndexed { index, v ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(
                            SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(v.departureTime)),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                        val dur = ((v.arrivalTime ?: 0L) - v.departureTime) / 60000
                        Text(
                            "%.1f nm · ${formatDurationShort(dur)}".format(v.totalDistanceKm * KM_TO_NM),
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    if (index < completedVoyages.take(3).size - 1) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(BorderDark)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRowDark(label: String, value: String, valueColor: ComposeColor) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = TextSecondary)
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun VoyagesTab(
    voyages: List<VoyageEntity>,
    selectedIds: Set<Long>,
    onToggle: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("총 ${voyages.size}개", fontSize = 12.sp, color = TextSecondary)
            if (selectedIds.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text("전체 해제", fontSize = 12.sp, color = AccentRed)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(voyages) { v ->
                val selected = v.id in selectedIds
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(v.id) }
                        .border(
                            1.dp,
                            if (selected) AccentBlue else BorderDark,
                            RoundedCornerShape(12.dp)
                        ),
                    color = if (selected) AccentBlue.copy(alpha = 0.1f) else CardDark,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(v.departureTime)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            val dur = ((v.arrivalTime ?: 0L) - v.departureTime) / 60000
                            Text(
                                "%.1f nm · ${formatDurationShort(dur)}".format(v.totalDistanceKm * KM_TO_NM),
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                            Text("평균 %.1f kts".format(v.avgSpeedKnots), fontSize = 11.sp, color = TextMuted)
                        }
                        if (selected) {
                            Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = AccentBlue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationsTab(stayPoints: List<StayPointEntity>) {
    val dateFormat = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.getDefault())
    Column(
        modifier = Modifier
            .fillMaxSize()
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("총 ${stayPoints.size}개 정박지", fontSize = 12.sp, color = TextSecondary)
        Spacer(Modifier.height(12.dp))
        if (stayPoints.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("정박지 데이터 없음", fontSize = 14.sp, color = TextSecondary)
            }
        } else {
            stayPoints.forEach { sp ->
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    color = CardDark,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "%.5f, %.5f".format(sp.latitude, sp.longitude),
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                        Text(
                            "${dateFormat.format(java.util.Date(sp.startTime))} · ${sp.durationMinutes}분",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMapContent(
    selectedVoyageIds: Set<Long>,
    currentVoyageId: Long?,
    voyages: List<VoyageEntity>,
    repository: VoyageRepository,
    showStayPoints: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    val markers = remember { mutableStateListOf<Marker>() }
    val polylines = remember { mutableStateListOf<Polyline>() }

    var voyagePointsMap by remember { mutableStateOf<Map<Long, List<VoyagePointEntity>>>(emptyMap()) }
    var stayPointsMap by remember { mutableStateOf<Map<Long, List<StayPointEntity>>>(emptyMap()) }
    LaunchedEffect(voyages, selectedVoyageIds, currentVoyageId) {
        val ids = selectedVoyageIds.toMutableSet()
        currentVoyageId?.let { ids.add(it) }
        voyagePointsMap = ids.associateWith { id ->
            withContext(Dispatchers.IO) {
                repository.getPointsByVoyageSync(id)
            }
        }
        stayPointsMap = ids.associateWith { id ->
            withContext(Dispatchers.IO) {
                repository.getStayPointsByVoyageSync(id)
            }
        }
    }

    val mapView = remember {
        MapView(context).apply {
            getMapAsync(OnMapReadyCallback { map ->
                AreaMapLoader.loadAreaMap(
                    context = context,
                    map = map,
                    onFallbackToDemo = {
                        map.setStyle(Style.Builder().fromUri(STYLE_URL)) { _ ->
                            mapLibreMap = map
                            map.cameraPosition = CameraPosition.Builder()
                                .target(LatLng(DEFAULT_LAT, DEFAULT_LON))
                                .zoom(DEFAULT_ZOOM)
                                .build()
                        }
                    },
                    onStyleLoaded = {
                        mapLibreMap = map
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(DEFAULT_LAT, DEFAULT_LON))
                            .zoom(DEFAULT_ZOOM)
                            .build()
                    }
                )
            })
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        mapView.onCreate(null)
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> mapView.onStart()
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> mapView.onResume()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> mapView.onStop()
                androidx.lifecycle.Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    LaunchedEffect(voyagePointsMap, stayPointsMap, mapLibreMap, showStayPoints) {
        mapLibreMap?.let { map ->
            map.getStyle { _ ->
                polylines.forEach { map.removePolyline(it) }
                polylines.clear()
                markers.forEach { it.remove() }
                markers.clear()

                var colorIndex = 0
                val allPoints = mutableListOf<LatLng>()

                // 항적 polyline (2개 이상) 또는 단일 포인트 마커
                voyagePointsMap.forEach { (voyageId, points) ->
                    if (points.isEmpty()) return@forEach
                    val latLngs = points.map { LatLng(it.latitude, it.longitude) }
                    allPoints.addAll(latLngs)
                    val color = if (voyageId == currentVoyageId) "#51cf66" else ROUTE_COLORS[colorIndex % ROUTE_COLORS.size]
                    colorIndex++
                    if (latLngs.size >= 2) {
                        val polyline = map.addPolyline(
                            PolylineOptions()
                                .addAll(latLngs)
                                .color(Color.parseColor(color))
                                .width(5f)
                        )
                        polylines.add(polyline)
                    } else {
                        val marker = map.addMarker(
                            MarkerOptions()
                                .position(latLngs.first())
                                .title("항적 시작")
                        )
                        markers.add(marker)
                    }
                }

                // 정박지 마커
                if (showStayPoints) {
                    stayPointsMap.forEach { (_, points) ->
                        points.forEach { sp ->
                            val latLng = LatLng(sp.latitude, sp.longitude)
                            allPoints.add(latLng)
                            val marker = map.addMarker(
                                MarkerOptions()
                                    .position(latLng)
                                    .title("정박지 ${sp.durationMinutes}분")
                            )
                            markers.add(marker)
                        }
                    }
                }

                if (allPoints.isNotEmpty()) {
                    val first = allPoints.first()
                    map.cameraPosition = CameraPosition.Builder()
                        .target(first)
                        .zoom(DEFAULT_ZOOM)
                        .build()
                }
            }
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxSize()
    )
}
