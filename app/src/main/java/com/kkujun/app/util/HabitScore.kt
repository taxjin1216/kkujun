package com.kkujun.app.util

import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit

/**
 * 습관 점수 (0.0 ~ 1.0).
 * 연속 일수와 달리 하루 빠뜨려도 0으로 돌아가지 않고, 꾸준히 할수록 천천히 오르고
 * 빠뜨리면 천천히 내려가요. 습관의 목표 유형에 맞춰 '한 번 평가하는 기간'을 나눠요.
 *  - 매일: 하루마다 (했으면 1, 안 했으면 0)
 *  - 주 N회: 월~일 한 주마다 (한 횟수 / N)
 *  - N일마다: N일 구간마다 (한 번이라도 했으면 1)
 * 끝나지 않은 기간(오늘, 이번 주 등)은 이미 달성했을 때만 반영해서, 아직 안 한 걸로 점수가 깎이지 않아요.
 */
object HabitScore {

    data class Point(val day: Long, val score: Double)

    fun series(habit: Habit, allChecks: List<CheckIn>, today: Long): List<Point> {
        val checks = HabitMath.counted(habit, allChecks)
        val (done, skipped) = HabitMath.split(checks)

        var start = maxOf(habit.createdEpochDay, habit.startEpochDay)
        val first = (done + skipped).minOrNull()
        if (first != null && first < start) start = first
        val end = if (habit.endEpochDay != 0L) minOf(today, habit.endEpochDay) else today
        if (start > end) return emptyList()

        val points = ArrayList<Point>()
        var score = 0.0

        fun record(day: Long, outcome: Double, alpha: Double) {
            score += alpha * (outcome - score)
            points.add(Point(day, score))
        }

        when (habit.goalType) {
            Streaks.WEEKLY -> {
                var weekStart = Streaks.weekStart(start)
                while (weekStart <= end) {
                    val from = maxOf(weekStart, start)
                    val to = minOf(weekStart + 6, end)
                    val doneCount = (from..to).count { it in done }
                    val skipCount = (from..to).count { it in skipped }
                    val available = (to - from + 1).toInt() - skipCount
                    val target = minOf(habit.goalValue, maxOf(available, 0))
                    val finished = weekStart + 6 <= end
                    if (target > 0) {
                        val outcome = minOf(1.0, doneCount.toDouble() / target)
                        if (finished || outcome >= 1.0) record(to, outcome, 0.2)
                    }
                    weekStart += 7
                }
            }
            Streaks.INTERVAL -> {
                val n = maxOf(habit.goalValue, 1)
                var windowStart = start
                while (windowStart <= end) {
                    val windowEnd = windowStart + n - 1
                    val to = minOf(windowEnd, end)
                    val hit = (windowStart..to).any { it in done }
                    val skippedAll = (windowStart..to).all { it in skipped }
                    val finished = windowEnd <= end
                    if (!skippedAll) {
                        if (hit) record(to, 1.0, 0.2) else if (finished) record(to, 0.0, 0.2)
                    }
                    windowStart += n
                }
            }
            else -> {
                var day = start
                while (day <= end) {
                    if (day !in skipped) {
                        val isDone = day in done
                        if (isDone) record(day, 1.0, 0.06)
                        else if (day < today) record(day, 0.0, 0.06)
                    }
                    day++
                }
            }
        }
        return points
    }

    fun current(points: List<Point>): Double = points.lastOrNull()?.score ?: 0.0

    /** 해당 날짜까지의 마지막 점수 (그 전에 기록이 없으면 0) */
    fun scoreAt(points: List<Point>, day: Long): Double {
        var result = 0.0
        for (p in points) {
            if (p.day <= day) result = p.score else break
        }
        return result
    }
}
