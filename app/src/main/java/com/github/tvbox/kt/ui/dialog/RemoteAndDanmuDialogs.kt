package com.github.tvbox.kt.ui.dialog

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.api.DanmakuApi
import com.github.tvbox.kt.util.HawkConfig
import com.orhanobut.hawk.Hawk

/** 弹幕接口配置对话框：Compose 版，保留 initWith Hawk 默认值与 IME Done 保存行为。 */
class DanmuApiDialog(context: Context) : ComposeDialog(context) {
    private var listener: OnListener? = null
    private var input by mutableStateOf(Hawk.get(HawkConfig.DANMU_API, ""))
    private val hint = getDefaultApi()

    interface OnListener {
        fun onChange(api: String)
    }

    init {
        setCanceledOnTouchOutside(false)
    }

    private fun getDefaultApi(): String {
        val api = DanmakuApi.getDisplayApiUrl()
        return if (api.isEmpty()) "请输入弹幕搜索地址" else api
    }

    private fun save(api: String) {
        DanmakuApi.setCustomApi(api)
        listener?.onChange(api)
        dismiss()
    }

    private fun saveDefault() {
        DanmakuApi.setUseDefault(true)
        listener?.onChange("")
        dismiss()
    }

    fun setOnListener(listener: OnListener?) {
        this.listener = listener
    }

    @Composable
    override fun Content() {
        val focusManager = LocalFocusManager.current
        DialogTitle("弹幕地址")
        DialogTextField(
            value = input,
            onValueChange = { input = it },
            label = "弹幕搜索地址",
            placeholder = hint,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                save(input.trim())
            })
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton("默认", { saveDefault() }, primary = false, modifier = Modifier.weight(1f))
            DialogButton("确定", { save(input.trim()) }, modifier = Modifier.weight(1f))
        }
    }
}
