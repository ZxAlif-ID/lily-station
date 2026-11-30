package com.lilystation.app.engine

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import com.lilystation.app.preview.ThumbnailCache
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.MediaFilenameParser
import com.lilystation.core.model.ParsedMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
data class MediaItemRecord(
    val id: Long,
    val contentUri: Uri,
    val path: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bucketName: String,
    val category: FileCategory,
    val mimeType: String,
    val mediaInfo: ParsedMediaItem?,
)

/**
 * Queries Android's indexed MediaStore database on [Dispatchers.IO] for near-instant
 * photo, video, and audio discovery without scanning every directory manually.
 */
object MediaStoreRepository {

    suspend fun queryAllMedia(
        context: Context,
        enableEnrichment: Boolean = true,
    ): List<MediaItemRecord> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val uriIndex = HashMap<String, Uri>(1024)
        val combined = ArrayList<MediaItemRecord>(512)

        queryCollection(
            context = appContext,
            collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            category = FileCategory.IMAGES,
            hasDuration = false,
            hasDimensions = true,
            enableEnrichment = enableEnrichment,
            outList = combined,
            uriIndex = uriIndex,
        )
        queryCollection(
            context = appContext,
            collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            category = FileCategory.VIDEOS,
            hasDuration = true,
            hasDimensions = true,
            enableEnrichment = enableEnrichment,
            outList = combined,
            uriIndex = uriIndex,
        )
        queryCollection(
            context = appContext,
            collectionUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            category = FileCategory.AUDIO,
            hasDuration = true,
            hasDimensions = false,
            enableEnrichment = false,
            outList = combined,
            uriIndex = uriIndex,
        )

        if (uriIndex.isNotEmpty()) {
            ThumbnailCache.registerMediaStoreUris(uriIndex)
        }
        combined.sortByDescending { it.lastModifiedMs }
        combined
    }

    @Suppress("DEPRECATION")
    private fun queryCollection(
        context: Context,
        collectionUri: Uri,
        category: FileCategory,
        hasDuration: Boolean,
        hasDimensions: Boolean,
        enableEnrichment: Boolean,
        outList: MutableList<MediaItemRecord>,
        uriIndex: MutableMap<String, Uri>,
    ) {
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.DATA)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            if (hasDuration) add(MediaStore.MediaColumns.DURATION)
            if (hasDimensions) {
                add(MediaStore.MediaColumns.WIDTH)
                add(MediaStore.MediaColumns.HEIGHT)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collectionUri,
                projection,
                "${MediaStore.MediaColumns.SIZE} > 0",
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modifiedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val durationCol = if (hasDuration) cursor.getColumnIndex(MediaStore.MediaColumns.DURATION) else -1
                val widthCol = if (hasDimensions) cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH) else -1
                val heightCol = if (hasDimensions) cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT) else -1

                while (cursor.moveToNext()) {
                    if (idCol < 0 || dataCol < 0) continue
                    val id = cursor.getLong(idCol)
                    val rawPath = cursor.getString(dataCol) ?: continue
                    if (rawPath.isBlank()) continue
                    val normPath = rawPath.replace('\\', '/')
                    val name = if (nameCol >= 0) {
                        cursor.getString(nameCol).orEmpty().ifBlank { normPath.substringAfterLast('/') }
                    } else {
                        normPath.substringAfterLast('/')
                    }
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val modifiedMs = if (modifiedCol >= 0) {
                        cursor.getLong(modifiedCol).coerceAtLeast(0L) * 1000L
                    } else {
                        0L
                    }
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else "*/*"
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                    val width = if (widthCol >= 0) cursor.getInt(widthCol).coerceAtLeast(0) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol).coerceAtLeast(0) else 0

                    val contentUri = ContentUris.withAppendedId(collectionUri, id)
                    uriIndex[normPath] = contentUri
                    uriIndex[rawPath] = contentUri

                    val parsed = if (enableEnrichment && (category == FileCategory.IMAGES || category == FileCategory.VIDEOS)) {
                        MediaFilenameParser.parse(normPath)
                    } else {
                        null
                    }

                    outList += MediaItemRecord(
                        id = id,
                        contentUri = contentUri,
                        path = normPath,
                        displayName = name.ifBlank { File(normPath).name },
                        sizeBytes = sizeBytes,
                        lastModifiedMs = modifiedMs,
                        durationMs = durationMs,
                        width = width,
                        height = height,
                        bucketName = bucket,
                        category = category,
                        mimeType = mimeType,
                        mediaInfo = parsed,
                    )
                }
            }
        }
    }
}
