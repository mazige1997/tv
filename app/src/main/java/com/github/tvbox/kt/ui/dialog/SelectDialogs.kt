package com.github.tvbox.kt.ui.dialog

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.recyclerview.widget.DiffUtil
import com.github.tvbox.kt.R
import com.github.tvbox.kt.server.ControlManager
import com.github.tvbox.kt.ui.adapter.ApiHistoryDialogAdapter
import com.github.tvbox.kt.ui.adapter.SelectDialogAdapter
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.ui.tv.widget.QRCodeGen
import com.github.tvbox.kt.util.HistoryHelper

/**
 * 通用选择对话框：Compose 版。
 *
 * 公开 API（setTip / setAdapter 全签名）保持不变，调用方零改动；
 * DiffUtil.ItemCallback 参数保留但不使用——LazyColumn 自带差分。
 * 内部含 LazyColumn，故覆写 scrollable=false 关闭外层滚动。
 */
open class SelectDialog<T>(context: Context) : ComposeDialog(context) {

    override val scrollable: Boolean = false

    private var tipState by mutableStateOf("")
    private var items by mutableStateOf<List<T>>(emptyList())
    private var selected by mutableStateOf(0)
    private var display: (T) -> String = { it.toString() }
    private var click: ((T, Int) -> Unit)? = null
    private val focusRequester = FocusRequester()

    constructor(context: Context, resId: Int) : this(context) {
        // 兼容旧签名；resId 在 Compose 版不再使用（无调用方传入）。
    }

    fun setTip(tip: String) {
        this.tipState = tip
    }

    fun setAdapter(
        sourceBeanSelectDialogInterface: SelectDialogAdapter.SelectDialogInterface<T>,
        sourceBeanItemCallback: DiffUtil.ItemCallback<T>,
        data: List<T>,
        select: Int
    ) {
        this.items = data
        this.selected = if (data.isEmpty()) 0 else select.coerceIn(data.indices)
        this.display = { sourceBeanSelectDialogInterface.getDisplay(it) }
        this.click = { value, pos -> sourceBeanSelectDialogInterface.click(value, pos) }
    }

