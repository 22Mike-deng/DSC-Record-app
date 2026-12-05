package com.lirecord.note.data.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTextParserTest {

    /** 用户反馈的原始抖音口令，链接后面紧跟空格与另一段口令碎片。 */
    private val douyinShare = "8.74 复制打开抖音，看看【冢寻的图文作品】斗一完结，神印完结，斗破完结，" +
        "巴巴塔离开吞噬星空也... https://v.douyin.com/T-a5eMUzekw/ f@B.gB :7pm XMw:/ 08/09"

    @Test
    fun `从抖音口令中提取链接`() {
        assertEquals("https://v.douyin.com/T-a5eMUzekw/", ShareTextParser.extractFirst(douyinShare))
        assertTrue(ShareTextParser.isShareText(douyinShare))
    }

    @Test
    fun `纯链接输入原样返回且不算分享文案`() {
        val url = "https://v.douyin.com/borh0PDbk8g/"
        assertEquals(url, ShareTextParser.extractFirst(url))
        assertFalse(ShareTextParser.isShareText(url))
    }

    @Test
    fun `去掉链接末尾的中文标点与括号`() {
        assertEquals(
            "https://example.com/a.jpg",
            ShareTextParser.extractFirst("看图【https://example.com/a.jpg】很好看"),
        )
        assertEquals(
            "https://example.com/a",
            ShareTextParser.extractFirst("地址：https://example.com/a，谢谢"),
        )
    }

    @Test
    fun `没有链接时返回空`() {
        assertNull(ShareTextParser.extractFirst("复制这段文字，打开抖音看看"))
        assertNull(ShareTextParser.extractFirst(""))
        assertFalse(ShareTextParser.isShareText(""))
    }

    @Test
    fun `全角空格也作为分隔`() {
        assertEquals(
            "https://a.com/x",
            ShareTextParser.extractFirst("口令\u3000https://a.com/x\u3000结尾"),
        )
    }

    @Test
    fun `提取多个链接并按顺序去重`() {
        assertEquals(
            listOf("https://a.com/1", "https://b.com/2"),
            ShareTextParser.extractAll("https://a.com/1 然后 https://b.com/2 再 https://a.com/1"),
        )
    }
}
