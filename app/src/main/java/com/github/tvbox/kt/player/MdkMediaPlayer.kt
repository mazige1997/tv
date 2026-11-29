package com.github.tvbox.kt.player

import android.content.Context
import android.text.TextUtils
import com.github.tvbox.kt.server.ControlManager
import com.github.tvbox.kt.util.HawkConfig
import com.github.tvbox.kt.util.LOG
import com.orhanobut.hawk.Hawk
import xyz.doikki.videoplayer.exo.ExoMediaSourceHelper
import xyz.doikki.videoplayer.mdk.MdkPlayer
import java.net.URI
import java.net.URLEncoder
import java.util.LinkedHashMap

/**
 * MDK 播放器封装(直播低延迟参数/请求头映射),与 IjkMediaPlayer 对齐。
 */
class MdkMediaPlayer(context: Context) : MdkPlayer(context) {

    override fun initPlayer() {
        LOG.i("echo-mdk-initPlayer")
        super.initPlayer()
    }

    override fun setOptions() {
        super.setOptions()
        if (Hawk.get(HawkConfig.PLAYER_IS_LIVE, false)) {
            LOG.i("echo-mdk-type-直播")
            // mdk 直播低延迟参数(官方 wiki 推荐)
            mMediaPlayer.setProperty("avformat.fflags", "+nobuffer")
            mMediaPlayer.setProperty("avformat.analyzeduration", "10000")
            mMediaPlayer.setProperty("avformat.probesize", "1000")
        } else {
            LOG.i("echo-mdk-type-点播")
        }
    }

    override fun setDataSource(path0: String, headers: MutableMap<String, String>?) {
        var path = path0
        try {
            when (getStreamType(path)) {
                RTSP_UDP_RTP -> {
                    mMediaPlayer.setProperty("avformat.rtsp_transport", "tcp")
                    mMediaPlayer.setProperty("avformat.probesize", (512 * 1000).toString())
                    mMediaPlayer.setProperty("avformat.analyzeduration", (2 * 1000 * 1000).toString())
                }

                M3U8 -> {
                    // 直播时自动走代理解决 DNS,与 IJK 保持一致
                    if (Hawk.get(HawkConfig.PLAYER_IS_LIVE, false)) {
                        val uri = URI(path)
                        val host = uri.host
                        if (ITV_TARGET_DOMAIN.equals(host, ignoreCase = true)) {
                            path = ControlManager.get().getAddress(true) + "proxy?go=live&type=m3u8&url=" + URLEncoder.encode(path, "UTF-8")
                        }
                    }
                }

                else -> {}
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        setDataSourceHeader(headers)
        LOG.i("echo-mdk-setDataSource path_len=${path?.length ?: 0} headers=${headers?.size ?: 0}")
        super.setDataSource(path, null)
    }

    override fun prepareAsync() {
        LOG.i("echo-mdk-prepare")
        super.prepareAsync()
    }

    override fun onMDKEvent(what: Int, arg1: Int, arg2: Int) {
        LOG.i("echo-mdk-event what=$what arg1=$arg1 arg2=$arg2")
    }

    override fun release() {
        LOG.i("echo-mdk-release")
        super.release()
    }

    /** 解析 URL 类型 */
    private fun getStreamType(path: String?): Int {
        if (TextUtils.isEmpty(path)) {
            return OTHER
        }
        // 低成本检查 RTSP/UDP/RTP 类型
        val lowerPath = path!!.lowercase()
        if (lowerPath.startsWith("rtsp://") || lowerPath.startsWith("udp://") || lowerPath.startsWith("rtp://")) {
            return RTSP_UDP_RTP
        }
        val cleanUrl = path.split("\\?".toRegex())[0]
        if (cleanUrl.endsWith(".m3u8")) {
            return M3U8
        }
        if (cleanUrl.endsWith(".mp4") || cleanUrl.endsWith(".mkv") || cleanUrl.endsWith(".avi")) {
            return CACHE_VIDEO
        }
        return OTHER
    }

    private fun setDataSourceHeader(headers: Map<String, String>?) {
        val playHeaders = LinkedHashMap<String, String>()
        var userAgent: String? = null
        var hasAccept = false
        if (headers != null && headers.isNotEmpty()) {
            for (entry in headers.entries) {
                val key = entry.key
                val value = entry.value
                if (TextUtils.isEmpty(key) || TextUtils.isEmpty(value)) {
                    continue
                }
                if (ExoMediaSourceHelper.HEADER_FORMAT.equals(key, ignoreCase = true)) {
                    continue
                }
                if ("User-Agent".equals(key, ignoreCase = true)) {
                    userAgent = value.trim()
                } else {
                    if ("Accept".equals(key, ignoreCase = true)) {
                        hasAccept = true
                    }
                    playHeaders[key] = value.trim()
                }
            }
        }
        if (TextUtils.isEmpty(userAgent)) {
            userAgent = DEFAULT_USER_AGENT
        }
        if (!hasAccept) {
            playHeaders["Accept"] = DEFAULT_ACCEPT
        }
        if (!TextUtils.isEmpty(userAgent)) {
            mMediaPlayer.setProperty("avio.user_agent", userAgent)
        }
        // 属性跨 media 持久,置空避免残留上一次的请求头
        var headerText = ""
        if (playHeaders.isNotEmpty()) {
            val sb = StringBuilder()
            for (entry in playHeaders.entries) {
                sb.append(entry.key)
                sb.append(": ")
                sb.append(entry.value)
                sb.append("\r\n")
            }
            headerText = sb.toString()
        }
        mMediaPlayer.setProperty("avio.headers", headerText)
    }

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"
        private const val DEFAULT_ACCEPT =
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/json;q=0.9"
        private const val ITV_TARGET_DOMAIN = "gslbserv.itv.cmvideo.cn"
        private const val RTSP_UDP_RTP = 1
        private const val CACHE_VIDEO = 2
        private const val M3U8 = 3
        private const val OTHER = 0
    }
}
