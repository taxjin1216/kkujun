@file:OptIn(ExperimentalMaterial3Api::class)

package com.kkujun.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.util.HabitMath
import com.kkujun.app.util.Streaks
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 한 달 동안의 습관 하나의 결과.
 * target은 "이 달에 해야 했던 횟수"예요. 매일 습관은 (지난 날 - 건너뛴 날), 주 N회·N일마다 습관은 기간에 맞춘 횟수.
 */
private data class HabitStat(val habit: Habit, val done: Int, val target: Int) {
    val rate: Float get() = if (target > 0) (done.toFloat() / target).coerceAtMost(1f) else 0f
    val counted: Int get() = minOf(done, target)
}

private data class MonthSummary(
    val stats: List<HabitStat>,
    val dailyDone: List<Int>,
    val totalDone: Int,
    val totalTarget: Int,
    val moodAverage: Double?,
    val noteCount: Int,
    val photoCount: Int
)

private fun summarize(
    habits: List<Habit>,
    checkIns: List<CheckIn>,
    month: YearMonth,
    today: Long
): MonthSummary {
    val monthStart = month.atDay(1).toEpochDay()
    val monthEnd = month.atEndOfMonth().toEpochDay()
    val lastDay = minOf(monthEnd, today)
    val inMonth = checkIns.filter { it.epochDay in monthStart..monthEnd }
    val byHabit = inMonth.groupBy { it.habitId }

    val stats = habits.map { habit ->
        val checks = HabitMath.counted(habit, byHabit[habit.id].orEmpty())
        val done = checks.count { !it.skipped && it.epochDay <= lastDay }
        val skipped = checks.count { it.skipped && it.epochDay <= lastDay }
        val from = maxOf(monthStart, habit.createdEpochDay, habit.startEpochDay)
        val habitLast = if (habit.endEpochDay != 0L) minOf(lastDay, habit.endEpochDay) else lastDay
        val days = if (habitLast >= from) (habitLast - from + 1).toInt() else 0
        val base = when (habit.goalType) {
            Streaks.WEEKLY ->
                if (days == 0) 0 else maxOf(1, (habit.goalValue * days / 7.0).roundToInt())
            Streaks.INTERVAL ->
                if (days == 0) 0 else maxOf(1, ceil(days / habit.goalValue.toDouble()).toInt())
            else -> maxOf(days - skipped, 0)
        }
        val target = if (base == 0 && done > 0) done else base
        HabitStat(habit, done, target)
    }

    val countedInMonth = habits.flatMap { habit ->
        HabitMath.counted(habit, byHabit[habit.id].orEmpty())
    }
    val dailyDone = (monthStart..monthEnd).map { day ->
        countedInMonth.count { it.epochDay == day && !it.skipped }
    }

    val moods = inMonth.filter { it.mood in 1..5 }.map { it.mood }

    return MonthSummary(
        stats = stats,
        dailyDone = dailyDone,
        totalDone = stats.sumOf { it.counted },
        totalTarget = stats.sumOf { it.target },
        moodAverage = if (moods.isEmpty()) null else moods.average(),
        noteCount = inMonth.count { it.note.isNotBlank() },
        photoCount = inMonth.count { it.photoPath != null }
    )
}

