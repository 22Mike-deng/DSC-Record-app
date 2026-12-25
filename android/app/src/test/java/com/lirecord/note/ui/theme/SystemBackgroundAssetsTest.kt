package com.lirecord.note.ui.theme

import com.lirecord.note.domain.model.SystemBackgrounds
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 系统内置背景资源存在性守卫：5 张图必须实际打进包内（drawable-nodpi），
 * 并且经过压缩（不能把 MB 级原图塞进 APK），同时与编码表一一对应。
 */
class SystemBackgroundAssetsTest {

    private val appDir: File by lazy {
        listOf(File("."), File("app")).map { it.absoluteFile.normalize() }
            .first { File(it, "src/main/res").isDirectory }
    }

    @Test
    fun `五张系统背景图都存在且已压缩到合理体积`() {
        SystemBackgrounds.codes.forEach { code ->
            val file = File(appDir, "src/main/res/drawable-nodpi/sys_bg_$code.jpg")
            assertTrue("缺少系统背景资源：sys_bg_$code.jpg", file.isFile)
            val size = file.length()
            assertTrue("sys_bg_$code.jpg 过小（疑似空文件）：$size 字节", size > 10 * 1024)
            assertTrue("sys_bg_$code.jpg 过大（疑似未压缩原图）：$size 字节", size <= 700 * 1024)
            // JPEG 魔数 FF D8，确认不是 HTML/占位文本
            val head = file.inputStream().use { stream ->
                ByteArray(2).also { buf -> stream.read(buf) }
            }
            assertEquals("sys_bg_$code.jpg 不是有效 JPEG", 0xFF, head[0].toInt() and 0xFF)
            assertEquals("sys_bg_$code.jpg 不是有效 JPEG", 0xD8, head[1].toInt() and 0xFF)
        }
    }

    @Test
    fun `映射表与编码表顺序一致且每项都有资源`() {
        assertEquals(
            "drawable 映射必须与 SystemBackgrounds.codes 一一对应",
            SystemBackgrounds.codes,
            systemBackgroundDrawables.keys.toList(),
        )
        assertEquals(5, systemBackgroundDrawables.size)

        val ids = SystemBackgrounds.codes.map { code ->
            val id = systemBackgroundDrawable(code)
            assertNotNull("编码 $code 缺少 drawable 映射", id)
            assertTrue("编码 $code 的 drawable id 应为有效非零值", id!! != 0)
            id
        }
        assertEquals("5 个编码必须映射到 5 个不同资源", 5, ids.toSet().size)

        assertNull("未知编码返回 null", systemBackgroundDrawable("006"))
        assertNull("空编码返回 null", systemBackgroundDrawable(""))
        assertNull("null 编码返回 null", systemBackgroundDrawable(null))
    }
}
