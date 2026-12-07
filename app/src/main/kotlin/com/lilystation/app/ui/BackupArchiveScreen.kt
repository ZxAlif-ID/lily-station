package com.lilystation.app.ui

import android.os.Environment
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lilystation.app.engine.AppCleanerReport
import com.lilystation.app.engine.AppMediaCleanerEngine
import com.lilystation.app.engine.FileOpsEngine
import com.lilystation.app.engine.SimilarPhotoEngine
import com.lilystation.core.designsystem.component.AnimatedWavyProgressBar
import com.lilystation.core.designsystem.component.EmptyStateCard
import com.lilystation.core.designsystem.component.FileListRow
import com.lilystation.core.designsystem.component.IconFilterChip
import com.lilystation.core.model.ArchiveFormat
import com.lilystation.core.model.DiscoveredFile
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.ScanRulesConfig
import com.lilystation.core.model.StorageScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class BackupSectionTarget {
    OVERVIEW,
    ARCHIVES,
    LARGE_FILES,
    DUPLICATES,
    JUNK_CLEANER,
}

private enum class BackupSubTab(val label: String) {
    CLEAN("Clean & Intel"),
    ARCHIVE("Archive & Rules"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupArchiveScreen(
    hasStorageAccess: Boolean,
    isScanning: Boolean,
    scanProgressFlow: StateFlow<ScanProgressSnapshot>,
    scanResult: StorageScanResult?,
    scanConfig: ScanRulesConfig,
    focusSection: BackupSectionTarget,
    onClearFocusSection: () -> Unit,
    onUpdateConfig: (ScanRulesConfig) -> Unit,
    onRequestPermission: () -> Unit,
    onPreviewFile: (File) -> Unit,
    onShowDetails: (File) -> Unit,
    onRequestCompress: (List<File>, File, ArchiveFormat) -> Unit,
    onRequestExtract: (File, File) -> Unit,
    onFilesystemChanged: () -> Unit,
    onShowMessage: (String) -> Unit,
    trashCount: Int = 0,
    trashBytes: Long = 0L,
    onOpenTrash: () -> Unit = {},
    onOpenApkExtractor: () -> Unit = {},
    onMoveToTrash: (List<File>) -> Unit = {},
    bottomBarPadding: Dp = 0.dp,
) {
    val scope = rememberCoroutineScope()
    val cleanListState = rememberLazyListState()
    val archiveListState = rememberLazyListState()
    var activeSubTab by remember { mutableStateOf(BackupSubTab.CLEAN) }
    var showAllLargeFiles by remember { mutableStateOf(false) }
    var selectedFormat by remember { mutableStateOf(ArchiveFormat.TAR_ZST) }
    val strictArchiveThreshold = scanConfig.coldArchiveThresholdBytes <= 100L * 1024L * 1024L

    var showSourcePickerSheet by remember { mutableStateOf(false) }
    var showExtractPickerSheet by remember { mutableStateOf(false) }
    var showArchivesExpanded by remember { mutableStateOf(false) }
    var showJunkPreview by remember { mutableStateOf(false) }
    var confirmCleanJunk by remember { mutableStateOf(false) }
    var isCleaningJunk by remember { mutableStateOf(false) }

    var isScanningDuplicates by remember { mutableStateOf(false) }
    var duplicateGroups by remember(scanResult?.scannedAtMs) {
        mutableStateOf<List<List<DiscoveredFile>>?>(null)
    }
    var confirmCleanDupes by remember { mutableStateOf(false) }

    var isScanningSimilar by remember { mutableStateOf(false) }
    var similarProgress by remember { mutableStateOf(0 to 0) }
    var similarGroups by remember(scanResult?.scannedAtMs) {
        mutableStateOf<List<List<DiscoveredFile>>?>(null)
    }

    var isScanningAppCleaner by remember { mutableStateOf(false) }
    var appCleanerReport by remember { mutableStateOf<AppCleanerReport?>(null) }

    val junkFiles = scanResult?.junkFiles.orEmpty()
    val junkBytes = remember(junkFiles) { junkFiles.sumOf { it.sizeBytes } }
    val largeFiles = scanResult?.largeFiles.orEmpty()
    val archiveFiles = scanResult?.archiveFiles.orEmpty()

    LaunchedEffect(focusSection, hasStorageAccess) {
        if (focusSection == BackupSectionTarget.OVERVIEW) return@LaunchedEffect
        val offset = if (hasStorageAccess) 0 else 1
        when (focusSection) {
            BackupSectionTarget.ARCHIVES -> {
                activeSubTab = BackupSubTab.ARCHIVE
                kotlinx.coroutines.delay(50L)
                archiveListState.animateScrollToItem(0)
            }
            BackupSectionTarget.JUNK_CLEANER -> {
                activeSubTab = BackupSubTab.CLEAN
                kotlinx.coroutines.delay(50L)
                cleanListState.animateScrollToItem(offset + 0)
                showJunkPreview = true
            }
            BackupSectionTarget.DUPLICATES -> {
                activeSubTab = BackupSubTab.CLEAN
                kotlinx.coroutines.delay(50L)
                cleanListState.animateScrollToItem(offset + 1)
            }
            BackupSectionTarget.LARGE_FILES -> {
                activeSubTab = BackupSubTab.CLEAN
                kotlinx.coroutines.delay(50L)
                cleanListState.animateScrollToItem(offset + 5)
            }
            BackupSectionTarget.OVERVIEW -> Unit
        }
        onClearFocusSection()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented Sub-Tab Switcher + Compact Index Status Strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BackupSubTab.entries.forEach { tab ->
                    val selected = activeSubTab == tab
                    Surface(
                        onClick = { activeSubTab = tab },
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (isScanning) {
            BackupScanProgressBanner(scanProgressFlow = scanProgressFlow)
        }

        if (activeSubTab == BackupSubTab.CLEAN) {
            LazyColumn(
                state = cleanListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 16.dp + bottomBarPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!hasStorageAccess) {
                    item {
                        StorageAccessBannerCard(onRequestPermission = onRequestPermission)
                    }
                }

        // 2. Smart Junk Cleaner Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Column {
                                Text(
                                    text = "Smart Junk Cleaner",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (junkFiles.isEmpty()) {
                                        "No temp, cache, or 0-byte clutter detected"
                                    } else {
                                        "${junkFiles.size} temp/0-byte items • ${formatBytes(junkBytes)} reclaimable"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (isCleaningJunk) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (junkFiles.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showJunkPreview = !showJunkPreview },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (showJunkPreview) "Hide List" else "Review (${junkFiles.size})")
                            }
                            Button(
                                onClick = { confirmCleanJunk = true },
                                enabled = !isCleaningJunk,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clean All")
                            }
                        }

                        AnimatedVisibility(visible = showJunkPreview) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                junkFiles.take(20).forEach { item ->
                                    val file = remember(item.path) { File(item.path) }
                                    FileListRow(
                                        title = item.fileName,
                                        subtitle = item.relativePath,
                                        trailingMeta = formatBytes(item.sizeBytes),
                                        icon = Icons.Rounded.CleaningServices,
                                        iconTint = MaterialTheme.colorScheme.tertiary,
                                        onClick = { onShowDetails(file) },
                                        onLongClick = { onShowDetails(file) },
                                        onMoreClick = { onShowDetails(file) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Duplicate Finder Card (SHA-256)
        item {
            val groups = duplicateGroups
            val redundantFiles = remember(groups) {
                groups?.flatMap { group -> group.drop(1) }.orEmpty()
            }
            val reclaimableDupeBytes = remember(redundantFiles) {
                redundantFiles.sumOf { it.sizeBytes }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Duplicate Finder (SHA-256)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = when {
                                    isScanningDuplicates -> "Comparing exact file sizes and SHA-256 digests..."
                                    groups == null -> "${scanResult?.duplicateCount ?: 0} filename copies flagged • Run SHA-256 check for exact duplicates"
                                    groups.isEmpty() -> "No byte-identical duplicate files found"
                                    else -> "${groups.size} groups • ${redundantFiles.size} redundant (${formatBytes(reclaimableDupeBytes)})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (isScanningDuplicates) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val candidates = buildDuplicateCandidates(scanResult)
                                if (candidates.isEmpty()) {
                                    onShowMessage("No scanned files available to check")
                                    return@FilledTonalButton
                                }
                                isScanningDuplicates = true
                                scope.launch {
                                    val found = withContext(Dispatchers.IO) {
                                        FileOpsEngine.findDuplicates(candidates)
                                    }
                                    duplicateGroups = found
                                    isScanningDuplicates = false
                                }
                            },
                            enabled = hasStorageAccess && !isScanningDuplicates,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (groups == null) "Find Duplicates" else "Re-check SHA-256")
                        }

                        if (redundantFiles.isNotEmpty()) {
                            Button(
                                onClick = { confirmCleanDupes = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Clean (${redundantFiles.size})")
                            }
                        }
                    }

                    if (!groups.isNullOrEmpty()) {
                        groups.take(10).forEach { group ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "${group.size} identical copies • ${formatBytes(group.first().sizeBytes)} each",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    group.forEachIndexed { idx, copy ->
                                        val file = remember(copy.path) { File(copy.path) }
                                        val colorScheme = MaterialTheme.colorScheme
                                        FileListRow(
                                            title = if (idx == 0) "[Keep] ${copy.fileName}" else "[Copy] ${copy.fileName}",
                                            subtitle = copy.relativePath,
                                            trailingMeta = "",
                                            icon = categoryIcon(copy.category),
                                            iconTint = categoryTint(copy.category, colorScheme),
                                            thumbnail = thumbnailSlotFor(file, lastModifiedMs = copy.lastModifiedMs, targetPx = 128),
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
            }
        }

        // 4. Recycle Bin (30-Day Local Trash), Similar Photo Finder (dHash), & App Media Cleaner
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recycle Bin (30-Day Retention)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (trashCount == 0) {
                                "Trash is empty"
                            } else {
                                "$trashCount item(s) · ${formatBytes(trashBytes)} recoverable"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(onClick = onOpenTrash) {
                        Text("Manage")
                    }
                }
            }
        }

        item {
            val groups = similarGroups
            val redundantSimilar = remember(groups) { groups?.flatMap { it.drop(1) }.orEmpty() }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Similar Photo Finder (dHash 64-bit)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = when {
                                    isScanningSimilar -> "Hashing photos (${similarProgress.first}/${similarProgress.second})..."
                                    groups == null -> "Detect burst shots and near-duplicate photos locally"
                                    groups.isEmpty() -> "No visually similar photo groups found"
                                    else -> "${groups.size} similar group(s) · ${redundantSimilar.size} extra shots"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (isScanningSimilar) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            enabled = hasStorageAccess && !isScanningSimilar,
                            onClick = {
                                val photos = scanResult?.mediaFiles
                                    ?.filter { it.category == FileCategory.IMAGES }
                                    .orEmpty()
                                if (photos.size < 2) {
                                    onShowMessage("Need at least 2 indexed photos to compare")
                                    return@FilledTonalButton
                                }
                                isScanningSimilar = true
                                similarProgress = 0 to photos.size.coerceAtMost(500)
                                scope.launch {
                                    val found = withContext(Dispatchers.Default) {
                                        SimilarPhotoEngine.findSimilarGroups(photos) { done, total ->
                                            similarProgress = done to total
                                        }
                                    }
                                    similarGroups = found
                                    isScanningSimilar = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (groups == null) "Scan Similar" else "Re-scan")
                        }

                        if (redundantSimilar.isNotEmpty()) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val files = withContext(Dispatchers.IO) {
                                            redundantSimilar.map { File(it.path) }.filter { it.exists() }
                                        }
                                        if (files.isNotEmpty()) onMoveToTrash(files)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Trash Extras (${redundantSimilar.size})")
                            }
                        }
                    }

                    if (!groups.isNullOrEmpty()) {
                        groups.take(6).forEach { group ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "${group.size} visually similar photos",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    group.forEachIndexed { idx, photo ->
                                        val f = remember(photo.path) { File(photo.path) }
                                        val colorScheme = MaterialTheme.colorScheme
                                        FileListRow(
                                            title = if (idx == 0) "[Best] ${photo.fileName}" else "[Extra] ${photo.fileName}",
                                            subtitle = photo.relativePath,
                                            trailingMeta = formatBytes(photo.sizeBytes),
                                            icon = categoryIcon(photo.category),
                                            iconTint = categoryTint(photo.category, colorScheme),
                                            thumbnail = thumbnailSlotFor(f, lastModifiedMs = photo.lastModifiedMs, targetPx = 128),
                                            onClick = { onPreviewFile(f) },
                                            onLongClick = { onShowDetails(f) },
                                            onMoreClick = { onShowDetails(f) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            val report = appCleanerReport
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Media & Empty Folder Cleaner",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = when {
                                    isScanningAppCleaner -> "Checking WhatsApp/Telegram Sent & empty folders..."
                                    report == null -> "Clean Sent media caches and empty folders safely"
                                    else -> "${report.buckets.size} app cache(s) (${formatBytes(report.totalReclaimableBytes)}) • ${report.emptyDirs.size} empty dir(s)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (isScanningAppCleaner) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            enabled = hasStorageAccess && !isScanningAppCleaner,
                            onClick = {
                                isScanningAppCleaner = true
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { AppMediaCleanerEngine.scan() }
                                    appCleanerReport = r
                                    isScanningAppCleaner = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (report == null) "Scan App Cache" else "Re-scan")
                        }

                        if (report != null && (report.buckets.isNotEmpty() || report.emptyDirs.isNotEmpty())) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val sentFiles = report.buckets.flatMap { it.files }
                                        val emptyDirs = report.emptyDirs
                                        val freed = withContext(Dispatchers.IO) {
                                            var count = 0
                                            sentFiles.forEach { if (it.exists() && it.delete()) count++ }
                                            emptyDirs.forEach { if (it.exists() && it.list().isNullOrEmpty() && it.delete()) count++ }
                                            count
                                        }
                                        appCleanerReport = AppCleanerReport(emptyList(), emptyList(), 0L)
                                        onShowMessage("Cleaned $freed app media / empty dir items")
                                        onFilesystemChanged()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Clean Safe Items")
                            }
                        }
                    }

                    report?.buckets?.forEach { bucket ->
                        Text(
                            text = "• ${bucket.label}: ${bucket.files.size} files (${formatBytes(bucket.totalBytes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

                // 5. Large Files Review (clean top-5 preview + Show all toggle)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Large Files (${largeFiles.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (largeFiles.size > 5) {
                            TextButton(onClick = { showAllLargeFiles = !showAllLargeFiles }) {
                                Text(if (showAllLargeFiles) "Collapse" else "Show all (${largeFiles.size.coerceAtMost(25)})")
                            }
                        }
                    }
                }

                if (largeFiles.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Inventory2,
                            title = "No large files flagged",
                            subtitle = "Files larger than 50 MB or your cold-archive threshold appear here for quick offload or cleanup.",
                        )
                    }
                } else {
                    val visibleLarge = if (showAllLargeFiles) largeFiles.take(25) else largeFiles.take(5)
                    items(
                        items = visibleLarge,
                        key = { it.path },
                        contentType = { "largeFile" },
                    ) { item ->
                        val file = remember(item.path) { File(item.path) }
                        val colorScheme = MaterialTheme.colorScheme
                        FileListRow(
                            title = item.fileName,
                            subtitle = item.folderPath,
                            trailingMeta = formatBytes(item.sizeBytes),
                            icon = categoryIcon(item.category),
                            iconTint = categoryTint(item.category, colorScheme),
                            thumbnail = thumbnailSlotFor(file, lastModifiedMs = item.lastModifiedMs, targetPx = 144),
                            onClick = { onPreviewFile(file) },
                            onLongClick = { onShowDetails(file) },
                            onMoreClick = { onShowDetails(file) },
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = archiveListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 16.dp + bottomBarPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!hasStorageAccess) {
                    item {
                        StorageAccessBannerCard(onRequestPermission = onRequestPermission)
                    }
                }

                // 0. Compression & Extraction Engine
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Compression Engine",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${archiveFiles.size} archives",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    ArchiveFormat.TAR_ZST,
                                    ArchiveFormat.SEVEN_Z,
                                    ArchiveFormat.ZIP,
                                    ArchiveFormat.TAR_XZ,
                                ).forEach { format ->
                                    IconFilterChip(
                                        label = format.label,
                                        icon = Icons.Rounded.FolderZip,
                                        selected = selectedFormat == format,
                                        onClick = { selectedFormat = format },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { showSourcePickerSheet = true },
                                    enabled = hasStorageAccess,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Compress...", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showExtractPickerSheet = true },
                                    enabled = hasStorageAccess && archiveFiles.isNotEmpty(),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Extract...", maxLines = 1)
                                }
                            }

                            if (archiveFiles.isNotEmpty()) {
                                Surface(
                                    onClick = { showArchivesExpanded = !showArchivesExpanded },
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Indexed Archives (${archiveFiles.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                        Icon(
                                            imageVector = if (showArchivesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = showArchivesExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        archiveFiles.take(15).forEach { item ->
                                            val file = remember(item.path) { File(item.path) }
                                            val colorScheme = MaterialTheme.colorScheme
                                            FileListRow(
                                                title = item.fileName,
                                                subtitle = item.folderPath,
                                                trailingMeta = formatBytes(item.sizeBytes),
                                                icon = categoryIcon(item.category),
                                                iconTint = categoryTint(item.category, colorScheme),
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
                }

                // 1. APK Extractor Shortcut Card
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "APK Extractor",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Export installed apps to /sdcard/Lily/APK-Backups/",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = onOpenApkExtractor) {
                                Text("Open")
                            }
                        }
                    }
                }

                // 2. Scan Rules
                item {
                    Text(
                        text = "Scan Rules",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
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

                // 3. External USB OTG Storage
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Usb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "USB OTG & External Storage",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Plug in a USB drive or SD card and switch volume in Files",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSourcePickerSheet) {
        CompressSourcePickerSheet(
            scanResult = scanResult,
            format = selectedFormat,
            onDismiss = { showSourcePickerSheet = false },
            onPickSource = { sourceDir ->
                showSourcePickerSheet = false
                val destDir = sourceDir.parentFile ?: Environment.getExternalStorageDirectory()
                onRequestCompress(listOf(sourceDir), destDir, selectedFormat)
            },
        )
    }

    if (showExtractPickerSheet) {
        ExtractArchivePickerSheet(
            archiveFiles = archiveFiles,
            onDismiss = { showExtractPickerSheet = false },
            onPickArchive = { archiveFile ->
                showExtractPickerSheet = false
                val destDir = archiveFile.parentFile ?: Environment.getExternalStorageDirectory()
                onRequestExtract(archiveFile, destDir)
            },
        )
    }

    if (confirmCleanJunk) {
        AlertDialog(
            onDismissRequest = { confirmCleanJunk = false },
            title = { Text("Clean Junk & Temp Files?") },
            text = {
                Text("Delete ${junkFiles.size} temporary/0-byte items and reclaim ${formatBytes(junkBytes)}?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmCleanJunk = false
                        isCleaningJunk = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                val targets = junkFiles.map { File(it.path) }.filter { it.exists() }
                                FileOpsEngine.deleteAll(targets)
                            }
                            isCleaningJunk = false
                            result.onSuccess { count ->
                                onShowMessage("Cleaned $count junk items (${formatBytes(junkBytes)} freed)")
                                onFilesystemChanged()
                            }.onFailure { err ->
                                onShowMessage("Cleanup partial/failed: ${err.message}")
                                onFilesystemChanged()
                            }
                        }
                    },
                ) {
                    Text("Clean Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCleanJunk = false }) { Text("Cancel") }
            },
        )
    }

    if (confirmCleanDupes) {
        val redundant = duplicateGroups?.flatMap { it.drop(1) }.orEmpty()
        val freed = redundant.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = { confirmCleanDupes = false },
            title = { Text("Delete Redundant Copies?") },
            text = {
                Text("Keep the primary file in each group and delete ${redundant.size} identical duplicate(s) to reclaim ${formatBytes(freed)}?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmCleanDupes = false
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                val targets = redundant.map { File(it.path) }.filter { it.exists() }
                                FileOpsEngine.deleteAll(targets)
                            }
                            result.onSuccess { count ->
                                duplicateGroups = emptyList()
                                onShowMessage("Deleted $count duplicates (${formatBytes(freed)} freed)")
                                onFilesystemChanged()
                            }.onFailure { err ->
                                onShowMessage("Delete failed: ${err.message}")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Delete Duplicates")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCleanDupes = false }) { Text("Cancel") }
            },
        )
    }
}

private fun buildDuplicateCandidates(scanResult: StorageScanResult?): List<DiscoveredFile> {
    if (scanResult == null) return emptyList()
    return (
        scanResult.mediaFiles +
            scanResult.vaultFiles +
            scanResult.archiveFiles +
            scanResult.audioFiles +
            scanResult.docFiles +
            scanResult.apkFiles +
            scanResult.largeFiles
        ).distinctBy { it.path }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompressSourcePickerSheet(
    scanResult: StorageScanResult?,
    format: ArchiveFormat,
    onDismiss: () -> Unit,
    onPickSource: (File) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val candidates = remember(scanResult) {
        val standard = listOf(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
        )
        val discovered = scanResult?.topFolders.orEmpty().map { File(it.path) }
        (standard + discovered)
            .distinctBy { it.absolutePath }
            .filter { it.exists() && it.isDirectory }
            .take(15)
    }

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
            Text(
                text = "Compress Folder (${format.label})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Pick a folder to package into a ${format.extension} archive (or select specific files in the Files tab).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(candidates, key = { it.absolutePath }) { dir ->
                    FileListRow(
                        title = dir.name.ifEmpty { dir.absolutePath },
                        subtitle = dir.absolutePath,
                        trailingMeta = "",
                        icon = Icons.Rounded.Folder,
                        iconTint = MaterialTheme.colorScheme.primary,
                        onClick = { onPickSource(dir) },
                        onLongClick = { onPickSource(dir) },
                        onMoreClick = { onPickSource(dir) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExtractArchivePickerSheet(
    archiveFiles: List<DiscoveredFile>,
    onDismiss: () -> Unit,
    onPickArchive: (File) -> Unit,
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
            Text(
                text = "Extract Archive (${archiveFiles.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(archiveFiles, key = { it.path }) { item ->
                    val file = remember(item.path) { File(item.path) }
                    FileListRow(
                        title = item.fileName,
                        subtitle = item.folderPath,
                        trailingMeta = formatBytes(item.sizeBytes),
                        icon = Icons.Rounded.FolderZip,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        onClick = { onPickArchive(file) },
                        onLongClick = { onPickArchive(file) },
                        onMoreClick = { onPickArchive(file) },
                    )
                }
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
private fun BackupScanProgressBanner(
    scanProgressFlow: StateFlow<ScanProgressSnapshot>,
) {
    val scanProgress by scanProgressFlow.collectAsState()
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 6.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Indexing ${scanProgress.count} files${if (scanProgress.folderLabel.isNotBlank()) " · ${scanProgress.folderLabel}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AnimatedWavyProgressBar(
                progress = 0.58f,
                active = true,
                activeColor = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
