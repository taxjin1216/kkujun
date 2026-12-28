@file:OptIn(ExperimentalMaterial3Api::class)

package com.kkujun.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import java.time.LocalDate
import com.kkujun.app.util.HabitMath

private data class HomeRow(val habit: Habit, val status: Int, val subtitle: String)

/** 홈 위에 띄우는 백업 안내. days = 기준일로부터 지난 날수, never = 백업한 적 없음 */
data class BackupNag(val days: Int, val never: Boolean)

@Composable
fun HomeScreen(
    habits: List<Habit>,
    checkIns: List<CheckIn>,
    today: Long,
    contentPadding: PaddingValues,
    backupNag: BackupNag?,
    onOpen: (Habit) -> Unit,
    onToggle: (Habit) -> Unit,
    onBackupOpen: () -> Unit,
    onBackupLater: () -> Unit,
    onReorder: () -> Unit
) {
    val rows = remember(habits, checkIns, today) {
        val byHabit = checkIns.groupBy { it.habitId }
        habits.map { habit ->
            val checks = byHabit[habit.id].orEmpty()
            val todayCheck = checks.firstOrNull { it.epochDay == today }
            val todayCounted = todayCheck != null && !todayCheck.skipped &&
                HabitMath.meetsTarget(habit, todayCheck)
            HomeRow(
                habit = habit,
                status = when {
                    todayCheck == null -> 0
                    todayCheck.skipped -> 2
                    todayCounted -> 1
                    else -> 0
                },
                subtitle = rowSubtitle(habit, checks, todayCheck, today)
            )
        }
    }

    val categories = remember(habits) {
        habits.map { it.category }.filter { it.isNotBlank() }.distinct()
    }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val activeFilter = filter?.takeIf { it in categories }
    val inCategory = rows.filter { activeFilter == null || it.habit.category == activeFilter }
    val visible = inCategory.filter { HabitMath.isActive(it.habit, today) }
    val inactive = inCategory.filter { !HabitMath.isActive(it.habit, today) }
    var showInactive by rememberSaveable { mutableStateOf(false) }
    val useGroups = visible.any { it.habit.timeOfDay != 0 }

    val doneCount = visible.count { it.status == 1 }
    val target = visible.count { it.status != 2 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(
                    formatDay(today),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (visible.isNotEmpty()) {
                    Spacer(Modifier.size(4.dp))
                    Text(
                        if (target == 0) "오늘은 모두 쉬어가는 날이에요" else "$doneCount / $target 완료",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(8.dp))
                    LinearProgressIndicator(
                        progress = { if (target == 0) 1f else doneCount.toFloat() / target },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (backupNag != null) {
            item(key = "backup-nag") {
                BackupNagCard(backupNag, onOpen = onBackupOpen, onLater = onBackupLater)
            }
        }

        if (categories.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = activeFilter == null,
                            onClick = { filter = null },
                            label = { Text("전체") }
                        )
                    }
                    items(categories) { category ->
                        FilterChip(
                            selected = activeFilter == category,
                            onClick = { filter = category },
                            label = { Text(category) }
                        )
                    }
                }
            }
        }

        if (rows.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "아직 습관이 없어요.\n아래의 ＋ 버튼으로 첫 습관을 추가해 보세요.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (useGroups) {
            for (time in listOf(1, 2, 3, 0)) {
                val groupRows = visible.filter { it.habit.timeOfDay == time }
                if (groupRows.isEmpty()) continue
                item(key = "time-$time") {
                    Text(
                        HabitMath.timeOfDayLabel(time),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    )
                }
                items(groupRows, key = { it.habit.id }) { row ->
                    HabitCard(
                        row = row,
                        onOpen = { onOpen(row.habit) },
                        onToggle = { onToggle(row.habit) }
                    )
                }
            }
        } else {
            items(visible, key = { it.habit.id }) { row ->
                HabitCard(
                    row = row,
                    onOpen = { onOpen(row.habit) },
                    onToggle = { onToggle(row.habit) }
                )
            }
        }

        if (inactive.isNotEmpty()) {
            item(key = "inactive-toggle") {
                TextButton(onClick = { showInactive = !showInactive }) {
                    Text("종료·예정 습관 ${inactive.size}개 ${if (showInactive) "▲" else "▼"}")
                }
            }
            if (showInactive) {
                items(inactive, key = { it.habit.id }) { row ->
                    HabitCard(
                        row = row,
                        onOpen = { onOpen(row.habit) },
                        onToggle = { onToggle(row.habit) }
                    )
                }
            }
        }

        if (habits.size >= 2) {
            item(key = "reorder") {
                TextButton(onClick = onReorder) { Text("↕ 순서 바꾸기") }
            }
        }
    }
}

@Composable
private fun BackupNagCard(nag: BackupNag, onOpen: () -> Unit, onLater: () -> Unit) {
    PixelCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                if (nag.never) "💾 아직 백업한 적이 없어요" else "💾 백업한 지 ${nag.days}일이 지났어요",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (nag.never) {
                    "앱을 쓴 지 ${nag.days}일이 됐어요. 기록을 잃지 않게 백업 파일을 저장해 두세요."
                } else {
                    "그동안 쌓인 기록을 안전하게 보관해 두세요."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onLater) { Text("나중에") }
                Button(onClick = onOpen) { Text("지금 백업하기") }
            }
        }
    }
}

private fun shortDay(epochDay: Long): String {
    val d = LocalDate.ofEpochDay(epochDay)
    return "${d.monthValue}/${d.dayOfMonth}"
}

private fun rowSubtitle(
    habit: Habit,
    checks: List<CheckIn>,
    todayCheck: CheckIn?,
    today: Long
): String {
    if (HabitMath.isUpcoming(habit, today)) {
        return "예정 · ${shortDay(habit.startEpochDay)} 시작"
    }
    if (HabitMath.isEnded(habit, today)) {
        val total = checks.count { !it.skipped && it.epochDay in habit.startEpochDay..habit.endEpochDay }
        return "기간 종료 (${shortDay(habit.startEpochDay)} ~ ${shortDay(habit.endEpochDay)}) · ${total}회 달성"
    }
    val amount = todayCheck?.amount
    val target = HabitMath.targetLabel(habit)
    val prefix = if (amount != null && todayCheck?.skipped != true) {
        "오늘 ${formatAmount(amount)}${habit.unit}" +
            (if (target.isNotEmpty()) " (목표 $target)" else "") + " · "
    } else if (target.isNotEmpty()) {
        "목표 $target · "
    } else {
        ""
    }
    return prefix + HabitMath.subtitle(habit, checks, today) + HabitMath.periodSuffix(habit, today)
}

@Composable
private fun HabitCard(row: HomeRow, onOpen: () -> Unit, onToggle: () -> Unit) {
    val color = habitColor(row.habit.colorIndex)
    PixelCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HabitAvatar(emoji = row.habit.emoji, color = color)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    row.habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    row.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            CheckButton(status = row.status, color = color, onClick = onToggle)
        }
    }
}
