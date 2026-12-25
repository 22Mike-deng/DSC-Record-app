package com.lirecord.note.ui.theme

import android.content.Context
import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.BackgroundKind
import kotlin.math.max

/**
 * 应用级自定义背景层：图片用 Coil 裁切铺满，视频用静音循环的 TextureView 铺满（center-crop），
 * 支持「背景透明度」与「模糊度」，最上层叠半透明遮罩保证前景文字可读。
 *
 * 底层先铺 [baseColor]（当前主题底色）：透明度调到很低时背景回退成纯主题底色而不是黑屏。
 */
@Composable
fun AppBackground(
    settings: AppearanceSettings,
    scrimColor: Color,
    baseColor: Color,
    modifier: Modifier = Modifier,
) {
    if (!settings.hasCustomBackground) return
    val uri = settings.backgroundUri?.let(Uri::parse) ?: return
    val normal = settings.normalized()
    val opacity = normal.backgroundOpacity / AppearanceSettings.OPACITY_MAX.toFloat()
    val blurDp = normal.backgroundBlur
    Box(modifier = modifier.fillMaxSize().clipToBounds().background(baseColor)) {
        when (settings.backgroundKind) {
            BackgroundKind.IMAGE -> {
                val mediaModifier = if (blurDp > 0) {
                    Modifier.fillMaxSize().alpha(opacity).blur(blurDp.dp)
                } else {
                    Modifier.fillMaxSize().alpha(opacity)
                }
                // 系统内置背景走包内 drawable（不是 content://，不涉及权限）；
                // 其余自定义图片仍交给 Coil 按 content URI 加载。
                val systemRes = systemBackgroundDrawable(settings.systemBackgroundCode)
                if (systemRes != null) {
                    Image(
                        painter = painterResource(systemRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = mediaModifier,
                    )
                } else {
                    AsyncImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = mediaModifier,
                    )
                }
            }
            BackgroundKind.VIDEO -> VideoBackground(
                uri = uri,
                alpha = opacity,
                blurRadiusDp = blurDp,
                modifier = Modifier.fillMaxSize(),
            )
            null -> Unit
        }
        Box(modifier = Modifier.fillMaxSize().background(scrimColor))
    }
}

/**
 * 视频背景：TextureView + MediaPlayer。
 *
 * - 静音循环，按视频尺寸做 center-crop（矩阵缩放），不会出现黑边；
 * - 透明度直接改 View alpha；模糊用 RenderEffect（Android 12+，低版本自动忽略）；
 * - 跟随生命周期：应用退后台暂停、回前台继续；资源释放与 TextureView 销毁时同步释放。
 */
@Composable
fun VideoBackground(
    uri: Uri,
    alpha: Float = 1f,
    blurRadiusDp: Int = 0,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(uri) {
        BackgroundVideoController(context.applicationContext, uri)
    }
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller.resume()
                Lifecycle.Event.ON_STOP -> controller.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).also {
                controller.setAlpha(alpha)
                controller.setBlur(blurRadiusDp)
                controller.attach(it)
            }
        },
        update = {
            controller.setAlpha(alpha)
            controller.setBlur(blurRadiusDp)
        },
    )
}

private class BackgroundVideoController(
    private val context: Context,
    private val uri: Uri,
) {
    private var player: MediaPlayer? = null
    private var target: TextureView? = null
    private var prepared = false
    private var active = true
    private var videoWidth = 0
    private var videoHeight = 0
    private var released = false
    private var alphaValue = 1f
    private var blurValue = 0f

    fun attach(view: TextureView) {
        target = view
        view.alpha = alphaValue
        applyBlur(view, blurValue)
        view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                startPlayer(view)
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                applyCrop(view)
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                releasePlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }
        if (view.isAvailable) startPlayer(view)
    }

    fun setAlpha(value: Float) {
        alphaValue = value.coerceIn(0f, 1f)
        target?.alpha = alphaValue
    }

    fun setBlur(radiusDp: Int) {
        blurValue = radiusDp.coerceAtLeast(0).toFloat()
        target?.let { applyBlur(it, blurValue) }
    }

    /** 模糊只在 Android 12+ 的 RenderEffect 上支持；低版本忽略，不影响其他功能。 */
    private fun applyBlur(view: TextureView, radiusDp: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            if (radiusDp <= 0f) {
                view.setRenderEffect(null)
            } else {
                val px = radiusDp * view.resources.displayMetrics.density
                view.setRenderEffect(RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP))
            }
        }
    }

    private fun startPlayer(view: TextureView) {
        if (released || player != null) return
        val surfaceTexture = view.surfaceTexture ?: return
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setDataSource(context, uri)
            mp.setSurface(Surface(surfaceTexture))
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setOnVideoSizeChangedListener { _, width, height ->
                videoWidth = width
                videoHeight = height
                applyCrop(view)
            }
            mp.setOnPreparedListener {
                prepared = true
                applyCrop(view)
                if (active) runCatching { it.start() }
            }
            mp.setOnErrorListener { _, _, _ ->
                // 视频损坏/无权限就静默失败：上层遮罩 + 底色仍在，界面不会崩
                releasePlayer()
                true
            }
            mp.prepareAsync()
        } catch (error: Exception) {
            releasePlayer()
        }
    }

    /**
     * center-crop：TextureView 默认把缓冲拉伸到 View 大小，这里按「覆盖 View」的比例
     * 放大缓冲并保持居中，多余部分被父布局裁掉。
     */
    private fun applyCrop(view: TextureView) {
        if (videoWidth <= 0 || videoHeight <= 0 || view.width <= 0 || view.height <= 0) return
        val viewWidth = view.width.toFloat()
        val viewHeight = view.height.toFloat()
        val scale = max(viewWidth / videoWidth, viewHeight / videoHeight)
        val matrix = Matrix()
        matrix.setScale(
            videoWidth * scale / viewWidth,
            videoHeight * scale / viewHeight,
            viewWidth / 2f,
            viewHeight / 2f,
        )
        view.setTransform(matrix)
    }

    fun pause() {
        active = false
        runCatching { player?.takeIf { prepared && it.isPlaying }?.pause() }
    }

    fun resume() {
        active = true
        runCatching {
            val mp = player
            if (mp != null && prepared && !mp.isPlaying) mp.start()
        }
    }

    private fun releasePlayer() {
        prepared = false
        val mp = player
        player = null
        if (mp != null) runCatching { mp.release() }
    }

    fun release() {
        released = true
        releasePlayer()
        target?.surfaceTextureListener = null
        target = null
    }
}
