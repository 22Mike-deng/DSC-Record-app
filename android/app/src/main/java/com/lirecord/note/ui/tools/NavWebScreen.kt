package com.lirecord.note.ui.tools

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/** 导航工具默认访问的站点（网站收录导航）。 */
const val NAV_HOME_URL = "https://zcnsfqyezjqk.doubao.link/app/app_17me6dp6z2e"

/**
 * 「导航」工具页：全屏内嵌站点，留一个「返回应用」的悬浮按钮。
 *
 * 用原生 FrameLayout 承载 WebView + 悬浮按钮，而不是 Compose 叠加：
 * WebView 是真实 Android View，层级高于 Compose 内容，叠在上面的 Compose 按钮可能被盖住；
 * 放进同一个原生容器并 bringToFront 才能保证任何机型上都点得到。
 */
@Composable
fun NavWebScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val currentOnBack = rememberUpdatedState(onBack)
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor.Black),
        factory = { ctx -> NavWebContainer(ctx) { currentOnBack.value() } },
        onRelease = { container -> container.release() },
    )
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
private class NavWebContainer(
    context: Context,
    private val onExit: () -> Unit,
) : FrameLayout(context) {

    private val webView: WebView = WebView(context)
    private val loading: ProgressBar
    private val errorView: LinearLayout

    init {
        setBackgroundColor(Color.WHITE)

        webView.setBackgroundColor(Color.WHITE)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = MOBILE_UA
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // 只允许站内 http(s) 跳转；intent://、snssdk:// 之类一律拦下，不把用户带出应用
                val scheme = request.url.scheme?.lowercase()
                return scheme != "http" && scheme != "https"
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                errorView.visibility = View.GONE
                loading.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView, url: String?) {
                loading.visibility = View.GONE
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                // 只有主文档失败才展示错误页；子资源失败（统计脚本等）不打断浏览
                if (request.isForMainFrame) {
                    loading.visibility = View.GONE
                    errorView.visibility = View.VISIBLE
                }
            }
        }
        addView(webView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        loading = ProgressBar(context).apply {
            isIndeterminate = true
            visibility = View.VISIBLE
            addView(this, LayoutParams(dp(36), dp(36), Gravity.CENTER))
        }

        errorView = buildErrorView()
        errorView.visibility = View.GONE
        addView(
            errorView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )

        // 悬浮「返回应用」按钮：原生 TextView 保证在 WebView 之上且不受 Compose 叠层影响
        val backButton = TextView(context).apply {
            text = "← 返回应用"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(Color.parseColor("#1F2328"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#F7F8FC"))
                setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#DDE1EE"))
            }
            elevation = dp(8).toFloat()
            setPadding(dp(14), dp(9), dp(14), dp(9))
            isClickable = true
            isFocusable = true
            setOnClickListener { onExit() }
        }
        val backParams = LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.START,
        ).apply {
            leftMargin = dp(12)
            topMargin = statusBarHeight() + dp(10)
        }
        addView(backButton, backParams)
        backButton.bringToFront()

        webView.loadUrl(NAV_HOME_URL)
    }

    private fun buildErrorView(): LinearLayout {
        val hint = TextView(context).apply {
            text = "页面加载失败，请检查网络后重试"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(Color.parseColor("#5B6075"))
            gravity = Gravity.CENTER
        }
        val retry = TextView(context).apply {
            text = "重新加载"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22).toFloat()
                setColor(Color.parseColor("#6558E8"))
            }
            setPadding(dp(22), dp(9), dp(22), dp(9))
            isClickable = true
            setOnClickListener {
                retryLoad()
            }
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(16), dp(24), dp(16))
            addView(hint)
            addView(retry, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) })
        }
    }

    private fun retryLoad() {
        errorView.visibility = View.GONE
        loading.visibility = View.VISIBLE
        webView.reload()
    }

    /** 离开页面时释放 WebView，避免视频/脚本在后台继续跑。 */
    fun release() {
        runCatching { webView.stopLoading() }
        runCatching { webView.loadUrl("about:blank") }
        runCatching { webView.destroy() }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt().coerceAtLeast(0)

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(24)
    }

    private companion object {
        const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}
