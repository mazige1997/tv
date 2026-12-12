package com.github.tvbox.kt.ui.compose

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text
import com.github.tvbox.kt.R

@Composable
fun TvHomeStatusBar(
    siteName: String,
    clock: State<String>,
    onSiteClick: () -> Unit,
    onSiteLongClick: () -> Unit
) {
    val metrics = LocalTvLayoutMetrics.current
    val dateTime by clock
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MiuixTheme.colorScheme.surface,
                        MiuixTheme.colorScheme.background
                    )
                )
            )
            .padding(
                start = metrics.horizontalGutter,
                end = metrics.horizontalGutter,
                top = metrics.verticalGutter,
                bottom = if (metrics.compactHeight) 4.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onSiteClick,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .tvFocusVisual(shape = RoundedCornerShape(TvSpec.CornerMd))
                .tvPointerClickable(onClick = onSiteClick, onLongClick = onSiteLongClick),
            cornerRadius = TvSpec.CornerMd,
            minWidth = 0.dp,
            colors = ButtonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                contentColor = MiuixTheme.colorScheme.onSurface,
                disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
            ),
            insideMargin = PaddingValues(
                horizontal = 10.dp,
                vertical = if (metrics.compactHeight) 4.dp else 6.dp
            )
        ) {
            Box(
                modifier = Modifier
                    .size(if (metrics.compactHeight) 30.dp else 34.dp)
                    .background(
                        MiuixTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(TvSpec.CornerSm)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(if (metrics.compactHeight) 20.dp else 22.dp)
                )
            }
            Spacer(modifier = Modifier.size(TvSpec.SpaceSm))
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = siteName.ifBlank { stringResource(R.string.app_name) },
                    style = if (metrics.compactHeight) {
                        MiuixTheme.textStyles.title2
                    } else {
                        MiuixTheme.textStyles.title1
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!metrics.compactHeight) {
                    Text(
                        text = "当前影视源",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = dateTime,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = TvSpec.SpaceLg)
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvCategoryBar(
    tabs: List<HomeTabUi>,
    selected: Int,
    focusToken: Int,
    onTabFocus: (Int) -> Unit,
    onTabClick: (Int) -> Unit,
    onTabUp: () -> Unit
) {
    val metrics = LocalTvLayoutMetrics.current
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(focusToken) {
        if (focusToken > 0 && tabs.isNotEmpty()) {
            runCatching { firstFocus.requestFocus() }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.background)
            .padding(horizontal = metrics.horizontalGutter),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tabs.isEmpty()) {
            Text(
                text = "暂无分类，请先配置订阅",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            val selectedIndex = selected.coerceIn(tabs.indices)
            // 间距由框架 Arrangement.SpaceBetween 按可用宽度自动分配：首项"主页"贴左
            // gutter、末项"动漫"贴右 gutter、中间均分,随屏幕尺寸自适应。此前 spacedBy(6dp)
            // 导致末项停在内容宽度处、右侧大片留白。分类数量 4/5/6 走同一套布局。
            // fillMaxWidth 是 SpaceBetween 生效的前提(外层 Row 已含左右 gutter padding)。
            // 保留 TV 焦点回调(聚焦即切分类、DPAD_UP 返回)——Miuix TabRow 用 selectable,
            // 不提供 onFocus,故用 LazyRow 承载 item 并显式保留这些 TV 必需能力。
            LazyRow(
                modifier = Modifier
                    .height(52.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                items(tabs.size, key = { tabs[it].id }) { index ->
                    val tab = tabs[index]
                    TvTab(
                        selected = index == selectedIndex,
                        onFocus = { onTabFocus(index) },
                        onClick = { onTabClick(index) },
                        modifier = Modifier
                            .height(48.dp)
                            .widthIn(min = TvSpec.TabMinWidth)
                            .tvPointerClickable(onClick = { onTabClick(index) })
                            .then(
                                if (index == 0) Modifier.focusRequester(firstFocus) else Modifier
                            )
                            .onPreviewKeyEvent { event ->
                                val keyCode = event.nativeKeyEvent.keyCode
                                if (keyCode != KeyEvent.KEYCODE_DPAD_UP) {
                                    false
                                } else if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                    true
                                } else if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP) {
                                    onTabUp()
                                    true
                                } else {
                                    false
                                }
                            },
                    ) {
                        Text(
                            text = tab.name,
                            style = MiuixTheme.textStyles.title3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = TvSpec.SpaceLg)
                        )
                        if (tab.filterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 7.dp)
                                    .size(6.dp)
                                    .background(
                                        MiuixTheme.colorScheme.primary,
                                        CircleShape
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.45f))
    )
}

/** TV 分类 tab：基于 Miuix Button，选中态用 primaryContainer，聚焦时回调上层。 */
@Composable
private fun TvTab(
    selected: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.tvFocusVisual(
            shape = RoundedCornerShape(TvSpec.CornerMd),
            onFocus = onFocus,
        ),
        cornerRadius = TvSpec.CornerMd,
        minWidth = 0.dp,
        minHeight = 0.dp,
        insideMargin = PaddingValues(horizontal = TvSpec.SpaceLg, vertical = 6.dp),
        colors = ButtonColors(
            color = if (selected) colors.primaryContainer else Color.Transparent,
            disabledColor = Color.Transparent,
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariantSummary,
            disabledContentColor = colors.disabledOnSurface,
        ),
        content = { content() },
    )
}
