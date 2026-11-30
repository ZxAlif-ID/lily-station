package com.lilystation.app.engine

import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Environment
import com.lilystation.core.model.DiscoveredFile
import com.lilystation.core.model.StorageScanResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BatchRenameCaseMode(val label: String) {
    KEEP("Keep"),
    LOWER("lower"),
    UPPER("UPPER"),
    TITLE("Title Case"),
}

data class BatchRenameRule(
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val caseMode: BatchRenameCaseMode = BatchRenameCaseMode.KEEP,
    val useSequence: Boolean = false,
    val startNumber: Int = 1,
    val padDigits: Int = 2,
    val appendDateToken: Boolean = false,
)

/**
 * Bulk rename planner & safe two-pass renamer preventing cyclic collisions.
 */
object BatchRenameEngine {
    fun preview(files: List<File>, rule: BatchRenameRule): List<Pair<File, String>> {
        val usedByParent = mutableMapOf<String, MutableSet<String>>()
        val dateFmt = SimpleDateFormat("yyyyMMdd", Locale.US)

        return files.mapIndexed { index, file ->
            val origName = file.name
            val hasExt = file.isFile && origName.contains('.') && !origName.startsWith(".")
            var stem = if (hasExt) origName.substringBeforeLast('.') else origName
            val ext = if (hasExt) origName.substringAfterLast('.') else ""

            if (rule.findText.isNotEmpty()) {
                stem = stem.replace(rule.findText, rule.replaceText, ignoreCase = false)
            }
            stem = when (rule.caseMode) {
                BatchRenameCaseMode.KEEP -> stem
                BatchRenameCaseMode.LOWER -> stem.lowercase(Locale.ROOT)
                BatchRenameCaseMode.UPPER -> stem.uppercase(Locale.ROOT)
                BatchRenameCaseMode.TITLE -> stem.split(' ', '_', '-').joinToString("_") { part ->
                    part.lowercase(Locale.ROOT).replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                    }
                }
            }

            val datePart = if (rule.appendDateToken) {
                val ts = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                "_${dateFmt.format(Date(ts))}"
            } else {
                ""
            }
            val seqPart = if (rule.useSequence) {
                val n = (rule.startNumber + index).coerceAtLeast(0)
                val padded = n.toString().padStart(rule.padDigits.coerceIn(1, 5), '0')
                "_$padded"
            } else {
                ""
            }

            val combinedStem = sanitizeStem("${rule.prefix}$stem${rule.suffix}$datePart$seqPart")
                .ifEmpty { "item_${index + 1}" }

            val parentKey = file.parentFile?.absolutePath ?: ""
            val seen = usedByParent.getOrPut(parentKey) { mutableSetOf() }

            var candidate = if (ext.isNotEmpty()) "$combinedStem.$ext" else combinedStem
            var dedup = 1
            while (candidate.lowercase(Locale.ROOT) in seen) {
                candidate = if (ext.isNotEmpty()) "${combinedStem}_$dedup.$ext" else "${combinedStem}_$dedup"
                dedup++
            }
            seen.add(candidate.lowercase(Locale.ROOT))
            file to candidate
        }
    }

    fun execute(plan: List<Pair<File, String>>): Result<Int> = runCatching {
        val actionable = plan.filter { (src, nextName) -> src.exists() && src.name != nextName }
        if (actionable.isEmpty()) return@runCatching 0

        // Two-pass rename prevents swap/collision failures inside the same directory
        val temps = mutableListOf<Triple<File, File, String>>()
        try {
            actionable.forEachIndexed { idx, (src, finalName) ->
                val parent = src.parentFile ?: error("Missing parent directory for ${src.absolutePath}")
                val tempFile = File(parent, ".lily_tmp_${System.nanoTime()}_$idx")
                if (!src.renameTo(tempFile)) {
                    error("Cannot prepare rename for ${src.name}")
                }
                temps.add(Triple(src, tempFile, finalName))
            }

            var renamed = 0
            for ((_, tempFile, finalName) in temps) {
                val parent = tempFile.parentFile ?: continue
                var dest = File(parent, finalName)
                if (dest.exists()) {
                    val base = finalName.substringBeforeLast('.', finalName)
                    val ext = finalName.substringAfterLast('.', "")
                    var suffix = 1
                    while (dest.exists()) {
                        val alt = if (ext.isNotEmpty() && base != finalName) "${base}_$suffix.$ext" else "${finalName}_$suffix"
                        dest = File(parent, alt)
                        suffix++
                    }
                }
                if (!tempFile.renameTo(dest)) {
                    error("Failed final rename to ${dest.name}")
                }
                renamed++
            }
            renamed
        } catch (t: Throwable) {
            for ((orig, tempFile, _) in temps) {
                if (tempFile.exists() && !orig.exists()) {
                    runCatching { tempFile.renameTo(orig) }
                }
            }
            throw t
        }
    }

    private fun sanitizeStem(raw: String): String =
        raw.replace('/', '_').replace('\\', '_').replace("\u0000", "").trim()
}

