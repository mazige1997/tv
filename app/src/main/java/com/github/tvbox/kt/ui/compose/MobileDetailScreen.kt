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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import com.github.tvbox.kt.ui.miuix.Button
import com.github.tvbox.kt.ui.miuix.FilterChip
import com.github.tvbox.kt.ui.miuix.Icon
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.OutlinedButton
import com.github.tvbox.kt.ui.miuix.Slider
import com.github.tvbox.kt.ui.miuix.Surface
import com.github.tvbox.kt.ui.miuix.Text
import com.github.tvbox.kt.ui.miuix.TextButton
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
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        )
        return
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val posterHeight = (maxWidth * 9f / 16f).coerceIn(180.dp, 320.dp)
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(posterHeight)
                            .clip(RoundedCornerShape(TvSpec.CornerLg))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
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
                            targetWidth = this@BoxWithConstraints.maxWidth,
                            targetHeight = posterHeight
                        )
                    }
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metadata = listOf(state.site, state.year, state.area, state.lang, state.type)
                        .filter { it.isNotBlank() }
                        .joinToString("  ·  ")
                    if (metadata.isNotBlank()) {
                        Text(
                            text = metadata,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onPlay, modifier = Modifier.weight(1f)) {
                            Text(state.playText)
                        }
                        OutlinedButton(onClick = onCollect, modifier = Modifier.weight(1f)) {
                            Text(state.collectText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "quick") { TextButton(onClick = onQuickSearch) { Text("聚合搜索") } }
                        item(key = "desc") { TextButton(onClick = onDesc) { Text("简介") } }
                        item(key = "source") { TextButton(onClick = onChangeSource) { Text("换源") } }
                    }
                    if (state.playUrl.isNotBlank()) {
                        TextButton(onClick = onPlayUrlClick) {
                            Text(
                                text = state.playUrl,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    val credits = listOf(
                        state.actor.takeIf { it.isNotBlank() }?.let { "演员：$it" },
                        state.director.takeIf { it.isNotBlank() }?.let { "导演：$it" }
                    ).filterNotNull().joinToString("\n")
                    if (credits.isNotBlank()) {
                        Text(
                            text = credits,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.des.isNotBlank()) {
                        // 长简介默认收起,可展开/收起,避免被硬截断丢失内容。
                        var descExpanded by remember { mutableStateOf(false) }
                        Column {
                            Text(
                                text = state.des,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (descExpanded) Int.MAX_VALUE else 5,
                                overflow = TextOverflow.Ellipsis
                            )
                            // 超过一屏简介才提供展开入口,短简介不显示多余按钮。
                            if (state.des.length > 80 || state.des.contains('\n')) {
                                TextButton(onClick = { descExpanded = !descExpanded }) {
                                    Text(if (descExpanded) "收起" else "展开全部")
                                }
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
                            .background(MaterialTheme.colorScheme.background)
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
                                    FilterChip(
                                        selected = flag.selected,
                                        onClick = { onFlagSelected(index) },
                                        label = { Text(flag.name) }
                                    )
                                }
                            }
                        }
                        if (state.showGroups && state.groups.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // 排序入口已统一移到选集工具栏,这里只保留分组筛选。
                                itemsIndexed(state.groups, key = { index, group -> "$group\u0001$index" }) { index, group ->
                                    FilterChip(
                                        selected = index == state.selectedGroup,
                                        onClick = { onGroupSelected(index) },
                                        label = { Text(group) }
                                    )
                                }
                            }
                        }
                        if (state.showQualities && state.qualities.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(state.qualities, key = { index, quality -> "$quality\u0001$index" }) { index, quality ->
                                    FilterChip(
                                        selected = index == state.selectedQuality,
                                        onClick = { onQualitySelected(index) },
                                        label = { Text(quality) }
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
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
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
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (series.selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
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
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (showSlider) {
                Text(
                    text = series[previewIdx].name,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "共${series.size}集",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            FilterChip(
                selected = isReverse,
                onClick = onSort,
                label = { Text(sortText) },
                leadingIcon = {
                    Icon(
                        imageVector = if (isReverse) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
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
