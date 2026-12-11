package com.github.tvbox.kt.util

import android.text.TextUtils
import com.github.tvbox.kt.bean.VodInfo
import java.text.Normalizer
import java.util.Locale
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * 集名五维解析与跨源匹配(换线路/换源定位"同一集")。
 *
 * 解析维度对齐成熟 TV 项目(fongmi  EpisodeLabelParser)的思路,按源站集名场景精简:
 *   季(season)、集号(episode)、上下集(part)、播出日期(airDate)、版本(variant)。
 *
 * 匹配策略(宁缺毋滥):双方公共维度必须全部相等才算同一集;任一公共维度对不上、
 * 或解析存在歧义,一律返回 0(不选,保持 fallback 定位),避免错播预告/半集/相邻期。
 * 综艺日期是重点:20260723期 / 2026-07-23 / 2026年7月23日 统一归一化为 2026-07-23。
 */
object EpisodeMatcher {

    private const val NUM = "[零〇一二两三四五六七八九十百千0-9]{1,8}"

    /** s01e02 复合集号 */
    private val SE = Pattern.compile("(?i)(?<![a-z0-9])s\\s*(\\d{1,3})[ ._\\-]*e\\s*(\\d{1,4})(?!\\d)")

    /** 1x02 复合集号 */
    private val CROSS = Pattern.compile("(?i)(?<![a-z0-9])(\\d{1,3})x(\\d{1,4})(?!\\d)")

    private val SEASON = Pattern.compile(
        "(?i)(?<![a-z0-9])(?:season[ ._]*|s)(\\d{1,3})(?![a-z0-9])|第\\s*($NUM)\\s*季"
    )

    private val EPISODE = Pattern.compile(
        "(?i)(?<![a-z0-9])(?:ep(?:isode)?[ ._]*|e)(\\d{1,4})(?!\\d)" +
            "|第\\s*($NUM)\\s*[集话]" +
            "|(?<![0-9零〇一二两三四五六七八九十百千])($NUM)\\s*[集话]"
    )

    /** 20260723 / 2026-07-23 / 2026.7.23 / 2026年7月23日;紧凑型可后缀"期"。 */
    private val DATE_COMPACT = Pattern.compile("(?<![0-9])(\\d{4})(\\d{2})(\\d{2})期?(?![0-9])")
    private val DATE_STD = Pattern.compile("(\\d{4})[\\-./_ ]+(\\d{1,2})[\\-./_ ]+(\\d{1,2})日?")
    private val DATE_CN = Pattern.compile("(\\d{4})年(\\d{1,2})月(\\d{1,2})日")

    /** 上/中/下(+半期/半集/部/篇)、Part1、第X部分 */
    private val PART = Pattern.compile(
        "(?i)part[ ._]*(\\d{1,2})(?!\\d)|第\\s*($NUM)\\s*部分|([上中下])(?:半期|半集|半部|半|期|集|部|篇){0,2}"
    )

    /** "上下集"合发,无法定位单集 */
    private val COMBINED_PART = Pattern.compile("上下集?|上中下集?|上半[\\s、,/&]*中?\\s*半?[\\s、,/&]*下半")

    private val VARIANT = Pattern.compile(
        "(?i)会员(?:加长)?(?:版|篇)?|加更(?:版|篇)?|纯享(?:版|篇)?|未播(?:版|篇)?|幕后(?:版|篇)?|花絮(?:版|篇)?|" +
            "预告(?:片)?|正片(?:版)?|完整版|特别篇|特别集|特辑|番外|(?<![a-z])(?:ova|oad|sp)(?![a-z])"
    )

    /** 分辨率/编码/音轨/字幕组常见尾巴,清除后避免把 1080/265 等误当集号 */
    private val PROPERTY = Pattern.compile(
        "(?i)2160p|1080[pi]|720p|480p|4k|8k|uhd|fhd|hdr10?\\+?|h\\.?26[45]|x26[45]|hevc|avc|av1|" +
            "aac|flac|dts(?:[ ._-]?hd)?|e?ac3|ddp?|opus|web-?dl|webrip|blu-?ray|bdrip|brrip|dvdrip|" +
            "(?:10|8)[ -]?bit|chs|cht|eng|jpn|kor|简繁|简体|繁体|中字|中文字幕|国语|粤语|国语中字|双字幕|高清|抢先|修复版|resource"
    )

