package com.github.tvbox.kt.ui.dialog

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.app.Activity
import android.content.Context
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.R
import com.github.tvbox.kt.api.DanmakuApi
import com.github.tvbox.kt.bean.DanmuSearchResult
import com.github.tvbox.kt.ui.compose.TvColors

/**
 * 弹幕搜索对话框：Compose 版。
 * 网络加载/取消逻辑保留，UI 用 mutableStateListOf 承接结果。
 */
class SearchDanmuDialog(context: Context) : ComposeDialog(context) {
    override val scrollable: Boolean = false

    private var input by mutableStateOf("")
    private var episode = ""
    private var danmuLoader: DanmuLoader? = null
    private val results = mutableStateListOf<DanmuSearchResult>()
    private var loading by mutableStateOf(false)

    interface DanmuLoader {
        fun loadDanmu(danmu: String)
    }

    init {
        if (context is Activity) setOwnerActivity(context)
    }

    fun setEpisode(episode: String?) {
        this.episode = episode ?: ""
    }

    fun setSearchWord(word: String?) {
        val w = word?.trim() ?: ""
        input = w
        search(w)
    }

    fun setDanmuLoader(danmuLoader: DanmuLoader?) {
        this.danmuLoader = danmuLoader
    }

    private fun search(word: String) {
        results.clear()
        if (TextUtils.isEmpty(word)) {
            Toast.makeText(context, "输入内容不能为空", Toast.LENGTH_SHORT).show()
            return
        }
        showLoading()
        DanmakuApi.searchList(word, episode, object : DanmakuApi.SearchListCallback {
            override fun onSuccess(list: List<DanmuSearchResult>) {
                showResults(list)
            }

            override fun onError(message: String) {
                showResults(emptyList())
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun loadDanmu(result: DanmuSearchResult) {
        showLoading()
        DanmakuApi.loadSearchResult(result, object : DanmakuApi.SearchResultCallback {
            override fun onSuccess(danmu: String) {
                danmuLoader?.loadDanmu(danmu)
                dismiss()
            }

            override fun onError(message: String) {
                loading = false
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun showLoading() {
        loading = true
    }

    private fun showResults(list: List<DanmuSearchResult>) {
        loading = false
        results.clear()
        results.addAll(list)
        if (list.isEmpty()) {
            Toast.makeText(context, "未查询到匹配弹幕", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onBackPressed() {
        DanmakuApi.cancel()
        dismiss()
    }

    @Composable
    override fun Content() {
        DialogTitle("弹幕搜索")
        DialogTextField(
            value = input,
            onValueChange = { input = it },
            label = "搜索关键词",
            imeAction = ImeAction.Search,
            keyboardActions = KeyboardActions(onSearch = { search(input.trim()) })
        )
        DialogButton("搜索", { search(input.trim()) }, modifier = Modifier.fillMaxWidth())

        if (loading) {
            DialogText("搜索中…", hint = true)
        } else {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().height(360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(results) { result ->
                    var focused by remember { mutableStateOf(false) }
                    Text(
                        text = result.getName(),
                        color = if (focused) TvColors.Accent else TvColors.RowText,
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { loadDanmu(result) }
                            .focusable(true)
                            .onFocusChanged { focused = it.isFocused }
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}
