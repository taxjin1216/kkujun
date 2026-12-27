@file:OptIn(ExperimentalMaterial3Api::class)

package com.kkujun.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.util.HabitMath
import com.kkujun.app.util.HabitScore
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun DetailScreen(
    habit: Habit,
    checkIns: List<CheckIn>,
    today: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDay: (Long) -> Unit
) {
    val color = habitColor(habit.colorIndex)
    val split = remember(checkIns, habit) { HabitMath.split(HabitMath.counted(habit, checkIns)) }
    val done = split.first
    val skipped = split.second
    val current = remember(checkIns, today, habit) { HabitMath.streak(habit, checkIns, today) }
    val best = remember(checkIns, habit) { HabitMath.bestStreak(habit, checkIns) }
    val unit = HabitMath.streakUnit(habit)
    val scorePoints = remember(checkIns, habit, today) { HabitScore.series(habit, checkIns, today) }

    val thisMonth = YearMonth.from(LocalDate.ofEpochDay(today))
    var month by remember { mutableStateOf(thisMonth) }

    val records = remember(checkIns, month) {
        checkIns
            .filter {
                YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) == month &&
                    (it.note.isNotBlank() || it.mood != 0 || it.photoPath != null ||
                        it.amount != null)
            }
            .sortedByDescending { it.epochDay }
    }

    val goalText = remember(habit) {
        buildString {
            append(HabitMath.goalLabel(habit))
            if (habit.negative) append(" · 끊기")
            if (habit.category.isNotBlank()) append(" · ").append(habit.category)
            if (habit.reminderMinutes >= 0) {
                append(" · ⏰ ").append(HabitMath.timeText(habit.reminderMinutes))
            }
            if (habit.timeOfDay != 0) {
                append(" · ").append(HabitMath.timeOfDayLabel(habit.timeOfDay).substringAfter(' '))
            }
            if (habit.unit.isNotEmpty()) append(" · 수치(${habit.unit})")
            if (HabitMath.hasPeriod(habit)) {
                val s = if (habit.startEpochDay != 0L) LocalDate.ofEpochDay(habit.startEpochDay).toString() else ""
                val e = if (habit.endEpochDay != 0L) LocalDate.ofEpochDay(habit.endEpochDay).toString() else ""
                append(" · ").append(s).append(" ~ ").append(e)
            }
        }
    }

    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onBack) { Text("‹ 뒤로") }
                    TextButton(onClick = onEdit) { Text("편집") }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HabitAvatar(emoji = habit.emoji, color = color, size = 54.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            habit.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            goalText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("현재 연속", "${current}${unit}", Modifier.weight(1f))
                    StatBox("최고 연속", "${best}${unit}", Modifier.weight(1f))
                    StatBox("총 달성", "${done.size}회", Modifier.weight(1f))
                    StatBox("점수", "${(HabitScore.current(scorePoints) * 100).toInt()}%", Modifier.weight(1f))
                }
            }

            if (habit.unit.isNotEmpty()) {
                item {
                    AmountCard(
                        habit = habit,
                        checkIns = checkIns,
                        month = month,
                        color = color
                    )
                }
            }

            item {
                TrendCard(
                    habit = habit,
                    checkIns = checkIns,
                    today = today,
                    color = color
                )
            }

            item {
                PixelCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "최근 1년",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.size(8.dp))
                        YearHeatmap(
                            today = today,
                            color = color,
                            level = { day ->
                                when {
                                    day in done -> 1f
                                    day in skipped -> -1f
                                    else -> 0f
                                }
                            }
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            "한 칸이 하루예요 (월요일 시작, 오른쪽이 최근)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                PixelCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        MonthSwitcher(
                            month = month,
                            canGoNext = month < thisMonth,
                            onPrev = { month = month.minusMonths(1) },
                            onNext = { month = month.plusMonths(1) }
                        )
                        MonthCalendar(
                            month = month,
                            today = today,
                            color = color,
                            done = done,
                            skipped = skipped,
                            onDay = onDay
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            "날짜를 누르면 체크하거나 메모·기분·사진을 남길 수 있어요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    "이 달의 기록",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (records.isEmpty()) {
                item {
                    Text(
                        "아직 남긴 메모나 사진이 없어요.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(records, key = { it.id }) { record ->
                    RecordCard(
                        record = record,
                        unit = habit.unit,
                        onClick = { onDay(record.epochDay) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    PixelCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MonthSwitcher(
    month: YearMonth,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TextButton(onClick = onPrev) { Text("‹", fontSize = 22.sp) }
        Text(
            "${month.year}년 ${month.monthValue}월",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        TextButton(onClick = onNext, enabled = canGoNext) { Text("›", fontSize = 22.sp) }
    }
}

@Composable
private fun MonthCalendar(
    month: YearMonth,
    today: Long,
    color: Color,
    done: Set<Long>,
    skipped: Set<Long>,
    onDay: (Long) -> Unit
) {
    val offset = month.atDay(1).dayOfWeek.value % 7 // 일요일 = 0
    val total = month.lengthOfMonth()
    val weeks = (offset + total + 6) / 7
    val weekdays = listOf("일", "월", "화", "수", "목", "금", "토")

    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdays.forEach { label ->
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        for (week in 0 until weeks) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val dayNumber = week * 7 + col - offset + 1
                    if (dayNumber < 1 || dayNumber > total) {
                        Spacer(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    } else {
                        val epoch = month.atDay(dayNumber).toEpochDay()
                        DayCell(
                            label = dayNumber.toString(),
                            isDone = epoch in done,
                            isSkipped = epoch in skipped,
                            isToday = epoch == today,
                            isFuture = epoch > today,
                            color = color,
                            onClick = { onDay(epoch) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    label: String,
    isDone: Boolean,
    isSkipped: Boolean,
    isToday: Boolean,
    isFuture: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = inkColor()
    val shape = RoundedCornerShape(2.dp)
    val fill = when {
        isDone -> color
        isSkipped -> color.copy(alpha = 0.25f)
        else -> Color.Transparent
    }
    val textColor = when {
        isDone -> OnHabitColor
        isFuture -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(shape)
            .background(fill)
            .then(if (isToday) Modifier.border(2.dp, ink, shape) else Modifier)
            .then(if (isFuture) Modifier else Modifier.clickable(onClick = onClick)),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = textColor, fontSize = 13.sp)
    }
}

@Composable
private fun RecordCard(record: CheckIn, unit: String, onClick: () -> Unit) {
    PixelCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatDay(record.epochDay),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (record.skipped) {
                    Text(
                        "건너뜀",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                }
                if (record.mood in 1..5) {
                    Text(MoodEmojis[record.mood - 1], fontSize = 22.sp)
                }
            }
            val amount = record.amount
            if (amount != null) {
                Text(
                    "${formatAmount(amount)} $unit",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (record.note.isNotBlank()) {
                Text(record.note, style = MaterialTheme.typography.bodyMedium)
            }
            val path = record.photoPath
            if (path != null) {
                val image by rememberPhoto(path, maxSide = 600)
                image?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "첨부 사진",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.6f)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

/** 수치 기록 습관: 선택한 달의 값을 선 그래프와 요약으로 보여줘요. */
@Composable
private fun AmountCard(
    habit: Habit,
    checkIns: List<CheckIn>,
    month: YearMonth,
    color: Color
) {
    val points = remember(checkIns, month) {
        checkIns
            .filter {
                it.amount != null && !it.skipped &&
                    YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) == month
            }
            .sortedBy { it.epochDay }
            .map { Pair(LocalDate.ofEpochDay(it.epochDay).dayOfMonth, it.amount ?: 0.0) }
    }
    PixelCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "${month.monthValue}월 수치 기록 (${habit.unit})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.size(8.dp))
            if (points.isEmpty()) {
                Text(
                    "이 달에는 기록한 수치가 없어요. 달력에서 날짜를 눌러 입력해 보세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val values = points.map { it.second }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmountStat("최근", formatAmount(values.last()), Modifier.weight(1f))
                    AmountStat("평균", formatAmount(values.average()), Modifier.weight(1f))
                    AmountStat("최저", formatAmount(values.min()), Modifier.weight(1f))
                    AmountStat("최고", formatAmount(values.max()), Modifier.weight(1f))
                }
                Spacer(Modifier.size(8.dp))
                AmountChart(
                    points = points,
                    daysInMonth = month.lengthOfMonth(),
                    color = color,
                    target = habit.targetValue.takeIf { it != 0.0 }
                )
            }
        }
    }
}

@Composable
private fun AmountStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AmountChart(
    points: List<Pair<Int, Double>>,
    daysInMonth: Int,
    color: Color,
    target: Double?
) {
    val targetColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    val ink = inkColor()
    val values = points.map { it.second }
    val minV = values.min()
    val maxV = values.max()
    val loBase = if (target != null) minOf(minV, target) else minV
    val hiBase = if (target != null) maxOf(maxV, target) else maxV
    val pad = if (hiBase - loBase < 1e-9) 1.0 else (hiBase - loBase) * 0.15
    val lo = loBase - pad
    val hi = hiBase + pad

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..2) {
                val y = h * i / 2f
                drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            fun xOf(day: Int): Float =
                if (daysInMonth <= 1) w / 2f else w * (day - 1) / (daysInMonth - 1).toFloat()
            fun yOf(v: Double): Float = (h * (1.0 - (v - lo) / (hi - lo))).toFloat()

            if (target != null) {
                val ty = yOf(target)
                drawLine(targetColor, Offset(0f, ty), Offset(w, ty), strokeWidth = 1.5.dp.toPx())
            }

            val path = Path()
            points.forEachIndexed { index, point ->
                val x = xOf(point.first)
                val y = yOf(point.second)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (points.size > 1) {
                drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
            }
            points.forEach { point ->
                val center = Offset(xOf(point.first), yOf(point.second))
                drawCircle(ink, radius = 5.dp.toPx(), center = center)
                drawCircle(color, radius = 3.dp.toPx(), center = center)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "1일",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "${formatAmount(lo)} ~ ${formatAmount(hi)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "${daysInMonth}일",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
