package com.kkujun.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkujun.app.data.Habit
import com.kkujun.app.util.HabitMath

/**
 * 습관 순서 바꾸기 화면.
 * 홈이 시간대별로 묶여 있으면(하나라도 시간대가 정해져 있으면) 같은 시간대 안에서만 움직여요.
 */
@Composable
fun ReorderScreen(
    habits: List<Habit>,
    onBack: () -> Unit,
    onMove: (habitId: Long, up: Boolean, sameTimeOfDay: Boolean) -> Unit
) {
    val grouped = habits.any { it.timeOfDay != 0 }

    Scaffold { padding ->
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                TextButton(onClick = onBack) { Text("‹ 뒤로") }
                Text(
                    "순서 바꾸기",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Text(
                    if (grouped) {
                        "홈이 시간대별로 묶여 있어서, 같은 시간대 안에서만 움직여요."
                    } else {
                        "▲ ▼ 를 눌러 한 칸씩 옮겨요. 홈과 위젯에 바로 반영돼요."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }

        if (habits.isEmpty()) {
            item {
                Text(
                    "습관이 아직 없어요.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 40.dp)
                )
            }
        }

        val sections: List<Pair<String?, List<Habit>>> = if (grouped) {
            listOf(1, 2, 3, 0).mapNotNull { time ->
                val list = habits.filter { it.timeOfDay == time }
                if (list.isEmpty()) null else HabitMath.timeOfDayLabel(time) to list
            }
        } else {
            listOf(null to habits)
        }

        sections.forEach { (title, list) ->
            if (title != null) {
                item(key = "title-$title") {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                    )
                }
            }
            items(list, key = { it.id }) { habit ->
                val index = list.indexOf(habit)
                PixelCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HabitAvatar(
                            emoji = habit.emoji,
                            color = habitColor(habit.colorIndex),
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            habit.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            enabled = index > 0,
                            onClick = { onMove(habit.id, true, grouped) }
                        ) { Text("▲") }
                        TextButton(
                            enabled = index < list.size - 1,
                            onClick = { onMove(habit.id, false, grouped) }
                        ) { Text("▼") }
                    }
                }
            }
        }
    }
    }
}

/** 보관함: 보관한 습관을 되돌리거나 완전히 지워요. */
@Composable
fun ArchiveScreen(
    archived: List<Habit>,
    onBack: () -> Unit,
    onRestore: (Habit) -> Unit,
    onDelete: (Habit) -> Unit
) {
    var confirmDelete by remember { mutableStateOf<Habit?>(null) }

    Scaffold { padding ->
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                TextButton(onClick = onBack) { Text("‹ 뒤로") }
                Text(
                    "보관함",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Text(
                    "복원하면 홈 맨 아래로 돌아오고, 알림도 다시 켜져요. 기록은 보관 중에도 그대로 남아 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }

        if (archived.isEmpty()) {
            item {
                Text(
                    "보관한 습관이 없어요.\n습관을 눌러 편집 창에서 '보관하기'를 누르면 여기로 와요.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 40.dp, horizontal = 4.dp)
                )
            }
        }

        items(archived, key = { it.id }) { habit ->
            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HabitAvatar(
                            emoji = habit.emoji,
                            color = habitColor(habit.colorIndex),
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            habit.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { confirmDelete = habit }) {
                            Text("완전 삭제", color = MaterialTheme.colorScheme.error)
                        }
                        OutlinedButton(onClick = { onRestore(habit) }) { Text("복원") }
                    }
                }
            }
        }
    }
    }

    confirmDelete?.let { habit ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("완전히 삭제할까요?") },
            text = {
                Text("'${habit.name}'의 모든 기록(메모·사진 포함)이 지워지고 되돌릴 수 없어요.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    onDelete(habit)
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("취소") }
            }
        )
    }
}
