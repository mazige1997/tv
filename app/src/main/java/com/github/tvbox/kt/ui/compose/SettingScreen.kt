package com.github.tvbox.kt.ui.compose

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.tvbox.kt.R
import com.github.tvbox.kt.api.ApiConfig
import com.github.tvbox.kt.api.DanmakuApi
import com.github.tvbox.kt.base.BaseActivity
import com.github.tvbox.kt.bean.SourceBean
import com.github.tvbox.kt.event.RefreshEvent
import com.github.tvbox.kt.ui.activity.HomeActivity
import com.github.tvbox.kt.ui.activity.SettingActivity
import com.github.tvbox.kt.ui.dialog.AboutDialog
import com.github.tvbox.kt.ui.dialog.ApiDialog
import com.github.tvbox.kt.ui.dialog.ApiHistoryDialog
import com.github.tvbox.kt.KtApp
import com.github.tvbox.kt.ui.dialog.BackupDialog
import com.github.tvbox.kt.ui.dialog.DanmuApiDialog
import com.github.tvbox.kt.ui.dialog.UpdateDialog
import com.github.tvbox.kt.util.DanmuHelper
import com.github.tvbox.kt.util.DefaultConfig
import com.github.tvbox.kt.util.FileUtils
import com.github.tvbox.kt.util.HawkConfig
import com.github.tvbox.kt.util.HistoryHelper
import com.github.tvbox.kt.util.LOG
import com.github.tvbox.kt.util.OkGoHelper
import com.github.tvbox.kt.util.PlayerHelper
import com.github.tvbox.kt.util.UpdateChecker
import com.orhanobut.hawk.Hawk
import org.greenrobot.eventbus.EventBus
import tv.danmaku.ijk.media.player.IjkMediaPlayer
import java.io.File

/**
 * 设置页(Compose 版):数据/逻辑全部复用原 ModelSettingFragment 的实现,
 * 仅把 UI 从 XML 换成声明式 Compose。6 个分组 + 分组折叠 + TV 焦点导航。
 */
