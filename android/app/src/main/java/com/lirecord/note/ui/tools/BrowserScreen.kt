package com.lirecord.note.ui.tools

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 内置浏览器。
 *
 * 结构上把 WebView 铺在**最底层**、顶部 UI 作为不透明浮层压在它上面。
 * WebView 是真实 View，绘制层级高于普通 Compose 内容；如果按 Column 顺序排，
 * 它会盖掉标题栏和地址栏。铺底 + 浮层这个结构不依赖子 View 的坐标计算。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val colors = LocalLiColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current

    var urlText by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    // 实测顶部浮层高度：给 WebView 让位，避免网页开头被挡住
    var headerHeightPx by remember { mutableIntStateOf(0) }

    fun go(input: String) {
        val normalized = normalizeBrowserUrl(input)
        if (normalized == null) {
            messenger.show("请输入有效网址，例如 example.com")
            return
        }
        keyboard?.hide()
        urlText = normalized
        webView?.loadUrl(normalized)
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                view.stopLoading()
                view.destroy()
            }
            webView = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        // 网页不该读本机文件
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        // 去掉 UA 里的 "; wv"（WebView 标记）：不少站点见到它就强行跳转自家 App
                        userAgentString = userAgentString.replace("; wv", "")
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val scheme = request.url.scheme?.lowercase()
                            if (scheme == "http" || scheme == "https") return false
                            // 其他 scheme（如 baiduboxapp://、weixin://）尝试唤起对应 App，
                            // 无论成功与否都不让 WebView 自己加载，避免跳进错误页
                            runCatching {
                                view.context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        request.url,
                                    ),
                                )
                            }
                            return true
                        }

                        override fun onPageStarted(
                            view: WebView,
                            url: String?,
                            favicon: Bitmap?,
                        ) {
                            loading = true
                            progress = 0f
                            currentUrl = url.orEmpty()
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            loading = false
                            currentUrl = url.orEmpty()
                            if (!url.isNullOrBlank()) urlText = url
                            canGoBack = view.canGoBack()
                            canGoForward = view.canGoForward()
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView, newProgress: Int) {
                            progress = (newProgress / 100f).coerceIn(0f, 1f)
                        }
                    }
                    webView = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(top = with(density) { headerHeightPx.toDp() }),
        )

        if (currentUrl.isBlank()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "输入网址开始浏览",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "页面内容完全由网站提供，与本地记录互不影响",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textFaint,
                )
            }
        }

        // 顶部浮层：不透明底，压住 WebView 顶部，控件始终可见
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(colors.background)
                .statusBarsPadding()
                .onGloballyPositioned { headerHeightPx = it.size.height },
        ) {
            LiTopBar(
                title = "浏览器",
                subtitle = currentUrl.ifBlank { "输入网址开始浏览" },
                onBack = onBack,
            )

            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        placeholder = "example.com",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    PrimaryButton(
                        text = "前往",
                        onClick = { go(urlText) },
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavAction(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = "后退",
                        enabled = canGoBack,
                        onClick = { webView?.goBack() },
                    )
                    NavAction(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        label = "前进",
                        enabled = canGoForward,
                        onClick = { webView?.goForward() },
                    )
                    NavAction(
                        icon = Icons.Filled.Refresh,
                        label = "刷新",
                        enabled = currentUrl.isNotBlank(),
                        onClick = { webView?.reload() },
                    )
                    NavAction(
                        icon = Icons.Filled.OpenInNew,
                        label = "外部打开",
                        enabled = currentUrl.isNotBlank(),
                        onClick = {
                            val url = currentUrl
                            if (url.isNotBlank()) {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(url),
                                )
                                runCatching { context.startActivity(intent) }
                                    .onFailure { messenger.show("没有可用的浏览器") }
                            }
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))

                if (loading) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                } else {
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun NavAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    val tint = if (enabled) colors.textSecondary else colors.textFaint.copy(alpha = 0.5f)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.soft)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.width(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

/**
 * 补全并校验用户输入的网址。
 *
 * - 省略协议时按 https 处理（`example.com` → `https://example.com`）
 * - 只接受 http/https 且必须有主机名，其余返回 null
 */
internal fun normalizeBrowserUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
    return runCatching { java.net.URI(withScheme) }.getOrNull()
        ?.takeIf { uri ->
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        }
        ?.toString()
}
