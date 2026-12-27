@file:OptIn(ExperimentalMaterial3Api::class)

package com.kkujun.app.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.data.HabitForm
import com.kkujun.app.util.HabitMath
import com.kkujun.app.util.Streaks
import kotlinx.coroutines.launch

/** 습관 추가 / 편집 창 */
@Composable
fun HabitDialog(
    habit: Habit?,
    categories: List<String>,
    onSave: (HabitForm) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ink = inkColor()

    var name by remember { mutableStateOf(habit?.name ?: "") }
    var emoji by remember { mutableStateOf(habit?.emoji ?: HabitEmojiChoices.first()) }
    var colorIndex by remember { mutableIntStateOf(habit?.colorIndex ?: 3) }
    var goalType by remember { mutableIntStateOf(habit?.goalType ?: Streaks.DAILY) }
    var goalValue by remember { mutableIntStateOf(habit?.goalValue ?: 3) }
    var negative by remember { mutableStateOf(habit?.negative ?: false) }
    var category by remember { mutableStateOf(habit?.category ?: "") }
    var reminder by remember { mutableIntStateOf(habit?.reminderMinutes ?: -1) }
    var confirmDelete by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun pickTime() {
        val start = if (reminder >= 0) reminder else 21 * 60
        TimePickerDialog(
            context,
            { _, hour, minute -> reminder = hour * 60 + minute },
            start / 60,
            start % 60,
            true
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (habit == null) "새 습관" else "습관 편집") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text("이름") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { if (it.length <= 8) emoji = it },
                    label = { Text("이모지") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(HabitEmojiChoices) { choice ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (choice == emoji) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable { emoji = choice },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(choice, fontSize = 22.sp)
                        }
                    }
                }

                Text("색상", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(HabitColors) { index, color ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(color, RoundedCornerShape(2.dp))
                                .border(
                                    if (index == colorIndex) 3.dp else 1.dp,
                                    if (index == colorIndex) ink else ink.copy(alpha = 0.3f),
                                    RoundedCornerShape(2.dp)
                                )
                                .clickable { colorIndex = index }
                        )
                    }
                }

                Text("목표", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = goalType == Streaks.DAILY,
                        onClick = { goalType = Streaks.DAILY },
                        label = { Text("매일") }
                    )
                    FilterChip(
                        selected = goalType == Streaks.WEEKLY,
                        onClick = {
                            goalType = Streaks.WEEKLY
                            goalValue = goalValue.coerceIn(1, 7)
                        },
                        label = { Text("주 N회") }
                    )
                    FilterChip(
                        selected = goalType == Streaks.INTERVAL,
                        onClick = {
                            goalType = Streaks.INTERVAL
                            goalValue = goalValue.coerceIn(2, 30)
                        },
                        label = { Text("N일마다") }
                    )
                }
                if (goalType != Streaks.DAILY) {
                    val minValue = if (goalType == Streaks.WEEKLY) 1 else 2
                    val maxValue = if (goalType == Streaks.WEEKLY) 7 else 30
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { goalValue = (goalValue - 1).coerceAtLeast(minValue) }) {
                            Text("－", fontSize = 20.sp)
                        }
                        Text(
                            if (goalType == Streaks.WEEKLY) "주 ${goalValue}회" else "${goalValue}일마다",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = { goalValue = (goalValue + 1).coerceAtMost(maxValue) }) {
                            Text("＋", fontSize = 20.sp)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("끊고 싶은 습관", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "안 한 날(참은 날)을 체크해요",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = negative, onCheckedChange = { negative = it })
                }

                OutlinedTextField(
                    value = category,
                    onValueChange = { if (it.length <= 12) category = it },
                    label = { Text("카테고리 (선택)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (categories.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories) { existing ->
                            FilterChip(
                                selected = category == existing,
                                onClick = { category = if (category == existing) "" else existing },
                                label = { Text(existing) }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("알림", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (reminder >= 0) {
                                "매일 ${HabitMath.timeText(reminder)}에 알려줘요 (이미 했으면 울리지 않아요)"
                            } else {
                                "꺼짐"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (reminder >= 0) {
                        TextButton(onClick = { pickTime() }) { Text("시간") }
                    }
                    Switch(
                        checked = reminder >= 0,
                        onCheckedChange = { on ->
                            if (on) {
                                ensureNotificationPermission()
                                pickTime()
                            } else {
                                reminder = -1
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        HabitForm(
                            name = name.trim(),
                            emoji = emoji.trim().ifEmpty { "✅" },
                            colorIndex = colorIndex,
                            goalType = goalType,
                            goalValue = if (goalType == Streaks.DAILY) 1 else goalValue,
                            negative = negative,
                            category = category.trim(),
                            reminderMinutes = reminder
                        )
                    )
                }
            ) { Text("저장") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("삭제", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("취소") }
            }
        }
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("습관을 삭제할까요?") },
            text = { Text("이 습관의 모든 기록(메모·사진 포함)이 함께 지워지고 되돌릴 수 없어요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("취소") }
            }
        )
    }
}

/** 하루치 체크인(완료/건너뛰기 + 메모·기분·사진) 편집 창 */
@Composable
fun CheckInDialog(
    habit: Habit,
    day: Long,
    existing: CheckIn?,
    onSave: (CheckIn) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    savePhoto: suspend (Uri) -> String?,
    discardPhoto: (String) -> Unit
) {
    var skipped by remember { mutableStateOf(existing?.skipped ?: false) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var mood by remember { mutableIntStateOf(existing?.mood ?: 0) }
    var photo by remember { mutableStateOf(existing?.photoPath) }

    val ink = inkColor()
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = savePhoto(uri)
                if (saved != null) {
                    val old = photo
                    if (old != null && old != existing?.photoPath) discardPhoto(old)
                    photo = saved
                }
            }
        }
    }

    val dismiss: () -> Unit = {
        val p = photo
        if (p != null && p != existing?.photoPath) discardPhoto(p)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = {
            Column {
                Text("${habit.emoji} ${habit.name}")
                Text(
                    formatDay(day),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !skipped,
                        onClick = { skipped = false },
                        label = { Text(if (habit.negative) "참았어요" else "완료") }
                    )
                    FilterChip(
                        selected = skipped,
                        onClick = { skipped = true },
                        label = { Text("건너뛰기") }
                    )
                }
                if (skipped) {
                    Text(
                        "건너뛴 날은 연속 기록을 끊지 않고, 달성률에도 포함되지 않아요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text("오늘의 기분", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoodEmojis.forEachIndexed { index, emoji ->
                        val value = index + 1
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (mood == value) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .border(
                                    if (mood == value) 2.dp else 0.dp,
                                    if (mood == value) ink else Color.Transparent,
                                    RoundedCornerShape(2.dp)
                                )
                                .clickable { mood = if (mood == value) 0 else value },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, fontSize = 26.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("메모") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                val currentPhoto = photo
                if (currentPhoto != null) {
                    val image by rememberPhoto(currentPhoto)
                    image?.let {
                        Image(
                            bitmap = it,
                            contentDescription = "첨부 사진",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            launcher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }) { Text("사진 바꾸기") }
                        TextButton(onClick = {
                            val p = photo
                            if (p != null && p != existing?.photoPath) discardPhoto(p)
                            photo = null
                        }) { Text("사진 삭제") }
                    }
                } else {
                    OutlinedButton(onClick = {
                        launcher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }) { Text("📷 사진 추가") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val oldPhoto = existing?.photoPath
                if (oldPhoto != null && oldPhoto != photo) discardPhoto(oldPhoto)
                onSave(
                    CheckIn(
                        id = existing?.id ?: 0L,
                        habitId = habit.id,
                        epochDay = day,
                        skipped = skipped,
                        note = note.trim(),
                        mood = mood,
                        photoPath = photo
                    )
                )
            }) { Text("저장") }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    TextButton(onClick = onDelete) {
                        Text("기록 삭제", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = dismiss) { Text("취소") }
            }
        }
    )
}
