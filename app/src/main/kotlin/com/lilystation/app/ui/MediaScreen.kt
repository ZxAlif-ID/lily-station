package com.lilystation.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.lilystation.core.designsystem.component.EmptyStateCard
import com.lilystation.core.designsystem.component.FileGridTile
import com.lilystation.core.designsystem.component.FileListRow
import com.lilystation.core.designsystem.component.IconFilterChip
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.MediaPlatform
import com.lilystation.core.model.StorageScanResult
import java.io.File

@Composable
fun MediaScreen(
    hasStorageAccess: Boolean,
    scanResult: StorageScanResult?,
    selectedCategory: FileCategory?,
    onSelectCategory: (FileCategory?) -> Unit,
    onRequestPermission: () -> Unit,
    onPreviewFile: (File) -> Unit,
    onShowDetails: (File) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf<MediaPlatform?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var isGridView by remember { mutableStateOf(true) }

    val visualMedia = scanResult?.mediaFiles.orEmpty()
    val audioMedia = scanResult?.audioFiles.orEmpty()
    val allItems = remember(visualMedia, audioMedia, selectedCategory) {
        when (selectedCategory) {
            FileCategory.VIDEOS -> visualMedia.filter { it.category == FileCategory.VIDEOS }
            FileCategory.IMAGES -> visualMedia.filter { it.category == FileCategory.IMAGES }
            FileCategory.AUDIO -> audioMedia
            else -> visualMedia
        }
    }

    val discoveredPlatforms = remember(scanResult) {
        MediaPlatform.entries.filter { (scanResult?.platformCounts?.get(it) ?: 0) > 0 }
    }
    val discoveredTags = remember(allItems) {
        val tags = linkedSetOf<String>()
        allItems.forEach { file ->
            file.mediaInfo?.creator?.let { tags.add("@$it") }
            file.mediaInfo?.tags?.forEach { tags.add(it) }
        }
        tags.take(15)
    }

    val filteredMedia = remember(allItems, searchQuery, selectedPlatform, selectedTag) {
        allItems.filter { item ->
            val matchesPlatform = selectedPlatform == null || item.mediaInfo?.platform == selectedPlatform
            val matchesTag = selectedTag == null ||
                (selectedTag!!.startsWith("@") && item.mediaInfo?.creator == selectedTag!!.drop(1)) ||
                (item.mediaInfo?.tags?.contains(selectedTag) == true)
            val matchesQuery = searchQuery.isBlank() ||
                item.fileName.contains(searchQuery, ignoreCase = true) ||
                (item.mediaInfo?.creator?.contains(searchQuery, ignoreCase = true) == true)
            matchesPlatform && matchesTag && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Search + Grid/List Toggle Row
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

            Surface(
                onClick = { isGridView = !isGridView },
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (isGridView) "List view" else "Grid view",
                    modifier = Modifier.padding(10.dp).size(20.dp),
                )
            }
        }

        // Category Filter Row (All Media / Videos / Images / Audio)
        val counts = scanResult?.categoryCounts.orEmpty()
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconFilterChip(
                label = "All (${visualMedia.size})",
                icon = Icons.Rounded.PermMedia,
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
            )
            IconFilterChip(
                label = "Videos (${counts[FileCategory.VIDEOS] ?: 0})",
                icon = Icons.Rounded.VideoLibrary,
                selected = selectedCategory == FileCategory.VIDEOS,
                onClick = {
                    onSelectCategory(if (selectedCategory == FileCategory.VIDEOS) null else FileCategory.VIDEOS)
                },
            )
            IconFilterChip(
                label = "Images (${counts[FileCategory.IMAGES] ?: 0})",
                icon = Icons.Rounded.Image,
                selected = selectedCategory == FileCategory.IMAGES,
                onClick = {
                    onSelectCategory(if (selectedCategory == FileCategory.IMAGES) null else FileCategory.IMAGES)
                },
            )
            IconFilterChip(
                label = "Audio (${counts[FileCategory.AUDIO] ?: audioMedia.size})",
                icon = Icons.Rounded.AudioFile,
                selected = selectedCategory == FileCategory.AUDIO,
                onClick = {
                    onSelectCategory(if (selectedCategory == FileCategory.AUDIO) null else FileCategory.AUDIO)
                },
            )
        }

        // Platform Filter Row
        if (discoveredPlatforms.isNotEmpty() && selectedCategory != FileCategory.AUDIO) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconFilterChip(
                    label = "All Platforms",
                    icon = Icons.Rounded.PermMedia,
                    selected = selectedPlatform == null,
                    onClick = { selectedPlatform = null },
                )
                discoveredPlatforms.forEach { platform ->
                    val count = scanResult?.platformCounts?.get(platform) ?: 0
                    IconFilterChip(
                        label = "${platform.displayName} ($count)",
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

        // Creator & Tag Filter Row
        if (discoveredTags.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        } else if (filteredMedia.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyStateCard(
                    icon = Icons.Rounded.PermMedia,
                    title = "No media matched",
                    subtitle = "Adjust your search or filter chips to view indexed media.",
                    actionLabel = if (selectedPlatform != null || selectedTag != null || searchQuery.isNotEmpty() || selectedCategory != null) {
                        "Reset Filters"
                    } else {
                        null
                    },
                    onAction = {
                        selectedPlatform = null
                        selectedTag = null
                        searchQuery = ""
                        onSelectCategory(null)
                    },
                )
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                items(filteredMedia.take(150), key = { it.path }) { item ->
                    val file = remember(item.path) { File(item.path) }
                    val colorScheme = MaterialTheme.colorScheme
                    val creatorPrefix = item.mediaInfo?.creator?.let { "@$it • " } ?: ""
                    FileGridTile(
                        title = item.fileName,
                        meta = "$creatorPrefix${formatBytes(item.sizeBytes)}",
                        icon = categoryIcon(item.category),
                        iconTint = categoryTint(item.category, colorScheme),
                        thumbnail = thumbnailSlotFor(file, targetPx = 280),
                        onClick = { onPreviewFile(file) },
                        onLongClick = { onShowDetails(file) },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                items(filteredMedia.take(250), key = { it.path }) { item ->
                    val file = remember(item.path) { File(item.path) }
                    val colorScheme = MaterialTheme.colorScheme
                    val platformPart = item.mediaInfo?.platform?.displayName ?: item.category.label
                    val creatorPart = item.mediaInfo?.creator?.let { " • @$it" } ?: ""
                    FileListRow(
                        title = item.fileName,
                        subtitle = "$platformPart$creatorPart • ${formatCompactDate(item.lastModifiedMs)}",
                        trailingMeta = formatBytes(item.sizeBytes),
                        icon = categoryIcon(item.category),
                        iconTint = categoryTint(item.category, colorScheme),
                        thumbnail = thumbnailSlotFor(file, targetPx = 144),
                        onClick = { onPreviewFile(file) },
                        onLongClick = { onShowDetails(file) },
                        onMoreClick = { onShowDetails(file) },
                    )
                }
            }
        }
    }
}
