package com.lilystation.app.ui

import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lilystation.app.preview.ThumbnailCache
import com.lilystation.core.model.FileCategory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceStorageStats(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
)

fun readDeviceStorageStats(
    targetDir: File = Environment.getExternalStorageDirectory(),
): DeviceStorageStats = runCatching {
    val stat = StatFs(targetDir.absolutePath)
    val total = stat.totalBytes.coerceAtLeast(0L)
    val free = stat.availableBytes.coerceAtLeast(0L)
    val used = (total - free).coerceAtLeast(0L)
    DeviceStorageStats(
        totalBytes = total,
        freeBytes = free,
        usedBytes = used,
    )
}.getOrDefault(DeviceStorageStats(totalBytes = 0L, freeBytes = 0L, usedBytes = 0L))

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatDateTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Unknown"
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMs))
}

fun formatCompactDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val formatter = SimpleDateFormat("dd MMM yy", Locale.getDefault())
    return formatter.format(Date(epochMs))
}

fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return ""
    val totalSec = durationMs / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun buildBreadcrumbSegments(currentDir: File, rootDir: File): List<Pair<String, String>> {
    val rootPath = rootDir.absolutePath.trimEnd(File.separatorChar)
    val currentPath = currentDir.absolutePath.trimEnd(File.separatorChar)
    val segments = mutableListOf("Internal" to rootPath)
    if (currentPath == rootPath) return segments

    if (currentPath.startsWith("$rootPath${File.separator}")) {
        val relative = currentPath.removePrefix("$rootPath${File.separator}")
        var accum = rootPath
        for (part in relative.split(File.separatorChar).filter { it.isNotEmpty() }) {
            accum = "$accum${File.separator}$part"
            segments += part to accum
        }
        return segments
    }

    val fallbackParts = currentPath.split(File.separatorChar).filter { it.isNotEmpty() }
    var accum = ""
    return fallbackParts.map { part ->
        accum = "$accum${File.separator}$part"
        part to accum
    }.ifEmpty { listOf("/" to File.separator) }
}

fun categoryIcon(category: FileCategory, isDirectory: Boolean = false): ImageVector {
    if (isDirectory) return Icons.Rounded.Folder
    return when (category) {
        FileCategory.VIDEOS -> Icons.Rounded.VideoLibrary
        FileCategory.IMAGES -> Icons.Rounded.Image
        FileCategory.AUDIO -> Icons.Rounded.AudioFile
        FileCategory.DOCUMENTS -> Icons.Rounded.Description
        FileCategory.ARCHIVES -> Icons.Rounded.FolderZip
        FileCategory.APKS -> Icons.Rounded.Android
        FileCategory.OTHER -> Icons.Rounded.InsertDriveFile
    }
}

fun categoryTint(
    category: FileCategory,
    colorScheme: ColorScheme,
    isDirectory: Boolean = false,
): Color {
    if (isDirectory) return colorScheme.primary
    return when (category) {
        FileCategory.VIDEOS -> colorScheme.primary
        FileCategory.IMAGES -> colorScheme.secondary
        FileCategory.AUDIO -> colorScheme.tertiary
        FileCategory.DOCUMENTS -> colorScheme.primary
        FileCategory.ARCHIVES -> colorScheme.tertiary
        FileCategory.APKS -> colorScheme.secondary
        FileCategory.OTHER -> colorScheme.onSurfaceVariant
    }
}

fun isExtractableArchiveName(fileName: String): Boolean {
    val lower = fileName.lowercase(Locale.ROOT)
    return lower.endsWith(".zip") ||
        lower.endsWith(".7z") ||
        lower.endsWith(".tar.zst") ||
        lower.endsWith(".tar.xz") ||
        lower.endsWith(".tar.gz") ||
        lower.endsWith(".tgz") ||
        lower.endsWith(".tar")
}

fun isThumbnailSupportedName(fileName: String, category: FileCategory): Boolean {
    if (category == FileCategory.IMAGES || category == FileCategory.VIDEOS || category == FileCategory.APKS) {
        return true
    }
    return fileName.lowercase(Locale.ROOT).endsWith(".pdf")
}

@Composable
fun rememberAsyncThumbnail(
    file: File,
    lastModifiedMs: Long,
    targetPx: Int = 192,
    contentUri: Uri? = null,
): ImageBitmap? {
    val context = LocalContext.current
    val path = file.absolutePath
    val thumbEligible = remember(file.name) { ThumbnailCache.isThumbnailable(file) }
    val cached = remember(path, lastModifiedMs, targetPx) {
        if (thumbEligible) ThumbnailCache.peek(path, lastModifiedMs, targetPx) else null
    }
    var bitmap by remember(path, lastModifiedMs, targetPx) {
        mutableStateOf(cached)
    }
    LaunchedEffect(path, lastModifiedMs, targetPx, contentUri) {
        if (bitmap == null && thumbEligible) {
            bitmap = ThumbnailCache.loadThumbnail(
                context = context,
                file = file,
                lastModifiedMs = lastModifiedMs,
                targetPx = targetPx,
                contentUri = contentUri,
            )
        }
    }
    return bitmap
}

@Composable
fun thumbnailSlotFor(
    file: File,
    lastModifiedMs: Long,
    targetPx: Int = 192,
    contentUri: Uri? = null,
): (@Composable () -> Unit)? {
    val bitmap = rememberAsyncThumbnail(
        file = file,
        lastModifiedMs = lastModifiedMs,
        targetPx = targetPx,
        contentUri = contentUri,
    ) ?: return null
    return {
        Image(
            bitmap = bitmap,
            contentDescription = file.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun StorageAccessBannerCard(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Storage Access",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "Allow full storage access to browse and manage files",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
            FilledTonalButton(onClick = onRequestPermission) {
                Text("Allow")
            }
        }
    }
}