    @Composable
    override fun Content() {
        val listState = rememberLazyListState()
        DialogTitle(tipState)
        LaunchedEffect(selected) {
            if (selected > 0) listState.animateScrollToItem(selected)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(360.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(
                count = items.size,
                key = { pos -> "${display(items[pos])}\u0001$pos" }
            ) { pos ->
                val item = items[pos]
                val isSelected = pos == selected
                SelectRow(
                    text = display(item),
                    selected = isSelected,
                    focusRequester = if (pos == selected) focusRequester else null,
                    onClick = {
                        // 是否 dismiss 由调用方决定，与原 View 版行为一致
                        click?.invoke(item, pos)
                    }
                )
                if (isSelected) {
                    LaunchedEffect(Unit) {
                        runCatching { focusRequester.requestFocus() }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectRow(
    text: String,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(
            when {
                focused -> TvColors.PanelStrong
                selected -> TvColors.PanelElevated
                else -> Color.Transparent
            }
        )
        .border(
            width = if (focused || selected) 1.dp else 0.dp,
            color = if (focused) TvColors.Accent else TvColors.StrokeIdle,
            shape = RoundedCornerShape(8.dp)
        )
        .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        .focusable(true)
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) modifier = modifier.focusRequester(focusRequester)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            color = if (selected) TvColors.Accent else TvColors.RowText,
            style = MiuixTheme.textStyles.body2,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        if (selected) {
            Text(
                text = "✓",
                color = TvColors.Accent,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    }
}

/** 直播分组密码对话框：Compose 版。 */
class LivePasswordDialog(context: Context) : ComposeDialog(context) {
    private var password by mutableStateOf("")
    private var listener: OnListener? = null

    interface OnListener {
        fun onChange(password: String)
        fun onCancel()
    }

    init {
        if (context is Activity) setOwnerActivity(context)
    }

    override fun onBackPressed() {
        super.onBackPressed()
        listener?.onCancel()
        dismiss()
    }

    fun setOnListener(listener: OnListener?) {
        this.listener = listener
    }

    @Composable
    override fun Content() {
        DialogTitle("直播分组密码")
        DialogTextField(
            value = password,
            onValueChange = { password = it },
            label = "密码",
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { submit() })
        )
        DialogButton("确定", { submit() }, modifier = Modifier.fillMaxWidth())
    }

    private fun submit() {
        val value = password.trim()
        if (value.isNotEmpty()) {
            listener?.onChange(value)
            dismiss()
        }
    }
}

/** 遥控二维码对话框：Compose 版，宽度由基类统一约束，避免 mm 尺寸在 mobile 溢出。 */
class RemoteDialog(context: Context) : ComposeDialog(context) {

    init {
        setCanceledOnTouchOutside(false)
    }

    @Composable
    override fun Content() {
        val address = ControlManager.get().getAddress(false)
        val qrPx = with(LocalDensity.current) { 220.dp.roundToPx() }.coerceAtLeast(480)
        val bitmap = remember(address, qrPx) {
            QRCodeGen.generateBitmap(address, qrPx, qrPx)
        }
        // 二维码水平居中,白底圆角托底保证可扫码
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "遥控二维码",
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                )
            } else {
                DialogText("二维码生成失败", hint = true)
            }
        }
        // 说明与地址拆成两段且居中,避免"地址"二字被挤到单独一行
        Text(
            text = "手机/电脑扫描上方二维码，或浏览器访问",
            color = TvColors.RowText,
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = address,
            color = MiuixTheme.colorScheme.primary,
            style = MiuixTheme.textStyles.body2,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 接口历史对话框：Compose 版，行尾删除；del 回调只负责持久化，UI 本地维护。 */
class ApiHistoryDialog(context: Context) : ComposeDialog(context, R.style.CustomDialogStyleDim) {

    override val scrollable: Boolean = false

    private var tipState by mutableStateOf("")
    private var click: ((String) -> Unit)? = null
    private var del: ((String, ArrayList<String>) -> Unit)? = null
    private val history = mutableStateListOf<String>()
    private var selected = 0

    fun setTip(tip: String) {
        this.tipState = tip
    }

    fun setAdapter(
        sourceBeanSelectDialogInterface: ApiHistoryDialogAdapter.SelectDialogInterface,
        data: List<String>,
        select: Int
    ) {
        history.clear()
        history.addAll(data)
        selected = if (data.isEmpty()) 0 else select.coerceIn(data.indices)
        click = { value -> sourceBeanSelectDialogInterface.click(value) }
        del = { value, updated -> sourceBeanSelectDialogInterface.del(value, updated) }
    }

    @Composable
    override fun Content() {
        val listState = rememberLazyListState()
        DialogTitle(tipState)
        LaunchedEffect(selected) {
            if (selected > 0) listState.animateScrollToItem(selected)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(360.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(
                count = history.size,
                key = { pos -> "${history[pos]}\u0001$pos" }
            ) { pos ->
                val value = history[pos]
                var display = if (HistoryHelper.isApiLineSource(value)) "[仓] $value" else value
                if (pos == selected) display = "√ $display"
                HistoryRow(
                    text = display,
                    selected = pos == selected,
                    onClick = { click?.invoke(value) },
                    onDelete = {
                        history.removeAt(pos)
                        del?.invoke(value, ArrayList(history))
                    }
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    focused -> TvColors.PanelStrong
                    selected -> TvColors.PanelElevated
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (focused || selected) 1.dp else 0.dp,
                color = if (focused) TvColors.Accent else TvColors.StrokeIdle,
                shape = RoundedCornerShape(8.dp)
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = if (selected) TvColors.Accent else TvColors.RowText,
            style = MiuixTheme.textStyles.body2,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "删除", tint = TvColors.HintText)
        }
    }
}
