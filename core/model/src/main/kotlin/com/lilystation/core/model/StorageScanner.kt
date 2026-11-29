package com.lilystation.core.model

import java.io.File

/**
 * Dynamic filesystem auto-scanner that discovers folders, categories, media metadata,
 * vault candidates, archives, large files, and reclaimable junk without hardcoded device paths.
 */
object StorageScanner {

    private const val PROGRESS_MIN_INTERVAL_MS = 80L
    private const val PROGRESS_MIN_FILE_STEP = 100

    fun scan(
        root: File,
        config: ScanRulesConfig = ScanRulesConfig(),
        maxMediaPreviewItems: Int = 500,
        onProgress: ((scannedCount: Int, currentFolder: String) -> Unit)? = null,
    ): StorageScanResult {
        val nowMs = System.currentTimeMillis()
        if (!root.exists() || !root.isDirectory) {
            return emptyResult(root.absolutePath, nowMs)
        }

        val tierBytes = mutableMapOf<StorageTier, Long>()
        val tierCounts = mutableMapOf<StorageTier, Int>()
        val categoryCounts = mutableMapOf<FileCategory, Int>()
        val categoryBytes = mutableMapOf<FileCategory, Long>()
        val platformCounts = mutableMapOf<MediaPlatform, Int>()

        val folderStats = mutableMapOf<String, FolderAccumulator>()
        val mediaFiles = mutableListOf<DiscoveredFile>()
        val vaultFiles = mutableListOf<DiscoveredFile>()
        val archiveFiles = mutableListOf<DiscoveredFile>()
        val sensitiveFiles = mutableListOf<DiscoveredFile>()
        val audioFiles = mutableListOf<DiscoveredFile>()
        val docFiles = mutableListOf<DiscoveredFile>()
        val apkFiles = mutableListOf<DiscoveredFile>()
        val largeFiles = mutableListOf<DiscoveredFile>()
        val junkFiles = mutableListOf<DiscoveredFile>()

        val visitedCanonicalDirs = mutableSetOf<String>()
        val maxIndexed = config.maxIndexedItems.coerceAtLeast(1)
        val largeThreshold = minOf(config.coldArchiveThresholdBytes, config.largeFileFloorBytes)

        var totalScanned = 0
        var duplicateCount = 0
        var ignoredCount = 0
        var ignoredBytes = 0L
        var lastProgressMs = 0L
        var lastProgressCount = 0

        val stack = ArrayDeque<File>()
        stack.addLast(root)

        val rootPathNorm = root.absolutePath.replace('\\', '/').trimEnd('/')

        while (stack.isNotEmpty()) {
            val currentDir = stack.removeLast()
            val dirPath = currentDir.absolutePath.replace('\\', '/')
            if (isRestrictedAndroidDir(dirPath)) {
                continue
            }
            val canonicalDir = runCatching { currentDir.canonicalPath.replace('\\', '/') }.getOrNull() ?: continue
            if (isRestrictedAndroidDir(canonicalDir) || !visitedCanonicalDirs.add(canonicalDir)) {
                continue
            }

            val children = currentDir.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                    continue
                }
                if (!child.isFile) continue

                totalScanned++
                val filePath = child.absolutePath.replace('\\', '/')
                val fileName = child.name
                val size = child.length().coerceAtLeast(0L)
                val mtime = child.lastModified()
                val relPath = filePath.removePrefix(rootPathNorm).trimStart('/')

                if (onProgress != null) {
                    val currentMs = System.currentTimeMillis()
                    if (totalScanned == 1 ||
                        (totalScanned - lastProgressCount >= PROGRESS_MIN_FILE_STEP &&
                            currentMs - lastProgressMs >= PROGRESS_MIN_INTERVAL_MS)
                    ) {
                        onProgress(totalScanned, currentDir.name)
                        lastProgressMs = currentMs
                        lastProgressCount = totalScanned
                    }
                }

                val scopedPath = "/$relPath"
                val tier = DynamicStorageClassifier.classifyTier(scopedPath, size, config)
                val category = DynamicStorageClassifier.detectCategory(fileName)
                val isSensitive = DynamicStorageClassifier.isSensitiveCredentialFile(fileName)

                if (DynamicStorageClassifier.isJunkOrTempCandidate(scopedPath, size) &&
                    junkFiles.size < maxIndexed * 2
                ) {
                    junkFiles.add(
                        DiscoveredFile(
                            path = filePath,
                            relativePath = relPath,
                            folderPath = dirPath,
                            fileName = fileName,
                            sizeBytes = size,
                            lastModifiedMs = mtime,
                            tier = tier,
                            category = category,
                            mediaInfo = null,
                            isSensitiveCredential = isSensitive,
                        ),
                    )
                }

                if (tier == StorageTier.IGNORED) {
                    ignoredCount++
                    ignoredBytes += size
                    continue
                }

                tierBytes[tier] = (tierBytes[tier] ?: 0L) + size
                tierCounts[tier] = (tierCounts[tier] ?: 0) + 1

                categoryCounts[category] = (categoryCounts[category] ?: 0) + 1
                categoryBytes[category] = (categoryBytes[category] ?: 0L) + size

                val mediaInfo = if (config.enablePlatformEnrichment &&
                    (category == FileCategory.VIDEOS || category == FileCategory.IMAGES)
                ) {
                    MediaFilenameParser.parse(scopedPath)
                } else {
                    null
                }
                if (mediaInfo != null) {
                    platformCounts[mediaInfo.platform] = (platformCounts[mediaInfo.platform] ?: 0) + 1
                    if (mediaInfo.isDuplicateCopy) duplicateCount++
                }

                val discovered = DiscoveredFile(
                    path = filePath,
                    relativePath = relPath,
                    folderPath = dirPath,
                    fileName = fileName,
                    sizeBytes = size,
                    lastModifiedMs = mtime,
                    tier = tier,
                    category = category,
                    mediaInfo = mediaInfo,
                    isSensitiveCredential = isSensitive,
                )

                if (isSensitive) {
                    sensitiveFiles.add(discovered)
                }
                if ((category == FileCategory.VIDEOS || category == FileCategory.IMAGES) &&
                    mediaFiles.size < maxMediaPreviewItems
                ) {
                    mediaFiles.add(discovered)
                }
                if (tier == StorageTier.INSTANT_VAULT && vaultFiles.size < maxIndexed) {
                    vaultFiles.add(discovered)
                }
                if ((tier == StorageTier.COLD_ARCHIVE || category == FileCategory.ARCHIVES) &&
                    archiveFiles.size < maxIndexed
                ) {
                    archiveFiles.add(discovered)
                }
                when (category) {
                    FileCategory.AUDIO -> if (audioFiles.size < maxIndexed) audioFiles.add(discovered)
                    FileCategory.DOCUMENTS -> if (docFiles.size < maxIndexed) docFiles.add(discovered)
                    FileCategory.APKS -> if (apkFiles.size < maxIndexed) apkFiles.add(discovered)
                    else -> Unit
                }
                if (size >= largeThreshold && largeFiles.size < maxIndexed * 2) {
                    largeFiles.add(discovered)
                }

                val acc = folderStats.getOrPut(dirPath) {
                    FolderAccumulator(path = dirPath, name = currentDir.name.ifEmpty { "/" })
                }
                acc.fileCount++
                acc.totalBytes += size
                acc.categoryCounts[category] = (acc.categoryCounts[category] ?: 0) + 1
            }
        }

        if (onProgress != null && totalScanned > lastProgressCount) {
            onProgress(totalScanned, root.name)
        }

        val topFolders = folderStats.values
            .sortedByDescending { it.totalBytes }
            .take(40)
            .map { acc ->
                val dominant = acc.categoryCounts.maxByOrNull { it.value }?.key ?: FileCategory.OTHER
                DiscoveredFolder(
                    path = acc.path,
                    name = acc.name,
                    fileCount = acc.fileCount,
                    totalBytes = acc.totalBytes,
                    dominantCategory = dominant,
                )
            }

        return StorageScanResult(
            rootPath = root.absolutePath,
            scannedAtMs = nowMs,
            totalScannedFiles = totalScanned,
            tierBytes = tierBytes.toMap(),
            tierCounts = tierCounts.toMap(),
            categoryCounts = categoryCounts.toMap(),
            categoryBytes = categoryBytes.toMap(),
            platformCounts = platformCounts.toMap(),
            topFolders = topFolders,
            mediaFiles = mediaFiles.sortedByDescending { it.lastModifiedMs },
            vaultFiles = vaultFiles.sortedByDescending { it.lastModifiedMs },
            archiveFiles = archiveFiles.sortedByDescending { it.sizeBytes },
            sensitiveFiles = sensitiveFiles.toList(),
            duplicateCount = duplicateCount,
            ignoredCount = ignoredCount,
            ignoredBytes = ignoredBytes,
            audioFiles = audioFiles.sortedByDescending { it.lastModifiedMs },
            docFiles = docFiles.sortedByDescending { it.lastModifiedMs },
            apkFiles = apkFiles.sortedByDescending { it.lastModifiedMs },
            largeFiles = largeFiles.sortedByDescending { it.sizeBytes }.take(maxIndexed),
            junkFiles = junkFiles.sortedByDescending { it.sizeBytes }.take(maxIndexed),
        )
    }

    private fun isRestrictedAndroidDir(path: String): Boolean =
        path.endsWith("/Android/data", ignoreCase = true) ||
            path.endsWith("/Android/obb", ignoreCase = true)

    private fun emptyResult(rootPath: String, nowMs: Long) = StorageScanResult(
        rootPath = rootPath,
        scannedAtMs = nowMs,
        totalScannedFiles = 0,
        tierBytes = emptyMap(),
        tierCounts = emptyMap(),
        categoryCounts = emptyMap(),
        categoryBytes = emptyMap(),
        platformCounts = emptyMap(),
        topFolders = emptyList(),
        mediaFiles = emptyList(),
        vaultFiles = emptyList(),
        archiveFiles = emptyList(),
        sensitiveFiles = emptyList(),
        duplicateCount = 0,
        ignoredCount = 0,
        ignoredBytes = 0L,
        audioFiles = emptyList(),
        docFiles = emptyList(),
        apkFiles = emptyList(),
        largeFiles = emptyList(),
        junkFiles = emptyList(),
    )

    private class FolderAccumulator(
        val path: String,
        val name: String,
        var fileCount: Int = 0,
        var totalBytes: Long = 0L,
        val categoryCounts: MutableMap<FileCategory, Int> = mutableMapOf(),
    )
}
