package com.lilystation.app.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.media.ExifInterface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.coroutines.coroutineContext

@Immutable
data class CapturedFrameResult(
    val file: File,
    val previewBitmap: ImageBitmap,
)

@Immutable
data class DecodedGalleryImage(
    val bitmap: ImageBitmap,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val hasGainmap: Boolean = false,
    val isAnimated: Boolean = false,
)

/**
 * High-fidelity media engine built strictly on Android Framework APIs (API 29+):
 * - Neighbor pre-cache (`LruCache` 24 MB) via `ImageDecoder` (Display P3, EXIF, Ultra HDR gainmap, animated GIF/WebP)
 * - 1:1 viewport region tile decoding via `BitmapRegionDecoder`
 * - Zero-GPS/EXIF privacy stripper for sharing
 * - Video frame capture + lossless `MediaMuxer` trim/mute export
 */
object GalleryProEngine {
    private const val CACHE_MAX_BYTES = 24 * 1024 * 1024
    private val decodeSemaphore = Semaphore(2)
    private val animatedExtensions = setOf("gif", "webp")

    private val imageCache = object : LruCache<String, DecodedGalleryImage>(CACHE_MAX_BYTES) {
        override fun sizeOf(key: String, value: DecodedGalleryImage): Int =
            value.bitmap.asAndroidBitmap().allocationByteCount.coerceAtLeast(1)
    }

    fun peek(file: File): DecodedGalleryImage? = imageCache.get(cacheKey(file))

    fun clearCache() {
        imageCache.evictAll()
    }

    suspend fun prefetch(file: File, maxPx: Int = 2048) {
        val ext = file.extension.lowercase(Locale.ROOT)
        if (ext !in ThumbnailCache.imageExtensions) return
        if (peek(file) != null) return
        loadDisplayImage(file, maxPx)
    }

