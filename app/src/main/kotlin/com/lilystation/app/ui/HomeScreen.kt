package com.lilystation.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lilystation.app.R
import com.lilystation.app.engine.StorageTreemapBuilder
import com.lilystation.app.preview.ThumbnailCache
import com.lilystation.core.designsystem.component.EmptyStateCard
import com.lilystation.core.designsystem.component.FileListRow
import com.lilystation.core.designsystem.component.StorageOverviewCard
import com.lilystation.core.designsystem.component.TierStatCard
import com.lilystation.core.model.DiscoveredFile
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.StorageScanResult
import com.lilystation.core.model.StorageTier
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    hasStorageAccess: Boolean,
    isScanning: Boolean,
    scanProgressCount: Int,
    scanFolderLabel: String,
    scanResult: StorageScanResult?,
    deviceStats: DeviceStorageStats,
    showHomeBanner: Boolean = true,
    customBannerPath: String? = null,
    onOpenAppearance: () -> Unit = {},
    onRequestPermission: () -> Unit,
    onNavigateFiles: (String?) -> Unit,
    onNavigateMedia: (FileCategory?) -> Unit,
    onNavigateBackup: (BackupSectionTarget) -> Unit,
    onNavigateVault: () -> Unit,
    onPreviewFile: (File) -> Unit,
    onShowDetails: (File) -> Unit,
    pinnedFolders: List<String> = emptyList(),
    trashCount: Int = 0,
    trashBytes: Long = 0L,
    onUnpinFolder: (String) -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenApkExtractor: () -> Unit = {},
    bottomBarPadding: Dp = 0.dp,
) {
    var apkSheetOpen by remember { mutableStateOf(false) }

    val mediaBytes = scanResult?.tierBytes?.get(StorageTier.MEDIA_COLLECTOR) ?: 0L
    val archiveBytes = scanResult?.tierBytes?.get(StorageTier.COLD_ARCHIVE) ?: 0L
    val vaultBytes = scanResult?.tierBytes?.get(StorageTier.INSTANT_VAULT) ?: 0L

    val trackedTotal = (mediaBytes + archiveBytes + vaultBytes).coerceAtLeast(1L).toFloat()
    val usedFraction = if (deviceStats.totalBytes > 0L) {
        (deviceStats.usedBytes.toFloat() / deviceStats.totalBytes.toFloat()).coerceIn(0.12f, 0.96f)
    } else {
        1f
    }

    val rawMedia = if (scanResult != null) {
        if (mediaBytes > 0L) (mediaBytes / trackedTotal * usedFraction).coerceAtLeast(0.03f) else 0f
    } else {
        0.30f
    }
    val rawArchive = if (scanResult != null) {
        if (archiveBytes > 0L) (archiveBytes / trackedTotal * usedFraction).coerceAtLeast(0.03f) else 0f
    } else {
        0.22f
    }
    val rawVault = if (scanResult != null) {
        if (vaultBytes > 0L) (vaultBytes / trackedTotal * usedFraction).coerceAtLeast(0.03f) else 0f
    } else {
        0.16f
    }
    val ratioSum = (rawMedia + rawArchive + rawVault).coerceAtLeast(1f)
    val mediaRatio = if (rawMedia + rawArchive + rawVault > 1f) rawMedia / ratioSum else rawMedia
    val archiveRatio = if (rawMedia + rawArchive + rawVault > 1f) rawArchive / ratioSum else rawArchive
    val vaultRatio = if (rawMedia + rawArchive + rawVault > 1f) rawVault / ratioSum else rawVault

    val deviceStorageLabel = when {
        !hasStorageAccess -> "Permission needed"
        deviceStats.totalBytes > 0L -> "${formatBytes(deviceStats.freeBytes)} free / ${formatBytes(deviceStats.totalBytes)}"
        scanResult != null -> "${formatBytes(scanResult.totalTrackedBytes)} indexed"
        else -> "Ready"
    }

    val scanProgressText = if (isScanning) {
        val folderSuffix = if (scanFolderLabel.isNotBlank()) " • $scanFolderLabel" else ""
        "Scanning $scanProgressCount files$folderSuffix"
    } else {
        null
    }

    val junkFiles = scanResult?.junkFiles.orEmpty()
    val junkBytes = remember(junkFiles) { junkFiles.sumOf { it.sizeBytes } }
    val largeFiles = scanResult?.largeFiles.orEmpty()
    val largeBytes = remember(largeFiles) { largeFiles.sumOf { it.sizeBytes } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomBarPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showHomeBanner) {
            item(key = "homeHeroBanner") {
                HomeHeroBannerCard(
                    customBannerPath = customBannerPath,
                    onOpenAppearance = onOpenAppearance,
                )
            }
        }

        if (!hasStorageAccess) {
            item {
                StorageAccessBannerCard(onRequestPermission = onRequestPermission)
            }
        }

        item {
            StorageOverviewCard(
                mediaRatio = mediaRatio,
                archiveRatio = archiveRatio,
                vaultRatio = vaultRatio,
                mediaLabel = formatBytes(mediaBytes),
                archiveLabel = formatBytes(archiveBytes),
                vaultLabel = formatBytes(vaultBytes),
                deviceStorageLabel = deviceStorageLabel,
                isScanning = isScanning,
                scanProgressText = scanProgressText,
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TierStatCard(
                        title = "Instant Vault",
                        metric = formatBytes(vaultBytes),
                        badge = "${scanResult?.tierCounts?.get(StorageTier.INSTANT_VAULT) ?: 0} files",
                        icon = Icons.Rounded.Lock,
                        statusIcon = Icons.Rounded.CheckCircle,
                        statusTint = MaterialTheme.colorScheme.secondary,
                        onClick = onNavigateVault,
                        modifier = Modifier.weight(1f),
                    )
                    TierStatCard(
                        title = "Media Hub",
                        metric = formatBytes(mediaBytes),
                        badge = "${scanResult?.tierCounts?.get(StorageTier.MEDIA_COLLECTOR) ?: 0} files",
                        icon = Icons.Rounded.PermMedia,
                        statusIcon = Icons.Rounded.Sync,
                        statusTint = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateMedia(null) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TierStatCard(
                        title = "Cold Archive",
                        metric = formatBytes(archiveBytes),
                        badge = "${scanResult?.tierCounts?.get(StorageTier.COLD_ARCHIVE) ?: 0} items",
                        icon = Icons.Rounded.Archive,
                        statusIcon = Icons.Rounded.FolderZip,
                        statusTint = MaterialTheme.colorScheme.tertiary,
                        onClick = { onNavigateBackup(BackupSectionTarget.OVERVIEW) },
                        modifier = Modifier.weight(1f),
                    )
                    TierStatCard(
                        title = "Smart Ignore",
                        metric = "${scanResult?.ignoredCount ?: 0}",
                        badge = "${formatBytes(scanResult?.ignoredBytes ?: 0L)} cache",
                        icon = Icons.Rounded.FilterAltOff,
                        statusIcon = Icons.Rounded.CleaningServices,
                        statusTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { onNavigateBackup(BackupSectionTarget.JUNK_CLEANER) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Text(
                text = "Smart Clean & Tools",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SmartToolQuickCard(
                    title = "Large Files",
                    metric = "${largeFiles.size} (${formatBytes(largeBytes)})",
                    icon = Icons.Rounded.Inventory2,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigateBackup(BackupSectionTarget.LARGE_FILES) },
                    modifier = Modifier.weight(1f),
                )
                SmartToolQuickCard(
                    title = "Duplicates",
                    metric = "${scanResult?.duplicateCount ?: 0} flagged",
                    icon = Icons.Rounded.ContentCopy,
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = { onNavigateBackup(BackupSectionTarget.DUPLICATES) },
                    modifier = Modifier.weight(1f),
                )
                SmartToolQuickCard(
                    title = "Junk Cache",
                    metric = if (junkFiles.isEmpty()) "Clean" else formatBytes(junkBytes),
                    icon = Icons.Rounded.CleaningServices,
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = { onNavigateBackup(BackupSectionTarget.JUNK_CLEANER) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SmartToolQuickCard(
                    title = "Recycle Bin",
                    metric = if (trashCount == 0) "Empty" else "$trashCount (${formatBytes(trashBytes)})",
                    icon = Icons.Rounded.DeleteOutline,
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenTrash,
                    modifier = Modifier.weight(1f),
                )
                SmartToolQuickCard(
                    title = "APK Extractor",
                    metric = "Backup installed",
                    icon = Icons.Rounded.InstallMobile,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenApkExtractor,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Text(
                text = "Categories",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val counts = scanResult?.categoryCounts.orEmpty()
                QuickCategoryChip(
                    label = "Videos (${counts[FileCategory.VIDEOS] ?: 0})",
                    icon = Icons.Rounded.VideoLibrary,
                    onClick = { onNavigateMedia(FileCategory.VIDEOS) },
                )
                QuickCategoryChip(
                    label = "Images (${counts[FileCategory.IMAGES] ?: 0})",
                    icon = Icons.Rounded.Image,
                    onClick = { onNavigateMedia(FileCategory.IMAGES) },
                )
                QuickCategoryChip(
                    label = "Audio (${counts[FileCategory.AUDIO] ?: 0})",
                    icon = Icons.Rounded.AudioFile,
                    onClick = { onNavigateMedia(FileCategory.AUDIO) },
                )
                QuickCategoryChip(
                    label = "Docs (${counts[FileCategory.DOCUMENTS] ?: 0})",
                    icon = Icons.Rounded.Description,
                    onClick = onNavigateVault,
                )
                QuickCategoryChip(
                    label = "Archives (${counts[FileCategory.ARCHIVES] ?: 0})",
                    icon = Icons.Rounded.FolderZip,
                    onClick = { onNavigateBackup(BackupSectionTarget.OVERVIEW) },
                )
                QuickCategoryChip(
                    label = "APKs (${counts[FileCategory.APKS] ?: 0})",
                    icon = Icons.Rounded.InstallMobile,
                    onClick = { apkSheetOpen = true },
                )
            }
        }

        if (pinnedFolders.isNotEmpty()) {
            item(key = "pinnedFoldersSection") {
                Text(
                    text = "Pinned Folders",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pinnedFolders.forEach { path ->
                        val folderName = File(path).name.ifEmpty { "Internal" }
                        Surface(
                            onClick = { onNavigateFiles(path) },
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = CircleShape,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, top = 7.dp, bottom = 7.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(folderName, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                Surface(
                                    onClick = { onUnpinFolder(path) },
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                                    shape = CircleShape,
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Unpin $folderName",
                                        modifier = Modifier.padding(3.dp).size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val treemapNodes = remember(scanResult) { StorageTreemapBuilder.build(scanResult) }
        if (treemapNodes.isNotEmpty()) {
            item(key = "storageTreemapSection") {
                StorageTreemapCard(
                    nodes = treemapNodes,
                    onOpenFolder = { folderPath -> onNavigateFiles(folderPath) },
                )
            }
        }

        val folders = scanResult?.topFolders.orEmpty()
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Discovered Folders",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { onNavigateFiles(null) }) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Browse All")
                }
            }
        }

        if (folders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.FolderOpen,
                    title = if (isScanning) "Discovering folders..." else "No folders indexed yet",
                    subtitle = if (hasStorageAccess) {
                        "Open the Files tab anytime to browse internal storage directly."
                    } else {
                        "Grant storage access to index folders and categories."
                    },
                    actionLabel = if (hasStorageAccess) "Open Files" else "Grant Access",
                    onAction = {
                        if (hasStorageAccess) onNavigateFiles(null) else onRequestPermission()
                    },
                )
            }
        } else {
            items(
                items = folders.take(10),
                key = { it.path },
                contentType = { "folder" },
            ) { folder ->
                Surface(
                    onClick = { onNavigateFiles(folder.path) },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${folder.fileCount} files • ${folder.dominantCategory.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = formatBytes(folder.totalBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open folder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (apkSheetOpen) {
        ApkQuickSheet(
            apkFiles = scanResult?.apkFiles.orEmpty(),
            onDismiss = { apkSheetOpen = false },
            onPreviewFile = {
                apkSheetOpen = false
                onPreviewFile(it)
            },
            onShowDetails = {
                apkSheetOpen = false
                onShowDetails(it)
            },
            onOpenDownloads = {
                apkSheetOpen = false
                onNavigateFiles(null)
            },
        )
    }
}

@Composable
private fun HomeHeroBannerCard(
    customBannerPath: String?,
    onOpenAppearance: () -> Unit,
) {
    var customBitmap by remember(customBannerPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(customBannerPath) {
        customBitmap = if (customBannerPath != null) {
            ThumbnailCache.loadSampledImage(File(customBannerPath), maxPx = 1280)
        } else {
            null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(MaterialTheme.shapes.large),
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap!!,
                contentDescription = "Lily Station Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(R.drawable.lily_home_banner_default),
                contentDescription = "Lily Station Mascot Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.50f)),
                    ),
                ),
        )

        Surface(
            onClick = onOpenAppearance,
            color = Color.Black.copy(alpha = 0.56f),
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = "Customize theme",
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SmartToolQuickCard(
    title: String,
    metric: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = metric,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickCategoryChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApkQuickSheet(
    apkFiles: List<DiscoveredFile>,
    onDismiss: () -> Unit,
    onPreviewFile: (File) -> Unit,
    onShowDetails: (File) -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "App Installers (${apkFiles.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onOpenDownloads) {
                    Text("Browse Files")
                }
            }

            if (apkFiles.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Android,
                    title = "No APK packages found",
                    subtitle = "Downloaded .apk installers appear here with app icons and quick install.",
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(
                        items = apkFiles,
                        key = { it.path },
                        contentType = { "apk" },
                    ) { item ->
                        val file = remember(item.path) { File(item.path) }
                        FileListRow(
                            title = item.fileName,
                            subtitle = item.folderPath,
                            trailingMeta = formatBytes(item.sizeBytes),
                            icon = Icons.Rounded.Android,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            thumbnail = thumbnailSlotFor(file, lastModifiedMs = item.lastModifiedMs, targetPx = 144),
                            onClick = { onPreviewFile(file) },
                            onLongClick = { onShowDetails(file) },
                            onMoreClick = { onShowDetails(file) },
                        )
                    }
                }
            }
        }
    }
}
