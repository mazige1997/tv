package com.github.tvbox.kt.util

import android.text.TextUtils
import com.github.tvbox.kt.bean.Epginfo
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URLEncoder
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 直播 EPG 解析纯函数集群(从 LivePlayActivity 抽取)。
 *
 * 仅依赖入参与 [Epginfo] 类型,不持有任何 Activity/View/静态缓存状态,
 * 可独立测试与复用。时间统一按 GMT+8 解析,与原 Activity 内实现逐字一致。
 */
object EpgParser {

    /** 取第一个空格前的子串(频道名去后缀);空串原样返回。 */
    fun getFirstPartBeforeSpace(str: String?): String? {
        if (str == null || str.isEmpty()) {
            return str
        }
        val spaceIndex = str.indexOf(' ')
        return if (spaceIndex == -1) {
            str
        } else {
            str.substring(0, spaceIndex)
        }
    }

    /** 找到当前时间所在节目的索引(倒序命中),跨天结束时间自动 +1 天。 */
    fun findCurrentEpgIndex(epgList: List<Epginfo>?): Int {
        if (epgList == null || epgList.isEmpty()) return -1
        val now = Date()
        for (i in epgList.indices.reversed()) {
            val epgInfo = epgList[i]
            if (epgInfo == null || epgInfo.startdateTime == null || epgInfo.enddateTime == null) {
                continue
            }
            var endDateTime: Date? = epgInfo.enddateTime
            if (!endDateTime!!.after(epgInfo.startdateTime)) {
                val calendar = Calendar.getInstance()
                calendar.time = endDateTime
                calendar.add(Calendar.DAY_OF_MONTH, 1)
                endDateTime = calendar.time
            }
            if (!now.before(epgInfo.startdateTime) && now.before(endDateTime)) {
                return i
            }
        }
        return -1
    }

    /** 按地址模板构造 EPG 请求 URL:支持 {name}/{date} 占位、xml 直链、默认 query 拼接。 */
    fun buildEpgUrl(address: String, epgTagName: String, date: Date, timeFormat: SimpleDateFormat): String {
        return if (address.contains("{name}") || address.contains("{date}")) {
            address.replace("{name}", encodeEpgParam(epgTagName)).replace("{date}", timeFormat.format(date))
        } else if (isXmlEpgAddress(address)) {
            address
        } else {
            address + (if (address.contains("?")) "&" else "?") + "ch=" + encodeEpgParam(epgTagName) + "&date=" + timeFormat.format(date)
        }
    }

    /** URL 编码 EPG 参数,空格转 %20。 */
    fun encodeEpgParam(value: String?): String {
        return try {
            URLEncoder.encode(value ?: "", "UTF-8").replace("+", "%20")
        } catch (e: Exception) {
            value ?: ""
        }
    }

    /** 构造频道名候选列表(去空格/CCTV 归一化/原名),去重,至少保留一个空串。 */
    fun buildEpgQueryNames(channelName: String, channelNameReal: String, epgTagName: String): ArrayList<String> {
        val queryNames = ArrayList<String>()
        addEpgQueryName(queryNames, epgTagName)
        addEpgQueryName(queryNames, channelNameReal)
        addEpgQueryName(queryNames, normalizeEpgChannelName(getFirstPartBeforeSpace(channelName)))
        addEpgQueryName(queryNames, getFirstPartBeforeSpace(channelName))
        addEpgQueryName(queryNames, channelName)
        if (queryNames.isEmpty()) {
            queryNames.add("")
        }
        return queryNames
    }

    fun addEpgQueryName(queryNames: ArrayList<String>, name: String?) {
        if (name == null) return
        val trimName = name.trim()
        if (trimName.isEmpty() || queryNames.contains(trimName)) return
        queryNames.add(trimName)
    }

    fun isTemplateEpgAddress(address: String?): Boolean {
        return address != null && (address.contains("{name}") || address.contains("{date}"))
    }

    fun isXmlEpgAddress(address: String?): Boolean {
        if (address == null) {
            return false
        }
        var lowerAddress = address.lowercase()
        val queryIndex = lowerAddress.indexOf("?")
        if (queryIndex >= 0) {
            lowerAddress = lowerAddress.substring(0, queryIndex)
        }
        return lowerAddress.endsWith(".xml")
    }

