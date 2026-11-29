package com.lilystation.core.model

import java.io.File

/**
 * Dynamic filesystem auto-scanner that discovers folders, categories, media metadata,
 * vault candidates, archives, and reclaimable cache without hardcoded device paths.
 */
object StorageScanner {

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

        var totalScanned = 0
        var duplicateCount = 0
        var ignoredCount = 0
        var ignoredBytes = 0L

        val stack = ArrayDeque<File>()
        stack.addLast(root)

        val rootPathNorm = root.absolutePath.replace('\\', '/').trimEnd('/')

        while (stack.isNotEmpty()) {
            val currentDir = stack.removeLast()
            val dirPath = currentDir.absolutePath.replace('\\', '/')
            if (dirPath.endsWith("/Android/data", ignoreCase = true) ||
                dirPath.endsWith("/Android/obb", ignoreCase = true)
            ) {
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

                if (totalScanned % 150 == 0) {
                    onProgress?.invoke(totalScanned, currentDir.name)
                }

                val scopedPath = "/$relPath"
                val tier = DynamicStorageClassifier.classifyTier(scopedPath, size, config)
                if (tier == StorageTier.IGNORED) {
                    ignoredCount++
                    ignoredBytes += size
                    continue
                }

                tierBytes[tier] = (tierBytes[tier] ?: 0L) + size
                tierCounts[tier] = (tierCounts[tier] ?: 0) + 1

                val category = DynamicStorageClassifier.detectCategory(fileName)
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

                val isSensitive = DynamicStorageClassifier.isSensitiveCredentialFile(fileName)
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
                if (tier == StorageTier.INSTANT_VAULT && vaultFiles.size < 200) {
                    vaultFiles.add(discovered)
                }
                if ((tier == StorageTier.COLD_ARCHIVE || category == FileCategory.ARCHIVES) &&
                    archiveFiles.size < 200
                ) {
                    archiveFiles.add(discovered)
                }

                val acc = folderStats.getOrPut(dirPath) {
                    FolderAccumulator(path = dirPath, name = currentDir.name.ifEmpty { "/" })
                }
                acc.fileCount++
                acc.totalBytes += size
                acc.categoryCounts[category] = (acc.categoryCounts[category] ?: 0) + 1
            }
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
            tierBytes = tierBytes,
            tierCounts = tierCounts,
            categoryCounts = categoryCounts,
            categoryBytes = categoryBytes,
            platformCounts = platformCounts,
            topFolders = topFolders,
            mediaFiles = mediaFiles.sortedByDescending { it.lastModifiedMs },
            vaultFiles = vaultFiles.sortedByDescending { it.lastModifiedMs },
            archiveFiles = archiveFiles.sortedByDescending { it.sizeBytes },
            sensitiveFiles = sensitiveFiles,
            duplicateCount = duplicateCount,
            ignoredCount = ignoredCount,
            ignoredBytes = ignoredBytes,
        )
    }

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
    )

    private class FolderAccumulator(
        val path: String,
        val name: String,
        var fileCount: Int = 0,
        var totalBytes: Long = 0L,
        val categoryCounts: MutableMap<FileCategory, Int> = mutableMapOf(),
    )
}
