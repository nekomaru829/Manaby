package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DayStudyBar
import com.example.data.LocalSessionRecord
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectStackedWeeklyBars(
    bars: List<DayStudyBar>,
    sessions: List<LocalSessionRecord>,
    subjectColorMap: Map<String, Color>,
    todayKey: String,
    modifier: Modifier = Modifier
) {
    val defaultColor = MaterialTheme.colorScheme.primary
    val perDaySubjects = remember(sessions, bars) {
        val barKeys = bars.map { it.dateKey }.toSet()
        sessions
            .filter { it.dateKey in barKeys }
            .groupBy { it.dateKey }
            .mapValues { (_, list) ->
                list.groupBy { it.subject }
                    .mapValues { (_, sList) -> sList.sumOf { it.durationMinutes } }
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value }
            }
    }
    val legendSubjects = remember(perDaySubjects) {
        perDaySubjects.values.flatten()
            .groupBy { it.first }
            .mapValues { (_, list) -> list.sumOf { it.second } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
    }
    val maxMinutes = remember(bars) { bars.maxOfOrNull { it.minutes }?.coerceAtLeast(30L) ?: 30L }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                val isToday = bar.dateKey == todayKey
                val segments = perDaySubjects[bar.dateKey].orEmpty()
                val totalFraction = (bar.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                val barTotalHeight = (totalFraction * 84f).dp.coerceAtLeast(8.dp)

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (bar.minutes > 0L) {
                        Text(
                            text = "${bar.minutes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    if (segments.isEmpty() || bar.minutes <= 0L) {
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .width(20.dp)
                                .height(barTotalHeight)
                                .clip(RoundedCornerShape(6.dp)),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            segments.forEach { (subject, mins) ->
                                val weight = mins.toFloat().coerceAtLeast(1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(weight)
                                        .background(subjectColorMap[subject] ?: defaultColor)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = bar.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (isToday) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (legendSubjects.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                legendSubjects.forEach { subject ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(subjectColorMap[subject] ?: defaultColor)
                        )
                        Text(
                            text = subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyStudyCalendar(
    sessions: List<LocalSessionRecord>,
    subjectColorMap: Map<String, Color>,
    todayKey: String,
    modifier: Modifier = Modifier
) {
    val defaultColor = MaterialTheme.colorScheme.primary
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDateKey by remember { mutableStateOf(todayKey) }

    val calendarData = remember(monthOffset) {
        val cal = Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        Triple(year, month, firstDayOfWeek to daysInMonth)
    }
    val year = calendarData.first
    val month = calendarData.second
    val leadingBlanks = calendarData.third.first
    val daysInMonth = calendarData.third.second

    val monthPrefix = "%04d-%02d-".format(Locale.US, year, month)
    val dayMap = remember(sessions, monthPrefix) {
        sessions
            .filter { it.dateKey.startsWith(monthPrefix) }
            .groupBy { it.dateKey }
            .mapValues { (_, list) ->
                list.groupBy { it.subject }
                    .mapValues { (_, sList) -> sList.sumOf { it.durationMinutes } }
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key to it.value }
            }
    }
    val monthTotalMinutes = remember(dayMap) {
        dayMap.values.flatten().sumOf { it.second }
    }

    val weekHeaders = listOf("日", "月", "火", "水", "木", "金", "土")

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Month switcher header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { monthOffset -= 1 },
                modifier = Modifier.testTag("calendar_prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "前の月"
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${year}年${month}月",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "月間合計 ${monthTotalMinutes}分",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { monthOffset += 1 },
                modifier = Modifier.testTag("calendar_next_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "次の月"
                )
            }
        }

        // Weekday labels
        Row(modifier = Modifier.fillMaxWidth()) {
            weekHeaders.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Grid cells
        val totalCells = leadingBlanks + daysInMonth
        val rows = (totalCells + 6) / 7
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val day = cellIndex - leadingBlanks + 1
                        if (day < 1 || day > daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val dateKey = "%04d-%02d-%02d".format(Locale.US, year, month, day)
                            val entries = dayMap[dateKey].orEmpty()
                            val totalDayMins = entries.sumOf { it.second }
                            val isToday = dateKey == todayKey
                            val isSelected = dateKey == selectedDateKey
                            val mainColor = entries.firstOrNull()?.let { subjectColorMap[it.first] ?: defaultColor }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            mainColor != null -> mainColor.copy(
                                                alpha = (0.14f + (totalDayMins / 120f).coerceAtMost(0.28f))
                                            )
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(
                                            width = 1.5.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(10.dp)
                                        ) else if (isToday) Modifier.border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(10.dp)
                                        ) else Modifier
                                    )
                                    .clickable { selectedDateKey = dateKey },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$day",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isToday || totalDayMins > 0) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (entries.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            entries.take(3).forEach { (subject, _) ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(subjectColorMap[subject] ?: defaultColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected day concise summary
        val selectedEntries = dayMap[selectedDateKey].orEmpty()
        val selectedMins = selectedEntries.sumOf { it.second }
        val prettyDate = selectedDateKey.takeLast(5).replace("-", "/").let { mmdd ->
            val parts = mmdd.split("/")
            if (parts.size == 2) "${parts[0].toIntOrNull() ?: parts[0]}月${parts[1].toIntOrNull() ?: parts[1]}日" else mmdd
        }
        Text(
            text = if (selectedMins > 0) {
                val breakdown = selectedEntries.joinToString("・") { "${it.first}${it.second}分" }
                "${prettyDate}：${selectedMins}分（$breakdown）"
            } else {
                "${prettyDate}：記録なし"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
