package com.lirecord.note.domain.repository

import com.lirecord.note.domain.model.CreationRecord
import com.lirecord.note.domain.model.RecordCounts
import com.lirecord.note.domain.model.RecordDetails
import com.lirecord.note.domain.model.RecordInput
import com.lirecord.note.domain.model.RecordQuery
import kotlinx.coroutines.flow.Flow

interface RecordRepository {

    /** 列表 / 搜索 / 筛选，Flow 驱动，按更新时间倒序。 */
    fun observeRecords(query: RecordQuery): Flow<List<RecordDetails>>

    /** 首页最近记录。 */
    fun observeRecent(type: com.lirecord.note.domain.model.RecordType?, limit: Int): Flow<List<RecordDetails>>

    fun observeCounts(): Flow<RecordCounts>

    fun observeRecord(id: Long): Flow<RecordDetails?>

    suspend fun getRecord(id: Long): RecordDetails?

    /** 新增记录，返回记录 ID。结果封装成功 / 分类缺失等错误。 */
    suspend fun createRecord(input: RecordInput): SaveResult

    suspend fun updateRecord(id: Long, input: RecordInput): SaveResult

    suspend fun deleteRecord(id: Long): Boolean

    /**
     * 置顶 / 取消置顶。每种类型各自上限 [com.lirecord.note.domain.model.MAX_PINNED] 条，
     * 超出时返回 [PinResult.LimitReached]，由界面提示先取消一条。
     */
    suspend fun setPinned(id: Long, pinned: Boolean): PinResult

    /** 编辑记录时预加载的分类 / 专辑无效引用检查。 */
    suspend fun countByCategory(categoryId: Long): Int
}
