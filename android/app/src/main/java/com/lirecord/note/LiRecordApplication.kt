package com.lirecord.note

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.lirecord.note.di.AppContainer
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class LiRecordApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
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
