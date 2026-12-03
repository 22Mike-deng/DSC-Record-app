package com.lirecord.note.data.image

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.lirecord.note.domain.model.ImageRef
import java.io.File
import java.util.UUID

/**
 * 相册图片的本地存储。
 *
 * 选定相册图片后把它**复制**进应用私有目录，记录里只存 `local://文件名`。
 * 这样重装前的旧链接不会失效，也不依赖相册里那张原图是否还在。
 * 备份不带文件，导出时统一换成 [ImageRef.backupPlaceholder]。
 */
object LocalImageStore {

    private const val DIR_NAME = "record_images"

    /** 复制相册图片到私有目录，返回 `local://文件名`；失败返回 null。 */
    fun save(context: Context, uri: Uri): String? = runCatching {
        val directory = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val fileName = "${UUID.randomUUID()}.${extensionOf(context, uri)}"
        val target = File(directory, fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        if (target.length() <= 0L) {
            target.delete()
            return null
        }
        ImageRef.SCHEME + fileName
    }.getOrNull()

    /** 本地图对应的文件；不存在返回 null。 */
    fun file(context: Context, url: String?): File? {
        if (!ImageRef.isLocal(url)) return null
        if (ImageRef.isPlaceholder(url)) return null
        val name = url!!.removePrefix(ImageRef.SCHEME)
        if (name.isBlank() || name.contains('/')) return null
        val file = File(File(context.filesDir, DIR_NAME), name)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    /**
     * 给 Coil 用的 model：
     * - 本地图 → File
     * - 占位符 / 文件缺失 → null（让界面走内置占位插画，不去请求）
     * - 网络链接 → 原字符串
     */
    fun model(context: Context, url: String?): Any? = when {
        url.isNullOrBlank() -> null
        ImageRef.isPlaceholder(url) -> null
        ImageRef.isLocal(url) -> file(context, url)
        else -> url
    }

    /** 删除记录时顺手清掉本地文件，避免私有目录越积越大。 */
    fun delete(context: Context, url: String?) {
        if (!ImageRef.isLocal(url) || ImageRef.isPlaceholder(url)) return
        runCatching { file(context, url)?.delete() }
    }

    fun deleteAll(context: Context, urls: List<String>) {
        urls.forEach { delete(context, it) }
    }

    private fun extensionOf(context: Context, uri: Uri): String {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val fromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        if (!fromMime.isNullOrBlank()) return fromMime.lowercase()
        val fromName = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
        return if (fromName in setOf("jpg", "jpeg", "png", "webp", "heic", "heif")) {
            fromName!!
        } else {
            "jpg"
        }
    }
}
