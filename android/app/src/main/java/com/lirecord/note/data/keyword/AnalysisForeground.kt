package com.lirecord.note.data.keyword

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * 让"正在分析"这件事具备前台身份。
 *
 * 分析本身跑在应用级作用域里，切到后台不会自己停；但系统在后台会收紧网络、
 * 甚至回收进程。挂一个前台服务，进程就是"可见的"，请求能一直跑完。
 */
interface AnalysisForeground {

    fun start()

    fun stop()
}

/** 什么都不做的实现，便于单元测试与不支持前台服务的场景。 */
object NoopAnalysisForeground : AnalysisForeground {
    override fun start() = Unit
    override fun stop() = Unit
}

/** 通过应用上下文启动/停止 [AnalysisForegroundService]。 */
class ServiceAnalysisForeground(private val context: Context) : AnalysisForeground {

    private val appContext = context.applicationContext

    override fun start() {
        runCatching {
            ContextCompat.startForegroundService(
                appContext,
                Intent(appContext, AnalysisForegroundService::class.java),
            )
        }
    }

    override fun stop() {
        runCatching {
            appContext.stopService(Intent(appContext, AnalysisForegroundService::class.java))
        }
    }
}
