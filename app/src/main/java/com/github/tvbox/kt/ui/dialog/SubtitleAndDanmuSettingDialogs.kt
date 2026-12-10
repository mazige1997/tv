package com.github.tvbox.kt.ui.dialog

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.app.Activity
import android.content.Context
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import com.github.tvbox.kt.R
import com.github.tvbox.kt.bean.Subtitle
import com.github.tvbox.kt.event.RefreshEvent
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.util.DanmuHelper
import com.github.tvbox.kt.viewmodel.SubtitleViewModel
import org.greenrobot.eventbus.EventBus
import java.util.ArrayList

/** 在线字幕搜索对话框：Compose 版，ViewModel 分页与 zip 展开逻辑保留。 */
class SearchSubtitleDialog(context: Context) : ComposeDialog(context) {
    override val scrollable: Boolean = false

    private var subtitleSearchText by mutableStateOf("")
    private var mSubtitleLoader: SubtitleLoader? = null
    private var subtitleViewModel: SubtitleViewModel? = null
    private var page = 1
    private val maxPage = 5
    private var searchWord = ""

    private val zipSubtitles = ArrayList<Subtitle>()
    private var isSearchPag = true

    // Compose 状态
    private val results = androidx.compose.runtime.mutableStateListOf<Subtitle>()
    private var loading by mutableStateOf(false)
    private var canLoadMore by mutableStateOf(false)

    interface SubtitleLoader {
        fun loadSubtitle(subtitle: Subtitle?)
    }

    init {
        if (context is Activity) setOwnerActivity(context)
        subtitleViewModel = ViewModelProvider(context as ViewModelStoreOwner)
            .get(SubtitleViewModel::class.java)
        subtitleViewModel!!.searchResultData.observe(context as LifecycleOwner, Observer { subtitleData ->
            loading = false
            val data = subtitleData?.getSubtitleList()
            if (data == null) {
                Toast.makeText(context, "未查询到匹配字幕", Toast.LENGTH_SHORT).show()
                return@Observer
            }
            if (data.isNotEmpty()) {
                if (subtitleData.getIsZip() == true) {
                    if (subtitleData.getIsNew() == true) {
                        results.clear(); results.addAll(data)
                        zipSubtitles.clear(); zipSubtitles.addAll(data)
                    } else {
                        results.addAll(data)
                        zipSubtitles.addAll(data)
                    }
                    page++
                    canLoadMore = page <= maxPage
                } else {
                    results.clear(); results.addAll(data)
                    canLoadMore = false
                }
            } else {
                canLoadMore = false
            }
        })
    }

    fun setSearchWord(wd0: String) {
        var wd = wd0.replace("(?:（|\\(|\\[|【|\\.mp4|\\.mkv|\\.avi|\\.MP4|\\.MKV|\\.AVI)".toRegex(), "")
        wd = wd.replace("(?:：|\\:|）|\\)|\\]|】|\\.)".toRegex(), " ")
        val len = wd.length
        val finalLen = if (len >= 36) 36 else len
        wd = wd.substring(0, finalLen).trim()
        subtitleSearchText = wd
        search(wd)
    }

    fun search(wd: String) {
        isSearchPag = true
        results.clear()
        if (!TextUtils.isEmpty(wd)) {
            loading = true
            searchWord = wd
            page = 1
            subtitleViewModel!!.searchResult(wd, page)
        } else {
            Toast.makeText(context, "输入内容不能为空", Toast.LENGTH_SHORT).show()
        }
    }

    fun setSubtitleLoader(subtitleLoader: SubtitleLoader?) {
        mSubtitleLoader = subtitleLoader
    }

    override fun onBackPressed() {
        if (!isSearchPag) {
            isSearchPag = true
            loading = false
            results.clear(); results.addAll(zipSubtitles)
            canLoadMore = page < maxPage
            return
        }
        dismiss()
    }

