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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lilystation.app.engine.ArchiveEngine
import com.lilystation.app.engine.FavoriteSession
import com.lilystation.app.engine.FavoritesStore
import com.lilystation.app.engine.FileOpsEngine
import com.lilystation.app.engine.MediaItemRecord
import com.lilystation.app.engine.MediaStoreRepository
import com.lilystation.app.engine.PinnedFoldersStore
import com.lilystation.app.engine.TrashEngine
import com.lilystation.app.engine.TrashEntry
import com.lilystation.app.preview.FileDetailsSheet
import com.lilystation.app.preview.FilePreviewDialog
import com.lilystation.app.preview.GalleryMediaItem
import com.lilystation.app.preview.GalleryProEngine
import com.lilystation.app.preview.GlobalAudioPlayer
import com.lilystation.app.preview.MediaGalleryViewer
import com.lilystation.app.preview.PersistentMiniAudioBar
import com.lilystation.app.preview.ThumbnailCache
import com.lilystation.app.util.AndroidFileIntents
import com.lilystation.app.util.LilyDiagnostics
import com.lilystation.core.designsystem.component.FloatingNavItem
import com.lilystation.core.designsystem.component.FloatingPillNavBar
import com.lilystation.core.designsystem.component.IconFilterChip
import com.lilystation.core.designsystem.theme.LilyMotion
import com.lilystation.core.designsystem.theme.LilyPersonalization
import com.lilystation.core.model.ArchiveFormat
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.ScanRulesConfig
import com.lilystation.core.model.StorageScanResult
import com.lilystation.core.model.StorageScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private enum class LilyTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    FILES("Files", Icons.Rounded.Folder),
    MEDIA("Media", Icons.Rounded.PermMedia),
    BACKUP("Backup", Icons.Rounded.CloudUpload),
    VAULT("Vault", Icons.Rounded.Lock),
}

data class ScanProgressSnapshot(
    val count: Int = 0,
    val folderLabel: String = "",
)

private data class CompressRequest(
    val sources: List<File>,
    val destDir: File,
    val initialFormat: ArchiveFormat = ArchiveFormat.TAR_ZST,
)

private data class ExtractRequest(
    val archiveFile: File,
    val destDir: File,
)