    /** 末尾连字符集号 "- 01" */
    private val RELEASE_NUMBER = Pattern.compile("[\\-–—]\\s*(\\d{1,4})(?!\\d)[ ._]*$")

    /** 整名就是集号:"第01集"剥掉后剩 "01" / "01期" */
    private val BARE = Pattern.compile("^\\s*(?:第\\s*)?($NUM)\\s*集?\\s*$")

    /** 全N集/合集类总标,不是单集号 */
    private val CATALOG_TOTAL = Pattern.compile("全\\s*$NUM\\s*[集话]")

    private val REVISION = Pattern.compile("(?i)(?<![a-z])v(\\d{1,2})(?![a-z0-9])")

    private val NON_NAME = Pattern.compile("[^\\p{L}\\p{Nd}]+")

    /** 解析结果。 */
    data class Label(
        val raw: String,
        val season: Int?,
        val episode: Int?,
        val part: String,
        val airDate: String,
        val variant: String,
        val ambiguous: Boolean
    )

    /** 按线路 flag 取正在播放的剧集(索引越界自动收敛),无数据返回 null。 */
    fun getPlayingSeries(playingVodInfo: VodInfo?, flag: String?): VodInfo.VodSeries? {
        if (playingVodInfo == null || playingVodInfo.seriesMap == null || TextUtils.isEmpty(flag)) {
            return null
        }
        val playingList = playingVodInfo.seriesMap!![flag ?: ""]
        if (playingList == null || playingList.isEmpty()) {
            return null
        }
        val safeIndex = Math.max(0, Math.min(playingVodInfo.playIndex, playingList.size - 1))
        return playingList[safeIndex]
    }

    /** 在目标线路中定位与 currentSeries 相同的集;单集直接返回 0,匹配不到返回 -1。 */
    fun findMatchingEpisodeIndex(currentSeries: VodInfo.VodSeries?, targetList: List<VodInfo.VodSeries>?): Int {
        if (targetList == null || targetList.isEmpty()) {
            return -1
        }
        if (targetList.size == 1) {
            return 0
        }
        if (currentSeries == null || TextUtils.isEmpty(currentSeries.name)) {
            return -1
        }
        // 五维集名匹配(季/集/上下集/版本/播出日期):公共维度全部对得上才算同一集,
        // 对不上或存在歧义一律不选(matchScore=0),保持 fallback,避免错播相邻期/预告。
        var matchedIndex = -1
        var bestScore = 0
        for (i in targetList.indices) {
            val score = matchScore(currentSeries.name, targetList[i]?.name)
            if (score > bestScore) {
                bestScore = score
                matchedIndex = i
            }
        }
        return matchedIndex
    }

    /** 0 = 不同集(不选);>0 = 匹配置信度。完全同名最高,日期其次,集号再次。 */
    fun matchScore(currentName: String?, targetName: String?): Int {
        if (currentName.isNullOrBlank() || targetName.isNullOrBlank()) return 0
        val a = currentName.trim()
        val b = targetName.trim()
        if (a.equals(b, ignoreCase = true)) return 100
        val la = parse(a)
        val lb = parse(b)
        if (la.ambiguous || lb.ambiguous) return 0

        // 公共维度冲突即排除。
        if (la.season != null && lb.season != null && la.season != lb.season) return 0
        if (la.part.isNotEmpty() && lb.part.isNotEmpty() && la.part != lb.part) return 0
        // 一方明确标注上下集、另一方没有:两个源的切分粒度不同,按不同发布处理。
        if (la.part.isNotEmpty() != lb.part.isNotEmpty()) return 0
        // 预告/花絮/加更等非正片版本必须同类才匹配;正片/完整版视为默认正片。
        if (la.variant != lb.variant) return 0

        // 综艺主键:播出日期优先于集号(期号可能跨年不连续)。
        if (la.airDate.isNotEmpty() && lb.airDate.isNotEmpty()) {
            return if (la.airDate == lb.airDate) 90 else 0
        }
        // 一方按日期、一方按期号:坐标系不同,宁可不选。
        if (la.airDate.isNotEmpty() != lb.airDate.isNotEmpty()) return 0
        if (la.episode != null && lb.episode != null) {
            return if (la.episode == lb.episode) 80 else 0
        }
        // 无公共主键(如纯剧名集):不猜。
        return 0
    }

