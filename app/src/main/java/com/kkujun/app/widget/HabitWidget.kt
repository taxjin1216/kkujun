package com.kkujun.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.LocalContext
import androidx.glance.unit.ColorProvider
import android.content.Intent
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.kkujun.app.data.AppDatabase
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.data.HabitRepository
import com.kkujun.app.ui.HabitColors
import com.kkujun.app.ui.MainActivity
import com.kkujun.app.util.HabitMath
import java.time.LocalDate

private data class WidgetItem(
    val id: Long,
    val emoji: String,
    val name: String,
    /** 0 = 아직, 1 = 완료, 2 = 건너뜀 */
    val status: Int,
    val streak: Int,
    val unit: String,
    val colorIndex: Int,
    /** 수치 기록 습관은 값을 입력해야 해서 앱을 열어요 */
    val needsApp: Boolean
)

private const val MaxRows = 8

private val HabitIdKey = ActionParameters.Key<Long>("habitId")

private fun buildRows(habits: List<Habit>, checkIns: List<CheckIn>, today: Long): List<WidgetItem> {
    val byHabit = checkIns.groupBy { it.habitId }
    return habits.filter { HabitMath.isActive(it, today) }.map { habit ->
        val checks = byHabit[habit.id].orEmpty()
        val (done, skipped) = HabitMath.split(HabitMath.counted(habit, checks))
        WidgetItem(
            id = habit.id,
            emoji = habit.emoji,
            name = habit.name,
            status = when {
                today in done -> 1
                today in skipped -> 2
                else -> 0
            },
            streak = HabitMath.streak(habit, checks, today),
            unit = HabitMath.streakUnit(habit),
            colorIndex = habit.colorIndex,
            needsApp = habit.unit.isNotEmpty()
        )
    }
}

class HabitWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = AppDatabase.get(context).dao()
        // 처음 그릴 때 빈 화면이 깜빡이지 않도록 지금 값을 먼저 읽어 둬요.
        val firstHabits = dao.getHabits()
        val firstChecks = dao.getAllCheckIns()
        val habitsFlow = dao.observeHabits()
        val checksFlow = dao.observeCheckIns()

        provideContent {
            // 앱이나 위젯에서 기록이 바뀌면 이 값이 바로 바뀌어서 위젯도 다시 그려져요.
            val habits by habitsFlow.collectAsState(initial = firstHabits)
            val checks by checksFlow.collectAsState(initial = firstChecks)
            WidgetContent(buildRows(habits, checks, LocalDate.now().toEpochDay()))
        }
    }
}

class HabitWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HabitWidget()
}

/** 위젯의 네모를 눌렀을 때 실행돼요. */
class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val habitId = parameters[HabitIdKey] ?: return
        val repo = HabitRepository(AppDatabase.get(context))
        repo.quickToggle(habitId, LocalDate.now().toEpochDay())
        HabitWidget().update(context, glanceId)
        HabitWidget().updateAll(context)
    }
}

@Composable
private fun WidgetContent(rows: List<WidgetItem>) {
    val widgetBg = ColorProvider(day = Color(0xFFF3EEE3), night = Color(0xFF1F1F2B))
    val textColor = ColorProvider(day = Color(0xFF23232F), night = Color(0xFFEDEAF5))
    val subColor = ColorProvider(day = Color(0xFF5B5B6B), night = Color(0xFFB8B5CC))

    val doneCount = rows.count { it.status == 1 }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(widgetBg)
            .cornerRadius(6.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "오늘의 습관",
                style = TextStyle(
                    color = textColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                text = "$doneCount/${rows.size}",
                style = TextStyle(color = subColor, fontSize = 13.sp)
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (rows.isEmpty()) {
            Text(
                text = "앱에서 습관을 추가해 주세요",
                style = TextStyle(color = subColor, fontSize = 13.sp)
            )
        } else {
            // 목록(LazyColumn) 안의 클릭은 일부 기기에서 반응하지 않아서 일반 세로 배치로 그려요.
            Column(modifier = GlanceModifier.defaultWeight()) {
                rows.take(MaxRows).forEach { item ->
                    HabitRow(item, textColor, subColor)
                }
                if (rows.size > MaxRows) {
                    Text(
                        text = "+${rows.size - MaxRows}개 더 있어요 (앱에서 확인)",
                        style = TextStyle(color = subColor, fontSize = 12.sp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitRow(item: WidgetItem, textColor: ColorProvider, subColor: ColorProvider) {
    val accent = HabitColors[item.colorIndex.coerceIn(0, HabitColors.lastIndex)]
    val boxColor = if (item.status == 1) {
        ColorProvider(day = accent, night = accent)
    } else {
        ColorProvider(day = Color(0xFFDDD5C4), night = Color(0xFF3B3B52))
    }
    val symbol = when (item.status) {
        1 -> "✓"
        2 -> "–"
        else -> ""
    }
    val symbolColor = if (item.status == 1) {
        ColorProvider(day = Color(0xFF23232F), night = Color(0xFF23232F))
    } else {
        subColor
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${item.emoji} ${item.name}",
            style = TextStyle(color = textColor, fontSize = 14.sp),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        if (item.streak > 0) {
            Text(
                text = "🔥${item.streak}${item.unit}",
                style = TextStyle(color = subColor, fontSize = 12.sp)
            )
        }
        Spacer(modifier = GlanceModifier.width(8.dp))
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .cornerRadius(3.dp)
                .background(boxColor)
                .clickable(
                    if (item.needsApp) {
                        actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))
                    } else {
                        actionRunCallback<ToggleHabitAction>(
                            actionParametersOf(HabitIdKey to item.id)
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                style = TextStyle(
                    color = symbolColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}
