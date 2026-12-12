package com.github.tvbox.kt.ui.compose

import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.tvbox.kt.util.ImgUtil
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import xyz.doikki.videoplayer.player.VideoView

/** 直播播放页的全部交互回调。 */
data class LivePlayCallbacks(
    val onGroupClick: (Int) -> Unit,
    val onChannelClick: (Int) -> Unit,
    val onEpgClick: (Int) -> Unit,
    val onSettingGroupClick: (Int) -> Unit,
    val onSettingItemClick: (Int) -> Unit,
    val onPanelTab: (Boolean) -> Unit,          // true=节目单, false=频道列表
    val onTogglePlayPause: () -> Unit,
    val onSeek: (Int) -> Unit,
    val onPrevChannel: () -> Unit,
    val onNextChannel: () -> Unit,
    val onOpenChannelPanel: () -> Unit,
    val onOpenSettingPanel: () -> Unit,
    val onBack: () -> Unit,
    val onPasswordSubmit: (Int, String) -> Unit,
    val onPasswordCancel: () -> Unit,
)

private val LiveScrim = Color(0xB3000000)
private val LivePanelBg = Color(0xE6121418)
private val LiveBadgeBg = Color(0x99000000)

/**
 * 直播播放页(Compose + Miuix):全屏播放器 + 频道/节目面板 + 设置面板 +
 * 底部节目条 + 时移控制条 + 换台遮罩 + 数字选台 + 密码弹窗。
 *
 * 播放器 [videoView] 由 Activity 创建并配置好控制器后传入,通过 AndroidView 承载;
 * 页面其余 UI 完全由 [state] 驱动,业务回调走 [cb]。
 */
@Composable
fun LivePlayScreen(
    state: LivePlayUiState,
    videoView: VideoView<*>?,
    cb: LivePlayCallbacks,
    bindLogo: (ImageView, String, String) -> Unit,
) {
    val large = AppType.isLargeScreen()
    val c = MiuixTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 播放器
        if (videoView != null) {
            AndroidView(
                factory = { ctx ->
                    (videoView.parent as? ViewGroup)?.removeView(videoView)
                    videoView
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 换台逐帧截图遮罩(切台瞬间保留上一帧,缓冲完成后隐藏)
        if (state.showSnapshot) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                val bitmap = state.snapshotBitmap
                if (bitmap != null) {
                    AndroidView(
                        factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
                        update = { it.setImageBitmap(bitmap) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                InfiniteProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).size(44.dp),
                    color = c.primary,
                )
            }
        }

        // 顶部状态:时间 / 网速 / 分辨率
        if (state.showTopStatus) {
            LiveTopStatus(state, Modifier.align(Alignment.TopEnd))
        }

        // 数字选台大字
        if (state.showSelectedNumber) {
            Text(
                text = state.selectedNumberText,
                color = c.primary,
                fontSize = if (large) 88.sp else 56.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 40.dp, end = 24.dp)
            )
        }

        // 频道信息大字(顶部)
        if (state.showChannelBigInfo) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 20.dp, start = 20.dp)
                    .tvPointerClickable(onClick = cb.onOpenChannelPanel),
                cornerRadius = 10.dp,
                colors = CardColors(color = LiveBadgeBg, contentColor = Color.White),
            ) {
                Text(
                    text = state.channelBigInfoText,
                    color = Color.White,
                    style = if (large) MiuixTheme.textStyles.title2 else MiuixTheme.textStyles.body1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // 左侧频道 / 节目单面板
        if (state.showChannelPanel) {
            LiveChannelPanel(state, cb, large, Modifier.align(Alignment.CenterStart))
        }

        // 右侧设置面板
        if (state.showSettingPanel) {
            LiveSettingPanel(state, cb, large, Modifier.align(Alignment.CenterEnd))
        }

        // 右上角频道名角标(换台/加载中)
        if (state.showRightTopLoading || state.showRightTopHuikan) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 20.dp),
                cornerRadius = 20.dp,
                colors = CardColors(color = LiveBadgeBg, contentColor = Color.White),
            ) {
                Text(
                    text = state.rightTopChannelName + if (state.showRightTopHuikan) " · 回看中" else "",
                    color = Color.White,
                    style = MiuixTheme.textStyles.body2,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // 底部节目条(频道信息 + 当前/下一节目)
        if (state.showBottomEpg && !state.showProgressControls) {
            LiveBottomBar(state, cb, bindLogo, large, Modifier.align(Alignment.BottomCenter))
        }

        // 时移控制条
        if (state.showProgressControls) {
            LiveProgressControls(state, cb, large, Modifier.align(Alignment.BottomCenter))
        }

        // 密码弹窗
        if (state.passwordGroupIndex >= 0) {
            LivePasswordComposeDialog(state, cb)
        }
    }
}

