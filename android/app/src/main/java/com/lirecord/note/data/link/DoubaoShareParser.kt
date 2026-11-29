package com.lirecord.note.data.link

import com.lirecord.note.domain.model.LinkPreviewException
import com.lirecord.note.domain.model.MediaPreview
import com.lirecord.note.domain.model.PreviewKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 豆包分享接口响应的解析逻辑，独立出来便于用真实响应做单元测试。
 *
 * 成功响应形如：
 * {"code":0,"data":{"play_info":{"main":"https://...mp4?...","poster_url":"...","width":720,...}}}
 */
internal object DoubaoShareParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parse(body: String): MediaPreview {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw LinkPreviewException("解析结果不是有效的 JSON") }

        val code = root.intOrNull("code") ?: -1
        if (code != 0) {
            val message = root.stringOrNull("msg").orEmpty()
            throw LinkPreviewException(
                if (message.isBlank()) "解析失败（code=$code）" else "解析失败：$message",
            )
        }

        val playInfo = root["data"]?.jsonObject?.get("play_info")?.jsonObject
            ?: throw LinkPreviewException("解析结果中没有播放信息")

        val playUrl = playInfo.stringOrNull("main")
            ?: throw LinkPreviewException("解析结果中没有可播放地址")

        return MediaPreview(
            kind = PreviewKind.VIDEO,
            playUrl = playUrl,
            coverUrl = playInfo.stringOrNull("poster_url"),
            platform = "豆包",
            definition = playInfo.stringOrNull("definition"),
            width = playInfo["width"]?.jsonPrimitive?.intOrNull,
            height = playInfo["height"]?.jsonPrimitive?.intOrNull,
            note = "未登录解析到的是带水印的预览版本，高清原片需在豆包内查看",
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.intOrNull(key: String): Int? =
        this[key]?.jsonPrimitive?.intOrNull
}
