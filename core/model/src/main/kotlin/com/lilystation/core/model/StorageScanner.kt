package com.lilystation.core.model

import java.io.File
import java.util.PriorityQueue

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
        val maxIndexed = config.maxIndexedItems.coerceAtLeast(1)
        val maxMedia = maxMediaPreviewItems.coerceAtLeast(1)

        val byOldestFirst = compareBy<DiscoveredFile> { it.lastModifiedMs }.thenBy { it.path }
        val bySmallestFirst = compareBy<DiscoveredFile> { it.sizeBytes }.thenBy { it.path }

        val mediaHeap = PriorityQueue(maxMedia + 1, byOldestFirst)
        val vaultHeap = PriorityQueue(maxIndexed + 1, byOldestFirst)
        val archiveHeap = PriorityQueue(maxIndexed + 1, bySmallestFirst)
        val sensitiveFiles = mutableListOf<DiscoveredFile>()
        val audioHeap = PriorityQueue(maxIndexed + 1, byOldestFirst)
        val docHeap = PriorityQueue(maxIndexed + 1, byOldestFirst)
        val apkHeap = PriorityQueue(maxIndexed + 1, byOldestFirst)
        val largeHeap = PriorityQueue(maxIndexed + 1, bySmallestFirst)
        val junkHeap = PriorityQueue(maxIndexed + 1, bySmallestFirst)

        val visitedCanonicalDirs = mutableSetOf<String>()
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

                if (DynamicStorageClassifier.isJunkOrTempCandidate(scopedPath, size)) {
                    offerTopKBySize(
                        junkHeap,
                        maxIndexed,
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
                if (maxMediaPreviewItems > 0 && (category == FileCategory.VIDEOS || category == FileCategory.IMAGES)) {
                    offerTopKByDate(mediaHeap, maxMedia, discovered)
                }
                if (tier == StorageTier.INSTANT_VAULT) {
                    offerTopKByDate(vaultHeap, maxIndexed, discovered)
                }
                if (tier == StorageTier.COLD_ARCHIVE || category == FileCategory.ARCHIVES) {
                    offerTopKBySize(archiveHeap, maxIndexed, discovered)
                }
                when (category) {
                    FileCategory.AUDIO -> offerTopKByDate(audioHeap, maxIndexed, discovered)
                    FileCategory.DOCUMENTS -> offerTopKByDate(docHeap, maxIndexed, discovered)
                    FileCategory.APKS -> offerTopKByDate(apkHeap, maxIndexed, discovered)
                    else -> Unit
                }
                if (size >= largeThreshold) {
                    offerTopKBySize(largeHeap, maxIndexed, discovered)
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
            mediaFiles = if (maxMediaPreviewItems > 0) mediaHeap.sortedByDescending { it.lastModifiedMs } else emptyList(),
            vaultFiles = vaultHeap.sortedByDescending { it.lastModifiedMs },
            archiveFiles = archiveHeap.sortedByDescending { it.sizeBytes },
            sensitiveFiles = sensitiveFiles.toList(),
            duplicateCount = duplicateCount,
            ignoredCount = ignoredCount,
            ignoredBytes = ignoredBytes,
            audioFiles = audioHeap.sortedByDescending { it.lastModifiedMs },
            docFiles = docHeap.sortedByDescending { it.lastModifiedMs },
            apkFiles = apkHeap.sortedByDescending { it.lastModifiedMs },
            largeFiles = largeHeap.sortedByDescending { it.sizeBytes },
            junkFiles = junkHeap.sortedByDescending { it.sizeBytes },
        )
    }

    private fun offerTopKByDate(
        heap: PriorityQueue<DiscoveredFile>,
        limit: Int,
        candidate: DiscoveredFile,
    ) {
        if (heap.size < limit) {
            heap.offer(candidate)
            return
        }
        val smallest = heap.peek() ?: return
        if (candidate.lastModifiedMs > smallest.lastModifiedMs ||
            (candidate.lastModifiedMs == smallest.lastModifiedMs && candidate.path > smallest.path)
        ) {
            heap.poll()
            heap.offer(candidate)
        }
    }

    private fun offerTopKBySize(
        heap: PriorityQueue<DiscoveredFile>,
        limit: Int,
        candidate: DiscoveredFile,
    ) {
        if (heap.size < limit) {
            heap.offer(candidate)
            return
        }
        val smallest = heap.peek() ?: return
        if (candidate.sizeBytes > smallest.sizeBytes ||
            (candidate.sizeBytes == smallest.sizeBytes && candidate.path > smallest.path)
        ) {
            heap.poll()
            heap.offer(candidate)
        }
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
