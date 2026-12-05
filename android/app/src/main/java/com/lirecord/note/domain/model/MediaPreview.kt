package com.lirecord.note.domain.model

/** 预览可展示的媒体类型。 */
enum class PreviewKind { IMAGE, VIDEO, PAGE }

/**
 * 链接预览结果。
 *
 * [playUrl] 对图片是可展示地址，对视频是可直接播放的媒体直链；
 * 无法解析出媒体时 [kind] 为 PAGE，只能交给浏览器打开。
 */
data class MediaPreview(
    val kind: PreviewKind,
    val playUrl: String? = null,
    val coverUrl: String? = null,
    /** 无法解析出媒体时的原始网页地址，供内嵌网页预览使用。 */
    val pageUrl: String? = null,
    val title: String? = null,
    val platform: String? = null,
    val definition: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val note: String? = null,
) {
    val hasPlayableMedia: Boolean get() = !playUrl.isNullOrBlank()
}

class LinkPreviewException(message: String) : Exception(message)