data class TreemapNode(
    val name: String,
    val path: String,
    val bytes: Long,
    val itemCount: Int,
    val fraction: Float,
)

/**
 * Builds proportional treemap blocks from [StorageScanResult.topFolders].
 */
object StorageTreemapBuilder {
    fun build(scanResult: StorageScanResult?, maxNodes: Int = 6): List<TreemapNode> {
        val folders = scanResult?.topFolders.orEmpty().take(maxNodes)
        if (folders.isEmpty()) return emptyList()
        val totalBytes = folders.sumOf { it.totalBytes }.coerceAtLeast(1L).toFloat()
        return folders.map { folder ->
            TreemapNode(
                name = folder.name,
                path = folder.path,
                bytes = folder.totalBytes,
                itemCount = folder.fileCount,
                fraction = (folder.totalBytes.toFloat() / totalBytes).coerceIn(0.08f, 1f),
            )
        }
    }
}

/**
 * Pure Kotlin 64-bit difference hash (`dHash` on 9x8 grayscale grid) for visual near-duplicate
 * / burst photo detection without native C++ dependencies.
 */
object SimilarPhotoEngine {
    fun computeDHash64(luma9x8: IntArray): Long {
        require(luma9x8.size >= 72) { "Expected 9x8 (72) luma samples" }
        var hash = 0L
        var bit = 0
        for (row in 0 until 8) {
            val rowOffset = row * 9
            for (col in 0 until 8) {
                if (luma9x8[rowOffset + col] > luma9x8[rowOffset + col + 1]) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    fun findSimilarGroups(
        images: List<DiscoveredFile>,
        maxDistance: Int = 8,
        maxScanCount: Int = 500,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): List<List<DiscoveredFile>> {
        val candidates = images
            .sortedByDescending { it.lastModifiedMs }
            .take(maxScanCount)
        if (candidates.size < 2) return emptyList()

        val hashes = mutableListOf<Pair<DiscoveredFile, Long>>()
        candidates.forEachIndexed { idx, df ->
            if (idx % 20 == 0 || idx == candidates.lastIndex) {
                onProgress(idx + 1, candidates.size)
            }
            val hash = decodeImageDHash(File(df.path))
            if (hash != null) hashes.add(df to hash)
        }

        val used = BooleanArray(hashes.size)
        val groups = mutableListOf<List<DiscoveredFile>>()
        for (i in hashes.indices) {
            if (used[i]) continue
            val (baseFile, baseHash) = hashes[i]
            val cluster = mutableListOf(baseFile)
            used[i] = true
            for (j in (i + 1) until hashes.size) {
                if (used[j]) continue
                if (hammingDistance(baseHash, hashes[j].second) <= maxDistance) {
                    cluster.add(hashes[j].first)
                    used[j] = true
                }
            }
            if (cluster.size >= 2) {
                groups.add(cluster.sortedByDescending { it.sizeBytes })
            }
        }
        return groups.sortedByDescending { group -> group.drop(1).sumOf { it.sizeBytes } }
    }

    private fun decodeImageDHash(file: File): Long? {
        if (!file.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 72 && bounds.outHeight / (sample * 2) >= 72) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            val scaled = android.graphics.Bitmap.createScaledBitmap(decoded, 9, 8, true)
            if (scaled !== decoded) decoded.recycle()
            val pixels = IntArray(72)
            scaled.getPixels(pixels, 0, 9, 0, 0, 9, 8)
            scaled.recycle()

            val luma = IntArray(72) { i ->
                val p = pixels[i]
                (Color.red(p) * 30 + Color.green(p) * 59 + Color.blue(p) * 11) / 100
            }
            computeDHash64(luma)
        }.getOrNull()
    }
}

data class AppMediaBucket(
    val label: String,
    val path: String,
    val files: List<File>,
    val totalBytes: Long,
)

data class AppCleanerReport(
    val buckets: List<AppMediaBucket>,
    val emptyDirs: List<File>,
    val totalReclaimableBytes: Long,
)

/**
 * Safely scans WhatsApp / Telegram Sent & cache directories + empty folders without touching Android/data.
 */
object AppMediaCleanerEngine {
    fun scan(root: File = Environment.getExternalStorageDirectory()): AppCleanerReport {
        if (!root.exists() || !root.isDirectory) {
            return AppCleanerReport(emptyList(), emptyList(), 0L)
        }
        val bucketSpecs = listOf(
            "WhatsApp Sent Images" to "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent",
            "WhatsApp Sent Videos" to "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video/Sent",
            "WhatsApp Voice / Docs Sent" to "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents/Sent",
            "WhatsApp Legacy Sent" to "WhatsApp/Media/WhatsApp Images/Sent",
            "Telegram Cached Images" to "Android/media/org.telegram.messenger/Telegram/Telegram Images",
            "Telegram Cached Video" to "Android/media/org.telegram.messenger/Telegram/Telegram Video",
            "Telegram Legacy Cache" to "Telegram/Telegram Images",
        )

        val buckets = bucketSpecs.mapNotNull { (label, rel) ->
            val dir = File(root, rel)
            if (!dir.exists() || !dir.isDirectory) return@mapNotNull null
            val files = dir.listFiles()?.filter { it.isFile && it.name != ".nomedia" }.orEmpty()
            if (files.isEmpty()) return@mapNotNull null
            AppMediaBucket(
                label = label,
                path = dir.absolutePath,
                files = files,
                totalBytes = files.sumOf { it.length().coerceAtLeast(0L) },
            )
        }

        val skipNames = setOf(".git", ".lily_trash", "data", "obb")
        val emptyDirs = mutableListOf<File>()
        val topDirs = root.listFiles()?.filter { it.isDirectory } ?: emptyList()
        for (top in topDirs) {
            val topName = top.name
            if (topName == "Android" || topName == ".lily_trash" || topName == ".git") continue
            collectEmptyDirs(top, depth = 1, maxDepth = 4, skipNames = skipNames, out = emptyDirs)
            if (emptyDirs.size >= 150) break
        }

        val totalBytes = buckets.sumOf { it.totalBytes }
        return AppCleanerReport(
            buckets = buckets,
            emptyDirs = emptyDirs,
            totalReclaimableBytes = totalBytes,
        )
    }

    private fun collectEmptyDirs(
        dir: File,
        depth: Int,
        maxDepth: Int,
        skipNames: Set<String>,
        out: MutableList<File>,
    ) {
        if (depth > maxDepth || out.size >= 150) return
        if (dir.name in skipNames) return
        val children = dir.listFiles() ?: return
        if (children.isEmpty()) {
            out.add(dir)
            return
        }
        for (child in children) {
            if (child.isDirectory && !child.name.startsWith(".")) {
                collectEmptyDirs(child, depth + 1, maxDepth, skipNames, out)
            }
        }
    }
}
