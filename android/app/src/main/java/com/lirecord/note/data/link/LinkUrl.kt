package com.lirecord.note.data.link

import java.net.URI
import java.net.URLDecoder

/** 轻量 URL 解析工具，避免依赖 Android 的 Uri，便于单元测试。 */
object LinkUrl {

    fun isHttp(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun host(url: String): String? = runCatching {
        URI(url.trim()).host?.lowercase()
    }.getOrNull()

    fun path(url: String): String = runCatching {
        URI(url.trim()).path.orEmpty()
    }.getOrDefault("")

    fun queryParam(url: String, name: String): String? {
        val rawQuery = runCatching { URI(url.trim()).rawQuery }.getOrNull() ?: return null
        return rawQuery.split('&').firstNotNullOfOrNull { part ->
            val index = part.indexOf('=')
            if (index <= 0) return@firstNotNullOfOrNull null
            if (part.substring(0, index) != name) return@firstNotNullOfOrNull null
            runCatching { URLDecoder.decode(part.substring(index + 1), "UTF-8") }.getOrNull()
        }
    }

    fun extension(url: String): String {
        val lastSegment = path(url).substringAfterLast('/', "")
        val dot = lastSegment.lastIndexOf('.')
        if (dot < 0) return ""
        return lastSegment.substring(dot + 1).lowercase()
    }
}
