package com.kumhomarine.voyagelog.ui

import androidx.compose.foundation.background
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
import com.kumhomarine.voyagelog.map.AreaMapLoader
import com.kumhomarine.voyagelog.VoyageLogApplication
import com.kumhomarine.voyagelog.data.database.entity.ManualLogEntity
import com.kumhomarine.voyagelog.data.repository.VoyageRepository
import com.kumhomarine.voyagelog.data.database.entity.StayPointEntity
import com.kumhomarine.voyagelog.data.database.entity.VoyagePointEntity
import com.kumhomarine.voyagelog.data.database.entity.WaypointEntity
import com.kumhomarine.voyagelog.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
private const val DEFAULT_LAT = 35.136565
private const val DEFAULT_LON = 129.071632
private const val DEFAULT_ZOOM = 11.0
private const val KM_TO_NM = 1.0 / 1.852

private fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return "%02d:%02d:%02d".format(h, m, s)
}

@Composable
fun MapScreen(
    voyagePoints: List<VoyagePointEntity>,
    stayPoints: List<StayPointEntity>,
    waypoints: List<WaypointEntity>,
    onAddWaypoint: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    val markers = remember { mutableStateListOf<Marker>() }
    var voyagePolyline by remember { mutableStateOf<Polyline?>(null) }

    val mapView = remember {
        MapView(context).apply {
            getMapAsync(OnMapReadyCallback { map ->
                fun onMapReady() {
                    mapLibreMap = map
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(DEFAULT_LAT, DEFAULT_LON))
                        .zoom(DEFAULT_ZOOM)
                        .build()
                    map.addOnMapLongClickListener { point ->
                        onAddWaypoint(point.latitude, point.longitude)
                        true
                    }
                }
                AreaMapLoader.loadAreaMap(
                    context = context,
                    map = map,
                    onFallbackToDemo = {
                        map.setStyle(Style.Builder().fromUri(STYLE_URL)) { _ ->
                            onMapReady()
                        }
                    },
                    onStyleLoaded = { onMapReady() }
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

    LaunchedEffect(voyagePoints, stayPoints, waypoints, mapLibreMap) {
        mapLibreMap?.let { map ->
            map.getStyle { _ ->
                markers.forEach { it.remove() }
                markers.clear()
                voyagePolyline?.let { map.removePolyline(it) }
                voyagePolyline = null

                if (voyagePoints.isNotEmpty()) {
                    val points = voyagePoints.map { LatLng(it.latitude, it.longitude) }
                    voyagePolyline = map.addPolyline(
                        PolylineOptions()
                            .addAll(points)
                            .color(Color.parseColor("#22c55e"))
                            .width(5f)
                    )
                    val first = points.first()
                    map.cameraPosition = CameraPosition.Builder()
                        .target(first)
                        .zoom(DEFAULT_ZOOM)
                        .build()
                }

                stayPoints.forEach { sp ->
                    val m = map.addMarker(
                        MarkerOptions()
                            .position(LatLng(sp.latitude, sp.longitude))
                            .title("정박지 ${sp.durationMinutes}분")
                    )
                    markers.add(m)
                }
                if (voyagePoints.isEmpty() && stayPoints.isNotEmpty()) {
                    val first = stayPoints.first()
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(first.latitude, first.longitude))
                        .zoom(DEFAULT_ZOOM)
                        .build()
                }

                waypoints.forEach { wp ->
                    val m = map.addMarker(
                        MarkerOptions()
                            .position(LatLng(wp.latitude, wp.longitude))
                            .title(wp.name)
                    )
                    markers.add(m)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )
        Text(
            text = "지도를 길게 눌러 포인트 추가",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = com.kumhomarine.voyagelog.ui.theme.TextSecondary.copy(alpha = 0.8f)
        )
    }
}

/**
 * design/active-voyage.tsx - 항해 진행 중 화면
 * - 전체 화면 지도
 * - 하단 중앙: 항해 통계 (2x2), 수동 기록 패널, 항해 종료 버튼
 */
@Composable
fun MapScreenContent(
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as VoyageLogApplication
    val voyageRepo = app.voyageRepository
    val waypointRepo = app.waypointRepository
    val recorder = app.voyageRecorderManager
    val scope = rememberCoroutineScope()

    val currentVoyage by recorder.currentVoyage.collectAsState()
    val voyages by voyageRepo.getAllVoyages().collectAsState(initial = emptyList())
    val waypoints by waypointRepo.getAllWaypoints().collectAsState(initial = emptyList())

    // 항해 없을 때 (직접 MAP 탭 선택 등) 잠시 대기 후 홈으로. startVoyage 직후엔 DB 반영되면 자동으로 전환
    if (currentVoyage == null) {
        LaunchedEffect(Unit) {
            delay(600)
            onNavigateBack()
        }
        Box(Modifier.fillMaxSize()) {
            MapScreen(
                voyagePoints = emptyList(),
                stayPoints = emptyList(),
                waypoints = waypoints,
                onAddWaypoint = { _, _ -> })
        }
        return
    }

    val voyage = currentVoyage!!
    var voyagePoints by remember { mutableStateOf<List<VoyagePointEntity>>(emptyList()) }
    var stayPoints by remember { mutableStateOf<List<StayPointEntity>>(emptyList()) }
    val lastLocation by recorder.lastLocation.collectAsState()
    LaunchedEffect(voyage.id, voyages) {
        voyagePoints = voyageRepo.getPointsByVoyageSync(voyage.id)
        stayPoints = voyageRepo.getStayPointsByVoyageSync(voyage.id)
    }

    var durationSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(voyage.id) {
        while (true) {
            durationSeconds = (System.currentTimeMillis() - voyage.departureTime) / 1000
            delay(1000)
        }
    }

    var manualLogs by remember { mutableStateOf<List<ManualLogEntity>>(emptyList()) }
    LaunchedEffect(voyage.id) {
        voyageRepo.getManualLogsByVoyage(voyage.id).collect { manualLogs = it }
    }

    var addWaypointState by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var showManualLogForm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        MapScreen(
            voyagePoints = voyagePoints,
            stayPoints = stayPoints,
            waypoints = waypoints,
            onAddWaypoint = { lat, lon -> addWaypointState = Pair(lat, lon) }
        )

        // LIVE 배지 - 우상단
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .shadow(8.dp, RoundedCornerShape(20.dp)),
            color = Red600,
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(ComposeColor.White, RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "LIVE",
                    color = ComposeColor.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 하단 패널들 - design active-voyage
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // 항해 통계 (2x2) - 다크 테마
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(12.dp)),
                color = com.kumhomarine.voyagelog.ui.theme.CardDark,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ActiveStatCell(
                            Icons.Default.Speed,
                            "현재 속도",
                            "%.1f kts".format(lastLocation?.first ?: 0f)
                        )
                        ActiveStatCell(
                            Icons.Default.Explore,
                            "방향",
                            "%.0f°".format(lastLocation?.second ?: 0f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ActiveStatCell(
                            Icons.Default.AccessTime,
                            "운항 시간",
                            formatDuration(durationSeconds)
                        )
                        ActiveStatCell(
                            Icons.Default.Place,
                            "총 거리",
                            "%.1f nm".format(voyage.totalDistanceKm * KM_TO_NM)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 수동 기록 패널 - 다크 테마
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(12.dp)),
                color = com.kumhomarine.voyagelog.ui.theme.CardDark,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "수동 기록",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = com.kumhomarine.voyagelog.ui.theme.TextPrimary
                        )
                        Button(
                            onClick = { showManualLogForm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = com.kumhomarine.voyagelog.ui.theme.AccentBlue),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Description,
                                null,
                                Modifier.size(18.dp),
                                tint = ComposeColor.White
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("기록 추가", fontSize = 12.sp)
                        }
                    }
                    if (manualLogs.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Description,
                                null,
                                Modifier.size(32.dp),
                                tint = com.kumhomarine.voyagelog.ui.theme.TextSecondary.copy(alpha = 0.5f)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("수동 기록이 없습니다", fontSize = 14.sp, color = com.kumhomarine.voyagelog.ui.theme.TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(manualLogs.reversed()) { log ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(
                                            Date(
                                                log.timestamp
                                            )
                                        ),
                                        fontSize = 12.sp,
                                        color = com.kumhomarine.voyagelog.ui.theme.TextSecondary
                                    )
                                    Text(log.content, fontSize = 14.sp, color = com.kumhomarine.voyagelog.ui.theme.TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 항해 종료 버튼
            Button(
                onClick = {
                    scope.launch {
                        recorder.endVoyageManually()
                        onNavigateBack()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .shadow(12.dp, RoundedCornerShape(12.dp)),
                colors = ButtonDefaults.buttonColors(containerColor = Red600),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    Icons.Default.StopCircle,
                    null,
                    Modifier.size(24.dp),
                    tint = ComposeColor.White
                )
                Spacer(Modifier.width(8.dp))
                Text("항해 종료", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        addWaypointState?.let { (lat, lon) ->
            AddWaypointDialog(
                latitude = lat,
                longitude = lon,
                onDismiss = { addWaypointState = null },
                onConfirm = { name: String ->
                    scope.launch {
                        waypointRepo.insertWaypoint(
                            WaypointEntity(name = name, latitude = lat, longitude = lon)
                        )
                        addWaypointState = null
                    }
                }
            )
        }

        if (showManualLogForm) {
            AddManualLogDialog(
                voyageId = voyage.id,
                voyageRepo = voyageRepo,
                onDismiss = { showManualLogForm = false },
                onSaved = { showManualLogForm = false }
            )
        }
    }
}

@Composable
private fun ActiveStatCell(
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        label: String,
        value: String
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(0.48f)
        ) {
        Surface(
            color = com.kumhomarine.voyagelog.ui.theme.AccentBlue.copy(alpha = 0.1f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(icon, null, Modifier.padding(8.dp).size(20.dp), tint = com.kumhomarine.voyagelog.ui.theme.AccentBlue)
            }
            Spacer(Modifier.width(12.dp))
        Column {
            Text(label, fontSize = 12.sp, color = com.kumhomarine.voyagelog.ui.theme.TextSecondary)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = com.kumhomarine.voyagelog.ui.theme.TextPrimary)
        }
        }
    }

@Composable
private fun AddManualLogDialog(
        voyageId: Long,
        voyageRepo: VoyageRepository,
        onDismiss: () -> Unit,
        onSaved: () -> Unit
    ) {
        var content by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("수동 기록 추가", fontSize = 16.sp) },
            text = {
                Column {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("메모, 날씨, 파고 등 기록") },
                        minLines = 3
                    )
                }
            },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch {
                        if (content.isNotBlank()) {
                            voyageRepo.insertManualLog(
                                ManualLogEntity(
                                    voyageId = voyageId,
                                    logType = "NOTE",
                                    content = content
                                )
                            )
                        }
                        onSaved()
                    }
                }
            ) {
                Text("저장", color = com.kumhomarine.voyagelog.ui.theme.AccentBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소", color = com.kumhomarine.voyagelog.ui.theme.TextSecondary)
            }
        }
        )
    }

@Composable
fun AddWaypointDialog(
        latitude: Double,
        longitude: Double,
        onDismiss: () -> Unit,
        onConfirm: (String) -> Unit
    ) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("포인트 추가", fontSize = 14.sp) },
            text = {
                Column {
                    Text(
                        "위치: %.5f, %.5f".format(latitude, longitude),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("이름") },
                        placeholder = { Text("예: 자주 가는 항구") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onConfirm(if (name.isBlank()) "포인트" else name) }) {
                    Text("저장", color = com.kumhomarine.voyagelog.ui.theme.AccentBlue, fontSize = 12.sp)
                }
            },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    "취소",
                    color = com.kumhomarine.voyagelog.ui.theme.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
        )
    }
