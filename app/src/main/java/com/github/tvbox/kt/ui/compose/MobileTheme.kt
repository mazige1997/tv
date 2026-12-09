package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.github.tvbox.kt.util.PlatformInput
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 应用主题：直接使用 Miuix [MiuixTheme]。
 *
 * TV 界面按深色设计（TvColors 与各 TV 屏的配色均按深色基准确立），
 * 因此 TV 永远使用深色方案；Mobile 跟随系统深浅色。
 * 主色沿用原 TVBox 的青绿强调色。
 */

// ---------- 品牌色 ----------
private val BrandAccent = Color(0xFF02F8E1)
private val BrandAccentDeep = Color(0xFF00CDBA)

// ---------- 深色方案（TV 基准） ----------
private val AppDarkColors = darkColorScheme(
    primary = BrandAccent,
    onPrimary = Color(0xFF003C36),
    primaryVariant = BrandAccentDeep,
    onPrimaryVariant = Color(0xFF003C36),
    primaryContainer = Color(0xFF00594F),
    onPrimaryContainer = Color(0xFF8CFCEA),
    secondary = Color(0xFF67E8F9),
    onSecondary = Color(0xFF00363B),
    secondaryVariant = Color(0xFF1E2D38),
    onSecondaryVariant = Color(0xFFF5F7FA),
    secondaryContainer = Color(0xFF004F57),
    onSecondaryContainer = Color(0xFFA6F3FF),
    tertiaryContainer = Color(0xFF344578),
    onTertiaryContainer = Color(0xFFDEE2FF),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFF5F7FA),
    onBackgroundVariant = Color(0xFFB8C4CF),
    surface = Color(0xFF18232D),
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFF1E2D38),
    onSurfaceSecondary = Color(0xFFD6DEE6),
    onSurfaceVariantSummary = Color(0xFFB8C4CF),
    onSurfaceVariantActions = Color(0xFF9FE8FF),
    outline = Color(0xFF34434F),
    dividerLine = Color(0xFF263946),
    surfaceContainer = Color(0xFF1E2D38),
    onSurfaceContainer = Color(0xFFF5F7FA),
    onSurfaceContainerVariant = Color(0xFF9FE8FF),
    surfaceContainerHigh = Color(0xFF263946),
    onSurfaceContainerHigh = Color(0xFFF5F7FA),
    surfaceContainerHighest = Color(0xFF304552),
    onSurfaceContainerHighest = Color(0xFFF5F7FA),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

// ---------- 浅色方案（Mobile 浅色模式） ----------
private val AppLightColors = lightColorScheme(
    primary = Color(0xFF00897B),
    onPrimary = Color.White,
    primaryVariant = Color(0xFF00A896),
    onPrimaryVariant = Color(0xFF003C36),
    primaryContainer = Color(0xFFB2DFDB),
    onPrimaryContainer = Color(0xFF00332D),
    secondary = Color(0xFF00897B),
    onSecondary = Color.White,
    secondaryVariant = Color(0xFFE0F2F1),
    onSecondaryVariant = Color(0xFF1A2E2B),
    secondaryContainer = Color(0xFFE0F2F1),
    onSecondaryContainer = Color(0xFF00695F),
    tertiaryContainer = Color(0xFFDCE4FF),
    onTertiaryContainer = Color(0xFF1B3B8F),
    background = Color(0xFFF4F6F8),
    onBackground = Color(0xFF171C21),
    onBackgroundVariant = Color(0xFF5F6B77),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171C21),
    surfaceVariant = Color(0xFFEDF1F4),
    onSurfaceSecondary = Color(0xFF3C4650),
    onSurfaceVariantSummary = Color(0xFF5F6B77),
    onSurfaceVariantActions = Color(0xFF00796B),
    outline = Color(0xFFC4CDD5),
    dividerLine = Color(0xFFDCE3E9),
    surfaceContainer = Color(0xFFF0F4F6),
    onSurfaceContainer = Color(0xFF171C21),
    onSurfaceContainerVariant = Color(0xFF00796B),
    surfaceContainerHigh = Color(0xFFE7EDF0),
    onSurfaceContainerHigh = Color(0xFF171C21),
    surfaceContainerHighest = Color(0xFFDDE5E9),
    onSurfaceContainerHighest = Color(0xFF171C21),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

/** 应用文本样式：在 Miuix 默认字阶上微调（TV 远距离可读性优先）。 */
private val AppTextStyles: TextStyles = defaultTextStyles()

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val useDark = PlatformInput.isTv || isSystemInDarkTheme()
    MiuixTheme(
        colors = if (useDark) AppDarkColors else AppLightColors,
        textStyles = AppTextStyles,
        content = content,
    )
}

@Composable
fun MobileTheme(content: @Composable () -> Unit) = AppTheme(content)

@Composable
fun TvTheme(content: @Composable () -> Unit) = AppTheme(content)
