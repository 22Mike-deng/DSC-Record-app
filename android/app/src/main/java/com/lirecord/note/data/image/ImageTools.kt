package com.lirecord.note.data.image

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/** 解码上限，避免大图直接把内存打爆。 */
private const val MAX_SIDE = 2400

object ImageLoader {

    /** 按最长边采样解码，并应用 EXIF 旋转，避免竖拍照片被转倒。 */
    fun decode(context: Context, uri: Uri, maxSide: Int = MAX_SIDE): Bitmap? {
        // 注意：inJustDecodeBounds 时 decodeStream 必然返回 null（只填 outWidth/outHeight），
        // 不能把它的返回值当成"读不出来"。
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
        }.onFailure { android.util.Log.w("DscTools", "bounds decode failed", it) }

        // 判断依据是 bounds，不是上面那次 decodeStream 的返回值
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            android.util.Log.w("DscTools", "invalid bounds: ${bounds.outWidth}x${bounds.outHeight}")
            return null
        }

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
        }.onFailure { android.util.Log.w("DscTools", "full decode failed", it) }
            .getOrNull() ?: return null

        return rotateByExif(context, uri, bitmap)
    }

    private fun rotateByExif(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val degrees = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        if (degrees == 0f) return bitmap
        val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) bitmap.recycle()
        return rotated
    }
}

enum class SplitMode(val label: String) {
    GRID_3X3("九宫格"),
    COLUMNS_3("三列分割"),
    HEART("心形分割"),
    SQUARE("方形分割"),
    FREE("自由分割"),
}

/** 分割结果：每块图 + 建议文件名后缀。 */
data class SplitResult(val parts: List<Bitmap>, val names: List<String>)

object ImageSplitter {

    /** 自由分割的行列上限。 */
    const val FREE_MAX = 10

    fun split(source: Bitmap, mode: SplitMode, freeCount: Int = 3): SplitResult = when (mode) {
        SplitMode.GRID_3X3 -> grid(source, 3, 3)
        SplitMode.COLUMNS_3 -> grid(source, 3, 1)
        SplitMode.SQUARE -> square(source)
        SplitMode.HEART -> heart(source)
        SplitMode.FREE -> {
            val n = freeCount.coerceIn(2, FREE_MAX)
            grid(source, n, n)
        }
    }

    private fun grid(source: Bitmap, columns: Int, rows: Int): SplitResult {
        val cellWidth = source.width / columns
        val cellHeight = source.height / rows
        val parts = mutableListOf<Bitmap>()
        val names = mutableListOf<String>()
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val left = column * cellWidth
                val top = row * cellHeight
                // 最后一块吃掉余数，保证拼回去与原图等宽等高（无损）
                val width = if (column == columns - 1) source.width - left else cellWidth
                val height = if (row == rows - 1) source.height - top else cellHeight
                parts.add(Bitmap.createBitmap(source, left, top, width, height))
                names.add("r${row + 1}c${column + 1}")
            }
        }
        return SplitResult(parts, names)
    }

    /** 取居中的最大正方形，不做缩放，像素无损。 */
    private fun square(source: Bitmap): SplitResult {
        val side = minOf(source.width, source.height)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        return SplitResult(
            parts = listOf(Bitmap.createBitmap(source, left, top, side, side)),
            names = listOf("square"),
        )
    }

    /** 心形：按心形路径抠图，外围透明，输出 PNG 才有意义。 */
    private fun heart(source: Bitmap): SplitResult {
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(source, 0f, 0f, paint)

        val path = heartPath(width.toFloat(), height.toFloat())
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        canvas.drawPath(path, paint)
        paint.xfermode = null

        return SplitResult(parts = listOf(output), names = listOf("heart"))
    }

    /** 一个占据画布 90% 的心形路径。 */
    private fun heartPath(width: Float, height: Float): Path {
        val w = width * 0.9f
        val h = height * 0.9f
        val left = (width - w) / 2f
        val top = (height - h) / 2f
        val path = Path()
        val oval = RectF(left, top, left + w / 2f, top + h * 0.55f)
        val oval2 = RectF(left + w / 2f, top, left + w, top + h * 0.55f)
        path.addOval(oval, Path.Direction.CW)
        path.addOval(oval2, Path.Direction.CW)
        path.moveTo(left, top + h * 0.42f)
        path.lineTo(left + w / 2f, top + h)
        path.lineTo(left + w, top + h * 0.42f)
        path.close()
        return path
    }
}

enum class CompressFormatKind(val label: String, val mime: String, val extension: String, val lossy: Boolean) {
    JPEG("JPEG", "image/jpeg", "jpg", true),
    PNG("PNG", "image/png", "png", false),
    WEBP("WebP", "image/webp", "webp", true),
    ;

    fun toBitmapFormat(): Bitmap.CompressFormat = when (this) {
        JPEG -> Bitmap.CompressFormat.JPEG
        PNG -> Bitmap.CompressFormat.PNG
        WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }
}

object ImageCompressor {

    /** @param quality 仅对 JPEG / WebP 有效，PNG 忽略。 */
    fun compress(source: Bitmap, format: CompressFormatKind, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        val safeQuality = if (format.lossy) quality.coerceIn(10, 100) else 100
        // PNG 不支持透明通道时转成 RGB 会更小；这里保持原样，避免改变观感
        source.compress(format.toBitmapFormat(), safeQuality, stream)
        return stream.toByteArray()
    }

    fun decode(bytes: ByteArray): Bitmap? =
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    /** 供大小展示：1.2 MB / 340 KB。格式化逻辑统一放在 [CompressStats]，避免多处各写一套。 */
    fun formatSize(bytes: Long): String = CompressStats.formatSize(bytes)
}

object MediaStoreSaver {

    private const val RELATIVE_DIR = "Pictures/DSC-Record"

    /**
     * 保存到相册，返回可访问的 Uri；失败返回 null。
     *
     * 注意：这里会以 `quality = 100` 重新编码，适合无损用途（如图片分割输出的 PNG）。
     * 如果手上已经是「按指定质量压好的字节」，请用 [saveBytes]，否则落盘体积会与
     * 界面上展示的「压缩后 X KB」不一致。
     */
    fun save(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        format: CompressFormatKind,
    ): Uri? = insertAndWrite(context, displayName, format) { stream ->
        bitmap.compress(format.toBitmapFormat(), 100, stream)
    }

    /**
     * 直接把已编码字节写入相册，避免二次编码导致体积与展示值不一致。
     *
     * 压缩工具走这条路径：写进相册的就是屏幕上「压缩后 X KB」对应的那份字节。
     */
    fun saveBytes(
        context: Context,
        bytes: ByteArray,
        displayName: String,
        format: CompressFormatKind,
    ): Uri? = insertAndWrite(context, displayName, format) { stream ->
        stream.write(bytes)
    }

    /** [save] 与 [saveBytes] 共用的 MediaStore 插入与收尾流程，避免两处各写一遍。 */
    private fun insertAndWrite(
        context: Context,
        displayName: String,
        format: CompressFormatKind,
        write: (OutputStream) -> Unit,
    ): Uri? = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.${format.extension}")
            put(MediaStore.Images.Media.MIME_TYPE, format.mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_DIR)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@runCatching null

        // 拿不到输出流时直接把刚插入的空条目删掉，别在相册里留一个空文件
        // 却对外返回 uri（界面会误报「已保存」）。
        val stream = resolver.openOutputStream(uri) ?: run {
            resolver.delete(uri, null, null)
            return@runCatching null
        }
        stream.use(write)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    }.getOrNull()
}
