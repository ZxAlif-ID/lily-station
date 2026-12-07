package com.lilystation.app.preview

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lilystation.app.engine.ChecksumEngine
import com.lilystation.core.model.FileCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext

private const val AUTO_CHECKSUM_LIMIT_BYTES = 128L * 1024L * 1024L

private data class FileMetaSnapshot(
    val isDir: Boolean = false,
    val lengthBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val canRead: Boolean = false,
    val canWrite: Boolean = false,
)

private sealed interface HashState {
    data object Idle : HashState
    data object Running : HashState
    data class Done(val md5: String, val sha256: String) : HashState
    data class Failed(val reason: String) : HashState
}

/**
 * Bottom sheet with full metadata for a file or folder, async MD5 + SHA-256 and quick actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileDetailsSheet(
    file: File,
    onDismiss: () -> Unit,
    onPreview: (File) -> Unit = {},
    onRename: (File) -> Unit = {},
    onCompress: (File) -> Unit = {},
    onShare: (File) -> Unit = {},
    onDelete: (File) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val meta by produceState(initialValue = FileMetaSnapshot(), file.absolutePath) {
        value = withContext(Dispatchers.IO) {
            FileMetaSnapshot(
                isDir = file.isDirectory,
                lengthBytes = file.length().coerceAtLeast(0L),
                lastModifiedMs = file.lastModified(),
                canRead = file.canRead(),
                canWrite = file.canWrite(),
            )
        }
    }
    val isDir = meta.isDir
    val category = remember(file) { previewCategoryOf(file) }

    var folderBytes by remember(file) { mutableStateOf<Long?>(null) }
    var folderItems by remember(file) { mutableStateOf<Int?>(null) }
    var hashState by remember(file.absolutePath) {
        mutableStateOf<HashState>(HashState.Idle)
    }

    LaunchedEffect(file.absolutePath) {
        val dirCheck = withContext(Dispatchers.IO) { file.isDirectory }
        if (dirCheck) {
            withContext(Dispatchers.IO) {
                var bytes = 0L
                var items = 0
                val stack = ArrayDeque<File>()
                stack.add(file)
                while (stack.isNotEmpty() && coroutineContext.isActive && items < 500_000) {
                    val dir = stack.removeLast()
                    val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
                    for (child in children) {
                        items++
                        if (child.isDirectory) stack.add(child) else bytes += child.length()
                    }
                }
                folderBytes = bytes
                folderItems = items
            }
        }
    }

    suspend fun computeHashes() {
        hashState = HashState.Running
        hashState = withContext(Dispatchers.IO) {
            try {
                val results = listOf(
                    async { ChecksumEngine.md5(file) },
                    async { ChecksumEngine.sha256(file) },
                ).awaitAll()
                HashState.Done(md5 = results[0], sha256 = results[1])
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                HashState.Failed(t.message ?: "Unable to read file")
            }
        }
    }

    LaunchedEffect(file.absolutePath) {
        val shouldAutoHash = withContext(Dispatchers.IO) {
            file.isFile && file.length() <= AUTO_CHECKSUM_LIMIT_BYTES
        }
        if (shouldAutoHash) computeHashes()
    }

    val dismissThen: (() -> Unit) -> Unit = { action ->
        scope.launch {
            sheetState.hide()
            onDismiss()
            action()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDir) Icons.Rounded.Folder else previewCategoryIcon(category),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = file.name.ifEmpty { file.absolutePath },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isDir) "Folder" else category.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            HorizontalDivider()

            DetailRow("Path") {
                SelectionContainer {
                    Text(file.absolutePath, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (isDir) {
                DetailRow("Contents") {
                    val items = folderItems
                    if (items == null) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("$items items", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                DetailRow("Size") {
                    val bytes = folderBytes
                    if (bytes == null) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            "${previewFormatBytes(bytes)} (${"%,d".format(Locale.US, bytes)} bytes)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                val len = meta.lengthBytes
                DetailRow("Size") {
                    Text(
                        "${previewFormatBytes(len)} (${"%,d".format(Locale.US, len)} bytes)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            DetailRow("Modified") {
                Text(previewFormatDate(meta.lastModifiedMs), style = MaterialTheme.typography.bodyMedium)
            }
            DetailRow("Permissions") {
                val r = if (meta.canRead) "R" else "-"
                val w = if (meta.canWrite) "W" else "-"
                Text("$r / $w", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
            }

            if (!isDir) {
                HorizontalDivider()
                Text(
                    "Checksums",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                when (val state = hashState) {
                    HashState.Idle -> FilledTonalButton(onClick = { scope.launch { computeHashes() } }) {
                        Text("Compute MD5 + SHA-256")
                    }
                    HashState.Running -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Computing…", style = MaterialTheme.typography.bodyMedium)
                    }
                    is HashState.Failed -> Text(
                        state.reason,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    is HashState.Done -> {
                        HashRow("MD5", state.md5)
                        HashRow("SHA-256", state.sha256)
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                QuickAction(
                    label = "Preview",
                    icon = Icons.Rounded.Visibility,
                    enabled = !isDir,
                ) { dismissThen { onPreview(file) } }
                QuickAction("Rename", Icons.Rounded.DriveFileRenameOutline) {
                    dismissThen { onRename(file) }
                }
                QuickAction("Compress", Icons.Rounded.FolderZip) {
                    dismissThen { onCompress(file) }
                }
                QuickAction("Share", Icons.Rounded.Share, enabled = !isDir) {
                    dismissThen { onShare(file) }
                }
                QuickAction(
                    label = "Delete",
                    icon = Icons.Rounded.Delete,
                    tint = MaterialTheme.colorScheme.error,
                ) { dismissThen { onDelete(file) } }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun HashRow(label: String, value: String) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SelectionContainer {
                    Text(
                        value,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
            IconButton(onClick = {
                clipboard.setText(AnnotatedString(value))
                Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label")
            }
        }
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    val color = if (enabled) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp),
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(icon, contentDescription = label, tint = color)
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------- shared helpers

internal fun previewCategoryOf(file: File): FileCategory {
    val name = file.name.lowercase(Locale.ROOT)
    val ext = name.substringAfterLast('.', "")
    return when {
        ext in ThumbnailCache.videoExtensions -> FileCategory.VIDEOS
        ext in ThumbnailCache.imageExtensions || ext in setOf("svg", "tiff", "ico") -> FileCategory.IMAGES
        ext in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "amr", "mid") -> FileCategory.AUDIO
        ext == "apk" || ext == "apks" || ext == "xapk" -> FileCategory.APKS
        isArchiveFileName(name) || ext in setOf("zst", "xz", "gz", "bz2", "iso") -> FileCategory.ARCHIVES
        ext == "pdf" || ext in PREVIEW_TEXT_EXTENSIONS ||
            ext in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "epub", "rtf") -> FileCategory.DOCUMENTS
        else -> FileCategory.OTHER
    }
}

internal fun previewCategoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.VIDEOS -> Icons.Rounded.Videocam
    FileCategory.IMAGES -> Icons.Rounded.Image
    FileCategory.AUDIO -> Icons.Rounded.MusicNote
    FileCategory.DOCUMENTS -> Icons.Rounded.Description
    FileCategory.ARCHIVES -> Icons.Rounded.FolderZip
    FileCategory.APKS -> Icons.Rounded.Android
    FileCategory.OTHER -> Icons.Rounded.InsertDriveFile
}

internal fun previewFormatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = -1
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}

internal fun previewFormatDate(epochMs: Long): String =
    if (epochMs <= 0L) "Unknown"
    else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(Date(epochMs))

internal fun previewFormatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

internal val PREVIEW_TEXT_EXTENSIONS: Set<String> = setOf(
    "txt", "md", "markdown", "json", "xml", "csv", "tsv", "yaml", "yml", "log", "kt", "kts", "py",
    "js", "ts", "java", "html", "htm", "css", "ini", "conf", "cfg", "properties", "sh", "bat",
    "ps1", "toml", "gradle", "c", "cpp", "h", "hpp", "cs", "go", "rs", "sql", "rb", "php", "lua",
    "swift", "smali", "gitignore", "env", "srt", "vtt", "tex",
)

internal fun isArchiveFileName(lowerName: String): Boolean {
    val n = lowerName.lowercase(Locale.ROOT)
    return n.endsWith(".zip") || n.endsWith(".tar.zst") || n.endsWith(".tzst") ||
        n.endsWith(".7z") || n.endsWith(".tar.xz") || n.endsWith(".txz") ||
        n.endsWith(".tar.gz") || n.endsWith(".tgz") || n.endsWith(".tar") || n.endsWith(".rar")
}
