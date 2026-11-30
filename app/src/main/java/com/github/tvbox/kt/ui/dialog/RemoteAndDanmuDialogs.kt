package com.github.tvbox.kt.ui.dialog

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.recyclerview.widget.DiffUtil
import com.github.tvbox.kt.api.DanmakuApi
import com.github.tvbox.kt.event.RefreshEvent
import com.github.tvbox.kt.player.thirdparty.RemoteTVBox
import com.github.tvbox.kt.ui.adapter.SelectDialogAdapter
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.ui.fragment.ModelSettingFragment
import com.github.tvbox.kt.util.HawkConfig
import com.orhanobut.hawk.Hawk
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/** 附近 TVBox 搜索对话框：Compose 版，保留原 LoadSir 对应的状态 API。 */
class SearchRemoteTvDialog(context: Context) : ComposeDialog(context) {

    private enum class SearchState { LOADING, EMPTY, SUCCESS }

    private var tip by mutableStateOf("")
    private var state by mutableStateOf(SearchState.LOADING)

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun refresh(event: RefreshEvent) {
        if (event.type == RefreshEvent.TYPE_SETTING_SEARCH_TV) {
            showRemoteTvDialog(ModelSettingFragment.foundRemoteTv)
        }
    }

    fun setTip(tip: String) {
        this.tip = tip
        showLoading()
    }

    fun showLoading() {
        state = SearchState.LOADING
    }

    fun showEmpty() {
        state = SearchState.EMPTY
    }

    fun showSuccess() {
        state = SearchState.SUCCESS
    }

    @Composable
    override fun Content() {
        DialogTitle(tip)
        Box(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            when (state) {
                SearchState.LOADING -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(color = TvColors.Accent)
                    Text("正在搜索附近TVBox...", color = TvColors.HintText, fontSize = 14.sp)
                }
                SearchState.EMPTY -> Text("未找到附近TVBox", color = TvColors.HintText, fontSize = 14.sp)
                SearchState.SUCCESS -> Text("已找到附近TVBox", color = TvColors.HintText, fontSize = 14.sp)
            }
        }
    }

    private fun showRemoteTvDialog(found: Boolean) {
        if (!found) {
            ModelSettingFragment.loadingSearchRemoteTvDialog?.showEmpty()
            Toast.makeText(context, "未找到附近TVBox", Toast.LENGTH_SHORT).show()
            return
        }
        ModelSettingFragment.loadingSearchRemoteTvDialog?.dismiss()
        val remoteTvHostList = ModelSettingFragment.remoteTvHostList ?: return
        RemoteTVBox.setAvalible(remoteTvHostList[0])
        val dialog = SelectDialog<String>(context)
        dialog.setTip("附近TVBox")
        val defaultPos = 0
        dialog.setAdapter(
            object : SelectDialogAdapter.SelectDialogInterface<String> {
                override fun click(value: String, pos: Int) {
                    RemoteTVBox.setAvalible(value)
                    Toast.makeText(context, "设置成功", Toast.LENGTH_SHORT).show()
                }

                override fun getDisplay(`val`: String): String {
                    return `val`
                }
            },
            object : DiffUtil.ItemCallback<String>() {
                override fun areItemsTheSame(oldItem: String, newItem: String): Boolean {
                    return oldItem == newItem
                }

                override fun areContentsTheSame(oldItem: String, newItem: String): Boolean {
                    return oldItem == newItem
                }
            },
            remoteTvHostList, defaultPos
        )
        dialog.show()
    }
}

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
