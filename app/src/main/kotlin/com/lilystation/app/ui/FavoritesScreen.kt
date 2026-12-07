package com.lilystation.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lilystation.app.engine.FavoriteItem
import com.lilystation.app.engine.FavoriteSession
import com.lilystation.app.engine.FavoritesStore
import com.lilystation.app.preview.ThumbnailCache
import com.lilystation.app.util.AndroidFileIntents
import com.lilystation.core.designsystem.component.EmptyStateCard
import com.lilystation.core.designsystem.component.FileListRow
import com.lilystation.core.designsystem.component.IconFilterChip
import com.lilystation.core.model.DynamicStorageClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full-screen Favorites library opened from Home (keeps primary dock at 5 tabs).
 * Separates items into 3 strictly isolated sessions (`Media` | `Non-Media` | `All`),
 * ordered strictly Newest -> Oldest (`addedAtMs` desc, tie-break `lastModifiedMs` desc).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onDismiss: () -> Unit,
    onOpenSessionItem: (session: FavoriteSession, sessionItems: List<FavoriteItem>, index: Int) -> Unit,
    onShowDetails: (File) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allFavorites by FavoritesStore.favorites.collectAsState()
    var activeSession by remember { mutableStateOf(FavoriteSession.MEDIA) }
    var menuItemPath by remember { mutableStateOf<String?>(null) }

    val mediaFavorites = remember(allFavorites) {
        FavoritesStore.filterSession(FavoriteSession.MEDIA, allFavorites)
    }
    val nonMediaFavorites = remember(allFavorites) {
        FavoritesStore.filterSession(FavoriteSession.NON_MEDIA, allFavorites)
    }
    val allSessionFavorites = remember(allFavorites) {
        FavoritesStore.filterSession(FavoriteSession.ALL, allFavorites)
    }

    val displayedFavorites = when (activeSession) {
        FavoriteSession.MEDIA -> mediaFavorites
        FavoriteSession.NON_MEDIA -> nonMediaFavorites
        FavoriteSession.ALL -> allSessionFavorites
    }

    BackHandler(onBack = onDismiss)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(9f)
            .pointerInput(Unit) {},
        color = MaterialTheme.colorScheme.surface,
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Favorites",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${allSessionFavorites.size} saved • Newest first",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconFilterChip(
                        label = "Media (${mediaFavorites.size})",
                        icon = Icons.Rounded.PermMedia,
                        selected = activeSession == FavoriteSession.MEDIA,
                        onClick = { activeSession = FavoriteSession.MEDIA },
                    )
                    IconFilterChip(
                        label = "Non-Media (${nonMediaFavorites.size})",
                        icon = Icons.Rounded.FolderOpen,
                        selected = activeSession == FavoriteSession.NON_MEDIA,
                        onClick = { activeSession = FavoriteSession.NON_MEDIA },
                    )
                    IconFilterChip(
                        label = "All (${allSessionFavorites.size})",
                        icon = Icons.Rounded.Star,
                        selected = activeSession == FavoriteSession.ALL,
                        onClick = { activeSession = FavoriteSession.ALL },
                    )
                }

                if (displayedFavorites.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    EmptyStateCard(
                        icon = Icons.Rounded.StarBorder,
                        title = "No ${activeSession.label.lowercase()} favorites yet",
                        subtitle = "Tap the ★ button in Photo/Video Viewer, File Preview, or the Files overflow menu to save items here.",
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        itemsIndexed(
                            items = displayedFavorites,
                            key = { _, item -> "${activeSession.name}:${item.path}" },
                            contentType = { _, item -> if (item.isMedia) "media_fav" else "file_fav" },
                        ) { index, item ->
                            val file = remember(item.path) { File(item.path) }
                            val category = remember(item.name) { DynamicStorageClassifier.detectCategory(item.name) }
                            val colorScheme = MaterialTheme.colorScheme
                            val addedLabel = remember(item.addedAtMs) { formatCompactDate(item.addedAtMs) }
                            val subtitle = buildString {
                                append(if (item.isMedia) "Media" else category.label)
                                if (addedLabel.isNotBlank()) append(" • Starred $addedLabel")
                            }

                            Box(modifier = Modifier.animateItem()) {
                                FileListRow(
                                    title = item.name,
                                    subtitle = subtitle,
                                    trailingMeta = formatBytes(item.sizeBytes),
                                    icon = categoryIcon(category, isDirectory = false),
                                    iconTint = categoryTint(category, colorScheme, isDirectory = false),
                                    thumbnail = thumbnailSlotFor(
                                        file = file,
                                        lastModifiedMs = item.lastModifiedMs,
                                        targetPx = 144,
                                        contentUri = ThumbnailCache.uriForPath(item.path),
                                    ),
                                    onClick = {
                                        scope.launch {
                                            val exists = withContext(Dispatchers.IO) { file.isFile }
                                            if (!exists) {
                                                onShowMessage("File no longer exists: ${item.name}")
                                            } else {
                                                onOpenSessionItem(activeSession, displayedFavorites, index)
                                            }
                                        }
                                    },
                                    onLongClick = { menuItemPath = item.path },
                                    onMoreClick = { menuItemPath = item.path },
                                )

                                DropdownMenu(
                                    expanded = menuItemPath == item.path,
                                    onDismissRequest = { menuItemPath = null },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Open in ${activeSession.label} Session") },
                                        leadingIcon = { Icon(Icons.Rounded.PermMedia, contentDescription = null) },
                                        onClick = {
                                            menuItemPath = null
                                            scope.launch {
                                                val exists = withContext(Dispatchers.IO) { file.isFile }
                                                if (!exists) {
                                                    onShowMessage("File no longer exists: ${item.name}")
                                                } else {
                                                    onOpenSessionItem(activeSession, displayedFavorites, index)
                                                }
                                            }
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Remove from Favorites") },
                                        leadingIcon = { Icon(Icons.Rounded.StarBorder, contentDescription = null) },
                                        onClick = {
                                            menuItemPath = null
                                            scope.launch {
                                                FavoritesStore.remove(item.path)
                                                onShowMessage("Removed '${item.name}' from Favorites")
                                            }
                                        },
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Share") },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                        onClick = {
                                            menuItemPath = null
                                            AndroidFileIntents.shareFiles(context, listOf(file))
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Details & Checksums") },
                                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                        onClick = {
                                            menuItemPath = null
                                            onShowDetails(file)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
