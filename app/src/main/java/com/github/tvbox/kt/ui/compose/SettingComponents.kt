package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Miuix 风格设置行：直接映射 Miuix 原生 Preference 组件。
 * - checked != null -> SwitchPreference（右侧 Miuix 开关）
 * - 其余 -> ArrowPreference（值走 endActions 右对齐，右侧 Miuix 箭头）
 * 保留原签名，SettingScreen 的调用点零改动。
 *
 * 通过 [AppPref] 收紧 Miuix 默认 16dp 内边距（手机上原为 ~65dp/行，现约 48dp），
 * 并按设备使用响应式字阶，实现 mobile/TV 视觉统一。
 */
@Composable
fun SettingRow(
    label: String,
    value: String? = null,
    checked: Boolean? = null,
    showArrow: Boolean = true,
    visible: Boolean = true,
    onClick: () -> Unit
) {
    if (!visible) return
    val margins = if (AppType.isLargeScreen()) AppPref.tvInsideMargin else AppPref.compactInsideMargin
    if (checked != null) {
        // onClick 内部已含"取反并写回"逻辑，这里忽略回调参数，直接触发以保持单一数据源
        SwitchPreference(
            title = label,
            checked = checked,
            onCheckedChange = { onClick() },
            modifier = Modifier.tvFocusVisual(shape = RoundedCornerShape(TvSpec.CornerSm)),
            insideMargin = margins,
        )
    } else {
        ArrowPreference(
            title = label,
            onClick = onClick,
            modifier = Modifier.tvFocusVisual(shape = RoundedCornerShape(TvSpec.CornerSm)),
            insideMargin = margins,
            endActions = {
                if (!value.isNullOrBlank()) {
                    Text(
                        text = value,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            },
            enabled = true,
        )
    }
}

/** Miuix 风格分组卡片：一组 Preference 包在 Miuix Card 里（16dp 圆角 / surfaceContainer）。 */
@Composable
fun SettingRowGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

/** MIUI 风格分组标题：灰色小字、左对齐，点击可折叠（TV 端保留该能力，视觉上去掉箭头保持简洁）。 */
@Composable
fun SettingGroupHeader(
    title: String,
    collapsed: Boolean,
    visible: Boolean = true,
    onClick: () -> Unit,
) {
    if (!visible) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusVisual(shape = RoundedCornerShape(TvSpec.CornerSm))
            .tvPointerClickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = AppType.groupTitle(),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
