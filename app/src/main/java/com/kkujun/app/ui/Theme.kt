package com.kkujun.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Paper = Color(0xFFF3EEE3)
private val Card = Color(0xFFFFFCF5)
private val InkLight = Color(0xFF23232F)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2FAE6E),
    onPrimary = InkLight,
    primaryContainer = Color(0xFFCDEEDA),
    onPrimaryContainer = Color(0xFF0B2E1D),
    secondaryContainer = Color(0xFFCDEEDA),
    onSecondaryContainer = Color(0xFF0B2E1D),
    background = Paper,
    onBackground = InkLight,
    surface = Card,
    onSurface = InkLight,
    surfaceVariant = Color(0xFFE6DFD0),
    onSurfaceVariant = Color(0xFF5B5B6B),
    outline = InkLight,
    outlineVariant = Color(0xFFC9C2B2),
    error = Color(0xFFC62828),
    surfaceContainerLowest = Card,
    surfaceContainerLow = Card,
    surfaceContainer = Card,
    surfaceContainerHigh = Card,
    surfaceContainerHighest = Color(0xFFE6DFD0)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5BE39B),
    onPrimary = Color(0xFF06281A),
    primaryContainer = Color(0xFF1E5A3E),
    onPrimaryContainer = Color(0xFFCFF5E0),
    secondaryContainer = Color(0xFF1E5A3E),
    onSecondaryContainer = Color(0xFFCFF5E0),
    background = Color(0xFF15151E),
    onBackground = Color(0xFFEDEAF5),
    surface = Color(0xFF1F1F2B),
    onSurface = Color(0xFFEDEAF5),
    surfaceVariant = Color(0xFF34344A),
    onSurfaceVariant = Color(0xFFB8B5CC),
    outline = Color(0xFFB8B5CC),
    outlineVariant = Color(0xFF45455C),
    error = Color(0xFFFF8A80),
    surfaceContainerLowest = Color(0xFF1F1F2B),
    surfaceContainerLow = Color(0xFF1F1F2B),
    surfaceContainer = Color(0xFF1F1F2B),
    surfaceContainerHigh = Color(0xFF1F1F2B),
    surfaceContainerHighest = Color(0xFF34344A)
)

/** 습관마다 고를 수 있는 색 (선명한 도트 느낌의 팔레트) */
val HabitColors = listOf(
    Color(0xFFFF6B6B),
    Color(0xFFFF9F43),
    Color(0xFFFFD43B),
    Color(0xFF51CF66),
    Color(0xFF20C997),
    Color(0xFF4DABF7),
    Color(0xFF9775FA),
    Color(0xFFF783AC)
)

fun habitColor(index: Int): Color = HabitColors[index.coerceIn(0, HabitColors.lastIndex)]

/** 카드 테두리·글자에 쓰는 진한 잉크색 */
@Composable
fun inkColor(): Color = if (isSystemInDarkTheme()) Color(0xFFB8B5CC) else InkLight

/** 카드 뒤쪽에 깔리는 딱딱한 그림자 색 */
@Composable
fun shadowColor(): Color = if (isSystemInDarkTheme()) Color(0xFF000000) else InkLight

/** 습관 색 위에 올라가는 글자색 */
val OnHabitColor = Color(0xFF23232F)

private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

private fun pixelTypography(): Typography {
    val base = Typography()
    val mono = FontFamily.Monospace
    return base.copy(
        displaySmall = base.displaySmall.copy(fontFamily = mono, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = mono, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = mono, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontFamily = mono, fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.copy(fontFamily = mono, fontWeight = FontWeight.Bold),
        labelLarge = base.labelLarge.copy(fontFamily = mono, fontWeight = FontWeight.Bold),
        labelMedium = base.labelMedium.copy(fontFamily = mono)
    )
}

@Composable
fun KkujunTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = PixelShapes,
        typography = pixelTypography(),
        content = content
    )
}
