@file:OptIn(ExperimentalMaterial3Api::class)

package com.kkujun.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import java.time.LocalDate

/** 모든 습관의 메모·사진·수치·기분을 날짜순으로 모아 보고 검색하는 화면 */
private sealed interface JournalItem {
    data class Header(val title: String) : JournalItem
    data class Entry(val habit: Habit, val record: CheckIn) : JournalItem
}

@Composable
fun JournalScreen(
    habits: List<Habit>,
    checkIns: List<CheckIn>,
    contentPadding: PaddingValues,
    onOpen: (Habit, Long) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }

    val journal = remember(habits, checkIns, query) {
        val byId = habits.associateBy { it.id }
        val keyword = query.trim()
        val entries = checkIns
            .filter {
                it.note.isNotBlank() || it.photoPath != null || it.amount != null || it.mood != 0
            }
            .mapNotNull { record -> byId[record.habitId]?.let { habit -> JournalItem.Entry(habit, record) } }
            .filter { entry ->
                keyword.isEmpty() ||
                    entry.record.note.contains(keyword, ignoreCase = true) ||
                    entry.habit.name.contains(keyword, ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<JournalItem.Entry> { it.record.epochDay }
                    .thenByDescending { it.record.id }
            )

        val result = ArrayList<JournalItem>()
        var lastMonth = ""
        for (entry in entries) {
            val date = LocalDate.ofEpochDay(entry.record.epochDay)
            val title = "${date.year}년 ${date.monthValue}월"
            if (title != lastMonth) {
                result.add(JournalItem.Header(title))
                lastMonth = title
            }
            result.add(entry)
        }
        result
    }
    val entryCount = journal.count { it is JournalItem.Entry }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(
                    "기록 모아보기",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "메모, 사진, 수치, 기분을 남긴 날을 한곳에서 봐요",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("메모 내용이나 습관 이름으로 검색") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        TextButton(onClick = { query = "" }) { Text("지우기") }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (journal.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (query.isBlank()) {
                            "아직 남긴 기록이 없어요.\n습관을 체크할 때 메모나 사진을 남기면 여기에 모여요."
                        } else {
                            "'${query.trim()}'에 해당하는 기록이 없어요."
                        },
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                Text(
                    "기록 ${entryCount}개",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(
                journal,
                key = { item ->
                    when (item) {
                        is JournalItem.Header -> "h-${item.title}"
                        is JournalItem.Entry -> "e-${item.record.habitId}-${item.record.epochDay}"
                    }
                }
            ) { item ->
                when (item) {
                    is JournalItem.Header -> Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                    )
                    is JournalItem.Entry -> JournalCard(
                        habit = item.habit,
                        record = item.record,
                        onClick = { onOpen(item.habit, item.record.epochDay) }
                    )
                }
            }
        }
    }
}

@Composable
private fun JournalCard(habit: Habit, record: CheckIn, onClick: () -> Unit) {
    PixelCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${habit.emoji} ${habit.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        formatDay(record.epochDay),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (record.skipped) {
                    Text(
                        "건너뜀",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                }
                if (record.mood in 1..5) {
                    Text(MoodEmojis[record.mood - 1], fontSize = 22.sp)
                }
            }
            val amount = record.amount
            if (amount != null) {
                Text(
                    "${formatAmount(amount)} ${habit.unit}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (record.note.isNotBlank()) {
                Text(record.note, style = MaterialTheme.typography.bodyMedium)
            }
            val path = record.photoPath
            if (path != null) {
                val image by rememberPhoto(path, maxSide = 600)
                image?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "첨부 사진",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.6f)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}
