package com.github.tvbox.kt.ui.miuix

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material3 / tv-material3 shaped "Defaults" objects used by legacy call sites.
 * They now resolve colors into the Miuix theme palette while keeping the exact
 * function names the screens already call.
 */

object ButtonDefaults {
    val MinWidth = 58.dp
    val MinHeight = 40.dp
    val CornerRadius = 16.dp

    fun shape(shape: Shape): Shape = shape

    @Composable
    fun colors(
        containerColor: Color = MaterialTheme.colorScheme.secondaryVariant,
        contentColor: Color = MaterialTheme.colorScheme.onSecondaryVariant,
        focusedContainerColor: Color = containerColor,
        focusedContentColor: Color = contentColor,
        disabledContainerColor: Color = MaterialTheme.colorScheme.disabledSecondaryVariant,
        disabledContentColor: Color = MaterialTheme.colorScheme.disabledOnSecondaryVariant,
    ): ButtonColorsToken = ButtonColorsToken(containerColor, contentColor, disabledContainerColor, disabledContentColor)

    // Material3 兼容别名:旧调用点用 ButtonDefaults.buttonColors(...)
    @Composable
    fun buttonColors(
        containerColor: Color = MaterialTheme.colorScheme.secondaryVariant,
        contentColor: Color = MaterialTheme.colorScheme.onSecondaryVariant,
        focusedContainerColor: Color = containerColor,
        focusedContentColor: Color = contentColor,
        disabledContainerColor: Color = MaterialTheme.colorScheme.disabledSecondaryVariant,
        disabledContentColor: Color = MaterialTheme.colorScheme.disabledOnSecondaryVariant,
    ): ButtonColorsToken = colors(containerColor, contentColor, focusedContainerColor, focusedContentColor, disabledContainerColor, disabledContentColor)

    fun scale(focusedScale: Float = 1f, pressedScale: Float = 1f): ButtonScaleToken =
        ButtonScaleToken(focusedScale, pressedScale)

    @Composable
    fun textButtonColors(
        containerColor: Color = Color.Transparent,
        contentColor: Color = MaterialTheme.colorScheme.primary,
    ): TextButtonColorsToken = TextButtonColorsToken(contentColor, containerColor)
}

data class ButtonColorsToken(
    val containerColor: Color,
    val contentColor: Color,
    val disabledContainerColor: Color,
    val disabledContentColor: Color,
)

data class TextButtonColorsToken(
    val textColor: Color,
    val containerColor: Color,
)

data class ButtonScaleToken(val focusedScale: Float, val pressedScale: Float)

object CardDefaults {
    val CornerRadius = 16.dp

    fun shape(shape: Shape): Shape = shape

    @Composable
    fun colors(
        containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor: Color = MaterialTheme.colorScheme.onSurfaceContainer,
        focusedContainerColor: Color = containerColor,
        focusedContentColor: Color = contentColor,
    ): CardColorsToken = CardColorsToken(containerColor, contentColor)

    fun scale(focusedScale: Float = 1f): CardScaleToken = CardScaleToken(focusedScale)

    fun border(focusedBorder: Any? = null): Any? = focusedBorder

    fun glow(focusedGlow: Any? = null, unfocusedGlow: Any? = null): Any? = focusedGlow
}

data class CardColorsToken(val containerColor: Color, val contentColor: Color)
data class CardScaleToken(val focusedScale: Float)

object FilterChipDefaults {
    @Composable
    fun colors(
        containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
        focusedContainerColor: Color = containerColor,
        focusedContentColor: Color = contentColor,
        selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
        selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
        focusedSelectedContainerColor: Color = MaterialTheme.colorScheme.primary,
        focusedSelectedContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    ): FilterChipColorsToken = FilterChipColorsToken(containerColor, contentColor, selectedContainerColor, selectedContentColor)

    fun scale(focusedScale: Float = 1f): ChipScaleToken = ChipScaleToken(focusedScale)

    @Composable
    fun filterChipColors(
        containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
        labelColor: Color = contentColor,
        selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
        selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLabelColor: Color = selectedContentColor,
    ): FilterChipColorsToken = FilterChipColorsToken(
        containerColor,
        labelColor,
        selectedContainerColor,
        selectedLabelColor,
    )
}

data class FilterChipColorsToken(
    val containerColor: Color,
    val contentColor: Color,
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
)

data class ChipScaleToken(val focusedScale: Float)

object AssistChipDefaults {
    @Composable
    fun colors(
        containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
        focusedContainerColor: Color = containerColor,
        focusedContentColor: Color = contentColor,
    ): AssistChipColorsToken = AssistChipColorsToken(containerColor, contentColor)

    fun scale(focusedScale: Float = 1f): ChipScaleToken = ChipScaleToken(focusedScale)
}

data class AssistChipColorsToken(val containerColor: Color, val contentColor: Color)

object TopAppBarDefaults {
    @Composable
    fun topAppBarColors(
        containerColor: Color = MaterialTheme.colorScheme.surface,
        titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
        navigationIconContentColor: Color = titleContentColor,
        actionIconContentColor: Color = titleContentColor,
        scrolledContainerColor: Color = containerColor,
    ): TopAppBarColorsToken = TopAppBarColorsToken(containerColor, titleContentColor, actionIconContentColor)

    @Composable
    fun enterAlwaysScrollBehavior(): TopAppBarScrollBehaviorToken = TopAppBarScrollBehaviorToken()
}

/** Minimal scroll-behavior token: only exposes the connection used by `Modifier.nestedScroll`. */
class TopAppBarScrollBehaviorToken {
    val nestedScrollConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection =
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {}
}

data class TopAppBarColorsToken(
    val containerColor: Color,
    val titleContentColor: Color,
    val actionIconContentColor: Color,
)

object TabRowDefaults {
    @Composable
    fun PillIndicator(
        currentTabPosition: Any?,
        doesTabRowHaveFocus: Boolean,
        activeColor: Color,
        inactiveColor: Color,
    ) = Unit
}

object TabDefaults {
    @Composable
    fun pillIndicatorTabColors(
        inactiveContentColor: Color,
        selectedContentColor: Color,
        focusedContentColor: Color = selectedContentColor,
        focusedSelectedContentColor: Color = selectedContentColor,
    ): TabColorsToken = TabColorsToken(inactiveContentColor, selectedContentColor)
}

data class TabColorsToken(val inactiveContentColor: Color, val selectedContentColor: Color)

data class Border(val border: Any? = null, val shape: Shape? = null)
data class Glow(val elevationColor: Color = Color.Unspecified, val elevation: Dp = 0.dp)
