package com.kumhomarine.voyagelog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kumhomarine.voyagelog.VoyageLogApplication
import com.kumhomarine.voyagelog.data.database.entity.VoyageEntity
import com.kumhomarine.voyagelog.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoyageLogScreen() {
    var currentScreen by remember { mutableStateOf(NavScreen.HOME) }
    var selectedVoyageIdToShowOnMap by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val recorder = (context.applicationContext as VoyageLogApplication).voyageRecorderManager
    val currentVoyage by recorder.currentVoyage.collectAsState()

    // 데스크톱/차트플로터 스타일: 상단 헤더(풀폭) + 하단 Row(사이드바 + 콘텐츠) - 헤더 세이프 영역 보장
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(com.kumhomarine.voyagelog.ui.theme.BackgroundDark)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.End + WindowInsetsSides.Bottom))
    ) {
        // 상단 툴바 - 풀폭, 사이드바와 분리되어 세이프 영역 확보
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .height(44.dp)
                .background(com.kumhomarine.voyagelog.ui.theme.SurfaceDark)
                .border(1.dp, com.kumhomarine.voyagelog.ui.theme.BorderDark)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "E-LOG CHART",
                    color = com.kumhomarine.voyagelog.ui.theme.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = java.text.SimpleDateFormat("yy/MM/dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date()),
                    color = com.kumhomarine.voyagelog.ui.theme.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        // 하단: 좌측 사이드바 + 메인 콘텐츠
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            SidebarNav(
                currentScreen = currentScreen,
                onScreenSelected = { currentScreen = it }
            )

            // Main Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (currentScreen) {
                    NavScreen.HOME -> HomeMapScreen(
                        selectedVoyageIdToShowOnMap = selectedVoyageIdToShowOnMap,
                        onVoyageShownOnMap = { selectedVoyageIdToShowOnMap = null }
                    )
                    NavScreen.HISTORY -> VoyageHistoryScreen(
                        onVoyageClick = { voyageId ->
                            selectedVoyageIdToShowOnMap = voyageId
                            currentScreen = NavScreen.HOME
                        }
                    )
                    NavScreen.STATISTICS -> StatisticsScreen()
                    NavScreen.SETTINGS -> SettingsScreen()
                }
            }
        }
    }
}

@Composable
private fun HomeScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as VoyageLogApplication
    val repository = app.voyageRepository
    val recorder = app.voyageRecorderManager
    val scope = rememberCoroutineScope()

    val voyages by repository.getAllVoyages().collectAsState(initial = emptyList())
    val currentVoyage by recorder.currentVoyage.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CurrentVoyageCard(
                voyage = currentVoyage,
                onStart = { recorder.startVoyageManually() },
                onEnd = { recorder.endVoyageManually() }
            )
        }

        item {
            val completedVoyages = voyages.filter { it.arrivalTime != null }
            val totalDistance = completedVoyages.sumOf { it.totalDistanceKm }
            val totalDuration = completedVoyages.sumOf { v ->
                (v.arrivalTime ?: 0L) - v.departureTime
            } / 60000

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    value = completedVoyages.size.toString(),
                    label = "총 항해",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = "%.1f".format(totalDistance),
                    label = "총 거리 (km)",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = "${totalDuration / 60}",
                    label = "총 시간 (h)",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.List,
                    contentDescription = null,
                    tint = Navy,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "최근 항해 기록",
                    color = Slate900,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (voyages.isEmpty()) {
            item { EmptyVoyageState() }
        } else {
            items(voyages) { voyage ->
                VoyageListItem(
                    voyage = voyage,
                    onDelete = if (voyage.arrivalTime != null) {
                        { scope.launch { repository.deleteVoyage(voyage) } }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun CurrentVoyageCard(
    voyage: VoyageEntity?,
    onStart: () -> Unit,
    onEnd: () -> Unit
) {
    if (voyage != null) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .shadow(8.dp, RoundedCornerShape(12.dp))
                .border(2.dp, Green500, RoundedCornerShape(12.dp)),
            color = Green50,
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = Green500,
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Speed,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "항해 진행 중",
                            color = Green900,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = SimpleDateFormat("MM/dd HH:mm", Locale.getDefault())
                                .format(Date(voyage.departureTime)) + "부터",
                            color = Green700,
                            fontSize = 12.sp
                        )
                    }
                }
                val duration = (System.currentTimeMillis() - voyage.departureTime) / 60000
                Row(
                    modifier = Modifier.fillMaxWidth(0.5f),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    InfoChip("거리", "%.2f km".format(voyage.totalDistanceKm))
                    InfoChip("시간", "${duration}분")
                    InfoChip("최고", "%.1f kts".format(voyage.maxSpeedKnots))
                }
                Button(
                    onClick = onEnd,
                    colors = ButtonDefaults.buttonColors(containerColor = Green600),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("귀항")
                }
            }
        }
    } else {
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .heightIn(min = 120.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Navy),
            shape = RoundedCornerShape(12.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = Color.White
                )
                Text(
                    text = "항해 시작",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "새로운 항해 기록을 시작합니다",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.shadow(4.dp, RoundedCornerShape(12.dp)),
        color = Color.White,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = Navy,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = Slate600,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = Slate600,
            fontSize = 11.sp
        )
        Text(
            text = value,
            color = Slate900,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun EmptyVoyageState() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.DirectionsBoat,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = Slate600.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "아직 항해 기록이 없습니다",
                color = Slate600,
                fontSize = 14.sp
            )
        }
    }
}
