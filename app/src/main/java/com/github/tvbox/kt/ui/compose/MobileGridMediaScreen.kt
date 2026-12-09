package com.github.tvbox.kt.ui.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import com.github.tvbox.kt.ui.miuix.ExperimentalMaterial3Api
import com.github.tvbox.kt.ui.miuix.Icon
import com.github.tvbox.kt.ui.miuix.IconButton
import com.github.tvbox.kt.ui.miuix.MaterialTheme
import com.github.tvbox.kt.ui.miuix.Scaffold
import com.github.tvbox.kt.ui.miuix.Text
import com.github.tvbox.kt.ui.miuix.TopAppBar
import com.github.tvbox.kt.ui.miuix.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.util.PlatformInput

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveGridMediaScreen(
    title: String,
    mediaItems: List<GridMediaItem>,
    delMode: Boolean,
    columnCount: Int,
    onToggleDelMode: () -> Unit,
    onClear: () -> Unit,
    onItemClick: (Int) -> Unit,
    onItemLongClick: (Int) -> Unit,
    onItemDelete: (Int) -> Unit
) {
    if (PlatformInput.isTv) {
        GridMediaScreen(
            title = title,
            mediaItems = mediaItems,
            delMode = delMode,
            columnCount = columnCount,
            onToggleDelMode = onToggleDelMode,
            onClear = onClear,
            onItemClick = onItemClick,
            onItemLongClick = onItemLongClick,
            onItemDelete = onItemDelete
        )
    } else {
        MobileGridMediaScreen(
            title = title,
            mediaItems = mediaItems,
            delMode = delMode,
            onToggleDelMode = onToggleDelMode,
            onClear = onClear,
            onItemClick = onItemClick,
            onItemLongClick = onItemLongClick,
            onItemDelete = onItemDelete
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MobileGridMediaScreen(
    title: String,
    mediaItems: List<GridMediaItem>,
    delMode: Boolean,
    onToggleDelMode: () -> Unit,
    onClear: () -> Unit,
    onItemClick: (Int) -> Unit,
    onItemLongClick: (Int) -> Unit,
    onItemDelete: (Int) -> Unit
) {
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
                title = { Text(title) },
                actions = {
                    IconButton(onClick = onToggleDelMode) {
                        Icon(Icons.Rounded.Delete, contentDescription = "切换删除模式")
                    }
                    IconButton(onClick = onClear) {
                        Icon(Icons.Rounded.Clear, contentDescription = "清空列表")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            if (mediaItems.isEmpty()) {
                MobileEmptyState(
                    title = "暂无内容",
                    message = "收藏或播放记录会显示在这里"
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 120.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(
                        items = mediaItems,
                        key = { index, item -> "${item.sourceName}\u0001${item.name}\u0001${item.pic}\u0001$index" },
                        contentType = { _, _ -> "media-card" }
                    ) { index, item ->
                        MobileMediaCard(
                            name = item.name,
                            pic = item.pic,
                            badge = item.sourceName,
                            note = item.note,
                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                            onClick = { if (delMode) onItemDelete(index) else onItemClick(index) },
                            onLongClick = { onItemLongClick(index) },
                            deleteMode = delMode
                        )
                    }
                }
            }
        }
    }
}
