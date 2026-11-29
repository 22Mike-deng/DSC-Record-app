package com.lirecord.note.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LikeEscapeTest {

    @Test
    fun `空白关键词返回 null`() {
        assertNull(OfflineRecordRepository.escapeLike("   "))
        assertNull(OfflineRecordRepository.escapeLike(""))
    }

    @Test
    fun `百分号与下划线被转义`() {
        assertEquals("100\\%", OfflineRecordRepository.escapeLike("100%"))
        assertEquals("a\\_b", OfflineRecordRepository.escapeLike("a_b"))
    }

    @Test
    fun `反斜杠先被转义`() {
        assertEquals("a\\\\b", OfflineRecordRepository.escapeLike("a\\b"))
        assertEquals("\\\\\\%", OfflineRecordRepository.escapeLike("\\%"))
    }

    @Test
    fun `普通关键词保留并去除首尾空白`() {
        assertEquals("霓虹", OfflineRecordRepository.escapeLike("  霓虹 "))
        assertEquals("cinematic", OfflineRecordRepository.escapeLike("cinematic"))
    }
}