    fun isXmlEpgResponse(response: String?): Boolean {
        if (response == null) {
            return false
        }
        val trimResponse = response.trim()
        return trimResponse.startsWith("<?xml") || trimResponse.startsWith("<tv") || trimResponse.contains("<programme")
    }

    @Throws(JSONException::class)
    fun parseJsonEpg(response: String, date: Date): ArrayList<Epginfo> {
        val epgList = ArrayList<Epginfo>()
        val jsonObject = JSONObject(response)
        val channelName = jsonObject.optString("channel_name", jsonObject.optString("channel", ""))
        if (isUnavailableEpgText(channelName)) {
            return epgList
        }
        val epgArray = findJsonEpgArray(jsonObject)
        if (epgArray == null) {
            return epgList
        }
        for (i in 0 until epgArray.length()) {
            val item = epgArray.optJSONObject(i)
            if (item == null) {
                continue
            }
            val title = cleanEpgTitle(item.optString("title", item.optString("name", "")))
            if (TextUtils.isEmpty(title) || isUnavailableEpgText(title)) {
                continue
            }
            val startText = item.optString("start", item.optString("start_time", item.optString("starttime", "")))
            val endText = item.optString("end", item.optString("end_time", item.optString("endtime", "")))
            val startDate = parseJsonEpgDate(date, startText)
            var endDate = parseJsonEpgDate(date, endText)
            if (startDate == null || endDate == null) {
                continue
            }
            if (!endDate.after(startDate)) {
                endDate = Date(endDate.time + TimeUnit.DAYS.toMillis(1))
            }
            epgList.add(createXmlEpgInfo(date, title, startDate, endDate, epgList.size))
        }
        return epgList
    }

    fun findJsonEpgArray(jsonObject: JSONObject): JSONArray? {
        var epgArray = jsonObject.optJSONArray("epg_data")
        if (epgArray != null) return epgArray
        epgArray = jsonObject.optJSONArray("data")
        if (epgArray != null) return epgArray
        epgArray = jsonObject.optJSONArray("list")
        if (epgArray != null) return epgArray
        val dataObject = jsonObject.optJSONObject("data")
        if (dataObject != null) {
            epgArray = dataObject.optJSONArray("epg_data")
            if (epgArray != null) return epgArray
            epgArray = dataObject.optJSONArray("list")
        }
        return epgArray
    }

    fun parseJsonEpgDate(date: Date, timeText: String?): Date? {
        if (timeText == null || timeText.trim().isEmpty()) {
            return null
        }
        val trimText = timeText.trim()
        val fullPatterns = arrayOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
        for (pattern in fullPatterns) {
            try {
                val dateFormat = SimpleDateFormat(pattern, Locale.getDefault())
                dateFormat.timeZone = TimeZone.getTimeZone("GMT+8:00")
                return dateFormat.parse(trimText)
            } catch (ignored: ParseException) {
            }
        }
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        dayFormat.timeZone = TimeZone.getTimeZone("GMT+8:00")
        val dayText = dayFormat.format(date)
        val timePatterns = arrayOf("HH:mm:ss", "HH:mm")
        for (pattern in timePatterns) {
            try {
                val dateFormat = SimpleDateFormat("yyyy-MM-dd " + pattern, Locale.getDefault())
                dateFormat.timeZone = TimeZone.getTimeZone("GMT+8:00")
                return dateFormat.parse(dayText + " " + trimText)
            } catch (ignored: ParseException) {
            }
        }
        return null
    }

    fun cleanEpgTitle(title: String?): String {
        if (title == null) {
            return ""
        }
        return title.replace(" --免费使用", "")
            .replace("--免费使用", "")
            .trim()
    }

    fun isUnavailableEpgText(text: String?): Boolean {
        return text != null && (text.contains("未提供") || text.contains("暂无"))
    }

    fun normalizeEpgChannelName(channelName: String?): String {
        if (channelName == null) {
            return ""
        }
        val trimName = channelName.trim()
        val compactName = trimName.replace("-", "").replace(" ", "")
        val cctvMatcher = Pattern.compile("(?i)^(CCTV\\d+(?:\\+|K)?)(?:[\\u4e00-\\u9fa5].*|$)").matcher(compactName)
        if (cctvMatcher.matches()) {
            return cctvMatcher.group(1)!!.uppercase()
        }
        if (compactName.uppercase().startsWith("CCTV")) {
            return compactName.uppercase()
        }
        return trimName
    }

