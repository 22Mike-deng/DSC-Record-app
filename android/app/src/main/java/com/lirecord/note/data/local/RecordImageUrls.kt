package com.lirecord.note.data.local

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * `creation_records.image_urls` 的编解码。
 *
 * 该列只存首图之外的图片，用 JSON 数组字符串落库；为空时存空串，
 * 这样老数据（迁移后默认为 ''）与"只有一张图"的记录都走同一套逻辑。
 */
object RecordImageUrls {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val listSerializer = ListSerializer(String.serializer())

    fun decode(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val element = json.parseToJsonElement(raw)
            element.jsonArray
                // 只接受真正的字符串元素：宽松解析会把数字转成 "1"，那不该变成图片地址。
                .filter { it is JsonPrimitive && it.isString }
                .mapNotNull { it.jsonPrimitive.contentOrNull }
                .filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun encode(urls: List<String>): String =
        if (urls.isEmpty()) "" else json.encodeToString(listSerializer, urls)
}
