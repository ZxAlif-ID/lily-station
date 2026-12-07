package com.lilystation.app.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Process
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * In-app crash catcher, cross-session exit-reason recovery, and live diagnostic log dumper.
 * Merges crashes and diagnostics into a single auto-replaced `/sdcard/Lily/lily-station-latest.txt`
 * (falling back to `${context.filesDir}/logs/lily-station-latest.txt`).
 */
object LilyDiagnostics {
    const val LATEST_LOG_FILE_NAME = "lily-station-latest.txt"

    private const val PREFS_NAME = "lily_diagnostics_prefs"
    private const val KEY_LAST_EXIT_TS = "last_exit_reason_ts"
    private const val KEY_LAST_EXIT_SIG = "last_exit_reason_sig"
    private const val MAX_EVENTS = 300
    private const val MAX_CAPTURED_LOGCAT_LINES = 2000

    private val installed = AtomicBoolean(false)
    private val lock = Any()
    private val events = ArrayDeque<String>(MAX_EVENTS)

    private val captureScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private var captureJob: Job? = null
    @Volatile
    private var captureProcess: java.lang.Process? = null
    private val captureLock = Any()
    private val capturedLines = ArrayDeque<String>(MAX_CAPTURED_LOGCAT_LINES)

    fun log(tag: String, message: String) {
        val stamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        val line = "$stamp [$tag] $message"
        synchronized(lock) {
            if (events.size >= MAX_EVENTS) events.removeFirst()
            events.addLast(line)
        }
    }