    @Composable
    override fun Content() {
        DialogTextField(
            value = subtitleSearchText,
            onValueChange = { subtitleSearchText = it },
            label = "搜索字幕",
            imeAction = ImeAction.Search,
            keyboardActions = KeyboardActions(onSearch = { search(subtitleSearchText.trim()) })
        )
        DialogButton("搜索", { search(subtitleSearchText.trim()) }, modifier = Modifier.fillMaxWidth())

        if (loading) {
            DialogText("搜索中…", hint = true)
        } else {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().height(360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(results) { subtitle ->
                    var focused by remember { mutableStateOf(false) }
                    Text(
                        text = subtitle.name ?: "",
                        color = if (focused) TvColors.Accent else TvColors.RowText,
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSubtitleClick(subtitle) }
                            .focusable(true)
                            .onFocusChanged { focused = it.isFocused }
                            .padding(8.dp)
                    )
                }
                if (canLoadMore) {
                    item {
                        DialogButton("加载更多", {
                            if (results.isNotEmpty() && results[0].getIsZip()) {
                                subtitleViewModel?.searchResult(searchWord, page)
                            }
                        }, primary = false, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    private fun onSubtitleClick(subtitle: Subtitle) {
        if (mSubtitleLoader == null) return
        if (subtitle.getIsZip()) {
            isSearchPag = false
            loading = true
            subtitleViewModel?.getSearchResultSubtitleUrls(subtitle)
        } else {
            mSubtitleLoader?.loadSubtitle(subtitle)
            dismiss()
        }
    }
}

/** 弹幕设置对话框：Compose 版，DanmuHelper 副作用与 EventBus 通知全部保留。 */
class DanmuSettingDialog(context: Context) : ComposeDialog(context) {
    private var danmuSearchListener: DanmuSearchListener? = null

    interface DanmuSearchListener {
        fun openSearchDanmuDialog()
    }

    // 显示值由 state 驱动，初值来自 DanmuHelper
    private var randomColor by mutableStateOf(DanmuHelper.useRandomColor())
    private var speed by mutableStateOf(DanmuHelper.getSpeed())
    private var size by mutableStateOf(Math.round(DanmuHelper.getSizeScale() * 10))
    private var line by mutableStateOf(DanmuHelper.getMaxLine())
    private var alpha by mutableStateOf(Math.round(DanmuHelper.getAlpha() * 100))

    private val speeds = listOf(2.4f, 1.8f, 1.5f, 1.0f)
    private val speedLabels = arrayOf("超慢", "慢", "适中", "快")

    fun setDanmuSearchListener(danmuSearchListener: DanmuSearchListener?) {
        this.danmuSearchListener = danmuSearchListener
    }

    private fun notifySettings(random: Boolean = false) {
        EventBus.getDefault().post(
            RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, random)
        )
    }

    @Composable
    override fun Content() {
        DialogTitle("弹幕设置")
        DialogButton("搜索弹幕", {
            if (danmuSearchListener == null) return@DialogButton
            dismiss()
            danmuSearchListener!!.openSearchDanmuDialog()
        }, modifier = Modifier.fillMaxWidth())

        // 颜色：默认 / 随机
        SegmentedRow(
            label = "弹幕颜色",
            options = listOf("默认", "随机"),
            selectedIndex = if (randomColor) 1 else 0
        ) { idx ->
            val value = idx == 1
            randomColor = value
            DanmuHelper.setRandomColor(value)
            notifySettings(random = true)
        }

        // 速度
        SegmentedRow(
            label = "弹幕速度",
            options = speedLabels.toList(),
            selectedIndex = maxOf(0, speeds.indexOf(speed))
        ) { idx ->
            val value = speeds[idx]
            speed = value
            DanmuHelper.setSpeed(value)
            notifySettings()
        }

        // 字号：6–20 档
        StepperRow("弹幕大小", "$size 档",
            onMinus = {
                if (size > 6) {
                    size--
                    DanmuHelper.setSizeScale(size / 10f)
                    notifySettings()
                }
            },
            onPlus = {
                if (size < 20) {
                    size++
                    DanmuHelper.setSizeScale(size / 10f)
                    notifySettings()
                }
            })

        // 行数：1–15
        StepperRow("弹幕行数", "$line 行",
            onMinus = {
                if (line > 1) {
                    line--
                    DanmuHelper.setMaxLine(line)
                    notifySettings()
                }
            },
            onPlus = {
                if (line < 15) {
                    line++
                    DanmuHelper.setMaxLine(line)
                    notifySettings()
                }
            })

        // 透明度：10–100
        StepperRow("弹幕透明度", "$alpha%",
            onMinus = {
                if (alpha > 10) {
                    alpha -= 10
                    DanmuHelper.setAlpha(alpha / 100f)
                    notifySettings()
                }
            },
            onPlus = {
                if (alpha < 100) {
                    alpha += 10
                    DanmuHelper.setAlpha(alpha / 100f)
                    notifySettings()
                }
            })
    }
}

/** 分段选择器：一行内多个选项按钮，选中项高亮。 */
@Composable
private fun SegmentedRow(label: String, options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    DialogText(label, hint = true)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { idx, text ->
            DialogButton(
                text = text,
                onClick = { onSelect(idx) },
                primary = idx == selectedIndex,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** 加减步进器：中间显示当前值。 */
@Composable
private fun StepperRow(label: String, valueText: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DialogText(label, hint = true)
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialogButton("−", onMinus, primary = false, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.weight(1.4f), contentAlignment = Alignment.Center) {
                DialogText(valueText)
            }
            DialogButton("＋", onPlus, primary = false, modifier = Modifier.weight(1f))
        }
    }
}
