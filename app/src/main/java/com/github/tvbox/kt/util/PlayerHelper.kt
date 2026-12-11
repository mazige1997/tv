package com.github.tvbox.kt.util

import android.app.Activity
import android.content.Context
import com.github.tvbox.kt.api.ApiConfig
import com.github.tvbox.kt.bean.IJKCode
import com.github.tvbox.kt.player.ExoMediaPlayerFactory
import com.github.tvbox.kt.player.IjkMediaPlayer
import com.github.tvbox.kt.player.MdkMediaPlayer
import com.github.tvbox.kt.player.MdkPlayerFactory
import com.github.tvbox.kt.player.MpvMediaPlayer
import com.github.tvbox.kt.player.MpvPlayerFactory
import com.github.tvbox.kt.player.SurfaceRenderViewFactory
import com.github.tvbox.kt.player.thirdparty.Kodi
import com.github.tvbox.kt.player.thirdparty.MXPlayer
import com.github.tvbox.kt.player.thirdparty.ReexPlayer
import com.github.tvbox.kt.player.thirdparty.RemoteTVBox
import com.github.tvbox.kt.player.thirdparty.VlcPlayer
import com.orhanobut.hawk.Hawk
import org.json.JSONException
import org.json.JSONObject
import tv.danmaku.ijk.media.player.IjkLibLoader
import xyz.doikki.videoplayer.player.AbstractPlayer
import xyz.doikki.videoplayer.player.PlayerFactory
import xyz.doikki.videoplayer.player.VideoView
import xyz.doikki.videoplayer.render.RenderViewFactory
import xyz.doikki.videoplayer.render.TextureRenderViewFactory
import java.text.DecimalFormat
import java.util.HashMap

/**
 * 播放器配置与外部播放器调度,Kotlin 移植(与旧版 PlayerHelper 一致)。
 */
object PlayerHelper {

    // IJK 解码 so 已移入 assets/player/<abi>,由 SoLoader 按依赖序加载。
    // loadLibrariesOnce 会依次回调 ijkffmpeg/ijksdl/player 三次;首次回调即触发整组
    // 加载(按序),后续回调因 SoLoader 幂等直接返回。不要在回调里再 System.loadLibrary
    // ——那会从 lib/<abi> 找已排除的 so 而失败。
    private val ijkLibLoader = IjkLibLoader { _ ->
        try {
            SoLoader.loadIjkLib("ijk")
        } catch (th: Throwable) {
            th.printStackTrace()
        }
    }

    @JvmOverloads
    fun updateCfg(videoView: VideoView<*>?, playerCfg: JSONObject, forcePlayerType: Int = -1) {
        var playerType = Hawk.get(HawkConfig.PLAY_TYPE, 2)
        var renderType = Hawk.get(HawkConfig.PLAY_RENDER, 0)
        var ijkCode = Hawk.get(HawkConfig.IJK_CODEC, "硬解码")
        var scale = Hawk.get(HawkConfig.PLAY_SCALE, 0)
        try {
            playerType = playerCfg.getInt("pl")
            renderType = playerCfg.getInt("pr")
            ijkCode = playerCfg.getString("ijk")
            scale = playerCfg.getInt("sc")
        } catch (e: JSONException) {
            e.printStackTrace()
        }
        if (forcePlayerType >= 0) playerType = forcePlayerType
        // 边下边播开启且非直播时强制走 Exo:ijkio cache 只缓存顶层 URL 字节流,
        // HLS 分片不进缓存且缓存 playlist 会破坏刷新,达不到 Exo SimpleCache 的效果。
        // 直播不切换,避免增加直播延迟;IJK_CACHE_PLAY 单独开启时保持 IJK 不变。
        if (playerType == 1 && Hawk.get(HawkConfig.PLAY_CACHE, false)
            && !Hawk.get(HawkConfig.PLAYER_IS_LIVE, false)) {
            playerType = 2
        }
        val codec: IJKCode = ApiConfig.get().getIJKCodec(ijkCode)
        val playerFactory: PlayerFactory<*>
        if (playerType == 1) {
            playerFactory = object : PlayerFactory<IjkMediaPlayer>() {
                override fun createPlayer(context: Context): IjkMediaPlayer {
                    return IjkMediaPlayer(context, codec)
                }
            }
            try {
                tv.danmaku.ijk.media.player.IjkMediaPlayer.loadLibrariesOnce(ijkLibLoader)
            } catch (th: Throwable) {
                th.printStackTrace()
            }
        } else if (playerType == 3) {
            playerFactory = MdkPlayerFactory()
        } else if (playerType == 4) {
            playerFactory = MpvPlayerFactory()
        } else {
            playerFactory = ExoMediaPlayerFactory.create()
        }
        val renderViewFactory: RenderViewFactory = when (renderType) {
            1 -> SurfaceRenderViewFactory.create()
            else -> TextureRenderViewFactory.create()
        }
        if (videoView != null) {
            @Suppress("UNCHECKED_CAST")
            (videoView as VideoView<AbstractPlayer>).setPlayerFactory(playerFactory as PlayerFactory<AbstractPlayer>)
            videoView.setRenderViewFactory(renderViewFactory)
            videoView.setScreenScaleType(scale)
        }
    }

