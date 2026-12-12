package com.github.tvbox.kt.ui.dialog

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardActions
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.event.RefreshEvent
import com.github.tvbox.kt.server.ControlManager
import com.github.tvbox.kt.ui.adapter.ApiHistoryDialogAdapter
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.ui.tv.widget.QRCodeGen
import com.github.tvbox.kt.util.HawkConfig
import com.github.tvbox.kt.util.HistoryHelper
import com.github.tvbox.kt.util.PlatformInput
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.Permission
import com.hjq.permissions.XXPermissions
import com.orhanobut.hawk.Hawk
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import java.util.ArrayList

/** 配置地址对话框：Compose 版，一套 UI 覆盖 TV/mobile，二维码仅 TV 显示。 */
class ApiDialog(context: Context) : ComposeDialog(context) {

    private var listener: OnListener? = null
    private var apiText by mutableStateOf(Hawk.get(HawkConfig.API_URL, ""))
    private var liveText by mutableStateOf(
        Hawk.get(HawkConfig.LIVE_API_URL, Hawk.get(HawkConfig.API_URL, ""))
    )
    private val apiFocus = FocusRequester()
    private val liveFocus = FocusRequester()
    private val confirmFocus = FocusRequester()

    interface OnListener {
        fun onchange(api: String)
        fun onLocalConfig(live: Boolean)
    }

    init {
        setCanceledOnTouchOutside(false)
    }

    /** 由调用方注册 EventBus；Compose 状态更新后自动重组。 */
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun refresh(event: RefreshEvent) {
        when (event.type) {
            RefreshEvent.TYPE_API_URL_CHANGE -> {
                val value = event.obj as? String ?: ""
                apiText = value
                liveText = value
            }
            RefreshEvent.TYPE_LIVE_API_URL_CHANGE -> {
                liveText = event.obj as? String ?: ""
            }
        }
    }

    @Composable
    override fun Content() {
        val focusManager = LocalFocusManager.current
        LaunchedEffect(Unit) {
            // TV 打开弹窗时显式把焦点放到地址框，避免打开弹窗的 KeyUp 落到按钮上。
            runCatching { apiFocus.requestFocus() }
        }
        DialogTitle("配置地址")
        if (PlatformInput.isTv) QRCodeBlock()

        DialogTextField(
            value = apiText,
            onValueChange = { apiText = it },
            label = "点播地址",
            imeAction = ImeAction.Next,
            focusRequester = apiFocus,
            keyboardActions = KeyboardActions(onNext = { liveFocus.requestFocus() })
        )
        DialogTextField(
            value = liveText,
            onValueChange = { liveText = it },
            label = "直播地址",
            imeAction = ImeAction.Done,
            focusRequester = liveFocus,
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                confirmFocus.requestFocus()
            })
        )

        // 两列网格：中文四字标签不再被三等分挤压换行，手机/TV 都保持单行。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DialogButton("历史", { showHistory() }, primary = false, modifier = Modifier.weight(1f))
            DialogButton("本地点播", { listener?.onLocalConfig(false) }, primary = false, modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DialogButton("本地直播", { listener?.onLocalConfig(true) }, primary = false, modifier = Modifier.weight(1f))
            if (PlatformInput.isTv) {
                DialogButton("存储权限", { requestStorage() }, primary = false, modifier = Modifier.weight(1f))
            } else {
                // 手机端无存储权限项：用等宽占位保持两列网格对齐。
                Spacer(modifier = Modifier.weight(1f))
            }
        }
        DialogButton(
            text = "确定",
            onClick = { saveAndDismiss() },
            focusRequester = confirmFocus,
            modifier = Modifier.fillMaxWidth()
        )
    }

    @Composable
    private fun QRCodeBlock() {
        val address = ControlManager.get().getAddress(false)
        val qrPx = with(LocalDensity.current) { 112.dp.roundToPx() }.coerceAtLeast(360)
        val bitmap = remember(address, qrPx) {
            QRCodeGen.generateBitmap(address + "api.html", qrPx, qrPx)
        }
        // 二维码与说明横排,把这一块的高度从 ~184dp 压到 112dp,
        // 让整个配置面板一屏放得下,不再触发 verticalScroll 把二维码裁掉/压扁。
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "配置二维码",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(112.dp)
                )
            } else {
                DialogText("二维码生成失败", hint = true)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "扫码配置或浏览器访问:\n$address",
                color = TvColors.HintText,
                style = MiuixTheme.textStyles.footnote2,
                lineHeight = 20.sp
            )
        }
    }

    private fun showHistory() {
        val history = Hawk.get(HawkConfig.LIVE_API_HISTORY, ArrayList<String>())
        if (history.isEmpty()) {
            Toast.makeText(context, "直播历史为空", Toast.LENGTH_SHORT).show()
            return
        }
        val current = Hawk.get(HawkConfig.LIVE_API_URL, "")
        val idx = if (history.contains(current)) history.indexOf(current) else 0
        val dialog = ApiHistoryDialog(context)
        dialog.setTip("直播历史配置")
        dialog.setAdapter(object : ApiHistoryDialogAdapter.SelectDialogInterface {
            override fun click(value: String) {
                liveText = value
                Hawk.put(HawkConfig.LIVE_API_URL, value)
                dialog.dismiss()
            }

            override fun del(value: String, data: ArrayList<String>) {
                Hawk.put(HawkConfig.LIVE_API_HISTORY, data)
            }
        }, history, idx)
        dialog.show()
    }

    private fun requestStorage() {
        if (XXPermissions.isGranted(context, Permission.Group.STORAGE)) {
            Toast.makeText(context, "已获得存储权限", Toast.LENGTH_SHORT).show()
        } else {
            XXPermissions.with(context)
                .permission(Permission.Group.STORAGE)
                .request(object : OnPermissionCallback {
                    override fun onGranted(permissions: MutableList<String>, all: Boolean) {
                        if (all) Toast.makeText(context, "已获得存储权限", Toast.LENGTH_SHORT).show()
                    }

                    override fun onDenied(permissions: MutableList<String>, never: Boolean) {
                        if (never) {
                            Toast.makeText(context, "获取存储权限失败,请在系统设置中开启", Toast.LENGTH_SHORT).show()
                            XXPermissions.startPermissionActivity(context as Activity, permissions)
                        } else {
                            Toast.makeText(context, "获取存储权限失败", Toast.LENGTH_SHORT).show()
                        }
                    }
                })
        }
    }

    private fun saveAndDismiss() {
        val oldApi = Hawk.get(HawkConfig.API_URL, "")
        val oldLiveApi = Hawk.get(HawkConfig.LIVE_API_URL, oldApi)
        val newApi = apiText.trim()
        var newLiveApi = liveText.trim()
        if (newApi.isNotEmpty()) {
            HistoryHelper.setApiHistory(newApi)
            if (newApi != oldApi) {
                liveText = newApi
                newLiveApi = newApi
            }
        }
        if (newLiveApi.isNotEmpty()) {
            HistoryHelper.setLiveApiHistory(newLiveApi)
        }
        Hawk.put(HawkConfig.LIVE_API_URL, newLiveApi)
        // 只有地址真正变化才触发重载，避免打开弹窗/误触“确定”直接把设置页带回首页。
        if (newApi != oldApi || newLiveApi != oldLiveApi) {
            listener?.onchange(newApi)
        }
        dismiss()
    }

    fun setOnListener(listener: OnListener?) {
        this.listener = listener
    }

    fun setLocalApi(api: String, live: Boolean) {
        if (live) liveText = api else apiText = api
    }
}