    fun parse(rawName: String?): Label {
        val raw = rawName ?: ""
        if (raw.length > 512) return Label(raw, null, null, "", "", "", true)
        var value = normalize(raw)

        val seasonSet = LinkedHashSet<Int>()
        var episode: Int? = null
        var part = ""
        var airDate = ""
        var variant = ""
        var ambiguous = false
        var episodeMarkers = 0

        // 1) 清除技术尾巴(1080p/h265/国语...),防止数字被误读。
        value = clear(PROPERTY, value)
        value = clear(REVISION, value)
        if (CATALOG_TOTAL.matcher(value).find()) return Label(raw, null, null, "", "", "", true)

        // 2) 播出日期(综艺主键),先于集号消费,避免 20260723 被截成 2026。
        val dateHit = findDate(value)
        if (dateHit != null) {
            if (dateHit.valid) {
                airDate = dateHit.date
            } else {
                ambiguous = true
            }
            value = value.removeRange(dateHit.start, dateHit.end)
        }

        // 3) 版本标记(预告/会员/纯享...),参与匹配前先消费掉。
        val variantMatcher = VARIANT.matcher(value)
        var variantSeen = ""
        while (variantMatcher.find()) {
            variantSeen = variantTag(variantMatcher.group())
        }
        if (variantSeen.isNotEmpty()) {
            variant = variantSeen
            value = clear(VARIANT, value)
        }

        // 4) 上下集。合集("上下集")或多个 part 视为歧义。
        if (COMBINED_PART.matcher(value).find()) {
            return Label(raw, null, null, "", "", variant, true)
        }
        val partMatcher = PART.matcher(value)
        val partSet = LinkedHashSet<String>()
        while (partMatcher.find()) {
            val tag = partMatcher.group(3)?.let { partOf(it) }
                ?: ("part" + number(partMatcher.group(1) ?: partMatcher.group(2) ?: ""))
            if (tag != "part" && tag != "part0") partSet.add(tag)
        }
        when {
            partSet.size > 1 -> return Label(raw, null, null, "", "", variant, true)
            partSet.size == 1 -> {
                part = partSet.first()
                value = clear(PART, value)
            }
        }

        // 5) 季标记(第X季/season X/S01)。是否多季冲突在复合集号合并后统一判定。
        val seasonMatcher = SEASON.matcher(value)
        while (seasonMatcher.find()) {
            seasonSet.add(number(firstGroup(seasonMatcher)))
        }
        if (seasonSet.size == 1 && seasonSet.first() in 0..999) {
            value = clear(SEASON, value)
        }

        // 6) 集号:s01e02 / 1x02 / 第X集话 / EP01 / 末尾-01 / 整名纯数字。
        for (pattern in listOf(SE, CROSS)) {
            val m = pattern.matcher(value)
            while (m.find()) {
                seasonSet.add(number(m.group(1)))
                episode = number(m.group(2))
                episodeMarkers++
                value = clear(pattern, value)
            }
        }
        val epMatcher = EPISODE.matcher(value)
        while (epMatcher.find()) {
            episode = number(firstGroup(epMatcher))
            episodeMarkers++
            value = clear(EPISODE, value)
        }
        if (episodeMarkers > 1) ambiguous = true
        if (episode == null && episodeMarkers == 0) {
            val release = RELEASE_NUMBER.matcher(value)
            val bare = BARE.matcher(value)
            val selected = when {
                bare.matches() -> bare
                release.find() -> release
                else -> null
            }
            if (selected != null) {
                val candidate = number(selected.group(1))
                // 1900-2099 之外的纯数字才当集号,避开年份。
                if (candidate !in 1900..2099 && candidate > 0) {
                    episode = candidate
                    value = value.replaceRange(selected.start(), selected.end(), " ")
                }
            }
        }
        // 季最终判定:SE/CROSS 复合集号也可能补充季标记。
        val season: Int? = when {
            seasonSet.size == 1 -> seasonSet.first().takeIf { it in 0..999 }
            seasonSet.size > 1 -> {
                ambiguous = true
                null
            }
            else -> null
        }
        if (episode != null && (episode <= 0 || episode > 9999)) ambiguous = true
        val finalEpisode = if (ambiguous) null else episode

        // 剩余正文若非空且没有可靠集号,说明名字主体是剧情描述,交给同名匹配。
        return Label(raw, season, finalEpisode, part, airDate, variant, ambiguous)
    }