    fun updateCfg(videoView: VideoView<*>) {
        var playType = Hawk.get(HawkConfig.PLAY_TYPE, 2)
        // 与三参重载保持一致:边下边播开启且非直播时走 Exo,直播与单独 IJK 缓存不受影响
        if (playType == 1 && Hawk.get(HawkConfig.PLAY_CACHE, false)
            && !Hawk.get(HawkConfig.PLAYER_IS_LIVE, false)) {
            playType = 2
        }
        val playerFactory: PlayerFactory<*>
        if (playType == 1) {
            playerFactory = object : PlayerFactory<IjkMediaPlayer>() {
                override fun createPlayer(context: Context): IjkMediaPlayer {
                    return IjkMediaPlayer(context, null)
                }
            }
            try {
                tv.danmaku.ijk.media.player.IjkMediaPlayer.loadLibrariesOnce(ijkLibLoader)
            } catch (th: Throwable) {
                th.printStackTrace()
            }
        } else if (playType == 3) {
            playerFactory = MdkPlayerFactory()
        } else if (playType == 4) {
            playerFactory = MpvPlayerFactory()
        } else {
            playerFactory = ExoMediaPlayerFactory.create()
        }
        val renderType = Hawk.get(HawkConfig.PLAY_RENDER, 0)
        val renderViewFactory: RenderViewFactory = when (renderType) {
            1 -> SurfaceRenderViewFactory.create()
            else -> TextureRenderViewFactory.create()
        }
        @Suppress("UNCHECKED_CAST")
        (videoView as VideoView<AbstractPlayer>).setPlayerFactory(playerFactory as PlayerFactory<AbstractPlayer>)
        videoView.setRenderViewFactory(renderViewFactory)
    }

    /**
     * App 启动时调用：只做上下文初始化，不预加载任何解码 so。
     * 三种播放器的解码 so 延迟到真正选中该播放器时按需解压+加载，避免冷启动
     * 解压 ~37MB 无谓 I/O。IJK 的 loadLibrariesOnce 现在在选中 IJK 时才触发。
     */
    fun init() {
        // SoLoader 上下文由 KtApp 直接 init(applicationContext)，此处保留空实现以兼容调用点
    }

    fun getPlayerName(playType: Int): String {
        val playersInfo = getPlayersInfo()
        return if (playersInfo.containsKey(playType)) playersInfo[playType]!! else "EXO播放器"
    }

    private var mPlayersInfo: HashMap<Int, String>? = null

    fun getPlayersInfo(): HashMap<Int, String> {
        if (mPlayersInfo == null) {
            val playersInfo = HashMap<Int, String>()
            playersInfo[1] = "IJK播放器"
            playersInfo[2] = "EXO播放器"
            playersInfo[3] = "MDK播放器"
            playersInfo[4] = "MPV播放器"
            playersInfo[10] = "MX播放器"
            playersInfo[11] = "Reex播放器"
            playersInfo[12] = "Kodi播放器"
            playersInfo[13] = "附近TVBox"
            playersInfo[14] = "VLC播放器"
            mPlayersInfo = playersInfo
        }
        return mPlayersInfo!!
    }

    private var mPlayersExistInfo: HashMap<Int, Boolean>? = null

