package com.github.tvbox.kt.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * TV 焦点视觉规范。
 *
 * 遥控器上下左右移动时，Miuix 的 Button/Card 只有 press indication（ripple），
 * D-pad 聚焦不会触发，因此过去"焦点在动但屏幕看不出来"。这里统一提供焦点态视觉：
 * 高对比描边 + 轻度提亮 + 轻微放大与阴影，让用户在 3~5 米观看距离也能明确知道当前项。
 *
 * 所有颜色从当前 Miuix 主题派生，深浅色/自定义主题自动生效；不写死色值、不做手写尺寸适配。
 */
object TvFocusSpec {
    val RingWidth: Dp = 4.dp
    val ScrimAlpha = 0.18f
    const val Scale = 1.035f
    val Elevation: Dp = 12.dp
}

/**
 * 给任意 TV 可聚焦项加统一的焦点视觉，并复用一次 onFocusChanged 回调。
 *
 * @param shape 与组件圆角保持一致，描边才不会错位。
 * @param onFocus 聚焦时回调业务层（分类切换、索引记录等），仅在从未聚焦变为聚焦时触发一次。
 */
@Composable
fun Modifier.tvFocusVisual(
    shape: Shape,
    onFocus: (() -> Unit)? = null,
    enabled: Boolean = true,
): Modifier = composed {
    val currentOnFocus by rememberUpdatedState(onFocus)
    var focused by remember { mutableStateOf(false) }
    val ringColor = TvColors.FocusRing
    val scrimColor = TvColors.FocusScrim

    this
        .onFocusChanged { state ->
            val nowFocused = enabled && state.isFocused
            if (nowFocused != focused) {
                focused = nowFocused
                if (nowFocused) currentOnFocus?.invoke()
            }
        }
        .graphicsLayer {
            val targetScale = if (focused) TvFocusSpec.Scale else 1f
            scaleX = targetScale
            scaleY = targetScale
            shadowElevation = if (focused) TvFocusSpec.Elevation.toPx() else 0f
            this.shape = shape
            clip = false
        }
        .drawWithContent {
            drawContent()
            if (focused) {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(outline, color = scrimColor)
                drawOutline(
                    outline = outline,
                    color = ringColor,
                    style = Stroke(width = TvFocusSpec.RingWidth.toPx()),
                )
            }
        }
}

/**
 * 业务状态驱动的焦点视觉（直播面板专用）。
 *
 * 直播页的 D-pad 由 Activity 的 dispatchKeyEvent 消费，Compose 收不到 focus 事件，
 * 只能由 Activity 通过 [LivePlayUiState] 回写焦点索引。这里把同一套焦点外观
 * 应用在"被业务 state 标记为当前焦点"的项上，避免遥控器操作没有视觉反馈。
 */
@Composable
fun Modifier.tvFocusVisualState(
    focused: Boolean,
    shape: Shape,
    enabled: Boolean = true,
): Modifier {
    val ringColor = TvColors.FocusRing
    val scrimColor = TvColors.FocusScrim
    return this
        .graphicsLayer {
            val active = focused && enabled
            val targetScale = if (active) TvFocusSpec.Scale else 1f
            scaleX = targetScale
            scaleY = targetScale
            shadowElevation = if (active) TvFocusSpec.Elevation.toPx() else 0f
            this.shape = shape
            clip = false
        }
        .drawWithContent {
            drawContent()
            if (focused && enabled) {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(outline, color = scrimColor)
                drawOutline(
                    outline = outline,
                    color = ringColor,
                    style = Stroke(width = TvFocusSpec.RingWidth.toPx()),
                )
            }
        }
}
