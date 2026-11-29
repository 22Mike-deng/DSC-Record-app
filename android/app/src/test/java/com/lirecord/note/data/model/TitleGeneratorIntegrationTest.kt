package com.lirecord.note.data.model

import com.lirecord.note.domain.model.ModelConfig
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 用 MockWebServer 验证真实的 HTTP 往返：请求头、请求体、响应解析与错误映射。
 */
class TitleGeneratorIntegrationTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `发起补全请求并解析出标题`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"choices":[{"message":{"role":"assistant","content":"「雪夜霓虹」"}}]}"""),
        )

        val result = TitleGenerator(OkHttpClient()).suggest(config(), "雪夜霓虹街景，赛博朋克", null)

        assertTrue("请求应当成功: ${result.exceptionOrNull()}", result.isSuccess)
        assertEquals("雪夜霓虹", result.getOrThrow())

        val recorded = server.takeRequest()
        assertEquals("/v1/chat/completions", recorded.path)
        assertEquals("Bearer sk-test", recorded.getHeader("Authorization"))

        val body = recorded.body.readUtf8()
        assertTrue("请求体应包含系统提示", body.contains("标题编辑"))
        assertTrue("请求体应包含用户提示词", body.contains("雪夜霓虹街景"))
        assertTrue("请求体应带上模型名", body.contains("\"mock-model\""))
        assertTrue("不应要求流式返回", body.contains("\"stream\":false"))
    }

    @Test
    fun `额外要求会一并发送`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"孤灯"}}]}"""))

        TitleGenerator(OkHttpClient()).suggest(config(), "深夜便利店", "两个字以内").getOrThrow()

        assertTrue(server.takeRequest().body.readUtf8().contains("额外要求：两个字以内"))
    }

    @Test
    fun `鉴权失败给出可读提示`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"message":"invalid api key"}}"""),
        )

        val result = TitleGenerator(OkHttpClient()).suggest(config(), "任意提示词", null)

        assertTrue(result.isFailure)
        assertTrue(
            "错误信息应提示 Key 无效，实际是 ${result.exceptionOrNull()?.message}",
            result.exceptionOrNull()?.message.orEmpty().contains("API Key 无效"),
        )
    }

    @Test
    fun `接口地址错误时提示检查 Base URL`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":"not found"}"""))

        val result = TitleGenerator(OkHttpClient()).suggest(config(), "任意提示词", null)

        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("Base URL"))
    }

    @Test
    fun `未配置 API Key 时不发请求`() = runBlocking {
        val result = TitleGenerator(OkHttpClient()).suggest(config(apiKey = ""), "提示词", null)

        assertTrue(result.isFailure)
        assertEquals("未配置时不应发起网络请求", 0, server.requestCount)
    }

    @Test
    fun `填完整端点时请求打到原始路径`() = runBlocking {
        server.enqueue(
            MockResponse().setBody("""{"choices":[{"message":{"content":"青灰雨天"}}]}"""),
        )

        val config = ModelConfig(
            baseUrl = server.url("/api/paas/v4/chat/completions").toString(),
            modelName = "glm-4-flash",
            apiKey = "sk-test",
        )

        assertTrue(TitleGenerator(OkHttpClient()).suggest(config, "雨天街景", null).isSuccess)
        assertEquals("/api/paas/v4/chat/completions", server.takeRequest().path)
    }

    private fun config(apiKey: String = "sk-test") = ModelConfig(
        baseUrl = server.url("/v1").toString(),
        modelName = "mock-model",
        apiKey = apiKey,
    )
}
