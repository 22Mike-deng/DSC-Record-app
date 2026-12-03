package com.lirecord.note.domain.validation

import com.lirecord.note.domain.model.RecordInput
import com.lirecord.note.domain.model.RecordType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 图片记录多图（上限 5 张）的校验规则。 */
class RecordMultiImageValidationTest {

    private fun input(images: List<String>) = RecordInput(
        type = RecordType.IMAGE,
        title = "测试标题",
        contentUrl = "https://example.com/first.jpg",
        prompt = "提示词",
        categoryId = 1L,
        albumId = null,
        imageUrls = images,
    )

    @Test
    fun `一张首图加四张附加图通过校验`() {
        val errors = RecordValidator.validate(
            input(listOf("https://a.com/2.jpg", "https://a.com/3.jpg", "https://a.com/4.jpg", "https://a.com/5.jpg")),
        )
        assertNull(errors.contentUrl)
    }

    @Test
    fun `超过五张被拒绝`() {
        val errors = RecordValidator.validate(
            input((2..6).map { "https://a.com/$it.jpg" }),
        )
        assertEquals("最多只能添加 5 张图片", errors.contentUrl)
    }

    @Test
    fun `附加图不是 HTTP 链接时报错`() {
        val errors = RecordValidator.validate(input(listOf("ftp://a.com/2.jpg")))
        assertEquals("请为每张图片填写有效链接，或重新从相册选择", errors.contentUrl)
    }

    @Test
    fun `附加图与首图重复时报错`() {
        val errors = RecordValidator.validate(input(listOf("https://example.com/first.jpg")))
        assertEquals("图片链接不能与首图重复", errors.contentUrl)
    }

    @Test
    fun `空白附加图不影响校验`() {
        val errors = RecordValidator.validate(input(listOf("   ", "")))
        assertNull(errors.contentUrl)
    }

    @Test
    fun `视频记录忽略附加图`() {
        val errors = RecordValidator.validate(
            input((2..9).map { "https://a.com/$it.jpg" }).copy(type = RecordType.VIDEO),
        )
        assertTrue(errors.contentUrl == null)
    }

    @Test
    fun `相册本地图片地址能通过校验`() {
        val errors = RecordValidator.validate(input(listOf("local://a.jpg", "local://b.jpg")))
        assertNull(errors.contentUrl)
    }

    @Test
    fun `首图是本地图片时也通过校验`() {
        val local = RecordInput(
            type = RecordType.IMAGE,
            title = "测试标题",
            contentUrl = "local://cover.jpg",
            prompt = "提示词",
            categoryId = 1L,
            albumId = null,
            imageUrls = emptyList(),
        )
        assertNull(RecordValidator.validate(local).contentUrl)
    }

    @Test
    fun `备份占位符不会被当成可加载的本地图片`() {
        // 占位符能通过校验（避免导入后编辑时校验失败），但展示层会走占位插画
        val placeholder = RecordInput(
            type = RecordType.IMAGE,
            title = "测试标题",
            contentUrl = "local://backup-image-1",
            prompt = "提示词",
            categoryId = 1L,
            albumId = null,
            imageUrls = emptyList(),
        )
        assertNull(RecordValidator.validate(placeholder).contentUrl)
    }
}
