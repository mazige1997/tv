package com.github.tvbox.kt.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 集名五维匹配的关键场景回归(综艺日期/上下集/版本/复合集号)。 */
class EpisodeMatcherTest {

    private fun score(a: String, b: String) = EpisodeMatcher.matchScore(a, b)

    // ---- 综艺日期 ----
    @Test
    fun `compact date with qi suffix matches dotted date`() {
        assertTrue(score("第20260723期", "2026-07-23") >= 80)
        assertTrue(score("20260723期", "2026年7月23日") >= 80)
    }

    @Test
    fun `different dates never match`() {
        assertEquals(0, score("第20260723期", "第20260724期"))
    }

    @Test
    fun `date vs plain episode number does not match`() {
        // 一方按日期、一方按期号:坐标系不同,宁可不选。
        assertEquals(0, score("第20260723期", "第1期"))
    }

    @Test
    fun `compact date is not truncated to year`() {
        val label = EpisodeMatcher.parse("第20260723期")
        assertEquals("2026-07-23", label.airDate)
        assertEquals(null, label.episode)
    }

    // ---- 剧集号 ----
    @Test
    fun `same episode across naming styles`() {
        assertTrue(score("第01集", "01") >= 80)
        assertTrue(score("第12集", "EP12") >= 80)
        assertTrue(score("第二集", "第2集") >= 80)
    }

    @Test
    fun `different episodes never match`() {
        assertEquals(0, score("第01集", "第02集"))
    }

    @Test
    fun `season conflict blocks match`() {
        assertEquals(0, score("S01E01", "S02E01"))
    }

    @Test
    fun `compound se matches plain episode`() {
        assertTrue(score("S02E05", "第5集") >= 80)
    }

    @Test
    fun `resolution numbers are not episode numbers`() {
        assertTrue(score("第01集", "第01集 1080P") >= 80)
        assertTrue(score("第01集 4K国语", "01") >= 80)
    }

    // ---- 上下集 ----
    @Test
    fun `upper part matches upper part only`() {
        assertTrue(score("第01集上", "01集(上)") >= 80)
        assertEquals(0, score("第01集上", "第01集下"))
        assertEquals(0, score("第01集上", "第01集"))
    }

    @Test
    fun `combined upper-lower is ambiguous`() {
        val label = EpisodeMatcher.parse("第01集上下")
        assertTrue(label.ambiguous)
    }

    // ---- 版本 ----
    @Test
    fun `trailer never matches main episode`() {
        assertEquals(0, score("第01集", "第01集 预告"))
        assertEquals(0, score("第20260723期", "第20260723期 预告片"))
    }

    @Test
    fun `member edition matches member edition`() {
        assertTrue(score("第01集 会员版", "01 会员加长版") >= 80)
    }

    @Test
    fun `pure edition matches pure edition`() {
        assertTrue(score("第20260723期 纯享", "20260723 纯享版") >= 80)
    }

    // ---- 兜底 ----
    @Test
    fun `identical names always match`() {
        assertTrue(score("花好月圆夜", "花好月圆夜") == 100)
    }

    @Test
    fun `plot-like titles without shared keys do not match`() {
        assertEquals(0, score("风起洛阳", "洛阳往事"))
    }

    @Test
    fun `catalog total is not an episode`() {
        val label = EpisodeMatcher.parse("全46集")
        assertTrue(label.ambiguous || label.episode == null)
    }

    @Test
    fun `plain episode number falls back safely`() {
        val label = EpisodeMatcher.parse("01")
        assertEquals(1, label.episode)
    }
}
