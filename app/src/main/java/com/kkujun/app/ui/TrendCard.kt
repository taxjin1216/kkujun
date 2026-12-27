package com.kkujun.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.util.HabitMath
import com.kkujun.app.util.HabitScore
import com.kkujun.app.util.Streaks
import java.time.LocalDate
import java.time.YearMonth

private data class Bucket(val start: Long, val end: Long)

private val RangeLabels = listOf("3개월", "6개월", "1년", "전체")

private fun buildBuckets(from: Long, to: Long, monthly: Boolean): List<Bucket> {
    val result = ArrayList<Bucket>()
    if (from > to) return result
    if (monthly) {
        var month = YearMonth.from(LocalDate.ofEpochDay(from))
        val last = YearMonth.from(LocalDate.ofEpochDay(to))
        while (month <= last) {
            val s = maxOf(month.atDay(1).toEpochDay(), from)
            val e = minOf(month.atEndOfMonth().toEpochDay(), to)
            result.add(Bucket(s, e))
            month = month.plusMonths(1)
        }
    } else {
        var weekStart = Streaks.weekStart(from)
        while (weekStart <= to) {
            result.add(Bucket(maxOf(weekStart, from), minOf(weekStart + 6, to)))
            weekStart += 7
        }
    }
    return result
}

private fun shortDate(epochDay: Long): String {
    val d = LocalDate.ofEpochDay(epochDay)
    return "${d.year % 100}.${d.monthValue}.${d.dayOfMonth}"
}

/** 긴 기간(3개월~전체) 흐름: 습관 점수, 달성 횟수, (수치 습관은) 평균 수치 */
@Composable
fun TrendCard(
    habit: Habit,
    checkIns: List<CheckIn>,
    today: Long,
    color: Color
) {
    var range by rememberSaveable { mutableIntStateOf(1) }

    val counted = remember(habit, checkIns) { HabitMath.counted(habit, checkIns) }
    val doneDays = remember(counted) { HabitMath.split(counted).first }
    val scorePoints = remember(habit, checkIns, today) { HabitScore.series(habit, checkIns, today) }

    val firstDay = remember(habit, checkIns) {
        val firstCheck = checkIns.minOfOrNull { it.epochDay }
        val base = maxOf(habit.createdEpochDay, habit.startEpochDay)
        if (firstCheck != null && firstCheck < base) firstCheck else base
    }
    val lastDay = if (habit.endEpochDay != 0L) minOf(today, habit.endEpochDay) else today

    val fromDay = when (range) {
        0 -> today - 91 + 1
        1 -> today - 182 + 1
        2 -> today - 365 + 1
        else -> firstDay
    }.coerceAtLeast(firstDay)
    val monthly = when (range) {
        0, 1 -> false
        2 -> true
        else -> lastDay - fromDay > 182
    }
    val buckets = remember(fromDay, lastDay, monthly) { buildBuckets(fromDay, lastDay, monthly) }

    val scoreValues = remember(buckets, scorePoints) {
        buckets.map { b -> HabitScore.scoreAt(scorePoints, b.end) * 100.0 }
    }
    val countValues = remember(buckets, doneDays) {
        buckets.map { b -> (b.start..b.end).count { it in doneDays } }
    }
    val amountValues = remember(buckets, checkIns, habit) {
        if (habit.unit.isEmpty()) {
            emptyList()
        } else {
            val withAmount = checkIns.filter { it.amount != null && !it.skipped }
            buckets.map { b ->
                val inBucket = withAmount.filter { it.epochDay in b.start..b.end }
                if (inBucket.isEmpty()) null else inBucket.map { it.amount ?: 0.0 }.average()
            }
        }
    }

    PixelCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "긴 기간 흐름",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RangeLabels.forEachIndexed { index, label ->
                    FilterChip(
                        selected = range == index,
                        onClick = { range = index },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(Modifier.size(4.dp))

            if (buckets.isEmpty()) {
                Text(
                    "아직 보여줄 기간이 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val startText = shortDate(buckets.first().start)
                val endText = shortDate(buckets.last().end)
                val unitText = if (monthly) "월별" else "주별"

                Spacer(Modifier.size(8.dp))
                Text(
                    "습관 점수 ($unitText)",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    "연속이 끊겨도 0으로 돌아가지 않아요. 꾸준할수록 천천히 올라가요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(6.dp))
                LineChart(
                    values = scoreValues,
                    color = color,
                    startLabel = startText,
                    endLabel = endText,
                    fixedMin = 0.0,
                    fixedMax = 100.0,
                    formatValue = { "${it.toInt()}%" }
                )

                Spacer(Modifier.size(14.dp))
                Text(
                    "달성 횟수 ($unitText)",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.size(6.dp))
                BarChart(
                    values = countValues,
                    color = color,
                    startLabel = startText,
                    endLabel = endText
                )

                if (habit.unit.isNotEmpty()) {
                    Spacer(Modifier.size(14.dp))
                    Text(
                        "평균 수치 ($unitText, ${habit.unit})",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.size(6.dp))
                    if (amountValues.all { it == null }) {
                        Text(
                            "이 기간에 기록한 수치가 없어요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LineChart(
                            values = amountValues,
                            color = color,
                            startLabel = startText,
                            endLabel = endText,
                            target = habit.targetValue.takeIf { it != 0.0 }
                        )
                    }
                }
            }
        }
    }
}
