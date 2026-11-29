package com.lirecord.note.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.lirecord.note.LiRecordApplication
import com.lirecord.note.di.AppContainer

/** ViewModel 工厂统一从 Application 获取手动依赖容器。 */
fun CreationExtras.appContainer(): AppContainer {
    val application = this[APPLICATION_KEY] as LiRecordApplication
    return application.container
}
