package com.github.tvbox.kt.ui.compose

import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.util.PlatformInput

enum class SearchUiStatus { IDLE, LOADING, EMPTY, SUCCESS }

data class SearchVideoUi(
    val name: String,
    val pic: String?,
    val siteName: String,
    val note: String?
)

data class SearchUiSnapshot(
    val query: String = "",
    val status: SearchUiStatus = SearchUiStatus.IDLE,
    val aggregateMode: Boolean = false,
    val wordTitle: String = "热词 | 历史",
    val words: List<String> = emptyList(),
    val historyWords: List<String> = emptyList(),
    val results: List<SearchVideoUi> = emptyList(),
    val gridStyle: Boolean = false,
    val focusToken: Int = 0
)

@Composable
fun SearchScreen(
    state: SearchUiSnapshot,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onOpenSources: () -> Unit,
    onRemoteSearch: () -> Unit,
    onKeyInput: (String) -> Unit,
    onBackspace: () -> Unit,
    onWordClick: (String) -> Unit,
    onToggleWords: () -> Unit,
    onClearHistory: () -> Unit,
    onResultClick: (Int) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(state.focusToken) {
        if (state.focusToken > 0) runCatching { focusRequester.requestFocus() }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(TvColors.ScreenBg)
    ) {
        val wide = maxWidth >= 900.dp
        if (wide) {
            Row(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                SearchControls(
                    state = state,
                    focusRequester = focusRequester,
                    showKeyboard = PlatformInput.isTv,
                    onQueryChange = onQueryChange,
                    onSearch = onSearch,
                    onClear = onClear,
                    onOpenSources = onOpenSources,
                    onRemoteSearch = onRemoteSearch,
                    onKeyInput = onKeyInput,
                    onBackspace = onBackspace,
                    modifier = Modifier.width(360.dp).fillMaxHeight()
                )
                Spacer(Modifier.width(12.dp))
                WordsPanel(
                    state = state,
                    onWordClick = onWordClick,
                    onToggleWords = onToggleWords,
                    onClearHistory = onClearHistory,
                    modifier = Modifier.width(220.dp).fillMaxHeight()
                )
                Spacer(Modifier.width(12.dp))
                ResultsPanel(
                    state = state,
                    onResultClick = onResultClick,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                SearchControls(
                    state = state,
                    focusRequester = focusRequester,
                    showKeyboard = false,
                    onQueryChange = onQueryChange,
                    onSearch = onSearch,
                    onClear = onClear,
                    onOpenSources = onOpenSources,
                    onRemoteSearch = onRemoteSearch,
                    onKeyInput = onKeyInput,
                    onBackspace = onBackspace,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                WordsPanel(
                    state = state,
                    onWordClick = onWordClick,
                    onToggleWords = onToggleWords,
                    onClearHistory = onClearHistory,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)
                )
                Spacer(Modifier.height(8.dp))
                ResultsPanel(
                    state = state,
                    onResultClick = onResultClick,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SearchControls(
    state: SearchUiSnapshot,
    focusRequester: FocusRequester,
    showKeyboard: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onOpenSources: () -> Unit,
    onRemoteSearch: () -> Unit,
    onKeyInput: (String) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchTextButton(
                text = "指定搜索源",
                onClick = onOpenSources,
                modifier = Modifier.weight(1f)
            )
            SearchTextButton(
                text = "远程",
                onClick = onRemoteSearch,
                modifier = Modifier.weight(1f)
            )
        }
        BasicTextField(
            value = state.query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = TvColors.RowText, fontSize = 16.sp),
            cursorBrush = SolidColor(TvColors.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            decorationBox = { inner ->
                val shape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(shape)
                        .background(TvColors.PanelIdle)
                        .border(1.dp, TvColors.StrokeIdle, shape)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (state.query.isEmpty()) {
                        Text(
                            text = "请输入要搜索的内容",
                            color = TvColors.HintText,
                            style = MiuixTheme.textStyles.body1,
                            maxLines = 1
                        )
                    }
                    inner()
                }
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchTextButton(
                text = "搜索",
                onClick = onSearch,
                primary = true,
                modifier = Modifier.weight(1f)
            )
            SearchTextButton(
                text = "清空",
                onClick = onClear,
                modifier = Modifier.weight(1f)
            )
        }
        if (showKeyboard) {
            SearchKeyboardPanel(
                onRemoteSearch = onRemoteSearch,
                onBackspace = onBackspace,
                onKeyInput = onKeyInput,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
    }
}

@Composable
private fun SearchTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(
                when {
                    !enabled -> TvColors.PanelIdle
                    primary -> TvColors.Accent
                    else -> TvColors.PanelElevated
                }
            )
            .border(
                width = if (focused && enabled) 2.dp else 1.dp,
                color = if (focused && enabled) TvColors.RowText else TvColors.StrokeIdle,
                shape = shape
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .focusable(enabled)
            .onFocusChanged { focused = it.isFocused },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = when {
                !enabled -> TvColors.HintText
                primary -> MiuixTheme.colorScheme.onPrimary
                else -> TvColors.RowText
            },
            style = MiuixTheme.textStyles.body2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WordsPanel(
    state: SearchUiSnapshot,
    onWordClick: (String) -> Unit,
    onToggleWords: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TvColors.PanelIdle)
            .border(1.dp, TvColors.StrokeIdle, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        SearchTextButton(
            text = state.wordTitle,
            onClick = onToggleWords,
            enabled = !state.aggregateMode,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listItemsIndexed(
                items = state.words,
                key = { index, word -> "$word\u0001$index" }
            ) { _, word ->
                WordRow(word = word, onClick = { onWordClick(word) })
            }
            if (state.historyWords.isNotEmpty()) {
                item(key = "history-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "历史搜索",
                            color = TvColors.GroupTitle,
                            style = MiuixTheme.textStyles.footnote1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "清空",
                            color = TvColors.HintText,
                            style = MiuixTheme.textStyles.footnote1,
                            modifier = Modifier
                                .clickable(role = Role.Button, onClick = onClearHistory)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
                listItemsIndexed(
                    items = state.historyWords,
                    key = { index, word -> "h-$word\u0001$index" }
                ) { _, word ->
                    WordRow(word = word, onClick = { onWordClick(word) })
                }
            }
        }
    }
}

@Composable
private fun WordRow(word: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) TvColors.PanelStrong else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = word,
            color = if (focused) TvColors.Accent else TvColors.RowText,
            style = MiuixTheme.textStyles.body2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ResultsPanel(
    state: SearchUiSnapshot,
    onResultClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TvColors.PanelIdle)
            .border(1.dp, TvColors.StrokeIdle, RoundedCornerShape(10.dp))
    ) {
        when (state.status) {
            SearchUiStatus.LOADING -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfiniteProgressIndicator(color = TvColors.Accent)
                Text("正在搜索...", color = TvColors.HintText, style = MiuixTheme.textStyles.body2)
            }
            SearchUiStatus.EMPTY -> Text(
                text = "没有找到相关内容",
                color = TvColors.HintText,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.align(Alignment.Center)
            )
            SearchUiStatus.IDLE -> Text(
                text = "输入关键词，开始搜索",
                color = TvColors.HintText,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.align(Alignment.Center)
            )
            SearchUiStatus.SUCCESS -> {
                if (state.gridStyle) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        gridItemsIndexed(
                            items = state.results,
                            key = { index, video -> "${video.name}\u0001$index" }
                        ) { index, video ->
                            SearchPosterCard(video = video, onClick = { onResultClick(index) })
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listItemsIndexed(
                            items = state.results,
                            key = { index, video -> "${video.name}\u0001$index" }
                        ) { index, video ->
                            SearchListRow(video = video, onClick = { onResultClick(index) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPosterCard(video: SearchVideoUi, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) TvColors.PanelStrong else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) TvColors.Accent else Color.Transparent,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused }
            .padding(6.dp)
    ) {
        MobilePosterImage(
            name = video.name,
            pic = video.pic,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)),
            targetWidth = 240.dp,
            targetHeight = 360.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = video.name.ifBlank { "未命名" },
            color = TvColors.RowText,
            style = MiuixTheme.textStyles.body2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val subtitle = listOf(video.siteName, video.note.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = TvColors.HintText,
                style = MiuixTheme.textStyles.footnote2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchListRow(video: SearchVideoUi, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .clip(shape)
            .background(if (focused) TvColors.PanelStrong else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) TvColors.Accent else Color.Transparent,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MobilePosterImage(
            name = video.name,
            pic = video.pic,
            modifier = Modifier.width(56.dp).height(80.dp).clip(RoundedCornerShape(6.dp)),
            targetWidth = 160.dp,
            targetHeight = 240.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.name.ifBlank { "未命名" },
                color = TvColors.RowText,
                style = MiuixTheme.textStyles.body1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOf(video.siteName, video.note.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = TvColors.HintText,
                    style = MiuixTheme.textStyles.footnote2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SearchKeyboardPanel(
    onRemoteSearch: () -> Unit,
    onBackspace: () -> Unit,
    onKeyInput: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val chars = remember {
        ('A'..'Z').map(Char::toString) + ('0'..'9').map(Char::toString)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SearchKeyButton("远程搜索", onRemoteSearch, Modifier.weight(1f))
            SearchKeyButton("删除", onBackspace, Modifier.weight(1f))
        }
        chars.chunked(6).forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                row.forEach { key ->
                    SearchKeyButton(
                        text = key,
                        onClick = { onKeyInput(key) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                repeat(6 - row.size) {
                    Spacer(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun SearchKeyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (focused) TvColors.PanelStrong else TvColors.PanelElevated)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) TvColors.Accent else TvColors.StrokeIdle,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (focused) TvColors.Accent else TvColors.RowText,
            style = MiuixTheme.textStyles.body2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
