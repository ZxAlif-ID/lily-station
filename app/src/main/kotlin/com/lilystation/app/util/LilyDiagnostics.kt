package com.lilystation.app.util

import android.app.ActivityManager
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Process
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * In-app crash catcher and diagnostic log dumper.
 * Writes crash reports and manual dumps to `/sdcard/Lily/` (with private app-dir fallback).
 */
object LilyDiagnostics {
    private const val MAX_EVENTS = 200
    private val installed = AtomicBoolean(false)
    private val lock = Any()
    private val events = ArrayDeque<String>(MAX_EVENTS)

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
                writeCrashReport(appContext, thread, throwable)
            }
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
    }

    suspend fun dumpDiagnosticLog(context: Context): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val outDir = resolveOutputDirectory(appContext)
            val outFile = File(outDir, "lily-station-log-$stamp.txt")

            val report = buildString {
                appendLine("=== LILY STATION DIAGNOSTIC LOG ===")
                appendHeaderMetadata(appContext, stamp)
                appendLine()

                val lastCrash = File(File(appContext.filesDir, "logs"), "last_crash.txt")
                if (lastCrash.isFile) {
                    appendLine("--- LAST SAVED CRASH REPORT ---")
                    appendLine(runCatching { lastCrash.readText() }.getOrElse { "Unable to read: ${it.message}" })
                    appendLine()
                } else {
                    appendLine("--- LAST SAVED CRASH REPORT ---")
                    appendLine("None recorded.")
                    appendLine()
                }

                appendLine("--- RECENT IN-APP EVENTS (${snapshotEvents().size}) ---")
                snapshotEvents().forEach { appendLine(it) }
                appendLine()

                appendLine("--- APP LOGCAT TAIL (PID ${Process.myPid()}) ---")
                appendLine(captureProcessLogcat())
            }

            outFile.writeText(report)
            MediaScannerConnection.scanFile(
                appContext,
                arrayOf(outFile.absolutePath),
                arrayOf("text/plain"),
                null,
            )
            log("Diagnostics", "Saved diagnostic dump to ${outFile.absolutePath}")
            outFile
        }
    }

    private fun writeCrashReport(appContext: Context, thread: Thread, throwable: Throwable) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        log("FATAL", "Uncaught on ${thread.name}: ${throwable.javaClass.simpleName}: ${throwable.message}")
        val body = buildString {
            appendLine("=== LILY STATION CRASH REPORT ===")
            appendHeaderMetadata(appContext, stamp)
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine()
            appendLine("--- STACK TRACE ---")
            appendLine(Log.getStackTraceString(throwable))
            appendLine("--- LAST IN-APP EVENTS ---")
            snapshotEvents().takeLast(80).forEach { appendLine(it) }
        }

        runCatching {
            val internalDir = File(appContext.filesDir, "logs").apply { mkdirs() }
            File(internalDir, "last_crash.txt").writeText(body)
        }

        runCatching {
            val publicLilyDir = File(Environment.getExternalStorageDirectory(), "Lily")
            if (publicLilyDir.exists() || publicLilyDir.mkdirs()) {
                val outFile = File(publicLilyDir, "lily-crash-$stamp.txt")
                outFile.writeText(body)
            }
        }
    }

    private fun resolveOutputDirectory(appContext: Context): File {
        val publicLilyDir = File(Environment.getExternalStorageDirectory(), "Lily")
        val canUsePublic = runCatching {
            if (!publicLilyDir.exists()) publicLilyDir.mkdirs()
            if (!publicLilyDir.isDirectory) return@runCatching false
            val probe = File(publicLilyDir, ".lily_write_probe")
            probe.writeText("ok")
            probe.delete()
            true
        }.getOrDefault(false)
        if (canUsePublic) return publicLilyDir

        return (appContext.getExternalFilesDir("logs") ?: File(appContext.filesDir, "logs")).apply {
            mkdirs()
        }
    }

    private fun StringBuilder.appendHeaderMetadata(appContext: Context, stamp: String) {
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

        appendLine("Timestamp: $stamp")
        appendLine("App: ${appContext.packageName} v$versionName (code $versionCode)")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}) • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("JVM Heap: ${heapUsedMb}MB / ${heapMaxMb}MB • System RAM avail: ${availRamMb}MB / ${totalRamMb}MB (lowMemory=${memInfo.lowMemory})")
    }

    private fun snapshotEvents(): List<String> = synchronized(lock) {
        events.toList()
    }

    private fun captureProcessLogcat(): String {
        val pid = Process.myPid()
        var proc: java.lang.Process? = null
        return try {
            proc = ProcessBuilder("logcat", "-d", "-v", "time", "-t", "400", "--pid=$pid")
                .redirectErrorStream(true)
                .start()
            val text = proc.inputStream.bufferedReader().use { reader ->
                buildString {
                    var lines = 0
                    while (lines < 500) {
                        val line = reader.readLine() ?: break
                        appendLine(line)
                        lines++
                    }
                }
            }
            proc.waitFor(3, TimeUnit.SECONDS)
            text.ifBlank { "(empty logcat)" }
        } catch (t: Throwable) {
            "Unable to read logcat: ${t.message}"
        } finally {
            runCatching { proc?.destroyForcibly() }
        }
    }
}
