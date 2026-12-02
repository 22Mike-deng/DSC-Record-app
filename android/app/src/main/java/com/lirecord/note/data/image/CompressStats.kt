package com.lirecord.note.data.image

import java.util.Locale

/**
 * 压缩体积的展示与统计。
 *
 * 这里只做纯 Kotlin 计算（不 import 任何 android.* 类型），便于在 JVM 单元测试里直接覆盖：
 * 体积文案、预估前缀、相对原图的节省百分比都由这里统一产出，
 * 避免 UI 层各处各写一套格式化逻辑。
 */
object CompressStats {

    /** 体积未知（预估未完成 / 无法读取）时的占位文案。 */
    const val UNKNOWN = "—"

    private const val KB = 1024.0
    private const val MB = 1024.0 * 1024.0

    /**
     * 供大小展示：`1.2 MB` / `340 KB` / `512 B`。
     *
     * 固定 [Locale.US]：默认 Locale 在 de/fr 等区域会输出 `1,50 MB`，与中文界面里
     * 其他数字的写法不一致。
     *
     * @param bytes 字节数，负数按 0 处理，避免出现 `-1 B` 这种奇怪文案。
     */
    fun formatSize(bytes: Long): String {
        val safe = if (bytes < 0L) 0L else bytes
        return when {
            safe >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / MB)
            safe >= 1024L -> String.format(Locale.US, "%.0f KB", safe / KB)
            else -> "$safe B"
        }
    }

    /**
     * 预估体积文案：有效值前面加 `~`，示意「会有出入」。
     *
     * @param bytes 预估字节数；小于等于 0 视为尚未算出，返回 [UNKNOWN]。
     */
    fun formatEstimate(bytes: Long): String =
        if (bytes <= 0L) UNKNOWN else "~" + formatSize(bytes)

    /**
     * 相对原图省下的百分比（四舍五入到整数）。
     *
     * 返回负数表示压缩后反而变大；原图体积无效时返回 0。
     */
    fun savedPercent(originalBytes: Long, compressedBytes: Long): Int {
        if (originalBytes <= 0L) return 0
        val delta = originalBytes - compressedBytes
        // 四舍五入而不是截断：0.996 → 100%，避免「省 99%」看起来像算错
        return kotlin.math.round(delta * 100.0 / originalBytes).toInt()
    }

    /** 压缩效果文案：`省 78%` / `增大 12%`。 */
    fun savedLabel(originalBytes: Long, compressedBytes: Long): String {
        val percent = savedPercent(originalBytes, compressedBytes)
        return if (percent >= 0) "省 $percent%" else "增大 ${-percent}%"
    }
}
