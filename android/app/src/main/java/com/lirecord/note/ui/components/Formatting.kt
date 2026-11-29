package com.lirecord.note.ui.components

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val fullFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

fun Instant.relativeTimeLabel(zone: ZoneId = ZoneId.systemDefault()): String {
    val moment = atZone(zone)
    val today = Instant.now().atZone(zone).toLocalDate()
    val date = moment.toLocalDate()
    return when {
        date == today -> "今天 ${moment.format(timeFormatter)}"
        date == today.minusDays(1) -> "昨天 ${moment.format(timeFormatter)}"
        date.year == today.year -> "${date.monthValue} 月 ${date.dayOfMonth} 日"
        else -> "${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日"
    }
}

fun Instant.fullTimeLabel(zone: ZoneId = ZoneId.systemDefault()): String =
    atZone(zone).format(fullFormatter)
