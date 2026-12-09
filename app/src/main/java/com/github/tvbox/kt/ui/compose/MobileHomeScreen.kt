package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import com.github.tvbox.kt.ui.miuix.Button
import com.github.tvbox.kt.ui.miuix.ExperimentalMaterial3Api
import com.github.tvbox.kt.ui.miuix.FilterChip
import com.github.tvbox.kt.ui.miuix.Icon
import com.github.tvbox.kt.ui.miuix.IconButton
import com.github.tvbox.kt.ui.miuix.LinearProgressIndicator
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.NavigationBar
import com.github.tvbox.kt.ui.miuix.NavigationBarItem
import com.github.tvbox.kt.ui.miuix.Scaffold
import com.github.tvbox.kt.ui.miuix.Text
import com.github.tvbox.kt.ui.miuix.TopAppBar
import com.github.tvbox.kt.ui.miuix.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.bean.Movie
import com.github.tvbox.kt.util.PlatformInput
import kotlinx.coroutines.flow.distinctUntilChanged

private data class MobileNavItem(
    val key: String,
    val label: String,
    val icon: ImageVector
)

private val MobileNavItems = listOf(
    MobileNavItem("live", "直播", Icons.Rounded.LiveTv),
    MobileNavItem("search", "搜索", Icons.Rounded.Search),
    MobileNavItem("history", "历史", Icons.Rounded.History),
    MobileNavItem("favorite", "收藏", Icons.Rounded.FavoriteBorder),
    MobileNavItem("setting", "设置", Icons.Rounded.Settings)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AdaptiveHomeScreen(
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
    if (PlatformInput.isTv) {
        HomeScreen(
            ui = ui,
            gridPage = gridPage,
            userPage = userPage,
            showUserPage = showUserPage,
            clock = clock,
            onTabFocus = onTabFocus,
            onTabClick = onTabClick,
            onTabUp = onTabUp,
            onSiteClick = onSiteClick,
            onSiteLongClick = onSiteLongClick,
            onGridItemClick = onGridItemClick,
            onGridItemLongClick = onGridItemLongClick,
            onLoadMore = onLoadMore,
            onEntryClick = onEntryClick,
            onHotItemClick = onHotItemClick,
            onHotItemLongClick = onHotItemLongClick
        )
    } else {
        MobileHomeScreen(
            ui = ui,
            gridPage = gridPage,
            userPage = userPage,
            showUserPage = showUserPage,
            clock = clock,
            onTabClick = onTabClick,
            onTabUp = onTabUp,
            onSiteClick = onSiteClick,
            onSiteLongClick = onSiteLongClick,
            onGridItemClick = onGridItemClick,
            onGridItemLongClick = onGridItemLongClick,
            onLoadMore = onLoadMore,
            onEntryClick = onEntryClick,
            onHotItemClick = onHotItemClick,
            onHotItemLongClick = onHotItemLongClick
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun MobileHomeScreen(
    ui: HomeUiSnapshot,
    gridPage: HomeGridPageState?,
    userPage: HomeUserPageState,
    showUserPage: Boolean,
    clock: State<String>,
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
    // 顶栏随内容滚动自动收起/展开,向下浏览时腾出整屏内容(主流视频 App 的标准行为)。
    val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column {
                TopAppBar(
                windowInsets = WindowInsets(0),
                scrollBehavior = topBarScrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Column(
                        modifier = Modifier.combinedClickable(
                            role = Role.Button,
                            onClick = onSiteClick,
                            onLongClick = onSiteLongClick
                        )
                    ) {
                        Text(
                            text = ui.siteName.ifBlank { "TVBox" },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (clock.value.isNotBlank()) {
                            Text(
                                text = clock.value,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { onEntryClick("push") }) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "推送")
                    }
                    IconButton(onClick = { onEntryClick("transfer") }) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "传输")
                    }
                }
            )
            if (ui.screenLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            }
        },
        bottomBar = {
            NavigationBar(windowInsets = WindowInsets(0)) {
                MobileNavItems.forEach { item ->
                    NavigationBarItem(
                        selected = false,
                        onClick = { onEntryClick(item.key) },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            if (ui.tabs.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItemsIndexed(ui.tabs, key = { index, tab -> "${tab.id}\u0001$index" }) { index, tab ->
                        FilterChip(
                            selected = index == ui.selected,
                            onClick = { onTabClick(index) },
                            label = { Text(tab.name) }
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                when {
                    showUserPage -> MobileUserHome(
                        page = userPage,
                        onItemClick = onHotItemClick,
                        onItemLongClick = onHotItemLongClick,
                        onRefresh = onTabUp
                    )

                    gridPage != null -> MobileGridHome(
                        page = gridPage,
                        onItemClick = onGridItemClick,
                        onItemLongClick = onGridItemLongClick,
                        onLoadMore = onLoadMore,
                        onRefresh = onTabUp
                    )

                    else -> MobileEmptyState(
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MobileUserHome(
    page: HomeUserPageState,
    onItemClick: (Movie.Video) -> Unit,
    onItemLongClick: (Movie.Video) -> Unit,
    onRefresh: () -> Unit
) {
    val videos = page.videos
    if (videos.isEmpty()) {
        MobileEmptyState(
            title = "暂无推荐内容",
            message = "可刷新推荐，或进入设置切换影视源",
            actionText = "刷新",
            onAction = onRefresh
        )
        return
    }
    val content = if (page.deleteMode) videos else videos.drop(1)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        state = page.gridState,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!page.deleteMode) {
            item(key = "featured", span = { GridItemSpan(maxLineSpan) }) {
                MobileVideoCard(
                    video = videos.first(),
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    onClick = { onItemClick(videos.first()) },
                    onLongClick = { onItemLongClick(videos.first()) },
                    featured = true
                )
            }
        }
        item(key = "section", span = { GridItemSpan(maxLineSpan) }) {
            MobileSectionHeader(
                title = if (page.deleteMode) "管理观看记录" else page.tvRate.ifBlank { "热门推荐" },
                subtitle = "${videos.size} 部内容"
            )
        }
        itemsIndexed(
            items = content,
            key = { index, video -> "${video.id}\u0001${video.sourceKey}\u0001${video.name}\u0001$index" },
            contentType = { _, _ -> "poster" }
        ) { _, video ->
            MobileVideoCard(
                video = video,
                modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                onClick = { onItemClick(video) },
                onLongClick = { onItemLongClick(video) },
                deleteMode = page.deleteMode
            )
        }
        if (content.isEmpty()) {
            item(key = "single", span = { GridItemSpan(maxLineSpan) }) {
                MobileEmptyState(title = "更多精彩内容即将上线", message = "下拉刷新可获取最新推荐")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MobileGridHome(
    page: HomeGridPageState,
    onItemClick: (Movie.Video) -> Unit,
    onItemLongClick: (Movie.Video) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit
) {
    val videos = page.videos
    LaunchedEffect(page) {
        snapshotFlow { page.gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible >= videos.lastIndex - 2 && page.page < page.maxPage && !page.isRequesting) {
                    onLoadMore()
                }
            }
    }
    if (videos.isEmpty()) {
        if (page.isRequesting) {
            MobileLoadingState()
        } else {
            MobileEmptyState(
                title = if (page.isFolderMode) "此文件夹为空" else "暂无内容",
                message = "请刷新当前分类，或切换其他影视源",
                actionText = "刷新",
                onAction = onRefresh
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        state = page.gridState,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            items = videos,
            key = { index, video -> "${video.id}\u0001${video.sourceKey}\u0001${video.name}\u0001$index" },
            contentType = { _, _ -> "poster" }
        ) { _, video ->
            MobileVideoCard(
                video = video,
                modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                onClick = { onItemClick(video) },
                onLongClick = { onItemLongClick(video) }
            )
        }
        if (page.page < page.maxPage) {
            item(key = "load-more", span = { GridItemSpan(maxLineSpan) }) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Button(onClick = onLoadMore, enabled = !page.isRequesting) {
                        Text(if (page.isRequesting) "加载中…" else "加载更多")
                    }
                }
            }
        }
    }
}
