package com.lilystation.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lilystation.core.designsystem.component.AnimatedWavyProgressBar
import com.lilystation.core.designsystem.component.IconFilterChip
import com.lilystation.core.designsystem.component.StorageOverviewCard
import com.lilystation.core.designsystem.component.TierStatCard
import com.lilystation.core.model.ArchiveFormat
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.MediaPlatform
import com.lilystation.core.model.ScanRulesConfig
import com.lilystation.core.model.StorageScanResult
import com.lilystation.core.model.StorageScanner
import com.lilystation.core.model.StorageTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class LilyTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    MEDIA("Media", Icons.Rounded.PermMedia),
    BACKUP("Backup", Icons.Rounded.CloudUpload),
    VAULT("Vault", Icons.Rounded.Lock),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LilyStationApp() {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(LilyTab.HOME) }
    var hasStorageAccess by remember { mutableStateOf(checkStorageAccess(context)) }
    var scanConfig by remember { mutableStateOf(ScanRulesConfig()) }
    var scanTrigger by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgressCount by remember { mutableIntStateOf(0) }
    var scanFolderLabel by remember { mutableStateOf("") }
    var scanResult by remember { mutableStateOf<StorageScanResult?>(null) }

    val manageStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        hasStorageAccess = checkStorageAccess(context)
        if (hasStorageAccess) scanTrigger++
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasStorageAccess = granted || checkStorageAccess(context)
        if (hasStorageAccess) scanTrigger++
    }

    val requestStoragePermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            runCatching { manageStorageLauncher.launch(appIntent) }.onFailure {
                manageStorageLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    LaunchedEffect(hasStorageAccess, scanTrigger, scanConfig) {
        if (!hasStorageAccess) return@LaunchedEffect
        isScanning = true
        scanProgressCount = 0
        val root = Environment.getExternalStorageDirectory()
        val result = withContext(Dispatchers.IO) {
            StorageScanner.scan(
                root = root,
                config = scanConfig,
                onProgress = { count, folder ->
                    scanProgressCount = count
                    scanFolderLabel = folder
                },
            )
        }
        scanResult = result
        isScanning = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (activeTab) {
                            LilyTab.HOME -> "Lily Station"
                            LilyTab.MEDIA -> "Media Hub"
                            LilyTab.BACKUP -> "Backup"
                            LilyTab.VAULT -> "Vault"
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                actions = {
                    Surface(
                        onClick = {
                            if (hasStorageAccess) scanTrigger++ else requestStoragePermission()
                        },
                        color = if (hasStorageAccess) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        shape = CircleShape,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Storage Access",
                                tint = if (hasStorageAccess) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (hasStorageAccess) "Ready" else "Grant",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasStorageAccess) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (hasStorageAccess) scanTrigger++ else requestStoragePermission()
                        },
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        floatingActionButton = {
            if (activeTab == LilyTab.HOME || activeTab == LilyTab.BACKUP) {
                FloatingActionButton(
                    onClick = {
                        if (hasStorageAccess) scanTrigger++ else requestStoragePermission()
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = "Scan")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                LilyTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) },
                    )
                }
            }
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = activeTab,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220)))
                    .togetherWith(fadeOut(tween(140)))
            },
            label = "tabTransition",
        ) { tab ->
            when (tab) {
                LilyTab.HOME -> HomeScreen(
                    hasStorageAccess = hasStorageAccess,
                    isScanning = isScanning,
                    scanProgressCount = scanProgressCount,
                    scanResult = scanResult,
                    onRequestPermission = requestStoragePermission,
                    onRescan = { scanTrigger++ },
                    onNavigateMedia = { activeTab = LilyTab.MEDIA },
                    onNavigateBackup = { activeTab = LilyTab.BACKUP },
                    onNavigateVault = { activeTab = LilyTab.VAULT },
                )
                LilyTab.MEDIA -> MediaScreen(
                    hasStorageAccess = hasStorageAccess,
                    scanResult = scanResult,
                    onRequestPermission = requestStoragePermission,
                )
                LilyTab.BACKUP -> BackupScreen(
                    isScanning = isScanning,
                    scanProgressCount = scanProgressCount,
                    scanFolderLabel = scanFolderLabel,
                    scanResult = scanResult,
                    scanConfig = scanConfig,
                    onUpdateConfig = { scanConfig = it },
                )
                LilyTab.VAULT -> VaultScreen(scanResult = scanResult)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    hasStorageAccess: Boolean,
    isScanning: Boolean,
    scanProgressCount: Int,
    scanResult: StorageScanResult?,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onNavigateMedia: () -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateVault: () -> Unit,
) {
    val mediaBytes = scanResult?.tierBytes?.get(StorageTier.MEDIA_COLLECTOR) ?: 0L
    val archiveBytes = scanResult?.tierBytes?.get(StorageTier.COLD_ARCHIVE) ?: 0L
    val vaultBytes = scanResult?.tierBytes?.get(StorageTier.INSTANT_VAULT) ?: 0L
    val total = (mediaBytes + archiveBytes + vaultBytes).coerceAtLeast(1L).toFloat()

    val mediaRatio = if (scanResult != null) (mediaBytes / total).coerceAtLeast(0.02f) else 0.34f
    val archiveRatio = if (scanResult != null) (archiveBytes / total).coerceAtLeast(0.02f) else 0.33f
    val vaultRatio = if (scanResult != null) (vaultBytes / total).coerceAtLeast(0.02f) else 0.33f

    val summary = when {
        !hasStorageAccess -> "Grant storage access to auto-scan"
        isScanning -> "Scanning $scanProgressCount files..."
        scanResult != null -> "${formatBytes(mediaBytes)} Media • ${formatBytes(archiveBytes)} Archive • ${formatBytes(vaultBytes)} Vault"
        else -> "Ready to scan"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!hasStorageAccess) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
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
                            )
                            Text(
                                text = "Allow dynamic folder scan",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                        FilledTonalButton(onClick = onRequestPermission) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        item {
            StorageOverviewCard(
                mediaRatio = mediaRatio,
                archiveRatio = archiveRatio,
                vaultRatio = vaultRatio,
                summaryText = summary,
                onSyncClick = if (hasStorageAccess) onRescan else onRequestPermission,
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
                        onClick = onNavigateMedia,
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
                        onClick = onNavigateBackup,
                        modifier = Modifier.weight(1f),
                    )
                    TierStatCard(
                        title = "Smart Ignore",
                        metric = "${scanResult?.ignoredCount ?: 0}",
                        badge = "${formatBytes(scanResult?.ignoredBytes ?: 0L)} cache",
                        icon = Icons.Rounded.FilterAltOff,
                        statusIcon = Icons.Rounded.CleaningServices,
                        statusTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onNavigateBackup,
                        modifier = Modifier.weight(1f),
                    )
                }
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
                QuickCategoryChip("Videos (${counts[FileCategory.VIDEOS] ?: 0})", Icons.Rounded.VideoLibrary, onNavigateMedia)
                QuickCategoryChip("Images (${counts[FileCategory.IMAGES] ?: 0})", Icons.Rounded.Image, onNavigateMedia)
                QuickCategoryChip("Audio (${counts[FileCategory.AUDIO] ?: 0})", Icons.Rounded.AudioFile, onNavigateMedia)
                QuickCategoryChip("Docs (${counts[FileCategory.DOCUMENTS] ?: 0})", Icons.Rounded.Description, onNavigateVault)
                QuickCategoryChip("Archives (${counts[FileCategory.ARCHIVES] ?: 0})", Icons.Rounded.FolderZip, onNavigateBackup)
                QuickCategoryChip("APKs (${counts[FileCategory.APKS] ?: 0})", Icons.Rounded.InstallMobile, onNavigateBackup)
            }
        }

        val folders = scanResult?.topFolders.orEmpty()
        if (folders.isNotEmpty()) {
            item {
                Text(
                    text = "Discovered Folders",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(folders.take(8), key = { it.path }) { folder ->
                Surface(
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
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
                        Text(
                            text = formatBytes(folder.totalBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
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

@Composable
private fun MediaScreen(
    hasStorageAccess: Boolean,
    scanResult: StorageScanResult?,
    onRequestPermission: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf<MediaPlatform?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }

    val allMedia = scanResult?.mediaFiles.orEmpty()
    val discoveredPlatforms = remember(scanResult) {
        MediaPlatform.entries.filter { (scanResult?.platformCounts?.get(it) ?: 0) > 0 }
    }
    val discoveredTags = remember(allMedia) {
        val tags = linkedSetOf<String>()
        allMedia.forEach { file ->
            file.mediaInfo?.creator?.let { tags.add("@$it") }
            file.mediaInfo?.tags?.forEach { tags.add(it) }
        }
        tags.take(12)
    }

    val filteredMedia = remember(allMedia, searchQuery, selectedPlatform, selectedTag) {
        allMedia.filter { item ->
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
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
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
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconFilterChip(
                label = "All (${allMedia.size})",
                icon = Icons.Rounded.PermMedia,
                selected = selectedPlatform == null,
                onClick = { selectedPlatform = null },
            )
            discoveredPlatforms.forEach { platform ->
                val count = scanResult?.platformCounts?.get(platform) ?: 0
                IconFilterChip(
                    label = "${platform.displayName} ($count)",
                    icon = if (platform == MediaPlatform.SCREENSHOTS) Icons.Rounded.PhotoCamera else Icons.Rounded.PlayCircle,
                    selected = selectedPlatform == platform,
                    onClick = { selectedPlatform = if (selectedPlatform == platform) null else platform },
                )
            }
        }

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
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                FilledTonalButton(onClick = onRequestPermission) {
                    Text("Grant Storage Access")
                }
            }
        } else if (filteredMedia.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No media matched",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(filteredMedia.take(60), key = { it.path }) { item ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(0.85f)
                            .clip(MaterialTheme.shapes.large)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ),
                                ),
                            )
                            .padding(10.dp),
                    ) {
                        Icon(
                            imageVector = if (item.category == FileCategory.VIDEOS) {
                                Icons.Rounded.PlayCircle
                            } else {
                                Icons.Rounded.Image
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            modifier = Modifier
                                .size(34.dp)
                                .align(Alignment.Center),
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            shape = CircleShape,
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Text(
                                text = formatBytes(item.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }

                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                            item.mediaInfo?.creator?.let { creator ->
                                Text(
                                    text = "@$creator",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = item.fileName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupScreen(
    isScanning: Boolean,
    scanProgressCount: Int,
    scanFolderLabel: String,
    scanResult: StorageScanResult?,
    scanConfig: ScanRulesConfig,
    onUpdateConfig: (ScanRulesConfig) -> Unit,
) {
    var selectedFormat by remember { mutableStateOf(ArchiveFormat.TAR_ZST) }
    val strictArchiveThreshold = scanConfig.coldArchiveThresholdBytes <= 100L * 1024L * 1024L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isScanning) "Auto-Scanning" else "Dynamic Index Ready",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = if (isScanning) "$scanProgressCount" else "${scanResult?.totalScannedFiles ?: 0}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    AnimatedWavyProgressBar(
                        progress = if (isScanning) 0.55f else if (scanResult != null) 1f else 0.1f,
                        activeColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )

                    Text(
                        text = if (isScanning) {
                            "Folder: $scanFolderLabel"
                        } else {
                            "${selectedFormat.label} • ${scanResult?.archiveFiles?.size ?: 0} archives • ${scanResult?.duplicateCount ?: 0} dupes"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }
            }
        }

        item {
            Text(
                text = "Compression Engine",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ArchiveFormat.TAR_ZST,
                    ArchiveFormat.SEVEN_Z,
                    ArchiveFormat.ZIP,
                    ArchiveFormat.RAR,
                ).forEach { format ->
                    IconFilterChip(
                        label = format.label,
                        icon = Icons.Rounded.FolderZip,
                        selected = selectedFormat == format,
                        onClick = { selectedFormat = format },
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RuleToggleRow(
                    title = "Platform Tag Parser",
                    subtitle = "Auto-extract @creator, #tags, and duplicates",
                    checked = scanConfig.enablePlatformEnrichment,
                    onCheckedChange = {
                        onUpdateConfig(scanConfig.copy(enablePlatformEnrichment = it))
                    },
                )
                RuleToggleRow(
                    title = "Ignore 0-Byte & Cache",
                    subtitle = "Skip .thumbnails, .tmp, .part, .nomedia",
                    checked = scanConfig.ignoreZeroByteFiles,
                    onCheckedChange = {
                        onUpdateConfig(scanConfig.copy(ignoreZeroByteFiles = it))
                    },
                )
                RuleToggleRow(
                    title = "Strict Cold Archive (100 MB)",
                    subtitle = "Offload files >= 100 MB (default 300 MB)",
                    checked = strictArchiveThreshold,
                    onCheckedChange = { strict ->
                        val threshold = if (strict) 100L * 1024L * 1024L else 300L * 1024L * 1024L
                        onUpdateConfig(scanConfig.copy(coldArchiveThresholdBytes = threshold))
                    },
                )
            }
        }

        item {
            Text(
                text = "Targets",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TargetPill("SFTP", Icons.Rounded.Dns, Modifier.weight(1f))
                TargetPill("Rclone", Icons.Rounded.Cloud, Modifier.weight(1f))
                TargetPill("USB OTG", Icons.Rounded.Usb, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun TargetPill(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun VaultScreen(scanResult: StorageScanResult?) {
    val sensitiveCount = scanResult?.sensitiveFiles?.size ?: 0
    val vaultFiles = scanResult?.vaultFiles.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            VaultRowCard(
                title = "Credentials Guard",
                badge = if (sensitiveCount > 0) "$sensitiveCount Blocked" else "Clean",
                icon = if (sensitiveCount > 0) Icons.Rounded.WarningAmber else Icons.Rounded.VerifiedUser,
                isWarning = sensitiveCount > 0,
            )
        }

        item {
            Text(
                text = "Vault & Documents (${vaultFiles.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (vaultFiles.isEmpty()) {
            item {
                VaultRowCard(
                    title = "No vault files scanned",
                    badge = "Tap Ready",
                    icon = Icons.Rounded.Lock,
                )
            }
        } else {
            items(vaultFiles.take(30), key = { it.path }) { file ->
                VaultRowCard(
                    title = file.fileName,
                    badge = formatBytes(file.sizeBytes),
                    icon = Icons.Rounded.Description,
                )
            }
        }
    }
}

@Composable
private fun VaultRowCard(
    title: String,
    badge: String,
    icon: ImageVector,
    isWarning: Boolean = false,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                color = if (isWarning) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = CircleShape,
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isWarning) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private fun checkStorageAccess(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
    }

private fun formatBytes(bytes: Long): String {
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
