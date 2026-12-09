package com.github.tvbox.kt.ui.miuix

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import top.yukonga.miuix.kmp.basic.TextField

/**
 * Dialog-specific Material3-shaped wrappers backed by Miuix components.
 */

@Composable
fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColorsToken = CheckboxDefaults.colors(),
) {
    top.yukonga.miuix.kmp.basic.Checkbox(
        state = if (checked) ToggleableState.On else ToggleableState.Off,
        onClick = onCheckedChange?.let { callback -> { callback(!checked) } },
        modifier = modifier,
        enabled = enabled,
        colors = top.yukonga.miuix.kmp.basic.CheckboxDefaults.checkboxColors(
            checkedBackgroundColor = colors.checkedColor,
            uncheckedBackgroundColor = colors.uncheckedColor,
            disabledCheckedBackgroundColor = colors.disabledCheckedColor,
            disabledUncheckedBackgroundColor = colors.disabledUncheckedColor,
        ),
    )
}

object CheckboxDefaults {
    @Composable
    fun colors(
        checkedColor: Color = MaterialTheme.colorScheme.primary,
        uncheckedColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
        disabledCheckedColor: Color = MaterialTheme.colorScheme.disabledOnSurface,
        disabledUncheckedColor: Color = MaterialTheme.colorScheme.disabledOnSurface,
    ): CheckboxColorsToken = CheckboxColorsToken(
        checkedColor,
        uncheckedColor,
        disabledCheckedColor,
        disabledUncheckedColor,
    )
}

data class CheckboxColorsToken(
    val checkedColor: Color,
    val uncheckedColor: Color,
    val disabledCheckedColor: Color,
    val disabledUncheckedColor: Color,
)

/**
 * Material3 `OutlinedTextField`-shaped wrapper backed by Miuix `TextField`.
 * The label is a plain [String] because Miuix renders its own floating label;
 * `placeholder` is consumed through Miuix's `useLabelAsPlaceholder` mode.
 */
@Suppress("DEPRECATION")
@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    placeholder: String? = null,
    imeAction: androidx.compose.ui.text.input.ImeAction = androidx.compose.ui.text.input.ImeAction.Done,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = placeholder ?: label,
        useLabelAsPlaceholder = placeholder != null,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
    )
}
