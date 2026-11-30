package com.github.tvbox.kt.ui.compose

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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

@Composable
fun MobileTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MobileColorScheme, content = content)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    if (PlatformInput.isTv) TvTheme(content) else MobileTheme(content)
}
