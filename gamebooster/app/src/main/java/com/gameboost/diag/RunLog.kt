package com.gameboost.diag

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque
import java.util.concurrent.Executors

/**
 * A small, always-on run log. Every entry is kept in memory (so a report can
 * always be built) and appended to a daily file under files/logs, so a report
 * written after the app was closed still contains the earlier events.
 *
 * There is no fake data here: only events the app actually performs are logged.
 */
object RunLog {

    private const val MAX_MEMORY_LINES = 800
    private const val KEEP_DAYS = 7L
    private const val MAX_FILES = 14

    private val lines = ConcurrentLinkedDeque<String>()
    private val io = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "dominant-booster-log").apply { isDaemon = true }
    }

    @Volatile
    private var directory: File? = null

    fun init(context: Context) {
        if (directory != null) return
        synchronized(this) {
            if (directory != null) return
            val dir = File(context.filesDir, "logs")
            runCatching { dir.mkdirs() }
            directory = dir
            prune(dir)
            val today = File(dir, dailyName(System.currentTimeMillis()))
            if (today.exists()) {
                runCatching {
                    val tail = today.readLines().takeLast(MAX_MEMORY_LINES)
                    synchronized(lines) {
                        tail.forEach { line ->
                            if (lines.size >= MAX_MEMORY_LINES) lines.removeFirst()
                            lines.addLast(line)
                        }
                    }
                }
            }
        }
    }

    fun log(tag: String, message: String) {
        val line = "${stamp()} [$tag] $message"
        synchronized(lines) {
            if (lines.size >= MAX_MEMORY_LINES) lines.removeFirst()
            lines.addLast(line)
        }
        Log.d("DominantBooster", line)
        val dir = directory ?: return
        io.execute {
            runCatching {
                val file = File(dir, dailyName(System.currentTimeMillis()))
                file.appendText(line + "\n")
            }
        }
    }

    fun snapshot(): List<String> = synchronized(lines) { lines.toList() }

    fun clear(context: Context) {
        synchronized(lines) { lines.clear() }
        val dir = File(context.filesDir, "logs")
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    private fun dailyName(now: Long): String =
        "run-" + SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now)) + ".log"

    private fun prune(dir: File) {
        val files = runCatching {
            dir.listFiles { file -> file.isFile && file.name.startsWith("run-") }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
        }.getOrDefault(emptyList())
        val cutoff = System.currentTimeMillis() - KEEP_DAYS * 24L * 60L * 60L * 1000L
        files.forEachIndexed { index, file ->
            if (index >= MAX_FILES || file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }
}
