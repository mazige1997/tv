package com.github.tvbox.kt.ui.dialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.R
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.util.SubtitleHelper

/**
 * 字幕设置对话框：Compose 版。
 *
 * 调用方会直接写 `subtitleDialog.selectInternal.visibility = ...`，故保留同名字段，
 * 用 [VisibilityBridge] 覆写 setVisibility 同步到 Compose state，保持行为一致。
 */
class SubtitleDialog(context: Context) : ComposeDialog(context) {

    /** 兼容调用方直接访问 .visibility 的桥接 View（不参与真实渲染）。 */
    val selectInternal: View = VisibilityBridge(context)

    private var internalVisible by mutableStateOf(true)
    private var exoInternalSubtitle = false

    private var sizeText by mutableStateOf("")
    private var timeText by mutableStateOf("0")
    private var styleOneText by mutableStateOf("字幕样式一")
    private var styleTwoText by mutableStateOf("字幕样式二")
    private var positionText by mutableStateOf("")
    private var timeHint by mutableStateOf("字幕延时仅对外挂字幕有效")

    private var mSearchSubtitleListener: SearchSubtitleListener? = null
    private var mLocalFileChooserListener: LocalFileChooserListener? = null
    private var mSubtitleViewListener: SubtitleViewListener? = null

    /** 覆写 setVisibility，把调用方的可见性设置同步到 Compose 状态。 */
    private inner class VisibilityBridge(ctx: Context) : View(ctx) {
        override fun setVisibility(visibility: Int) {
            super.setVisibility(visibility)
            internalVisible = visibility == View.VISIBLE
        }
    }

    init {
        if (context is Activity) setOwnerActivity(context)
        refreshFromHelper()
    }

    private fun activity(): Activity = ownerActivity ?: (context as Activity)

    private fun refreshFromHelper() {
        sizeText = if (exoInternalSubtitle) {
            "${SubtitleHelper.getExoSubtitleScale()}%"
        } else {
            SubtitleHelper.getTextSize(activity()).toString()
        }
        val delay = SubtitleHelper.getTimeDelay()
        timeText = if (delay != 0) (delay / 1000.0).toString() else "0"
        positionText = run {
            val p = SubtitleHelper.getExoSubtitlePosition()
            if (p == 0.0f) "0" else "$p%"
        }
    }

    fun setExoInternalSubtitle(exoInternalSubtitle: Boolean) {
        this.exoInternalSubtitle = exoInternalSubtitle
        if (exoInternalSubtitle) {
            styleOneText = "字幕上移"
            styleTwoText = "字幕下移"
            timeHint = "字幕延时对内置字幕有效"
        } else {
            styleOneText = "字幕样式一"
            styleTwoText = "字幕样式二"
            positionText = ""
            timeHint = "字幕延时仅对外挂字幕有效"
        }
        refreshFromHelper()
    }

    fun setLocalFileChooserListener(l: LocalFileChooserListener?) { mLocalFileChooserListener = l }
    fun setSearchSubtitleListener(l: SearchSubtitleListener?) { mSearchSubtitleListener = l }
    fun setSubtitleViewListener(l: SubtitleViewListener?) { mSubtitleViewListener = l }

    interface LocalFileChooserListener { fun openLocalFileChooserDialog() }
    interface SearchSubtitleListener { fun openSearchSubtitleDialog() }
    interface SubtitleViewListener {
        fun setTextSize(size: Int)
        fun setSubtitleDelay(milliseconds: Int)
        fun selectInternalSubtitle()
        fun setTextStyle(style: Int)
        fun setSubtitleScale(scale: Int)
        fun moveSubtitle(offset: Float)
    }

    @Composable
    override fun Content() {
        DialogTitle("字幕设置")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (internalVisible) {
                DialogButton("内置字幕", {
                    dismiss()
                    mSubtitleViewListener?.selectInternalSubtitle()
                }, primary = false, modifier = Modifier.weight(1f))
            }
            DialogButton("本地", {
                dismiss()
                mLocalFileChooserListener?.openLocalFileChooserDialog()
            }, primary = false, modifier = Modifier.weight(1f))
            DialogButton("在线", {
                dismiss()
                mSearchSubtitleListener?.openSearchSubtitleDialog()
            }, primary = false, modifier = Modifier.weight(1f))
        }

        // 字号 / 缩放
        StepperRow("字幕大小", sizeText,
            onMinus = { adjustSize(-1) }, onPlus = { adjustSize(1) })

        // 延时
        StepperRow("字幕延时", timeText,
            onMinus = { adjustTime(-0.5) }, onPlus = { adjustTime(0.5) })

        if (exoInternalSubtitle) {
            DialogTextCompat(timeHint)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DialogButton(styleOneText, { adjustPosition(0.5f) }, primary = false, modifier = Modifier.weight(1f))
                DialogButton(styleTwoText, { adjustPosition(-0.5f) }, primary = false, modifier = Modifier.weight(1f))
            }
            DialogTextCompat("位置: $positionText", hint = true)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DialogButton("样式一", { applyStyle(0) }, primary = false, modifier = Modifier.weight(1f))
                DialogButton("样式二", { applyStyle(1) }, primary = false, modifier = Modifier.weight(1f))
            }
            DialogTextCompat(timeHint, hint = true)
        }
    }

    @Composable
    private fun DialogTextCompat(text: String, hint: Boolean = false) {
        Text(
            text = text,
            color = if (hint) TvColors.HintText else TvColors.RowText,
            style = MiuixTheme.textStyles.body2
        )
    }

    @Composable
    private fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DialogButton("−", onMinus, primary = false)
            Text(
                text = "$label: $value",
                color = TvColors.RowText,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.weight(1f)
            )
            DialogButton("＋", onPlus, primary = false)
        }
    }

    private fun adjustSize(delta: Int) {
        if (exoInternalSubtitle) {
            val scale = (SubtitleHelper.getExoSubtitleScale() + delta * 5).coerceIn(50, 200)
            SubtitleHelper.setExoSubtitleScale(scale)
            sizeText = "$scale%"
            mSubtitleViewListener?.setSubtitleScale(scale)
        } else {
            val size = (SubtitleHelper.getTextSize(activity()) + delta * 2).coerceIn(12, 60)
            SubtitleHelper.setTextSize(size)
            sizeText = size.toString()
            mSubtitleViewListener?.setTextSize(size)
        }
    }

    private fun adjustTime(delta: Double) {
        val delay = SubtitleHelper.getTimeDelay() + (delta * 1000).toInt()
        SubtitleHelper.setTimeDelay(delay)
        timeText = if (delay == 0) "0" else (delay / 1000.0).toString()
        mSubtitleViewListener?.setSubtitleDelay((delta * 1000).toInt())
    }

    private fun adjustPosition(delta: Float) {
        val position = (SubtitleHelper.getExoSubtitlePosition() + delta).coerceIn(-80.0f, 80.0f)
        SubtitleHelper.setExoSubtitlePosition(position)
        positionText = if (position == 0.0f) "0" else "$position%"
        mSubtitleViewListener?.moveSubtitle(position)
    }

    private fun applyStyle(style: Int) {
        dismiss()
        mSubtitleViewListener?.setTextStyle(style)
        Toast.makeText(context, "设置样式成功", Toast.LENGTH_SHORT).show()
    }
}