    suspend fun loadDisplayImage(file: File, maxPx: Int = 2048): DecodedGalleryImage? {
        val key = cacheKey(file)
        imageCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            coroutineContext.ensureActive()
            decodeSemaphore.withPermit {
                coroutineContext.ensureActive()
                imageCache.get(key)?.let { return@withPermit it }
                if (!file.isFile) return@withPermit null

                val decoded = decodeWithImageDecoder(file, maxPx)
                    ?: ThumbnailCache.loadSampledImage(file, maxPx)?.let { fallback ->
                        val bounds = ThumbnailCache.imageBounds(file)
                        DecodedGalleryImage(
                            bitmap = fallback,
                            sourceWidth = bounds?.first ?: fallback.width,
                            sourceHeight = bounds?.second ?: fallback.height,
                        )
                    }

                if (decoded != null) {
                    imageCache.put(key, decoded)
                }
                decoded
            }
        }
    }

    suspend fun loadAnimatedDrawable(file: File): Drawable? = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        runCatching {
            val source = ImageDecoder.createSource(file)
            val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                val srcW = info.size.width
                val srcH = info.size.height
                val longest = maxOf(srcW, srcH)
                if (longest > 1440) {
                    val scale = 1440f / longest.toFloat()
                    decoder.setTargetSize(
                        (srcW * scale).toInt().coerceAtLeast(1),
                        (srcH * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
            if (drawable is AnimatedImageDrawable) {
                drawable.start()
                drawable
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Decodes only the normalized visible viewport rectangle `[0f..1f]` directly from disk at 1:1
     * source pixel detail (downsampled cleanly only if the crop itself exceeds [maxOutputPx]).
     */
    suspend fun decodeViewportTile(
        file: File,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float,
        maxOutputPx: Int = 1600,
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        decodeSemaphore.withPermit {
            coroutineContext.ensureActive()
            if (!file.isFile) return@withPermit null
            val ext = file.extension.lowercase(Locale.ROOT)
            if (ext in animatedExtensions && isAnimatedFile(file)) return@withPermit null

            val orient = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            if (orient != ExifInterface.ORIENTATION_NORMAL && orient != ExifInterface.ORIENTATION_UNDEFINED) {
                return@withPermit null
            }

            var decoder: BitmapRegionDecoder? = null
            try {
                decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    BitmapRegionDecoder.newInstance(file.absolutePath)
                } else {
                    @Suppress("DEPRECATION")
                    BitmapRegionDecoder.newInstance(file.absolutePath, false)
                }
                val srcW = decoder?.width ?: return@withPermit null
                val srcH = decoder.height
                if (srcW <= 0 || srcH <= 0) return@withPermit null

                val l = (normLeft.coerceIn(0f, 1f) * srcW).toInt().coerceIn(0, srcW - 1)
                val t = (normTop.coerceIn(0f, 1f) * srcH).toInt().coerceIn(0, srcH - 1)
                val r = (normRight.coerceIn(0f, 1f) * srcW).toInt().coerceIn(l + 1, srcW)
                val b = (normBottom.coerceIn(0f, 1f) * srcH).toInt().coerceIn(t + 1, srcH)
                if ((r - l) < 16 || (b - t) < 16) return@withPermit null

                var sample = 1
                val longestCrop = maxOf(r - l, b - t)
                while (longestCrop / (sample * 2) >= maxOutputPx) sample *= 2

                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                decoder.decodeRegion(Rect(l, t, r, b), opts)?.asImageBitmap()
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { decoder?.recycle() }
            }
        }
    }

    /**
     * Re-encodes a stripped share copy in app cache without EXIF/GPS/camera metadata.
     * Never alters or compresses the original file on disk.
     */
    suspend fun createCleanShareCopy(context: Context, source: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(source.isFile) { "Source image not found" }
                val cleanDir = File(context.cacheDir, "shared/clean_share").apply { mkdirs() }
                cleanDir.listFiles()
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(10)
                    ?.forEach { it.delete() }

                val decoded = decodeWithImageDecoder(source, maxPx = 4096)?.bitmap?.asAndroidBitmap()
                    ?: ThumbnailCache.loadSampledImage(source, maxPx = 4096)?.asAndroidBitmap()
                    ?: error("Unable to decode image")

                val isPng = source.extension.equals("png", ignoreCase = true)
                val outExt = if (isPng) "png" else "jpg"
                val outFile = File(cleanDir, "${source.nameWithoutExtension}_clean.$outExt")
                try {
                    FileOutputStream(outFile).use { fos ->
                        val format = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                        decoded.compress(format, 95, fos)
                    }
                } finally {
                    decoded.recycle()
                }
                outFile
            }
        }

    suspend fun captureVideoFrame(context: Context, videoFile: File, positionMs: Long): Result<File> =
        captureVideoFrameWithPreview(context, videoFile, positionMs).map { it.file }

    suspend fun captureVideoFrameWithPreview(
        context: Context,
        videoFile: File,
        positionMs: Long,
    ): Result<CapturedFrameResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(videoFile.isFile) { "Video file not found" }
                val retriever = MediaMetadataRetriever()
                val frame = try {
                    retriever.setDataSource(videoFile.absolutePath)
                    val timeUs = positionMs.coerceAtLeast(0L) * 1000L
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    runCatching { retriever.release() }
                } ?: error("Could not extract video frame")

                val targetDir = videoFile.parentFile?.takeIf { it.isDirectory && it.canWrite() }
                    ?: File(context.filesDir, "exports").apply { mkdirs() }
                val baseName = "${videoFile.nameWithoutExtension}_frame_${positionMs / 1000L}s"
                var outFile = File(targetDir, "$baseName.png")
                var idx = 1
                while (outFile.exists()) {
                    outFile = File(targetDir, "${baseName}_$idx.png")
                    idx++
                }

                val (previewW, previewH) = computeVideoPreviewSize(frame.width, frame.height)
                val thumbBmp = Bitmap.createScaledBitmap(frame, previewW, previewH, true)

                var savedOk = false
                try {
                    FileOutputStream(outFile).use { fos ->
                        frame.compress(Bitmap.CompressFormat.PNG, 100, fos)
                    }
                    savedOk = true
                } finally {
                    if (shouldRecycleSourceBitmap(frame, thumbBmp) || !savedOk) {
                        frame.recycle()
                    }
                }
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(outFile.absolutePath),
                    arrayOf("image/png"),
                    null,
                )
                CapturedFrameResult(
                    file = outFile,
                    previewBitmap = thumbBmp.asImageBitmap(),
                )
            }
        }

    /**
     * Performs lossless remuxing (zero transcode) with Android [MediaExtractor] + [MediaMuxer].
     */
    suspend fun losslessTrimOrMuteVideo(
        context: Context,
        source: File,
        startMs: Long,
        endMs: Long,
        muteAudio: Boolean,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(source.isFile) { "Source video not found" }
            val startUs = startMs.coerceAtLeast(0L) * 1000L
            val endUs = (endMs.coerceAtLeast(startMs + 500L)) * 1000L

            val rotation = readVideoRotation(source)
            val targetDir = source.parentFile?.takeIf { it.isDirectory && it.canWrite() }
                ?: File(context.filesDir, "exports").apply { mkdirs() }
            val suffix = buildString {
                if (muteAudio) append("_muted") else append("_trim")
            }
            var outFile = File(targetDir, "${source.nameWithoutExtension}$suffix.mp4")
            var idx = 1
            while (outFile.exists()) {
                outFile = File(targetDir, "${source.nameWithoutExtension}${suffix}_$idx.mp4")
                idx++
            }

            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null
            var muxerStarted = false
            try {
                extractor.setDataSource(source.absolutePath)
                muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                if (rotation != 0) muxer.setOrientationHint(rotation)

                val trackIndexMap = mutableMapOf<Int, Int>()
                var maxBufferBytes = 512 * 1024

                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    val isVideo = mime.startsWith("video/")
                    val isAudio = mime.startsWith("audio/")
                    if (isVideo || (isAudio && !muteAudio)) {
                        extractor.selectTrack(i)
                        val muxTrack = muxer.addTrack(format)
                        trackIndexMap[i] = muxTrack
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBufferBytes = maxOf(maxBufferBytes, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                    }
                }
                require(trackIndexMap.isNotEmpty()) { "No compatible audio/video tracks found" }

                muxer.start()
                muxerStarted = true

                if (startUs > 0L) {
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                }

                val buffer = ByteBuffer.allocate(maxBufferBytes.coerceAtMost(4 * 1024 * 1024))
                val bufferInfo = MediaCodec.BufferInfo()
                var baseTimeUs = -1L

                while (true) {
                    coroutineContext.ensureActive()
                    bufferInfo.offset = 0
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break

                    val trackIdx = extractor.sampleTrackIndex
                    val muxTrackIdx = trackIndexMap[trackIdx]
                    val sampleTimeUs = extractor.sampleTime

                    if (sampleTimeUs > endUs) {
                        break
                    }
                    if (muxTrackIdx != null && sampleTimeUs >= 0L) {
                        if (baseTimeUs < 0L) baseTimeUs = sampleTimeUs
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = (sampleTimeUs - baseTimeUs).coerceAtLeast(0L)
                        val sampleFlags = extractor.sampleFlags
                        var codecFlags = 0
                        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
                        }
                        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0) {
                            codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_PARTIAL_FRAME
                        }
                        bufferInfo.flags = codecFlags
                        muxer.writeSampleData(muxTrackIdx, buffer, bufferInfo)
                    }
                    extractor.advance()
                }
            } catch (t: Throwable) {
                runCatching { outFile.delete() }
                throw t
            } finally {
                if (muxerStarted) runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
                runCatching { extractor.release() }
            }

            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(outFile.absolutePath),
                arrayOf("video/mp4"),
                null,
            )
            outFile
        }
    }

    private fun decodeWithImageDecoder(file: File, maxPx: Int): DecodedGalleryImage? = runCatching {
        val source = ImageDecoder.createSource(file)
        var srcW = 0
        var srcH = 0
        var animated = false
        val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            srcW = info.size.width
            srcH = info.size.height
            animated = info.isAnimated
            val longest = maxOf(srcW, srcH)
            if (maxPx > 0 && longest > maxPx) {
                val scale = maxPx.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (srcW * scale).toInt().coerceAtLeast(1),
                    (srcH * scale).toInt().coerceAtLeast(1),
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val gainmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            bmp.hasGainmap()
        } else {
            false
        }
        DecodedGalleryImage(
            bitmap = bmp.asImageBitmap(),
            sourceWidth = srcW.coerceAtLeast(bmp.width),
            sourceHeight = srcH.coerceAtLeast(bmp.height),
            hasGainmap = gainmap,
            isAnimated = animated,
        )
    }.getOrNull()

    private fun isAnimatedFile(file: File): Boolean = runCatching {
        val source = ImageDecoder.createSource(file)
        var animated = false
        ImageDecoder.decodeDrawable(source) { _, info, _ ->
            animated = info.isAnimated
        }
        animated
    }.getOrDefault(false)

    internal fun computeVideoPreviewSize(
        width: Int,
        height: Int,
        maxLongestPx: Int = 360,
    ): Pair<Int, Int> {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val longest = maxOf(safeW, safeH)
        val scale = (maxLongestPx.toFloat() / longest.toFloat()).coerceAtMost(1f)
        val outW = (safeW * scale).toInt().coerceAtLeast(1)
        val outH = (safeH * scale).toInt().coerceAtLeast(1)
        return outW to outH
    }

    internal fun shouldRecycleSourceBitmap(source: Any, preview: Any): Boolean = preview !== source

    private fun readVideoRotation(file: File): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun cacheKey(file: File): String = file.absolutePath
}

/**
 * Lightweight resume-position store for videos >= 2 minutes so users can resume long clips seamlessly.
 */
object VideoResumeStore {
    private const val PREF_NAME = "lily_video_resume"
    private const val MIN_VIDEO_DURATION_MS = 120_000L
    private const val MAX_ENTRIES = 60

    fun save(context: Context, path: String, positionMs: Long, durationMs: Long) {
        if (durationMs < MIN_VIDEO_DURATION_MS) return
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (positionMs < 5_000L || positionMs > durationMs - 6_000L) {
            editor.remove(path).apply()
            return
        }
        val all = prefs.all
        if (all.size >= MAX_ENTRIES && !all.containsKey(path)) {
            val oldest = all.entries.minByOrNull {
                (it.value as? String)?.substringAfter('|')?.toLongOrNull() ?: 0L
            }?.key
            if (oldest != null) editor.remove(oldest)
        }
        editor.putString(path, "$positionMs|${System.currentTimeMillis()}").apply()
    }

    fun load(context: Context, path: String): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(path, null) ?: return 0L
        return raw.substringBefore('|').toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    }
}
