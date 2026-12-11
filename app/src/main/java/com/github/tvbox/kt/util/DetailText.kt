package com.github.tvbox.kt.util

import android.os.Build
import android.text.Html
import android.text.TextUtils

/**
 * 详情页文本显示纯函数(从 DetailActivity 抽取)。
 *
 * 仅依赖入参与 Android 框架,不持有任何 Activity/View 状态,
 * 可独立测试与复用。函数体与原 Activity 内实现逐字一致。
 */
object DetailText {

    /** 带标签显示:空值返回空串,非空返回 tag+trim(info)。 */
    fun setTextShow(tag: String, info: String?): String {
        if (info == null || info.trim().isEmpty()) {
            return ""
        }
        return tag + info.trim()
    }

    /** 去 HTML 标签与 [a=cr:...] 标记,并压缩全部空白字符。 */
    fun removeHtmlTag(info: String?): String {
        if (TextUtils.isEmpty(info))
            return ""
        var text = info!!.replace(Regex("\\[a=cr:(?:\\{.*?\\}|\\[.*?\\])\\/](.*?)\\[\\/a]"), "$1")
        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString()
        else
            Html.fromHtml(text).toString()
        return text.replace(Regex("\\s"), "")
    }
}
