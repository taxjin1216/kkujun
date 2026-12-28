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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import java.time.LocalDate
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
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
    onArchive: (() -> Unit)? = null,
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
    var timeOfDay by remember { mutableIntStateOf(habit?.timeOfDay ?: 0) }
    var trackNumber by remember { mutableStateOf(habit?.unit?.isNotEmpty() ?: false) }
    var unit by remember { mutableStateOf(habit?.unit ?: "") }
    var targetText by remember {
        mutableStateOf(
            habit?.targetValue?.takeIf { it != 0.0 }?.let { formatAmount(it) } ?: ""
        )
    }
    var targetAtMost by remember { mutableIntStateOf(habit?.targetAtMost ?: 0) }
    val todayDay = remember { LocalDate.now().toEpochDay() }
    var usePeriod by remember { mutableStateOf(habit?.let { HabitMath.hasPeriod(it) } ?: false) }
    var startDay by remember {
        mutableStateOf(habit?.startEpochDay?.takeIf { it != 0L } ?: todayDay)
    }
    var endDay by remember {
        mutableStateOf(habit?.endEpochDay?.takeIf { it != 0L } ?: (todayDay + 29))
    }
    var pickingDate by remember { mutableIntStateOf(0) } // 0 = 없음, 1 = 시작일, 2 = 종료일
    var confirmDelete by remember { mutableStateOf(false) }
    var advancedOpen by remember { mutableStateOf(false) }

    // 접어 둔 "고급 설정" 안에서 켜져 있는 항목들 (접힌 상태에서도 알려줘요)
    val advancedOn = buildList {
        if (negative) add("끊기")
        if (timeOfDay != 0) add("시간대")
        if (trackNumber) add("수치 기록")
        if (usePeriod) add("기간")
        if (category.isNotBlank()) add("카테고리")
    }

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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { advancedOpen = !advancedOpen }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (advancedOn.isEmpty()) "고급 설정" else "고급 설정 · ${advancedOn.size}개 적용 중",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            if (advancedOn.isEmpty()) {
                                "끊기 · 시간대 · 수치 기록 · 기간 · 카테고리"
                            } else {
                                advancedOn.joinToString(" · ")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(if (advancedOpen) "▲" else "▼")
                }
                if (advancedOpen) {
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

                    Text("시간대", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 0).forEach { value ->
                            FilterChip(
                                selected = timeOfDay == value,
                                onClick = { timeOfDay = value },
                                label = {
                                    Text(
                                        when (value) {
                                            1 -> "아침"
                                            2 -> "점심"
                                            3 -> "저녁"
                                            else -> "언제든"
                                        }
                                    )
                                }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("수치 기록", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "몸무게, 걸음수, 물 양처럼 숫자를 적고 그래프로 봐요",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = trackNumber, onCheckedChange = { trackNumber = it })
                    }
                    if (trackNumber) {
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { if (it.length <= 6) unit = it },
                            label = { Text("단위 (예: kg, 걸음, ml)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = targetText,
                            onValueChange = { text ->
                                if (text.length <= 10 && text.all { it.isDigit() || it == '.' || it == ',' }) {
                                    targetText = text
                                }
                            },
                            label = { Text("목표값 (선택)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (targetText.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = targetAtMost == 0,
                                    onClick = { targetAtMost = 0 },
                                    label = { Text("이상이면 달성") }
                                )
                                FilterChip(
                                    selected = targetAtMost == 1,
                                    onClick = { targetAtMost = 1 },
                                    label = { Text("이하면 달성") }
                                )
                            }
                            Text(
                                "목표에 못 미친 기록은 값은 남지만 완료로 치지 않아요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("기간 정하기", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "시험 준비, 약 복용처럼 끝나는 날이 있는 습관이에요",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = usePeriod, onCheckedChange = { usePeriod = it })
                    }
                    if (usePeriod) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { pickingDate = 1 },
                                modifier = Modifier.weight(1f)
                            ) { Text("시작 ${LocalDate.ofEpochDay(startDay)}") }
                            OutlinedButton(
                                onClick = { pickingDate = 2 },
                                modifier = Modifier.weight(1f)
                            ) { Text("종료 ${LocalDate.ofEpochDay(endDay)}") }
                        }
                        Text(
                            "기간이 끝나면 홈의 '종료·예정 습관' 칸으로 옮겨져요. 기록은 그대로 남아요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                }

                if (onArchive != null) {
                    OutlinedButton(onClick = onArchive, modifier = Modifier.fillMaxWidth()) {
                        Text("보관하기")
                    }
                    Text(
                        "홈·위젯·알림·통계에서 빠지고 기록은 그대로 남아요. 설정 > 보관함에서 되돌릴 수 있어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            reminderMinutes = reminder,
                            unit = if (trackNumber) unit.trim().ifEmpty { "회" } else "",
                            timeOfDay = timeOfDay,
                            startEpochDay = if (usePeriod) startDay else 0L,
                            endEpochDay = if (usePeriod) endDay else 0L,
                            targetValue = if (trackNumber) {
                                targetText.replace(',', '.').toDoubleOrNull() ?: 0.0
                            } else {
                                0.0
                            },
                            targetAtMost = if (trackNumber) targetAtMost else 0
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

    if (pickingDate != 0) {
        val initial = if (pickingDate == 1) startDay else endDay
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickingDate = 0 },
            confirmButton = {
                TextButton(onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val picked = Math.floorDiv(millis, 86_400_000L)
                        if (pickingDate == 1) {
                            startDay = picked
                            if (endDay < picked) endDay = picked
                        } else {
                            endDay = picked
                            if (startDay > picked) startDay = picked
                        }
                    }
                    pickingDate = 0
                }) { Text("확인") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = 0 }) { Text("취소") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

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
    var amountText by remember { mutableStateOf(existing?.amount?.let { formatAmount(it) } ?: "") }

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

                if (habit.unit.isNotEmpty() && !skipped) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { text ->
                            if (text.length <= 10 && text.all { it.isDigit() || it == '.' || it == ',' }) {
                                amountText = text
                            }
                        },
                        label = { Text("수치 (${habit.unit})") },
                        supportingText = {
                            val target = HabitMath.targetLabel(habit)
                            if (target.isNotEmpty()) Text("목표: $target")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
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
                        photoPath = photo,
                        amount = if (habit.unit.isNotEmpty() && !skipped) {
                            amountText.replace(',', '.').toDoubleOrNull()
                        } else {
                            null
                        }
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
