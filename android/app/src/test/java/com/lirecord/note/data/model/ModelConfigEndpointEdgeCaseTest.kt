package com.lirecord.note.data.model

import com.lirecord.note.domain.model.ModelConfig
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 端点拼接的边界回归用例（独立于实现者自测，覆盖其未涉及的情形）。
 *
 * 每个用例都标注了「结论」：无问题 / 已知限制。已知限制的用例断言的是当前真实行为，
 * 目的是把现象钉住，等将来真正修复时这些用例会同时失败，提醒一并更新。
 */
class ModelConfigEndpointEdgeCaseTest {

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

    private fun completionsUrl(baseUrl: String) =
        ModelConfig(baseUrl = baseUrl, modelName = "m", apiKey = "k").completionsUrl()

    // ---------- a. Base URL 带查询串 ----------

    /**
     * 结论：有问题（已知限制，非本次改动引入）。
     *
     * `/chat/completions` 被拼到了查询串里面，路径仍是 /v1，参数被改写为 key=1/chat/completions。
     * 用户看到的是 404 / 鉴权失败，而 helper 文案没提示「不要带查询串」。
     * 现实影响：Azure OpenAI、部分网关与 Gemini 风格接口都用 `?api-version=` / `?key=` 传参，
     * 属于真实会遇到、但本 App 主要面向 DeepSeek / 智谱的边角场景。
     */
    @Test
    fun `带查询串时补全路径会被拼进查询参数`() {
        val actual = completionsUrl("https://h.example/v1?key=1")

        assertEquals("https://h.example/v1?key=1/chat/completions", actual)

        val parsed = actual.toHttpUrlOrNull()!!
        assertEquals("路径没有被补全，仍是 /v1", "/v1", parsed.encodedPath)
        assertEquals("查询参数被污染", "1/chat/completions", parsed.queryParameter("key"))
    }

    /** 结论：有问题（同上，已知限制）——完整端点后面带查询串时同样被污染。 */
    @Test
    fun `完整端点带查询串时参数被污染`() {
        val actual = completionsUrl(
            "https://h.example/api/paas/v4/chat/completions?api-version=2024-02-01",
        )

        assertEquals(
            "https://h.example/api/paas/v4/chat/completions?api-version=2024-02-01/chat/completions",
            actual,
        )
        assertEquals(
            "2024-02-01/chat/completions",
            actual.toHttpUrlOrNull()!!.queryParameter("api-version"),
        )
    }

    // ---------- b. 大小写 ----------

    /**
     * 结论：无实质问题。
     *
     * 判定是大小写敏感的，`/CHAT/COMPLETIONS` 会被当成不完整而继续追加。但 HTTP 路径本身
     * 区分大小写，DeepSeek / 智谱的真实路径就是小写，用户写大写时无论是否追加都会 404，
     * 最终都是同一句可读提示（接口地址不对，请检查 Base URL）。不会造成「本该成功却失败」。
     */
    @Test
    fun `大写的完整端点不被识别为完整端点`() {
        assertEquals(
            "https://api.example.com/v1/CHAT/COMPLETIONS/chat/completions",
            completionsUrl("https://api.example.com/v1/CHAT/COMPLETIONS"),
        )
        assertEquals(
            "https://api.example.com/v1/Chat/Completions/chat/completions",
            completionsUrl("https://api.example.com/v1/Chat/Completions"),
        )
    }

