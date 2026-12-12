package com.github.tvbox.kt.ui.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * TV 焦点交互规范——完全复用 Miuix 的 [Indication] 交互模型。
 *
 * 背景：Miuix 的 Button/Card 默认 Indication 同时响应 Focus(遥控/键盘)、
 * Hover(鼠标)、Press(触摸/鼠标按下),但焦点 alpha 仅 0.08~0.12,在 TV 上
 * 看不出焦点移动。这里提供同款交互模型、但对比度显著增强的 Indication,
 * 通过 AppTheme 的 LocalIndication 全局注入——所有 Miuix 组件与标准
 * clickable 组件自动统一,无需逐组件处理,三种输入方式视觉一致。
 *
 * 绘制只用 DrawScope.drawRect（成员函数,无 import 风险）与 Modifier 层,
 * 不依赖 drawOutline。
 */
object TvFocusSpec {
    /** 焦点态叠加透明度（深色/浅色），明显高于 Miuix 默认 0.08~0.12。 */
    const val FocusAlphaDark = 0.38f
    const val FocusAlphaLight = 0.32f
    const val HoverAlpha = 0.14f
    const val PressAlpha = 0.18f

    /** 全局 Indication 画在内容之上的焦点描边宽度——浅色主题下也必须看清边界。 */
    val GlobalRingWidth: Dp = 3.dp

    /** 直播各面板 state 驱动的焦点描边宽度与提亮。 */
    val StateRingWidth: Dp = 4.dp
    const val StateScrimAlpha = 0.30f
}

private val FocusEnterSpring: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 380f)
private val FocusExitSpring: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 500f)

/** 焦点交互色：深色主题提亮主色,浅色主题用主色,保证两种主题都高对比。 */
private val TvFocusOverlay: Color
    @Composable get() {
        val scheme = MiuixTheme.colorScheme
        return if (scheme.background.luminance() < 0.5f) {
            lerp(scheme.primary, Color.White, 0.5f)
        } else {
            scheme.primary
        }
    }

/**
 * 全局焦点 Indication。基于 MiuixIndication 同款交互收集逻辑,
 * 对焦点/悬停/按压分别叠加主色,焦点最亮、按压次之,松手后归零。
 */
