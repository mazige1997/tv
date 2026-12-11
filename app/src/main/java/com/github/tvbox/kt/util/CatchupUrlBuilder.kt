package com.github.tvbox.kt.util

import android.text.TextUtils
import com.github.tvbox.kt.bean.Epginfo
import com.google.gson.JsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * 直播回看 URL 纯函数集群(从 LivePlayActivity 抽取)。
 *
 * 仅依赖入参与 [Epginfo]/[JsonObject] 类型,不持有任何 Activity/View/静态缓存状态,
 * 可独立测试与复用。函数体与原 Activity 内实现逐字一致。
 */
object CatchupUrlBuilder {

    private val CATCHUP_TOKEN_PATTERN = Pattern.compile("(\\$?\\{[^}]*\\})")
    private val CATCHUP_TAG_PATTERN = Pattern.compile("\\{([^}]*)\\}")

    /** 从回看配置读取字符串值,缺失/JsonNull/类型异常均返回空串。 */
    fun getCatchupValue(catchupObj: JsonObject?, key: String): String {
        if (catchupObj == null || !catchupObj.has(key) || catchupObj.get(key).isJsonNull) return ""
        return try {
            catchupObj.get(key).asString
        } catch (ignored: Throwable) {
            ""
        }
    }

    fun hasCatchupSource(catchupObj: JsonObject?): Boolean {
        return !TextUtils.isEmpty(getCatchupValue(catchupObj, "source"))
    }

    fun appendCatchupUrl(url: String, replace: String, sourceIn: String): String {
        var source = sourceIn
        var replayUrl = url
        val parts = replace.split(",".toRegex(), 2).toTypedArray()
        if (parts.size == 2 && !TextUtils.isEmpty(parts[0])) {
            try {
                replayUrl = replayUrl.replace(parts[0].toRegex(), parts[1])
            } catch (ignored: Throwable) {
            }
        }
        val queryIndex = replayUrl.indexOf('?')
        if (queryIndex >= 0 && queryIndex < replayUrl.length - 1) source = source.replace("?", "&")
        return replayUrl + source
    }

    fun formatCatchupUrl(url: String, catchupObj: JsonObject?, epg: Epginfo): String {
        val source = formatCatchupSource(getCatchupValue(catchupObj, "source"), epg)
        return if ("default".equals(getCatchupValue(catchupObj, "type"), ignoreCase = true)) source
        else appendCatchupUrl(url, getCatchupValue(catchupObj, "replace"), source)
    }

    fun formatCatchupSource(source: String, epg: Epginfo): String {
        val matcher = CATCHUP_TOKEN_PATTERN.matcher(source)
        val result = StringBuffer()
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(formatCatchupToken(matcher.group(1), epg)))
        }
        matcher.appendTail(result)
        return result.toString()
    }

    fun formatCatchupToken(token: String, epg: Epginfo): String {
        val matcher = CATCHUP_TAG_PATTERN.matcher(token)
        if (!matcher.find()) return ""
        val tag = matcher.group(1)
        if (tag!!.startsWith("utcend:")) return (epg.enddateTime!!.time / 1000).toString()
        if (tag.startsWith("utc:")) return (epg.startdateTime!!.time / 1000).toString()
        val bracketIndex = tag.indexOf(')')
        if (tag.startsWith("(b") && bracketIndex >= 0) return formatCatchupTime(epg.startdateTime, tag.substring(bracketIndex + 1))
        if (tag.startsWith("(e") && bracketIndex >= 0) return formatCatchupTime(epg.enddateTime, tag.substring(bracketIndex + 1))
        return ""
    }

    fun formatCatchupTime(time: Date?, pattern: String): String {
        if ("timestamp" == pattern) return (time!!.time / 1000).toString()
        return try {
            SimpleDateFormat(pattern, Locale.getDefault()).format(time)
        } catch (ignored: IllegalArgumentException) {
            ""
        }
    }

    fun getCatchupDurationSeconds(epg: Epginfo?): Int {
        if (epg == null || epg.startdateTime == null || epg.enddateTime == null) return 0
        val duration = Math.max(0, epg.enddateTime!!.time - epg.startdateTime!!.time) / 1000
        return if (duration > Integer.MAX_VALUE) Integer.MAX_VALUE else duration.toInt()
    }
}
