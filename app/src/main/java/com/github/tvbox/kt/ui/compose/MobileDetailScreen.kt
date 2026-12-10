package com.github.tvbox.kt.ui.compose

import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.util.PlatformInput
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdaptiveDetailScreen(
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
    if (PlatformInput.isTv) {
        DetailScreen(
            state = state,
            seriesScroll = seriesScroll,
            flagScroll = flagScroll,
            flagFocusRequester = flagFocusRequester,
            seriesFocusRequester = seriesFocusRequester,
            playFocusRequester = playFocusRequester,
            bindPoster = bindPoster,
            onPreviewBounds = onPreviewBounds,
            onPreviewClipTop = onPreviewClipTop,
            onPlay = onPlay,
            onQuickSearch = onQuickSearch,
            onDesc = onDesc,
            onCollect = onCollect,
            onChangeSource = onChangeSource,
            onPlayUrlClick = onPlayUrlClick,
            onSort = onSort,
            onFlagSelected = onFlagSelected,
            onSeriesSelected = onSeriesSelected,
            onGroupSelected = onGroupSelected,
            onQualitySelected = onQualitySelected
        )
    } else {
        MobileDetailScreen(
            state = state,
            seriesScroll = seriesScroll,
            flagScroll = flagScroll,
            onPreviewBounds = onPreviewBounds,
            onPreviewClipTop = onPreviewClipTop,
            onPlay = onPlay,
            onQuickSearch = onQuickSearch,
            onDesc = onDesc,
            onCollect = onCollect,
            onChangeSource = onChangeSource,
            onPlayUrlClick = onPlayUrlClick,
            onSort = onSort,
            onFlagSelected = onFlagSelected,
            onSeriesSelected = onSeriesSelected,
            onGroupSelected = onGroupSelected,
            onQualitySelected = onQualitySelected
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MobileDetailScreen(
    state: DetailUiSnapshot,
    seriesScroll: DetailScrollTarget,
    flagScroll: DetailScrollTarget,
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
    if (!state.hasPlayData) {
        MobileEmptyState(
            title = "暂无可播放内容",
            message = "请切换线路或数据源后重试",
            modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)
        )
        return
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)) {
        // Miuix 浅色配色中 background/surfaceContainer/surfaceVariant 均为纯白,卡片会与背景糊成一片。
        // 统一用 surfaceContainerHigh(浅灰) 作卡片底 + 对应前景,让分区清晰浮现。
        val cardColors = CardColors(
            color = MiuixTheme.colorScheme.surfaceContainerHigh,
            contentColor = MiuixTheme.colorScheme.onSurfaceContainerHigh,
        )
        // 竖版海报宽度：受 Root 作用域 maxWidth 约束,提前算好避免深层 lambda 访问 BoxWithConstraintsScope。
        val posterW = (maxWidth * 0.28f).coerceIn(96.dp, 160.dp)
        val columns = when {
            maxWidth < 520.dp -> 3
            maxWidth < 840.dp -> 4
            else -> state.columns.coerceIn(5, 8)
        }
        val hasFilters = state.flags.isNotEmpty() ||
            (state.showGroups && state.groups.isNotEmpty()) ||
            (state.showQualities && state.qualities.isNotEmpty())
        // 选集工具栏:>= 2 集即显示(提供正序/倒序快捷切换);>= 30 集时附带拖动定位
        // 滑块。header 计数随之 +1,保证定位滚动不错位。
        val showToolbar = state.series.size >= 2
        val showSlider = state.series.size >= 30
        val seriesHeaderCount = 1 + (if (hasFilters) 1 else 0) + (if (showToolbar) 1 else 0)
        val seriesRowCount = (state.series.size + columns - 1) / columns
        val listState = rememberLazyListState()
        val flagListState = rememberLazyListState()
        val pageTopPx = with(LocalDensity.current) { 12.dp.toPx().roundToInt() }

        LaunchedEffect(hasFilters) {
            if (!hasFilters) onPreviewClipTop(0)
        }
        LaunchedEffect(flagScroll.token) {
            if (flagScroll.index >= 0) {
                runCatching { flagListState.scrollToItem(flagScroll.index) }
            }
        }
        LaunchedEffect(seriesScroll.token, columns, seriesHeaderCount, seriesRowCount) {
            if (seriesScroll.index >= 0 && seriesRowCount > 0) {
                val row = (seriesScroll.index / columns).coerceIn(0, seriesRowCount - 1)
                runCatching { listState.animateScrollToItem(seriesHeaderCount + row) }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            userScrollEnabled = !state.fullScreen
        ) {
            item(key = "detail-header") {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpace.cardGap())) {
                    // Hero 卡片：竖版海报(2:3) + 标题信息并排。海报不再被 CENTER_CROP 成横条,
                    // 竖版素材可完整显示片名/主演,标题字号提升为页面级,信息聚到海报右侧。
                    Card(modifier = Modifier.fillMaxWidth(), colors = cardColors) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(posterW)
                                    .height(posterW * 3f / 2f)
                                    .clip(RoundedCornerShape(TvSpec.CornerMd))
                                    .background(MiuixTheme.colorScheme.surfaceVariant)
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
                                    }
                            ) {
                                MobilePosterImage(
                                    name = state.posterName,
                                    pic = state.posterUrl,
                                    modifier = Modifier.fillMaxSize(),
                                    targetWidth = posterW,
                                    targetHeight = posterW * 3f / 2f
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = state.title,
                                    style = AppType.pageTitle(),
                                    color = MiuixTheme.colorScheme.onBackground,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                // 来源单独放到详情信息卡片首行，简介紧跟其下；这里只保留其它元信息。
                                val metadata = listOf(state.year, state.area, state.lang, state.type)
                                    .filter { it.isNotBlank() }
                                    .joinToString("  ·  ")
                                if (metadata.isNotBlank()) {
                                    Text(
                                        text = metadata,
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    // 操作卡片：主操作独占整行,次操作收敛为一排小 chip,
                    // 避免"立即播放/加入收藏"等宽大按钮左右拉扯、留白失衡。
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                        colors = cardColors,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppButton(
                                text = state.playText,
                                onClick = onPlay,
                                modifier = Modifier.fillMaxWidth(),
                                primary = true,
                            )
                            Row(modifier = Modifier.fillMaxWidth()) {
                                AppTextButton(text = "搜索", onClick = onQuickSearch, modifier = Modifier.weight(1f))
                                AppTextButton(text = "简介", onClick = onDesc, modifier = Modifier.weight(1f))
                                AppTextButton(text = "换源", onClick = onChangeSource, modifier = Modifier.weight(1f))
                                AppTextButton(
                                    text = if (state.collectText.contains("已")) "已收藏" else "收藏",
                                    onClick = onCollect,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    // 详情信息卡片：来源 + 地址(可复制) + 简介(可折叠) + 演职员，统一收进 Card 分层。
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                        colors = cardColors,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val sourceText = state.site.removePrefix("来源：").trim()
                            if (sourceText.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "来源",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.size(width = 12.dp, height = 1.dp))
                                    Text(
                                        text = sourceText,
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (state.playUrl.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvPointerClickable(onClick = onPlayUrlClick),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "地址",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.size(width = 12.dp, height = 1.dp))
                                    Text(
                                        text = state.playUrl.removePrefix("播放地址："),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.size(width = 12.dp, height = 1.dp))
                                    Text(
                                        text = "复制",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (state.des.isNotBlank()) {
                                // 简介默认全部折叠：折叠态只显示单行摘要,点整行展开全文,再点收起。
                                var descExpanded by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvPointerClickable(onClick = { descExpanded = !descExpanded }),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "简介",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.size(width = 12.dp, height = 1.dp))
                                    Text(
                                        text = state.des.removePrefix("内容简介："),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = if (descExpanded) Int.MAX_VALUE else 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.size(width = 8.dp, height = 1.dp))
                                    Text(
                                        text = if (descExpanded) "收起" else "展开",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                            val credits = listOf(
                                state.actor.takeIf { it.isNotBlank() }?.let { "演员 $it" },
                                state.director.takeIf { it.isNotBlank() }?.let { "导演 $it" }
                            ).filterNotNull().joinToString("  ·  ")
                            if (credits.isNotBlank()) {
                                Text(
                                    text = credits,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                        }
                    }
                }
            }

            if (hasFilters) {
                stickyHeader(key = "detail-filters") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MiuixTheme.colorScheme.background)
                            .padding(vertical = 4.dp)
                            .onGloballyPositioned { coordinates ->
                                val top = coordinates.positionInRoot().y.roundToInt()
                                val bottom = top + coordinates.size.height
                                onPreviewClipTop(if (top <= pageTopPx + 1) bottom else 0)
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.flags.isNotEmpty()) {
                            LazyRow(
                                state = flagListState,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(state.flags, key = { index, flag -> "${flag.name}\u0001$index" }) { index, flag ->
                                    AppChip(
                                        text = flag.name,
                                        selected = flag.selected,
                                        onClick = { onFlagSelected(index) },
                                    )
                                }
                            }
                        }
                        if (state.showGroups && state.groups.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // 排序入口已统一移到选集工具栏,这里只保留分组筛选。
                                itemsIndexed(state.groups, key = { index, group -> "$group\u0001$index" }) { index, group ->
                                    AppChip(
                                        text = group,
                                        selected = index == state.selectedGroup,
                                        onClick = { onGroupSelected(index) },
                                    )
                                }
                            }
                        }
                        if (state.showQualities && state.qualities.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(state.qualities, key = { index, quality -> "$quality\u0001$index" }) { index, quality ->
                                    AppChip(
                                        text = quality,
                                        selected = index == state.selectedQuality,
                                        onClick = { onQualitySelected(index) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showToolbar) {
                item(key = "series-locator", contentType = "series-locator") {
                    SeriesToolbarBar(
                        series = state.series,
                        sortText = state.sortText,
                        onSort = onSort,
                        showSlider = showSlider,
                        headerCount = seriesHeaderCount,
                        listState = listState,
                        columns = columns
                    )
                }
            }

            items(count = seriesRowCount, key = { row -> "series-$row" }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(columns) { column ->
                        val index = row * columns + column
                        if (index < state.series.size) {
                            val series = state.series[index]
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (series.selected) {
                                    MiuixTheme.colorScheme.primaryContainer
                                } else {
                                    MiuixTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(role = Role.Button, onClick = { onSeriesSelected(index) })
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = series.name,
                                        style = MiuixTheme.textStyles.button,
                                        color = if (series.selected) {
                                            MiuixTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 选集工具栏(集数 >= 2 显示):标题 + 正序/倒序切换;集数 >= 30 时附带拖动定位滑块。
 *
 * 排序切换直接复用业务侧 onSort(翻转列表并回写 sortText),chip 带方向图标
 * 一眼可辨当前顺序。定位滑块交互对齐主流视频 App 的浏览定位:拖动实时预览目标
 * 集名,松手平滑滚动到该集所在行;只改变视口位置,不触发切集/换源。
 */
@Composable
private fun SeriesToolbarBar(
    series: List<DetailSeriesUi>,
    sortText: String,
    onSort: () -> Unit,
    showSlider: Boolean,
    headerCount: Int,
    listState: LazyListState,
    columns: Int
) {
    if (series.isEmpty()) return
    val scope = rememberCoroutineScope()
    val isReverse = sortText.contains("倒序")
    val maxIdx = series.size - 1
    val selectedIdx = series.indexOfFirst { it.selected }.coerceAtLeast(0)
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(selectedIdx.toFloat()) }
    // 切换线路/分组/排序导致列表重建时,滑块回到当前播放集。
    LaunchedEffect(series) { dragPosition = selectedIdx.toFloat() }
    val previewIdx = (if (dragging) dragPosition else selectedIdx.toFloat())
        .roundToInt()
        .coerceIn(0, maxIdx)

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "选集",
                style = AppType.sectionTitle(),
                color = MiuixTheme.colorScheme.onBackground
            )
            if (showSlider) {
                Text(
                    text = series[previewIdx].name,
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (dragging) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "共${series.size}集",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1
                )
            }
            AppChip(
                text = sortText,
                selected = isReverse,
                onClick = onSort,
            )
        }
        if (showSlider) {
            Slider(
                value = previewIdx.toFloat(),
                onValueChange = {
                    dragging = true
                    dragPosition = it
                },
                onValueChangeFinished = {
                    dragging = false
                    val targetRow = dragPosition.roundToInt().coerceIn(0, maxIdx) / columns
                    scope.launch {
                        runCatching { listState.animateScrollToItem(headerCount + targetRow) }
                    }
                },
                valueRange = 0f..maxIdx.toFloat(),
                steps = if (maxIdx <= 1) 0 else maxIdx - 1
            )
        }
    }
}