    private data class DateHit(val date: String, val start: Int, val end: Int, val valid: Boolean)

    private fun findDate(value: String): DateHit? {
        val compact = DATE_COMPACT.matcher(value)
        while (compact.find()) {
            val y = compact.group(1)!!.toInt()
            val m = compact.group(2)!!.toInt()
            val d = compact.group(3)!!.toInt()
            if (y in 1900..2099 && m in 1..12 && d in 1..31) {
                return DateHit("%04d-%02d-%02d".format(Locale.ROOT, y, m, d), compact.start(), compact.end(), true)
            }
        }
        val std = DATE_STD.matcher(value)
        if (std.find()) {
            val y = std.group(1)!!.toInt()
            val m = std.group(2)!!.toInt()
            val d = std.group(3)!!.toInt()
            if (y in 1900..2099 && m in 1..12 && d in 1..31) {
                return DateHit("%04d-%02d-%02d".format(Locale.ROOT, y, m, d), std.start(), std.end(), true)
            }
        }
        val cn = DATE_CN.matcher(value)
        if (cn.find()) {
            val y = cn.group(1)!!.toInt()
            val m = cn.group(2)!!.toInt()
            val d = cn.group(3)!!.toInt()
            if (y in 1900..2099 && m in 1..12 && d in 1..31) {
                return DateHit("%04d-%02d-%02d".format(Locale.ROOT, y, m, d), cn.start(), cn.end(), true)
            }
        }
        return null
    }

    private fun variantTag(value: String): String {
        val v = value.lowercase(Locale.ROOT)
        return when {
            v.startsWith("预告") -> "trailer"
            v.startsWith("花絮") || v.startsWith("幕后") || v.startsWith("未播") -> "behind"
            v.startsWith("会员") -> "member"
            v.startsWith("加更") -> "extra"
            v.startsWith("纯享") -> "pure"
            v.startsWith("正片") || v.startsWith("完整版") -> ""
            else -> "special"
        }
    }

    private fun partOf(value: String): String = when (value) {
        "上" -> "upper"
        "中" -> "middle"
        "下" -> "lower"
        else -> ""
    }

    private fun normalize(value: String): String {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).trim()
            .replace('【', '[').replace('】', ']')
            .replace('兩', '两').replace('話', '话').replace('預', '预')
            .replace('別', '别').replace('輯', '辑').replace('體', '体')
            .replace('語', '语').replace('國', '国').replace('會', '会')
            .replace('員', '员').replace('長', '长').replace('純', '纯')
            .replace('導', '导').replace('後', '后').replace('發', '发')
    }

    private fun clear(pattern: Pattern, value: String): String {
        val m = pattern.matcher(value)
        if (!m.find()) return value
        m.reset()
        val sb = StringBuilder()
        var last = 0
        while (m.find()) {
            sb.append(value, last, m.start())
            sb.append(' ')
            last = m.end()
        }
        sb.append(value, last, value.length)
        return sb.toString()
    }

    private fun firstGroup(matcher: Matcher): String {
        for (index in 1..matcher.groupCount()) {
            val g = matcher.group(index)
            if (g != null) return g
        }
        return ""
    }

    private fun number(value: String): Int {
        if (value.isEmpty()) return -1
        if (value[0] >= '0' && value[0] <= '9') {
            return value.toIntOrNull() ?: -1
        }
        var total = 0
        var current = 0
        for (ch in value) {
            val unit = when (ch) {
                '十' -> 10
                '百' -> 100
                '千' -> 1000
                else -> 0
            }
            if (unit > 0) {
                total += (if (current == 0) 1 else current) * unit
                current = 0
            } else {
                val digit = when (ch) {
                    '零', '〇' -> 0
                    '一' -> 1
                    '二', '两' -> 2
                    '三' -> 3
                    '四' -> 4
                    '五' -> 5
                    '六' -> 6
                    '七' -> 7
                    '八' -> 8
                    '九' -> 9
                    else -> return -1
                }
                current = current * 10 + digit
            }
        }
        return total + current
    }

    @Suppress("unused")
    private fun debugName(value: String): String = NON_NAME.matcher(value).replaceAll("")
}
