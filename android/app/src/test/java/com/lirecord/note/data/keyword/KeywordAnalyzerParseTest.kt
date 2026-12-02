package com.lirecord.note.data.keyword

import com.lirecord.note.domain.model.KeywordKind
import com.lirecord.note.domain.model.ModelException
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI 返回内容的各种"脏"格式都要能解析出来。 */
class KeywordAnalyzerParseTest {

    private val analyzer = KeywordAnalyzer(OkHttpClient())

    @Test
    fun `裸 JSON 可以解析`() {
        val groups = analyzer.parseGroupsFromContent(
            """{"图片":{"风格":["赛博朋克","暗黑系"],"光影":["霓虹侧光"]}}""",
            listOf(KeywordKind.IMAGE),
        )
        assertEquals(2, groups.size)
        assertEquals(KeywordKind.IMAGE, groups[0].kind)
        assertEquals("STYLE", groups[0].categoryCode)
        assertEquals(listOf("赛博朋克", "暗黑系"), groups[0].items)
    }

    /** 这是线上报「不是 JSON 结果」的根因：剥围栏时把内容清空了。 */
    @Test
    fun `md 围栏包裹的 JSON 可以解析`() {
        val content = """
            好的，分析结果如下：
            ```json
            {"图片":{"质感":["胶片颗粒","次表面散射"]}}
            ```
            以上就是全部关键词。
        """.trimIndent()

        val groups = analyzer.parseGroupsFromContent(content, listOf(KeywordKind.IMAGE))
        assertEquals(1, groups.size)
        assertEquals("TEXTURE", groups[0].categoryCode)
        assertEquals(listOf("胶片颗粒", "次表面散射"), groups[0].items)
    }

    @Test
    fun `无 json 标记的围栏也可以解析`() {
        val groups = analyzer.parseGroupsFromContent(
            "```\n{\"图片\":{\"服装\":[\"明纱长裙\"]}}\n```",
            listOf(KeywordKind.IMAGE),
        )
        assertEquals("OUTFIT", groups[0].categoryCode)
    }

    @Test
    fun `前后有解释文字仍能截出 JSON`() {
        val content = "下面是要的结果 {\"图片\":{\"风格\":[\"国风\"]}} 希望有帮助"
        val groups = analyzer.parseGroupsFromContent(content, listOf(KeywordKind.IMAGE))
        assertEquals(listOf("国风"), groups[0].items)
    }

    @Test
    fun `末尾多余逗号可以容错`() {
        val groups = analyzer.parseGroupsFromContent(
            """{"图片":{"风格":["国风","仙侠",]}}""",
            listOf(KeywordKind.IMAGE),
        )
        assertEquals(2, groups[0].items.size)
    }

    @Test
    fun `同时返回多个大类时按大类分组`() {
        val content = """
            ```json
            {"图片":{"摄像机参数":["85mm"]},"视频":{"运镜方式":["慢推"]}}
            ```
        """.trimIndent()
        val groups = analyzer.parseGroupsFromContent(
            content,
            listOf(KeywordKind.IMAGE, KeywordKind.VIDEO),
        )
        assertEquals(2, groups.size)
        assertTrue(groups.any { it.kind == KeywordKind.IMAGE && it.categoryCode == "CAMERA" })
        assertTrue(groups.any { it.kind == KeywordKind.VIDEO && it.categoryCode == "CAMERA_MOVE" })
    }

    @Test
    fun `平铺格式归到第一个大类`() {
        val groups = analyzer.parseGroupsFromContent(
            """{"基础风格":["赛博朋克"]}""",
            listOf(KeywordKind.VIDEO),
        )
        assertEquals(KeywordKind.VIDEO, groups[0].kind)
        assertEquals("STYLE_BASE", groups[0].categoryCode)
    }

    @Test
    fun `子类名不属于该大类时归到其他`() {
        val groups = analyzer.parseGroupsFromContent(
            """{"风格":["赛博朋克"]}""",
            listOf(KeywordKind.VIDEO),
        )
        assertEquals("OTHER", groups[0].categoryCode)
    }

    @Test
    fun `完全不是 JSON 时抛出带片段的可读错误`() {
        val error = assertThrows(ModelException::class.java) {
            analyzer.parseGroupsFromContent("抱歉，我无法完成这个请求", listOf(KeywordKind.IMAGE))
        }
        assertTrue(error.message.orEmpty().contains("没有按 JSON 格式返回"))
        assertTrue(error.message.orEmpty().contains("抱歉"))
    }
}
