package com.lirecord.note.ui.tools

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.lirecord.note.ui.theme.LocalLiColors
import kotlin.math.hypot

/** 导航工具默认访问的站点（网站收录导航）。 */
const val NAV_HOME_URL = "https://zcnsfqyezjqk.doubao.link/app/app_17me6dp6z2e"

/** 网页区域与屏幕上下边缘各保留 5% 的间距，空出的区域露出应用主题背景。 */
private const val NAV_VERTICAL_GAP_RATIO = 0.05f

/** 返回胶囊：圆角、初始左边距与初始底边距（dp）。 */
private const val NAV_PILL_RADIUS_DP = 22
private const val NAV_PILL_START_MARGIN_DP = 12
private const val NAV_PILL_BOTTOM_MARGIN_DP = 16

/**
 * 「导航」工具页：网页区域距离顶部、底部各留 5% 屏高，露出应用主题背景；
 * 「返回应用」胶囊可拖到屏幕任意位置，初始停在底部偏左。
 *
 * 实现要点：整页只放一个全屏透明容器（[NavWebContainer]），WebView 与返回胶囊都是原生 View。
 * 之前踩过「Compose 叠在 WebView 上被盖住」的坑，所以不混排 Compose 浮层：
 * 同一 ViewGroup 里后添加的胶囊天然画在 WebView 之上，拖动全屏范围也不会越界。
 */
@Composable
fun NavWebScreen(onBack: () -> Unit) {
    val colors = LocalLiColors.current
    // 胶囊配色跟当前主题走；AndroidView 的 update 在重组时刷新，切主题后返回键不残留旧色
    val pillBackground = colors.surface.copy(alpha = 0.94f).toArgb()
    val pillBorder = colors.line.toArgb()
    val pillText = colors.textPrimary.toArgb()

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx -> NavWebContainer(ctx, onBack) },
        update = { container ->
            container.onBack = onBack
            container.updatePillColors(
                background = pillBackground,
                border = pillBorder,
                text = pillText,
            )
        },
        onRelease = { container -> container.release() },
    )
}

