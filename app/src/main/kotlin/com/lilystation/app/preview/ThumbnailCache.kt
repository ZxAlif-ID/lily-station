package com.lilystation.app.preview

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class ApkMetadata(
    val appLabel: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val icon: ImageBitmap?,
)

object ThumbnailCache {
    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024

    val imageExtensions: Set<String> =
        setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "avif", "bmp")
    val videoExtensions: Set<String> =
        setOf("mp4", "mkv", "webm", "mov", "3gp", "avi")

    private val cache: LruCache<String, ImageBitmap> = run {
        val budget = (Runtime.getRuntime().maxMemory() / 8L).coerceAtMost(MAX_CACHE_BYTES.toLong()).toInt()
        object : LruCache<String, ImageBitmap>(budget.coerceAtLeast(1024 * 1024)) {
            override fun sizeOf(key: String, value: ImageBitmap): Int =
                value.asAndroidBitmap().allocationByteCount.coerceAtLeast(1)
        }
    }

    fun key(file: File, sizePx: Int): String = "${file.absolutePath}:${file.lastModified()}:$sizePx"

    fun peek(file: File, sizePx: Int = 256): ImageBitmap? = cache.get(key(file, sizePx))

    fun clear() {
        cache.evictAll()
    }

    fun isThumbnailable(file: File): Boolean {
        val ext = file.extension.lowercase(Locale.ROOT)
        return ext in imageExtensions || ext in videoExtensions || ext == "pdf" || ext == "apk"
    }

    suspend fun loadThumbnail(context: Context, file: File, targetPx: Int = 256): ImageBitmap? {
        val cacheKey = key(file, targetPx)
        cache.get(cacheKey)?.let { return it }
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            if (!file.isFile) return@withContext null
            val ext = file.extension.lowercase(Locale.ROOT)
            val bitmap: ImageBitmap? = runCatching {
                when {
                    ext in imageExtensions -> decodeSampledImage(file, targetPx)
                    ext in videoExtensions -> videoFrame(file, targetPx)
                    ext == "pdf" -> renderPdfFirstPage(file, targetPx)
                    ext == "apk" -> inspectApkInternal(appContext, file)?.icon
                    else -> null
                }
            }.getOrNull()
            if (bitmap != null) cache.put(cacheKey, bitmap)
            bitmap
        }
    }

    /** Decodes an image downsampled so that its longest edge is roughly [maxPx]. */
    suspend fun loadSampledImage(file: File, maxPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching { decodeSampledImage(file, maxPx) }.getOrNull()
    }

    /** Returns raw pixel dimensions of an image without decoding it, or null. */
    suspend fun imageBounds(file: File): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
        }.getOrNull()
    }

    suspend fun inspectApk(context: Context, file: File): ApkMetadata? {
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            runCatching { inspectApkInternal(appContext, file) }.getOrNull()
        }
    }

    // ---------------------------------------------------------------- internals

    private fun decodeSampledImage(file: File, targetPx: Int): ImageBitmap? {
        val path = file.absolutePath
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= targetPx) sample *= 2

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bmp = BitmapFactory.decodeFile(path, opts) ?: return null

        val ext = file.extension.lowercase(Locale.ROOT)
        if (ext == "jpg" || ext == "jpeg") {
            val rotation = runCatching {
                when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
            if (rotation != 0f) {
                val rotated = Bitmap.createBitmap(
                    bmp, 0, 0, bmp.width, bmp.height,
                    Matrix().apply { postRotate(rotation) }, true,
                )
                if (rotated !== bmp) bmp.recycle()
                bmp = rotated
            }
        }
        return bmp.asImageBitmap()
    }

    private fun videoFrame(file: File, targetPx: Int): ImageBitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val timeUs = (durationMs / 10L).coerceAtMost(5_000L) * 1000L
            var w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            var h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                val t = w; w = h; h = t
            }
            val frame: Bitmap? = if (w > 0 && h > 0) {
                val scale = (targetPx.toFloat() / maxOf(w, h)).coerceAtMost(1f)
                val dw = (w * scale).toInt().coerceAtLeast(1)
                val dh = (h * scale).toInt().coerceAtLeast(1)
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, dw, dh)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?.let { downscale(it, targetPx) }
            }
            return frame?.asImageBitmap()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun downscale(src: Bitmap, targetPx: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= targetPx) return src
        val scale = targetPx.toFloat() / longest
        val out = Bitmap.createScaledBitmap(
            src,
            (src.width * scale).toInt().coerceAtLeast(1),
            (src.height * scale).toInt().coerceAtLeast(1),
            true,
        )
        if (out !== src) src.recycle()
        return out
    }

    private fun renderPdfFirstPage(file: File, targetPx: Int): ImageBitmap? {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var page: PdfRenderer.Page? = null
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            if (renderer.pageCount <= 0) return null
            page = renderer.openPage(0)
            val scale = targetPx.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)
            val w = (page.width * scale).toInt().coerceAtLeast(1)
            val h = (page.height * scale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap.asImageBitmap()
        } finally {
            runCatching { page?.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    @Suppress("DEPRECATION")
    private fun inspectApkInternal(context: Context, file: File): ApkMetadata? {
        val pm = context.packageManager
        val info = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_ACTIVITIES) ?: return null
        val appInfo = info.applicationInfo ?: return null
        appInfo.sourceDir = file.absolutePath
        appInfo.publicSourceDir = file.absolutePath

        val label = runCatching { appInfo.loadLabel(pm).toString() }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: info.packageName
        val icon = runCatching { appInfo.loadIcon(pm)?.toImageBitmapSafe(128) }.getOrNull()

        return ApkMetadata(
            appLabel = label,
            packageName = info.packageName,
            versionName = info.versionName ?: "?",
            versionCode = info.longVersionCode,
            minSdk = appInfo.minSdkVersion,
            targetSdk = appInfo.targetSdkVersion,
            icon = icon,
        )
    }

    private fun Drawable.toImageBitmapSafe(fallbackPx: Int): ImageBitmap? {
        if (this is BitmapDrawable && bitmap != null) return bitmap.asImageBitmap()
        val w = intrinsicWidth.takeIf { it > 0 } ?: fallbackPx
        val h = intrinsicHeight.takeIf { it > 0 } ?: fallbackPx
        val scale = (fallbackPx.toFloat() / maxOf(w, h)).coerceAtMost(4f)
        val bw = (w * scale).toInt().coerceIn(1, 512)
        val bh = (h * scale).toInt().coerceIn(1, 512)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, bw, bh)
        draw(canvas)
        return bmp.asImageBitmap()
    }
}
