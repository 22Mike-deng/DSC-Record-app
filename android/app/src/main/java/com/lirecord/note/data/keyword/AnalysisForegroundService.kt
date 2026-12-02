package com.lirecord.note.data.keyword

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.lirecord.note.LiRecordApplication
import com.lirecord.note.MainActivity
import com.lirecord.note.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 分析任务的前台载体。
 *
 * 本身不跑分析（分析在 [AnalysisJobManager] 的应用级作用域里），
 * 只负责让进程在前台身份下存活，避免用户切到别的应用后请求被系统掐断。
 */
class AnalysisForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var seenRunning = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        // 必须尽快进入前台，否则系统会抛 ANR/崩溃
        startForegroundCompat(buildNotification(running = 1))

        val manager = (application as LiRecordApplication).container.analysisJobManager
        scope.launch {
            manager.activeCount.collectLatest { count ->
                if (count > 0) {
                    seenRunning = true
                    notify(buildNotification(running = count))
                } else if (seenRunning) {
                    // 全部结束：收掉通知与服务，不留常驻项
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    // 刚启动时任务可能还没登记，给个宽限期再确认，避免空转常驻
                    delay(GRACE_MS)
                    if (manager.activeCount.value == 0) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notify(notification: Notification) {
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(running: Int): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val text = if (running > 1) {
            "$running 个任务正在后台分析，可继续切换应用"
        } else {
            "正在后台分析提示词，可继续切换应用"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_analysis)
            .setContentTitle("词云库 · 分析中")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "分析任务",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "AI 分析在后台运行时显示进度"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "analysis_jobs"
        const val NOTIFICATION_ID = 4201
        const val GRACE_MS = 8_000L
    }
}
