package com.github.tvbox.kt.ui.dialog

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentDialog
import com.github.tvbox.kt.R
import xyz.doikki.videoplayer.util.CutoutUtil

/**
 * 对话框基类(沉浸式 + 防泄漏),Kotlin 移植(与旧版 BaseDialog 一致)。
 *
 * 继承 ComponentDialog 而非原生 Dialog:ComponentDialog 在 setContentView 时会自动
 * 把自身的 LifecycleOwner / SavedStateRegistryOwner / ViewModelStoreOwner 绑定到
 * decorView,这是 Dialog 内使用 ComposeView 的必要前提(原生 Dialog 不做这件事,
 * ComposeView 首次 attach 会抛 ViewTreeLifecycleOwner not found)。它自带独立的
 * LifecycleRegistry,能正确响应 ON_CREATE/START/STOP,比手动复用 Activity 的 owner 更稳。
 */
open class BaseDialog : ComponentDialog {

    constructor(context: Context) : super(context, R.style.CustomDialogStyle)

    constructor(context: Context, customDialogStyle: Int) : super(context, customDialogStyle)

    override fun onCreate(savedInstanceState: Bundle?) {
        CutoutUtil.adaptCutoutAboveAndroidP(this, true) // 设置刘海
        super.onCreate(savedInstanceState)
    }

    override fun show() {
        if (isContextInvalid()) {
            return
        }
        window!!.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )
        super.show()
        hideSysBar()
        window!!.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        // 部分 TV/盒子清除 NOT_FOCUSABLE 后不会自动把焦点交给 Dialog，
        // 会导致返回键穿透到 Activity，表现为弹窗刚打开就退回上一页。
        window!!.decorView.post {
            window?.decorView?.requestFocus()
        }
    }

    private fun isContextInvalid(): Boolean {
        val context = context ?: return false
        if (context !is Activity) {
            return false
        }
        return context.isFinishing || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && context.isDestroyed)
    }

    private fun hideSysBar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            var uiOptions = window!!.decorView.systemUiVisibility
            uiOptions = uiOptions or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            uiOptions = uiOptions or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            uiOptions = uiOptions or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            uiOptions = uiOptions or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            uiOptions = uiOptions or View.SYSTEM_UI_FLAG_FULLSCREEN
            uiOptions = uiOptions or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            window!!.decorView.systemUiVisibility = uiOptions
        }
    }
}
