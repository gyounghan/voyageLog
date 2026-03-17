package com.kumhomarine.voyagelog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kumhomarine.voyagelog.VoyageLogApplication
import com.kumhomarine.voyagelog.ui.theme.*
import java.util.*

private const val KM_TO_NM = 1.0 / 1.852

@Composable
fun StatisticsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as VoyageLogApplication
    val repository = app.voyageRepository
    val voyages by repository.getAllVoyages().collectAsState(initial = emptyList())
    val completedVoyages = remember(voyages) { voyages.filter { it.arrivalTime != null } }

    val totalDistanceKm = completedVoyages.sumOf { it.totalDistanceKm }
    val totalDistanceNm = totalDistanceKm * KM_TO_NM
    val totalDurationMin = completedVoyages.sumOf { v ->
        (v.arrivalTime ?: 0L) - v.departureTime
    } / 60000
    val avgSpeed = if (completedVoyages.isNotEmpty()) {
        completedVoyages.map { it.avgSpeedKnots }.filter { it > 0 }.average().toFloat()
    } else 0f

    // 월별 데이터
    val monthlyData = remember(completedVoyages) {
        val map = mutableMapOf<String, Pair<Double, Long>>()
        completedVoyages.forEach { v ->
            val cal = Calendar.getInstance().apply { timeInMillis = v.departureTime }
            val key = "${cal.get(Calendar.YEAR)}-${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}"
            val (dist, dur) = map.getOrDefault(key, 0.0 to 0L)
            val distKm = dist + v.totalDistanceKm
            val durMin = dur + ((v.arrivalTime ?: 0L) - v.departureTime) / 60000
            map[key] = distKm to durMin
        }
        map.entries.sortedBy { it.key }.map { (month, data) ->
            Triple(month, data.first, data.second)
        }
    }

    var thisMonthDist by remember { mutableStateOf(0.0) }
    var thisMonthDur by remember { mutableStateOf(0L) }
    LaunchedEffect(monthlyData) {
        val cal = Calendar.getInstance()
        val thisKey = "${cal.get(Calendar.YEAR)}-${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}"
        val found = monthlyData.find { it.first == thisKey }
        thisMonthDist = found?.second ?: 0.0
        thisMonthDur = found?.third ?: 0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(bottom = 16.dp)
                .fillMaxWidth()
                .height(40.dp)
                .background(SurfaceDark)
                .border(1.dp, BorderDark)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("항해 통계", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }

        // 요약 통계 - 플랫한 데스크톱 스타일 (그라데이션 제거)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatFlatCard(
                title = "총 항해 횟수",
                value = "${completedVoyages.size}",
                unit = "회",
                modifier = Modifier.weight(1f)
            )
            StatFlatCard(
                title = "총 항해 거리",
                value = "%.0f".format(totalDistanceNm),
                unit = "nm",
                modifier = Modifier.weight(1f)
            )
            StatFlatCard(
                title = "총 운항 시간",
                value = "${totalDurationMin / 60}",
                unit = "h",
                modifier = Modifier.weight(1f)
            )
            StatFlatCard(
                title = "평균 속도",
                value = "%.1f".format(avgSpeed),
                unit = "kts",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 월별 항해 거리 막대 차트
        if (monthlyData.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                color = CardDark,
                shape = RoundedCornerShape(4.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("월별 항해 거리", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(16.dp))
                    BarChart(
                        data = monthlyData.map { it.second },
                        labels = monthlyData.map { formatMonth(it.first) },
                        modifier = Modifier.fillMaxWidth(),
                        barColor = AccentBlue
                    )
                }
            }
        }

        // 월별 운항 시간 라인 차트
        if (monthlyData.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                color = CardDark,
                shape = RoundedCornerShape(4.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("월별 운항 시간", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(16.dp))
                    LineChart(
                        data = monthlyData.map { (it.third / 60).toFloat() },
                        labels = monthlyData.map { formatMonth(it.first) },
                        modifier = Modifier.fillMaxWidth(),
                        lineColor = AccentGreen
                    )
                }
            }
        }

        // 평균 항해 + 이번 달 통계
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                color = CardDark,
                shape = RoundedCornerShape(4.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("평균 항해", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(12.dp))
                    StatRow("평균 거리", if (completedVoyages.isNotEmpty()) "%.1f nm".format(totalDistanceNm / completedVoyages.size) else "0.0 nm")
                    StatRow("평균 시간", if (completedVoyages.isNotEmpty()) "${(totalDurationMin / completedVoyages.size) / 60}시간" else "0시간")
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                color = CardDark,
                shape = RoundedCornerShape(4.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("이번 달 통계", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(12.dp))
                    StatRow("항해 거리", "%.1f nm".format(thisMonthDist * KM_TO_NM))
                    StatRow("운항 시간", "${thisMonthDur / 60}시간")
                }
            }
        }
    }
}

private fun formatMonth(monthKey: String): String {
    val (y, m) = monthKey.split("-")
    return "${y.takeLast(2)}년 ${m}월"
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextSecondary, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = TextPrimary)
    }
}

@Composable
private fun BarChart(
    data: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    barColor: Color = AccentBlue
) {
    val maxVal = data.maxOrNull() ?: 1.0

    Column(modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxWidth().height(180.dp).clipToBounds()) {
        val step = size.width / data.size.coerceAtLeast(1)
        val barWidth = (step * 0.65f).coerceAtLeast(8f)
        val leftOffset = (step - barWidth) / 2f
        val chartHeight = size.height * 0.75f

        data.forEachIndexed { i, value ->
            val barHeight = if (maxVal > 0) (value / maxVal * chartHeight).toFloat().coerceAtLeast(4f) else 4f
            val left = i * step + leftOffset
            val top = size.height - 20f - barHeight
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4f)
            )
        }
    }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            labels.take(6).forEach { label ->
                Text(label, fontSize = 10.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun LineChart(
    data: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    lineColor: Color = AccentGreen
) {
    val maxVal = data.maxOrNull() ?: 1f
    val path = Path()

    Column(modifier = modifier) {
    Canvas(modifier = Modifier.fillMaxWidth().height(180.dp).clipToBounds()) {
        val chartWidth = size.width
        val chartHeight = size.height * 0.7f
        val padding = 40f

        if (data.isNotEmpty()) {
            val stepX = if (data.size > 1) (chartWidth - padding * 2) / (data.size - 1) else 0f
            path.apply {
                reset()
                data.forEachIndexed { i, value ->
                    val x = padding + i * stepX
                    val y = size.height - padding - (value / maxVal * chartHeight).coerceIn(0f, chartHeight)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
            data.forEachIndexed { i, value ->
                val stepX = if (data.size > 1) (chartWidth - padding * 2) / (data.size - 1) else 0f
                val x = padding + i * stepX
                val y = size.height - padding - (value / maxVal * chartHeight).coerceIn(0f, chartHeight)
                drawCircle(color = lineColor, radius = 6f, center = Offset(x, y))
                drawCircle(color = Color.White, radius = 3f, center = Offset(x, y))
            }
        }
    }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            labels.take(6).forEach { label ->
                Text(label, fontSize = 10.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun StatFlatCard(
    title: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CardDark,
        shape = RoundedCornerShape(4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(title, fontSize = 11.sp, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Spacer(modifier = Modifier.width(4.dp))
                Text(unit, fontSize = 11.sp, color = TextMuted)
            }
        }
    }
}
