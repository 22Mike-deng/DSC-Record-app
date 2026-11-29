package com.lirecord.note.data.link

import com.lirecord.note.domain.model.LinkPreviewException
import com.lirecord.note.domain.model.PreviewKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkUrlTest {

    private val doubao =
        "https://www.doubao.com/video-sharing?source_type=mobile&share_id=63048940646252802" +
            "&video_id=v0d69cg10004db9pit27dldedgocscd0"

    @Test
    fun `解析主机与路径`() {
        assertEquals("www.doubao.com", LinkUrl.host(doubao))
        assertEquals("/video-sharing", LinkUrl.path(doubao))
        assertTrue(LinkUrl.isHttp(doubao))
    }

    @Test
    fun `提取查询参数`() {
        assertEquals("63048940646252802", LinkUrl.queryParam(doubao, "share_id"))
        assertEquals("v0d69cg10004db9pit27dldedgocscd0", LinkUrl.queryParam(doubao, "video_id"))
        assertEquals("mobile", LinkUrl.queryParam(doubao, "source_type"))
        assertEquals(null, LinkUrl.queryParam(doubao, "missing"))
    }

    @Test
    fun `识别媒体扩展名`() {
        assertEquals("mp4", LinkUrl.extension("https://a.com/v/clip.MP4?x=1"))
        assertEquals("jpg", LinkUrl.extension("https://a.com/img/cover.jpg"))
        assertEquals("", LinkUrl.extension("https://a.com/video-sharing"))
        assertEquals("", LinkUrl.extension("https://a.com/"))
    }

    @Test
    fun `非 HTTP 链接不被接受`() {
        assertEquals(false, LinkUrl.isHttp("ftp://a.com/x.mp4"))
        assertEquals(false, LinkUrl.isHttp("example.com/x.mp4"))
        assertEquals(true, LinkUrl.isHttp("HTTP://a.com/x.mp4"))
    }
}

class DoubaoShareParserTest {

    @Test
    fun `解析成功时返回视频直链与封面`() {
        val preview = DoubaoShareParser.parse(SUCCESS_BODY)

        assertEquals(PreviewKind.VIDEO, preview.kind)
        assertEquals("https://v5-se-jltc-default.365yg.com/video/tos/cn/clip.mp4?a=0", preview.playUrl)
        assertEquals("https://p26-sign.douyinpic.com/poster.jpeg", preview.coverUrl)
        assertEquals("豆包", preview.platform)
        assertEquals("720p", preview.definition)
        assertEquals(720, preview.width)
        assertEquals(1280, preview.height)
        assertNotNull(preview.note)
        assertTrue(preview.hasPlayableMedia)
    }

    @Test
    fun `业务错误码转成可读消息`() {
        val error = assertThrows(LinkPreviewException::class.java) {
            DoubaoShareParser.parse("""{"code":710010202,"msg":"系统错误"}""")
        }
        assertTrue(error.message.orEmpty().contains("系统错误"))
    }

    @Test
    fun `缺少播放信息时报错`() {
        val error = assertThrows(LinkPreviewException::class.java) {
            DoubaoShareParser.parse("""{"code":0,"data":{}}""")
        }
        assertTrue(error.message.orEmpty().contains("播放信息"))
    }

    @Test
    fun `非 JSON 内容报错`() {
        assertThrows(LinkPreviewException::class.java) {
            DoubaoShareParser.parse("<html>502 Bad Gateway</html>")
        }
    }

    private companion object {
        val SUCCESS_BODY = """
            {"code":0,"msg":"","data":{
              "play_info":{
                "main":"https://v5-se-jltc-default.365yg.com/video/tos/cn/clip.mp4?a=0",
                "backup":"https://backup.example.com/clip.mp4",
                "height":1280,
                "width":720,
                "definition":"720p",
                "poster_url":"https://p26-sign.douyinpic.com/poster.jpeg"
              },
              "user_info":{},
              "prompt":{},
              "source_info":{}
            }}
        """.trimIndent()
    }
}