    fun installCrashHandler(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                writeUncaughtCrashReport(appContext, thread, throwable)
            }
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
    }

    fun startCapture(context: Context) {
        if (!_isCapturing.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        synchronized(captureLock) {
            capturedLines.clear()
        }
        log("Capture", "Live diagnostic capture started")
        captureJob?.cancel()
        captureJob = captureScope.launch {
            streamProcessLogcat(appContext)
        }
    }

    suspend fun stopAndSaveCapture(context: Context): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            captureJob?.cancel()
            captureJob = null
            runCatching { captureProcess?.destroyForcibly() }
            captureProcess = null
            _isCapturing.value = false

            log("Capture", "Live diagnostic capture stopped and saved")

            val streamed = synchronized(captureLock) {
                val copy = capturedLines.toList()
                capturedLines.clear()
                copy
            }
            val logcatText = if (streamed.isNotEmpty()) {
                streamed.joinToString("\n")
            } else {
                captureProcessLogcat()
            }

            writeUnifiedDump(appContext, title = "LILY STATION LIVE CAPTURE LOG", logcatOverride = logcatText)
        }
    }

    suspend fun dumpDiagnosticLog(context: Context): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            writeUnifiedDump(
                appContext = context.applicationContext,
                title = "LILY STATION DIAGNOSTIC LOG",
                logcatOverride = null,
            )
        }
    }

    /**
     * Checks Android 11+ (API 30+) historical process exit reasons for OS/native/ANR crashes
     * from a prior session, deduplicating by timestamp and signature, and overwrites
     * `lily-station-latest.txt` with recovered details + bounded crash buffer logcat.
     */
    fun recoverCrossSessionCrashIfAny(context: Context): File? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            recoverHistoricalCrashApi30(context.applicationContext)
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun recoverHistoricalCrashApi30(appContext: Context): File? {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        val reasons = am.getHistoricalProcessExitReasons(appContext.packageName, 0, 10)
        val crashReasons = setOf(
            ApplicationExitInfo.REASON_CRASH,
            ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_ANR,
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
        )
        val latestCrash = reasons
            .filter { it.reason in crashReasons }
            .maxByOrNull { it.timestamp }
            ?: return null

        val sig = "${latestCrash.timestamp}_${latestCrash.reason}_${latestCrash.pid}"
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastTs = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
        val lastSig = prefs.getString(KEY_LAST_EXIT_SIG, null)

        if (!shouldRecordExitReason(latestCrash.timestamp, latestCrash.reason, sig, lastTs, lastSig)) {
            return null
        }

        prefs.edit()
            .putLong(KEY_LAST_EXIT_TS, latestCrash.timestamp)
            .putString(KEY_LAST_EXIT_SIG, sig)
            .apply()

        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(latestCrash.timestamp))
        val reasonLabel = exitReasonLabel(latestCrash.reason)
        val traceText = runCatching {
            latestCrash.traceInputStream?.bufferedReader()?.use { reader ->
                val raw = reader.readText()
                if (raw.length > 32_000) raw.take(32_000) + "\n...(truncated)" else raw
            }
        }.getOrNull().orEmpty()
        val crashLogcat = captureCrashBufferLogcat()

        val crashSection = buildString {
            appendLine("Exit Reason: $reasonLabel (code=${latestCrash.reason}, status=${latestCrash.status}, pid=${latestCrash.pid})")
            appendLine("Exit Timestamp: $stamp (${latestCrash.timestamp})")
            latestCrash.description?.takeIf { it.isNotBlank() }?.let { appendLine("Description: $it") }
            if (traceText.isNotBlank()) {
                appendLine()
                appendLine("--- EXIT TRACE ---")
                appendLine(traceText)
            }
        }.trimEnd()

        val report = formatUnifiedReport(
            title = "LILY STATION RECOVERED CRASH REPORT",
            metadataLines = buildMetadataLines(appContext, stamp),
            crashSection = crashSection,
            events = snapshotEvents(),
            logcatSection = crashLogcat,
        )

        saveInternalLastCrash(appContext, report)
        val outFile = writeReportToFile(resolveLatestLogFile(appContext), report)
        scanIfExternal(appContext, outFile)
        log("Diagnostics", "Recovered prior session $reasonLabel to ${outFile.absolutePath}")
        return outFile
    }

    private fun writeUnifiedDump(
        appContext: Context,
        title: String,
        logcatOverride: String?,
    ): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val lastCrashFile = File(File(appContext.filesDir, "logs"), "last_crash.txt")
        val crashText = if (lastCrashFile.isFile) {
            runCatching { lastCrashFile.readText() }.getOrElse { "Unable to read: ${it.message}" }
        } else {
            null
        }
        val logcatText = logcatOverride ?: captureProcessLogcat()
        val report = formatUnifiedReport(
            title = title,
            metadataLines = buildMetadataLines(appContext, stamp),
            crashSection = crashText,
            events = snapshotEvents(),
            logcatSection = logcatText,
        )
        val outFile = writeReportToFile(resolveLatestLogFile(appContext), report)
        scanIfExternal(appContext, outFile)
        log("Diagnostics", "Saved diagnostic dump to ${outFile.absolutePath}")
        return outFile
    }

    private fun writeUncaughtCrashReport(appContext: Context, thread: Thread, throwable: Throwable) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        log("FATAL", "Uncaught on ${thread.name}: ${throwable.javaClass.simpleName}: ${throwable.message}")
        val crashBody = buildString {
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine()
            appendLine("--- STACK TRACE ---")
            appendLine(Log.getStackTraceString(throwable))
        }.trimEnd()

        val report = formatUnifiedReport(
            title = "LILY STATION CRASH REPORT",
            metadataLines = buildMetadataLines(appContext, stamp),
            crashSection = crashBody,
            events = snapshotEvents().takeLast(80),
            logcatSection = null,
        )

        saveInternalLastCrash(appContext, report)
        runCatching {
            writeReportToFile(resolveLatestLogFile(appContext), report)
        }
    }

    private fun saveInternalLastCrash(appContext: Context, content: String) {
        runCatching {
            val internalDir = File(appContext.filesDir, "logs").apply { mkdirs() }
            File(internalDir, "last_crash.txt").writeText(content)
        }
    }

    private fun scanIfExternal(appContext: Context, outFile: File) {
        runCatching {
            if (!outFile.absolutePath.startsWith(appContext.filesDir.absolutePath)) {
                MediaScannerConnection.scanFile(
                    appContext,
                    arrayOf(outFile.absolutePath),
                    arrayOf("text/plain"),
                    null,
                )
            }
        }
    }

    fun resolveLatestLogFile(appContext: Context): File {
        val publicLilyDir = File(Environment.getExternalStorageDirectory(), "Lily")
        val canUsePublic = runCatching {
            if (!publicLilyDir.exists()) publicLilyDir.mkdirs()
            if (!publicLilyDir.isDirectory) return@runCatching false
            val probe = File(publicLilyDir, ".lily_write_probe")
            probe.writeText("ok")
            probe.delete()
            true
        }.getOrDefault(false)
        val dir = if (canUsePublic) publicLilyDir else File(appContext.filesDir, "logs").apply { mkdirs() }
        return File(dir, LATEST_LOG_FILE_NAME)
    }

    fun formatUnifiedReport(
        title: String,
        metadataLines: List<String>,
        crashSection: String?,
        events: List<String>,
        logcatSection: String?,
    ): String = buildString {
        appendLine("=== $title ===")
        metadataLines.forEach { appendLine(it) }
        appendLine()

        appendLine("--- LAST CRASH / EXIT INFO ---")
        if (!crashSection.isNullOrBlank()) {
            appendLine(crashSection.trimEnd())
        } else {
            appendLine("None recorded.")
        }
        appendLine()

        appendLine("--- RECENT IN-APP EVENTS (${events.size}) ---")
        events.forEach { appendLine(it) }
        appendLine()

        if (!logcatSection.isNullOrBlank()) {
            appendLine("--- LOGCAT ---")
            appendLine(logcatSection.trimEnd())
        }
    }

    fun writeReportToFile(targetFile: File, content: String): File {
        targetFile.parentFile?.mkdirs()
        targetFile.writeText(content, Charsets.UTF_8)
        return targetFile
    }

    fun shouldRecordExitReason(
        timestampMs: Long,
        reason: Int,
        signature: String,
        lastRecordedTs: Long,
        lastRecordedSig: String?,
    ): Boolean {
        if (timestampMs <= 0L) return false
        if (signature == lastRecordedSig) return false
        if (timestampMs < lastRecordedTs) return false
        if (timestampMs == lastRecordedTs && signature == lastRecordedSig) return false
        return reason > 0
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun exitReasonLabel(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "JVM_CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
        else -> "EXIT_$reason"
    }

    private fun buildMetadataLines(appContext: Context, stamp: String): List<String> {
        val pkgInfo = runCatching {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        }.getOrNull()
        val versionName = pkgInfo?.versionName ?: "unknown"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo?.longVersionCode ?: -1L
        } else {
            @Suppress("DEPRECATION")
            pkgInfo?.versionCode?.toLong() ?: -1L
        }

        val rt = Runtime.getRuntime()
        val heapUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        val heapMaxMb = rt.maxMemory() / (1024L * 1024L)

        val memInfo = ActivityManager.MemoryInfo()
        runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.getMemoryInfo(memInfo)
        }
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)

        return listOf(
            "Timestamp: $stamp",
            "App: ${appContext.packageName} v$versionName (code $versionCode)",
            "Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}) • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            "ABIs: ${Build.SUPPORTED_ABIS.joinToString()}",
            "JVM Heap: ${heapUsedMb}MB / ${heapMaxMb}MB • System RAM avail: ${availRamMb}MB / ${totalRamMb}MB (lowMemory=${memInfo.lowMemory})",
        )
    }

    private fun snapshotEvents(): List<String> = synchronized(lock) {
        events.toList()
    }

    private suspend fun streamProcessLogcat(appContext: Context) {
        val pid = Process.myPid()
        var proc: java.lang.Process? = null
        try {
            proc = ProcessBuilder("logcat", "-v", "time", "-T", "1", "--pid=$pid")
                .redirectErrorStream(true)
                .start()
            captureProcess = proc
            proc.inputStream.bufferedReader().use { reader ->
                while (_isCapturing.value && captureScope.isActive) {
                    val line = reader.readLine() ?: break
                    synchronized(captureLock) {
                        if (capturedLines.size >= MAX_CAPTURED_LOGCAT_LINES) {
                            capturedLines.removeFirst()
                        }
                        capturedLines.addLast(line)
                    }
                }
            }
        } catch (t: Throwable) {
            synchronized(captureLock) {
                capturedLines.addLast("Live logcat stream ended (${appContext.packageName}): ${t.message}")
            }
        } finally {
            runCatching { proc?.destroyForcibly() }
            if (captureProcess === proc) captureProcess = null
        }
    }

    private fun captureProcessLogcat(): String {
        val pid = Process.myPid()
        return runBoundedLogcat(
            cmd = listOf("logcat", "-d", "-v", "time", "-t", "400", "--pid=$pid"),
            maxLines = 450,
            emptyMessage = "(empty logcat)",
        )
    }

    private fun captureCrashBufferLogcat(): String =
        runBoundedLogcat(
            cmd = listOf("logcat", "-d", "-b", "crash", "-t", "200"),
            maxLines = 220,
            emptyMessage = "(empty crash logcat buffer)",
        )

    private fun runBoundedLogcat(cmd: List<String>, maxLines: Int, emptyMessage: String): String {
        var proc: java.lang.Process? = null
        return try {
            proc = ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start()
            val text = proc.inputStream.bufferedReader().use { reader ->
                buildString {
                    var lines = 0
                    while (lines < maxLines) {
                        val line = reader.readLine() ?: break
                        appendLine(line)
                        lines++
                    }
                }
            }
            proc.waitFor(3, TimeUnit.SECONDS)
            text.ifBlank { emptyMessage }
        } catch (t: Throwable) {
            "Unable to read logcat: ${t.message}"
        } finally {
            runCatching { proc?.destroyForcibly() }
        }
    }
}
