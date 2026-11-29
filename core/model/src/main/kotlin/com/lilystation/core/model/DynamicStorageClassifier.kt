package com.lilystation.core.model

/**
 * Dynamic, device-agnostic file classifier and Smart Ignore rule engine.
 * Works purely from filesystem metadata, extensions, sizes, and user-configurable rules.
 */
object DynamicStorageClassifier {

    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "avif")
    private val audioExts = setOf("mp3", "m4a", "opus", "flac", "ogg", "wav", "aac")
    private val docExts = setOf("pdf", "md", "txt", "json", "xml", "csv", "xlsx", "docx", "pptx")
    private val archiveExts = setOf("zip", "7z", "rar", "tar", "zst", "xz", "gz", "bz2", "cbz")
    private val apkExts = setOf("apk", "apkm", "apks", "xapk")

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
        if (lower.endsWith(".tar.zst") || lower.endsWith(".tar.xz") || lower.endsWith(".tar.gz")) {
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
