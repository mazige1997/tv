package com.github.tvbox.kt.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.util.PlatformInput
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 统一设计系统：mobile 与 TV 共享同一套"语义角色"，但按设备/屏幕尺寸映射到
 * 不同级别的 Miuix 原生字阶，实现视觉语言统一 + 尺寸自适应。
 *
 * Miuix 字阶分两组：
 *  - 小字阶（手机）：main 17 / body1 16 / body2 14 / headline1 17 / subtitle 14bold
 *  - 大字阶（TV/大屏）：title4 18 / title3 20 / title2 24 / title1 32
 *
 * 过去手机端误用 title1(32sp) 当页面标题，导致"独播库/站点推荐"字号过大。
 * 这里统一收敛：所有屏幕只用语义角色，具体字号由 [isLargeScreen] 决定。
 */
object AppType {
    /** 是否按大屏（TV）尺度排版。预留屏幕宽度参数，便于未来平板/折叠屏自适应。 */
    @Composable
    fun isLargeScreen(width: Dp = 0.dp): Boolean = PlatformInput.isTv || width >= 840.dp

    /** 页面主标题：手机 headline1(17sp 偏小) -> 这里手机用 title3(20sp)，TV 用 title1(32sp)。 */
    @Composable
    fun pageTitle(width: Dp = 0.dp): TextStyle =
        if (isLargeScreen(width)) MiuixTheme.textStyles.title1 else MiuixTheme.textStyles.title3

    /** 区块标题（如"站点推荐"）：手机 title4(18sp)，TV title2(24sp)。 */
    @Composable
    fun sectionTitle(width: Dp = 0.dp): TextStyle =
        if (isLargeScreen(width)) MiuixTheme.textStyles.title2 else MiuixTheme.textStyles.title4

    /** 卡片主标题：手机 body1(16sp)，TV title3(20sp)。 */
    @Composable
    fun cardTitle(width: Dp = 0.dp): TextStyle =
        if (isLargeScreen(width)) MiuixTheme.textStyles.title3 else MiuixTheme.textStyles.body1

    /** 强调小标题（分组头）：手机 subtitle(14sp bold)，TV headline1(17sp)。 */
    @Composable
    fun groupTitle(width: Dp = 0.dp): TextStyle =
        if (isLargeScreen(width)) MiuixTheme.textStyles.headline1 else MiuixTheme.textStyles.subtitle
}

/**
 * 统一间距 token：所有屏幕共用语义，尺寸按大屏/手机分档。
 */
object AppSpace {
    @Composable
    fun screenGutter(width: Dp = 0.dp): Dp = if (AppType.isLargeScreen(width)) 24.dp else 12.dp

    @Composable
    fun cardGap(width: Dp = 0.dp): Dp = if (AppType.isLargeScreen(width)) 16.dp else 12.dp

    @Composable
    fun sectionGap(width: Dp = 0.dp): Dp = if (AppType.isLargeScreen(width)) 28.dp else 18.dp
}

/**
 * Miuix Preference 在手机上的紧凑内边距。
 * Miuix 默认 InsideMargin=16dp（上下各16 + 17sp 字 ≈ 65dp/行），手机上过高。
 * 这里收紧到上下 10dp，让设置页行高约 48dp，符合移动端设置项标准。
 */
object AppPref {
    val compactInsideMargin = androidx.compose.foundation.layout.PaddingValues(
        horizontal = 16.dp,
        vertical = 10.dp,
    )
    val tvInsideMargin = androidx.compose.foundation.layout.PaddingValues(
        horizontal = 20.dp,
        vertical = 14.dp,
    )
}
