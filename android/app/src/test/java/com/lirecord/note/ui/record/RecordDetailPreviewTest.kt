package com.lirecord.note.ui.record

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.lirecord.note.data.backup.BackupScope
import com.lirecord.note.data.link.LinkPreviewRepository
import com.lirecord.note.domain.repository.BackupExporter
import com.lirecord.note.domain.model.RecordCounts
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordInput
import com.lirecord.note.domain.model.RecordQuery
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.domain.repository.PinResult
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.domain.repository.SaveResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 详情页「点封面预览」的状态机测试。
 *
 * 只覆盖不依赖网络与 UI 的分支：空链接拦截、非法协议的失败兜底、关闭与页面销毁后的收起。
 * 解析成功（[PreviewState.Ready]）依赖真实网络，留给端到端验证。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RecordDetailPreviewTest {

    private lateinit var viewModel: RecordDetailViewModel

    @Before
    fun setUp() {
        // viewModelScope 依赖 Dispatchers.Main.immediate，JVM 单测里必须替换。
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = RecordDetailViewModel(
            recordId = 1L,
            recordRepository = StubRecordRepository,
            linkPreviewRepository = LinkPreviewRepository(OkHttpClient()),
            backupRepository = object : BackupExporter {
                override suspend fun exportTo(uri: Uri, scope: BackupScope): Result<Unit> =
                    Result.success(Unit)
            },
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `链接为空时点封面只提示不打开弹窗`() = runBlocking {
        viewModel.requestPreview("")

        assertEquals(PreviewState.Hidden, viewModel.preview.value)
        val event = withTimeout(TIMEOUT_MS) { viewModel.events.first() }
        assertEquals(DetailEvent.Message("这条记录没有可预览的链接"), event)
    }

    @Test
    fun `纯空格链接同样被拦截`() = runBlocking {
        viewModel.requestPreview("  \n\t ")

        assertEquals(PreviewState.Hidden, viewModel.preview.value)
        val event = withTimeout(TIMEOUT_MS) { viewModel.events.first() }
        assertTrue("期望提示消息，实际 $event", event is DetailEvent.Message)
    }

    @Test
    fun `非 HTTP 链接进入失败态而不是崩溃`() = runBlocking {
        viewModel.requestPreview("ftp://example.com/clip.mp4")

        val state = awaitSettled()
        assertTrue("期望 Failed，实际 $state", state is PreviewState.Failed)
        assertTrue((state as PreviewState.Failed).message.isNotBlank())
    }

    @Test
    fun `关闭弹窗后状态回到收起`() = runBlocking {
        viewModel.requestPreview("ftp://example.com/clip.mp4")
        awaitSettled()

        viewModel.dismissPreview()

        assertEquals(PreviewState.Hidden, viewModel.preview.value)
    }

    @Test
    fun `页面销毁后预览收起不再占用解析`() = runBlocking {
        val store = ViewModelStore()
        val provider = ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    viewModel as T
            },
        )
        provider[RecordDetailViewModel::class.java]
        viewModel.requestPreview("ftp://example.com/clip.mp4")
        awaitSettled()

        store.clear()

        assertEquals(PreviewState.Hidden, viewModel.preview.value)
    }

    /** 等待解析协程从 Loading 落到终态（成功或失败）。 */
    private suspend fun awaitSettled(): PreviewState =
        withTimeout(TIMEOUT_MS) { viewModel.preview.first { it !is PreviewState.Loading } }

    private object StubRecordRepository : RecordRepository {
        override fun observeRecords(query: RecordQuery): Flow<List<RecordDetails>> = emptyFlow()

        override fun observeRecent(type: RecordType?, limit: Int): Flow<List<RecordDetails>> =
            emptyFlow()

        override fun observeCounts(): Flow<RecordCounts> = emptyFlow()

        override fun observeRecord(id: Long): Flow<RecordDetails?> = emptyFlow()

        override suspend fun getRecord(id: Long): RecordDetails? = null

        override suspend fun createRecord(input: RecordInput): SaveResult =
            SaveResult.Failure("单测桩，不应被调用")

        override suspend fun updateRecord(id: Long, input: RecordInput): SaveResult =
            SaveResult.Failure("单测桩，不应被调用")

        override suspend fun deleteRecord(id: Long): Boolean = false

        override suspend fun countByCategory(categoryId: Long): Int = 0

        override suspend fun setPinned(id: Long, pinned: Boolean): PinResult =
            PinResult.Failure("单测桩，不应被调用")
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