/**
 * 网页容器：全屏且透明，里面只有 WebView（中间 90%）、加载进度、失败重试页与返回胶囊。
 *
 * - 容器本身不铺底色，上下 5% 的留白直接透出外层 Scaffold / AppBackground 的主题背景；
 * - WebView 自己白底，靠上下 margin 夹到中间内容区，所以不会盖住上下留白；
 * - 返回胶囊最后 addView，绘制层级高于 WebView，并且可以拖到全屏任意位置。
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
private class NavWebContainer(
    context: Context,
    initialOnBack: () -> Unit,
) : FrameLayout(context) {

    /** 返回回调；由 AndroidView 的 update 保持一致，避免重组后闭包过期。 */
    var onBack: () -> Unit = initialOnBack

    private val webView: WebView = WebView(context)
    private val loading: ProgressBar
    private val errorView: LinearLayout
    private val backPill: TextView

    /** 胶囊首次定位只在拿到真实容器尺寸时做一次，之后只在越界时夹回可见范围。 */
    private var pillPlaced = false

    private var pillBackgroundColor: Int = Color.WHITE
    private var pillBorderColor: Int = Color.LTGRAY
    private var pillTextColor: Int = Color.BLACK

    /** 手指移动超过这个距离才算拖动，否则松手按点击处理。 */
    private val touchSlop: Int = ViewConfiguration.get(context).scaledTouchSlop

    init {
        // 注意：容器本身保持透明，上下 5% 留白要露出应用主题背景
        setBackgroundColor(Color.TRANSPARENT)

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
        // 进度条 / 失败页按容器居中：上下留白对称，容器中心就是网页区域中心
        addView(loading, LayoutParams(dp(36), dp(36), Gravity.CENTER))

        errorView = buildErrorView()
        errorView.visibility = View.GONE
        addView(
            errorView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )

        // 返回胶囊最后添加：在 children 末尾，绘制层级高于 WebView
        backPill = buildBackPill()
        // 先给一组兜底浅色，下一帧 update 会用真实主题色覆盖
        pillBackgroundColor = Color.WHITE
        pillBorderColor = Color.parseColor("#E9EBF3")
        pillTextColor = Color.parseColor("#191C2D")
        applyPillStyle()
        addView(backPill, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        backPill.bringToFront()
        backPill.setOnTouchListener(DragTouchListener())

        webView.loadUrl(NAV_HOME_URL)
    }

    /**
     * WebView 只占中间 90%：量之前把上下 margin 调成 5% 屏高。
     *
     * 直接在测量前改 margin，不用额外 requestLayout（此时已在测量流程里，改完 super 立刻生效）。
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val gap = (height * NAV_VERTICAL_GAP_RATIO).toInt().coerceAtLeast(0)
        val params = webView.layoutParams as? LayoutParams
        if (params != null && (params.topMargin != gap || params.bottomMargin != gap)) {
            params.topMargin = gap
            params.bottomMargin = gap
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // 布局完成后再定位胶囊：首次放到「底部偏左」，之后（旋转 / 分屏）只夹回可见范围
        settleBackPill()
    }

    /**
     * 胶囊落位：
     * - 第一次拿到有效尺寸 → 放到左下（左边距 12dp、底边距 16dp），再夹紧；
     * - 之后每次布局变化 → 保持用户拖到的位置，只夹回容器内，不会被重置。
     */
    private fun settleBackPill() {
        if (width <= 0 || height <= 0) return
        if (backPill.width <= 0 || backPill.height <= 0) return
        if (!pillPlaced) {
            pillPlaced = true
            moveBackPill(
                x = dp(NAV_PILL_START_MARGIN_DP).toFloat(),
                y = (height - backPill.height - dp(NAV_PILL_BOTTOM_MARGIN_DP)).toFloat(),
            )
        } else {
            moveBackPill(backPill.x, backPill.y)
        }
    }

    /** 把胶囊夹进容器可视范围（全屏任意位置都可停），用 translation 移动，不触发重新布局。 */
    private fun moveBackPill(x: Float, y: Float) {
        val maxX = (width - backPill.width).coerceAtLeast(0).toFloat()
        val maxY = (height - backPill.height).coerceAtLeast(0).toFloat()
        backPill.x = x.coerceIn(0f, maxX)
        backPill.y = y.coerceIn(0f, maxY)
    }

    /** 胶囊本体：圆角 22dp、主题卡片色约 0.94 透明、1dp 线条色描边，内部「← 返回应用」。 */
    private fun buildBackPill(): TextView {
        val pill = TextView(context).apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            contentDescription = "返回应用"
            text = "← 返回应用"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            elevation = dp(6).toFloat()
        }
        pill.setOnClickListener { onBack() }
        return pill
    }

    /** 按当前主题色重画胶囊背景与文字色；颜色没变就直接跳过，避免每次重组都新建 drawable。 */
    fun updatePillColors(background: Int, border: Int, text: Int) {
        if (pillBackgroundColor == background && pillBorderColor == border && pillTextColor == text) {
            return
        }
        pillBackgroundColor = background
        pillBorderColor = border
        pillTextColor = text
        applyPillStyle()
    }

    private fun applyPillStyle() {
        val radius = dp(NAV_PILL_RADIUS_DP).toFloat()
        backPill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(pillBackgroundColor)
            setStroke(dp(1), pillBorderColor)
        }
        backPill.setTextColor(pillTextColor)
    }

    /**
     * 拖动 + 点击复用同一个手势：
     * - 按下记起点（raw 坐标 + 胶囊当前位置）；
     * - 移动超过 touchSlop 才算拖动，位置按全屏范围夹紧，并 consume 掉事件避免 WebView 跟着滚；
     * - 松手时若没拖动过就是点击，触发 onBack()。
     */
    private inner class DragTouchListener : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0f
        private var startY = 0f
        private var dragging = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = v.x
                    startY = v.y
                    dragging = false
                    v.isPressed = true
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
                        dragging = true
                        v.isPressed = false
                    }
                    if (dragging) moveBackPill(startX + dx, startY + dy)
                    // 胶囊消费事件，WebView 不会跟着滚动或误触发点击
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = hypot(
                        (event.rawX - downRawX).toDouble(),
                        (event.rawY - downRawY).toDouble(),
                    )
                    v.isPressed = false
                    if (!dragging && moved <= touchSlop) {
                        // 没拖动 → 视作点击，走系统点击链路（含无障碍/声音反馈）
                        v.performClick()
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    return true
                }
            }
            return false
        }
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
