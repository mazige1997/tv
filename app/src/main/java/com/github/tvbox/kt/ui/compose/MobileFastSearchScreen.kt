package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import com.github.tvbox.kt.ui.miuix.AssistChip
import com.github.tvbox.kt.ui.miuix.ExperimentalMaterial3Api
import com.github.tvbox.kt.ui.miuix.FilterChip
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.Scaffold
import com.github.tvbox.kt.ui.miuix.Text
import com.github.tvbox.kt.ui.miuix.TopAppBar
import com.github.tvbox.kt.ui.miuix.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.util.PlatformInput

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveFastSearchScreen(
    state: FastSearchUiSnapshot,
    onWordClick: (String) -> Unit,
    onSiteFocus: (String) -> Unit,
    onSiteClick: (String) -> Unit,
    onResultClick: (Int, Boolean) -> Unit
) {
    if (PlatformInput.isTv) {
        FastSearchScreen(
            state = state,
            onWordClick = onWordClick,
            onSiteFocus = onSiteFocus,
            onSiteClick = onSiteClick,
            onResultClick = onResultClick
        )
    } else {
        MobileFastSearchScreen(
            state = state,
            onWordClick = onWordClick,
            onSiteClick = onSiteClick,
            onResultClick = onResultClick
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MobileFastSearchScreen(
    state: FastSearchUiSnapshot,
    onWordClick: (String) -> Unit,
    onSiteClick: (String) -> Unit,
    onResultClick: (Int, Boolean) -> Unit
) {
    val results = if (state.showMainGrid) state.mainResults else state.filterResults
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Column {
                        Text("聚合搜索", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${state.statusLine1} · ${state.statusLine2}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            if (state.words.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItemsIndexed(state.words, key = { index, word -> "$word\u0001$index" }) { _, word ->
                        AssistChip(onClick = { onWordClick(word) }, label = { Text(word) })
                    }
                }
            }
            if (state.sites.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItemsIndexed(state.sites, key = { index, site -> "$site\u0001$index" }) { index, site ->
                        FilterChip(
                            selected = site == state.selectedSite,
                            onClick = { onSiteClick(site) },
                            label = { Text(site) }
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                if (!state.showResults || results.isEmpty()) {
                    MobileEmptyState(
                        title = if (state.showResults) "暂无结果" else "准备搜索",
                        message = if (state.showResults) "请尝试其他关键词或站点" else "选择关键词或站点开始搜索"
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = results,
                            key = { index, item -> "${item.siteName}\u0001${item.name}\u0001${item.pic}\u0001$index" },
                            contentType = { _, _ -> "search-poster" }
                        ) { index, item ->
                            MobileMediaCard(
                                name = item.name,
                                pic = item.pic,
                                badge = item.siteName,
                                note = item.note,
                                modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                                onClick = { onResultClick(index, !state.showMainGrid) }
                            )
                        }
                    }
                }
            }
        }
    }
}
