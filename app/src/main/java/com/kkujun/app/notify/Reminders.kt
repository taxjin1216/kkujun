package com.kkujun.app.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.glance.appwidget.updateAll
import com.kkujun.app.R
import com.kkujun.app.data.AppDatabase
import com.kkujun.app.data.Habit
import com.kkujun.app.data.HabitRepository
import com.kkujun.app.ui.MainActivity
import com.kkujun.app.util.HabitMath
import com.kkujun.app.widget.HabitWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** 습관별 알림을 하루 한 번씩 예약해요. (정확한 시각보다 몇 분 늦을 수 있어요) */
object ReminderScheduler {
    const val CHANNEL_ID = "habit_reminders"
    const val ACTION_REMIND = "com.kkujun.app.REMIND"
    const val ACTION_DONE = "com.kkujun.app.DONE"
    const val EXTRA_HABIT_ID = "habitId"

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "습관 알림",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.description = "설정한 시간에 오늘의 습관을 알려줘요"
            manager.createNotificationChannel(channel)
        }
    }

    private fun alarmIntent(context: Context, habitId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMIND)
            .putExtra(EXTRA_HABIT_ID, habitId)
        return PendingIntent.getBroadcast(context, habitId.toInt(), intent, FLAGS)
    }

    fun doneIntent(context: Context, habitId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_DONE)
            .putExtra(EXTRA_HABIT_ID, habitId)
        return PendingIntent.getBroadcast(context, (1_000_000 + habitId).toInt(), intent, FLAGS)
    }

    fun schedule(context: Context, habit: Habit) {
        if (habit.reminderMinutes < 0) {
            cancel(context, habit.id)
            return
        }
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val now = java.time.LocalDateTime.now()
        var next = LocalDate.now().atTime(habit.reminderMinutes / 60, habit.reminderMinutes % 60)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            alarmIntent(context, habit.id)
        )
    }

    fun cancel(context: Context, habitId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.cancel(alarmIntent(context, habitId))
    }

    suspend fun scheduleAll(context: Context) {
        AppDatabase.get(context).dao().getHabits().forEach { schedule(context, it) }
    }
}

/** 알림 시각이 되면 알림을 띄우고, 알림의 "완료" 버튼을 처리해요. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(ReminderScheduler.EXTRA_HABIT_ID, -1L)
        if (habitId < 0) return
        val action = intent.action
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (action == ReminderScheduler.ACTION_DONE) {
                    handleDone(context, habitId)
                } else {
                    handleRemind(context, habitId)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handleRemind(context: Context, habitId: Long) {
        val dao = AppDatabase.get(context).dao()
        val habit = dao.getHabits().firstOrNull { it.id == habitId } ?: return
        if (habit.reminderMinutes < 0) return

        val today = LocalDate.now().toEpochDay()
        val checks = dao.getAllCheckIns().filter { it.habitId == habitId }
        if (HabitMath.shouldRemind(habit, checks, today)) {
            showNotification(context, habit)
        }
        // 내일 알림 예약
        ReminderScheduler.schedule(context, habit)
    }

    private suspend fun handleDone(context: Context, habitId: Long) {
        val repo = HabitRepository(AppDatabase.get(context))
        repo.markDone(habitId, LocalDate.now().toEpochDay())
        NotificationManagerCompat.from(context).cancel(habitId.toInt())
        HabitWidget().updateAll(context)
    }

    private fun showNotification(context: Context, habit: Habit) {
        ReminderScheduler.ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (habit.negative) "오늘도 잘 참았나요?" else "오늘 체크할 시간이에요"
        val actionLabel = if (habit.negative) "참았어요" else "완료"

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_check)
            .setContentTitle("${habit.emoji} ${habit.name}")
            .setContentText(text)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .addAction(0, actionLabel, ReminderScheduler.doneIntent(context, habit.id))
            .build()

        try {
            manager.notify(habit.id.toInt(), notification)
        } catch (e: SecurityException) {
            // 알림 권한이 없으면 조용히 넘어가요.
        }
    }
}

/** 폰을 다시 켜거나 앱이 업데이트된 뒤 알림 예약을 복구해요. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.scheduleAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
