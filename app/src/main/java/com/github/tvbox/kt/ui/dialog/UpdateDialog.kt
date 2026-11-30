package com.github.tvbox.kt.ui.dialog

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.util.UpdateChecker

/** 更新信息对话框:展示最新版本信息并跳转 Release 页,不下载、不安装。 */
class UpdateDialog(
    context: Context,
    private val release: UpdateChecker.Release,
    private val currentVersion: String
) : ComposeDialog(context) {

    init {
        setCanceledOnTouchOutside(true)
    }

    @Composable
    override fun Content() {
        val downloadFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { downloadFocus.requestFocus() }

        DialogTitle("检查更新")
        DialogText("当前版本：$currentVersion")
        DialogText("最新版本：${release.tag}")
        DialogText("发布时间：${release.publishedAt}")
        DialogText(release.notes.trim().ifEmpty { "暂无更新说明" }, hint = true)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton(
                text = "前往下载",
                onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)))
                    } catch (t: Throwable) {
                        Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
                    }
                    dismiss()
                },
                modifier = Modifier.weight(1f),
                focusRequester = downloadFocus
            )
            DialogButton(
                text = "取消",
                onClick = { dismiss() },
                primary = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
