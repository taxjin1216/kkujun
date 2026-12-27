package com.kkujun.app.util

import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.ui.formatAmount

/** 습관의 목표 유형(매일 / 주 N회 / N일마다)에 맞춰 연속 기록과 안내 문구를 계산해요. */
object HabitMath {

    /** 체크인 목록을 (완료한 날, 건너뛴 날)로 나눠요. */
    fun split(checks: List<CheckIn>): Pair<Set<Long>, Set<Long>> {
        val done = checks.filter { !it.skipped }.map { it.epochDay }.toSet()
        val skipped = checks.filter { it.skipped }.map { it.epochDay }.toSet()
        return Pair(done, skipped)
    }

    /** 수치 목표가 있는 습관은 목표에 못 미친 기록을 '안 한 날'로 쳐요. */
    fun meetsTarget(habit: Habit, check: CheckIn): Boolean {
        if (habit.unit.isEmpty() || habit.targetValue == 0.0) return true
        val amount = check.amount ?: return false
        return if (habit.targetAtMost == 1) amount <= habit.targetValue else amount >= habit.targetValue
    }

    /** 완료로 인정되는 기록만 남겨요 (건너뛴 날은 그대로 둬요). */
    fun counted(habit: Habit, checks: List<CheckIn>): List<CheckIn> {
        if (habit.unit.isEmpty() || habit.targetValue == 0.0) return checks
        return checks.filter { it.skipped || meetsTarget(habit, it) }
    }

    /** 예: "2000ml 이상" (목표가 없으면 빈 문자열) */
    fun targetLabel(habit: Habit): String {
        if (habit.unit.isEmpty() || habit.targetValue == 0.0) return ""
        return "${formatAmount(habit.targetValue)}${habit.unit} ${if (habit.targetAtMost == 1) "이하" else "이상"}"
    }

    fun streak(habit: Habit, allChecks: List<CheckIn>, today: Long): Int {
        val (done, skipped) = split(counted(habit, allChecks))
        return when (habit.goalType) {
            Streaks.WEEKLY -> Streaks.currentWeekly(done, skipped, today, habit.goalValue)
            Streaks.INTERVAL -> Streaks.currentInterval(done, today, habit.goalValue)
            else -> Streaks.current(done, skipped, today)
        }
    }

    fun bestStreak(habit: Habit, allChecks: List<CheckIn>): Int {
        val (done, skipped) = split(counted(habit, allChecks))
        return when (habit.goalType) {
            Streaks.WEEKLY -> Streaks.bestWeekly(done, skipped, habit.goalValue)
            Streaks.INTERVAL -> Streaks.bestInterval(done, habit.goalValue)
            else -> Streaks.best(done, skipped)
        }
    }

    /** 연속 기록의 단위: 매일 = 일, 주 N회 = 주, N일마다 = 회 */
    fun streakUnit(habit: Habit): String = when (habit.goalType) {
        Streaks.WEEKLY -> "주"
        Streaks.INTERVAL -> "회"
        else -> "일"
    }

    fun goalLabel(habit: Habit): String = when (habit.goalType) {
        Streaks.WEEKLY -> "주 ${habit.goalValue}회"
        Streaks.INTERVAL -> "${habit.goalValue}일마다"
        else -> "매일"
    }

    /** 시간대 이름 (0 = 언제든, 1 = 아침, 2 = 점심, 3 = 저녁) */
    fun timeOfDayLabel(value: Int): String = when (value) {
        1 -> "☀️ 아침"
        2 -> "🌤️ 점심"
        3 -> "🌙 저녁"
        else -> "🕒 언제든"
    }

    fun hasPeriod(habit: Habit): Boolean = habit.startEpochDay != 0L || habit.endEpochDay != 0L

    fun isEnded(habit: Habit, today: Long): Boolean =
        habit.endEpochDay != 0L && today > habit.endEpochDay

    fun isUpcoming(habit: Habit, today: Long): Boolean =
        habit.startEpochDay != 0L && today < habit.startEpochDay

    /** 오늘 해야 하는 습관인지 (기간이 끝났거나 아직 시작 전이면 false) */
    fun isActive(habit: Habit, today: Long): Boolean =
        !isEnded(habit, today) && !isUpcoming(habit, today)

    /** 기간 습관의 남은 날 안내. 기간이 없으면 빈 문자열 */
    fun periodSuffix(habit: Habit, today: Long): String {
        if (habit.endEpochDay == 0L || !isActive(habit, today)) return ""
        val remain = habit.endEpochDay - today
        return if (remain == 0L) " · 오늘이 마지막 날" else " · D-$remain"
    }

    fun timeText(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    /** 홈 카드의 작은 글씨 */
    fun subtitle(habit: Habit, allChecks: List<CheckIn>, today: Long): String {
        val checks = counted(habit, allChecks)
        val (done, skipped) = split(checks)
        val streak = streak(habit, checks, today)
        val streakText = if (streak > 0) "🔥 ${streak}${streakUnit(habit)} 연속" else null

        return when (habit.goalType) {
            Streaks.WEEKLY -> {
                val start = Streaks.weekStart(today)
                val thisWeek = (start until start + 7).count { it in done }
                val base = "이번 주 $thisWeek/${habit.goalValue}"
                if (streakText != null) "$base · $streakText" else base
            }
            Streaks.INTERVAL -> {
                val n = habit.goalValue
                val last = done.filter { it <= today }.maxOrNull()
                val base = if (last == null) {
                    "${n}일마다 · 오늘 시작해 봐요"
                } else {
                    val remain = n - (today - last).toInt()
                    when {
                        remain > 0 -> "${n}일마다 · 다음까지 ${remain}일"
                        remain == 0 -> "${n}일마다 · 오늘이 마감이에요"
                        else -> "${n}일마다 · ${-remain}일 지났어요"
                    }
                }
                if (streakText != null) "$base · $streakText" else base
            }
            else -> streakText ?: "오늘 시작해 봐요"
        }
    }

    /** 알림을 울려야 하는지: 이미 했거나 오늘 할 필요가 없으면 울리지 않아요. */
    fun shouldRemind(habit: Habit, allChecks: List<CheckIn>, today: Long): Boolean {
        val (done, skipped) = split(counted(habit, allChecks))
        if (!isActive(habit, today)) return false
        if (today in done || today in skipped) return false
        return when (habit.goalType) {
            Streaks.WEEKLY ->
                Streaks.weekCount(done, skipped, Streaks.weekStart(today)) < habit.goalValue
            Streaks.INTERVAL -> {
                val last = done.filter { it <= today }.maxOrNull()
                last == null || today - last >= habit.goalValue
            }
            else -> true
        }
    }
}
