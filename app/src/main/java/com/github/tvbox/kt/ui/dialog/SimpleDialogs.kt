package com.github.tvbox.kt.ui.dialog

import android.content.Context
import android.widget.TextView
import androidx.compose.runtime.Composable
import com.github.tvbox.kt.R
import com.github.tvbox.kt.cache.RoomDataManger

/** 双按钮提示对话框,Kotlin 移植(与旧版 TipDialog 一致)。 */
class TipDialog(
    context: Context,
    tip: String,
    left: String,
    right: String,
    listener: OnListener
) : BaseDialog(context) {

    interface OnListener {
        fun left()

        fun right()

        fun cancel()
    }

    init {
        setContentView(R.layout.dialog_tip)
        setCanceledOnTouchOutside(false)
        val tipInfo = findViewById<TextView>(R.id.tipInfo)
        val leftBtn = findViewById<TextView>(R.id.leftBtn)
        val rightBtn = findViewById<TextView>(R.id.rightBtn)
        tipInfo.text = tip
        leftBtn.text = left
        rightBtn.text = right
        leftBtn.setOnClickListener { listener.left() }
        rightBtn.setOnClickListener { listener.right() }
        setOnCancelListener { listener.cancel() }
    }
}

/** 清空确认对话框,Kotlin 移植(与旧版 ConfirmClearDialog 一致)。 */
class ConfirmClearDialog(
    context: Context,
    type: String,
    private val onCleared: () -> Unit = {}
) : BaseDialog(context) {
    private val tvYes: TextView
    private val tvNo: TextView

    init {
        setContentView(R.layout.dialog_confirm)
        setCanceledOnTouchOutside(true)
        tvYes = findViewById(R.id.btnConfirm)
        tvNo = findViewById(R.id.btnCancel)

        tvYes.setOnClickListener {
            // if removing all Favorites
            if (type == "Collect") {
                RoomDataManger.deleteVodCollectAll()
                // if removing all History
            } else if (type == "History") {
                RoomDataManger.deleteVodRecordAll()
            }
            onCleared()
            dismiss()
        }
        tvNo.setOnClickListener { dismiss() }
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

/** 影片简介对话框,Kotlin 移植(与旧版 DescDialog 一致)。 */
class DescDialog(context: Context) : BaseDialog(context) {

    fun setDescribe(describe: String) {
        val tvDescribe = findViewById<TextView>(R.id.describe)
        tvDescribe.text = describe
        tvDescribe.requestFocus()
        if (com.github.tvbox.kt.util.PlatformInput.touchEnabled) tvDescribe.requestFocusFromTouch()
    }
}
