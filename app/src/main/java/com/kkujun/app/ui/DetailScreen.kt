@file:OptIn(ExperimentalMaterial3Api::class)

package com.kkujun.app.ui

import androidx.compose.foundation.Image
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
    val split = remember(checkIns) { HabitMath.split(checkIns) }
    val done = split.first
    val skipped = split.second
    val current = remember(checkIns, today, habit) { HabitMath.streak(habit, checkIns, today) }
    val best = remember(checkIns, habit) { HabitMath.bestStreak(habit, checkIns) }
    val unit = HabitMath.streakUnit(habit)

    val thisMonth = YearMonth.from(LocalDate.ofEpochDay(today))
    var month by remember { mutableStateOf(thisMonth) }

    val records = remember(checkIns, month) {
        checkIns
            .filter {
                YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) == month &&
                    (it.note.isNotBlank() || it.mood != 0 || it.photoPath != null)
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
                }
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
                    RecordCard(record = record, onClick = { onDay(record.epochDay) })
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
private fun RecordCard(record: CheckIn, onClick: () -> Unit) {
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
