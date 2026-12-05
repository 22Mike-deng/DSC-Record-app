package com.lirecord.note.data.link

import com.lirecord.note.domain.model.LinkPreviewException
import com.lirecord.note.domain.model.MediaPreview
import com.lirecord.note.domain.model.PreviewKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 链接预览与媒体直链解析。
 *
 * 大部分 AIGC 平台分享的是「网页」而不是媒体文件本身，直接当链接存下来既不能预览也不能播放。
 * 这里按优先级处理：
 * 1. 已知分享页（当前支持豆包视频）→ 调用其分享信息接口换取可播放直链；
 * 2. 本身就是图片/视频文件地址 → 直接使用；
 * 3. 普通网页 → 抓取 OpenGraph 元数据，尽量给出封面与视频地址。
 *
 * 仅在用户主动点开预览时调用，不做后台抓取。
 */
class LinkPreviewRepository(
    private val client: OkHttpClient,
) {

    suspend fun preview(rawUrl: String): Result<MediaPreview> = withContext(Dispatchers.IO) {
        runCatching { resolve(rawUrl.trim()) }
    }

    private fun resolve(url: String): MediaPreview {
        if (!LinkUrl.isHttp(url)) {
            throw LinkPreviewException("链接必须以 http:// 或 https:// 开头")
        }

        val host = LinkUrl.host(url) ?: throw LinkPreviewException("无法识别链接的站点")
        val extension = LinkUrl.extension(url)

        return when {
            isDoubaoVideoShare(host, url) -> resolveDoubao(url)

            // 抖音的页面与接口都由 JS + 签名驱动，抓 HTML 拿不到媒体，也可能被风控拦下；
            // 直接交给内嵌网页预览，由页面自己播放，避免误报「无法访问」。
            isDouyinHost(host) -> MediaPreview(
                kind = PreviewKind.PAGE,
                pageUrl = url,
                title = "抖音作品页",
                platform = "抖音",
                note = "抖音不提供站外直链，已在内嵌预览中打开原页面；视频请在页面里点播放",
            )

            extension in IMAGE_EXTENSIONS -> MediaPreview(
                kind = PreviewKind.IMAGE,
                playUrl = url,
                platform = host,
            )

            extension in VIDEO_EXTENSIONS -> MediaPreview(
                kind = PreviewKind.VIDEO,
                playUrl = url,
                platform = host,
                note = if (extension == "m3u8") "HLS 流地址，部分设备可能无法直接播放" else null,
            )

            else -> resolveHtmlPreview(url, host)
        }
    }

    private fun isDouyinHost(host: String): Boolean =
        host == "douyin.com" || host.endsWith(".douyin.com")

    private fun isDoubaoVideoShare(host: String, url: String): Boolean {
        if (!host.endsWith("doubao.com")) return false
        if (LinkUrl.path(url).contains("video-sharing")) return true
        return LinkUrl.queryParam(url, "video_id") != null && LinkUrl.queryParam(url, "share_id") != null
    }

    /**
     * 豆包视频分享页。未登录时调用公开分享接口，返回带水印的预览版本；
     * 无水印原片需要登录态与专有加密流，不在客户端处理范围内。
     */
    private fun resolveDoubao(url: String): MediaPreview {
        val shareId = LinkUrl.queryParam(url, "share_id")
        val videoId = LinkUrl.queryParam(url, "video_id")
        if (shareId.isNullOrBlank() || videoId.isNullOrBlank()) {
            throw LinkPreviewException("链接缺少 share_id 或 video_id，请使用 App 内的分享功能重新复制")
        }

        val payload = """{"vid":"${videoId.escapeJson()}","share_id":"${shareId.escapeJson()}"}"""
        val request = Request.Builder()
            .url(DOUBAO_SHARE_INFO_API)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", BROWSER_UA)
            .header("Referer", "https://www.doubao.com/")
            .build()

        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw LinkPreviewException("解析服务返回 HTTP ${response.code}")
            }
            response.body?.string() ?: throw LinkPreviewException("解析服务返回空内容")
        }

        return DoubaoShareParser.parse(body)
    }

    private fun resolveHtmlPreview(url: String, host: String): MediaPreview {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .build()

        val html = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw LinkPreviewException("无法访问该链接（HTTP ${response.code}）")
            }
            response.peekBody(MAX_HTML_BYTES).string()
        }

        val title = ogValue(html, "og:title")
        val image = ogValue(html, "og:image")
        val video = ogValue(html, "og:video")
            ?: ogValue(html, "og:video:url")
            ?: ogValue(html, "og:video:secure_url")
            ?: VIDEO_TAG_REGEX.find(html)?.groupValues?.getOrNull(1)

        return when {
            video != null -> MediaPreview(
                kind = PreviewKind.VIDEO,
                playUrl = video.unescapeHtml(),
                coverUrl = image?.unescapeHtml(),
                title = title?.unescapeHtml(),
                platform = host,
            )

            image != null -> MediaPreview(
                kind = PreviewKind.IMAGE,
                playUrl = image.unescapeHtml(),
                coverUrl = image.unescapeHtml(),
                title = title?.unescapeHtml(),
                platform = host,
            )

            else -> MediaPreview(
                kind = PreviewKind.PAGE,
                pageUrl = url,
                title = title?.unescapeHtml() ?: pageTitle(host),
                platform = host,
                note = "页面已在内嵌预览中加载；部分站点（如抖音）不提供站外直链，视频需在页面里点播放",
            )
        }
    }

    /** 没有 og:title 时给一个能读的标题，不要把 `/xxxx/` 这种路径当标题。 */
    private fun pageTitle(host: String): String = when {
        host.endsWith("douyin.com") -> "抖音作品页"
        host.endsWith("xiaohongshu.com") -> "小红书笔记"
        host.endsWith("bilibili.com") || host.endsWith("b23.tv") -> "哔哩哔哩页面"
        else -> host
    }

    private fun ogValue(html: String, property: String): String? {
        val pattern = Regex(
            """<meta[^>]+(?:property|name)\s*=\s*["']${Regex.escape(property)}["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        val tag = pattern.find(html)?.value ?: return null
        return Regex("""content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(tag)?.groupValues?.getOrNull(1)
    }

    private fun String.escapeJson(): String =
        replace("\\", "\\\\").replace("\"", "\\\"")

    private fun String.unescapeHtml(): String = this
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private companion object {
        const val DOUBAO_SHARE_INFO_API = "https://www.doubao.com/creativity/share/get_video_share_info"
        const val BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
        const val MAX_HTML_BYTES = 512L * 1024
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")
        val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mov", "m4v", "mkv", "m3u8")
        val VIDEO_TAG_REGEX = Regex(
            """<video[^>]+src\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        )
    }
}