private data class VideoTrimRequest(
    val file: File,
    val durationMs: Long,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LilyStationApp(
    personalization: LilyPersonalization = LilyPersonalization(),
    committedPersonalization: LilyPersonalization = LilyPersonalization(),
    onPreviewPersonalization: (LilyPersonalization?) -> Unit = {},
    onCommitPersonalization: (LilyPersonalization) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val storageRoot = remember { Environment.getExternalStorageDirectory() }

    var activeTab by remember { mutableStateOf(LilyTab.HOME) }
    var hasStorageAccess by remember { mutableStateOf(checkStorageAccess(context)) }
    var scanConfig by remember { mutableStateOf(ScanRulesConfig()) }
    var scanTrigger by remember { mutableIntStateOf(0) }
    var fsRevision by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(false) }

    // Thread-safe progress channel updated from Dispatchers.IO inside StorageScanner.scan
    val scanProgressFlow = remember { MutableStateFlow(ScanProgressSnapshot()) }
    val saveableStateHolder = rememberSaveableStateHolder()

    var scanResult by remember { mutableStateOf<StorageScanResult?>(null) }
    var mediaStoreItems by remember { mutableStateOf<List<MediaItemRecord>>(emptyList()) }
    var deviceStats by remember { mutableStateOf(DeviceStorageStats(0L, 0L, 0L)) }

    // Cross-tab navigation & explorer state
    var explorerDir by remember { mutableStateOf(storageRoot) }
    var explorerSearchVisible by remember { mutableStateOf(false) }
    var vaultSearchVisible by remember { mutableStateOf(false) }
    var explorerSelectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var explorerClipboard by remember { mutableStateOf<FileClipboardState?>(null) }
    var mediaSelectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    var backupFocusSection by remember { mutableStateOf(BackupSectionTarget.OVERVIEW) }
    var isVaultUnlocked by remember { mutableStateOf(false) }

    // App bar & FAB menus
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var fabMenuExpanded by remember { mutableStateOf(false) }
    var showAppearanceScreen by remember { mutableStateOf(false) }
    var showFavoritesScreen by remember { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }

    // Shared dialogs & sheets
    var galleryState by remember { mutableStateOf<Pair<List<GalleryMediaItem>, Int>?>(null) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewAudioQueue by remember { mutableStateOf<List<File>>(emptyList()) }
    var previewSessionFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var previewSessionInitialIndex by remember { mutableIntStateOf(0) }
    var detailsFile by remember { mutableStateOf<File?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameTargetFile by remember { mutableStateOf<File?>(null) }
    var batchRenameTargets by remember { mutableStateOf<List<File>?>(null) }
    var deleteTargetFiles by remember { mutableStateOf<List<File>?>(null) }
    var compressRequest by remember { mutableStateOf<CompressRequest?>(null) }
    var extractRequest by remember { mutableStateOf<ExtractRequest?>(null) }
    var videoTrimRequest by remember { mutableStateOf<VideoTrimRequest?>(null) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var showApkExtractorSheet by remember { mutableStateOf(false) }
    var pinnedFolders by remember { mutableStateOf<List<String>>(emptyList()) }
    var trashEntries by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }
    val globalAudioState by GlobalAudioPlayer.state.collectAsState()

    val trashTotalBytes = remember(trashEntries) { trashEntries.sumOf { it.sizeBytes } }

    LaunchedEffect(context) {
        pinnedFolders = withContext(Dispatchers.IO) { PinnedFoldersStore.list(context) }
        FavoritesStore.init(context)
    }

    LaunchedEffect(hasStorageAccess, fsRevision) {
        if (hasStorageAccess) {
            trashEntries = withContext(Dispatchers.IO) {
                TrashEngine.purgeExpired(maxAgeDays = 30, context = context)
                TrashEngine.listTrash()
            }
        }
    }

    LaunchedEffect(globalAudioState.isPlaying, globalAudioState.file) {
        while (isActive && globalAudioState.file != null && globalAudioState.isPlaying) {
            GlobalAudioPlayer.refreshProgress()
            delay(300L)
        }
    }

    var askedAudioNotificationPermission by remember { mutableStateOf(false) }
    val audioNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    val ensureNotificationPermissionForAudio: () -> Unit = {
        if (!askedAudioNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedAudioNotificationPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                audioNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val audioExtensions = remember {
        setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "amr", "mid")
    }

    val openAudioWithQueue: (File, List<File>) -> Unit = { target, queue ->
        ensureNotificationPermissionForAudio()
        val normalized = queue.ifEmpty { listOf(target) }
        val startIdx = normalized.indexOfFirst { it.absolutePath == target.absolutePath }.coerceAtLeast(0)
        GlobalAudioPlayer.playQueue(context, normalized, startIdx)
        previewSessionFiles = emptyList()
        previewSessionInitialIndex = 0
        previewAudioQueue = normalized
        previewFile = target
    }

    val openSinglePreview: (File) -> Unit = { target ->
        val ext = target.extension.lowercase(Locale.ROOT)
        if (ext in ThumbnailCache.imageExtensions || ext in ThumbnailCache.videoExtensions) {
            val targetPath = target.absolutePath
            val parentPath = target.parentFile?.absolutePath
            val siblings = if (parentPath != null && mediaStoreItems.isNotEmpty()) {
                mediaStoreItems
                    .filter {
                        (it.category == FileCategory.IMAGES || it.category == FileCategory.VIDEOS) &&
                            File(it.path).parentFile?.absolutePath == parentPath
                    }
                    .map { rec ->
                        GalleryMediaItem(
                            file = File(rec.path),
                            lastModifiedMs = rec.lastModifiedMs,
                            sizeBytes = rec.sizeBytes,
                            durationMs = rec.durationMs,
                            contentUri = rec.contentUri,
                        )
                    }
            } else {
                emptyList()
            }
            val siblingIdx = siblings.indexOfFirst { it.file.absolutePath == targetPath }
            if (siblings.isNotEmpty() && siblingIdx >= 0) {
                galleryState = siblings to siblingIdx
            } else {
                galleryState = listOf(
                    GalleryMediaItem(
                        file = target,
                        contentUri = ThumbnailCache.uriForPath(targetPath),
                    ),
                ) to 0
            }
        } else if (ext in audioExtensions) {
            scope.launch {
                val siblings = withContext(Dispatchers.IO) {
                    target.parentFile
                        ?.listFiles()
                        ?.filter { it.isFile && it.extension.lowercase(Locale.ROOT) in audioExtensions }
                        ?.sortedBy { it.name.lowercase(Locale.ROOT) }
                        ?: listOf(target)
                }
                openAudioWithQueue(target, siblings)
            }
        } else {
            previewSessionFiles = emptyList()
            previewSessionInitialIndex = 0
            previewAudioQueue = emptyList()
            previewFile = target
        }
    }

    val showMessage: (String) -> Unit = remember(scope, snackbarHostState) {
        { message ->
            scope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val manageStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        hasStorageAccess = checkStorageAccess(context)
        if (hasStorageAccess) {
            scanTrigger++
            fsRevision++
        }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasStorageAccess = results.values.any { it } && checkStorageAccess(context)
        if (hasStorageAccess) {
            scanTrigger++
            fsRevision++
        }
    }

    val requestStoragePermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val packageUri = Uri.parse("package:${context.packageName}")
            val launched = runCatching {
                manageStorageLauncher.launch(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri),
                )
            }.isSuccess || runCatching {
                manageStorageLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }.isSuccess || runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess || runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.isSuccess
            if (!launched) {
                showMessage("Open system Settings to grant All Files Access")
            }
        } else {
            runCatching {
                legacyPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    ),
                )
            }.onFailure {
                showMessage("Unable to open permission dialog: ${it.message ?: "error"}")
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val grantedNow = checkStorageAccess(context)
                if (grantedNow && !hasStorageAccess) {
                    hasStorageAccess = true
                    scanTrigger++
                    fsRevision++
                } else if (grantedNow != hasStorageAccess) {
                    hasStorageAccess = grantedNow
                }
            } else if (event == Lifecycle.Event.ON_STOP && isVaultUnlocked) {
                isVaultUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasStorageAccess, scanTrigger, fsRevision) {
        deviceStats = withContext(Dispatchers.IO) {
            readDeviceStorageStats(storageRoot)
        }
    }

    LaunchedEffect(hasStorageAccess, scanTrigger, scanConfig) {
        if (!hasStorageAccess) return@LaunchedEffect
        isScanning = true
        scanProgressFlow.value = ScanProgressSnapshot(0, "")
        try {
            val result = withContext(Dispatchers.IO) {
                StorageScanner.scan(
                    root = storageRoot,
                    config = scanConfig,
                    onProgress = { count, folder ->
                        scanProgressFlow.value = ScanProgressSnapshot(count, folder)
                    },
                )
            }
            scanResult = result
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            showMessage("Scan failed: ${t.message ?: "storage error"}")
        } finally {
            isScanning = false
        }
    }

    LaunchedEffect(hasStorageAccess, scanTrigger, fsRevision, scanConfig.enablePlatformEnrichment) {
        if (!hasStorageAccess) {
            mediaStoreItems = emptyList()
            return@LaunchedEffect
        }
        mediaStoreItems = MediaStoreRepository.queryAllMedia(
            context = context,
            enableEnrichment = scanConfig.enablePlatformEnrichment,
        )
    }

    val refreshAfterFsMutation: () -> Unit = {
        fsRevision++
        scanTrigger++
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = when (activeTab) {
                                LilyTab.HOME -> "Lily Station"
                                LilyTab.FILES -> "Files"
                                LilyTab.MEDIA -> "Media Hub"
                                LilyTab.BACKUP -> "Backup & Clean"
                                LilyTab.VAULT -> "Vault"
                            },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            onClick = {
                                if (!hasStorageAccess) {
                                    requestStoragePermission()
                                } else {
                                    val count = scanResult?.totalScannedFiles ?: 0
                                    showMessage(
                                        if (isScanning) {
                                            "Scanning storage (${scanProgressFlow.value.count} files)..."
                                        } else {
                                            "Storage ready • $count files indexed"
                                        },
                                    )
                                }
                            },
                            color = if (hasStorageAccess) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            shape = CircleShape,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(11.dp),
                                        strokeWidth = 1.8.dp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .background(
                                                color = if (hasStorageAccess) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                },
                                                shape = CircleShape,
                                            ),
                                    )
                                }
                                Text(
                                    text = when {
                                        !hasStorageAccess -> "Grant"
                                        isScanning -> "Scan"
                                        else -> "Ready"
                                    },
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
                        TopBarCapturingRecBadge(
                            onStopAndSave = {
                                scope.launch {
                                    LilyDiagnostics.stopAndSaveCapture(context)
                                        .onSuccess { logFile -> showMessage("Log saved: ${logFile.absolutePath}") }
                                        .onFailure { err -> showMessage("Log save failed: ${err.message}") }
                                }
                            },
                        )
                    }
                },
                actions = {
                    if (activeTab != LilyTab.MEDIA) {
                        IconButton(
                            onClick = {
                                when (activeTab) {
                                    LilyTab.FILES -> explorerSearchVisible = !explorerSearchVisible
                                    LilyTab.VAULT -> vaultSearchVisible = !vaultSearchVisible
                                    else -> {
                                        explorerSearchVisible = true
                                        activeTab = LilyTab.FILES
                                    }
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search files")
                        }
                    }

                    Box {
                        IconButton(onClick = { overflowMenuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rescan Storage") },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    if (hasStorageAccess) {
                                        scanTrigger++
                                        fsRevision++
                                    } else {
                                        requestStoragePermission()
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Storage Permissions") },
                                leadingIcon = { Icon(Icons.Rounded.Security, contentDescription = null) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    requestStoragePermission()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Appearance & Theme") },
                                leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showAppearanceScreen = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Thumbnail Cache") },
                                leadingIcon = { Icon(Icons.Rounded.CleaningServices, contentDescription = null) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    ThumbnailCache.clear()
                                    GalleryProEngine.clearCache()
                                    showMessage("Thumbnail cache cleared")
                                },
                            )
                            val isCapturingLog by LilyDiagnostics.isCapturing.collectAsState()
                            DropdownMenuItem(
                                text = {
                                    Text(if (isCapturingLog) "Stop & Save Log" else "Start Log Capture")
                                },
                                leadingIcon = { Icon(Icons.Rounded.BugReport, contentDescription = null) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    if (!isCapturingLog) {
                                        LilyDiagnostics.startCapture(context)
                                        showMessage("Log capture started (● REC)")
                                    } else {
                                        scope.launch {
                                            LilyDiagnostics.stopAndSaveCapture(context)
                                                .onSuccess { logFile ->
                                                    showMessage("Log saved: ${logFile.absolutePath}")
                                                }
                                                .onFailure { err ->
                                                    showMessage("Log dump failed: ${err.message}")
                                                }
                                        }
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("About & Licenses") },
                                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showAboutSheet = true
                                },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        floatingActionButton = {
            if (activeTab == LilyTab.FILES && hasStorageAccess) {
                Box {
                    FloatingActionButton(
                        onClick = { fabMenuExpanded = true },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Folder or Compress")
                    }
                    DropdownMenu(
                        expanded = fabMenuExpanded,
                        onDismissRequest = { fabMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("New Folder") },
                            leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                            onClick = {
                                fabMenuExpanded = false
                                showCreateFolderDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                val label = if (explorerSelectedPaths.isNotEmpty()) {
                                    "Compress Selected (${explorerSelectedPaths.size})"
                                } else {
                                    "Compress Current Folder"
                                }
                                Text(label)
                            },
                            leadingIcon = { Icon(Icons.Rounded.FolderZip, contentDescription = null) },
                            onClick = {
                                fabMenuExpanded = false
                                scope.launch {
                                    val targets = withContext(Dispatchers.IO) {
                                        if (explorerSelectedPaths.isNotEmpty()) {
                                            explorerSelectedPaths.map { File(it) }.filter { it.exists() }
                                        } else {
                                            listOf(explorerDir)
                                        }
                                    }
                                    if (targets.isNotEmpty()) {
                                        val dest = if (targets.size == 1 && targets.first() == explorerDir) {
                                            explorerDir.parentFile ?: storageRoot
                                        } else {
                                            explorerDir
                                        }
                                        compressRequest = CompressRequest(targets, dest)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        },
        bottomBar = {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                ),
                            ),
                        ),
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.animation.AnimatedVisibility(visible = globalAudioState.file != null) {
                        PersistentMiniAudioBar(
                            state = globalAudioState,
                            onTogglePlayPause = { GlobalAudioPlayer.togglePlayPause() },
                            onSkipNext = { GlobalAudioPlayer.skipToNext() },
                            onSkipPrevious = { GlobalAudioPlayer.skipToPrevious() },
                            onOpenFull = {
                                globalAudioState.file?.let { currentTrack ->
                                    previewSessionFiles = emptyList()
                                    previewSessionInitialIndex = 0
                                    previewAudioQueue = globalAudioState.queue
                                    previewFile = currentTrack
                                }
                            },
                            onClose = { GlobalAudioPlayer.stopAndClear() },
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    FloatingPillNavBar(
                        items = remember {
                            LilyTab.entries.map { FloatingNavItem(label = it.label, icon = it.icon) }
                        },
                        selectedIndex = activeTab.ordinal,
                        onSelect = { idx -> activeTab = LilyTab.entries[idx] },
                        navScale = personalization.navScale,
                        navLabelMode = personalization.navLabelMode,
                    )
                }
            }
        },
    ) { innerPadding ->
        val bottomDockPadding = innerPadding.calculateBottomPadding()
        AnimatedContent(
            targetState = activeTab,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (slideInHorizontally(LilyMotion.SpatialIntOffsetSpring) { fullW ->
                    if (forward) fullW / 6 else -fullW / 6
                } + fadeIn(LilyMotion.EffectsSpring)) togetherWith
                    (slideOutHorizontally(LilyMotion.SpatialIntOffsetSpring) { fullW ->
                        if (forward) -fullW / 8 else fullW / 8
                    } + fadeOut(LilyMotion.EffectsSpring))
            },
            label = "tabTransition",
        ) { tab ->
            saveableStateHolder.SaveableStateProvider(tab) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    when (tab) {
                        LilyTab.HOME -> HomeScreen(
                            hasStorageAccess = hasStorageAccess,
                            isScanning = isScanning,
                            scanProgressFlow = scanProgressFlow,
                            scanResult = scanResult,
                            deviceStats = deviceStats,
                            showHomeBanner = personalization.showHomeBanner,
                            customBannerPath = personalization.customBannerPath,
                            onOpenAppearance = { showAppearanceScreen = true },
                            onOpenFavorites = { showFavoritesScreen = true },
                            onRequestPermission = requestStoragePermission,
                            onNavigateFiles = { folderPath ->
                                scope.launch {
                                    val target = folderPath?.let { File(it) }
                                    val valid = target != null && withContext(Dispatchers.IO) {
                                        target.exists() && target.isDirectory
                                    }
                                    if (valid && target != null) {
                                        explorerDir = target
                                    }
                                    explorerSelectedPaths = emptySet()
                                    activeTab = LilyTab.FILES
                                }
                            },
                        onNavigateMedia = { category ->
                            mediaSelectedCategory = category
                            activeTab = LilyTab.MEDIA
                        },
                        onNavigateBackup = { targetSection ->
                            backupFocusSection = targetSection
                            activeTab = LilyTab.BACKUP
                        },
                        onNavigateVault = { activeTab = LilyTab.VAULT },
                        onPreviewFile = openSinglePreview,
                        onShowDetails = { detailsFile = it },
                        pinnedFolders = pinnedFolders,
                        trashCount = trashEntries.size,
                        trashBytes = trashTotalBytes,
                        onUnpinFolder = { path ->
                            pinnedFolders = PinnedFoldersStore.remove(context, path)
                        },
                        onOpenTrash = { showTrashSheet = true },
                        onOpenApkExtractor = { showApkExtractorSheet = true },
                        bottomBarPadding = bottomDockPadding,
                    )

                    LilyTab.FILES -> FilesExplorerScreen(
                        hasStorageAccess = hasStorageAccess,
                        currentDir = explorerDir,
                        rootDir = storageRoot,
                        fsRevision = fsRevision,
                        searchVisible = explorerSearchVisible,
                        clipboard = explorerClipboard,
                        selectedPaths = explorerSelectedPaths,
                        onSelectedPathsChange = { explorerSelectedPaths = it },
                        onNavigateDir = { explorerDir = it },
                        onRequestPermission = requestStoragePermission,
                        onPreviewFile = openSinglePreview,
                        onOpenGallery = { items, index -> galleryState = items to index },
                        onShowDetails = { detailsFile = it },
                        onRequestRename = { renameTargetFile = it },
                        onRequestCompress = { sources, dest ->
                            compressRequest = CompressRequest(sources, dest)
                        },
                        onRequestExtract = { archive, dest ->
                            extractRequest = ExtractRequest(archive, dest)
                        },
                        onRequestDelete = { deleteTargetFiles = it },
                        onSetClipboard = { explorerClipboard = it },
                        onPasteHere = { clip, dest ->
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    if (clip.isMove) {
                                        FileOpsEngine.moveTo(clip.files, dest, overwrite = false)
                                    } else {
                                        FileOpsEngine.copyTo(clip.files, dest, overwrite = false)
                                    }
                                }
                                result.onSuccess { count ->
                                    explorerClipboard = null
                                    refreshAfterFsMutation()
                                    showMessage(
                                        if (clip.isMove) "Moved $count item(s)" else "Copied $count item(s)",
                                    )
                                }.onFailure { err ->
                                    showMessage("Operation failed: ${err.message}")
                                }
                            }
                        },
                        onShowMessage = showMessage,
                        isPinned = explorerDir.absolutePath in pinnedFolders,
                        pinnedFolders = pinnedFolders,
                        onTogglePinDir = { dir ->
                            val wasPinned = dir.absolutePath in pinnedFolders
                            pinnedFolders = PinnedFoldersStore.togglePin(context, dir.absolutePath)
                            showMessage(if (wasPinned) "Unpinned ${dir.name}" else "Pinned ${dir.name} to Home")
                        },
                        onRequestBatchRename = { targets ->
                            batchRenameTargets = targets
                        },
                        onPlayAudioQueue = openAudioWithQueue,
                        bottomBarPadding = bottomDockPadding,
                    )

                    LilyTab.MEDIA -> MediaScreen(
                        hasStorageAccess = hasStorageAccess,
                        mediaStoreItems = mediaStoreItems,
                        scanResult = scanResult,
                        selectedCategory = mediaSelectedCategory,
                        onSelectCategory = { mediaSelectedCategory = it },
                        onRequestPermission = requestStoragePermission,
                        onPreviewFile = openSinglePreview,
                        onOpenGallery = { items, index -> galleryState = items to index },
                        onShowDetails = { detailsFile = it },
                        onPlayAudioQueue = openAudioWithQueue,
                        onCopyFiles = { files ->
                            explorerClipboard = FileClipboardState(files, isMove = false)
                            activeTab = LilyTab.FILES
                            showMessage("Copied ${files.size} media item(s) — pick destination folder and tap Paste Here")
                        },
                        onMoveFiles = { files ->
                            explorerClipboard = FileClipboardState(files, isMove = true)
                            activeTab = LilyTab.FILES
                            showMessage("Ready to move ${files.size} media item(s) — pick destination folder and tap Paste Here")
                        },
                        onCompressFiles = { files ->
                            val dest = files.firstOrNull()?.parentFile ?: storageRoot
                            compressRequest = CompressRequest(files, dest)
                        },
                        onBatchRenameFiles = { files ->
                            batchRenameTargets = files
                        },
                        onShareFiles = { files ->
                            AndroidFileIntents.shareFiles(context, files)
                        },
                        onDeleteFiles = { files ->
                            deleteTargetFiles = files
                        },
                        bottomBarPadding = bottomDockPadding,
                    )

                    LilyTab.BACKUP -> BackupArchiveScreen(
                        hasStorageAccess = hasStorageAccess,
                        isScanning = isScanning,
                        scanProgressFlow = scanProgressFlow,
                        scanResult = scanResult,
                        scanConfig = scanConfig,
                        focusSection = backupFocusSection,
                        onClearFocusSection = { backupFocusSection = BackupSectionTarget.OVERVIEW },
                        onUpdateConfig = { scanConfig = it },
                        onRequestPermission = requestStoragePermission,
                        onPreviewFile = openSinglePreview,
                        onShowDetails = { detailsFile = it },
                        onRequestCompress = { sources, dest, format ->
                            compressRequest = CompressRequest(sources, dest, format)
                        },
                        onRequestExtract = { archive, dest ->
                            extractRequest = ExtractRequest(archive, dest)
                        },
                        onFilesystemChanged = refreshAfterFsMutation,
                        onShowMessage = showMessage,
                        trashCount = trashEntries.size,
                        trashBytes = trashTotalBytes,
                        onOpenTrash = { showTrashSheet = true },
                        onOpenApkExtractor = { showApkExtractorSheet = true },
                        onMoveToTrash = { files ->
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    TrashEngine.moveToTrash(files, context = context)
                                }
                                res.onSuccess { count ->
                                    FavoritesStore.removeAll(files.map { it.absolutePath })
                                    refreshAfterFsMutation()
                                    showMessage("Moved $count item(s) to Recycle Bin")
                                }.onFailure { err ->
                                    showMessage("Move to Trash failed: ${err.message}")
                                }
                            }
                        },
                        bottomBarPadding = bottomDockPadding,
                    )

                    LilyTab.VAULT -> VaultScreen(
                        hasStorageAccess = hasStorageAccess,
                        scanResult = scanResult,
                        isVaultUnlocked = isVaultUnlocked,
                        searchVisible = vaultSearchVisible,
                        onSetVaultUnlocked = { isVaultUnlocked = it },
                        onRequestPermission = requestStoragePermission,
                        onPreviewFile = openSinglePreview,
                        onShowDetails = { detailsFile = it },
                        onMoveToTrash = { files ->
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    TrashEngine.moveToTrash(files, context = context)
                                }
                                res.onSuccess { count ->
                                    FavoritesStore.removeAll(files.map { it.absolutePath })
                                    refreshAfterFsMutation()
                                    showMessage("Moved $count item(s) to Recycle Bin")
                                }.onFailure { err ->
                                    showMessage("Move to Trash failed: ${err.message}")
                                }
                            }
                        },
                        onShowMessage = showMessage,
                        bottomBarPadding = bottomDockPadding,
                    )
                    }
                }
            }
        }
    }

        // Full-screen Swipeable Photo & Video Gallery Viewer (ExoPlayer + Pro Engine)
        galleryState?.let { (items, initialIndex) ->
            MediaGalleryViewer(
                items = items,
                initialIndex = initialIndex,
                onDismiss = { galleryState = null },
                onShowDetails = { file ->
                    detailsFile = file
                },
                onShare = { file -> AndroidFileIntents.shareFiles(context, listOf(file)) },
                onCleanShare = { file ->
                    scope.launch {
                        GalleryProEngine.createCleanShareCopy(context, file)
                            .onSuccess { cleanFile ->
                                AndroidFileIntents.shareFiles(context, listOf(cleanFile))
                                showMessage("Shared clean copy (EXIF/GPS stripped)")
                            }
                            .onFailure { err ->
                                showMessage("Clean share failed: ${err.message}")
                            }
                    }
                },
                onOpenExternal = { file -> AndroidFileIntents.openFile(context, file) },
                onRequestDelete = { file ->
                    deleteTargetFiles = listOf(file)
                },
                onCaptureVideoFrame = { file, positionMs ->
                    scope.launch {
                        GalleryProEngine.captureVideoFrame(context, file, positionMs)
                            .onSuccess { frameFile ->
                                refreshAfterFsMutation()
                                showMessage("Saved frame: ${frameFile.name}")
                            }
                            .onFailure { err ->
                                showMessage("Frame capture failed: ${err.message}")
                            }
                    }
                },
                onVideoFrameSaved = {
                    refreshAfterFsMutation()
                },
                onRequestVideoTrim = { file, durationMs ->
                    videoTrimRequest = VideoTrimRequest(file, durationMs)
                },
                onToggleFavorite = { targetFile ->
                    scope.launch {
                        val added = FavoritesStore.toggle(targetFile)
                        showMessage(
                            if (added) {
                                "Added '${targetFile.name}' to Favorites"
                            } else {
                                "Removed '${targetFile.name}' from Favorites"
                            },
                        )
                    }
                },
            )
        }

        // Shared Preview Overlay (PDF, Audio, Text, Archive, APK, Fallback)
        previewFile?.let { file ->
            FilePreviewDialog(
                file = file,
                audioQueue = previewAudioQueue,
                sessionFiles = previewSessionFiles,
                initialSessionIndex = previewSessionInitialIndex,
                onDismiss = {
                    previewFile = null
                    previewSessionFiles = emptyList()
                    previewSessionInitialIndex = 0
                },
                onOpenExternal = { AndroidFileIntents.openFile(context, it) },
                onShare = { AndroidFileIntents.shareFiles(context, listOf(it)) },
                onShowDetails = {
                    previewFile = null
                    previewSessionFiles = emptyList()
                    previewSessionInitialIndex = 0
                    detailsFile = it
                },
                onExtractRequest = { archive ->
                    previewFile = null
                    previewSessionFiles = emptyList()
                    previewSessionInitialIndex = 0
                    extractRequest = ExtractRequest(
                        archiveFile = archive,
                        destDir = archive.parentFile ?: explorerDir,
                    )
                },
                onToggleFavorite = { targetFile ->
                    scope.launch {
                        val added = FavoritesStore.toggle(targetFile)
                        showMessage(
                            if (added) {
                                "Added '${targetFile.name}' to Favorites"
                            } else {
                                "Removed '${targetFile.name}' from Favorites"
                            },
                        )
                    }
                },
            )
        }

        if (showFavoritesScreen) {
            FavoritesScreen(
                onDismiss = { showFavoritesScreen = false },
                onOpenSessionItem = { session, sessionItems, index ->
                    when (session) {
                        FavoriteSession.MEDIA -> {
                            val galleryItems = sessionItems.map { fav ->
                                GalleryMediaItem(
                                    file = File(fav.path),
                                    lastModifiedMs = fav.lastModifiedMs,
                                    sizeBytes = fav.sizeBytes,
                                    contentUri = ThumbnailCache.uriForPath(fav.path),
                                )
                            }
                            if (galleryItems.isNotEmpty()) {
                                galleryState = galleryItems to index.coerceIn(0, galleryItems.lastIndex)
                            }
                        }
                        FavoriteSession.NON_MEDIA,
                        FavoriteSession.ALL, -> {
                            val sessionFiles = sessionItems.map { File(it.path) }
                            val safeIndex = index.coerceIn(0, (sessionFiles.size - 1).coerceAtLeast(0))
                            val target = sessionFiles.getOrNull(safeIndex)
                            if (target != null) {
                                val sessionAudioQueue = sessionFiles.filter {
                                    it.extension.lowercase(Locale.ROOT) in audioExtensions
                                }
                                previewSessionFiles = sessionFiles
                                previewSessionInitialIndex = safeIndex
                                previewAudioQueue = sessionAudioQueue
                                previewFile = target
                            }
                        }
                    }
                },
                onShowDetails = { detailsFile = it },
                onShowMessage = showMessage,
            )
        }

        // AZenith-inspired Live Personalization & Theme Editor
        if (showAppearanceScreen) {
            AppearanceScreen(
                committed = committedPersonalization,
                current = personalization,
                onPreviewChange = onPreviewPersonalization,
                onCommit = onCommitPersonalization,
                onDismiss = { showAppearanceScreen = false },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .zIndex(20f),
        )
    }

    if (showAboutSheet) {
        AboutCreditsSheet(
            onDismiss = { showAboutSheet = false },
            onDumpLogs = {
                scope.launch {
                    LilyDiagnostics.dumpDiagnosticLog(context)
                        .onSuccess { logFile ->
                            showMessage("Log saved: ${logFile.absolutePath}")
                        }
                        .onFailure { err ->
                            showMessage("Log dump failed: ${err.message}")
                        }
                }
            },
        )
    }

    // Shared Details Sheet
    detailsFile?.let { file ->
        FileDetailsSheet(
            file = file,
            onDismiss = { detailsFile = null },
            onPreview = {
                detailsFile = null
                openSinglePreview(it)
            },
            onRename = {
                detailsFile = null
                renameTargetFile = it
            },
            onCompress = {
                detailsFile = null
                compressRequest = CompressRequest(
                    sources = listOf(it),
                    destDir = it.parentFile ?: explorerDir,
                )
            },
            onShare = { AndroidFileIntents.shareFiles(context, listOf(it)) },
            onDelete = {
                detailsFile = null
                deleteTargetFiles = listOf(it)
            },
        )
    }

    // Create Folder Dialog
    if (showCreateFolderDialog) {
        CreateFolderDialog(
            parentDir = explorerDir,
            onDismiss = { showCreateFolderDialog = false },
            onCreate = { folderName ->
                showCreateFolderDialog = false
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        FileOpsEngine.createFolder(explorerDir, folderName)
                    }
                    result.onSuccess { created ->
                        refreshAfterFsMutation()
                        showMessage("Created folder '${created.name}'")
                    }.onFailure { err ->
                        showMessage("Cannot create folder: ${err.message}")
                    }
                }
            },
        )
    }

    // Rename Dialog
    renameTargetFile?.let { target ->
        RenameFileDialog(
            target = target,
            onDismiss = { renameTargetFile = null },
            onConfirm = { newName ->
                renameTargetFile = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        FileOpsEngine.rename(target, newName)
                    }
                    result.onSuccess { renamed ->
                        FavoritesStore.renamePath(target.absolutePath, renamed)
                        explorerSelectedPaths = emptySet()
                        galleryState = galleryState?.let { (curItems, curIdx) ->
                            val updated = curItems.map { item ->
                                if (item.file.absolutePath == target.absolutePath) {
                                    item.copy(file = renamed)
                                } else {
                                    item
                                }
                            }
                            updated to curIdx
                        }
                        refreshAfterFsMutation()
                        showMessage("Renamed to '${renamed.name}'")
                    }.onFailure { err ->
                        showMessage("Rename failed: ${err.message}")
                    }
                }
            },
        )
    }

    // Delete Confirmation Dialog (supports safe 30-day Trash or Permanent Delete)
    deleteTargetFiles?.let { targets ->
        DeleteConfirmDialog(
            targets = targets,
            onDismiss = { deleteTargetFiles = null },
            onMoveToTrash = {
                deleteTargetFiles = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        TrashEngine.moveToTrash(targets, context = context)
                    }
                    result.onSuccess { count ->
                        val deletedPaths = targets.map { it.absolutePath }.toSet()
                        FavoritesStore.removeAll(deletedPaths)
                        explorerSelectedPaths = emptySet()
                        galleryState = galleryState?.let { (curItems, curIdx) ->
                            val remaining = curItems.filterNot { it.file.absolutePath in deletedPaths }
                            if (remaining.isEmpty()) null else remaining to curIdx.coerceIn(0, remaining.lastIndex)
                        }
                        refreshAfterFsMutation()
                        showMessage("Moved $count item(s) to Recycle Bin (30d)")
                    }.onFailure { err ->
                        showMessage("Move to Trash failed: ${err.message}")
                    }
                }
            },
            onDeleteForever = {
                deleteTargetFiles = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        FileOpsEngine.deleteAll(targets)
                    }
                    result.onSuccess { count ->
                        val deletedPaths = targets.map { it.absolutePath }.toSet()
                        FavoritesStore.removeAll(deletedPaths)
                        explorerSelectedPaths = emptySet()
                        galleryState = galleryState?.let { (curItems, curIdx) ->
                            val remaining = curItems.filterNot { it.file.absolutePath in deletedPaths }
                            if (remaining.isEmpty()) {
                                null
                            } else {
                                remaining to curIdx.coerceIn(0, remaining.lastIndex)
                            }
                        }
                        refreshAfterFsMutation()
                        showMessage("Permanently deleted $count item(s)")
                    }.onFailure { err ->
                        showMessage("Delete failed: ${err.message}")
                    }
                }
            },
        )
    }

    batchRenameTargets?.let { targets ->
        BatchRenameDialog(
            targets = targets,
            onDismiss = { batchRenameTargets = null },
            onComplete = { count ->
                batchRenameTargets = null
                explorerSelectedPaths = emptySet()
                refreshAfterFsMutation()
                showMessage("Batch renamed $count item(s)")
            },
            onError = showMessage,
        )
    }

    if (showTrashSheet) {
        TrashManagerSheet(
            entries = trashEntries,
            onRestore = { entry ->
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        TrashEngine.restore(listOf(entry), context = context)
                    }
                    res.onSuccess {
                        refreshAfterFsMutation()
                        showMessage("Restored '${entry.originalName}'")
                    }.onFailure { err ->
                        showMessage("Restore failed: ${err.message}")
                    }
                }
            },
            onDeleteForever = { entry ->
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        TrashEngine.deletePermanently(listOf(entry), context = context)
                    }
                    res.onSuccess {
                        refreshAfterFsMutation()
                        showMessage("Deleted '${entry.originalName}' permanently")
                    }.onFailure { err ->
                        showMessage("Delete failed: ${err.message}")
                    }
                }
            },
            onEmptyTrash = {
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        TrashEngine.emptyTrash(context = context)
                    }
                    res.onSuccess { count ->
                        refreshAfterFsMutation()
                        showMessage("Emptied $count item(s) from Recycle Bin")
                    }.onFailure { err ->
                        showMessage("Empty Trash failed: ${err.message}")
                    }
                }
            },
            onDismiss = { showTrashSheet = false },
        )
    }

    if (showApkExtractorSheet) {
        ApkExtractorSheet(
            onExtracted = { outFile ->
                refreshAfterFsMutation()
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "Extracted APK: ${outFile.name}",
                        actionLabel = "Install",
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        AndroidFileIntents.installApk(context, outFile)
                    }
                }
            },
            onError = showMessage,
            onDismiss = { showApkExtractorSheet = false },
        )
    }

    // Compression Dialog with live progress
    compressRequest?.let { req ->
        CompressActionDialog(
            request = req,
            onDismiss = { compressRequest = null },
            onComplete = { message ->
                compressRequest = null
                explorerSelectedPaths = emptySet()
                refreshAfterFsMutation()
                showMessage(message)
            },
            onError = { message ->
                showMessage(message)
            },
        )
    }

    // Lossless Video Trim / Mute Dialog
    videoTrimRequest?.let { req ->
        VideoTrimDialog(
            request = req,
            onDismiss = { videoTrimRequest = null },
            onExportSuccess = { outFile ->
                videoTrimRequest = null
                refreshAfterFsMutation()
                showMessage("Exported clip: ${outFile.name}")
            },
            onError = { message -> showMessage(message) },
        )
    }

    // Extraction Dialog with live progress
    extractRequest?.let { req ->
        ExtractActionDialog(
            request = req,
            onDismiss = { extractRequest = null },
            onComplete = { message ->
                extractRequest = null
                refreshAfterFsMutation()
                showMessage(message)
            },
            onError = { message ->
                showMessage(message)
            },
        )
    }
}

