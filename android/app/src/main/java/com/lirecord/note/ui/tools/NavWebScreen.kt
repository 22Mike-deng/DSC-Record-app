package com.lirecord.note.ui.tools

import android.annotation.SuppressLint
import android.content.Context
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lirecord.note.ui.theme.LocalLiColors
import kotlin.math.roundToInt

/** 导航工具默认访问的站点（网站收录导航）。 */
const val NAV_HOME_URL = "https://zcnsfqyezjqk.doubao.link/app/app_17me6dp6z2e"

/** 网页区域与屏幕上下边缘各保留 5% 的间距。 */
private const val NAV_VERTICAL_GAP_RATIO = 0.05f

/**
 * 「导航」工具页：网页区域距离顶部、底部各留 5% 屏高，露出应用底色；
 * 顶部留白带里放一个可左右/上下拖动（限制在顶部带内）的「返回应用」胶囊按钮。
 *
 * WebView 是真实 Android View：它只在中间 90% 区域内绘制，返回按钮位于顶部 5% 留白带，
 * 两者位置不重叠，所以 Compose 悬浮按钮不会被 WebView 盖住，拖动也不会挡住网页内容。
 */
@Composable
fun NavWebScreen(onBack: () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val bandPx = constraints.maxHeight * NAV_VERTICAL_GAP_RATIO
        val gapDp = with(LocalDensity.current) { bandPx.toDp() }
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = gapDp, bottom = gapDp),
            factory = { ctx -> NavWebContainer(ctx) },
            onRelease = { container -> container.release() },
        )
        DraggableBackPill(
            bandHeightPx = bandPx,
            maxWidthPx = constraints.maxWidth,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopStart),
        )
    }
}

/**
 * 顶部留白带内的返回胶囊：在 [bandHeightPx] 高的顶部区域内自由拖动（横竖都可，夹在带内）。
 * 初始位置靠左、垂直居中；屏幕尺寸变化时自动夹回可见范围。
 */
@Composable
private fun DraggableBackPill(
    bandHeightPx: Float,
    maxWidthPx: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLiColors.current
    val density = LocalDensity.current
    var position by remember { mutableStateOf(Offset.Zero) }
    var pillSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(pillSize, bandHeightPx, maxWidthPx) {
        if (pillSize == IntSize.Zero) return@LaunchedEffect
        val maxX = (maxWidthPx - pillSize.width).coerceAtLeast(0).toFloat()
        val maxY = (bandHeightPx - pillSize.height).coerceAtLeast(0f)
        position = if (position == Offset.Zero) {
            val startX = with(density) { 12.dp.toPx() }.coerceIn(0f, maxX)
            Offset(startX, (maxY / 2f).coerceAtLeast(0f))
        } else {
            Offset(position.x.coerceIn(0f, maxX), position.y.coerceIn(0f, maxY))
        }
    }

    Row(
        modifier = modifier
            .offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }
            .onSizeChanged { pillSize = it }
            .pointerInput(bandHeightPx, maxWidthPx, pillSize) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val maxX = (maxWidthPx - pillSize.width).coerceAtLeast(0).toFloat()
                    val maxY = (bandHeightPx - pillSize.height).coerceAtLeast(0f)
                    position = Offset(
                        (position.x + dragAmount.x).coerceIn(0f, maxX),
                        (position.y + dragAmount.y).coerceIn(0f, maxY),
                    )
                }
            }
            .shadow(6.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface.copy(alpha = 0.94f))
            .border(1.dp, colors.line, RoundedCornerShape(22.dp))
            .clickable(onClick = onBack)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "返回应用",
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary,
        )
    }
}

/** 网页容器：WebView + 加载进度 + 失败重试（不含返回按钮，按钮在 Compose 顶部留白带）。 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
private class NavWebContainer(
    context: Context,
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
        }
        addView(loading, LayoutParams(dp(36), dp(36), Gravity.CENTER))

        errorView = buildErrorView()
        errorView.visibility = View.GONE
        addView(
            errorView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )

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
            setOnClickListener { retryLoad() }
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(16), dp(24), dp(16))
            addView(hint)
            addView(
                retry,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(12) },
            )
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

    private companion object {
        const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}
