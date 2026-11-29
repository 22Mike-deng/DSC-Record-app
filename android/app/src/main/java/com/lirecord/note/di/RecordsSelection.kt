package com.lirecord.note.di

import com.lirecord.note.domain.model.RecordType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 作品页当前选中的记录类型（图片 / 视频）。
 *
 * 图片与视频共用同一个页面与同一个导航目的地，选中类型需要跨页面共享：
 * 首页“查看全部”要能把类型带过去，页内切换后返回首页也应保持一致。
 * 因此状态提升到应用级，而不是塞进导航参数——避免同一目的地复用导致的参数失效。
 */
class RecordsSelection {

    private val _type = MutableStateFlow(RecordType.IMAGE)
    val type: StateFlow<RecordType> = _type.asStateFlow()

    fun set(type: RecordType) {
        _type.value = type
    }
}
