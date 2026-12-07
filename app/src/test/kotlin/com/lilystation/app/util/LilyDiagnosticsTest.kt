package com.lilystation.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LilyDiagnosticsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun writeReportOverwritesSingleLatestFileInsteadOfAppending() {
        val dir = tempFolder.newFolder("lily_logs")
        val latestFile = File(dir, LilyDiagnostics.LATEST_LOG_FILE_NAME)

        val firstReport = LilyDiagnostics.formatUnifiedReport(
            title = "LILY STATION CRASH REPORT",
            metadataLines = listOf("Timestamp: 20261207-100000", "App: com.lilystation.app v0.4.0-alpha.6"),
            crashSection = "First crash trace",
            events = listOf("10:00:00.000 [App] started"),
            logcatSection = null,
        )
        LilyDiagnostics.writeReportToFile(latestFile, firstReport)
        assertTrue(latestFile.isFile)
        assertTrue(latestFile.readText().contains("First crash trace"))

        val secondReport = LilyDiagnostics.formatUnifiedReport(
            title = "LILY STATION DIAGNOSTIC LOG",
            metadataLines = listOf("Timestamp: 20261207-100500", "App: com.lilystation.app v0.4.0-alpha.6"),
            crashSection = null,
            events = listOf("10:05:00.000 [Capture] saved"),
            logcatSection = "I/LilyStation: ok",
        )
        LilyDiagnostics.writeReportToFile(latestFile, secondReport)

        val filesInDir = dir.listFiles()?.map { it.name }.orEmpty()
        assertEquals(listOf("lily-station-latest.txt"), filesInDir)

        val finalContent = latestFile.readText()
        assertTrue(finalContent.contains("=== LILY STATION DIAGNOSTIC LOG ==="))
        assertTrue(finalContent.contains("None recorded."))
        assertTrue(finalContent.contains("--- LOGCAT ---"))
        assertFalse(finalContent.contains("First crash trace"))
    }

    @Test
    fun exitReasonDeduplicationRejectsRepeatsAndOlderTimestamps() {
        val sigA = "10000_4_1234"
        assertTrue(
            LilyDiagnostics.shouldRecordExitReason(
                timestampMs = 10_000L,
                reason = 4,
                signature = sigA,
                lastRecordedTs = 0L,
                lastRecordedSig = null,
            ),
        )
        assertFalse(
            LilyDiagnostics.shouldRecordExitReason(
                timestampMs = 10_000L,
                reason = 4,
                signature = sigA,
                lastRecordedTs = 10_000L,
                lastRecordedSig = sigA,
            ),
        )
        assertFalse(
            LilyDiagnostics.shouldRecordExitReason(
                timestampMs = 9_000L,
                reason = 5,
                signature = "9000_5_999",
                lastRecordedTs = 10_000L,
                lastRecordedSig = sigA,
            ),
        )
        assertTrue(
            LilyDiagnostics.shouldRecordExitReason(
                timestampMs = 11_000L,
                reason = 6,
                signature = "11000_6_1235",
                lastRecordedTs = 10_000L,
                lastRecordedSig = sigA,
            ),
        )
    }
}
