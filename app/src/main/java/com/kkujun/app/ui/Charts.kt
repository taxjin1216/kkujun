package com.kkujun.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
private fun ChartLabels(start: String, middle: String, end: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            start,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            middle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            end,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 구간별 값을 잇는 선 그래프. 값이 null인 구간은 건너뛰고 이어 그려요.
 * fixedMin/fixedMax를 주면 그 범위로 고정하고(점수 0~100 등), 아니면 값에 맞춰요.
 */
@Composable
fun LineChart(
    values: List<Double?>,
    color: Color,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
    fixedMin: Double? = null,
    fixedMax: Double? = null,
    target: Double? = null,
    formatValue: (Double) -> String = { formatAmount(it) }
) {
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    val targetColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
    val ink = inkColor()
    val present = values.filterNotNull()
    var loTmp = fixedMin ?: (present.minOrNull() ?: 0.0)
    var hiTmp = fixedMax ?: (present.maxOrNull() ?: 1.0)
    if (target != null && fixedMin == null) {
        loTmp = minOf(loTmp, target)
        hiTmp = maxOf(hiTmp, target)
    }
    if (fixedMin == null || fixedMax == null) {
        val pad = if (hiTmp - loTmp < 1e-9) 1.0 else (hiTmp - loTmp) * 0.12
        if (fixedMin == null) loTmp -= pad
        if (fixedMax == null) hiTmp += pad
    }
    val lo = loTmp
    val hi = hiTmp
    val range = if (hi - lo < 1e-9) 1.0 else hi - lo
    val showDots = values.size <= 40

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..2) {
                val y = h * i / 2f
                drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            fun xOf(index: Int): Float =
                if (values.size <= 1) w / 2f else w * index / (values.size - 1).toFloat()
            fun yOf(v: Double): Float = (h * (1.0 - (v - lo) / range)).toFloat()

            if (target != null) {
                val ty = yOf(target)
                drawLine(
                    targetColor,
                    Offset(0f, ty),
                    Offset(w, ty),
                    strokeWidth = 1.5.dp.toPx()
                )
            }

            val path = Path()
            var started = false
            var pointCount = 0
            values.forEachIndexed { index, value ->
                if (value != null) {
                    val x = xOf(index)
                    val y = yOf(value)
                    if (!started) {
                        path.moveTo(x, y)
                        started = true
                    } else {
                        path.lineTo(x, y)
                    }
                    pointCount++
                }
            }
            if (pointCount > 1) {
                drawPath(path, color, style = Stroke(width = 2.5.dp.toPx()))
            }
            if (showDots || pointCount == 1) {
                values.forEachIndexed { index, value ->
                    if (value != null) {
                        val center = Offset(xOf(index), yOf(value))
                        drawCircle(ink, radius = 4.5.dp.toPx(), center = center)
                        drawCircle(color, radius = 2.8.dp.toPx(), center = center)
                    }
                }
            }
        }
        ChartLabels(startLabel, "${formatValue(lo)} ~ ${formatValue(hi)}", endLabel)
    }
}

/** 구간별 개수를 막대로 보여줘요. */
@Composable
fun BarChart(
    values: List<Int>,
    color: Color,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier
) {
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    val maxValue = maxOf(values.maxOrNull() ?: 0, 1)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
        ) {
            val w = size.width
            val h = size.height
            drawLine(grid, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())
            if (values.isNotEmpty()) {
                val gap = if (values.size > 30) 1.dp.toPx() else 3.dp.toPx()
                val barWidth = ((w - gap * (values.size - 1)) / values.size).coerceAtLeast(1f)
                values.forEachIndexed { index, value ->
                    val barHeight = h * value / maxValue.toFloat()
                    if (value > 0) {
                        drawRect(
                            color = color,
                            topLeft = Offset(index * (barWidth + gap), h - barHeight),
                            size = Size(barWidth, barHeight)
                        )
                    }
                }
            }
        }
        ChartLabels(startLabel, "최대 $maxValue", endLabel)
    }
}
