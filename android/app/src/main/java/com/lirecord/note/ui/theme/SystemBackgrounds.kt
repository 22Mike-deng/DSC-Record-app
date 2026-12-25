package com.lirecord.note.ui.theme

import com.lirecord.note.R
import com.lirecord.note.domain.model.SystemBackgrounds

/**
 * 系统内置背景：编码 → 包内 drawable 资源映射。
 *
 * 顺序与 [SystemBackgrounds.codes] 严格一致（001 → 005），UI 直接按 codes 遍历取值，
 * 避免两处各自维护一份顺序；资源放在 drawable-nodpi，按原比例缩放到最长边 1920 后以 JPEG 打包。
 */
val systemBackgroundDrawables: Map<String, Int> = mapOf(
    "001" to R.drawable.sys_bg_001,
    "002" to R.drawable.sys_bg_002,
    "003" to R.drawable.sys_bg_003,
    "004" to R.drawable.sys_bg_004,
    "005" to R.drawable.sys_bg_005,
)

/** 取不到（null 或未知编码）时返回 null，调用方回落到普通图片路径，不崩溃。 */
fun systemBackgroundDrawable(code: String?): Int? = code?.let(systemBackgroundDrawables::get)
