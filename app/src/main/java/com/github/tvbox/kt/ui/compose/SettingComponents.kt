package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text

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
    TvListItem(
        title = label,
        value = value,
        showArrow = showArrow && checked == null,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        trailingContent = checked?.let { enabled ->
            { Switch(checked = enabled, onCheckedChange = null) }
        }
    )
}

@Composable
fun SettingRowGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TvSpec.SpaceSm)
    ) {
        content()
    }
}

@Composable
fun SettingGroupHeader(
    title: String,
    collapsed: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .tvPointerClickable(onClick = onClick),
        cornerRadius = TvSpec.CornerSm,
        minWidth = 0.dp,
        colors = ButtonColors(
            color = MiuixTheme.colorScheme.background,
            disabledColor = MiuixTheme.colorScheme.disabledOnSurface,
            contentColor = MiuixTheme.colorScheme.onBackground,
            disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
        ),
        insideMargin = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(
            text = if (collapsed) "▸  $title" else "▾  $title",
            style = MiuixTheme.textStyles.title2,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}
