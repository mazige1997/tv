package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.github.tvbox.kt.util.PlatformInput
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 应用主题：直接使用 Miuix 原生配色与字阶。
 *
 * - 主色为 Miuix 标准蓝（深色 primary 0xFF277AF7 / 浅色 primary 0xFF3482FF），
 *   不再沿用旧 TVBox 的青绿强调色。
 * - TV 界面按深色设计（大屏远距离观看），因此 TV 永远深色；Mobile 跟随系统深浅色。
 * - 字阶用 Miuix 默认 [defaultTextStyles]，与 Miuix 组件的默认排版一致。
 */

private val AppDarkColors = darkColorScheme()
private val AppLightColors = lightColorScheme()
private val AppTextStyles = defaultTextStyles()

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
