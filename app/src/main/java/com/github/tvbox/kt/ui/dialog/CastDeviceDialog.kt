package com.github.tvbox.kt.ui.dialog

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.dlna.CastDevice
import com.github.tvbox.kt.dlna.CastVideo
import com.github.tvbox.kt.dlna.DLNACastManager
import com.github.tvbox.kt.player.thirdparty.RemoteTVBox
import com.github.tvbox.kt.ui.compose.TvColors
import java.io.IOException
import java.net.URLEncoder
import java.util.HashMap

/** 投屏设备选择对话框：Compose 版，内部 LazyColumn 由 scrollable=false 接管滚动。 */
class CastDeviceDialog(context: Context, private val video: CastVideo) : ComposeDialog(context) {

    override val scrollable: Boolean = false

    private val handler = Handler(Looper.getMainLooper())
    private val devices = mutableStateMapOf<String, CastDevice>()
    private var onCastListener: OnCastListener? = null
    private var searchFinished by mutableStateOf(false)

    interface OnCastListener {
        fun onCastSuccess()

        fun onCastFailed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        searchDevices()
    }

    override fun dismiss() {
        DLNACastManager.get().setDeviceListener(null)
        DLNACastManager.get().release(context)
        super.dismiss()
    }

    fun setOnCastListener(listener: OnCastListener?) {
        this.onCastListener = listener
    }

    private fun searchDevices() {
        searchFinished = false
        searchTvBoxDevices()
        searchDlnaDevices()
        handler.postDelayed({
            searchFinished = true
        }, 15000)
    }

    private fun refreshDevices() {
        handler.removeCallbacksAndMessages(null)
        DLNACastManager.get().setDeviceListener(null)
        DLNACastManager.get().release(context)
        devices.clear()
        searchDevices()
    }

    private fun searchTvBoxDevices() {
        Thread {
            RemoteTVBox.searchAvalible(object : RemoteTVBox.Callback {
                override fun found(viewHost: String, end: Boolean) {
                    handler.post { addDevice(CastDevice.tvbox(viewHost)) }
                }

                override fun fail(all: Boolean, end: Boolean) {
                    // Compose 状态由 devices / searchFinished 驱动，无需额外刷新标题。
                }
            })
        }.start()
    }

    private fun searchDlnaDevices() {
        DLNACastManager.get().setDeviceListener(object : DLNACastManager.DeviceListener {
            override fun onDeviceChanged() {
                handler.post {
                    for (device in DLNACastManager.get().devices) {
                        addDevice(device)
                    }
                }
            }
        })
        DLNACastManager.get().init(context)
        handler.postDelayed({
            DLNACastManager.get().search()
        }, 1000)
    }

    private fun addDevice(device: CastDevice) {
        devices[device.type.toString() + ":" + device.id] = device
    }

    @Composable
    override fun Content() {
        DialogTitle("投屏到设备")
        DialogText(
            "确认电视/盒子已安装TVBox或已打开DLNA投屏\n电视/盒子与手机连接在同一Wi-Fi下",
            hint = true
        )
        Box(modifier = Modifier.fillMaxWidth().height(220.dp)) {
            val found = devices.values.toList()
            if (found.isEmpty()) {
                if (!searchFinished) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfiniteProgressIndicator(color = TvColors.Accent)
                        Text("正在搜索设备...", color = TvColors.HintText, style = MiuixTheme.textStyles.body2)
                    }
                } else {
                    Text(
                        text = "未找到可用设备",
                        color = TvColors.HintText,
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(
                        count = found.size,
                        key = { index -> "${found[index].type}\u0001${found[index].id}" }
                    ) { index ->
                        val device = found[index]
                        DeviceRow(device = device, onClick = { castToDevice(device) })
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton(
                "刷新",
                { refreshDevices() },
                primary = false,
                modifier = Modifier.weight(1f)
            )
            DialogButton(
                "取消",
                { dismiss() },
                primary = false,
                modifier = Modifier.weight(1f)
            )
        }
    }

    private fun castToDevice(device: CastDevice) {
        if (device.type == CastDevice.TYPE_TVBOX) {
            castToTvBox(device)
            return
        }
        DLNACastManager.get().cast(device, video) { success, msg ->
            handleCastResult(success, msg)
        }
    }

    private fun castToTvBox(device: CastDevice) {
        try {
            val url = buildTvBoxUrl(video.url, video.headers)
            val params = HashMap<String, String>()
            params["do"] = "push"
            params["url"] = url
            RemoteTVBox.post("http://" + device.id + "/action", params, object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: IOException) {
                    handler.post { handleCastResult(false, "TVBox投屏失败") }
                }

                @Throws(IOException::class)
                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val ok: Boolean
                    try {
                        ok = response.body() != null && "ok" == response.body()!!.string()
                    } finally {
                        response.close()
                    }
                    handler.post { handleCastResult(ok, if (ok) "" else "TVBox投屏失败") }
                }
            })
        } catch (e: Exception) {
            handleCastResult(false, "TVBox投屏失败")
        }
    }

    @Throws(Exception::class)
    private fun buildTvBoxUrl(url: String, headers: HashMap<String, String>?): String {
        if (headers == null || headers.isEmpty()) return url
        val json = org.json.JSONObject(headers as Map<Any?, Any?>).toString()
        return url + "@Headers=" + URLEncoder.encode(json, "UTF-8") + "@"
    }

    private fun handleCastResult(success: Boolean, msg: String?) {
        if (success) {
            Toast.makeText(context, "投屏成功", Toast.LENGTH_SHORT).show()
            onCastListener?.onCastSuccess()
            dismiss()
        } else {
            Toast.makeText(context, if (msg.isNullOrEmpty()) "投屏失败" else msg, Toast.LENGTH_SHORT).show()
            onCastListener?.onCastFailed()
        }
    }
}

@Composable
private fun DeviceRow(device: CastDevice, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(if (focused) TvColors.PanelStrong else TvColors.PanelElevated)
            .border(
                width = 1.dp,
                color = if (focused) TvColors.Accent else Color.Transparent,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                color = TvColors.RowText,
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = (if (device.type == CastDevice.TYPE_DLNA) "DLNA  " else "TVBox  ") + device.id,
                color = TvColors.HintText,
                style = MiuixTheme.textStyles.footnote2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