@Composable
private fun CreateFolderDialog(
    parentDir: File,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Create inside ${parentDir.name.ifEmpty { "Internal" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name) },
                enabled = name.isNotBlank(),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun RenameFileDialog(
    target: File,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(target.absolutePath) { mutableStateOf(target.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("New name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank() && name != target.name,
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DeleteConfirmDialog(
    targets: List<File>,
    onDismiss: () -> Unit,
    onMoveToTrash: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    val label = if (targets.size == 1) {
        "'${targets.first().name}'"
    } else {
        "${targets.size} selected items"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove $label?") },
        text = {
            Text("Move to Recycle Bin (recoverable for 30 days) or permanently erase now.")
        },
        confirmButton = {
            Button(onClick = onMoveToTrash) {
                Text("Move to Trash")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = onDeleteForever) {
                    Text("Erase Forever", color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )
}

@Composable
private fun CompressActionDialog(
    request: CompressRequest,
    onDismiss: () -> Unit,
    onComplete: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val defaultBaseName = remember(request.sources) {
        if (request.sources.size == 1) {
            request.sources.first().nameWithoutExtension.ifEmpty { request.sources.first().name }
        } else {
            "lily_archive_${System.currentTimeMillis() / 1000}"
        }
    }
    var baseName by remember { mutableStateOf(defaultBaseName) }
    var format by remember { mutableStateOf(request.initialFormat) }
    var password by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    val progressFlow = remember { MutableStateFlow(0 to "") }
    val progressState by progressFlow.collectAsState()

    val supportedFormats = remember {
        listOf(
            ArchiveFormat.TAR_ZST,
            ArchiveFormat.SEVEN_Z,
            ArchiveFormat.ZIP,
            ArchiveFormat.TAR_XZ,
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        title = { Text("Compress ${request.sources.size} Item(s)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Output: ${baseName.trim().ifEmpty { "archive" }}${format.extension}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                OutlinedTextField(
                    value = baseName,
                    onValueChange = { baseName = it },
                    label = { Text("Archive name") },
                    singleLine = true,
                    enabled = !isRunning,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    supportedFormats.forEach { fmt ->
                        IconFilterChip(
                            label = fmt.label,
                            icon = Icons.Rounded.FolderZip,
                            selected = format == fmt,
                            onClick = { if (!isRunning) format = fmt },
                        )
                    }
                }

                if (format == ArchiveFormat.ZIP) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("AES-256 Password (optional)") },
                        singleLine = true,
                        enabled = !isRunning,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (isRunning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Packing (${progressState.first}): ${progressState.second}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isRunning && baseName.isNotBlank(),
                onClick = {
                    val cleanName = baseName.trim().replace('/', '_').replace('\\', '_')
                    val outFile = File(request.destDir, "$cleanName${format.extension}")
                    isRunning = true
                    progressFlow.value = 0 to "Starting..."
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            ArchiveEngine.compress(
                                sources = request.sources,
                                outputArchive = outFile,
                                format = format,
                                password = password.takeIf { format == ArchiveFormat.ZIP && it.isNotEmpty() },
                                onProgress = { count, entry ->
                                    progressFlow.value = count to entry
                                },
                            )
                        }
                        isRunning = false
                        result.onSuccess { created ->
                            onComplete("Created ${created.name} (${formatBytes(created.length())})")
                        }.onFailure { err ->
                            onError("Compression failed: ${err.message}")
                        }
                    }
                },
            ) {
                Text(if (isRunning) "Compressing..." else "Compress")
            }
        },
        dismissButton = {
            if (!isRunning) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun ExtractActionDialog(
    request: ExtractRequest,
    onDismiss: () -> Unit,
    onComplete: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var extractIntoSubfolder by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    val progressFlow = remember { MutableStateFlow(0 to "") }
    val progressState by progressFlow.collectAsState()

    val subfolderName = remember(request.archiveFile.name) {
        val name = request.archiveFile.name
        when {
            name.endsWith(".tar.zst", ignoreCase = true) -> name.dropLast(8)
            name.endsWith(".tar.xz", ignoreCase = true) -> name.dropLast(7)
            name.endsWith(".tar.gz", ignoreCase = true) -> name.dropLast(7)
            else -> request.archiveFile.nameWithoutExtension
        }.ifEmpty { "extracted" }
    }

    val targetDir = remember(extractIntoSubfolder, request.destDir, subfolderName) {
        if (extractIntoSubfolder) File(request.destDir, subfolderName) else request.destDir
    }

    val needsPasswordOption = remember(request.archiveFile.name) {
        val lower = request.archiveFile.name.lowercase()
        lower.endsWith(".zip") || lower.endsWith(".7z")
    }

    AlertDialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        title = { Text("Extract Archive") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = request.archiveFile.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Destination: ${targetDir.absolutePath}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = extractIntoSubfolder,
                        onCheckedChange = { if (!isRunning) extractIntoSubfolder = it },
                    )
                    Text(
                        text = "Extract into '$subfolderName/' folder",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (needsPasswordOption) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (if encrypted)") },
                        singleLine = true,
                        enabled = !isRunning,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (isRunning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Extracting (${progressState.first}): ${progressState.second}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isRunning,
                onClick = {
                    isRunning = true
                    progressFlow.value = 0 to "Starting..."
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            ArchiveEngine.extractArchive(
                                archiveFile = request.archiveFile,
                                destDir = targetDir,
                                password = password.takeIf { it.isNotEmpty() },
                                onProgress = { count, entry ->
                                    progressFlow.value = count to entry
                                },
                            )
                        }
                        isRunning = false
                        result.onSuccess { count ->
                            onComplete("Extracted $count entries to ${targetDir.name}")
                        }.onFailure { err ->
                            onError("Extraction failed: ${err.message}")
                        }
                    }
                },
            ) {
                Text(if (isRunning) "Extracting..." else "Extract")
            }
        },
        dismissButton = {
            if (!isRunning) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun VideoTrimDialog(
    request: VideoTrimRequest,
    onDismiss: () -> Unit,
    onExportSuccess: (File) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maxSec = (request.durationMs / 1000f).coerceAtLeast(1f)
    var range by remember(request) { mutableStateOf(0f..maxSec) }
    var muteAudio by remember(request) { mutableStateOf(false) }
    var isRunning by remember(request) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isRunning) onDismiss() },
        title = { Text("Lossless Quick Trim / Mute") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = request.file.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Range: ${formatDuration((range.start * 1000L).toLong()).ifBlank { "0:00" }} — ${formatDuration((range.endInclusive * 1000L).toLong()).ifBlank { "0:00" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                RangeSlider(
                    value = range,
                    onValueChange = { next ->
                        if ((next.endInclusive - next.start) >= 0.5f) {
                            range = next
                        }
                    },
                    valueRange = 0f..maxSec,
                    enabled = !isRunning,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Mute audio track", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = muteAudio,
                        onCheckedChange = { muteAudio = it },
                        enabled = !isRunning,
                    )
                }
                if (isRunning) {
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isRunning,
                onClick = {
                    isRunning = true
                    scope.launch {
                        GalleryProEngine.losslessTrimOrMuteVideo(
                            context = context,
                            source = request.file,
                            startMs = (range.start * 1000L).toLong(),
                            endMs = (range.endInclusive * 1000L).toLong(),
                            muteAudio = muteAudio,
                        ).also { isRunning = false }
                            .onSuccess(onExportSuccess)
                            .onFailure { err -> onError("Trim failed: ${err.message}") }
                    }
                },
            ) {
                Text(if (isRunning) "Muxing..." else "Export MP4")
            }
        },
        dismissButton = {
            if (!isRunning) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun TopBarCapturingRecBadge(
    onStopAndSave: () -> Unit,
) {
    val capturing by LilyDiagnostics.isCapturing.collectAsState()
    if (!capturing) return
    Surface(
        onClick = onStopAndSave,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(MaterialTheme.colorScheme.error, shape = CircleShape),
            )
            Text(
                text = "REC",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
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
        ) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
    }
