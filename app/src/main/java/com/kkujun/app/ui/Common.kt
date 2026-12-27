package com.kkujun.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkujun.app.util.Streaks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 기분 1~5에 해당하는 이모지 */
val MoodEmojis = listOf("😫", "😕", "😐", "🙂", "😄")

val HabitEmojiChoices = listOf(
    "💪", "📚", "🏃", "💧", "🧘", "📝", "🌱", "😴", "🥗", "🎹", "🧹", "☀️"
)

private val dayFormatter = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)

fun formatDay(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(dayFormatter)

private val PixelCorner = RoundedCornerShape(2.dp)

/** 테두리와 채움색이 있는 각진 네모 */
fun Modifier.pixelFrame(fill: Color, ink: Color, width: Dp = 2.dp): Modifier =
    this.background(fill, PixelCorner).border(width, ink, PixelCorner)

/** 오른쪽 아래에 딱딱한 그림자가 붙은 도트 느낌의 카드 */
@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ink = inkColor()
    val shadow = shadowColor()
    val surface = MaterialTheme.colorScheme.surface

    val frame = modifier
        .padding(end = 4.dp, bottom = 4.dp)
        .drawBehind {
            val offset = 4.dp.toPx()
            drawRect(color = shadow, topLeft = Offset(offset, offset), size = size)
        }
        .pixelFrame(surface, ink)

    val finalModifier = if (onClick != null) {
        frame.clip(PixelCorner).clickable(onClick = onClick)
    } else {
        frame
    }
    Column(modifier = finalModifier, content = content)
}

/** 습관 이모지를 담는 네모 아이콘 */
@Composable
fun HabitAvatar(emoji: String, color: Color, size: Dp = 46.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .pixelFrame(color.copy(alpha = 0.45f), inkColor()),
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, fontSize = (size.value * 0.5f).sp)
    }
}

/** 체크 상태: 0 = 아직, 1 = 완료, 2 = 건너뜀 */
@Composable
fun CheckButton(status: Int, color: Color, onClick: () -> Unit) {
    val ink = inkColor()
    Box(
        modifier = Modifier
            .size(44.dp)
            .pixelFrame(if (status == 1) color else MaterialTheme.colorScheme.background, ink)
            .clip(PixelCorner)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (status == 1) {
            Text("✓", color = OnHabitColor, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        } else if (status == 2) {
            Text("–", color = ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        }
    }
}

/**
 * 최근 1년 히트맵 (월요일 시작, 가로 53주 × 세로 7일).
 * level(day): 0 = 기록 없음, 0 초과 1 이하 = 달성 정도, 음수 = 건너뜀
 */
@Composable
fun YearHeatmap(
    today: Long,
    color: Color,
    level: (Long) -> Float,
    modifier: Modifier = Modifier
) {
    val empty = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val weeks = 53
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(7.6f)
    ) {
        val gap = 2.dp.toPx()
        val cell = (size.width - gap * (weeks - 1)) / weeks
        val firstWeek = Streaks.weekStart(today) - 52L * 7L
        for (col in 0 until weeks) {
            for (row in 0 until 7) {
                val day = firstWeek + col * 7L + row
                if (day > today) continue
                val value = level(day)
                val fill = when {
                    value < 0f -> color.copy(alpha = 0.25f)
                    value == 0f -> empty
                    else -> color.copy(alpha = 0.35f + 0.65f * value.coerceAtMost(1f))
                }
                drawRect(
                    color = fill,
                    topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                    size = Size(cell, cell)
                )
            }
        }
    }
}

/** 파일 경로의 사진을 작게 줄여서 불러와요. */
@Composable
fun rememberPhoto(path: String?, maxSide: Int = 800): State<ImageBitmap?> =
    produceState<ImageBitmap?>(initialValue = null, key1 = path) {
        value = if (path == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(path, options)?.asImageBitmap()
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

/** 수치를 보기 좋게: 72.0 -> "72", 72.55 -> "72.55" */
fun formatAmount(value: Double): String {
    val rounded = Math.round(value * 100.0) / 100.0
    return if (rounded == Math.floor(rounded)) rounded.toLong().toString() else rounded.toString()
}
