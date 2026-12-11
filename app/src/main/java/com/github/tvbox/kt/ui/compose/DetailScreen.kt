package com.github.tvbox.kt.ui.compose

import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt

/** 剧集 UI 快照(从 VodInfo 的可变列表拷贝,保证 Compose 重组可靠)。 */
data class DetailSeriesUi(val name: String, val selected: Boolean)
data class DetailFlagUi(val name: String, val selected: Boolean)

/** 详情页整体 UI 快照,业务侧每次刷新构造新对象赋值,驱动重组。 */
data class DetailUiSnapshot(
    val title: String = "",
    val site: String = "",
    val year: String = "",
    val area: String = "",
    val lang: String = "",
    val type: String = "",
    val actor: String = "",
    val director: String = "",
    val playUrl: String = "",
    val des: String = "",
    val collectText: String = "加入收藏",
    val sortText: String = "正序",
    val playText: String = "立即播放",
    val posterUrl: String = "",
    val posterName: String = "",
    val hasPlayData: Boolean = false,
    val showPreview: Boolean = true,
    val fullScreen: Boolean = false,
    val flags: List<DetailFlagUi> = emptyList(),
    val series: List<DetailSeriesUi> = emptyList(),
    val groups: List<String> = emptyList(),
    val selectedGroup: Int = 0,
    val showGroups: Boolean = false,
    val qualities: List<String> = emptyList(),
    val selectedQuality: Int = 0,
    val showQualities: Boolean = false,
    val columns: Int = 6,
    val selectedFlag: Int = 0
)

/** 主动滚动请求,token 递增确保相同 index 也能再次触发。 */
data class DetailScrollTarget(val index: Int = -1, val token: Long = 0L, val focus: Boolean = false)

