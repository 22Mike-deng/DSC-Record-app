package com.lirecord.note

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.lirecord.note.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class LiRecordApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    /** 应用级后台作用域：启动即做的补种等工作不能被界面生命周期打断。 */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 首次安装或从旧版本升级后补一条示例 Skill；已补过（或用户删掉了）不会再种
        appScope.launch {
            runCatching { container.skillRepository.seedSampleIfNeeded() }
        }
    }

    /**
     * 图片预览的连接与读取超时（《02-技术方案》7.2）。
     * 失败或超时由界面回退到内嵌占位插画，不影响文字信息。
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient {
            OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
        }
        .crossfade(true)
        .build()
}
