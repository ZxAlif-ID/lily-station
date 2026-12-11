package com.lilystation.app.ui

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lilystation.app.engine.BrowserEntry
import com.lilystation.app.engine.FavoritesStore
import com.lilystation.app.engine.FileOpsEngine
import com.lilystation.app.engine.FileSortOrder
import com.lilystation.app.engine.SplitApkInstallerEngine
import com.lilystation.app.preview.GalleryMediaItem
import com.lilystation.app.util.AndroidFileIntents
import com.lilystation.core.designsystem.component.EmptyStateCard
import com.lilystation.core.designsystem.component.FileGridTile
import com.lilystation.core.designsystem.component.FileListRow
import com.lilystation.core.designsystem.component.SelectionActionBar
import com.lilystation.core.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class FileClipboardState(
    val files: List<File>,
    val isMove: Boolean,
)

@Composable
fun FilesExplorerScreen(
    hasStorageAccess: Boolean,
    currentDir: File,
    rootDir: File,
    fsRevision: Int,
    searchVisible: Boolean,
    clipboard: FileClipboardState?,
    selectedPaths: Set<String>,
    onSelectedPathsChange: (Set<String>) -> Unit,
    onNavigateDir: (File) -> Unit,
    onRequestPermission: () -> Unit,
    onPreviewFile: (File) -> Unit,
    onOpenGallery: (List<GalleryMediaItem>, Int) -> Unit,
    onShowDetails: (File) -> Unit,
    onRequestRename: (File) -> Unit,
    onRequestCompress: (List<File>, File) -> Unit,
    onRequestExtract: (File, File) -> Unit,
    onRequestDelete: (List<File>) -> Unit,
    onSetClipboard: (FileClipboardState?) -> Unit,
    onPasteHere: (FileClipboardState, File) -> Unit,
    onShowMessage: (String) -> Unit,
    isPinned: Boolean = false,
    onTogglePinDir: (File) -> Unit = {},
    pinnedFolders: List<String> = emptyList(),
    onRequestBatchRename: (List<File>) -> Unit = {},
    onPlayAudioQueue: (File, List<File>) -> Unit = { _, _ -> },
    bottomBarPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites by FavoritesStore.favorites.collectAsState()
    val favoritePaths = remember(favorites) { favorites.map { it.path }.toSet() }
    var sortOrder by remember { mutableStateOf(FileSortOrder.NAME_ASC) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var placesMenuExpanded by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<BrowserEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var menuTargetEntry by remember { mutableStateOf<BrowserEntry?>(null) }

    val selectionMode = selectedPaths.isNotEmpty()
    val canGoUp = remember(currentDir.absolutePath, rootDir.absolutePath) {
        val currentPath = currentDir.absolutePath.trimEnd(File.separatorChar)
        val rootPath = rootDir.absolutePath.trimEnd(File.separatorChar)
        currentPath != rootPath && currentDir.parentFile != null
    }

    BackHandler(enabled = selectionMode || canGoUp) {
        if (selectionMode) {
            onSelectedPathsChange(emptySet())
        } else if (canGoUp) {
            currentDir.parentFile?.let { parent ->
                onSelectedPathsChange(emptySet())
                onNavigateDir(parent)
            }
        }
    }

    LaunchedEffect(hasStorageAccess, currentDir.absolutePath, showHidden, sortOrder, searchQuery, fsRevision) {
        if (!hasStorageAccess) {
            entries = emptyList()
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        val loaded = withContext(Dispatchers.IO) {
            FileOpsEngine.listDirectory(
                dir = currentDir,
                showHidden = showHidden,
                sortOrder = sortOrder,
                query = searchQuery,
            )
        }
        entries = loaded
        isLoading = false
    }

    val quickRoots = remember(rootDir.absolutePath) {
        listOf(
            Triple("Internal", rootDir.absolutePath, Icons.Rounded.Smartphone),
            Triple(
                "Downloads",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath,
                Icons.Rounded.Download,
            ),
            Triple(
                "DCIM",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).absolutePath,
                Icons.Rounded.PhotoCamera,
            ),
            Triple(
                "Documents",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS).absolutePath,
                Icons.Rounded.Description,
            ),
            Triple(
                "Pictures",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).absolutePath,
                Icons.Rounded.Image,
            ),
            Triple(
                "Music",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC).absolutePath,
                Icons.Rounded.MusicNote,
            ),
        )
    }

    val breadcrumbs = remember(currentDir.absolutePath, rootDir.absolutePath) {
        buildBreadcrumbSegments(currentDir, rootDir)
    }

    val toggleSelection: (String) -> Unit = { path ->
        val next = selectedPaths.toMutableSet()
        if (!next.add(path)) next.remove(path)
        onSelectedPathsChange(next)
    }

    val selectedFiles = remember(entries, selectedPaths) {
        entries.filter { it.path in selectedPaths }.map { it.file }
    }

    val visualGalleryItems = remember(entries) {
        entries.filter {
            !it.isDirectory && (it.category == FileCategory.IMAGES || it.category == FileCategory.VIDEOS)
        }.map {
            GalleryMediaItem(
                file = it.file,
                lastModifiedMs = it.lastModifiedMs,
                sizeBytes = it.sizeBytes,
            )
        }
    }

    val externalVolumes = remember(context, rootDir.absolutePath) {
        val internalPrefix = rootDir.absolutePath.trimEnd(File.separatorChar)
        context.getExternalFilesDirs(null)
            .filterNotNull()
            .mapNotNull { appDir ->
                val raw = appDir.absolutePath
                val rootPath = if ("/Android/" in raw) raw.substringBefore("/Android/") else null
                rootPath?.let { File(it) }
            }
            .filter { it.exists() && it.isDirectory && it.absolutePath.trimEnd(File.separatorChar) != internalPrefix }
            .distinctBy { it.absolutePath }
    }

    val audioSiblings = remember(entries) {
        entries.filter { !it.isDirectory && it.category == FileCategory.AUDIO }.map { it.file }
    }

    val openEntryPreview: (BrowserEntry) -> Unit = { targetEntry ->
        val galleryIdx = if (targetEntry.category == FileCategory.IMAGES || targetEntry.category == FileCategory.VIDEOS) {
            visualGalleryItems.indexOfFirst { it.file.absolutePath == targetEntry.file.absolutePath }
        } else {
            -1
        }
        if (galleryIdx >= 0) {
            onOpenGallery(visualGalleryItems, galleryIdx)
        } else if (targetEntry.category == FileCategory.AUDIO) {
            onPlayAudioQueue(targetEntry.file, audioSiblings)
        } else {
            onPreviewFile(targetEntry.file)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!hasStorageAccess) {
            Spacer(Modifier.height(4.dp))
            StorageAccessBannerCard(onRequestPermission = onRequestPermission)
            Spacer(Modifier.height(8.dp))
            EmptyStateCard(
                icon = Icons.Rounded.FolderOff,
                title = "Storage access required",
                subtitle = "Grant all-files access so Lily Station can browse folders, preview files, and manage archives.",
                actionLabel = "Grant Access",
                onAction = onRequestPermission,
            )
            return@Column
        }

        // Unified Row 1: Storage/Places Switcher Dropdown + Flow Breadcrumbs + Pin
        val pathScrollState = rememberScrollState()
        LaunchedEffect(currentDir.absolutePath) {
            pathScrollState.scrollTo(pathScrollState.maxValue)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                val matchedQuick = quickRoots.firstOrNull {
                    currentDir.absolutePath.trimEnd(File.separatorChar) == it.second.trimEnd(File.separatorChar)
                }
                val rootLabel = matchedQuick?.first ?: run {
                    val ext = externalVolumes.firstOrNull {
                        currentDir.absolutePath.startsWith(it.absolutePath)
                    }
                    ext?.name ?: "Internal"
                }
                Surface(
                    onClick = { placesMenuExpanded = true },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 11.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = matchedQuick?.third ?: Icons.Rounded.Smartphone,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = rootLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Switch folder or storage",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = placesMenuExpanded,
                    onDismissRequest = { placesMenuExpanded = false },
                ) {
                    quickRoots.forEach { (label, path, icon) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                placesMenuExpanded = false
                                val target = File(path)
                                scope.launch {
                                    val valid = withContext(Dispatchers.IO) { target.exists() && target.isDirectory }
                                    if (valid) {
                                        onSelectedPathsChange(emptySet())
                                        onNavigateDir(target)
                                    } else {
                                        onShowMessage("Folder does not exist yet: ${target.name}")
                                    }
                                }
                            },
                        )
                    }
                    if (externalVolumes.isNotEmpty()) {
                        HorizontalDivider()
                        externalVolumes.forEach { vol ->
                            DropdownMenuItem(
                                text = { Text("External (${vol.name})") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.SdStorage, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    placesMenuExpanded = false
                                    onSelectedPathsChange(emptySet())
                                    onNavigateDir(vol)
                                },
                            )
                        }
                    }
                    if (pinnedFolders.isNotEmpty()) {
                        HorizontalDivider()
                        pinnedFolders.forEach { pinPath ->
                            val pinFile = File(pinPath)
                            DropdownMenuItem(
                                text = { Text("Pinned: ${pinFile.name.ifEmpty { pinPath }}") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    placesMenuExpanded = false
                                    scope.launch {
                                        val valid = withContext(Dispatchers.IO) { pinFile.exists() && pinFile.isDirectory }
                                        if (valid) {
                                            onSelectedPathsChange(emptySet())
                                            onNavigateDir(pinFile)
                                        } else {
                                            onShowMessage("Pinned folder no longer exists")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Subfolder segments flowing horizontally beside the root switcher
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(pathScrollState),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val subSegments = breadcrumbs.drop(1)
                if (subSegments.isEmpty()) {
                    val itemCountText = if (isLoading) "Loading..." else "${entries.size} items"
                    Text(
                        text = itemCountText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        maxLines = 1,
                    )
                } else {
                    subSegments.forEachIndexed { idx, (label, path) ->
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        val isLast = idx == subSegments.lastIndex
                        Surface(
                            onClick = {
                                onSelectedPathsChange(emptySet())
                                onNavigateDir(File(path))
                            },
                            color = if (isLast) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            contentColor = if (isLast) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            shape = CircleShape,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = { onTogglePinDir(currentDir) },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = if (isPinned) "Unpin folder" else "Pin folder to Home",
                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = searchVisible || searchQuery.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
                                text = "Filter files in ${currentDir.name.ifEmpty { "Internal" }}...",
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
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear filter",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // Toolbar: Up, Sort, Hidden, Select All, View toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (canGoUp) {
                IconButton(
                    onClick = {
                        currentDir.parentFile?.let {
                            onSelectedPathsChange(emptySet())
                            onNavigateDir(it)
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Parent folder",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Box {
                FilterChip(
                    selected = false,
                    onClick = { sortMenuExpanded = true },
                    label = { Text(sortLabel(sortOrder), maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "Sort order",
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    shape = CircleShape,
                )
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                ) {
                    FileSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = sortLabel(order),
                                    fontWeight = if (order == sortOrder) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                sortOrder = order
                                sortMenuExpanded = false
                            },
                        )
                    }
                }
            }

            FilterChip(
                selected = showHidden,
                onClick = { showHidden = !showHidden },
                label = { Text("Hidden", maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = if (showHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = "Toggle hidden files",
                        modifier = Modifier.size(16.dp),
                    )
                },
                shape = CircleShape,
            )

            Spacer(Modifier.weight(1f))

            if (entries.isNotEmpty()) {
                IconButton(
                    onClick = {
                        if (selectedPaths.size == entries.size) {
                            onSelectedPathsChange(emptySet())
                        } else {
                            onSelectedPathsChange(entries.map { it.path }.toSet())
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SelectAll,
                        contentDescription = "Select all",
                        tint = if (selectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            IconButton(
                onClick = { isGridView = !isGridView },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Sticky Paste banner when Copy/Move clipboard is active
        AnimatedVisibility(
            visible = clipboard != null && clipboard.files.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            clipboard?.let { clip ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${if (clip.isMove) "Move" else "Copy"} ${clip.files.size} item(s)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(
                            onClick = { onPasteHere(clip, currentDir) },
                        ) {
                            Text("Paste Here")
                        }
                        IconButton(
                            onClick = { onSetClipboard(null) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel paste",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Multi-select action bar
        AnimatedVisibility(
            visible = selectionMode,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            SelectionActionBar(
                selectedCount = selectedPaths.size,
                onClear = { onSelectedPathsChange(emptySet()) },
                onCopy = {
                    if (selectedFiles.isNotEmpty()) {
                        onSetClipboard(FileClipboardState(selectedFiles, isMove = false))
                        onSelectedPathsChange(emptySet())
                        onShowMessage("Copied ${selectedFiles.size} item(s) — open destination folder and tap Paste Here")
                    }
                },
                onMove = {
                    if (selectedFiles.isNotEmpty()) {
                        onSetClipboard(FileClipboardState(selectedFiles, isMove = true))
                        onSelectedPathsChange(emptySet())
                        onShowMessage("Ready to move ${selectedFiles.size} item(s) — open destination folder and tap Paste Here")
                    }
                },
                onBatchRename = {
                    if (selectedFiles.isNotEmpty()) {
                        onRequestBatchRename(selectedFiles)
                    }
                },
                onCompress = {
                    if (selectedFiles.isNotEmpty()) {
                        onRequestCompress(selectedFiles, currentDir)
                    }
                },
                onShare = {
                    val shareable = selectedFiles.filter { it.isFile }
                    if (shareable.isEmpty()) {
                        onShowMessage("Select at least one file to share (folders cannot be shared directly)")
                    } else {
                        AndroidFileIntents.shareFiles(context, shareable)
                    }
                },
                onDelete = {
                    if (selectedFiles.isNotEmpty()) {
                        onRequestDelete(selectedFiles)
                    }
                },
            )
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (!isLoading && entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 12.dp),
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.FolderOff,
                    title = if (searchQuery.isNotBlank()) "No matching files" else "Empty folder",
                    subtitle = if (searchQuery.isNotBlank()) {
                        "Try clearing the filter or showing hidden files."
                    } else {
                        "Nothing inside ${currentDir.name.ifEmpty { "this directory" }}."
                    },
                    actionLabel = if (searchQuery.isNotBlank()) "Clear Filter" else null,
                    onAction = if (searchQuery.isNotBlank()) {
                        { searchQuery = "" }
                    } else {
                        null
                    },
                )
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 84.dp + bottomBarPadding),
            ) {
                items(
                    items = entries,
                    key = { it.path },
                    contentType = { if (it.isDirectory) "folder" else "file" },
                ) { entry ->
                    val colorScheme = MaterialTheme.colorScheme
                    val isSelected = entry.path in selectedPaths
                    val meta = if (entry.isDirectory) {
                        "${entry.itemCount ?: 0} items"
                    } else {
                        formatBytes(entry.sizeBytes)
                    }
                    FileGridTile(
                        title = entry.name,
                        meta = meta,
                        icon = categoryIcon(entry.category, entry.isDirectory),
                        iconTint = categoryTint(entry.category, colorScheme, entry.isDirectory),
                        thumbnail = if (!entry.isDirectory) {
                            thumbnailSlotFor(entry.file, lastModifiedMs = entry.lastModifiedMs, targetPx = 256)
                        } else {
                            null
                        },
                        selected = isSelected,
                        selectionMode = selectionMode,
                        modifier = Modifier.animateItem(),
                        onClick = {
                            if (selectionMode) {
                                toggleSelection(entry.path)
                            } else if (entry.isDirectory) {
                                searchQuery = ""
                                onNavigateDir(entry.file)
                            } else {
                                openEntryPreview(entry)
                            }
                        },
                        onLongClick = { toggleSelection(entry.path) },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 84.dp + bottomBarPadding),
            ) {
                items(
                    items = entries,
                    key = { it.path },
                    contentType = { if (it.isDirectory) "folder" else "file" },
                ) { entry ->
                    val colorScheme = MaterialTheme.colorScheme
                    val isSelected = entry.path in selectedPaths
                    val subtitle = if (entry.isDirectory) {
                        val countText = entry.itemCount?.let { "$it items" } ?: "Folder"
                        "$countText • ${formatCompactDate(entry.lastModifiedMs)}"
                    } else {
                        "${entry.category.label} • ${formatCompactDate(entry.lastModifiedMs)}"
                    }
                    val trailingMeta = if (entry.isDirectory) "" else formatBytes(entry.sizeBytes)

                    Box(modifier = Modifier.animateItem()) {
                        FileListRow(
                            title = entry.name,
                            subtitle = subtitle,
                            trailingMeta = trailingMeta,
                            icon = categoryIcon(entry.category, entry.isDirectory),
                            iconTint = categoryTint(entry.category, colorScheme, entry.isDirectory),
                            thumbnail = if (!entry.isDirectory) {
                                thumbnailSlotFor(entry.file, lastModifiedMs = entry.lastModifiedMs, targetPx = 144)
                            } else {
                                null
                            },
                            selected = isSelected,
                            selectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) {
                                    toggleSelection(entry.path)
                                } else if (entry.isDirectory) {
                                    searchQuery = ""
                                    onNavigateDir(entry.file)
                                } else {
                                    openEntryPreview(entry)
                                }
                            },
                            onLongClick = { toggleSelection(entry.path) },
                            onMoreClick = { menuTargetEntry = entry },
                        )

                        if (menuTargetEntry?.path == entry.path) {
                            val isFav = !entry.isDirectory && entry.path in favoritePaths
                            EntryOverflowMenu(
                                entry = entry,
                                isFavorite = isFav,
                                expanded = true,
                                onDismiss = { menuTargetEntry = null },
                                onOpenOrPreview = {
                                    menuTargetEntry = null
                                    if (entry.isDirectory) {
                                        onNavigateDir(entry.file)
                                    } else {
                                        openEntryPreview(entry)
                                    }
                                },
                                onToggleFavorite = {
                                    menuTargetEntry = null
                                    scope.launch {
                                        val added = FavoritesStore.toggle(entry.file)
                                        onShowMessage(
                                            if (added) {
                                                "Added '${entry.name}' to Favorites"
                                            } else {
                                                "Removed '${entry.name}' from Favorites"
                                            },
                                        )
                                    }
                                },
                                onOpenWith = {
                                    menuTargetEntry = null
                                    AndroidFileIntents.openFile(context, entry.file)
                                },
                                onInstallPackage = {
                                    menuTargetEntry = null
                                    AndroidFileIntents.installApk(context, entry.file)
                                },
                                onExtract = {
                                    menuTargetEntry = null
                                    onRequestExtract(entry.file, currentDir)
                                },
                                onRename = {
                                    menuTargetEntry = null
                                    onRequestRename(entry.file)
                                },
                                onCopy = {
                                    menuTargetEntry = null
                                    onSetClipboard(FileClipboardState(listOf(entry.file), isMove = false))
                                    onShowMessage("Copied '${entry.name}' — open destination and tap Paste Here")
                                },
                                onMove = {
                                    menuTargetEntry = null
                                    onSetClipboard(FileClipboardState(listOf(entry.file), isMove = true))
                                    onShowMessage("Ready to move '${entry.name}' — open destination and tap Paste Here")
                                },
                                onCompress = {
                                    menuTargetEntry = null
                                    onRequestCompress(listOf(entry.file), currentDir)
                                },
                                onShare = {
                                    menuTargetEntry = null
                                    AndroidFileIntents.shareFiles(context, listOf(entry.file))
                                },
                                onDetails = {
                                    menuTargetEntry = null
                                    onShowDetails(entry.file)
                                },
                                onDelete = {
                                    menuTargetEntry = null
                                    onRequestDelete(listOf(entry.file))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryOverflowMenu(
    entry: BrowserEntry,
    isFavorite: Boolean,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpenOrPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenWith: () -> Unit,
    onInstallPackage: () -> Unit,
    onExtract: () -> Unit,
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onCompress: () -> Unit,
    onShare: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = { Text(if (entry.isDirectory) "Open Folder" else "Preview") },
            leadingIcon = {
                Icon(
                    imageVector = if (entry.isDirectory) Icons.Rounded.Visibility else Icons.Rounded.Search,
                    contentDescription = null,
                )
            },
            onClick = onOpenOrPreview,
        )
        if (!entry.isDirectory) {
            if (SplitApkInstallerEngine.isSupportedInstallerName(entry.name)) {
                DropdownMenuItem(
                    text = {
                        Text(
                            if (SplitApkInstallerEngine.isSplitBundleFile(entry.file)) {
                                "Install Split Bundle"
                            } else {
                                "Install APK"
                            },
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.InstallMobile, contentDescription = null) },
                    onClick = onInstallPackage,
                )
            }
            DropdownMenuItem(
                text = { Text(if (isFavorite) "Remove from Favorites" else "Add to Favorites") },
                leadingIcon = {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = onToggleFavorite,
            )
            DropdownMenuItem(
                text = { Text("Open With") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                onClick = onOpenWith,
            )
            if (isExtractableArchiveName(entry.name)) {
                DropdownMenuItem(
                    text = { Text("Extract Archive...") },
                    leadingIcon = { Icon(Icons.Rounded.Unarchive, contentDescription = null) },
                    onClick = onExtract,
                )
            }
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
            onClick = onRename,
        )
        DropdownMenuItem(
            text = { Text("Copy") },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
            onClick = onCopy,
        )
        DropdownMenuItem(
            text = { Text("Move") },
            leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null) },
            onClick = onMove,
        )
        DropdownMenuItem(
            text = { Text("Compress") },
            leadingIcon = { Icon(Icons.Rounded.FolderZip, contentDescription = null) },
            onClick = onCompress,
        )
        if (!entry.isDirectory) {
            DropdownMenuItem(
                text = { Text("Share") },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                onClick = onShare,
            )
        }
        DropdownMenuItem(
            text = { Text("Details & Checksums") },
            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            onClick = onDetails,
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            onClick = onDelete,
        )
    }
}

private fun sortLabel(order: FileSortOrder): String = when (order) {
    FileSortOrder.NAME_ASC -> "Name A-Z"
    FileSortOrder.NAME_DESC -> "Name Z-A"
    FileSortOrder.SIZE_DESC -> "Largest"
    FileSortOrder.SIZE_ASC -> "Smallest"
    FileSortOrder.DATE_DESC -> "Newest"
    FileSortOrder.DATE_ASC -> "Oldest"
    FileSortOrder.TYPE_ASC -> "Type"
}
