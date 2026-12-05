package com.lirecord.note.ui.components

import android.annotation.SuppressLint
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 内嵌网页预览。
 *
 * 抖音、小红书这类站点不提供可解析的媒体直链（页面由 JS 渲染、接口需要签名），
 * 与其显示「没有可预览的媒体」，不如把原页面直接嵌进来：视频、图文都能在页面内看到，
 * 用户点播放即可。
 *
 * 注意：WebView 是真实 View，层级高于 Compose，所以加载提示放在它的上方而不是叠加，
 * 否则会被 WebView 挡住。
 *
 * 安全边界：只允许 http/https 站内跳转；`snssdk1128://`、`weixin://` 这类唤起 App 的
 * scheme 一律拦截，避免点一下预览就跳到其他应用。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InlineWebPreview(
    url: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    var loading by remember(url) { mutableStateOf(true) }

    Column(modifier = modifier.background(Color(0xFF0E1018))) {
        if (loading) {
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width(12.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = colors.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "正在加载页面…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        // 让页面里的播放按钮由用户点，不在预览里自动出声
                        mediaPlaybackRequiresUserGesture = true
                        allowFileAccess = false
                        allowContentAccess = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        userAgentString = MOBILE_UA
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val scheme = request.url.scheme?.lowercase()
                            // 非 http(s) 一律拦下：不唤起外部 App
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            loading = false
                        }

                        override fun onReceivedError(
                            view: WebView,
                            request: WebResourceRequest,
                            error: WebResourceError,
                        ) {
                            // 主文档失败才收起 loading，子资源失败不影响页面
                            if (request.isForMainFrame) loading = false
                        }
                    }
                    loadUrl(url)
                }
            },
            update = { view ->
                if (view.url != url && url.isNotBlank()) view.loadUrl(url)
            },
            onRelease = { view ->
                view.stopLoading()
                view.destroy()
            },
        )
    }
}

private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
