package com.github.tvbox.kt.ui.compose

import android.util.DisplayMetrics
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text
import com.github.tvbox.kt.bean.Movie
import com.github.tvbox.kt.util.PlatformInput

private data class HomeEntry(
    val key: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val HomeEntries = listOf(
    HomeEntry("live", "直播", Icons.Rounded.LiveTv),
    HomeEntry("search", "搜索", Icons.Rounded.Search),
    HomeEntry("setting", "设置", Icons.Rounded.Settings),
    HomeEntry("history", "历史", Icons.Rounded.History),
    HomeEntry("push", "推送", Icons.Rounded.Send),
    HomeEntry("favorite", "收藏", Icons.Rounded.FavoriteBorder),
    HomeEntry("transfer", "传输", Icons.Rounded.SwapHoriz)
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    ui: HomeUiSnapshot,
    gridPage: HomeGridPageState?,
    userPage: HomeUserPageState,
    showUserPage: Boolean,
    clock: State<String>,
    onTabFocus: (Int) -> Unit,
    onTabClick: (Int) -> Unit,
    onTabUp: () -> Unit,
    onSiteClick: () -> Unit,
    onSiteLongClick: () -> Unit,
    onGridItemClick: (Movie.Video) -> Unit,
    onGridItemLongClick: (Movie.Video) -> Unit,
    onLoadMore: () -> Unit,
    onEntryClick: (String) -> Unit,
    onHotItemClick: (Movie.Video) -> Unit,
    onHotItemLongClick: (Movie.Video) -> Unit
) {
    val view = LocalView.current
    val currentDensity = LocalDensity.current
    // 用显示器真实密度计算 dp 尺寸，避免部分设备 density 与 Compose 不一致导致卡片尺寸偏差。
    val displayDensity = remember(view, currentDensity.density) {
        val metrics = DisplayMetrics()
        view.display?.getRealMetrics(metrics)
        metrics.density.takeIf { it > 0f } ?: currentDensity.density
    }
    CompositionLocalProvider(
        LocalDensity provides Density(displayDensity, currentDensity.fontScale)
    ) {
        TvAdaptiveLayout { metrics ->
            val useSideActions = showUserPage &&
                metrics.width >= 720.dp &&
                metrics.height >= 360.dp &&
                metrics.width / metrics.height >= 1.9f
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.background)
            ) {
                key("home-status") {
                    if (!ui.topHidden) {
                        TvHomeStatusBar(
                            siteName = ui.siteName,
                            clock = clock,
                            onSiteClick = onSiteClick,
                            onSiteLongClick = onSiteLongClick
                        )
                    }
                }
                key("home-categories") {
                    if (ui.topHidden) {
                        Spacer(modifier = Modifier.height(metrics.verticalGutter))
                    }
                    TvCategoryBar(
                        tabs = ui.tabs,
                        selected = ui.selected,
                        focusToken = ui.tabFocusToken,
                        onTabFocus = onTabFocus,
                        onTabClick = onTabClick,
                        onTabUp = onTabUp
                    )
                }
                key("home-actions") {
                    if (showUserPage && !useSideActions) {
                        QuickActionBar(onEntryClick = onEntryClick)
                    }
                }
                key("home-content") {
                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            showUserPage -> key("user-home") {
                                if (useSideActions) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = metrics.horizontalGutter)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        ) {
                                            UserHomePage(
                                                page = userPage,
                                                metrics = metrics,
                                                sideLayout = true,
                                                onItemClick = onHotItemClick,
                                                onItemLongClick = onHotItemLongClick,
                                                onRefresh = onTabUp
                                            )
                                        }
                                        QuickActionPanel(onEntryClick = onEntryClick)
                                    }
                                } else {
                                    UserHomePage(
                                        page = userPage,
                                        metrics = metrics,
                                        onItemClick = onHotItemClick,
                                        onItemLongClick = onHotItemLongClick,
                                        onRefresh = onTabUp
                                    )
                                }
                            }

                            gridPage != null -> key(gridPage) {
                                GridHomePage(
                                    page = gridPage,
                                    metrics = metrics,
                                    screenLoading = ui.screenLoading,
                                    onItemClick = onGridItemClick,
                                    onItemLongClick = onGridItemLongClick,
                                    onLoadMore = onLoadMore,
                                    onRefresh = onTabUp
                                )
                            }

                            else -> key("home-empty") {
                                TvEmptyState(
                                    title = "尚未配置影视源",
                                    message = "请进入设置配置订阅后使用",
                                    actionText = "打开设置",
                                    onAction = { onEntryClick("setting") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun QuickActionBar(onEntryClick: (String) -> Unit) {
    val metrics = LocalTvLayoutMetrics.current
    // 7 个入口在窄窗口(如 MuMu 小窗)一行 SpaceEvenly 会溢出被裁,只剩"直播/搜索"两个可见。
    // 按可用宽度与单个卡片宽度动态决定每行数量,分行后每行仍 SpaceEvenly 均匀分布,
    // 保证任意宽度下所有入口完整可见;宽屏仍是一行 7 个。
    val actionWidth = if (metrics.showActionLabels) 76.dp else 52.dp
    val availableWidth = (metrics.width - metrics.horizontalGutter * 2).coerceAtLeast(120.dp)
    val perRow = (availableWidth / (actionWidth + 8.dp)).toInt().coerceIn(2, HomeEntries.size)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.55f))
            .padding(metrics.contentPadding)
            .focusRestorer()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(if (metrics.compactHeight) 2.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HomeEntries.chunked(perRow).forEachIndexed { rowIndex, rowEntries ->
            key("quick-action-row-$rowIndex") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowEntries.forEach { entry ->
                        key(entry.key) {
                            TvQuickAction(
                                icon = entry.icon,
                                label = entry.label,
                                onClick = { onEntryClick(entry.key) }
                            )
                        }
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(if (metrics.compactHeight) 4.dp else 8.dp))
}

@Composable
private fun QuickActionPanel(onEntryClick: (String) -> Unit) {
    Column(
        modifier = Modifier
            .width(184.dp)
            .fillMaxHeight()
            .background(
                MiuixTheme.colorScheme.surface.copy(alpha = 0.38f),
                RoundedCornerShape(16.dp)
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HomeEntries.chunked(2).forEachIndexed { index, rowEntries ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowEntries.forEach { entry ->
                    key(entry.key) {
                        TvQuickAction(
                            icon = entry.icon,
                            label = entry.label,
                            onClick = { onEntryClick(entry.key) }
                        )
                    }
                }
                if (rowEntries.size == 1) {
                    Spacer(modifier = Modifier.width(72.dp))
                }
            }
            if (index < HomeEntries.lastIndex / 2) {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun UserHomePage(
    page: HomeUserPageState,
    metrics: TvLayoutMetrics,
    onItemClick: (Movie.Video) -> Unit,
    onItemLongClick: (Movie.Video) -> Unit,
    onRefresh: () -> Unit,
    sideLayout: Boolean = false
) {
    val videos = page.videos
    if (videos.isEmpty()) {
        TvEmptyState(
            title = "暂无推荐内容",
            message = "可刷新推荐，或进入设置切换影视源",
            actionText = "刷新",
            onAction = onRefresh
        )
        return
    }
    val sectionTitle = page.tvRate.ifBlank { "热门推荐" }
    val horizontalPadding = if (sideLayout) 0.dp else metrics.horizontalGutter
    val availableWidth = if (sideLayout) {
        (metrics.width - metrics.horizontalGutter * 2 - 184.dp).coerceAtLeast(240.dp)
    } else {
        metrics.width - metrics.horizontalGutter * 2
    }
    val columns = if (sideLayout) {
        ((availableWidth + metrics.contentGap) / (metrics.cardWidth + metrics.contentGap))
            .toInt()
            .coerceIn(2, 6)
    } else {
        metrics.gridColumns
    }
    val cardWidth = if (sideLayout) {
        ((availableWidth - metrics.contentGap * (columns - 1)) / columns)
            .coerceIn(96.dp, 168.dp)
    } else {
        metrics.cardWidth
    }
    if (page.useGridStyle || page.deleteMode) {
        val content = if (page.deleteMode) videos else videos.drop(1)
        val contentKeys = rememberVideoKeys(videos, if (page.deleteMode) 0 else 1)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = page.gridState,
            modifier = Modifier
                .fillMaxSize()
                .focusRestorer(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 8.dp,
                bottom = 40.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(metrics.contentGap),
            verticalArrangement = Arrangement.spacedBy(metrics.contentGap)
        ) {
            if (!page.deleteMode) {
                item(
                    key = "featured",
                    contentType = "featured",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    TvFeaturedContent(
                        video = videos.first(),
                        badge = "精选",
                        onClick = { onItemClick(videos.first()) },
                        onLongClick = { onItemLongClick(videos.first()) }
                    )
                }
                item(
                    key = "section",
                    contentType = "section",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    TvSectionHeader(
                        title = sectionTitle,
                        subtitle = "${videos.size} 部内容",
                        modifier = Modifier.padding(top = 18.dp, bottom = 10.dp)
                    )
                }
            } else {
                item(
                    key = "delete-section",
                    contentType = "section",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    TvSectionHeader(
                        title = "管理观看记录",
                        subtitle = "选择要删除的记录",
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
            gridItemsIndexed(
                items = content,
                key = { index, _ -> contentKeys.getOrElse(index) { "content-$index" } },
                contentType = { _, _ -> "poster" }
            ) { index, video ->
                TvPosterCard(
                    video = video,
                    cardWidth = cardWidth,
                    cardHeight = cardWidth * 1.5f,
                    deleteMode = page.deleteMode,
                    onClick = { onItemClick(video) },
                    onLongClick = { onItemLongClick(video) }
                )
            }
            if (content.isEmpty()) {
                item(
                    key = "single-item",
                    contentType = "section",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    Text(
                        text = "更多精彩内容即将上线",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            }
        }
    } else {
        val remaining = videos.drop(1)
        val remainingKeys = rememberVideoKeys(videos, drop = 1)
        LazyColumn(
            state = page.catalogState,
            modifier = Modifier
                .fillMaxSize()
                .focusRestorer(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 8.dp,
                bottom = 40.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "featured", contentType = "featured") {
                TvFeaturedContent(
                    video = videos.first(),
                    badge = "精选",
                    onClick = { onItemClick(videos.first()) },
                    onLongClick = { onItemLongClick(videos.first()) }
                )
            }
            if (remaining.isNotEmpty() || sideLayout) {
                item(key = "section", contentType = "section") {
                    TvSectionHeader(
                        title = sectionTitle,
                        subtitle = "${videos.size} 部内容"
                    )
                }
                item(key = "posters", contentType = "poster-row") {
                    LazyRow(
                        modifier = Modifier.focusRestorer(),
                                    horizontalArrangement = Arrangement.spacedBy(metrics.contentGap)
                    ) {
                        itemsIndexed(
                            items = remaining,
                            key = { index, _ -> remainingKeys.getOrElse(index) { "more-$index" } },
                            contentType = { _, _ -> "poster" }
                        ) { _, video ->
                            TvPosterCard(
                                video = video,
                                cardWidth = cardWidth,
                                onClick = { onItemClick(video) },
                                onLongClick = { onItemLongClick(video) }
                            )
                        }
                    }
                }
            }
            item(key = "hint", contentType = "section") {
                Text(
                    text = if (PlatformInput.isTv) "MENU 键快速搜索" else "长按影片可快速搜索",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun GridHomePage(
    page: HomeGridPageState,
    metrics: TvLayoutMetrics,
    screenLoading: Boolean,
    onItemClick: (Movie.Video) -> Unit,
    onItemLongClick: (Movie.Video) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit
) {
    val videos = page.videos
    if (videos.isEmpty() && screenLoading) {
        TvLoadingState()
        return
    }
    if (videos.isEmpty()) {
        TvEmptyState(
            title = if (page.isFolderMode) "此文件夹为空" else "暂无内容",
            message = "请刷新当前分类，或切换其他影视源",
            actionText = "刷新",
            onAction = onRefresh
        )
        return
    }

    val listState = page.gridState
    val videoKeys = rememberVideoKeys(videos)
    LaunchedEffect(listState, videos.size, page.pendingScrollIndex, page.isFolderMode) {
        val index = page.pendingScrollIndex ?: return@LaunchedEffect
        if (videos.isNotEmpty()) {
            listState.scrollToItem(index.coerceIn(0, videos.lastIndex))
            page.pendingScrollIndex = null
        }
    }
    LaunchedEffect(listState.firstVisibleItemIndex, videos.size) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        if (lastVisible >= videos.size - 2 && !page.isRequesting) {
            onLoadMore()
        }
    }

    val style = page.style
    val styleRatio = style?.ratio
    val wideStyle = style?.type == "rect" && (styleRatio ?: 0f) >= 1.3f
    val columns = when {
        page.isFolderMode -> 1
        style?.type == "list" -> 1
        wideStyle -> metrics.gridColumns.coerceAtMost(if ((styleRatio ?: 1.5f) >= 1.7f) 3 else 4)
        else -> metrics.gridColumns
    }
    val contentWidth = metrics.width - metrics.horizontalGutter * 2
    val itemWidth = (
        (contentWidth - metrics.contentGap * (columns - 1)) / columns
    ).coerceAtLeast(96.dp)
    val aspectRatio = when {
        page.isFolderMode -> 16f / 9f
        wideStyle -> (styleRatio ?: 1.5f).coerceIn(0.8f, 2.2f)
        style?.type == "list" -> (styleRatio ?: (2f / 3f)).coerceIn(0.8f, 2.2f)
        else -> 2f / 3f
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .focusRestorer(),
        contentPadding = PaddingValues(
            start = metrics.horizontalGutter,
            end = metrics.horizontalGutter,
            top = 8.dp,
            bottom = 40.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(metrics.contentGap),
        verticalArrangement = Arrangement.spacedBy(metrics.contentGap)
    ) {
        gridItemsIndexed(
            items = videos,
            key = { index, _ -> videoKeys.getOrElse(index) { "grid-$index" } },
            contentType = { _, _ -> "poster" }
        ) { index, video ->
            TvPosterCard(
                video = video,
                cardWidth = itemWidth,
                cardHeight = itemWidth / aspectRatio,
                badge = if (video.year > 0) video.year.toString() else "",
                onFocus = { page.focusIndex = index },
                onClick = { onItemClick(video) },
                onLongClick = { onItemLongClick(video) }
            )
        }
        if (page.isRequesting) {
            item(key = "loading-more", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvProgressIndicator(
                        color = MiuixTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = "正在加载更多",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberVideoKeys(videos: List<Movie.Video>, drop: Int = 0): List<String> =
    // 必须与 videos 同步计算：derivedStateOf 惰性求值会让 key 列表滞后于 items，
    // 切换分类/加载更多时 items 已变长而 keys 仍是旧长度，key lambda 按下标取值即越界崩溃。
    remember(videos, drop) {
        buildVideoKeys(if (drop == 0) videos else videos.drop(drop))
    }

private fun buildVideoKeys(videos: List<Movie.Video>): List<String> = buildStableKeys(videos) { video ->
    listOf(
        video.sourceKey.orEmpty(),
        video.id.orEmpty(),
        video.name.orEmpty(),
        video.pic.orEmpty()
    ).joinToString("\u0001")
}