@Composable
private fun LiveTopStatus(state: LivePlayUiState, modifier: Modifier) {
    Row(
        modifier = modifier
            .padding(top = 12.dp, end = 20.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(LiveBadgeBg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.showTime) {
            Text(text = state.timeText, color = Color.White, style = MiuixTheme.textStyles.footnote2)
        }
        if (state.showNetSpeed) {
            Text(text = state.netSpeedText, color = Color.White, style = MiuixTheme.textStyles.footnote2)
        }
        if (state.showResolution) {
            Text(text = state.resolutionText, color = Color.White, style = MiuixTheme.textStyles.footnote2)
        }
    }
}

@Composable
private fun LiveChannelPanel(
    state: LivePlayUiState,
    cb: LivePlayCallbacks,
    large: Boolean,
    modifier: Modifier,
) {
    val groupW = if (large) 150.dp else 104.dp
    val listW = if (large) 260.dp else 186.dp
    val epgW = if (large) 400.dp else 280.dp
    val panelH = if (large) 460.dp else 380.dp

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(if (state.showEpgInPanel) groupW + epgW else groupW + listW)
            .background(LivePanelBg)
            .padding(vertical = 12.dp)
    ) {
        // 顶部 tab:频道列表 / 节目单
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiveTabButton("频道", !state.showEpgInPanel) { cb.onPanelTab(false) }
            LiveTabButton("节目", state.showEpgInPanel) { cb.onPanelTab(true) }
        }
        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // 分组列
            val groupListState = rememberLazyListState()
            LaunchedEffect(state.scrollGroup.value.token) {
                val idx = state.scrollGroup.value.index
                if (idx >= 0) {
                    try { groupListState.animateScrollToItem(idx) } catch (_: Throwable) {}
                }
            }
            LazyColumn(
                state = groupListState,
                modifier = Modifier.width(groupW).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(state.groups, key = { _, g -> g.index }) { _, g ->
                    LiveSelectableRow(
                        text = g.name + if (g.locked) " 🔒" else "",
                        selected = g.index == state.selectedGroup,
                        focused = g.index == state.focusedGroup,
                        compact = !large,
                        onClick = { cb.onGroupClick(g.index) },
                    )
                }
            }

            if (state.showEpgInPanel) {
                // EPG 节目单列
                val epgListState = rememberLazyListState()
                LaunchedEffect(state.scrollEpg.value.token) {
                    val idx = state.scrollEpg.value.index
                    if (idx >= 0) {
                        try { epgListState.animateScrollToItem(idx) } catch (_: Throwable) {}
                    }
                }
                LazyColumn(
                    state = epgListState,
                    modifier = Modifier.width(epgW).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(state.epgs, key = { _, e -> e.index }) { _, e ->
                        LiveEpgRow(e, large, state.focusedEpg == e.index) { cb.onEpgClick(e.index) }
                    }
                }
            } else {
                // 频道列
                val channelListState = rememberLazyListState()
                LaunchedEffect(state.scrollChannel.value.token) {
                    val idx = state.scrollChannel.value.index
                    if (idx >= 0) {
                        try { channelListState.animateScrollToItem(idx) } catch (_: Throwable) {}
                    }
                }
                LazyColumn(
                    state = channelListState,
                    modifier = Modifier.width(listW).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(state.channels, key = { _, ch -> ch.index }) { _, ch ->
                        LiveChannelRow(ch, large, state.focusedChannel == ch.index) { cb.onChannelClick(ch.index) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveSettingPanel(
    state: LivePlayUiState,
    cb: LivePlayCallbacks,
    large: Boolean,
    modifier: Modifier,
) {
    val groupW = if (large) 150.dp else 104.dp
    val itemW = if (large) 240.dp else 172.dp
    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(groupW + itemW)
            .background(LivePanelBg)
            .padding(vertical = 12.dp)
    ) {
        val groupListState = rememberLazyListState()
        LaunchedEffect(state.scrollSettingGroup.value.token) {
            val idx = state.scrollSettingGroup.value.index
            if (idx >= 0) {
                try { groupListState.animateScrollToItem(idx) } catch (_: Throwable) {}
            }
        }
        LazyColumn(
            state = groupListState,
            modifier = Modifier.width(groupW).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(state.settingGroups, key = { _, g -> g.index }) { _, g ->
                LiveSelectableRow(
                    text = g.name,
                    selected = g.index == state.selectedSettingGroup,
                    focused = state.focusedSettingGroup == g.index,
                    compact = !large,
                    onClick = { cb.onSettingGroupClick(g.index) },
                )
            }
        }
        val itemListState = rememberLazyListState()
        LaunchedEffect(state.scrollSettingItem.value.token) {
            val idx = state.scrollSettingItem.value.index
            if (idx >= 0) {
                try { itemListState.animateScrollToItem(idx) } catch (_: Throwable) {}
            }
        }
        LazyColumn(
            state = itemListState,
            modifier = Modifier.width(itemW).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(state.settingItems, key = { _, i -> i.index }) { _, i ->
                LiveSelectableRow(
                    text = i.name,
                    selected = i.index == state.selectedSettingItem || i.selected,
                    focused = state.focusedSettingItem == i.index,
                    compact = !large,
                    onClick = { cb.onSettingItemClick(i.index) },
                )
            }
        }
    }
}

@Composable
private fun LiveTabButton(text: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .height(38.dp)
            .tvFocusVisual(shape = RoundedCornerShape(8.dp))
            .tvPointerClickable(onClick = onClick),
        cornerRadius = 8.dp,
        minWidth = 0.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        colors = ButtonColors(
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceVariant,
            disabledColor = MiuixTheme.colorScheme.disabledOnSurface,
            contentColor = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
        ),
    ) {
        Text(text = text, style = MiuixTheme.textStyles.button, maxLines = 1)
    }
}

@Composable
private fun LiveSelectableRow(
    text: String,
    selected: Boolean,
    focused: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val c = MiuixTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 40.dp else 48.dp)
            .tvFocusVisualState(focused = focused, shape = RoundedCornerShape(8.dp))
            .tvPointerClickable(onClick = onClick),
        cornerRadius = 8.dp,
        colors = CardColors(
            color = when {
                selected -> c.primary
                focused -> c.primaryContainer
                else -> c.surfaceVariant
            },
            contentColor = when {
                selected -> c.onPrimary
                focused -> c.onPrimaryContainer
                else -> c.onSurfaceVariantSummary
            },
        ),
    ) {
        Text(
            text = text,
            style = if (compact) MiuixTheme.textStyles.body2 else MiuixTheme.textStyles.body1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun LiveChannelRow(
    ch: LiveChannelUi,
    large: Boolean,
    focused: Boolean,
    onClick: () -> Unit,
) {
    val c = MiuixTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (large) 46.dp else 42.dp)
            .tvFocusVisualState(focused = focused, shape = RoundedCornerShape(8.dp))
            .tvPointerClickable(onClick = onClick),
        cornerRadius = 8.dp,
        colors = CardColors(color = c.surfaceVariant, contentColor = c.onSurfaceVariantSummary),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = ch.num,
                color = c.primary,
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
                modifier = Modifier.width(if (large) 40.dp else 32.dp)
            )
            Text(
                text = ch.name,
                style = if (large) MiuixTheme.textStyles.body1 else MiuixTheme.textStyles.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LiveEpgRow(
    e: LiveEpgUi,
    large: Boolean,
    focused: Boolean,
    onClick: () -> Unit,
) {
    val c = MiuixTheme.colorScheme
    val bg = when {
        e.isPlaying -> c.primaryContainer
        else -> c.surfaceVariant
    }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (large) 52.dp else 46.dp)
            .tvFocusVisualState(focused = focused, shape = RoundedCornerShape(8.dp))
            .tvPointerClickable(onClick = onClick),
        cornerRadius = 8.dp,
        colors = CardColors(color = bg, contentColor = c.onSurfaceVariantSummary),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = e.time, color = c.primary, style = MiuixTheme.textStyles.footnote2, maxLines = 1)
            Text(
                text = e.title,
                style = if (large) MiuixTheme.textStyles.body1 else MiuixTheme.textStyles.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (e.canBack) {
                Text(text = "回看", color = c.primary, style = MiuixTheme.textStyles.footnote2)
            }
        }
    }
}

@Composable
private fun LiveBottomBar(
    state: LivePlayUiState,
    cb: LivePlayCallbacks,
    bindLogo: (ImageView, String, String) -> Unit,
    large: Boolean,
    modifier: Modifier,
) {
    val c = MiuixTheme.colorScheme
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        cornerRadius = 14.dp,
        colors = CardColors(color = LivePanelBg, contentColor = Color.White),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 台标 / 频道号兜底
            Box(
                modifier = Modifier
                    .size(width = if (large) 96.dp else 72.dp, height = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (state.showLogo && state.logoUrl != null) {
                    AndroidView(
                        factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_INSIDE } },
                        update = { iv -> bindLogo(iv, state.logoUrl ?: "", state.channelBarName) },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (state.showLogoFallback) {
                    Text(text = state.logoFallbackText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
            }

            // 频道名 + 线路
            Column(modifier = Modifier.widthIn(max = if (large) 200.dp else 140.dp)) {
                Text(text = state.channelBarName, color = Color.White, style = MiuixTheme.textStyles.body1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = state.sourceText, color = c.primary, style = MiuixTheme.textStyles.footnote2, maxLines = 1)
            }

            Spacer(modifier = Modifier.weight(1f))

            // 当前 / 下一节目
            Column(modifier = Modifier.width(if (large) 260.dp else 180.dp)) {
                ProgramLine("正在直播", state.currentProgTime, state.currentProgName, c.primary)
                ProgramLine("接下来", state.nextProgTime, state.nextProgName, c.onSurfaceVariantSummary)
            }

            // 换台快捷按钮
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveIconChip("‹") { cb.onPrevChannel() }
                LiveIconChip("›") { cb.onNextChannel() }
            }
        }
    }
}

@Composable
private fun ProgramLine(label: String, time: String, name: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = label, color = accent, style = MiuixTheme.textStyles.footnote2)
        Text(text = time, color = Color.White, style = MiuixTheme.textStyles.footnote2)
        Text(
            text = name,
            color = Color.White,
            style = MiuixTheme.textStyles.footnote2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LiveIconChip(symbol: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(40.dp).tvPointerClickable(onClick = onClick),
        cornerRadius = 10.dp,
        minWidth = 0.dp,
        insideMargin = PaddingValues(0.dp),
        colors = ButtonColors(
            color = MiuixTheme.colorScheme.surfaceVariant,
            disabledColor = MiuixTheme.colorScheme.disabledOnSurface,
            contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
        ),
    ) {
        Text(text = symbol, style = MiuixTheme.textStyles.title3)
    }
}

@Composable
private fun LiveProgressControls(
    state: LivePlayUiState,
    cb: LivePlayCallbacks,
    large: Boolean,
    modifier: Modifier,
) {
    val c = MiuixTheme.colorScheme
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp, vertical = 20.dp),
        cornerRadius = 14.dp,
        colors = CardColors(color = LivePanelBg, contentColor = Color.White),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Button(
                onClick = cb.onTogglePlayPause,
                modifier = Modifier.size(44.dp).tvPointerClickable(onClick = cb.onTogglePlayPause),
                cornerRadius = 50.dp,
                minWidth = 0.dp,
                insideMargin = PaddingValues(0.dp),
                colors = ButtonColors(
                    color = c.primary,
                    disabledColor = c.disabledOnSurface,
                    contentColor = c.onPrimary,
                    disabledContentColor = c.disabledOnSurface,
                ),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                )
            }
            Text(text = state.currentPosText, color = Color.White, style = MiuixTheme.textStyles.footnote2)
            Slider(
                value = state.progressValue.toFloat().coerceIn(0f, state.progressMax.toFloat().coerceAtLeast(1f)),
                onValueChange = { cb.onSeek(it.toInt()) },
                valueRange = 0f..state.progressMax.toFloat().coerceAtLeast(1f),
                modifier = Modifier.weight(1f),
            )
            Text(text = state.durationText, color = Color.White, style = MiuixTheme.textStyles.footnote2)
        }
    }
}

