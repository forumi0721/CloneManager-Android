package kr.stonecold.clonemanager.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object AppSpacing {
    val ScreenHorizontal = 16.dp
    val ScreenVertical = 16.dp
    val CardSpacing = 12.dp
    val SectionSpacing = 20.dp
    val CardPadding = 16.dp
    val ElementSpacing = 12.dp
}

object AppShapes {
    val Card = RoundedCornerShape(16.dp)
    val Control = RoundedCornerShape(12.dp)
    val Badge = RoundedCornerShape(8.dp)
}

@Immutable
data class AppStatusColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

val LightStatusColors = AppStatusColors(
    successContainer = Color(0xFFD8F3DC),
    onSuccessContainer = Color(0xFF1B4332),
    warningContainer = Color(0xFFFFF3CD),
    onWarningContainer = Color(0xFF664D03),
)

val DarkStatusColors = AppStatusColors(
    successContainer = Color(0xFF1B4332),
    onSuccessContainer = Color(0xFFB7E4C7),
    warningContainer = Color(0xFF4A3700),
    onWarningContainer = Color(0xFFFFE69C),
)

val LocalAppStatusColors = staticCompositionLocalOf { LightStatusColors }
