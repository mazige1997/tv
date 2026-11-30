package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.util.PlatformInput

private val MobileColorScheme = darkColorScheme(
    primary = TvColors.Accent,
    onPrimary = Color(0xFF003C36),
    primaryContainer = Color(0xFF00594F),
    onPrimaryContainer = Color(0xFF8CFCEA),
    secondary = TvColors.GroupTitle,
    onSecondary = Color(0xFF00363B),
    secondaryContainer = Color(0xFF004F57),
    onSecondaryContainer = Color(0xFFA6F3FF),
    tertiary = Color(0xFFB8C7FF),
    background = TvColors.ScreenBg,
    onBackground = TvColors.RowText,
    surface = TvColors.PanelIdle,
    onSurface = TvColors.RowText,
    surfaceVariant = TvColors.PanelElevated,
    onSurfaceVariant = TvColors.HintText,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val MobileShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val MobileTypography = Typography().let { default ->
    default.copy(
        headlineSmall = default.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = default.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = default.titleMedium.copy(fontWeight = FontWeight.Medium),
        labelLarge = default.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}

@Composable
fun MobileTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MobileColorScheme,
        typography = MobileTypography,
        shapes = MobileShapes,
        content = content
    )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    if (PlatformInput.isTv) TvTheme(content) else MobileTheme(content)
}