    fun parseXmlEpg(xml: String, channelName: String, date: Date): ArrayList<Epginfo> {
        val epgList = ArrayList<Epginfo>()
        try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isIgnoringComments = true
            factory.isCoalescing = true
            try {
                factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
                factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            } catch (ignored: Exception) {
            }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
            val document = builder.parse(InputSource(StringReader(xml)))
            document.documentElement.normalize()

            val targetName = normalizeEpgChannelName(channelName)
            val channelIds = ArrayList<String>()
            val channelNodes: NodeList = document.getElementsByTagName("channel")
            for (i in 0 until channelNodes.length) {
                val channelNode = channelNodes.item(i)
                if (channelNode.nodeType != Node.ELEMENT_NODE) {
                    continue
                }
                val channelElement = channelNode as Element
                val channelId = channelElement.getAttribute("id")
                if (targetName == normalizeEpgChannelName(channelId)) {
                    channelIds.add(channelId)
                    continue
                }
                val displayNameNodes = channelElement.getElementsByTagName("display-name")
                for (j in 0 until displayNameNodes.length) {
                    val displayName = displayNameNodes.item(j).textContent
                    if (targetName == normalizeEpgChannelName(displayName)) {
                        channelIds.add(channelId)
                        break
                    }
                }
            }

            val dayStart = getDayStart(date)
            val dayEnd = Date(dayStart.time + TimeUnit.DAYS.toMillis(1))
            val programmeNodes: NodeList = document.getElementsByTagName("programme")
            for (i in 0 until programmeNodes.length) {
                val programmeNode = programmeNodes.item(i)
                if (programmeNode.nodeType != Node.ELEMENT_NODE) {
                    continue
                }
                val programmeElement = programmeNode as Element
                val programmeChannel = programmeElement.getAttribute("channel")
                if (!channelIds.contains(programmeChannel) && targetName != normalizeEpgChannelName(programmeChannel)) {
                    continue
                }

                val startDate = parseXmlTvDate(programmeElement.getAttribute("start"))
                val endDate = parseXmlTvDate(programmeElement.getAttribute("stop"))
                if (startDate == null || endDate == null || !endDate.after(startDate)) {
                    continue
                }
                if (!startDate.before(dayEnd) || !endDate.after(dayStart)) {
                    continue
                }

                var title = ""
                val titleNodes = programmeElement.getElementsByTagName("title")
                if (titleNodes.length > 0) {
                    title = titleNodes.item(0).textContent
                }
                epgList.add(createXmlEpgInfo(date, title, startDate, endDate, epgList.size))
            }
        } catch (exception: Exception) {
            exception.printStackTrace()
        }
        return epgList
    }

    @Throws(ParseException::class)
    fun getDayStart(date: Date): Date {
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        dayFormat.timeZone = TimeZone.getTimeZone("GMT+8:00")
        return dayFormat.parse(dayFormat.format(date))
    }

    fun parseXmlTvDate(dateText: String?): Date? {
        if (dateText == null || dateText.trim().isEmpty()) {
            return null
        }
        val trimDate = dateText.trim()
        try {
            return SimpleDateFormat("yyyyMMddHHmmss Z", Locale.getDefault()).parse(trimDate)
        } catch (ignored: ParseException) {
        }
        try {
            val dateFormat = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault())
            dateFormat.timeZone = TimeZone.getTimeZone("GMT+8:00")
            return dateFormat.parse(trimDate)
        } catch (ignored: ParseException) {
        }
        return null
    }

    fun createXmlEpgInfo(epgDate: Date, title: String, startDate: Date, endDate: Date, index: Int): Epginfo {
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val epgInfo = Epginfo(epgDate, title, epgDate, timeFormat.format(startDate), timeFormat.format(endDate), index)
        epgInfo.startdateTime = startDate
        epgInfo.enddateTime = endDate
        epgInfo.start = timeFormat.format(startDate)
        epgInfo.end = timeFormat.format(endDate)
        epgInfo.originStart = epgInfo.start
        epgInfo.originEnd = epgInfo.end
        epgInfo.datestart = Integer.parseInt(epgInfo.start!!.replace(":", ""))
        epgInfo.dateend = Integer.parseInt(epgInfo.end!!.replace(":", ""))
        return epgInfo
    }
}