    /** 结论：无问题——scheme 与主机名的大小写不影响判定，OkHttp 会自行归一化。 */
    @Test
    fun `大写协议头不影响判定`() {
        assertEquals(
            "HTTPS://API.DEEPSEEK.COM/v1/chat/completions",
            completionsUrl("HTTPS://API.DEEPSEEK.COM/v1/"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            "HTTPS://API.DEEPSEEK.COM/v1/chat/completions".toHttpUrlOrNull()!!.toString(),
        )
    }

    // ---------- c. 只有域名 ----------

    /**
     * 结论：无问题。
     *
     * 只有域名时补出 `https://host/chat/completions`，是语法合法且符合直觉的结果。
     * DeepSeek 真实路径还需要 /v1，用户会收到 404 与可读提示，属于「填得不够完整」而非拼接错误。
     */
    @Test
    fun `只有域名时补出根路径的补全地址`() {
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            completionsUrl("https://api.deepseek.com"),
        )
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            completionsUrl("https://api.deepseek.com/"),
        )
    }

    // ---------- d. 非 HTTP 协议 ----------

    /**
     * 结论：有问题（已知限制，非本次改动引入，且不会崩溃）。
     *
     * `LinkUrl.isHttp` 只被 LinkPreviewRepository（链接预览）使用，模型设置页完全没做协议校验，
     * `isReady` 只判断非空白，所以 `ftp://` / `api.deepseek.com/v1` 都能通过「可保存」检查。
     * 最终 OkHttp 在构造请求时抛 IllegalArgumentException，被 suggest 的 runCatching 兜住，
     * 表现为失败结果而非崩溃；但错误文案是英文原文，与 App 其它全中文提示不一致。
     */
    @Test
    fun `非 HTTP 协议不会被提前拦截`() {
        val ftp = ModelConfig(baseUrl = "ftp://a.com/v1", modelName = "m", apiKey = "k")
        assertTrue("协议不合法但 isReady 仍为 true，保存/测试连接都会放行", ftp.isReady)
        assertEquals("ftp://a.com/v1/chat/completions", ftp.completionsUrl())

        val noScheme = ModelConfig(baseUrl = "api.deepseek.com/v1", modelName = "m", apiKey = "k")
        assertTrue(noScheme.isReady)
        assertEquals("api.deepseek.com/v1/chat/completions", noScheme.completionsUrl())
    }

    @Test
    fun `非 HTTP 协议的实际请求降级为失败结果而不是崩溃`() = runBlocking {
        val ftp = TitleGenerator(OkHttpClient()).suggest(
            ModelConfig(baseUrl = "ftp://a.com/v1", modelName = "m", apiKey = "k"),
            "雨天街景",
            null,
        )
        assertTrue("不应抛出到调用方", ftp.isFailure)
        assertTrue(ftp.exceptionOrNull() is IllegalArgumentException)
        assertTrue(
            "错误文案是 OkHttp 的英文原文，可读性差（已知限制）",
            ftp.exceptionOrNull()!!.message.orEmpty().contains("Expected URL scheme"),
        )
        assertEquals("没有发出任何请求", 0, server.requestCount)
    }

    // ---------- e. 斜杠 ----------

    /** 结论：无问题——结尾任意多个斜杠都会被 trimEnd 规整掉。 */
    @Test
    fun `结尾多个斜杠被全部规整`() {
        assertEquals(
            "https://h.example/v1/chat/completions",
            completionsUrl("https://h.example/v1///"),
        )
        assertEquals(
            "https://h.example/v1/chat/completions",
            completionsUrl("https://h.example/v1/chat/completions///"),
        )
    }

    /** 结论：无问题（可接受）——路径中间的双斜杠原样保留，多数服务端能正常路由。 */
    @Test
    fun `路径中间的双斜杠原样保留`() {
        assertEquals(
            "https://h.example//v1/chat/completions",
            completionsUrl("https://h.example//v1"),
        )
    }

    // ---------- 主场景：端到端只请求一次原始路径 ----------

    /** 完整端点（带结尾斜杠）应只发一次请求、打到原始路径，不出现重复拼接。 */
    @Test
    fun `完整端点带结尾斜杠时端到端只打原始路径`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"青灰雨天"}}]}"""))

        val config = ModelConfig(
            baseUrl = server.url("/api/paas/v4/chat/completions/").toString(),
            modelName = "glm-4-flash",
            apiKey = "sk-test",
        )

        val result = TitleGenerator(OkHttpClient()).suggest(config, "雨天街景", null)

        assertTrue(result.isSuccess)
        assertEquals(1, server.requestCount)
        assertEquals("/api/paas/v4/chat/completions", server.takeRequest().path)
    }

    /** 带查询串时端到端把污染后的请求行钉住，便于判断影响范围（已知限制）。 */
    @Test
    fun `带查询串时请求行被污染`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"青灰雨天"}}]}"""))

        val config = ModelConfig(
            baseUrl = server.url("/v1?key=1").toString(),
            modelName = "m",
            apiKey = "k",
        )

        TitleGenerator(OkHttpClient()).suggest(config, "雨天街景", null)

        assertEquals("/v1?key=1/chat/completions", server.takeRequest().path)
    }

    /** 未填 Base URL 时不会发出畸形请求：isReady 兜住了相对路径。 */
    @Test
    fun `Base URL 为空白时不发起请求`() = runBlocking {
        val blank = ModelConfig(baseUrl = "   ", modelName = "m", apiKey = "k")
        assertFalse(blank.isReady)

        val result = TitleGenerator(OkHttpClient()).suggest(blank, "雨天街景", null)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message.orEmpty().contains("尚未配置模型"))
        assertEquals(0, server.requestCount)
    }
}
