package com.github.tvbox.kt.ui.dialog

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Checkbox
import androidx.compose.ui.state.ToggleableState
import top.yukonga.miuix.kmp.basic.CheckboxDefaults
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.bean.SourceBean
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.util.SearchHelper

/**
 * 搜索源勾选对话框：Compose 版。
 *
 * 保留调用方直接访问的 mSourceList 字段与 setMSourceList；
 * dismiss 时把勾选结果写回 SearchHelper（原 setMCheckedSources 的副作用）。
 */
class SearchCheckboxDialog(
    context: Context,
    sourceList: List<SourceBean>?,
    checkedSources: HashMap<String, String>?
) : ComposeDialog(context) {

    override val scrollable: Boolean = false

    @JvmField
    var mSourceList: List<SourceBean>? = sourceList

    // Compose 状态：勾选 key 集合，初值来自外部 map
    private val checked = mutableStateListOf<String>().apply {
        checkedSources?.keys?.let { addAll(it) }
    }

    init {
        if (context is Activity) setOwnerActivity(context)
        setCanceledOnTouchOutside(false)
        setCancelable(true)
    }

    override fun dismiss() {
        // 原 adapter.setMCheckedSources() 的副作用：持久化勾选结果与「是否全选」
        val map = HashMap<String, String>()
        checked.forEach { map[it] = "1" }
        SearchHelper.putCheckedSources(map, (mSourceList?.size ?: 0) == map.size)
        super.dismiss()
    }

    fun setMSourceList(sourceBeanList: List<SourceBean>?) {
        mSourceList = sourceBeanList
    }

    @Composable
    override fun Content() {
        DialogTitle("搜索源选择")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton("全选", {
                checked.clear()
                mSourceList?.forEach { checked.add(it.key) }
            }, primary = false, modifier = Modifier.weight(1f))
            DialogButton("清空", { checked.clear() }, primary = false, modifier = Modifier.weight(1f))
        }
        val sources = mSourceList ?: emptyList()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 140.dp),
            modifier = Modifier.fillMaxWidth().height(360.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(sources, key = { it.key }) { source ->
                SourceCheckRow(
                    name = source.name,
                    checked = source.key in checked,
                    onToggle = { isChecked ->
                        if (isChecked) {
                            if (source.key !in checked) checked.add(source.key)
                        } else {
                            checked.remove(source.key)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SourceCheckRow(name: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            onClick = null,
            colors = CheckboxDefaults.checkboxColors(
                checkedBackgroundColor = TvColors.Accent,
                uncheckedBackgroundColor = TvColors.HintText,
            ),
        )
        Text(name, color = TvColors.RowText, style = MiuixTheme.textStyles.footnote1)
    }
}
