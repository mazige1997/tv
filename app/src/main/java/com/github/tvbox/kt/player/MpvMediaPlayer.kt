package com.github.tvbox.kt.player

import android.content.Context
import android.text.TextUtils
import com.github.tvbox.kt.server.ControlManager
import com.github.tvbox.kt.util.HawkConfig
import com.github.tvbox.kt.util.LOG
import com.orhanobut.hawk.Hawk
import xyz.doikki.videoplayer.exo.ExoMediaSourceHelper
import xyz.doikki.videoplayer.mpv.MpvPlayer
import java.net.URI
import java.net.URLEncoder
import java.util.LinkedHashMap

/**
 * MPV 播放器封装(请求头映射/直播低延迟参数),与 IjkMediaPlayer/MdkMediaPlayer 对齐。
 */
class MpvMediaPlayer(context: Context) : MpvPlayer(context) {

    override fun initPlayer() {
        LOG.i("echo-mpv-initPlayer")
        super.initPlayer()
    }

    override fun setOptions() {
        super.setOptions()
        if (Hawk.get(HawkConfig.PLAYER_IS_LIVE, false)) {
            LOG.i("echo-mpv-type-直播")
            // mpv 直播低延迟参数
            mMpvLib.setOptionString("cache", "no")
            mMpvLib.setOptionString("demuxer-lavf-o", "fflags=+nobuffer")
            mMpvLib.setOptionString("demuxer-lavf-analyzeduration", "10000")
            mMpvLib.setOptionString("demuxer-lavf-probesize", "1000")
        } else {
            LOG.i("echo-mpv-type-点播")
        }
    }

    override fun setDataSource(path0: String, headers: MutableMap<String, String>?) {
        var path = path0
        try {
            when (getStreamType(path)) {
                RTSP_UDP_RTP -> {
                    mMpvLib.setOptionString("rtsp-transport", "lavf")
                    mMpvLib.setOptionString("demuxer-lavf-o", "rtsp_transport=tcp")
                    mMpvLib.setOptionString("demuxer-lavf-probesize", (512 * 1000).toString())
                    mMpvLib.setOptionString("demuxer-lavf-analyzeduration", (2 * 1000 * 1000).toString())
                }

                M3U8 -> {
                    // 直播时自动走代理解决 DNS,与 IJK/MDK 保持一致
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
        LOG.i("echo-mpv-setDataSource path_len=${path?.length ?: 0} headers=${headers?.size ?: 0}")
        super.setDataSource(path, null)
    }

    override fun prepareAsync() {
        LOG.i("echo-mpv-prepare")
        super.prepareAsync()
    }

    override fun onMPVEvent(description: String) {
        LOG.i("echo-mpv-$description")
    }

    override fun onMPVStage(stage: String) {
        LOG.i("echo-mpv-$stage")
    }

    override fun release() {
        LOG.i("echo-mpv-release")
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
        var userAgent: String? = null
        var referer: String? = null
        val otherHeaders = LinkedHashMap<String, String>()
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
                when {
                    "User-Agent".equals(key, ignoreCase = true) -> userAgent = value.trim()
                    "Referer".equals(key, ignoreCase = true) -> referer = value.trim()
                    else -> otherHeaders[key] = value.trim()
                }
            }
        }
        if (TextUtils.isEmpty(userAgent)) {
            userAgent = DEFAULT_USER_AGENT
        }
        try {
            mMpvLib.setOptionString("user-agent", userAgent!!)
            if (!TextUtils.isEmpty(referer)) {
                mMpvLib.setOptionString("referrer", referer!!)
            }
            // 其余请求头进 http-header-fields(逗号分隔的 "K: v" 列表)
            if (!otherHeaders.containsKey("Accept")) {
                otherHeaders["Accept"] = DEFAULT_ACCEPT
            }
            if (otherHeaders.isNotEmpty()) {
                val sb = StringBuilder()
                for (entry in otherHeaders.entries) {
                    if (sb.isNotEmpty()) sb.append(',')
                    sb.append(entry.key).append(": ").append(entry.value)
                }
                mMpvLib.setOptionString("http-header-fields", sb.toString())
            } else {
                mMpvLib.setOptionString("http-header-fields", "")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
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