@Composable
fun SettingScreen(activity: BaseActivity) {
    val context = LocalContext.current

    // ---- 每项的显示值:初值来自 Hawk,点击后写回并刷新 ----
    val debugOpen = remember { mutableStateOf(if (Hawk.get(HawkConfig.DEBUG_OPEN, false)) "已打开" else "已关闭") }
    val debugVisible = remember { mutableStateOf(false) }
    val api = remember { mutableStateOf(Hawk.get(HawkConfig.API_URL, "")) }
    val configRefreshMode = remember {
        mutableStateOf(Hawk.get(HawkConfig.CONFIG_REFRESH_MODE, HawkConfig.DEFAULT_CONFIG_REFRESH_MODE))
    }
    val configRefreshHours = remember {
        mutableStateOf(
            Hawk.get(
                HawkConfig.CONFIG_REFRESH_INTERVAL_HOURS,
                HawkConfig.DEFAULT_CONFIG_REFRESH_INTERVAL_HOURS
            )
        )
    }
    val apiLine = remember { mutableStateOf("") }
    val homeApi = remember { mutableStateOf("") }
    val homeLive = remember { mutableStateOf(if (Hawk.get(HawkConfig.DEFAULT_LOAD_LIVE, false)) "直播" else "点播") }
    val homeRec = remember { mutableStateOf("") }
    val recStyle = remember { mutableStateOf(if (Hawk.get(HawkConfig.HOME_REC_STYLE, false)) "是" else "否") }
    val searchView = remember { mutableStateOf("") }
    val fastSearch = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.FAST_SEARCH_MODE, true))) }
    val play = remember { mutableStateOf(PlayerHelper.getPlayerName(Hawk.get(HawkConfig.PLAY_TYPE, 2))) }
    val mediaCodec = remember { mutableStateOf(Hawk.get(HawkConfig.IJK_CODEC, "硬解码")) }
    val purify = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.M3U8_PURIFY, false))) }
    val render = remember { mutableStateOf(PlayerHelper.getRenderName(Hawk.get(HawkConfig.PLAY_RENDER, 0))) }
    val autoSwitch = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.AUTO_SWITCH_LINE, true))) }
    val dns = remember { mutableStateOf(currentDns()) }
    val parseWeb = remember { mutableStateOf(if (Hawk.get(HawkConfig.PARSE_WEBVIEW, true)) "系统自带" else "XWalkView") }
    val historyMerge = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.HISTORY_MERGE, false))) }
    val historyNum = remember { mutableStateOf(HistoryHelper.getHistoryNumName(Hawk.get(HawkConfig.HISTORY_NUM, 0))) }
    val danmuOpen = remember { mutableStateOf(boolText(DanmuHelper.isOpen())) }
    val danmuApiText = remember { mutableStateOf(readDanmuApi()) }
    val scale = remember { mutableStateOf(PlayerHelper.getScaleName(Hawk.get(HawkConfig.PLAY_SCALE, 0))) }
    val preview = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.SHOW_PREVIEW, true))) }
    val ijkCache = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.IJK_CACHE_PLAY, false))) }
    val playCache = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.PLAY_CACHE, false))) }
    val logDisk = remember { mutableStateOf(boolText(Hawk.get(HawkConfig.LOG_DISK, true))) }
    val themeMode = remember {
        mutableStateOf(Hawk.get(HawkConfig.THEME_MODE, ThemeMode.AUTO).coerceIn(ThemeMode.AUTO, ThemeMode.DARK))
    }

    // 线路选择行是否显示 + 折叠状态
    val showLine = remember { mutableStateOf(HistoryHelper.isApiLineUrl(Hawk.get(HawkConfig.API_URL, ""))) }
    homeApi.value = runCatching { ApiConfig.get().homeSourceBean.name }.getOrDefault("")
    homeRec.value = homeRecName(Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC))
    searchView.value = searchViewName(Hawk.get(HawkConfig.SEARCH_VIEW, 0))
    refreshApiLine(apiLine, showLine)

    // 开发者模式回调:原 Fragment 在 init 里挂 SettingActivity.callback
    DisposableEffect(Unit) {
        SettingActivity.callback = object : SettingActivity.DevModeCallback {
            override fun onChange() { debugVisible.value = true }
        }
        onDispose { SettingActivity.callback = null }
    }

    val sections = remember {
        listOf("config", "play", "display", "configAdv", "playAdv", "uiAdv", "danmuAdv", "tools")
    }
    val collapsed = remember {
        mutableStateMapOf<String, Boolean>().apply {
            sections.forEach {
                put(it, Hawk.get(HawkConfig.SETTING_GROUP_COLLAPSED_PREFIX + it, false))
            }
        }
    }

    fun toggleSection(key: String) {
        val next = !(collapsed[key] ?: false)
        collapsed[key] = next
        Hawk.put(HawkConfig.SETTING_GROUP_COLLAPSED_PREFIX + key, next)
    }

    // 高级设置分页：把低频项收进独立页，主页面更简洁。不持久化，每次进入从主页面开始。
    val showAdvanced = remember { mutableStateOf(false) }

    fun restartAfterConfig() {
        ApiConfig.get().invalidateConfigCacheValidation()
        (activity as? SettingActivity)?.requestConfigRestart()
        Toast.makeText(context, "配置已切换,即将重新加载!", Toast.LENGTH_SHORT).show()
        try {
            com.github.tvbox.kt.viewmodel.SourceViewModel.clearRuntimeCache()
        } catch (e: Exception) {
            LOG.i("echo-clear-config-switch-cache-error:" + e.message)
        }
    }

    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background)
    ) {
        SettingPageHeader(
            siteName = homeApi.value,
            advanced = showAdvanced.value,
            onBack = { showAdvanced.value = false },
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1200.dp)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = 12.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!showAdvanced.value) {
                    // ============ 普通设置：只保留高频项 ============
                    SettingGroupHeader("配置", collapsed["config"] == true) { toggleSection("config") }
                    if (collapsed["config"] != true) {
                        SettingRowGroup {
                            SettingRow("配置地址", api.value) {
                                showApiDialog(context, activity, api, showLine, apiLine, ::restartAfterConfig)
                            }
                            SettingRow("配置历史") { showApiHistory(context, api, apiLine, showLine, ::restartAfterConfig) }
                            SettingRow("首页站源", homeApi.value) {
                                showHomeSource(context) { homeApi.value = it }
                            }
                        }
                    }

                    SettingGroupHeader("播放", collapsed["play"] == true) { toggleSection("play") }
                    if (collapsed["play"] != true) {
                        SettingRowGroup {
                            SettingRow("播放器", play.value) {
                                val types = PlayerHelper.getExistPlayerTypes()
                                val cur = Hawk.get(HawkConfig.PLAY_TYPE, 2)
                                showSingleChoice(context, "请选择默认播放器", types, types.indexOf(cur), SettingDiff.int,
                                    { PlayerHelper.getPlayerName(it) }) { v ->
                                    Hawk.put(HawkConfig.PLAY_TYPE, v)
                                    play.value = PlayerHelper.getPlayerName(v)
                                    PlayerHelper.init()
                                }
                            }
                            SettingRow("去广告", checked = purify.value == "开启") {
                                val next = !Hawk.get(HawkConfig.M3U8_PURIFY, false)
                                Hawk.put(HawkConfig.M3U8_PURIFY, next)
                                purify.value = boolText(next)
                            }
                            SettingRow("自动换线", checked = autoSwitch.value == "开启") {
                                val next = !Hawk.get(HawkConfig.AUTO_SWITCH_LINE, true)
                                Hawk.put(HawkConfig.AUTO_SWITCH_LINE, next)
                                autoSwitch.value = boolText(next)
                            }
                        }
                    }

                    SettingGroupHeader("界面与弹幕", collapsed["display"] == true) { toggleSection("display") }
                    if (collapsed["display"] != true) {
                        SettingRowGroup {
                            SettingRow("主题模式", ThemeMode.label(themeMode.value)) {
                                showSingleChoice(
                                    context,
                                    "请选择主题模式",
                                    listOf(ThemeMode.AUTO, ThemeMode.LIGHT, ThemeMode.DARK),
                                    themeMode.value,
                                    SettingDiff.int,
                                    { ThemeMode.label(it) },
                                ) { v ->
                                    ThemeMode.set(v)
                                    themeMode.value = v
                                }
                            }
                            SettingRow("首页推荐", homeRec.value) {
                                showSingleChoice(context, "请选择首页列表数据", listOf(0, 1, 2),
                                    Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC), SettingDiff.int,
                                    { homeRecName(it) }) { v ->
                                    Hawk.put(HawkConfig.HOME_REC, v)
                                    homeRec.value = homeRecName(v)
                                }
                            }
                            SettingRow("首页多行", checked = recStyle.value == "是") {
                                val next = !Hawk.get(HawkConfig.HOME_REC_STYLE, false)
                                Hawk.put(HawkConfig.HOME_REC_STYLE, next)
                                recStyle.value = if (next) "是" else "否"
                            }
                            SettingRow("弹幕", checked = danmuOpen.value == "开启") {
                                val next = !DanmuHelper.isOpen()
                                DanmuHelper.setOpen(next)
                                danmuOpen.value = boolText(next)
                                EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_SET_DANMU_SETTINGS, next))
                            }
                        }
                    }

                    // 进阶设置入口
                    SettingRowGroup {
                        SettingRow("进阶设置", "更多选项") { showAdvanced.value = true }
                    }
                } else {
                    // ============ 进阶设置：收纳全部低频项 ============
                    SettingGroupHeader("配置进阶", collapsed["configAdv"] == true) { toggleSection("configAdv") }
                    if (collapsed["configAdv"] != true) {
                        SettingRowGroup {
                            SettingRow("调试模式", checked = debugOpen.value == "已打开", visible = debugVisible.value) {
                                val next = !Hawk.get(HawkConfig.DEBUG_OPEN, false)
                                Hawk.put(HawkConfig.DEBUG_OPEN, next)
                                debugOpen.value = if (next) "已打开" else "已关闭"
                            }
                            SettingRow("线路选择", apiLine.value, visible = showLine.value) {
                                showApiLine(context, api, apiLine, showLine, ::restartAfterConfig)
                            }
                            SettingRow("配置刷新", configRefreshModeName(configRefreshMode.value)) {
                                showSingleChoice(context, "配置刷新策略", listOf(0, 1, 2),
                                    configRefreshMode.value, SettingDiff.int,
                                    { configRefreshModeName(it) }) { mode ->
                                    Hawk.put(HawkConfig.CONFIG_REFRESH_MODE, mode)
                                    configRefreshMode.value = mode
                                }
                            }
                            SettingRow("刷新间隔", "${configRefreshHours.value} 小时", visible = configRefreshMode.value == 2) {
                                showSingleChoice(context, "配置定时刷新间隔", listOf(6, 12, 24),
                                    configRefreshHours.value, SettingDiff.int,
                                    { "$it 小时" }) { hours ->
                                    Hawk.put(HawkConfig.CONFIG_REFRESH_INTERVAL_HOURS, hours)
                                    configRefreshHours.value = hours
                                }
                            }
                            SettingRow("下次进入", checked = homeLive.value == "直播") {
                                val next = !Hawk.get(HawkConfig.DEFAULT_LOAD_LIVE, false)
                                Hawk.put(HawkConfig.DEFAULT_LOAD_LIVE, next)
                                homeLive.value = if (next) "直播" else "点播"
                            }
                        }
                    }

                    SettingGroupHeader("播放进阶", collapsed["playAdv"] == true) { toggleSection("playAdv") }
                    if (collapsed["playAdv"] != true) {
                        SettingRowGroup {
                            SettingRow("IJK解码", mediaCodec.value) {
                                val codes = ApiConfig.get().getIjkCodes().orEmpty()
                                if (codes.isEmpty()) return@SettingRow
                                val sel = Hawk.get(HawkConfig.IJK_CODEC, "硬解码")
                                showSingleChoice(context, "请选择IJK解码", codes,
                                    codes.indexOfFirst { it.name == sel }.coerceAtLeast(0), SettingDiff.ijk,
                                    { it.name ?: "" }) { v ->
                                    v.selected(true)
                                    mediaCodec.value = v.name ?: ""
                                }
                            }
                            SettingRow("渲染方式", render.value) {
                                showSingleChoice(context, "请选择默认渲染方式", listOf(0, 1),
                                    Hawk.get(HawkConfig.PLAY_RENDER, 0), SettingDiff.int,
                                    { PlayerHelper.getRenderName(it) }) { v ->
                                    Hawk.put(HawkConfig.PLAY_RENDER, v)
                                    render.value = PlayerHelper.getRenderName(v)
                                    PlayerHelper.init()
                                }
                            }
                            SettingRow("安全DNS", dns.value) { showDns(context, dns) }
                        }
                        SettingRowGroup {
                            SettingRow("嗅探Webview", parseWeb.value) {
                                val useSystem = !Hawk.get(HawkConfig.PARSE_WEBVIEW, true)
                                Hawk.put(HawkConfig.PARSE_WEBVIEW, useSystem)
                                parseWeb.value = if (useSystem) "系统自带" else "XWalkView"
                                if (!useSystem) {
                                    Toast.makeText(context, "注意: XWalkView只适用于部分低Android版本，Android5.0以上推荐使用系统自带", Toast.LENGTH_LONG).show()
                                    com.github.tvbox.kt.ui.dialog.XWalkInitDialog(context).show()
                                }
                            }
                            SettingRow("历史合并", checked = historyMerge.value == "开启") {
                                val next = !Hawk.get(HawkConfig.HISTORY_MERGE, false)
                                Hawk.put(HawkConfig.HISTORY_MERGE, next)
                                historyMerge.value = boolText(next)
                            }
                            SettingRow("历史记录", historyNum.value) {
                                showSingleChoice(context, "保留历史记录数量", listOf(0, 1, 2),
                                    Hawk.get(HawkConfig.HISTORY_NUM, 0), SettingDiff.int,
                                    { HistoryHelper.getHistoryNumName(it) }) { v ->
                                    Hawk.put(HawkConfig.HISTORY_NUM, v)
                                    historyNum.value = HistoryHelper.getHistoryNumName(v)
                                }
                            }
                        }
                    }

                    SettingGroupHeader("界面进阶", collapsed["uiAdv"] == true) { toggleSection("uiAdv") }
                    if (collapsed["uiAdv"] != true) {
                        SettingRowGroup {
                            SettingRow("搜索展示", searchView.value) {
                                showSingleChoice(context, "请选择搜索视图", listOf(0, 1),
                                    Hawk.get(HawkConfig.SEARCH_VIEW, 0), SettingDiff.int,
                                    { searchViewName(it) }) { v ->
                                    Hawk.put(HawkConfig.SEARCH_VIEW, v)
                                    searchView.value = searchViewName(v)
                                }
                            }
                            SettingRow("聚合搜索", checked = fastSearch.value == "开启") {
                                val next = !Hawk.get(HawkConfig.FAST_SEARCH_MODE, true)
                                Hawk.put(HawkConfig.FAST_SEARCH_MODE, next)
                                fastSearch.value = boolText(next)
                            }
                        }
                        SettingRowGroup {
                            SettingRow("画面缩放", scale.value) {
                                showSingleChoice(context, "请选择默认画面缩放", listOf(0, 1, 2, 3, 4, 5),
                                    Hawk.get(HawkConfig.PLAY_SCALE, 0), SettingDiff.int,
                                    { PlayerHelper.getScaleName(it) }) { v ->
                                    Hawk.put(HawkConfig.PLAY_SCALE, v)
                                    scale.value = PlayerHelper.getScaleName(v)
                                }
                            }
                            SettingRow("窗口预览", checked = preview.value == "开启") {
                                val next = !Hawk.get(HawkConfig.SHOW_PREVIEW, true)
                                Hawk.put(HawkConfig.SHOW_PREVIEW, next)
                                preview.value = boolText(next)
                            }
                        }
                        SettingRowGroup {
                            SettingRow("换张壁纸") { changeWallpaper(activity) }
                            SettingRow("重置壁纸") { resetWallpaper(activity) }
                        }
                    }

                    SettingGroupHeader("弹幕设置", collapsed["danmuAdv"] == true) { toggleSection("danmuAdv") }
                    if (collapsed["danmuAdv"] != true) {
                        SettingRowGroup {
                            SettingRow("弹幕地址", danmuApiText.value) {
                                val dialog = DanmuApiDialog(context)
                                dialog.setOnListener(object : DanmuApiDialog.OnListener {
                                    override fun onChange(api: String) { danmuApiText.value = readDanmuApi() }
                                })
                                dialog.show()
                            }
                        }
                    }

                    SettingGroupHeader("缓存与工具", collapsed["tools"] == true) { toggleSection("tools") }
                    if (collapsed["tools"] != true) {
                        SettingRowGroup {
                            SettingRow("IJK缓存", checked = ijkCache.value == "开启") {
                                val next = !Hawk.get(HawkConfig.IJK_CACHE_PLAY, false)
                                Hawk.put(HawkConfig.IJK_CACHE_PLAY, next)
                                ijkCache.value = boolText(next)
                            }
                            SettingRow("清空缓存") { clearCache(activity) }
                        }
                        SettingRowGroup {
                            SettingRow("数据备份") { BackupDialog(context).show() }
                            SettingRow("关于") { AboutDialog(context).show() }
                        }
                        SettingRowGroup {
                            SettingRow("边下边播", checked = playCache.value == "开启") {
                                val next = !Hawk.get(HawkConfig.PLAY_CACHE, false)
                                Hawk.put(HawkConfig.PLAY_CACHE, next)
                                playCache.value = boolText(next)
                                Toast.makeText(context, if (next) "边下边播已开启,下次播放生效" else "边下边播已关闭", Toast.LENGTH_SHORT).show()
                            }
                            SettingRow("日志落盘", checked = logDisk.value == "开启") {
                                val next = !Hawk.get(HawkConfig.LOG_DISK, true)
                                Hawk.put(HawkConfig.LOG_DISK, next)
                                LOG.diskEnabled = next
                                // 诊断定时器按需启停,避免关闭日志后仍常驻后台线程扫描缓存目录。
                                if (next) KtApp.instance().ensureCacheDiagTimer()
                                else KtApp.instance().stopCacheDiagTimer()
                                logDisk.value = boolText(next)
                                LOG.i("DIAG log_disk=${if (next) "on" else "off"}")
                            }
                            SettingRow("检查更新") { checkUpdate(context, activity) }
                        }
                    }

                    SettingRowGroup {
                        SettingRow("‹ 返回普通设置") { showAdvanced.value = false }
                    }
                }
            }
        }
    }
}

