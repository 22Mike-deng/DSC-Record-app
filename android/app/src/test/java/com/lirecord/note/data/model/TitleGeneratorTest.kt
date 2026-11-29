package com.lirecord.note.data.model

import com.lirecord.note.domain.model.ModelConfig
import com.lirecord.note.domain.model.ModelException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleResponseParserTest {

    @Test
    fun `解析正常的补全响应`() {
        val body = """
            {"choices":[{"message":{"role":"assistant","content":"雪夜霓虹下的独行者"}}]}
        """.trimIndent()

        assertEquals("雪夜霓虹下的独行者", TitleResponseParser.parse(body))
    }

    @Test
    fun `去掉模型自带的引号与序号`() {
        assertEquals("雨夜街角", TitleResponseParser.sanitize("「雨夜街角」"))
        assertEquals("黄昏列车", TitleResponseParser.sanitize("1. 黄昏列车。"))
        assertEquals("冷色调人像", TitleResponseParser.sanitize("“冷色调人像”"))
    }

    @Test
    fun `多行结果只取第一行有效内容`() {
        val raw = "\n\n  纸上山水  \n这是解释，不应该被采用"
        assertEquals("纸上山水", TitleResponseParser.sanitize(raw))
    }

    @Test
    fun `服务端错误对象转成可读消息`() {
        val body = """{"error":{"message":"Invalid API key","type":"auth_error"}}"""
        val error = assertThrows(ModelException::class.java) {
            TitleResponseParser.parse(body)
        }
        assertTrue(error.message.orEmpty().contains("Invalid API key"))
    }

    @Test
    fun `缺少 content 时报错`() {
        assertThrows(ModelException::class.java) {
            TitleResponseParser.parse("""{"choices":[]}""")
        }
        assertThrows(ModelException::class.java) {
            TitleResponseParser.parse("<html>502</html>")
        }
    }

    @Test
    fun `空白标题视为失败`() {
        assertThrows(ModelException::class.java) {
            TitleResponseParser.sanitize("   \n  ")
        }
    }
}

class TitlePromptTest {

    @Test
    fun `用户消息包含提示词原文`() {
        val message = TitlePrompt.user("一只猫坐在窗台上，暖色调，胶片质感", null)
        assertTrue(message.contains("一只猫坐在窗台上"))
        assertTrue(message.contains("提示词："))
        assertFalse(message.contains("额外要求"))
    }

    @Test
    fun `有额外要求时追加在提示词之后`() {
        val message = TitlePrompt.user("赛博朋克街景", "四个字以内")
        assertTrue(message.contains("额外要求：四个字以内"))
        assertTrue(message.indexOf("提示词：") < message.indexOf("额外要求："))
    }

    @Test
    fun `系统提示词限定了只输出标题`() {
        assertTrue(TitlePrompt.SYSTEM.contains("直接输出标题"))
        assertTrue(TitlePrompt.SYSTEM.contains("不要写引号"))
    }
}

class ModelConfigTest {

    @Test
    fun `补全地址会去掉多余的斜杠`() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            ModelConfig(baseUrl = "https://api.deepseek.com/v1/").completionsUrl(),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            ModelConfig(baseUrl = " https://api.deepseek.com/v1 ").completionsUrl(),
        )
    }

    @Test
    fun `根路径会自动补上补全路径`() {
        // DeepSeek 与智谱的根路径写法，都应补出 /chat/completions
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            ModelConfig(baseUrl = "https://api.deepseek.com/v1").completionsUrl(),
        )
        assertEquals(
            "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            ModelConfig(baseUrl = "https://open.bigmodel.cn/api/paas/v4").completionsUrl(),
        )
    }

    @Test
    fun `完整端点原样使用不再重复拼接`() {
        // 按智谱官方文档填完整端点时，不能拼成 .../chat/completions/chat/completions
        assertEquals(
            "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            ModelConfig(baseUrl = "https://open.bigmodel.cn/api/paas/v4/chat/completions")
                .completionsUrl(),
        )
    }

    @Test
    fun `完整端点带结尾斜杠与空格也能识别`() {
        assertEquals(
            "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            ModelConfig(baseUrl = "https://open.bigmodel.cn/api/paas/v4/chat/completions/")
                .completionsUrl(),
        )
        assertEquals(
            "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            ModelConfig(baseUrl = "  https://open.bigmodel.cn/api/paas/v4/chat/completions  ")
                .completionsUrl(),
        )
    }

    @Test
    fun `根路径带结尾斜杠不会产生双斜杠`() {
        assertEquals(
            "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            ModelConfig(baseUrl = "https://open.bigmodel.cn/api/paas/v4/").completionsUrl(),
        )
    }

    @Test
    fun `形似的路径不被当成完整端点`() {
        // 只是结尾像 /chat/completions，实际是另一个接口，必须继续追加
        assertEquals(
            "https://api.example.com/v2/chat/completions-v2/chat/completions",
            ModelConfig(baseUrl = "https://api.example.com/v2/chat/completions-v2").completionsUrl(),
        )
        assertEquals(
            "https://api.example.com/chat/completions2/chat/completions",
            ModelConfig(baseUrl = "https://api.example.com/chat/completions2").completionsUrl(),
        )
    }

    @Test
    fun `默认配置指向 DeepSeek 的补全接口`() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            ModelConfig().completionsUrl(),
        )
        assertEquals("/chat/completions", ModelConfig.COMPLETIONS_PATH)
    }

    @Test
    fun `缺少 API Key 时不算配置完成`() {
        assertFalse(ModelConfig(apiKey = "").isReady)
        assertFalse(ModelConfig(apiKey = "   ").isReady)
        assertTrue(ModelConfig(apiKey = "sk-test").isReady)
    }
}
