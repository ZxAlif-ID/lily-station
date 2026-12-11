package com.lilystation.core.model

/**
 * Dynamic, device-agnostic file classifier and Smart Ignore rule engine.
 * Works purely from filesystem metadata, extensions, sizes, and user-configurable rules.
 */
object DynamicStorageClassifier {

    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "flv", "wmv", "mpg", "mpeg")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "avif", "bmp", "svg", "tiff", "raw", "dng")
    private val audioExts = setOf("mp3", "m4a", "opus", "flac", "ogg", "oga", "wav", "aac", "amr", "wma", "mid", "midi", "m4b")
    private val docExts = setOf(
        // office / documents
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "epub", "tex",
        // text / data / config
        "md", "txt", "json", "xml", "csv", "tsv", "log", "yml", "yaml", "toml", "ini", "cfg", "conf",
        "properties", "html", "htm", "css", "sql",
        // source code
        "kt", "kts", "java", "py", "js", "mjs", "jsx", "tsx", "c", "h", "cpp", "hpp", "cs", "go", "rs",
        "rb", "php", "swift", "sh", "bat", "ps1", "gradle",
    )
    private val archiveExts = setOf(
        "zip", "7z", "rar", "tar", "zst", "xz", "gz", "bz2", "cbz", "cbr", "tgz", "tbz", "tbz2", "txz", "lz", "lz4", "lzma",
    )
    private val apkExts = setOf("apk", "apkm", "apks", "apk+", "xapk")

    private val junkExts = setOf(
        "tmp", "temp", "part", "crdownload", "download", "partial", "cache", "bak", "old", "swp", "swo", "dmp", "chk", "orig",
    )
    private val junkFileNames = setOf("thumbs.db", ".ds_store", "desktop.ini", ".trashed", "ehthumbs.db")
    private val junkDirNames = setOf(
        "cache", ".cache", "code_cache", "tmp", "temp", ".tmp", ".thumbnails", "thumbnails", ".trash", ".globaltrash",
        "lost.dir", ".trashed", "debug_log",
    )
    private val protectedMarkerNames = setOf(".nomedia", ".database_uuid")
    private val sensitiveNameTokens = listOf("cookies.txt", "apikey", "api_key", "secret", "id_rsa", "id_ed25519")
    private val sensitiveExts = setOf(".pem", ".key", ".p12", ".jks", ".keystore")
    private val msgstoreDateRegex = Regex("""msgstore-(\d{4}-\d{2}-\d{2})\..*\.db\.crypt\d+""")

    fun shouldIgnore(
        rawPath: String,
        fileSizeBytes: Long = 1L,
        config: ScanRulesConfig = ScanRulesConfig(),
    ): Boolean {
        val normalized = rawPath.replace('\\', '/').lowercase()
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        val fileName = segments.lastOrNull().orEmpty()

        if (fileName == ".nomedia" || fileName == ".database_uuid") return true
        if (config.ignoreZeroByteFiles && fileSizeBytes == 0L) return true
        if (config.ignoreExtensions.any { fileName.endsWith(it) }) return true

        val dirSegments = if (segments.size > 1) segments.dropLast(1) else emptyList()
        if (dirSegments.any { seg -> seg in config.ignoreDirNames }) return true

        return false
    }

    /**
     * True when a file is reclaimable junk the Cleaner can offer for review: zero-byte files,
     * temp / partial-download / backup leftovers, OS thumbnail caches, or anything in a cache/tmp/trash folder.
     * Folder-marker files (.nomedia, .database_uuid) are never junk.
     */
    fun isJunkOrTempCandidate(rawPath: String, fileSizeBytes: Long): Boolean {
        val normalized = rawPath.replace('\\', '/').lowercase()
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        val fileName = segments.lastOrNull().orEmpty()
        if (fileName.isEmpty() || fileName in protectedMarkerNames) return false

        if (fileSizeBytes <= 0L) return true
        if (fileName in junkFileNames) return true
        if (fileName.endsWith("~")) return true
        val ext = fileName.substringAfterLast('.', "")
        if (ext.isNotEmpty() && ext in junkExts) return true

        val dirSegments = if (segments.size > 1) segments.dropLast(1) else emptyList()
        return dirSegments.any { it in junkDirNames }
    }

    fun classifyTier(
        rawPath: String,
        fileSizeBytes: Long,
        config: ScanRulesConfig = ScanRulesConfig(),
    ): StorageTier {
        if (shouldIgnore(rawPath, fileSizeBytes, config)) return StorageTier.IGNORED

        val normalized = rawPath.replace('\\', '/').lowercase()
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        val fileName = segments.lastOrNull().orEmpty()
        val dirSegments = if (segments.size > 1) segments.dropLast(1) else emptyList()

        if (fileSizeBytes >= config.coldArchiveThresholdBytes ||
            config.coldArchiveExtensions.any { fileName.endsWith(it) }
        ) {
            return StorageTier.COLD_ARCHIVE
        }

        if (config.vaultExtensions.any { fileName.endsWith(it) } ||
            dirSegments.any { seg -> seg in config.customVaultFolders }
        ) {
            return StorageTier.INSTANT_VAULT
        }

        return StorageTier.MEDIA_COLLECTOR
    }

    fun detectCategory(fileName: String): FileCategory {
        val lower = fileName.lowercase()
        if (lower.endsWith(".tar.zst") ||
            lower.endsWith(".tar.xz") ||
            lower.endsWith(".tar.gz") ||
            lower.endsWith(".tar.bz2")
        ) {
            return FileCategory.ARCHIVES
        }
        val ext = lower.substringAfterLast('.', "")
        return when (ext) {
            in videoExts -> FileCategory.VIDEOS
            in imageExts -> FileCategory.IMAGES
            in audioExts -> FileCategory.AUDIO
            in docExts -> FileCategory.DOCUMENTS
            in archiveExts -> FileCategory.ARCHIVES
            in apkExts -> FileCategory.APKS
            else -> FileCategory.OTHER
        }
    }

    fun isSensitiveCredentialFile(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return sensitiveNameTokens.any { lower.contains(it) } ||
            sensitiveExts.any { lower.endsWith(it) }
    }

    /**
     * Selects only the latest rolling encrypted database snapshot (e.g. msgstore-YYYY-MM-DD.*.db.crypt14)
     * so redundant daily copies do not multiply backup storage usage.
     */
    fun selectLatestRollingDb(filenames: List<String>): String? {
        val candidates = filenames.filter {
            val lower = it.lowercase()
            lower.startsWith("msgstore") && lower.contains(".db.crypt")
        }
        if (candidates.isEmpty()) return null

        candidates.firstOrNull { it.equals("msgstore.db.crypt14", ignoreCase = true) }?.let {
            return it
        }

        return candidates.maxByOrNull { name ->
            msgstoreDateRegex.find(name.lowercase())?.groupValues?.get(1) ?: ""
        }
    }
}
