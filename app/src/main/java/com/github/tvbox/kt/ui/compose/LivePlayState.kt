package com.github.tvbox.kt.ui.compose

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 直播频道分组 UI 快照。 */
data class LiveGroupUi(
    val index: Int,
    val name: String,
    val locked: Boolean = false,
)

/** 直播频道条目 UI 快照。 */
data class LiveChannelUi(
    val index: Int,
    val num: String,
    val name: String,
    val source: String,
)

/** 直播 EPG 条目 UI 快照。 */
data class LiveEpgUi(
    val index: Int,
    val time: String,
    val title: String,
    val isPlaying: Boolean = false,
    val canBack: Boolean = false,
)

/** 直播设置分组 UI 快照。 */
data class LiveSettingGroupUi(
    val index: Int,
    val name: String,
)

/** 直播设置项 UI 快照。 */
data class LiveSettingItemUi(
    val index: Int,
    val name: String,
    val selected: Boolean = false,
)

/** 列表滚动/定位请求，token 递增保证同一 index 可重复触发。 */
data class LiveScrollReq(val index: Int = -1, val token: Long = 0L)

/**
 * 直播播放页 UI 状态容器。
 *
 * 直播页业务逻辑(EPG 请求/解析、频道加载、换源、回看、密码、播放器切换)仍留在
 * LivePlayActivity;本类只承载"页面该长什么样"的可观察状态。Activity 把所有
 * 命令式 View 操作改为更新这里的字段,Compose 侧 [LivePlayScreen] 订阅重组。
 */
class LivePlayUiState {

    // ---- 频道分组 ----
    val groups = mutableStateListOf<LiveGroupUi>()
    var selectedGroup by mutableStateOf(-1)
    var focusedGroup by mutableStateOf(-1)

    // ---- 频道列表 ----
    val channels = mutableStateListOf<LiveChannelUi>()
    var selectedChannel by mutableStateOf(-1)
    var focusedChannel by mutableStateOf(-1)

    // ---- EPG ----
    val epgs = mutableStateListOf<LiveEpgUi>()
    var selectedEpg by mutableStateOf(-1)
    var focusedEpg by mutableStateOf(-1)
    var epgHasData by mutableStateOf(false)
    var epgCanBack by mutableStateOf(false)

    // ---- 设置面板 ----
    val settingGroups = mutableStateListOf<LiveSettingGroupUi>()
    var selectedSettingGroup by mutableStateOf(-1)
    var focusedSettingGroup by mutableStateOf(-1)
    val settingItems = mutableStateListOf<LiveSettingItemUi>()
    var selectedSettingItem by mutableStateOf(-1)
    var focusedSettingItem by mutableStateOf(-1)

    // ---- 面板可见性 ----
    var showChannelPanel by mutableStateOf(false)
    var showSettingPanel by mutableStateOf(false)
    var showEpgInPanel by mutableStateOf(false)      // 左栏在"频道列表/节目单"之间切换
    var showBottomEpg by mutableStateOf(false)
    var showProgressControls by mutableStateOf(false) // 时移控制条
    var showTopStatus by mutableStateOf(false)
    var showTime by mutableStateOf(false)
    var showNetSpeed by mutableStateOf(false)
    var showResolution by mutableStateOf(false)
    var showChannelBigInfo by mutableStateOf(false)   // 顶部大字频道信息
    var showSelectedNumber by mutableStateOf(false)   // 数字选台大字
    var showRightTopLoading by mutableStateOf(false)  // 右上角频道名角标
    var showRightTopHuikan by mutableStateOf(false)   // 右上角回看角标
    var showPlayOverlay by mutableStateOf(false)      // 时移中央播放按钮

    // ---- 换台截图遮罩 ----
    var showSnapshot by mutableStateOf(false)
    var snapshotBitmap by mutableStateOf<Bitmap?>(null)

    // ---- 文本 ----
    var timeText by mutableStateOf("")
    var netSpeedText by mutableStateOf("")
    var resolutionText by mutableStateOf("")
    var channelBarName by mutableStateOf("")
    var channelBottomNum by mutableStateOf("")
    var currentProgTime by mutableStateOf("")
    var currentProgName by mutableStateOf("")
    var nextProgTime by mutableStateOf("")
    var nextProgName by mutableStateOf("")
    var sourceText by mutableStateOf("")
    var rightTopChannelName by mutableStateOf("")
    var channelBigInfoText by mutableStateOf("")
    var selectedNumberText by mutableStateOf("")
    var currentPosText by mutableStateOf("00:00")
    var durationText by mutableStateOf("00:00")

    // ---- 台标 ----
    var logoUrl by mutableStateOf<String?>(null)
    var logoFallbackText by mutableStateOf("")
    var showLogo by mutableStateOf(false)
    var showLogoFallback by mutableStateOf(false)

    // ---- 时移进度 ----
    var progressMax by mutableStateOf(100)
    var progressValue by mutableStateOf(0)
    var isPlaying by mutableStateOf(true)

    // ---- 滚动/定位请求 ----
    var scrollGroup = mutableStateOf(LiveScrollReq())
    var scrollChannel = mutableStateOf(LiveScrollReq())
    var scrollEpg = mutableStateOf(LiveScrollReq())
    var scrollSettingGroup = mutableStateOf(LiveScrollReq())
    var scrollSettingItem = mutableStateOf(LiveScrollReq())

    // ---- 密码弹窗 ----
    var passwordGroupIndex by mutableStateOf(-1)

    /** 递增 token,用于强制列表重新定位。 */
    private var scrollToken = 0L
    private fun nextToken(): Long = ++scrollToken

    fun requestScrollGroup(index: Int) { scrollGroup.value = LiveScrollReq(index, nextToken()) }
    fun requestScrollChannel(index: Int) { scrollChannel.value = LiveScrollReq(index, nextToken()) }
    fun requestScrollEpg(index: Int) { scrollEpg.value = LiveScrollReq(index, nextToken()) }
    fun requestScrollSettingGroup(index: Int) { scrollSettingGroup.value = LiveScrollReq(index, nextToken()) }
    fun requestScrollSettingItem(index: Int) { scrollSettingItem.value = LiveScrollReq(index, nextToken()) }
}
