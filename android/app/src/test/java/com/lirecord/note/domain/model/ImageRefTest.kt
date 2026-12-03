package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageRefTest {

    @Test
    fun `本地地址与网络链接能区分`() {
        assertTrue(ImageRef.isLocal("local://abc.jpg"))
        assertFalse(ImageRef.isLocal("https://example.com/a.jpg"))
        assertFalse(ImageRef.isLocal(""))
        assertFalse(ImageRef.isLocal(null))
    }

    @Test
    fun `占位符单独识别且不算可加载的本地图`() {
        val placeholder = ImageRef.backupPlaceholder(2)
        assertTrue(ImageRef.isLocal(placeholder))
        assertTrue(ImageRef.isPlaceholder(placeholder))
        assertFalse(ImageRef.isPlaceholder("local://abc.jpg"))
    }

    @Test
    fun `备份导出时本地图换占位符而链接保持不变`() {
        assertEquals(
            "local://backup-image-1",
            ImageRef.toBackupUrl("local://abc.jpg", 1),
        )
        assertEquals(
            "https://example.com/a.jpg",
            ImageRef.toBackupUrl("https://example.com/a.jpg", 1),
        )
    }

    @Test
    fun `多张本地图占位符编号不同不会被去重合并`() {
        val first = ImageRef.toBackupUrl("local://a.jpg", 1)
        val second = ImageRef.toBackupUrl("local://b.jpg", 2)
        assertNotEquals(first, second)
        assertEquals(2, listOf(first, second).distinct().size)
    }

    @Test
    fun `来源按首图判断`() {
        assertEquals(ImageSource.LOCAL, ImageSource.of("local://a.jpg"))
        assertEquals(ImageSource.LINK, ImageSource.of("https://example.com/a.jpg"))
        assertEquals(ImageSource.LINK, ImageSource.of(""))
    }
}
