package com.lilystation.core.model

enum class StorageTier {
    INSTANT_VAULT,
    MEDIA_COLLECTOR,
    COLD_ARCHIVE,
    IGNORED,
}

enum class MediaPlatform(val displayName: String) {
    TIKTOK("TikTok"),
    YTDLP("yt-dlp"),
    INSTAGRAM("Instagram"),
    SCREENSHOTS("Screenshots"),
    CAMERA("Camera"),
    DOWNLOADS("Downloads"),
    OTHER("Other"),
}

enum class ArchiveFormat(val extension: String, val label: String) {
    ZIP(".zip", "ZIP AES"),
    SEVEN_Z(".7z", "7Z LZMA2"),
    TAR_ZST(".tar.zst", "TAR.ZST"),
    RAR(".rar", "RAR"),
    TAR_XZ(".tar.xz", "TAR.XZ"),
}

enum class FileCategory(val label: String) {
    VIDEOS("Videos"),
    IMAGES("Images"),
    AUDIO("Audio"),
    DOCUMENTS("Docs"),
    ARCHIVES("Archives"),
    APKS("APKs"),
    OTHER("Other"),
}

data class ScanRulesConfig(
    val coldArchiveThresholdBytes: Long = 300L * 1024L * 1024L,
    val ignoreZeroByteFiles: Boolean = true,
    val enablePlatformEnrichment: Boolean = true,
    val ignoreDirNames: Set<String> = setOf(
        ".thumbnails",
        ".trash",
        ".globaltrash",
        ".shared",
        ".links",
        ".git",
        ".gs",
        ".gs_fs0",
        "cache",
        "debug_log",
        "tmp",
    ),
    val ignoreExtensions: Set<String> = setOf(".tmp", ".part", ".chk.tmp", ".enc.tmp", ".bak"),
    val vaultExtensions: Set<String> = setOf(
        ".md",
        ".pdf",
        ".txt",
        ".json",
        ".xml",
        ".yaml",
        ".yml",
        ".tachibk",
        ".img",
        ".key",
        ".pem",
        ".csv",
    ),
    val coldArchiveExtensions: Set<String> = setOf(
        ".zip",
        ".7z",
        ".rar",
        ".tar",
        ".zst",
        ".xz",
        ".gz",
        ".iso",
        ".mkv",
        ".crypt14",
        ".crypt15",
    ),
    val customVaultFolders: Set<String> = setOf("vault", "soul", "persona", "backups", "documents"),
    /** Files at or above min(this, coldArchiveThresholdBytes) are listed in `largeFiles`. */
    val largeFileFloorBytes: Long = 50L * 1024L * 1024L,
    /** Max entries retained per indexed list (audio/docs/apks/large/junk/archives). */
    val maxIndexedItems: Int = 1000,
)

data class ParsedMediaItem(
    val path: String,
    val fileName: String,
    val platform: MediaPlatform,
    val creator: String? = null,
    val externalId: String? = null,
    val tags: List<String> = emptyList(),
    val capturedDate: String? = null,
    val isDuplicateCopy: Boolean = false,
)

data class DiscoveredFile(
    val path: String,
    val relativePath: String,
    val folderPath: String,
    val fileName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val tier: StorageTier,
    val category: FileCategory,
    val mediaInfo: ParsedMediaItem? = null,
    val isSensitiveCredential: Boolean = false,
)

data class DiscoveredFolder(
    val path: String,
    val name: String,
    val fileCount: Int,
    val totalBytes: Long,
    val dominantCategory: FileCategory,
)

data class StorageScanResult(
    val rootPath: String,
    val scannedAtMs: Long,
    val totalScannedFiles: Int,
    val tierBytes: Map<StorageTier, Long>,
    val tierCounts: Map<StorageTier, Int>,
    val categoryCounts: Map<FileCategory, Int>,
    val categoryBytes: Map<FileCategory, Long>,
    val platformCounts: Map<MediaPlatform, Int>,
    val topFolders: List<DiscoveredFolder>,
    val mediaFiles: List<DiscoveredFile>,
    val vaultFiles: List<DiscoveredFile>,
    val archiveFiles: List<DiscoveredFile>,
    val sensitiveFiles: List<DiscoveredFile>,
    val duplicateCount: Int,
    val ignoredCount: Int,
    val ignoredBytes: Long,
    val audioFiles: List<DiscoveredFile> = emptyList(),
    val docFiles: List<DiscoveredFile> = emptyList(),
    val apkFiles: List<DiscoveredFile> = emptyList(),
    val largeFiles: List<DiscoveredFile> = emptyList(),
    val junkFiles: List<DiscoveredFile> = emptyList(),
) {
    /** Indexed files for a category (lists are capped by [ScanRulesConfig.maxIndexedItems]). */
    fun filesForCategory(category: FileCategory): List<DiscoveredFile> = when (category) {
        FileCategory.VIDEOS, FileCategory.IMAGES -> mediaFiles.filter { it.category == category }
        FileCategory.AUDIO -> audioFiles
        FileCategory.DOCUMENTS -> docFiles
        FileCategory.APKS -> apkFiles
        FileCategory.ARCHIVES -> archiveFiles.filter { it.category == FileCategory.ARCHIVES }
        FileCategory.OTHER -> (mediaFiles + vaultFiles + archiveFiles + largeFiles + sensitiveFiles)
            .filter { it.category == FileCategory.OTHER }
            .distinctBy { it.path }
    }

    val totalTrackedBytes: Long
        get() = (tierBytes[StorageTier.MEDIA_COLLECTOR] ?: 0L) +
            (tierBytes[StorageTier.COLD_ARCHIVE] ?: 0L) +
            (tierBytes[StorageTier.INSTANT_VAULT] ?: 0L)
}
