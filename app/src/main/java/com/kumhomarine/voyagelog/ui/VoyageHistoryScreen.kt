package com.kumhomarine.voyagelog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kumhomarine.voyagelog.VoyageLogApplication
import com.kumhomarine.voyagelog.data.database.entity.VoyageEntity
import com.kumhomarine.voyagelog.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

private const val KM_TO_NM = 1.0 / 1.852

private fun startOfDay(ts: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = ts }
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

private fun endOfDay(ts: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = ts }
    c.set(Calendar.HOUR_OF_DAY, 23)
    c.set(Calendar.MINUTE, 59)
    c.set(Calendar.SECOND, 59)
    c.set(Calendar.MILLISECOND, 999)
    return c.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoyageHistoryScreen(
    onVoyageClick: ((Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val app = context.applicationContext as VoyageLogApplication
    val repository = app.voyageRepository
    val scope = rememberCoroutineScope()

    val voyages by repository.getAllVoyages().collectAsState(initial = emptyList())
    val completedVoyages = remember(voyages) {
        voyages.filter { it.arrivalTime != null }.sortedByDescending { it.departureTime }
    }

    var searchTerm by remember { mutableStateOf("") }
    var filterStartDate by remember { mutableStateOf<Long?>(null) }
    var filterEndDate by remember { mutableStateOf<Long?>(null) }
    var manualLogsMap by remember { mutableStateOf<Map<Long, List<String>>>(emptyMap()) }

    LaunchedEffect(completedVoyages, searchTerm) {
        if (searchTerm.isNotEmpty()) {
            manualLogsMap = withContext(Dispatchers.IO) {
                completedVoyages.associate { voyage ->
                    val logs = repository.getManualLogsByVoyageSync(voyage.id)
                    voyage.id to logs.map { it.content }
                }
            }
        } else {
            manualLogsMap = emptyMap()
        }
    }

    val dateFormat = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault())
    val dateFormatShort = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
    fun formatDate(ts: Long) = dateFormat.format(Date(ts))

    // 시작/종료 중 하나만 선택 시 둘 다 같은 날짜로 (그날 기록만)
    fun onStartDatePicked(ts: Long) {
        val dayStart = startOfDay(ts)
        filterStartDate = dayStart
        if (filterEndDate == null) filterEndDate = endOfDay(ts)
    }
    fun onEndDatePicked(ts: Long) {
        val dayEnd = endOfDay(ts)
        filterEndDate = dayEnd
        if (filterStartDate == null) filterStartDate = startOfDay(ts)
    }

    val filteredVoyages = remember(completedVoyages, searchTerm, filterStartDate, filterEndDate, manualLogsMap) {
        completedVoyages.filter { voyage ->
            val matchesSearch = searchTerm.isEmpty() ||
                formatDate(voyage.departureTime).contains(searchTerm, ignoreCase = true) ||
                (voyage.arrivalTime?.let { formatDate(it).contains(searchTerm, ignoreCase = true) } ?: false) ||
                (manualLogsMap[voyage.id]?.any { it.contains(searchTerm, ignoreCase = true) } ?: false)
            val matchesDate = when {
                filterStartDate == null && filterEndDate == null -> true
                filterStartDate != null && filterEndDate != null -> {
                    val voyageEnd = voyage.arrivalTime ?: voyage.departureTime
                    voyage.departureTime <= filterEndDate!! && voyageEnd >= filterStartDate!!
                }
                else -> true
            }
            matchesSearch && matchesDate
        }
    }

    val totalDistanceNm = filteredVoyages.sumOf { it.totalDistanceKm * KM_TO_NM }
    val totalDurationMin = filteredVoyages.sumOf { v ->
        (v.arrivalTime ?: 0L) - v.departureTime
    } / 60000

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // 상단 툴바: 제목 + 검색 + 시작/종료 날짜 (데스크톱 스타일)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .border(1.dp, BorderDark)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "항해 기록",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.width(16.dp))
                    // 검색 필드 - 높이 증가 (48.dp)
                    OutlinedTextField(
                        value = searchTerm,
                        onValueChange = { searchTerm = it },
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .heightIn(min = 48.dp),
                        placeholder = {
                            Text("날짜/메모 검색...", color = TextMuted, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, null, Modifier.size(20.dp), tint = TextSecondary)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BorderDark,
                            unfocusedBorderColor = BorderDark,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = AccentBlue
                        ),
                        shape = RoundedCornerShape(4.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontFamily = FontFamily.Monospace),
                        singleLine = true
                    )
                    Spacer(Modifier.width(12.dp))
                    // 시작 날짜 (클릭 시 달력 선택)
                    DateFilterChip(
                        label = "시작",
                        dateMillis = filterStartDate,
                        dateFormatShort = dateFormatShort,
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = filterStartDate ?: System.currentTimeMillis() }
                            android.app.DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val c = Calendar.getInstance().apply { set(y, m, d) }
                                    onStartDatePicked(c.timeInMillis)
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    // 종료 날짜 (클릭 시 달력 선택)
                    DateFilterChip(
                        label = "종료",
                        dateMillis = filterEndDate,
                        dateFormatShort = dateFormatShort,
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = filterEndDate ?: filterStartDate ?: System.currentTimeMillis() }
                            android.app.DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val c = Calendar.getInstance().apply { set(y, m, d) }
                                    onEndDatePicked(c.timeInMillis)
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                    )
                    if (filterStartDate != null || filterEndDate != null) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier.clickable {
                                filterStartDate = null
                                filterEndDate = null
                            },
                            color = CardDark,
                            shape = RoundedCornerShape(4.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
                        ) {
                            Text(
                                text = "전체",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                fontSize = 13.sp,
                                color = TextSecondary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
                Text(
                    text = "${filteredVoyages.size}건 / %.0f nm / ${totalDurationMin / 60}h".format(totalDistanceNm),
                    fontSize = 12.sp,
                    color = TextSecondary,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // 테이블 본문 (차트플로터 스타일)
        if (filteredVoyages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(BackgroundDark)
                    .border(1.dp, BorderDark),
                contentAlignment = Alignment.Center
            ) {
                Text("항해 기록이 없습니다", color = TextMuted, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
            }
        } else {
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                VoyageTableHeader()
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filteredVoyages) { voyage ->
                        VoyageTableRow(
                            voyage = voyage,
                            repository = repository,
                            onClick = onVoyageClick?.let { { it(voyage.id) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DateFilterChip(
    label: String,
    dateMillis: Long?,
    dateFormatShort: SimpleDateFormat,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = CardDark,
        shape = RoundedCornerShape(4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.CalendarMonth, null, Modifier.size(18.dp), tint = TextSecondary)
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (dateMillis != null) "$label ${dateFormatShort.format(Date(dateMillis))}" else "$label (전체)",
                fontSize = 13.sp,
                color = if (dateMillis != null) TextPrimary else TextMuted,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

// 테이블 헤더 - 차트플로터 스타일
@Composable
private fun VoyageTableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(SurfaceDark)
            .border(1.dp, BorderDark)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableCell("출항", 1.4f)
        TableCell("귀항", 1.4f)
        TableCell("거리", 0.6f)
        TableCell("시간", 0.8f)
        TableCell("평균", 0.5f)
        TableCell("최고", 0.5f)
        TableCell("항적", 0.5f)
        TableCell("정박", 0.5f)
        TableCell("수동", 0.5f)
    }
}

@Composable
private fun RowScope.TableCell(text: String, weight: Float) {
    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight(),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            color = TextSecondary,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun VoyageTableRow(
    voyage: VoyageEntity,
    repository: com.kumhomarine.voyagelog.data.repository.VoyageRepository,
    onClick: (() -> Unit)? = null
) {
    val dateFormat = SimpleDateFormat("yy/MM/dd HH:mm", Locale.getDefault())
    val durationMin = voyage.arrivalTime?.let { (it - voyage.departureTime) / 60000 } ?: 0
    val durationStr = "${durationMin / 60}h ${durationMin % 60}m"

    var manualLogCount by remember { mutableStateOf(0) }
    var trackPointsCount by remember { mutableStateOf(0) }
    var stayPointsCount by remember { mutableStateOf(0) }
    LaunchedEffect(voyage.id) {
        withContext(Dispatchers.IO) {
            manualLogCount = repository.getManualLogsByVoyageSync(voyage.id).size
            trackPointsCount = repository.getPointsByVoyageSync(voyage.id).size
            stayPointsCount = repository.getStayPointsByVoyageSync(voyage.id).size
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(CardDark)
            .border(1.dp, BorderDark)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableCellValue(dateFormat.format(Date(voyage.departureTime)), 1.4f)
        TableCellValue(
            voyage.arrivalTime?.let { dateFormat.format(Date(it)) } ?: "-",
            1.4f
        )
        TableCellValue("%.1f".format(voyage.totalDistanceKm * KM_TO_NM), 0.6f)
        TableCellValue(durationStr, 0.8f)
        TableCellValue("%.1f".format(voyage.avgSpeedKnots), 0.5f)
        TableCellValue("%.1f".format(voyage.maxSpeedKnots), 0.5f)
        TableCellValue("$trackPointsCount", 0.5f)
        TableCellValue("$stayPointsCount", 0.5f)
        TableCellValue(if (manualLogCount > 0) "$manualLogCount" else "-", 0.5f)
    }
}

@Composable
private fun RowScope.TableCellValue(text: String, weight: Float) {
    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight(),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            color = TextPrimary,
            fontFamily = FontFamily.Monospace
        )
    }
}
