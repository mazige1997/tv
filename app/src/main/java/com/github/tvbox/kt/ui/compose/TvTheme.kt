package com.github.tvbox.kt.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设计 token 统一由 Miuix 主题提供。
 *
 * 屏幕与组件直接读取 [MiuixTheme.colorScheme] / [MiuixTheme.textStyles]，
 * 这里保留的 [TvSpec] / [TvColors] 只是语义别名，供历史调用点平滑过渡：
 * 所有颜色都从当前 Miuix 主题动态派生，不再写死旧 TVBox 的青绿/深黑色值。
 */
object TvSpec {
    val Hero = 34.sp
    val Title = 24.sp
    val Heading = 20.sp
    val Section = 18.sp
    val Body = 16.sp
    val Value = 14.sp
    val Caption = 13.sp
    val Micro = 11.sp

    val CornerXs = 4.dp
    val CornerSm = 8.dp
    val CornerMd = 12.dp
    val CornerCard = 12.dp
    val CornerChip = 8.dp
    val CornerLg = 16.dp
    val CornerXl = 28.dp

    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 24.dp
    val SpaceXxl = 32.dp
    val ChipGap = 12.dp

    val TabMinWidth = 96.dp
    val TabMaxWidth = 160.dp
    val PageGutter = 48.dp
    val ContentGutter = 32.dp

    val PreviewWidth = 420.dp
    val PreviewHeight = 270.dp
    val PreviewInset = 20.dp
    val PosterWidth = 144.dp
    val PosterHeight = 216.dp
    val ChipHeight = 48.dp
    val ActionHeight = 48.dp
}

/**
 * 语义色板：全部从 Miuix 主题派生。
 *
 * 每个属性是 [@Composable] getter，读取当前 [MiuixTheme.colorScheme]，
 * 因此深浅色切换、自定义主题都会自动生效，不再沉淀旧配色。
 */
object TvColors {
    val Accent: Color
        @Composable get() = MiuixTheme.colorScheme.primary
    val GroupTitle: Color
        @Composable get() = MiuixTheme.colorScheme.onSurfaceVariantActions
    val ValueText: Color
        @Composable get() = MiuixTheme.colorScheme.onSurfaceContainerVariant
    val RowText: Color
        @Composable get() = MiuixTheme.colorScheme.onSurface
    val FocusStart: Color
        @Composable get() = MiuixTheme.colorScheme.primaryContainer
    val FocusEnd: Color
        @Composable get() = MiuixTheme.colorScheme.surfaceContainer
    val PanelIdle: Color
        @Composable get() = MiuixTheme.colorScheme.surfaceContainer
    val PanelElevated: Color
        @Composable get() = MiuixTheme.colorScheme.surfaceContainerHigh
    val PanelStrong: Color
        @Composable get() = MiuixTheme.colorScheme.surfaceContainerHighest
    val StrokeIdle: Color
        @Composable get() = MiuixTheme.colorScheme.outline
    val ScreenBg: Color
        @Composable get() = MiuixTheme.colorScheme.background
    val BadgeBg: Color
        @Composable get() = MiuixTheme.colorScheme.surfaceContainerHighest
    val DeleteMask: Color
        @Composable get() = MiuixTheme.colorScheme.errorContainer
    val HintText: Color
        @Composable get() = MiuixTheme.colorScheme.onSurfaceVariantSummary

    /** 焦点描边：深色主题提亮主色，浅色主题用主色，保证遥控焦点在两种主题下都清晰。 */
    val FocusRing: Color
        @Composable get() {
            val scheme = MiuixTheme.colorScheme
            return if (scheme.background.luminance() < 0.5f) {
                androidx.compose.ui.graphics.lerp(scheme.primary, Color.White, 0.45f)
            } else {
                scheme.primary
            }
        }

    /** 焦点提亮：主色低透明度叠加，不遮挡海报/文字。 */
    val FocusScrim: Color
        @Composable get() = MiuixTheme.colorScheme.primary.copy(alpha = TvFocusSpec.ScrimAlpha)
}

/** 分隔线：走 Miuix 的 dividerLine。 */
object TvDivider {
    val Line: Color
        @Composable get() = MiuixTheme.colorScheme.dividerLine
}
