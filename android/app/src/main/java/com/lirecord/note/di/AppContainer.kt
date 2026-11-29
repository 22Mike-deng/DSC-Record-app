package com.lirecord.note.di

import android.content.Context
import com.lirecord.note.data.backup.JsonBackupRepository
import com.lirecord.note.data.local.database.LiRecordDatabase
import com.lirecord.note.data.local.datastore.DraftStore
import com.lirecord.note.data.repository.OfflineAlbumRepository
import com.lirecord.note.data.repository.OfflineCategoryRepository
import com.lirecord.note.data.repository.OfflineRecordRepository
import com.lirecord.note.domain.repository.AlbumRepository
import com.lirecord.note.domain.repository.CategoryRepository
import com.lirecord.note.domain.repository.RecordRepository

/**
 * 应用级手动依赖容器，不引入反射型 DI（《02-技术方案》3.4）。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: LiRecordDatabase = LiRecordDatabase.build(appContext)

    val recordRepository: RecordRepository = OfflineRecordRepository(database)
    val categoryRepository: CategoryRepository = OfflineCategoryRepository(database)
    val albumRepository: AlbumRepository = OfflineAlbumRepository(database)
    val backupRepository = JsonBackupRepository(appContext, database)
    val draftStore = DraftStore(appContext)

    /** 图片/视频共用作品页，选中类型在应用级共享。 */
    val recordsSelection = RecordsSelection()
}
