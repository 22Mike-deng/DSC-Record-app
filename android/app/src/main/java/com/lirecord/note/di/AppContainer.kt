package com.lirecord.note.di

import android.content.Context
import com.lirecord.note.data.backup.JsonBackupRepository
import com.lirecord.note.data.link.LinkPreviewRepository
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.datastore.AppearanceStore
import com.lirecord.note.data.local.datastore.DraftStore
import com.lirecord.note.data.local.datastore.KeywordCategoryStore
import com.lirecord.note.data.local.datastore.ModelConfigStore
import com.lirecord.note.data.local.datastore.PromptCategoryStore
import com.lirecord.note.data.local.datastore.SkillsSeedStore
import com.lirecord.note.data.local.datastore.ToolIconStore
import com.lirecord.note.data.local.datastore.SearchHistoryStore
import com.lirecord.note.data.keyword.AnalysisJobManager
import com.lirecord.note.data.keyword.AnalysisJobRepository
import com.lirecord.note.data.keyword.KeywordAnalyzer
import com.lirecord.note.data.keyword.ServiceAnalysisForeground
import com.lirecord.note.data.model.TitleGenerator
import com.lirecord.note.data.repository.OfflineKeywordRepository
import com.lirecord.note.domain.repository.KeywordRepository
import com.lirecord.note.data.repository.OfflineAlbumRepository
import com.lirecord.note.data.repository.OfflineCategoryRepository
import com.lirecord.note.data.repository.OfflinePromptRepository
import com.lirecord.note.data.repository.OfflineRecordRepository
import com.lirecord.note.data.repository.OfflineSkillRepository
import com.lirecord.note.domain.repository.AlbumRepository
import com.lirecord.note.domain.repository.CategoryRepository
import com.lirecord.note.domain.repository.PromptRepository
import com.lirecord.note.domain.repository.RecordRepository
import com.lirecord.note.domain.repository.SkillRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * 应用级手动依赖容器，不引入反射型 DI（《02-技术方案》3.4）。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: LiRecordDatabase = LiRecordDatabase.build(appContext)

    val recordRepository: RecordRepository = OfflineRecordRepository(database, appContext)
    val categoryRepository: CategoryRepository = OfflineCategoryRepository(database)
    val albumRepository: AlbumRepository = OfflineAlbumRepository(database)
    val backupRepository = JsonBackupRepository(appContext, database)
    val draftStore = DraftStore(appContext)

    /** 最近搜索词，独立 DataStore 文件（lirecord_search_history）。 */
    val searchHistoryStore = SearchHistoryStore(appContext)

    /** 预览解析用的 HTTP 客户端，超时收紧，避免用户等太久。 */
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * 模型专用客户端：长提示词分析往往要几十秒，
     * 默认的 20 秒读超时会把还在生成的请求判死，这里单独放宽。
     */
    private val aiClient = httpClient.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .build()

    val linkPreviewRepository = LinkPreviewRepository(httpClient)

    /** 标题优化模型的配置与调用。 */
    val modelConfigStore = ModelConfigStore(appContext)
    val titleGenerator = TitleGenerator(aiClient)

    /** 工具卡片的自定义图标。 */
    val toolIconStore = ToolIconStore(appContext)

    /** 外观设置：主题模式、RGB 主题色、自定义图片/视频背景。 */
    val appearanceStore = AppearanceStore(appContext)

    /** 词云库：关键词存取、备份与 AI 分析。 */
    val keywordRepository: KeywordRepository = OfflineKeywordRepository(appContext, database)
    val keywordCategoryStore = KeywordCategoryStore(appContext)
    val keywordAnalyzer = KeywordAnalyzer(aiClient)

    /** 提示词库：整段提示词存取、独立子类目录与专属备份（与关键词库互不共用）。 */
    val promptRepository: PromptRepository = OfflinePromptRepository(appContext, database)
    val promptCategoryStore = PromptCategoryStore(appContext)

    /** Skills：提示词收录、来源地址、专属备份与示例补种标记。 */
    private val skillsSeedStore = SkillsSeedStore(appContext)
    val skillRepository: SkillRepository =
        OfflineSkillRepository(appContext, database, skillsSeedStore)

    /** 后台分析任务队列：投递后即脱离页面运行，结果落库。 */
    private val analysisJobRepository = AnalysisJobRepository(database.analysisJobDao())
    val analysisJobManager = AnalysisJobManager(
        analyzer = keywordAnalyzer,
        modelConfigStore = modelConfigStore,
        repository = analysisJobRepository,
        // 任务期间挂前台服务，切到别的应用也不会被掐断
        foreground = ServiceAnalysisForeground(appContext),
    )

    /** 图片/视频共用作品页，选中类型在应用级共享。 */
    val recordsSelection = RecordsSelection()
}
