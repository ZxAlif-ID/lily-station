package com.lilystation.app.engine

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Streaming file digest helper using a fixed 64 KB buffer so large media/archive files
 * can be hashed on mobile devices without unbounded memory allocation.
 */
object ChecksumEngine {

    private const val BUFFER_SIZE_BYTES = 64 * 1024
    private val hexDigits = "0123456789abcdef".toCharArray()

    fun sha256(file: File): String = digestFile(file, "SHA-256")

    fun md5(file: File): String = digestFile(file, "MD5")

    private fun digestFile(file: File, algorithm: String): String {
        require(file.exists() && file.isFile) {
            "Cannot compute $algorithm for non-file path: ${file.absolutePath}"
        }
        val digest = MessageDigest.getInstance(algorithm)
        val buffer = ByteArray(BUFFER_SIZE_BYTES)
        FileInputStream(file).use { input ->
            while (true) {
                val bytesRead = input.read(buffer)
                if (bytesRead <= 0) break
                digest.update(buffer, 0, bytesRead)
            }
        }
        return toLowerHex(digest.digest())
    }

    private fun toLowerHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hexDigits[v ushr 4]
            out[i * 2 + 1] = hexDigits[v and 0x0F]
        }
        return String(out)
    }
}