@Composable
private fun LivePasswordComposeDialog(state: LivePlayUiState, cb: LivePlayCallbacks) {
    val password = androidx.compose.runtime.remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .tvPointerClickable(onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.widthIn(max = 320.dp),
            cornerRadius = 16.dp,
            colors = CardColors(color = MiuixTheme.colorScheme.surface, contentColor = MiuixTheme.colorScheme.onSurface),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(text = "该频道分组需要密码", style = MiuixTheme.textStyles.title3, color = MiuixTheme.colorScheme.onSurface)
                androidx.compose.foundation.text.BasicTextField(
                    value = password.value,
                    onValueChange = { password.value = it },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MiuixTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = MiuixTheme.colorScheme.onSurface, fontSize = 16.sp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { cb.onPasswordCancel() },
                        modifier = Modifier.weight(1f).tvPointerClickable(onClick = cb.onPasswordCancel),
                        colors = ButtonColors(
                            color = MiuixTheme.colorScheme.surfaceVariant,
                            disabledColor = MiuixTheme.colorScheme.disabledOnSurface,
                            contentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
                        ),
                    ) { Text(text = "取消", style = MiuixTheme.textStyles.button) }
                    Button(
                        onClick = { cb.onPasswordSubmit(state.passwordGroupIndex, password.value) },
                        modifier = Modifier.weight(1f).tvPointerClickable(onClick = { cb.onPasswordSubmit(state.passwordGroupIndex, password.value) }),
                        colors = ButtonColors(
                            color = MiuixTheme.colorScheme.primary,
                            disabledColor = MiuixTheme.colorScheme.disabledOnSurface,
                            contentColor = MiuixTheme.colorScheme.onPrimary,
                            disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
                        ),
                    ) { Text(text = "确定", style = MiuixTheme.textStyles.button) }
                }
            }
        }
    }
}
