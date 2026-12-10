package com.github.tvbox.kt.ui.dialog

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.R
import com.github.tvbox.kt.bean.MovieSort
import com.github.tvbox.kt.bean.Movie
import com.github.tvbox.kt.bean.VodInfo
import com.github.tvbox.kt.event.RefreshEvent
import com.github.tvbox.kt.ui.compose.TvColors
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import java.util.ArrayList

/** 快速搜索对话框：Compose 版，EventBus 推送结果/热词，点击后回传事件。 */
class QuickSearchDialog(context: Context) : ComposeDialog(context, R.style.CustomDialogStyleDim) {

    override val scrollable: Boolean = false

    private val results = mutableStateListOf<Movie.Video>()
    private val words = mutableStateListOf<String>()

    init {
        setCanceledOnTouchOutside(false)
        setCancelable(true)
        EventBus.getDefault().register(this)
        setOnDismissListener { EventBus.getDefault().unregister(this) }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun refresh(event: RefreshEvent) {
        if (event.type == RefreshEvent.TYPE_QUICK_SEARCH) {
            (event.obj as? List<*>)?.let { list ->
                results.addAll(list.filterIsInstance<Movie.Video>())
            }
        } else if (event.type == RefreshEvent.TYPE_QUICK_SEARCH_WORD) {
            (event.obj as? List<*>)?.let { list ->
                words.clear()
                words.addAll(list.filterIsInstance<String>())
            }
        }
    }

    @Composable
    override fun Content() {
        DialogTitle("快速搜索")
        // 热词组：点击后清空当前结果并请求新词
        androidx.compose.foundation.lazy.LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(words, key = { index, word -> "$word\u0001$index" }) { _, word ->
                DialogButton(word, {
                    results.clear()
                    EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH_WORD_CHANGE, word))
                }, primary = false)
            }
        }
        // 结果列表
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(360.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(
                items = results,
                key = { index, video -> "${video.sourceKey}\u0001${video.id}\u0001$index" }
            ) { _, video ->
                QuickSearchRow(video.name ?: "") {
                    EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_QUICK_SEARCH_SELECT, video))
                    dismiss()
                }
            }
        }
    }
}

@Composable
private fun QuickSearchRow(text: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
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

/** 筛选对话框：Compose 版，全屏底部面板 + 点击外部关闭。筛选值直接写回 sortData.filterSelect。 */
class GridFilterDialog(context: Context) : ComposeDialog(context) {

    interface Callback {
        fun change()
    }

    override val fullscreen: Boolean = true
    override val scrollable: Boolean = false

    private var sortData: MovieSort.SortData? = null
    private var selectChange = false
    // 用于触发重组：筛选值实际写回 sortData.filterSelect（调用方共享同一对象）
    private val version = mutableStateOf(0)

    init {
        setCanceledOnTouchOutside(false)
        setCancelable(true)
    }

    fun setOnDismiss(callback: Callback) {
        setOnDismissListener {
            if (selectChange) callback.change()
        }
    }

    fun setData(sortData: MovieSort.SortData) {
        this.sortData = sortData
        version.value++
    }

    override fun show() {
        selectChange = false
        super.show()
        window?.let { w ->
            val lp = w.attributes
            lp.gravity = Gravity.BOTTOM
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            lp.dimAmount = 0f
            w.decorView.setPadding(0, 0, 0, 0)
            w.attributes = lp
        }
    }

    @Composable
    override fun Content() {
        val tick = version.value // 读取以订阅重组
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { dismiss() }, // 外部区域点击关闭
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .clickable(enabled = true, onClick = {}) // 消费点击，避免穿透到外部关闭
                    .background(TvColors.PanelIdle)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                DialogTitle("筛选")
                val data = sortData
                if (data == null) {
                    DialogText("暂无筛选项", hint = true)
                } else {
                    for (filter in data.filters) {
                        val filterKey = filter.key ?: continue
                        val entries = filter.values?.entries?.toList() ?: continue
                        Spacer(Modifier.height(8.dp))
                        DialogText(filter.name ?: "", hint = true)
                        // values: LinkedHashMap<显示名, 实际值>
                        val rows = entries.chunked(4)
                        for (row in rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for ((label, actualValue) in row) {
                                    FilterChip(
                                        label = label,
                                        selected = data.filterSelect[filterKey] == actualValue,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            selectChange = true
                                            if (data.filterSelect[filterKey] == actualValue) {
                                                data.filterSelect.remove(filterKey)
                                            } else {
                                                data.filterSelect[filterKey] = actualValue
                                            }
                                            version.value++
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> TvColors.PanelElevated
                    focused -> TvColors.PanelStrong
                    else -> TvColors.PanelIdle
                }
            )
            .border(
                width = if (selected || focused) 1.dp else 0.dp,
                color = if (selected) TvColors.Accent else TvColors.StrokeIdle,
                shape = RoundedCornerShape(8.dp)
            )
            .selectable(selected = selected, role = Role.Checkbox, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) TvColors.Accent else TvColors.RowText,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 选集对话框：Compose 版，全屏网格，复用 LazyVerticalGrid 自适应列数。 */
class EpisodeDialog(
    context: Context,
    title: String,
    episodes: List<VodInfo.VodSeries>?,
    selectedPosition: Int,
    private val listener: EpisodeSelectListener?
) : ComposeDialog(context) {

    interface EpisodeSelectListener {
        fun selectEpisode(position: Int)
    }

    override val fullscreen: Boolean = true

    private val episodeList: List<VodInfo.VodSeries> =
        if (episodes == null) emptyList() else ArrayList(episodes)
    private val selected: Int =
        0.coerceAtLeast(selectedPosition.coerceAtMost(0.coerceAtLeast(episodeList.size - 1)))
    private val dialogTitle = title

    init {
        if (context is Activity) setOwnerActivity(context)
    }

    override fun show() {
        super.show()
        window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
    }

    @Composable
    override fun Content() {
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.fillMaxSize().background(TvColors.ScreenBg)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DialogTitle(dialogTitle)
                    DialogButton("关闭", { dismiss() }, primary = false)
                }
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 96.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        count = episodeList.size,
                        key = { pos -> "${episodeList[pos]?.name ?: ""}\u0001$pos" }
                    ) { pos ->
                        EpisodeCell(
                            text = episodeList[pos]?.name ?: "",
                            selected = pos == selected,
                            onClick = {
                                dismiss()
                                listener?.selectEpisode(pos)
                            }
                        )
                    }
                }
            }
        }
        LaunchedEffect(selected) {
            gridState.animateScrollToItem(selected)
        }
    }
}

@Composable
private fun EpisodeCell(text: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    focused -> TvColors.PanelStrong
                    selected -> TvColors.PanelElevated
                    else -> TvColors.PanelIdle
                }
            )
            .border(
                width = if (focused || selected) 1.dp else 0.dp,
                color = if (focused) TvColors.RowText else TvColors.Accent,
                shape = RoundedCornerShape(8.dp)
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) TvColors.Accent else TvColors.RowText, style = MiuixTheme.textStyles.footnote1)
    }
}