@Immutable
class TvFocusIndication(
    private val color: Color,
    private val focusAlpha: Float,
    private val hoverAlpha: Float,
    private val pressAlpha: Float,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TvFocusIndicationNode(interactionSource, color, focusAlpha, hoverAlpha, pressAlpha)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TvFocusIndication) return false
        return color == other.color &&
            focusAlpha == other.focusAlpha &&
            hoverAlpha == other.hoverAlpha &&
            pressAlpha == other.pressAlpha
    }

    override fun hashCode(): Int {
        var result = color.hashCode()
        result = 31 * result + focusAlpha.hashCode()
        result = 31 * result + hoverAlpha.hashCode()
        result = 31 * result + pressAlpha.hashCode()
        return result
    }

    private class TvFocusIndicationNode(
        private val interactionSource: InteractionSource,
        private val color: Color,
        private val focusAlpha: Float,
        private val hoverAlpha: Float,
        private val pressAlpha: Float,
    ) : Modifier.Node(), DrawModifierNode {
        private var focused = false
        private var hovered = false
        private var pressed = false
        private var animationJob: Job? = null
        private val animatedAlpha = Animatable(0f)

        private fun targetAlpha(): Float {
            var alpha = 0f
            if (focused) alpha += focusAlpha
            if (hovered) alpha += hoverAlpha
            if (pressed) alpha += pressAlpha
            return alpha.coerceIn(0f, 1f)
        }

        private fun animateToTarget(entering: Boolean) {
            animationJob?.cancel()
            animationJob = coroutineScope.launch {
                animatedAlpha.animateTo(
                    targetValue = targetAlpha(),
                    animationSpec = if (entering) FocusEnterSpring else FocusExitSpring,
                )
            }
        }

        override fun onAttach() {
            coroutineScope.launch {
                interactionSource.interactions.collect { interaction ->
                    val wasActive = focused || hovered || pressed
                    when (interaction) {
                        is FocusInteraction.Focus -> focused = true
                        is FocusInteraction.Unfocus -> focused = false
                        is HoverInteraction.Enter -> hovered = true
                        is HoverInteraction.Exit -> hovered = false
                        is PressInteraction.Press -> pressed = true
                        is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                        else -> return@collect
                    }
                    val nowActive = focused || hovered || pressed
                    animateToTarget(entering = nowActive || !wasActive && !nowActive)
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val alpha = animatedAlpha.value
            if (alpha > 0f) {
                // 内容之下的提亮（轻量，不遮挡文字）。
                drawRect(color = color, alpha = alpha * 0.4f, size = size)
            }
            drawContent()
            if (alpha > 0f) {
                // 内容之上的醒目描边——浅色主题下也能看清焦点边界。
                // 用焦点强度驱动描边 alpha：focus 时接近不透明，hover/press 逐级减弱。
                val ringAlpha = (alpha / focusAlpha).coerceIn(0f, 1f)
                drawRect(
                    color = color,
                    alpha = ringAlpha,
                    size = size,
                    style = Stroke(width = TvFocusSpec.GlobalRingWidth.toPx()),
                )
            }
        }
    }
}

/** 在 AppTheme 中记住全局焦点 Indication,颜色随主题变化自动重建。 */
@Composable
fun rememberTvFocusIndication(): TvFocusIndication {
    val overlay = TvFocusOverlay
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    return remember(overlay, isDark) {
        TvFocusIndication(
            color = overlay,
            focusAlpha = if (isDark) TvFocusSpec.FocusAlphaDark else TvFocusSpec.FocusAlphaLight,
            hoverAlpha = TvFocusSpec.HoverAlpha,
            pressAlpha = TvFocusSpec.PressAlpha,
        )
    }
}

/**
 * 业务 state 驱动的焦点视觉（直播面板专用,按键被 Activity 消费,无 Compose focus）。
 *
 * 用 drawWithContent + drawRect 叠加提亮与描边,全部是稳定公开 API,不依赖 drawOutline。
 *
 * @param active 是否被业务状态标记为当前焦点项。
 */
@Composable
fun Modifier.tvFocusVisualState(active: Boolean): Modifier {
    if (!active) return this
    val scheme = MiuixTheme.colorScheme
    val ringColor = if (scheme.background.luminance() < 0.5f) {
        lerp(scheme.primary, Color.White, 0.5f)
    } else {
        scheme.primary
    }
    val scrimColor = scheme.primary.copy(alpha = TvFocusSpec.StateScrimAlpha)
    return this.drawWithContent {
        drawContent()
        drawRect(color = scrimColor, size = size)
        drawRect(
            color = ringColor,
            size = size,
            style = Stroke(width = TvFocusSpec.StateRingWidth.toPx()),
        )
    }
}

/**
 * 图片卡专用的焦点视觉——描边必须画在内容"之上"。
 *
 * 全局 [TvFocusIndication] 的提亮层画在 drawContent() 之前（内容下面）,
 * 对纯色按钮/列表项有效,但海报卡内容是一张铺满的图片,会把提亮层完全盖住,
 * 导致遥控器焦点"看不见"。此函数把高对比描边与提亮画在内容之上,并轻微放大,
 * 由 Compose 焦点状态驱动,专供海报/剧集等铺满图片的卡片使用。
 *
 * @param onFocus 聚焦时的业务回调（首页用它回写当前索引）,保持与原 onFocusChanged 一致。
 */
@Composable
fun Modifier.tvFocusRing(onFocus: () -> Unit = {}): Modifier {
    var focused by remember { mutableStateOf(false) }
    val scheme = MiuixTheme.colorScheme
    val ringColor = if (scheme.background.luminance() < 0.5f) {
        lerp(scheme.primary, Color.White, 0.55f)
    } else {
        scheme.primary
    }
    return this
        .onFocusChanged { state ->
            focused = state.isFocused
            if (state.isFocused) onFocus()
        }
        .graphicsLayer {
            val scale = if (focused) 1.035f else 1f
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (focused) {
                val radius = CornerRadius(TvSpec.CornerCard.toPx())
                // 内容之上的提亮层：让暗色海报也能明显变亮。
                drawRoundRect(
                    color = ringColor.copy(alpha = TvFocusSpec.StateScrimAlpha),
                    size = size,
                    cornerRadius = radius,
                )
                // 高对比圆角描边：贴合卡片圆角，明确框出当前焦点项的边界。
                drawRoundRect(
                    color = ringColor,
                    size = size,
                    cornerRadius = radius,
                    style = Stroke(width = TvFocusSpec.StateRingWidth.toPx() * 1.5f),
                )
            }
        }
}