    fun getPlayersExistInfo(): HashMap<Int, Boolean> {
        if (mPlayersExistInfo == null) {
            val playersExist = HashMap<Int, Boolean>()
            playersExist[1] = true
            playersExist[2] = true
            playersExist[3] = true
            playersExist[4] = true
            playersExist[10] = MXPlayer.getPackageInfo() != null
            playersExist[11] = ReexPlayer.getPackageInfo() != null
            playersExist[12] = Kodi.getPackageInfo() != null
            playersExist[13] = RemoteTVBox.getAvalible() != null
            playersExist[14] = VlcPlayer.getPackageInfo() != null
            mPlayersExistInfo = playersExist
        }
        return mPlayersExistInfo!!
    }

    fun getPlayerExist(playType: Int): Boolean {
        val playersExistInfo = getPlayersExistInfo()
        return if (playersExistInfo.containsKey(playType)) playersExistInfo[playType]!! else false
    }

    fun getExistPlayerTypes(): ArrayList<Int> {
        val playersExistInfo = getPlayersExistInfo()
        val existPlayers = ArrayList<Int>()
        for (playerType in playersExistInfo.keys) {
            if (playersExistInfo[playerType] == true) {
                existPlayers.add(playerType)
            }
        }
        return existPlayers
    }

    @JvmStatic
    fun runExternalPlayer(
        playerType: Int,
        activity: Activity,
        url: String?,
        title: String?,
        subtitle: String?,
        headers: HashMap<String, String>?
    ): Boolean {
        return runExternalPlayer(playerType, activity, url, title, subtitle, headers, 0)
    }

    fun runExternalPlayer(
        playerType: Int,
        activity: Activity,
        url: String?,
        title: String?,
        subtitle: String?,
        headers: HashMap<String, String>?,
        progress: Long
    ): Boolean {
        var callResult = false
        when (playerType) {
            10 -> callResult = MXPlayer.run(activity, url!!, title, subtitle, headers)
            11 -> callResult = ReexPlayer.run(activity, url!!, title, subtitle, headers)
            12 -> callResult = Kodi.run(activity, url!!, title, subtitle, headers)
            13 -> callResult = RemoteTVBox.run(activity, url!!, title, subtitle, headers)
            14 -> callResult = VlcPlayer.run(activity, url!!, title, subtitle, progress)
        }
        return callResult
    }

    fun getRenderName(renderType: Int): String {
        return if (renderType == 1) "SurfaceView" else "TextureView"
    }

    fun getScaleName(screenScaleType: Int): String {
        var scaleText = "默认"
        when (screenScaleType) {
            VideoView.SCREEN_SCALE_DEFAULT -> scaleText = "默认"
            VideoView.SCREEN_SCALE_16_9 -> scaleText = "16:9"
            VideoView.SCREEN_SCALE_4_3 -> scaleText = "4:3"
            VideoView.SCREEN_SCALE_MATCH_PARENT -> scaleText = "填充"
            VideoView.SCREEN_SCALE_ORIGINAL -> scaleText = "原始"
            VideoView.SCREEN_SCALE_CENTER_CROP -> scaleText = "裁剪"
        }
        return scaleText
    }

    fun getDisplaySpeed(speed: Long, show: Boolean): String {
        return if (speed > 1048576)
            DecimalFormat("#.00").format(speed / 1048576.0) + "Mb/s"
        else if (speed > 1024)
            (speed / 1024).toString() + "Kb/s"
        else
            (if (speed > 0) "$speed" + "B/s" else if (show) "0B/s" else "")
    }

    fun getDisplaySpeedBps(speed: Long, show: Boolean): String {
        val bitSpeed = speed * 8 // 字节转比特
        return if (bitSpeed >= 1_000_000_000) {
            DecimalFormat("0.00").format(bitSpeed / 1_000_000_000.0) + "Gbps"
        } else if (bitSpeed >= 1_000_000) {
            DecimalFormat("0.0").format(bitSpeed / 1_000_000.0) + "Mbps"
        } else if (bitSpeed >= 1_000) {
            DecimalFormat("0.0").format(bitSpeed / 1_000.0) + "Kbps"
        } else {
            (if (bitSpeed > 0) "$bitSpeed" + "bps" else if (show) "0bps" else "")
        }
    }
}
