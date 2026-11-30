package com.lilystation.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lilystation.app.engine.MediaItemRecord
import com.lilystation.app.preview.GalleryMediaItem
import com.lilystation.core.designsystem.component.EmptyStateCard
import com.lilystation.core.designsystem.component.FileGridTile
import com.lilystation.core.designsystem.component.FileListRow
import com.lilystation.core.designsystem.component.IconFilterChip
import com.lilystation.core.designsystem.component.SelectionActionBar
import com.lilystation.core.designsystem.theme.LilyMotion
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.MediaPlatform
import com.lilystation.core.model.ParsedMediaItem
import com.lilystation.core.model.StorageScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
private data class MediaDisplayItem(
    val path: String,
    val fileName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val durationMs: Long,
    val category: FileCategory,
    val contentUri: Uri?,
    val mediaInfo: ParsedMediaItem?,
)

private enum class MediaSortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    LARGEST("Largest"),
    NAME_ASC("Name A-Z"),
}

private enum class MediaLayoutMode(val columns: Int, val shortLabel: String) {
    GRID_2(2, "2x"),
    GRID_3(3, "3x"),
    GRID_4(4, "4x"),
    LIST(0, "List"),
}

@Immutable
private data class MediaAlbumBucket(
    val folderPath: String,
    val folderName: String,
    val coverItem: MediaDisplayItem,
    val count: Int,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaScreen(
    hasStorageAccess: Boolean,
    mediaStoreItems: List<MediaItemRecord>,
    scanResult: StorageScanResult?,
    selectedCategory: FileCategory?,
    onSelectCategory: (FileCategory?) -> Unit,
    onRequestPermission: () -> Unit,
    onPreviewFile: (File) -> Unit,
    onOpenGallery: (List<GalleryMediaItem>, Int) -> Unit,
    onShowDetails: (File) -> Unit,
    onPlayAudioQueue: (File, List<File>) -> Unit = { _, _ -> },
    onCopyFiles: (List<File>) -> Unit = {},
    onMoveFiles: (List<File>) -> Unit = {},
    onCompressFiles: (List<File>) -> Unit = {},
    onBatchRenameFiles: (List<File>) -> Unit = {},
    onShareFiles: (List<File>) -> Unit = {},
    onDeleteFiles: (List<File>) -> Unit = {},
    bottomBarPadding: Dp = 0.dp,
) {
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf<MediaPlatform?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var sortOrder by remember { mutableStateOf(MediaSortOrder.NEWEST) }
    var layoutMode by remember { mutableStateOf(MediaLayoutMode.GRID_3) }
    var filterSheetOpen by remember { mutableStateOf(false) }
    var albumsMode by remember { mutableStateOf(false) }
    var selectedAlbumPath by remember { mutableStateOf<String?>(null) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }

    val selectionMode = selectedPaths.isNotEmpty()
    BackHandler(enabled = selectionMode || selectedAlbumPath != null || albumsMode) {
        when {
            selectionMode -> selectedPaths = emptySet()
            selectedAlbumPath != null -> selectedAlbumPath = null
            albumsMode -> albumsMode = false
        }
    }

    val toggleSelection: (String) -> Unit = { path ->
        selectedPaths = if (path in selectedPaths) selectedPaths - path else selectedPaths + path
    }

    LaunchedEffect(searchQuery) {
        delay(180L)
        debouncedQuery = searchQuery
    }

    val mergedItems = remember(mediaStoreItems, scanResult) {
        if (mediaStoreItems.isNotEmpty()) {
            mediaStoreItems.map { rec ->
                MediaDisplayItem(
                    path = rec.path,
                    fileName = rec.displayName,
                    sizeBytes = rec.sizeBytes,
                    lastModifiedMs = rec.lastModifiedMs,
                    durationMs = rec.durationMs,
                    category = rec.category,
                    contentUri = rec.contentUri,
                    mediaInfo = rec.mediaInfo,
                )
            }
        } else {
            val visual = scanResult?.mediaFiles.orEmpty()
            val audio = scanResult?.audioFiles.orEmpty()
            (visual + audio).distinctBy { it.path }.map { df ->
                MediaDisplayItem(
                    path = df.path,
                    fileName = df.fileName,
                    sizeBytes = df.sizeBytes,
                    lastModifiedMs = df.lastModifiedMs,
                    durationMs = 0L,
                    category = df.category,
                    contentUri = null,
                    mediaInfo = df.mediaInfo,
                )
            }
        }
    }

    val visualItems = remember(mergedItems) {
        mergedItems.filter { it.category == FileCategory.VIDEOS || it.category == FileCategory.IMAGES }
    }
    val videoCount = remember(mergedItems) { mergedItems.count { it.category == FileCategory.VIDEOS } }
    val imageCount = remember(mergedItems) { mergedItems.count { it.category == FileCategory.IMAGES } }
    val audioCount = remember(mergedItems) { mergedItems.count { it.category == FileCategory.AUDIO } }

    val categoryFiltered = remember(mergedItems, visualItems, selectedCategory) {
        when (selectedCategory) {
            FileCategory.VIDEOS -> mergedItems.filter { it.category == FileCategory.VIDEOS }
            FileCategory.IMAGES -> mergedItems.filter { it.category == FileCategory.IMAGES }
            FileCategory.AUDIO -> mergedItems.filter { it.category == FileCategory.AUDIO }
            else -> visualItems
        }
    }

    val platformCounts = remember(visualItems) {
        val counts = mutableMapOf<MediaPlatform, Int>()
        visualItems.forEach { item ->
            item.mediaInfo?.platform?.let { p ->
                counts[p] = (counts[p] ?: 0) + 1
            }
        }
        counts
    }
    val discoveredPlatforms = remember(platformCounts) {
        MediaPlatform.entries.filter { (platformCounts[it] ?: 0) > 0 }
    }
    val discoveredTags = remember(categoryFiltered) {
        val tags = linkedSetOf<String>()
        categoryFiltered.forEach { file ->
            file.mediaInfo?.creator?.let { tags.add("@$it") }
            file.mediaInfo?.tags?.forEach { tags.add(it) }
        }
        tags.take(18)
    }

    // Background debounced filtering & sorting for smooth performance across 12,000+ files
    val filteredMedia by produceState(
        initialValue = categoryFiltered,
        categoryFiltered,
        debouncedQuery,
        selectedPlatform,
        selectedTag,
        sortOrder,
        selectedAlbumPath,
    ) {
        value = withContext(Dispatchers.Default) {
            val base = categoryFiltered.filter { item ->
                val matchesAlbum = selectedAlbumPath == null ||
                    File(item.path).parentFile?.absolutePath == selectedAlbumPath
                val matchesPlatform = selectedPlatform == null || item.mediaInfo?.platform == selectedPlatform
                val matchesTag = selectedTag == null ||
                    (selectedTag!!.startsWith("@") && item.mediaInfo?.creator == selectedTag!!.drop(1)) ||
                    (item.mediaInfo?.tags?.contains(selectedTag) == true)
                val matchesQuery = debouncedQuery.isBlank() ||
                    item.fileName.contains(debouncedQuery, ignoreCase = true) ||
                    (item.mediaInfo?.creator?.contains(debouncedQuery, ignoreCase = true) == true)
                matchesAlbum && matchesPlatform && matchesTag && matchesQuery
            }
            when (sortOrder) {
                MediaSortOrder.NEWEST -> base.sortedByDescending { it.lastModifiedMs }
                MediaSortOrder.OLDEST -> base.sortedBy { it.lastModifiedMs }
                MediaSortOrder.LARGEST -> base.sortedByDescending { it.sizeBytes }
                MediaSortOrder.NAME_ASC -> base.sortedBy { it.fileName.lowercase(Locale.ROOT) }
            }
        }
    }

    var mediaAlbums by remember { mutableStateOf<List<MediaAlbumBucket>>(emptyList()) }
    LaunchedEffect(visualItems) {
        mediaAlbums = withContext(Dispatchers.Default) {
            visualItems
                .groupBy { File(it.path).parentFile?.absolutePath ?: "" }
                .entries
                .filter { it.key.isNotEmpty() }
                .map { (folderPath, items) ->
                    val sorted = items.sortedByDescending { it.lastModifiedMs }
                    MediaAlbumBucket(
                        folderPath = folderPath,
                        folderName = File(folderPath).name.ifEmpty { "Internal" },
                        coverItem = sorted.first(),
                        count = items.size,
                    )
                }
                .sortedByDescending { it.count }
        }
    }

    val filteredVisualGallery = remember(filteredMedia) {
        filteredMedia.filter { it.category == FileCategory.IMAGES || it.category == FileCategory.VIDEOS }.map {
            GalleryMediaItem(
                file = File(it.path),
                lastModifiedMs = it.lastModifiedMs,
                sizeBytes = it.sizeBytes,
                durationMs = it.durationMs,
                contentUri = it.contentUri,
            )
        }
    }

    val audioQueue = remember(filteredMedia) {
        filteredMedia.filter { it.category == FileCategory.AUDIO }.map { File(it.path) }
    }

    val openItem: (MediaDisplayItem) -> Unit = { item ->
        if (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS) {
            val idx = filteredVisualGallery.indexOfFirst { it.file.absolutePath == File(item.path).absolutePath }
            if (idx >= 0) {
                onOpenGallery(filteredVisualGallery, idx)
            } else {
                onPreviewFile(File(item.path))
            }
        } else if (item.category == FileCategory.AUDIO) {
            onPlayAudioQueue(File(item.path), audioQueue)
        } else {
            onPreviewFile(File(item.path))
        }
    }

    val activeFilterCount = listOfNotNull(
        selectedPlatform,
        selectedTag,
        sortOrder.takeIf { it != MediaSortOrder.NEWEST },
    ).size

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val isGrid = layoutMode != MediaLayoutMode.LIST
    val firstVisibleIdx by remember(isGrid) {
        derivedStateOf {
            if (isGrid) gridState.firstVisibleItemIndex else listState.firstVisibleItemIndex
        }
    }
    val showJumpToTop by remember {
        derivedStateOf { firstVisibleIdx > 18 }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Bar 1: Search Pill + Filter Sheet Trigger + Grid Density Cycle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search files, creators, #tags...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(22.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Filter & Sort sheet button with active badge
            Surface(
                onClick = { filterSheetOpen = true },
                color = if (activeFilterCount > 0) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (activeFilterCount > 0) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                shape = CircleShape,
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (activeFilterCount > 0) 12.dp else 10.dp,
                        vertical = 10.dp,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Filters & sort",
                        modifier = Modifier.size(20.dp),
                    )
                    if (activeFilterCount > 0) {
                        Text(
                            text = activeFilterCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Layout density cycler: 2x -> 3x -> 4x -> List
            Surface(
                onClick = {
                    val entries = MediaLayoutMode.entries
                    layoutMode = entries[(layoutMode.ordinal + 1) % entries.size]
                },
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (isGrid) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                        contentDescription = "Cycle layout density",
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = layoutMode.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Bar 2: Single compact row for Category Chips + Albums + active filter removable pills
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconFilterChip(
                label = "All (${formatCompactCount(visualItems.size)})",
                icon = Icons.Rounded.PermMedia,
                selected = selectedCategory == null && !albumsMode,
                onClick = {
                    albumsMode = false
                    selectedAlbumPath = null
                    onSelectCategory(null)
                },
            )
            IconFilterChip(
                label = "Albums (${mediaAlbums.size})",
                icon = Icons.Rounded.Folder,
                selected = albumsMode,
                onClick = {
                    if (albumsMode) {
                        albumsMode = false
                        selectedAlbumPath = null
                    } else {
                        albumsMode = true
                        selectedAlbumPath = null
                        onSelectCategory(null)
                    }
                },
            )
            IconFilterChip(
                label = "Videos (${formatCompactCount(videoCount)})",
                icon = Icons.Rounded.VideoLibrary,
                selected = selectedCategory == FileCategory.VIDEOS && !albumsMode,
                onClick = {
                    albumsMode = false
                    selectedAlbumPath = null
                    onSelectCategory(if (selectedCategory == FileCategory.VIDEOS) null else FileCategory.VIDEOS)
                },
            )
            IconFilterChip(
                label = "Images (${formatCompactCount(imageCount)})",
                icon = Icons.Rounded.Image,
                selected = selectedCategory == FileCategory.IMAGES && !albumsMode,
                onClick = {
                    albumsMode = false
                    selectedAlbumPath = null
                    onSelectCategory(if (selectedCategory == FileCategory.IMAGES) null else FileCategory.IMAGES)
                },
            )
            IconFilterChip(
                label = "Audio (${formatCompactCount(audioCount)})",
                icon = Icons.Rounded.AudioFile,
                selected = selectedCategory == FileCategory.AUDIO && !albumsMode,
                onClick = {
                    albumsMode = false
                    selectedAlbumPath = null
                    onSelectCategory(if (selectedCategory == FileCategory.AUDIO) null else FileCategory.AUDIO)
                },
            )

            selectedPlatform?.let { platform ->
                ActiveRemovableChip(
                    label = platform.displayName,
                    onRemove = { selectedPlatform = null },
                )
            }
            selectedTag?.let { tag ->
                ActiveRemovableChip(
                    label = tag,
                    onRemove = { selectedTag = null },
                )
            }
            if (sortOrder != MediaSortOrder.NEWEST) {
                ActiveRemovableChip(
                    label = sortOrder.label,
                    onRemove = { sortOrder = MediaSortOrder.NEWEST },
                )
            }
            if (selectionMode && filteredMedia.isNotEmpty()) {
                IconFilterChip(
                    label = if (selectedPaths.size == filteredMedia.size) "Unselect All" else "Select All",
                    icon = Icons.Rounded.SelectAll,
                    selected = selectedPaths.size == filteredMedia.size,
                    onClick = {
                        selectedPaths = if (selectedPaths.size == filteredMedia.size) {
                            emptySet()
                        } else {
                            filteredMedia.map { it.path }.toSet()
                        }
                    },
                )
            }
        }

        // Multi-select action bar (Copy / Move -> Files clipboard, Batch Rename, Compress, Share, Delete/Trash)
        val selectedFiles = remember(filteredMedia, selectedPaths) {
            filteredMedia.filter { it.path in selectedPaths }.map { File(it.path) }.filter { it.exists() }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = selectionMode,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            SelectionActionBar(
                selectedCount = selectedPaths.size,
                onClear = { selectedPaths = emptySet() },
                onCopy = {
                    if (selectedFiles.isNotEmpty()) {
                        selectedPaths = emptySet()
                        onCopyFiles(selectedFiles)
                    }
                },
                onMove = {
                    if (selectedFiles.isNotEmpty()) {
                        selectedPaths = emptySet()
                        onMoveFiles(selectedFiles)
                    }
                },
                onBatchRename = {
                    if (selectedFiles.isNotEmpty()) {
                        onBatchRenameFiles(selectedFiles)
                    }
                },
                onCompress = {
                    if (selectedFiles.isNotEmpty()) {
                        onCompressFiles(selectedFiles)
                    }
                },
                onShare = {
                    if (selectedFiles.isNotEmpty()) {
                        onShareFiles(selectedFiles)
                    }
                },
                onDelete = {
                    if (selectedFiles.isNotEmpty()) {
                        selectedPaths = emptySet()
                        onDeleteFiles(selectedFiles)
                    }
                },
            )
        }

        if (!hasStorageAccess) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyStateCard(
                    icon = Icons.Rounded.PermMedia,
                    title = "Media Hub locked",
                    subtitle = "Grant storage access to browse videos, images, audio, and creator tags.",
                    actionLabel = "Grant Storage Access",
                    onAction = onRequestPermission,
                )
            }
        } else if (albumsMode && selectedAlbumPath == null) {
            if (mediaAlbums.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Folder,
                        title = "No albums discovered",
                        subtitle = "Visual folders with photos or videos will appear here.",
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 18.dp + bottomBarPadding),
                ) {
                    items(
                        items = mediaAlbums,
                        key = { it.folderPath },
                        contentType = { "album" },
                    ) { album ->
                        val coverFile = remember(album.coverItem.path) { File(album.coverItem.path) }
                        val thumb = thumbnailSlotFor(
                            file = coverFile,
                            lastModifiedMs = album.coverItem.lastModifiedMs,
                            targetPx = 320,
                            contentUri = album.coverItem.contentUri,
                        )
                        Surface(
                            onClick = { selectedAlbumPath = album.folderPath },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.25f)
                                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (thumb != null) {
                                        thumb()
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp),
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp),
                                    ) {
                                        Text(
                                            text = "${album.count}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        text = album.folderName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${album.count} items",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            selectedAlbumPath?.let { albumPath ->
                Surface(
                    onClick = { selectedAlbumPath = null },
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Albums",
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${File(albumPath).name} · ${filteredMedia.size} items",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (filteredMedia.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyStateCard(
                    icon = Icons.Rounded.PermMedia,
                    title = "No media matched",
                    subtitle = "Adjust your search or filter sheet to view indexed media.",
                    actionLabel = if (selectedPlatform != null || selectedTag != null || searchQuery.isNotEmpty() || selectedCategory != null) {
                        "Reset Filters"
                    } else {
                        null
                    },
                    onAction = {
                        selectedPlatform = null
                        selectedTag = null
                        searchQuery = ""
                        sortOrder = MediaSortOrder.NEWEST
                        selectedAlbumPath = null
                        albumsMode = false
                        onSelectCategory(null)
                    },
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isGrid) {
                    val cols = layoutMode.columns.coerceAtLeast(2)
                    val compactTile = cols >= 3
                    val thumbPx = when (cols) {
                        4 -> 180
                        3 -> 220
                        else -> 280
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(if (compactTile) 6.dp else 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (compactTile) 6.dp else 10.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 18.dp + bottomBarPadding),
                    ) {
                        items(
                            items = filteredMedia,
                            key = { it.path },
                            contentType = { it.category },
                        ) { item ->
                            val file = remember(item.path) { File(item.path) }
                            val colorScheme = MaterialTheme.colorScheme
                            val creatorPrefix = item.mediaInfo?.creator?.let { "@$it • " } ?: ""
                            val durationBadge = if (item.category == FileCategory.VIDEOS && item.durationMs > 0L) {
                                formatDuration(item.durationMs)
                            } else {
                                null
                            }
                            val isSelected = item.path in selectedPaths
                            FileGridTile(
                                title = item.fileName,
                                meta = "$creatorPrefix${formatBytes(item.sizeBytes)}",
                                icon = categoryIcon(item.category),
                                iconTint = categoryTint(item.category, colorScheme),
                                thumbnail = thumbnailSlotFor(
                                    file = file,
                                    lastModifiedMs = item.lastModifiedMs,
                                    targetPx = thumbPx,
                                    contentUri = item.contentUri,
                                ),
                                durationBadge = durationBadge,
                                selected = isSelected,
                                selectionMode = selectionMode,
                                compact = compactTile,
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    if (selectionMode) {
                                        toggleSelection(item.path)
                                    } else {
                                        openItem(item)
                                    }
                                },
                                onLongClick = { toggleSelection(item.path) },
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 18.dp + bottomBarPadding),
                    ) {
                        items(
                            items = filteredMedia,
                            key = { it.path },
                            contentType = { it.category },
                        ) { item ->
                            val file = remember(item.path) { File(item.path) }
                            val colorScheme = MaterialTheme.colorScheme
                            val platformPart = item.mediaInfo?.platform?.displayName ?: item.category.label
                            val creatorPart = item.mediaInfo?.creator?.let { " • @$it" } ?: ""
                            val durPart = if (item.durationMs > 0L) " • ${formatDuration(item.durationMs)}" else ""
                            val isSelected = item.path in selectedPaths
                            FileListRow(
                                title = item.fileName,
                                subtitle = "$platformPart$creatorPart$durPart • ${formatCompactDate(item.lastModifiedMs)}",
                                trailingMeta = formatBytes(item.sizeBytes),
                                icon = categoryIcon(item.category),
                                iconTint = categoryTint(item.category, colorScheme),
                                thumbnail = thumbnailSlotFor(
                                    file = file,
                                    lastModifiedMs = item.lastModifiedMs,
                                    targetPx = 144,
                                    contentUri = item.contentUri,
                                ),
                                selected = isSelected,
                                selectionMode = selectionMode,
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    if (selectionMode) {
                                        toggleSelection(item.path)
                                    } else {
                                        openItem(item)
                                    }
                                },
                                onLongClick = { toggleSelection(item.path) },
                                onMoreClick = { onShowDetails(file) },
                            )
                        }
                    }
                }

                // Draggable Fast-Scroll Rail with Month/Year Bubble for large collections
                if (filteredMedia.size > 40) {
                    MediaFastScrollRail(
                        totalItems = filteredMedia.size,
                        currentFirstIndex = firstVisibleIdx,
                        labelForIndex = { idx ->
                            val item = filteredMedia.getOrNull(idx)
                            if (item != null && item.lastModifiedMs > 0L) {
                                formatMonthYear(item.lastModifiedMs)
                            } else {
                                "#${idx + 1}"
                            }
                        },
                        onScrubIndex = { idx ->
                            scope.launch {
                                if (isGrid) {
                                    gridState.scrollToItem(idx)
                                } else {
                                    listState.scrollToItem(idx)
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(top = 8.dp, bottom = bottomBarPadding + 58.dp),
                    )
                }

                // Floating Jump-to-Top button
                androidx.compose.animation.AnimatedVisibility(
                    visible = showJumpToTop,
                    enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring),
                    exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.EffectsSpring),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = bottomBarPadding + 12.dp),
                ) {
                    Surface(
                        onClick = {
                            scope.launch {
                                if (isGrid) {
                                    gridState.animateScrollToItem(0)
                                } else {
                                    listState.animateScrollToItem(0)
                                }
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Jump to top",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
        }
    }

    // Filter & Sort Bottom Sheet
    if (filterSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { filterSheetOpen = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Media Filters & Sort",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (activeFilterCount > 0) {
                        OutlinedButton(
                            onClick = {
                                selectedPlatform = null
                                selectedTag = null
                                sortOrder = MediaSortOrder.NEWEST
                            },
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset")
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sort By",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MediaSortOrder.entries.forEach { order ->
                            FilterChip(
                                selected = sortOrder == order,
                                onClick = { sortOrder = order },
                                label = { Text(order.label) },
                                shape = CircleShape,
                            )
                        }
                    }
                }

                if (discoveredPlatforms.isNotEmpty() && selectedCategory != FileCategory.AUDIO) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Platform Source",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconFilterChip(
                                label = "All Platforms",
                                icon = Icons.Rounded.PermMedia,
                                selected = selectedPlatform == null,
                                onClick = { selectedPlatform = null },
                            )
                            discoveredPlatforms.forEach { platform ->
                                val count = platformCounts[platform] ?: 0
                                IconFilterChip(
                                    label = "${platform.displayName} (${formatCompactCount(count)})",
                                    icon = if (platform == MediaPlatform.SCREENSHOTS) {
                                        Icons.Rounded.PhotoCamera
                                    } else {
                                        Icons.Rounded.PlayCircle
                                    },
                                    selected = selectedPlatform == platform,
                                    onClick = {
                                        selectedPlatform = if (selectedPlatform == platform) null else platform
                                    },
                                )
                            }
                        }
                    }
                }

                if (discoveredTags.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Creators & Tags",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            discoveredTags.forEach { tag ->
                                FilterChip(
                                    selected = selectedTag == tag,
                                    onClick = { selectedTag = if (selectedTag == tag) null else tag },
                                    label = { Text(tag, maxLines = 1) },
                                    shape = CircleShape,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ActiveRemovableChip(
    label: String,
    onRemove: () -> Unit,
) {
    Surface(
        onClick = onRemove,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove $label",
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun MediaFastScrollRail(
    totalItems: Int,
    currentFirstIndex: Int,
    labelForIndex: (Int) -> String,
    onScrubIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var railHeightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val activeFraction = if (isDragging) {
        dragFraction
    } else {
        (currentFirstIndex.toFloat() / (totalItems - 1).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }
    val thumbIndex = (activeFraction * (totalItems - 1).coerceAtLeast(0)).roundToInt()
        .coerceIn(0, (totalItems - 1).coerceAtLeast(0))
    val thumbOffsetPx = (activeFraction * (railHeightPx - 80).coerceAtLeast(1)).roundToInt()

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(34.dp)
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(totalItems) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    fun updateAtY(y: Float) {
                        val frac = (y / railHeightPx.toFloat()).coerceIn(0f, 1f)
                        dragFraction = frac
                        val idx = (frac * (totalItems - 1).coerceAtLeast(0)).roundToInt()
                            .coerceIn(0, (totalItems - 1).coerceAtLeast(0))
                        onScrubIndex(idx)
                    }
                    updateAtY(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        updateAtY(change.position.y)
                    }
                    isDragging = false
                }
            },
        contentAlignment = Alignment.TopEnd,
    ) {
        // Floating Month/Year bubble while scrubbing
        androidx.compose.animation.AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.EffectsSpring),
            modifier = Modifier
                .offset(x = (-38).dp)
                .offset { IntOffset(0, (thumbOffsetPx - 4).coerceAtLeast(0)) },
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.90f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp,
            ) {
                Text(
                    text = labelForIndex(thumbIndex),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Thumb capsule handle
        Box(
            modifier = Modifier
                .offset { IntOffset(0, thumbOffsetPx.coerceAtLeast(0)) }
                .padding(end = 2.dp)
                .size(width = if (isDragging) 12.dp else 6.dp, height = 38.dp)
                .background(
                    color = if (isDragging) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
                    },
                    shape = CircleShape,
                ),
        )
    }
}

private fun formatCompactCount(count: Int): String = when {
    count >= 100_000 -> "${count / 1000}k"
    count >= 1_000 -> String.format(Locale.US, "%.1fk", count / 1000f)
    else -> count.toString()
}

private fun formatMonthYear(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("MMM yyyy", Locale.US).format(Date(ms))
}
