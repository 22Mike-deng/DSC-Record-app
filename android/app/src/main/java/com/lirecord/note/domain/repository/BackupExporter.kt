package com.lirecord.note.domain.repository

import android.net.Uri
import com.lirecord.note.data.backup.BackupScope

/**
 * 备份导出能力的最小接口。
 *
 * 页面只依赖这个接口，便于在单元测试里替换成假实现；
 * 具体实现见 `data/backup/JsonBackupRepository`。
 */
interface BackupExporter {

    suspend fun exportTo(uri: Uri, scope: BackupScope = BackupScope.All): Result<Unit>
}
