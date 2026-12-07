package com.lilystation.core.model

/**
 * Optional metadata enrichment parser for common social and downloader filename conventions.
 * Files without recognizable patterns are still indexed cleanly under generic categories/folders.
 */
object MediaFilenameParser {

    // Pattern: <creator>_YYYY-MM-DD-HH-MM-SS_<numericId>.ext
    private val socialTimestampRegex = Regex(
        """^(.+?)_(\d{4}-\d{2}-\d{2})-\d{2}-\d{2}-\d{2}_(\d+)\.\w+$"""
    )

    // Pattern: <title> #tag1 #tag2 [<mediaId>].ext (yt-dlp / Seal style)
    private val ytdlpIdRegex = Regex("""\[([A-Za-z0-9_-]{6,})]\.\w+$""")
    private val hashtagRegex = Regex("""#([A-Za-z0-9_]+)""")

    // Pattern: <creator>_YYYYMMDD_HHMMSS... or <creator>_YYYY_MM_DD_HH_MM_SS...
    private val datedHandleRegex = Regex(
        """^(.+?)_(\d{4})_?(\d{2})_?(\d{2})_\d+.*?(\s\(\d+\))?\.\w+$"""
    )
    private val duplicateSuffixRegex = Regex("""\s\(\d+\)\.\w+$""")
    private val dateOnlyPrefixRegex = Regex("""\d{4}_\d{2}_\d{2}""")

    fun parse(rawPath: String): ParsedMediaItem {
        val normalized = rawPath.replace('\\', '/')
        val lower = normalized.lowercase()
        val fileName = normalized.substringAfterLast('/')
        val platform = detectPlatform(lower, fileName)
        val isDup = duplicateSuffixRegex.containsMatchIn(fileName)

        socialTimestampRegex.find(fileName)?.let { match ->
            return ParsedMediaItem(
                path = normalized,
                fileName = fileName,
                platform = if (platform == MediaPlatform.OTHER) MediaPlatform.TIKTOK else platform,
                creator = match.groupValues[1],
                capturedDate = match.groupValues[2],
                externalId = match.groupValues[3],
                isDuplicateCopy = isDup,
            )
        }

        val ytdlpId = ytdlpIdRegex.find(fileName)?.groupValues?.get(1)
        val tags = hashtagRegex.findAll(fileName).map { "#${it.groupValues[1]}" }.distinct().toList()
        if (ytdlpId != null || tags.isNotEmpty()) {
            return ParsedMediaItem(
                path = normalized,
                fileName = fileName,
                platform = if (platform == MediaPlatform.OTHER) MediaPlatform.YTDLP else platform,
                externalId = ytdlpId,
                tags = tags,
                isDuplicateCopy = isDup,
            )
        }

        datedHandleRegex.find(fileName)?.let { match ->
            val rawCreator = match.groupValues[1]
            val creator = if (rawCreator.equals("IMG", ignoreCase = true) ||
                rawCreator.equals("VID", ignoreCase = true) ||
                dateOnlyPrefixRegex.matches(rawCreator)
            ) {
                null
            } else {
                rawCreator
            }
            val date = "${match.groupValues[2]}-${match.groupValues[3]}-${match.groupValues[4]}"
            return ParsedMediaItem(
                path = normalized,
                fileName = fileName,
                platform = platform,
                creator = creator,
                capturedDate = date,
                isDuplicateCopy = isDup,
            )
        }

        return ParsedMediaItem(
            path = normalized,
            fileName = fileName,
            platform = platform,
            isDuplicateCopy = isDup,
        )
    }

    fun detectPlatform(lowerPath: String, fileName: String): MediaPlatform = when {
        lowerPath.contains("/tiktok/") -> MediaPlatform.TIKTOK
        lowerPath.contains("/seal/") || ytdlpIdRegex.containsMatchIn(fileName) -> MediaPlatform.YTDLP
        lowerPath.contains("/instagram/") ||
            lowerPath.contains("/instapro") ||
            lowerPath.contains("/myinsta/") -> MediaPlatform.INSTAGRAM
        lowerPath.contains("/screenshots/") || fileName.startsWith("Screenshot_", ignoreCase = true) ->
            MediaPlatform.SCREENSHOTS
        lowerPath.contains("/camera/") || lowerPath.contains("/dcim/camera") -> MediaPlatform.CAMERA
        lowerPath.contains("/download/") || lowerPath.contains("/downloads/") -> MediaPlatform.DOWNLOADS
        else -> MediaPlatform.OTHER
    }
}