/** 设置页标题栏：Miuix 风格，背景与页面一致，左侧标题（含进阶页返回），右侧当前站源。 */
@Composable
private fun SettingPageHeader(
    siteName: String,
    advanced: Boolean = false,
    onBack: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(MiuixTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (advanced) {
            Text(
                text = "‹ 设置",
                style = AppType.pageTitle(),
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier.tvPointerClickable(onClick = onBack)
            )
            Spacer(modifier = Modifier.padding(horizontal = 6.dp))
            Text(
                text = "进阶设置",
                style = AppType.sectionTitle(),
                color = MiuixTheme.colorScheme.onBackground
            )
        } else {
            Text(
                text = "设置",
                style = AppType.pageTitle(),
                color = MiuixTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = siteName,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------------- 纯逻辑辅助(与原 Fragment 一致) ----------------

private fun boolText(on: Boolean) = if (on) "开启" else "关闭"

private fun homeRecName(type: Int) = when (type) {
    1 -> "站点推荐"
    2 -> "观看历史"
    else -> "豆瓣热播"
}

private fun configRefreshModeName(mode: Int) = when (mode) {
    0 -> "仅手动"
    1 -> "每次打开"
    else -> "定时更新"
}

private fun searchViewName(type: Int) = if (type == 0) "文字列表" else "缩略图"

private fun currentDns(): String {
    val list = OkGoHelper.dnsHttpsList
    val idx = Hawk.get(HawkConfig.DOH_URL, 0)
    return list.getOrElse(idx) { "关闭" }
}

private fun readDanmuApi(): String {
    if (DanmakuApi.isUseDefault()) return "默认"
    val custom: String = Hawk.get(HawkConfig.DANMU_API, "")
    if (custom.isNotEmpty()) return "自定义"
    val config = ApiConfig.get().getDanmaku()
    return if (config.isEmpty()) "默认" else "接口"
}

private fun refreshApiLine(apiLine: androidx.compose.runtime.MutableState<String>, showLine: androidx.compose.runtime.MutableState<Boolean>) {
    val current = Hawk.get(HawkConfig.API_URL, "")
    val visible = HistoryHelper.isApiLineUrl(current)
    showLine.value = visible
    if (!visible) { apiLine.value = ""; return }
    val lines = Hawk.get(HawkConfig.API_LINE_LIST, ArrayList<String>())
    apiLine.value = lines.firstOrNull { current == HistoryHelper.getApiLineUrl(it) }
        ?.let { HistoryHelper.getApiLineName(it) } ?: ""
}

private fun <T> showSingleChoice(
    context: Context,
    tip: String,
    data: List<T>,
    select: Int,
    diff: androidx.recyclerview.widget.DiffUtil.ItemCallback<T>,
    display: (T) -> String,
    onPicked: (T) -> Unit
) {
    if (data.isEmpty()) return
    val safeSelect = select.coerceIn(0, data.lastIndex)
    showSelect(context, tip, data, safeSelect, diff, display) { value, _ ->
        onPicked(value)
    }
}

private fun showHomeSource(context: Context, onPicked: (String) -> Unit) {
    val sites = ApiConfig.get().getSwitchSourceBeanList()
    if (sites.isEmpty()) return
    val current = ApiConfig.get().homeSourceBean
    var select = sites.indexOf(current)
    if (select < 0) select = 0
    showSelect(context, "请选择首页数据源", sites, select, SettingDiff.source,
        { it.name }) { value, _ ->
        ApiConfig.get().setSourceBean(value)
        onPicked(ApiConfig.get().homeSourceBean.name)
        EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_HOME_SOURCE_CHANGE))
    }
}

private fun showApiLine(context: Context, api: androidx.compose.runtime.MutableState<String>, apiLine: androidx.compose.runtime.MutableState<String>, showLine: androidx.compose.runtime.MutableState<Boolean>, restart: () -> Unit) {
    val lines = Hawk.get(HawkConfig.API_LINE_LIST, ArrayList<String>())
    if (lines.isEmpty()) { Toast.makeText(context, "线路列表为空", Toast.LENGTH_SHORT).show(); return }
    val current = Hawk.get(HawkConfig.API_URL, "")
    var idx = 0
    for (i in lines.indices) {
        if (current == HistoryHelper.getApiLineUrl(lines[i])) { idx = i; break }
    }
    showSelect(context, "线路选择", lines, idx, SettingDiff.string,
        { HistoryHelper.getApiLineName(it) }) { value, _ ->
        val newApi = HistoryHelper.getApiLineUrl(value)
        if (newApi.isEmpty()) return@showSelect
        Hawk.put(HawkConfig.API_URL, newApi)
        Hawk.put(HawkConfig.LIVE_API_URL, newApi)
        HistoryHelper.setLiveApiHistory(newApi)
        api.value = newApi
        refreshApiLine(apiLine, showLine)
        restart()
    }
}

private fun showApiHistory(context: Context, api: androidx.compose.runtime.MutableState<String>, apiLine: androidx.compose.runtime.MutableState<String>, showLine: androidx.compose.runtime.MutableState<Boolean>, restart: () -> Unit) {
    val history = Hawk.get(HawkConfig.API_HISTORY, ArrayList<String>())
    if (history.isEmpty()) return
    val current = Hawk.get(HawkConfig.API_URL, "")
    var idx = 0
    if (history.contains(current)) idx = history.indexOf(current)
    val dialog = ApiHistoryDialog(context)
    dialog.setTip("历史配置列表")
    dialog.setAdapter(object : com.github.tvbox.kt.ui.adapter.ApiHistoryDialogAdapter.SelectDialogInterface {
        override fun click(value: String) {
            if (!HistoryHelper.isApiLineHistory(value)) HistoryHelper.clearApiLineList()
            Hawk.put(HawkConfig.API_URL, value)
            Hawk.put(HawkConfig.LIVE_API_URL, value)
            HistoryHelper.setLiveApiHistory(value)
            api.value = value
            refreshApiLine(apiLine, showLine)
            dialog.dismiss()
            restart()
        }
        override fun del(value: String, data: ArrayList<String>) {
            Hawk.put(HawkConfig.API_HISTORY, data)
        }
    }, history, idx)
    dialog.show()
}

private fun showApiDialog(context: Context, activity: BaseActivity, api: androidx.compose.runtime.MutableState<String>, showLine: androidx.compose.runtime.MutableState<Boolean>, apiLine: androidx.compose.runtime.MutableState<String>, restart: () -> Unit) {
    val dialog = ApiDialog(context)
    EventBus.getDefault().register(dialog)
    dialog.setOnListener(object : ApiDialog.OnListener {
        override fun onchange(newApi: String) {
            Hawk.put(HawkConfig.API_URL, newApi)
            if (!HistoryHelper.isApiLineHistory(newApi)) HistoryHelper.clearApiLineList()
            api.value = newApi
            refreshApiLine(apiLine, showLine)
            restart()
        }
        override fun onLocalConfig(live: Boolean) {
            if (activity is SettingActivity) {
                activity.pickLocalConfig(live) { selectedLive, api ->
                    if (api.isEmpty()) {
                        Toast.makeText(context, "读取本地配置失败", Toast.LENGTH_SHORT).show()
                    } else {
                        dialog.setLocalApi(api, selectedLive)
                    }
                }
            } else {
                Toast.makeText(context, "当前页面不支持本地配置导入", Toast.LENGTH_SHORT).show()
            }
        }
    })
    dialog.setOnDismissListener {
        (activity as? BaseActivity)?.hideSysBar()
        EventBus.getDefault().unregister(it)
    }
    dialog.show()
}

private fun showDns(context: Context, dns: androidx.compose.runtime.MutableState<String>) {
    val list = OkGoHelper.dnsHttpsList
    if (list.isEmpty()) {
        Toast.makeText(context, "暂无可用 DNS", Toast.LENGTH_SHORT).show()
        return
    }
    val cur = Hawk.get(HawkConfig.DOH_URL, 0).coerceIn(0, list.lastIndex)
    showSelect(context, "请选择安全DNS", list, cur, SettingDiff.string,
        { it }) { _, pos ->
            val safePos = pos.coerceIn(0, list.lastIndex)
            dns.value = list[safePos]
            Hawk.put(HawkConfig.DOH_URL, safePos)
            OkGoHelper.reloadDns()
            IjkMediaPlayer.toggleDotPort(safePos > 0)
        }
}

private fun checkUpdate(context: Context, activity: BaseActivity) {
    Toast.makeText(context, "正在检查更新...", Toast.LENGTH_SHORT).show()
    UpdateChecker.check { release ->
        if (release == null) {
            Toast.makeText(context, "检查更新失败,请稍后重试", Toast.LENGTH_SHORT).show()
            return@check
        }
        UpdateDialog(activity, release, DefaultConfig.getAppVersionName(context)).show()
    }
}

private fun changeWallpaper(activity: BaseActivity) {
    val url = ApiConfig.get().wallpaper
    if (url.isEmpty()) return
    com.lzy.okgo.OkGo.get<java.io.File>(url).execute(object : com.lzy.okgo.callback.FileCallback(activity.filesDir.absolutePath, "wp") {
        override fun onSuccess(response: com.lzy.okgo.model.Response<java.io.File>) {
            activity.changeWallpaper(true)
        }
    })
}

private fun resetWallpaper(activity: BaseActivity) {
    val wp = File(activity.filesDir.absolutePath + "/wp")
    if (wp.exists()) wp.delete()
    activity.changeWallpaper(true)
}

private fun clearCache(activity: BaseActivity) {
    val cachePath = FileUtils.getCachePath()
    val cacheDir = File(cachePath)
    Thread {
        try {
            ApiConfig.get().clearSpiderCache()
            if (cacheDir.exists()) FileUtils.cleanDirectory(cacheDir)
            FileUtils.clearSpiderCacheFiles()
            ApiConfig.get().clearConfigCache()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            activity.runOnUiThread {
                Toast.makeText(activity, "缓存已清空,即将回到主页!", Toast.LENGTH_LONG).show()
                Handler().postDelayed({
                    val intent = activity.packageManager.getLaunchIntentForPackage(activity.packageName)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        activity.startActivity(intent)
                        java.lang.System.exit(0)
                    }
                }, 2500)
            }
        }
    }.start()
}
