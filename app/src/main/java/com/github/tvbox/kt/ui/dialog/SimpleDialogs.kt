package com.github.tvbox.kt.ui.dialog

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.cache.RoomDataManger
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 双按钮提示对话框：Compose 版。 */
class TipDialog(
    context: Context,
    tip: String,
    left: String,
    right: String,
    private val listener: OnListener
) : ComposeDialog(context) {

    interface OnListener {
        fun left()
        fun right()
        fun cancel()
    }

    private val tipText = tip
    private val leftText = left
    private val rightText = right

    init {
        setCanceledOnTouchOutside(false)
        setOnCancelListener { listener.cancel() }
    }

    @Composable
    override fun Content() {
        DialogText(tipText)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton(leftText, { listener.left() }, primary = false, modifier = Modifier.weight(1f))
            DialogButton(rightText, { listener.right() }, modifier = Modifier.weight(1f))
        }
    }
}

/** 清空确认对话框：Compose 版，保留 Collect/History 全量删除副作用。 */
class ConfirmClearDialog(
    context: Context,
    private val type: String,
    private val onCleared: () -> Unit = {}
) : ComposeDialog(context) {

    init {
        setCanceledOnTouchOutside(true)
    }

    private fun confirm() {
        if (type == "Collect") {
            RoomDataManger.deleteVodCollectAll()
        } else if (type == "History") {
            RoomDataManger.deleteVodRecordAll()
        }
        onCleared()
        dismiss()
    }

    @Composable
    override fun Content() {
        DialogTitle("确定全部删除 ?")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton("是", { confirm() }, modifier = Modifier.weight(1f))
            DialogButton("否", { dismiss() }, primary = false, modifier = Modifier.weight(1f))
        }
    }
}

/** 关于对话框：Compose 版，文案集中到 Kotlin，不再依赖 mm 尺寸 XML。 */
class AboutDialog(context: Context) : ComposeDialog(context) {
    @Composable
    override fun Content() {
        DialogTitle("关于")
        DialogText(ABOUT_TEXT)
    }

    companion object {
        const val ABOUT_TEXT =
            "20261111-1518\n\n" +
                "本软件只提供聚合展示功能，所有资源来自网上, 软件不参与任何制作, 上传, 储存, 下载等内容. " +
                "软件仅供学习参考, 请于安装后24小时内删除。\n\n" +
                "打包分发请保留出处\n" +
                "https://github.com/CatVodTVOfficial/TVBoxOSC\n" +
                "https://github.com/q215613905/TVBoxOS"
    }
}

/** 影片简介对话框：Compose 版，纯文本展示。 */
class DescDialog(context: Context) : ComposeDialog(context) {
    private var describeState by mutableStateOf("")

    fun setDescribe(describe: String) {
        this.describeState = describe
    }

    @Composable
    override fun Content() {
        DialogTitle("影片简介")
        DialogText(describeState)
    }
}
