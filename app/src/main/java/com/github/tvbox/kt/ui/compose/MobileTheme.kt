package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import com.github.tvbox.kt.util.HawkConfig
import com.github.tvbox.kt.util.PlatformInput
import com.orhanobut.hawk.Hawk
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 应用主题：直接使用 Miuix 原生配色与字阶。
 *
 * - 主色为 Miuix 标准蓝（深色 primary 0xFF277AF7 / 浅色 primary 0xFF3482FF），
 *   不再沿用旧 TVBox 的青绿强调色。
 * - 主题模式由设置页统一控制：自动沿用旧规则（TV 深色 / Mobile 跟随系统），
 *   手动浅色或深色时 TV 与 Mobile 都按用户选择生效。
 * - 字阶用 Miuix 默认 [defaultTextStyles]，与 Miuix 组件的默认排版一致。
 */

/** 主题模式：0 自动、1 浅色、2 深色。全局 Compose 状态保证切换后所有页面立即重组。 */
object ThemeMode {
    const val AUTO = 0
    const val LIGHT = 1
    const val DARK = 2

    private val currentState = mutableStateOf(
        Hawk.get(HawkConfig.THEME_MODE, AUTO).coerceIn(AUTO, DARK)
    )

    val mode: Int get() = currentState.value

    fun label(mode: Int): String = when (mode) {
        LIGHT -> "浅色"
        DARK -> "深色"
        else -> "自动"
    }

    fun set(mode: Int) {
        val safe = mode.coerceIn(AUTO, DARK)
        Hawk.put(HawkConfig.THEME_MODE, safe)
        currentState.value = safe
    }
}

private val AppDarkColors = darkColorScheme()
private val AppLightColors = lightColorScheme()
private val AppTextStyles = defaultTextStyles()

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (ThemeMode.mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        else -> PlatformInput.isTv || systemDark
    }
    MiuixTheme(
        colors = if (useDark) AppDarkColors else AppLightColors,
        textStyles = AppTextStyles,
    ) {
        // 用高对比焦点 Indication 覆盖 Miuix 默认的弱反馈（焦点 alpha 仅 0.08~0.12）。
        // 放在 MiuixTheme 内部,才能读到当前 colorScheme 派生焦点色。
        // 所有 Miuix 组件与标准 clickable 统一响应遥控/鼠标/触摸三种输入。
        CompositionLocalProvider(LocalIndication provides rememberTvFocusIndication()) {
            content()
        }
    }
}

@Composable
fun MobileTheme(content: @Composable () -> Unit) = AppTheme(content)

@Composable
fun TvTheme(content: @Composable () -> Unit) = AppTheme(content)
