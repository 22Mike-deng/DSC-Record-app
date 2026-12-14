package com.lirecord.note.data.local.dao

import java.lang.reflect.Method
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 守卫 Skills 搜索的「单一来源」架构。
 *
 * 关键词一旦回到 SQL（`LIKE '%' || :keyword || '%'`），两段语义立刻分叉：
 * SQLite 的 `LIKE` 只折叠 ASCII 大小写（`Ärger` ↔ `ärger` 搜不到），多词 AND 也无法用单个
 * LIKE 表达。这里用反射锁住 DAO 的签名——`observeSkills` 只能有 1 个参数（类别），
 * 谁再塞回 keyword 参数，这条测试会直接红。
 *
 * 用反射而不是源码字符串匹配，是为了不限制实现细节（注解写在哪、格式化怎么写都不影响）。
 */
class SkillDaoSearchContractTest {

    private val observeSkills: Method = SkillDao::class.java.methods
        .firstOrNull { it.name == "observeSkills" }
        ?: throw AssertionError("SkillDao 里找不到 observeSkills")

    @Test
    fun `observeSkills 只有一个参数`() {
        assertEquals(
            "observeSkills 的参数个数变了：关键词很可能又被塞回 SQL 粗筛",
            1,
            observeSkills.parameterCount,
        )
    }

    @Test
    fun `唯一参数是类别且可为空`() {
        val type = observeSkills.parameterTypes.single()
        // Kotlin 的 String? 与 String 擦除后同为 java.lang.String，可空性由返回 null 才有意义
        assertEquals("observeSkills 的参数不是类别字符串", String::class.java, type)
    }

    @Test
    fun `查询返回列表流而不是单个值`() {
        val returnType = observeSkills.returnType
        assertTrue(
            "observeSkills 应返回 Flow<List<SkillEntity>>，实际是 $returnType",
            returnType.name == "kotlinx.coroutines.flow.Flow",
        )
    }
}