/**
 * 详情页 Compose 界面:信息区 + 线路/分组/清晰度 + 剧集网格。
 * 播放器浮层(previewPlayer/previewPlayerBlock)仍为原生 View,覆盖在本 Composable 之上。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(
    state: DetailUiSnapshot,
    seriesScroll: DetailScrollTarget,
    flagScroll: DetailScrollTarget,
    flagFocusRequester: FocusRequester,
    seriesFocusRequester: FocusRequester,
    playFocusRequester: FocusRequester,
    bindPoster: (ImageView, String, String) -> Unit,
    onPreviewBounds: (Int, Int, Int, Int) -> Unit,
    onPreviewClipTop: (Int) -> Unit,
    onPlay: () -> Unit,
    onQuickSearch: () -> Unit,
    onDesc: () -> Unit,
    onCollect: () -> Unit,
    onChangeSource: () -> Unit,
    onPlayUrlClick: () -> Unit,
    onSort: () -> Unit,
    onFlagSelected: (Int) -> Unit,
    onSeriesSelected: (Int) -> Unit,
    onGroupSelected: (Int) -> Unit,
    onQualitySelected: (Int) -> Unit
) {
    val metrics = LocalTvLayoutMetrics.current
    val infoHeight = if (metrics.compactHeight) {
        200.dp
    } else {
        (metrics.height * 0.40f).coerceIn(220.dp, 320.dp)
    }
    val posterWidth = (metrics.width * 0.28f).coerceIn(200.dp, 400.dp)
    val chipHeight = if (metrics.compactHeight) 40.dp else TvSpec.ChipHeight
    val pagePadding = PaddingValues(
        start = metrics.horizontalGutter,
        end = metrics.horizontalGutter,
        top = metrics.verticalGutter,
        bottom = metrics.verticalGutter
    )

    if (!state.hasPlayData) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvColors.ScreenBg)
                .padding(pagePadding),
            contentAlignment = Alignment.Center
        ) {
            EmptyPlaylist()
        }
        return
    }

    val columns = state.columns.coerceIn(2, 8)
    val seriesRowCount = (state.series.size + columns - 1) / columns
    val hasFilters = state.flags.isNotEmpty() ||
        (state.showGroups && state.groups.isNotEmpty()) ||
        (state.showQualities && state.qualities.isNotEmpty())
    val seriesHeaderCount = if (hasFilters) 2 else 1
    val filterRowCount = (if (state.flags.isNotEmpty()) 1 else 0) +
        (if (state.showGroups && state.groups.isNotEmpty()) 1 else 0) +
        (if (state.showQualities && state.qualities.isNotEmpty()) 1 else 0)
    val filterHeight = if (hasFilters) {
        chipHeight * filterRowCount + metrics.contentGap * (filterRowCount - 1).coerceAtLeast(0) + 8.dp
    } else {
        0.dp
    }
    val filterHeightPx = with(LocalDensity.current) { filterHeight.toPx().toInt() }
    val pagePaddingTopPx = with(LocalDensity.current) { metrics.verticalGutter.toPx().toInt() }
    val selectedSeriesIndex = state.series.indexOfFirst { it.selected }.coerceAtLeast(0)
    val seriesFocusIndex = if (seriesScroll.focus) {
        seriesScroll.index.coerceIn(0, (state.series.size - 1).coerceAtLeast(0))
    } else {
        selectedSeriesIndex
    }
    val listState = rememberLazyListState()

    LaunchedEffect(hasFilters) {
        if (!hasFilters) onPreviewClipTop(0)
    }

    LaunchedEffect(state.hasPlayData, state.showPreview, state.fullScreen) {
        if (state.hasPlayData && !state.showPreview && !state.fullScreen) {
            try {
                playFocusRequester.requestFocus()
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(seriesScroll.token, columns, seriesHeaderCount, seriesRowCount) {
        if (seriesScroll.index >= 0 && seriesRowCount > 0) {
            val row = (seriesScroll.index / columns).coerceIn(0, seriesRowCount - 1)
            try {
                listState.animateScrollToItem(seriesHeaderCount + row, scrollOffset = -filterHeightPx)
                if (seriesScroll.focus && seriesScroll.index in state.series.indices) {
                    seriesFocusRequester.requestFocus()
                }
            } catch (_: Throwable) {
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.ScreenBg),
        contentPadding = pagePadding,
        verticalArrangement = Arrangement.spacedBy(metrics.contentGap),
        userScrollEnabled = !state.fullScreen
    ) {
        item(key = "detail-info") {
            // 信息区高度必须由内容撑开:此前用固定 height(infoHeight) + 子项 fillMaxHeight(),
            // 标题/来源/地址(48dp)/简介/演职员/按钮合计约 320dp 远超 infoHeight≈247dp,
            // 导致展开简介多出的行被裁(看似"展开无变化")、底部操作按钮被挤出(显示不全)。
            // 改为外层自适应高度,海报单独固定 infoHeight 保证预览浮层 bounds 稳定。
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // 海报固定高度(不再 fillMaxHeight,否则外层 wrap 时会塌陷),原生预览播放器覆盖其上。
                Box(
                    modifier = Modifier
                        .width(posterWidth)
                        .height(infoHeight)
                        .clip(RoundedCornerShape(TvSpec.CornerCard))
                        .background(TvColors.PanelIdle, RoundedCornerShape(TvSpec.CornerCard))
                        .onGloballyPositioned { coordinates ->
                            val position = coordinates.positionInRoot()
                            val left = position.x.roundToInt()
                            val top = position.y.roundToInt()
                            onPreviewBounds(
                                left,
                                top,
                                left + coordinates.size.width,
                                top + coordinates.size.height
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.CENTER_CROP
                            }
                        },
                        update = { iv -> bindPoster(iv, state.posterUrl, state.posterName) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 文字信息 + 按钮
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = metrics.contentGap + 8.dp),
                    verticalArrangement = Arrangement.Top
                ) {
                    Text(
                        text = state.title,
                        color = Color.White,
                        fontSize = TvSpec.Title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    InfoLine(state.site, state.year, state.area, state.lang, state.type)
                    // 来源信息行之后依次是地址、简介、演职员，与移动端详情页顺序一致。
                    // 播放地址:去掉 tvPointerClickable(避免触屏双触发),Button.onClick 已覆盖
                    // 遥控器 OK 与触屏。Miuix Button 内容区固定 Arrangement.Center,必须给 Text
                    // weight(1f) 占满内容行,否则长地址居中后起点右移,与"来源/简介"左对齐错位。
                    Button(
                        onClick = onPlayUrlClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        cornerRadius = TvSpec.CornerSm,
                        minWidth = 0.dp,
                        colors = ButtonColors(
                            color = Color.Transparent,
                            disabledColor = Color.Transparent,
                            contentColor = TvColors.ValueText,
                            disabledContentColor = MiuixTheme.colorScheme.disabledOnSurface,
                        ),
                        insideMargin = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = state.playUrl,
                            style = MiuixTheme.textStyles.footnote2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (state.des.isNotBlank()) {
                        // 简介可点击展开/收起：Miuix Button 的 clickable 已同时支持遥控器 OK
                        // 与触屏点击。切勿再叠加 tvPointerClickable——触屏下两者各触发一次,
                        // toggle 连切两次相互抵消,表现为"展开/收起毫无变化"。
                        var descExpanded by remember { mutableStateOf(false) }
                        val collapsedLines = if (metrics.compactHeight) 1 else 3
                        Button(
                            onClick = { descExpanded = !descExpanded },
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = TvSpec.CornerSm,
                            minWidth = 0.dp,
                            colors = ButtonColors(
                                color = Color.Transparent,
                                disabledColor = Color.Transparent,
                                contentColor = TvColors.HintText,
                                disabledContentColor = TvColors.HintText,
                            ),
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = state.des,
                                    color = TvColors.HintText,
                                    fontSize = TvSpec.Value,
                                    maxLines = if (descExpanded) Int.MAX_VALUE else collapsedLines,
                                    overflow = if (descExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                                    lineHeight = if (metrics.compactHeight) 20.sp else 24.sp
                                )
                                Text(
                                    text = if (descExpanded) "收起" else "展开",
                                    color = MiuixTheme.colorScheme.primary,
                                    fontSize = TvSpec.Value,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                    if (!metrics.compactHeight && metrics.height >= 600.dp) {
                        InfoText(state.actor)
                        InfoText(state.director)
                    }
                    ActionButtons(
                        playText = state.playText,
                        collectText = state.collectText,
                        playFocusRequester = playFocusRequester,
                        onPlay = onPlay,
                        onQuickSearch = onQuickSearch,
                        onDesc = onDesc,
                        onCollect = onCollect,
                        onChangeSource = onChangeSource,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }

        if (hasFilters) {
            stickyHeader(key = "detail-filters") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TvColors.ScreenBg)
                        .padding(vertical = 4.dp)
                        .onGloballyPositioned { coordinates ->
                            val top = coordinates.positionInRoot().y.roundToInt()
                            val bottom = top + coordinates.size.height
                            onPreviewClipTop(if (top <= pagePaddingTopPx + 1) bottom else 0)
                        },
                    verticalArrangement = Arrangement.spacedBy(metrics.contentGap)
                ) {
                    if (state.flags.isNotEmpty()) {
                        val flagListState = rememberLazyListState()
                        LaunchedEffect(flagScroll.token) {
                            if (flagScroll.index >= 0) {
                                try {
                                    flagListState.scrollToItem(flagScroll.index)
                                } catch (_: Throwable) {
                                }
                            }
                        }
                        LazyRow(
                            state = flagListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chipHeight),
                            // 大屏上线路 chip 之间留出更舒展的间距。
                            horizontalArrangement = Arrangement.spacedBy(TvSpec.SpaceXl)
                        ) {
                            repeat(state.flags.size) { index ->
                                item(key = "flag-$index") {
                                    val flag = state.flags[index]
                                    FlagChip(
                                        text = flag.name,
                                        selected = flag.selected,
                                        onFocus = { onFlagSelected(index) },
                                        onClick = { onFlagSelected(index) },
                                        focusRequester = if (index == 0) flagFocusRequester else null
                                    )
                                }
                            }
                        }
                    }

                    if (state.showGroups && state.groups.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chipHeight),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FocusChip(
                                text = state.sortText,
                                selected = false,
                                onClick = onSort,
                                modifier = Modifier
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            val groupListState = rememberLazyListState()
                            LazyRow(
                                state = groupListState,
                                    modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(TvSpec.SpaceMd)
                            ) {
                                repeat(state.groups.size) { index ->
                                    item(key = "group-$index") {
                                        FlagChip(
                                            text = state.groups[index],
                                            selected = index == state.selectedGroup,
                                            onFocus = { onGroupSelected(index) },
                                            onClick = { onGroupSelected(index) },
                                            focusRequester = null
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.showQualities && state.qualities.isNotEmpty()) {
                        val qualityListState = rememberLazyListState()
                        LazyRow(
                            state = qualityListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chipHeight),
                            horizontalArrangement = Arrangement.spacedBy(TvSpec.SpaceMd)
                        ) {
                            repeat(state.qualities.size) { index ->
                                item(key = "quality-$index") {
                                    FlagChip(
                                        text = state.qualities[index],
                                        selected = index == state.selectedQuality,
                                        onFocus = { onQualitySelected(index) },
                                        onClick = { onQualitySelected(index) },
                                        focusRequester = null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        repeat(seriesRowCount) { row ->
            item(key = "detail-series-row-$row", contentType = "series-row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TvSpec.SpaceMd)
                ) {
                    repeat(columns) { column ->
                        val index = row * columns + column
                        if (index < state.series.size) {
                            val series = state.series[index]
                            SeriesCell(
                                text = series.name,
                                selected = series.selected,
                                onClick = { onSeriesSelected(index) },
                                focusRequester = if (index == seriesFocusIndex) seriesFocusRequester else null,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(site: String, year: String, area: String, lang: String, type: String) {
    Row(
        modifier = Modifier.padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        InfoSegment(site)
        InfoSegment(year)
        InfoSegment(area)
        InfoSegment(lang)
        InfoSegment(type)
    }
}

@Composable
private fun RowScope.InfoSegment(text: String) {
    if (text.isBlank()) return
    Text(
        text = text,
        color = TvColors.HintText,
        fontSize = TvSpec.Value,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false)
    )
}

@Composable
private fun InfoText(text: String) {
    if (text.isBlank()) return
    Text(
        text = text,
        color = TvColors.HintText,
        fontSize = TvSpec.Value,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun ActionButtons(
    playText: String,
    collectText: String,
    playFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onQuickSearch: () -> Unit,
    onDesc: () -> Unit,
    onCollect: () -> Unit,
    onChangeSource: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = LocalTvLayoutMetrics.current
    // 仅 4 个固定按钮,用 Row 即可;LazyRow 在自适应高度容器里测量不可预测,
    // 且信息区已由外层撑开,不再需要懒加载。
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TvSpec.SpaceSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvActionButton(
            text = playText,
            onClick = onPlay,
            emphasized = true,
            modifier = Modifier
                .width(if (metrics.compactHeight) 144.dp else 176.dp)
                .focusRequester(playFocusRequester)
        )
        TvActionButton("快速搜索", onQuickSearch)
        // 简介已在详情信息区展示,这里不再重复放"简介"按钮。
        TvActionButton(collectText, onCollect)
        TvActionButton("切源", onChangeSource)
    }
}

@Composable
private fun FocusChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TvFilterChip(
        text = text,
        selected = selected,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun FlagChip(
    text: String,
    selected: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    focusRequester: FocusRequester?
) {
    TvFilterChip(
        text = text,
        selected = selected,
        onFocus = onFocus,
        focusRequester = focusRequester,
        onClick = onClick
    )
}

@Composable
private fun SeriesCell(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
    modifier: Modifier = Modifier
) {
    TvFilterChip(
        text = text,
        selected = selected,
        focusRequester = focusRequester,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun EmptyPlaylist() {
    TvEmptyState(
        title = "暂无播放数据",
        message = "请切换线路或返回重试",
        modifier = Modifier.fillMaxSize()
    )
}