@Composable
fun StatsScreen(
    habits: List<Habit>,
    checkIns: List<CheckIn>,
    today: Long,
    contentPadding: PaddingValues
) {
    val thisMonth = YearMonth.from(LocalDate.ofEpochDay(today))
    var monthsAgo by rememberSaveable { mutableStateOf(0) }
    val month = thisMonth.minusMonths(monthsAgo.toLong())

    val summary = remember(habits, checkIns, month, today) {
        summarize(habits, checkIns, month, today)
    }

    // 최근 1년 히트맵: 날짜별로 그날 완료한 습관 수
    val doneByDay = remember(checkIns) {
        checkIns.filter { !it.skipped }.groupingBy { it.epochDay }.eachCount()
    }

    val categoryStats = remember(summary) {
        summary.stats
            .filter { it.habit.category.isNotBlank() }
            .groupBy { it.habit.category }
            .map { (name, list) -> Triple(name, list.sumOf { it.counted }, list.sumOf { it.target }) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "월간 리뷰",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        item {
            MonthSwitcher(
                month = month,
                canGoNext = monthsAgo > 0,
                onPrev = { monthsAgo += 1 },
                onNext = { if (monthsAgo > 0) monthsAgo -= 1 }
            )
        }

        if (habits.isEmpty()) {
            item {
                Text(
                    "습관을 추가하면 여기에 통계가 쌓여요.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@LazyColumn
        }

        item {
            val overall = if (summary.totalTarget > 0) {
                (summary.totalDone * 100f / summary.totalTarget).roundToInt()
            } else {
                0
            }
            SectionCard {
                Text(
                    "이번 달 전체 달성률",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "$overall%",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "${summary.totalDone}번 체크 / ${summary.totalTarget}번 중",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val best = summary.stats
                    .filter { it.target > 0 && it.done > 0 }
                    .maxByOrNull { it.rate }
                if (best != null) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "가장 잘한 습관  ${best.habit.emoji} ${best.habit.name} (${(best.rate * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        item {
            SectionCard {
                Text("최근 1년", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                YearHeatmap(
                    today = today,
                    color = MaterialTheme.colorScheme.primary,
                    level = { day ->
                        val count = doneByDay[day] ?: 0
                        if (count == 0) 0f else (count.toFloat() / habits.size).coerceAtMost(1f)
                    }
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    "진할수록 그날 더 많은 습관을 했다는 뜻이에요",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SectionCard {
                Text("하루별 체크 수", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                DailyBars(
                    counts = summary.dailyDone,
                    maxCount = habits.size,
                    month = month,
                    today = today
                )
            }
        }

        item {
            SectionCard {
                Text("습관별 달성률", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                summary.stats.forEach { stat ->
                    RateRow(
                        label = "${stat.habit.emoji} ${stat.habit.name}",
                        detail = if (stat.target > 0) {
                            val unit = if (stat.habit.goalType == Streaks.DAILY) "일" else "회"
                            "${stat.done}/${stat.target}${unit} · ${(stat.rate * 100).roundToInt()}%"
                        } else {
                            "기록 없음"
                        },
                        rate = stat.rate,
                        color = habitColor(stat.habit.colorIndex)
                    )
                    Spacer(Modifier.size(10.dp))
                }
            }
        }

        if (categoryStats.isNotEmpty()) {
            item {
                SectionCard {
                    Text("카테고리별 달성률", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.size(8.dp))
                    categoryStats.forEach { (name, done, target) ->
                        val rate = if (target > 0) (done.toFloat() / target).coerceAtMost(1f) else 0f
                        RateRow(
                            label = name,
                            detail = if (target > 0) "${(rate * 100).roundToInt()}%" else "기록 없음",
                            rate = rate,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.size(10.dp))
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("이 달의 기록", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                val average = summary.moodAverage
                Text(
                    if (average == null) {
                        "기분 기록이 아직 없어요."
                    } else {
                        "평균 기분  ${MoodEmojis[(average.roundToInt() - 1).coerceIn(0, 4)]}  " +
                            "(${"%.1f".format(average)} / 5)"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "메모 ${summary.noteCount}개 · 사진 ${summary.photoCount}장",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    PixelCard(modifier = Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun RateRow(label: String, detail: String, rate: Float, color: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.layout.Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(4.dp))
        LinearProgressIndicator(
            progress = { rate },
            color = color,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DailyBars(counts: List<Int>, maxCount: Int, month: YearMonth, today: Long) {
    val monthStart = month.atDay(1).toEpochDay()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        counts.forEachIndexed { index, count ->
            val isFuture = monthStart + index > today
            val fraction = if (count == 0 || maxCount == 0) 0.04f else count.toFloat() / maxCount
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0.04f, 1f))
                        .background(
                            color = if (count == 0 || isFuture) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            shape = RoundedCornerShape(1.dp)
                        )
                )
            }
        }
    }
    Spacer(Modifier.size(4.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("1일", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${month.lengthOfMonth()}일",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
