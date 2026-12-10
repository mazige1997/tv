package com.github.tvbox.kt.callback

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.ui.compose.AppTheme
import com.github.tvbox.kt.ui.compose.LoadingIndicator
import com.kingja.loadsir.callback.Callback
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * LoadSir 状态页统一用 ComposeView 承载,彻底移除传统 XML 布局。
 *
 * LoadSir 的 Callback.copy() 依赖序列化,因此 Callback 子类不能持有不可序列化的字段;
 * 状态视图在 onBuildView() 里现场创建并返回,不进字段,序列化安全。
 */
private fun stateComposeView(context: Context, content: @Composable () -> Unit): View =
    ComposeView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setContent {
            AppTheme { content() }
        }
    }

/** LoadSir 空态页：Miuix 语义色单行提示。 */
class EmptyCallback : Callback() {
    override fun onCreateView(): Int = 0

    override fun onBuildView(context: Context): View = stateComposeView(context) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "暂无数据",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/** LoadSir 加载页：Miuix 未定进度指示器。 */
class LoadingCallback : Callback() {
    override fun onCreateView(): Int = 0

    override fun onBuildView(context: Context): View = stateComposeView(context) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator(modifier = Modifier.size(48.dp))
        }
    }
}
