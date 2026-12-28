package com.kkujun.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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

private const val MaxRows = 6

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

// 앱과 같은 도트 스타일 색 (낮 / 밤)
private val Paper = ColorProvider(day = Color(0xFFF3EEE3), night = Color(0xFF15151E))
private val CardBg = ColorProvider(day = Color(0xFFFFFCF5), night = Color(0xFF1F1F2B))
private val Ink = ColorProvider(day = Color(0xFF23232F), night = Color(0xFFB8B5CC))
private val SubText = ColorProvider(day = Color(0xFF5B5B6B), night = Color(0xFFB8B5CC))
private val Primary = ColorProvider(day = Color(0xFF2FAE6E), night = Color(0xFF5BE39B))
private val OnAccent = ColorProvider(day = Color(0xFF23232F), night = Color(0xFF23232F))

@Composable
private fun WidgetContent(rows: List<WidgetItem>) {
    val doneCount = rows.count { it.status == 1 }

    // 바깥 테두리 (잉크색 3dp)
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Ink)
            .cornerRadius(8.dp)
            .padding(3.dp)
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Paper)
                .cornerRadius(6.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "오늘의 습관",
                    style = TextStyle(color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight()
                )
                // 달성 개수 배지
                Box(
                    modifier = GlanceModifier
                        .background(Ink)
                        .cornerRadius(3.dp)
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(if (rows.isNotEmpty() && doneCount == rows.size) Primary else CardBg)
                            .cornerRadius(2.dp)
                            .padding(horizontal = 7.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "$doneCount/${rows.size}",
                            style = TextStyle(
                                color = if (rows.isNotEmpty() && doneCount == rows.size) OnAccent else Ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            if (rows.isEmpty()) {
                Text(
                    text = "앱에서 습관을 추가해 주세요",
                    style = TextStyle(color = SubText, fontSize = 13.sp)
                )
            } else {
                // 목록(LazyColumn) 안의 클릭은 일부 기기에서 반응하지 않아서 일반 세로 배치로 그려요.
                Column(modifier = GlanceModifier.defaultWeight()) {
                    rows.take(MaxRows).forEach { item ->
                        HabitRow(item)
                        Spacer(modifier = GlanceModifier.height(5.dp))
                    }
                    if (rows.size > MaxRows) {
                        Text(
                            text = "+${rows.size - MaxRows}개 더 있어요 (앱에서 확인)",
                            style = TextStyle(color = SubText, fontSize = 12.sp)
                        )
                    }
                }
            }
        }
    }
}

private fun subtitleOf(item: WidgetItem): String = when {
    item.needsApp && item.status == 0 -> "눌러서 수치 기록"
    item.status == 2 -> "건너뜀"
    item.streak > 0 -> "🔥 ${item.streak}${item.unit} 연속"
    item.status == 1 -> "완료!"
    else -> "오늘 시작해 봐요"
}

/** 앱의 카드처럼 두꺼운 테두리 + 아래쪽이 더 두꺼운 "눌린 블록" 느낌의 한 줄 */
@Composable
private fun HabitRow(item: WidgetItem) {
    val accent = HabitColors[item.colorIndex.coerceIn(0, HabitColors.lastIndex)]
    val tileDay = lerp(Color(0xFFFFFCF5), accent, 0.45f)
    val tileNight = lerp(Color(0xFF1F1F2B), accent, 0.45f)
    val tile = ColorProvider(day = tileDay, night = tileNight)
    val accentProvider = ColorProvider(day = accent, night = accent)
    val openApp = actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))

    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(Ink)
            .cornerRadius(4.dp)
            .padding(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(CardBg)
                .cornerRadius(2.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 이모지 아이콘
            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .background(Ink)
                    .cornerRadius(3.dp)
                    .padding(2.dp)
                    .clickable(openApp)
            ) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(tile)
                        .cornerRadius(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = item.emoji, style = TextStyle(fontSize = 14.sp))
                }
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(openApp)
            ) {
                Text(
                    text = item.name,
                    style = TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Text(
                    text = subtitleOf(item),
                    style = TextStyle(color = SubText, fontSize = 11.sp),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            // 체크 칸
            Box(
                modifier = GlanceModifier
                    .size(34.dp)
                    .background(Ink)
                    .cornerRadius(3.dp)
                    .padding(2.dp)
                    .clickable(
                        if (item.needsApp) {
                            openApp
                        } else {
                            actionRunCallback<ToggleHabitAction>(
                                actionParametersOf(HabitIdKey to item.id)
                            )
                        }
                    )
            ) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(if (item.status == 1) accentProvider else Paper)
                        .cornerRadius(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (item.status) {
                            1 -> "✓"
                            2 -> "–"
                            else -> ""
                        },
                        style = TextStyle(
                            color = if (item.status == 1) OnAccent else SubText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}
