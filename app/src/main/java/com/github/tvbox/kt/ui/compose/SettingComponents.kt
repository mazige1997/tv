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
import com.github.tvbox.kt.ui.miuix.Button
import com.github.tvbox.kt.ui.miuix.ButtonDefaults
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.Switch
import com.github.tvbox.kt.ui.miuix.Text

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
        shape = ButtonDefaults.shape(RoundedCornerShape(TvSpec.CornerSm)),
        colors = ButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedContentColor = MaterialTheme.colorScheme.primary
        ),
        scale = ButtonDefaults.scale(focusedScale = 1.0f),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(
            text = if (collapsed) "▸  $title" else "▾  $title",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}
