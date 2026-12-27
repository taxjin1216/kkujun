package com.kkujun.app.util

/**
 * 연속 기록 계산.
 *
 * 매일 습관
 * - 완료한 날(done)만 연속일수에 더해져요.
 * - 건너뛴 날(skipped)은 연속을 끊지도, 더해지지도 않아요.
 * - 오늘 아직 체크하지 않았어도 어제까지 이어져 있으면 연속이 유지돼요.
 *
 * 주 N회 습관: 월요일~일요일을 한 주로 보고, 목표 횟수를 채운 주가 연속으로 몇 번인지 세요.
 * N일마다 습관: 체크 사이의 간격이 N일 이내로 이어진 횟수를 세요.
 */
object Streaks {
    const val DAILY = 0
    const val WEEKLY = 1
    const val INTERVAL = 2

    // ---------- 매일 ----------

    fun current(done: Set<Long>, skipped: Set<Long>, today: Long): Int {
        var day = today
        if (day !in done && day !in skipped) day -= 1
        var count = 0
        while (true) {
            if (day in done) {
                count++
            } else if (day !in skipped) {
                break
            }
            day--
        }
        return count
    }

    fun best(done: Set<Long>, skipped: Set<Long>): Int {
        if (done.isEmpty()) return 0
        val days = (done + skipped).sorted()
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in days) {
            if (prev != Long.MIN_VALUE && d != prev + 1) run = 0
            if (d in done) run++
            if (run > best) best = run
            prev = d
        }
        return best
    }

    // ---------- 주 N회 ----------

    /** 그 날이 속한 주의 월요일 (epochDay 0 = 1970-01-01 = 목요일) */
    fun weekStart(day: Long): Long = day - Math.floorMod(day + 3, 7L)

    /** weekStart부터 7일 동안 체크(완료 + 건너뜀)한 날의 수 */
    fun weekCount(done: Set<Long>, skipped: Set<Long>, weekStart: Long): Int {
        var n = 0
        for (d in weekStart until weekStart + 7) {
            if (d in done || d in skipped) n++
        }
        return n
    }

    fun currentWeekly(done: Set<Long>, skipped: Set<Long>, today: Long, target: Int): Int {
        val goal = target.coerceAtLeast(1)
        var count = 0
        var start = weekStart(today)
        // 이번 주는 목표를 채웠으면 포함하고, 아직이면 연속이 끊기지 않은 채로 지나가요.
        if (weekCount(done, skipped, start) >= goal) count++
        start -= 7
        while (weekCount(done, skipped, start) >= goal) {
            count++
            start -= 7
        }
        return count
    }

    fun bestWeekly(done: Set<Long>, skipped: Set<Long>, target: Int): Int {
        if (done.isEmpty()) return 0
        val goal = target.coerceAtLeast(1)
        val all = done + skipped
        val firstWeek = weekStart(all.min())
        val lastWeek = weekStart(all.max())
        var best = 0
        var run = 0
        var week = firstWeek
        while (week <= lastWeek) {
            if (weekCount(done, skipped, week) >= goal) {
                run++
                if (run > best) best = run
            } else {
                run = 0
            }
            week += 7
        }
        return best
    }

    // ---------- N일마다 ----------

    fun currentInterval(done: Set<Long>, today: Long, n: Int): Int {
        val days = done.filter { it <= today }.sortedDescending()
        if (days.isEmpty()) return 0
        if (today - days[0] > n) return 0
        var count = 1
        for (i in 1 until days.size) {
            if (days[i - 1] - days[i] <= n) count++ else break
        }
        return count
    }

    fun bestInterval(done: Set<Long>, n: Int): Int {
        if (done.isEmpty()) return 0
        val days = done.sorted()
        var best = 1
        var run = 1
        for (i in 1 until days.size) {
            if (days[i] - days[i - 1] <= n) run++ else run = 1
            if (run > best) best = run
        }
        return best
    }
}
