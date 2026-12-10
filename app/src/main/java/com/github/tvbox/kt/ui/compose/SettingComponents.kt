package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
    if (checked != null) {
        // onClick 内部已含"取反并写回"逻辑，这里忽略回调参数，直接触发以保持单一数据源
        SwitchPreference(
            title = label,
            checked = checked,
            onCheckedChange = { onClick() },
        )
    } else {
        ArrowPreference(
            title = label,
            onClick = onClick,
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

/** Miuix 风格分组标题：左对齐小标题（对应 Miuix SmallTitle 视觉），右侧折叠箭头。 */
@Composable
fun SettingGroupHeader(
    title: String,
    collapsed: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvPointerClickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = if (collapsed) "▸" else "▾",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}
