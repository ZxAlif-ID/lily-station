package com.lilystation.app.ui

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.lilystation.core.designsystem.component.EmptyStateCard
import com.lilystation.core.designsystem.component.FileListRow
import com.lilystation.core.designsystem.component.IconFilterChip
import com.lilystation.core.model.StorageScanResult
import java.io.File

private const val VAULT_PREFS = "lily_vault_prefs"
private const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"

private enum class VaultFilterTab {
    VAULT,
    DOCS,
    SENSITIVE,
}

@Composable
fun VaultScreen(
    hasStorageAccess: Boolean,
    scanResult: StorageScanResult?,
    isVaultUnlocked: Boolean,
    searchVisible: Boolean = false,
    onSetVaultUnlocked: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onPreviewFile: (File) -> Unit,
    onShowDetails: (File) -> Unit,
    onMoveToTrash: (List<File>) -> Unit = {},
    onShowMessage: (String) -> Unit,
    bottomBarPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
    }
    var biometricLockEnabled by remember {
        mutableStateOf(prefs.getBoolean(KEY_BIOMETRIC_LOCK, false))
    }
    var activeFilter by remember { mutableStateOf(VaultFilterTab.VAULT) }
    var sensitiveExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val vaultFiles = scanResult?.vaultFiles.orEmpty()
    val docFiles = scanResult?.docFiles.orEmpty()
    val sensitiveFiles = scanResult?.sensitiveFiles.orEmpty()
    val sensitiveCount = sensitiveFiles.size

    val rawDisplayedFiles = when (activeFilter) {
        VaultFilterTab.VAULT -> vaultFiles
        VaultFilterTab.DOCS -> docFiles
        VaultFilterTab.SENSITIVE -> sensitiveFiles
    }
    val displayedFiles = remember(rawDisplayedFiles, searchQuery) {
        if (searchQuery.isBlank()) {
            rawDisplayedFiles
        } else {
            rawDisplayedFiles.filter {
                it.fileName.contains(searchQuery, ignoreCase = true) ||
                    it.folderPath.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val canUseBiometric = remember(context) {
        runCatching {
            val manager = BiometricManager.from(context)
            manager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            ) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }

    val authenticateUser: (title: String, onSuccess: () -> Unit) -> Unit = { title, onSuccess ->
        val activity = context as? FragmentActivity
        if (activity == null) {
            onShowMessage("Biometric prompt requires FragmentActivity host")
        } else if (!canUseBiometric) {
            onShowMessage("No biometric or device screen lock is enrolled on this device")
        } else {
            runCatching {
                val executor = ContextCompat.getMainExecutor(activity)
                val prompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            onSuccess()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                                errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                            ) {
                                onShowMessage(errString.toString())
                            }
                        }
                    },
                )
                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setSubtitle("Authenticate to access Vault files and credentials")
                    .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                    )
                    .build()
                prompt.authenticate(promptInfo)
            }.onFailure { err ->
                onShowMessage("Authentication unavailable: ${err.message}")
            }
        }
    }

    val showLockedGate = biometricLockEnabled && !isVaultUnlocked

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomBarPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!hasStorageAccess) {
            item {
                StorageAccessBannerCard(onRequestPermission = onRequestPermission)
            }
        }

        // Biometric Lock Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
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
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Biometric Vault Lock",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Biometric Vault Lock",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = when {
                                    !canUseBiometric -> "Set up fingerprint or device PIN in system settings"
                                    biometricLockEnabled && isVaultUnlocked -> "Unlocked for this session • auto-locks on background"
                                    biometricLockEnabled -> "Protected with device biometrics / PIN (auto-locks on background)"
                                    else -> "Optional lock for private vault & credentials"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (biometricLockEnabled && isVaultUnlocked) {
                            TextButton(onClick = { onSetVaultUnlocked(false) }) {
                                Text("Lock")
                            }
                        }
                        Switch(
                            checked = biometricLockEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    authenticateUser("Enable Vault Lock") {
                                        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, true).apply()
                                        biometricLockEnabled = true
                                        onSetVaultUnlocked(true)
                                        onShowMessage("Vault biometric lock enabled")
                                    }
                                } else {
                                    if (isVaultUnlocked) {
                                        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, false).apply()
                                        biometricLockEnabled = false
                                        onShowMessage("Vault biometric lock disabled")
                                    } else {
                                        authenticateUser("Disable Vault Lock") {
                                            prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, false).apply()
                                            biometricLockEnabled = false
                                            onSetVaultUnlocked(true)
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        if (showLockedGate) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "Vault is Locked",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Authenticate with fingerprint, face, or device PIN to view ${vaultFiles.size} vault files and ${sensitiveCount} credential alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                authenticateUser("Unlock Lily Vault") {
                                    onSetVaultUnlocked(true)
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Unlock Vault")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Interactive Credentials Guard Card
        item {
            Surface(
                onClick = {
                    if (sensitiveCount > 0) {
                        sensitiveExpanded = !sensitiveExpanded
                    } else {
                        onShowMessage("No exposed keys, PEMs, or credential files detected")
                    }
                },
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (sensitiveCount > 0) Icons.Rounded.WarningAmber else Icons.Rounded.VerifiedUser,
                                contentDescription = "Credentials Guard",
                                tint = if (sensitiveCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                            )
                            Column {
                                Text(
                                    text = "Credentials Guard",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (sensitiveCount > 0) {
                                        "Tap to inspect $sensitiveCount sensitive key/token files"
                                    } else {
                                        "No exposed credentials flagged"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = if (sensitiveCount > 0) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                shape = CircleShape,
                            ) {
                                Text(
                                    text = if (sensitiveCount > 0) "$sensitiveCount Flagged" else "Clean",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sensitiveCount > 0) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            if (sensitiveCount > 0) {
                                Icon(
                                    imageVector = if (sensitiveExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = sensitiveExpanded && sensitiveFiles.isNotEmpty()) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            sensitiveFiles.take(15).forEach { item ->
                                val file = remember(item.path) { File(item.path) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        FileListRow(
                                            title = item.fileName,
                                            subtitle = item.relativePath,
                                            trailingMeta = formatBytes(item.sizeBytes),
                                            icon = Icons.Rounded.Key,
                                            iconTint = MaterialTheme.colorScheme.error,
                                            onClick = { onPreviewFile(file) },
                                            onLongClick = { onShowDetails(file) },
                                            onMoreClick = { onShowDetails(file) },
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveToTrash(listOf(file)) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Move exposed file to Trash",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline Search Pill for Vault & Docs
        if (searchVisible || searchQuery.isNotEmpty()) {
            item(key = "vaultSearchPill") {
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
                                    text = "Filter documents & configs...",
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
                                    contentDescription = "Clear filter",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Filter Chips for Vault / Docs / Sensitive
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconFilterChip(
                    label = "Vault (${vaultFiles.size})",
                    icon = Icons.Rounded.Lock,
                    selected = activeFilter == VaultFilterTab.VAULT,
                    onClick = { activeFilter = VaultFilterTab.VAULT },
                )
                IconFilterChip(
                    label = "Docs (${docFiles.size})",
                    icon = Icons.Rounded.Description,
                    selected = activeFilter == VaultFilterTab.DOCS,
                    onClick = { activeFilter = VaultFilterTab.DOCS },
                )
                IconFilterChip(
                    label = "Sensitive ($sensitiveCount)",
                    icon = Icons.Rounded.Key,
                    selected = activeFilter == VaultFilterTab.SENSITIVE,
                    onClick = { activeFilter = VaultFilterTab.SENSITIVE },
                )
            }
        }

        if (displayedFiles.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Lock,
                    title = "Nothing in ${activeFilter.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    subtitle = if (hasStorageAccess) {
                        "Indexed documents, PDFs, configs, and backups will appear here."
                    } else {
                        "Grant storage access to index vault and document files."
                    },
                )
            }
        } else {
            items(
                items = displayedFiles.take(100),
                key = { it.path },
                contentType = { "vaultFile" },
            ) { item ->
                val file = remember(item.path) { File(item.path) }
                val colorScheme = MaterialTheme.colorScheme
                FileListRow(
                    title = item.fileName,
                    subtitle = item.folderPath,
                    trailingMeta = formatBytes(item.sizeBytes),
                    icon = if (item.isSensitiveCredential) Icons.Rounded.Key else categoryIcon(item.category),
                    iconTint = if (item.isSensitiveCredential) {
                        colorScheme.error
                    } else {
                        categoryTint(item.category, colorScheme)
                    },
                    thumbnail = thumbnailSlotFor(file, lastModifiedMs = item.lastModifiedMs, targetPx = 144),
                    onClick = { onPreviewFile(file) },
                    onLongClick = { onShowDetails(file) },
                    onMoreClick = { onShowDetails(file) },
                )
            }
        }
    }
}
