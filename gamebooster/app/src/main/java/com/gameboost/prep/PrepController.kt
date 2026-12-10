package com.gameboost.prep

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File
import java.util.Locale

data class MemoryReading(
    val availableBytes: Long,
    val totalBytes: Long,
    val thresholdBytes: Long,
    val lowMemory: Boolean,
) {
    val percentAvailable: Int
        get() = if (totalBytes <= 0L) 0 else ((availableBytes * 100L) / totalBytes).toInt()
}

data class PrepResult(
    val memoryBefore: MemoryReading?,
    val memoryAfter: MemoryReading?,
    val cacheFreedBytes: Long,
    val candidateApps: Int,
    val killedApps: Int,
    val dndReady: Boolean,
    val summary: String,
)

/**
 * Honest "ready" work. Android gives a normal app no API to free another app's
 * memory, so this only reports real numbers, clears this app's own cache and
 * uses the legacy background stop where the platform still honors it.
 */
object PrepController {

    fun readMemory(context: Context): MemoryReading? = runCatching {
        val manager = context.getSystemService(ActivityManager::class.java) ?: return null
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        MemoryReading(
            availableBytes = info.availMem,
            totalBytes = info.totalMem,
            thresholdBytes = info.threshold,
            lowMemory = info.lowMemory,
        )
    }.getOrNull()

    fun clearOwnCache(context: Context): Long {
        val cache = context.cacheDir ?: return 0L
        var freed = 0L
        runCatching {
            cache.listFiles()?.forEach { file ->
                freed += sizeOf(file)
                file.deleteRecursively()
            }
        }
        return freed
    }

    /** Android 14 ignores app-requested background kills for other packages. */
    fun canKillBackground(): Boolean = Build.VERSION.SDK_INT < 34

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val gb = bytes / 1024.0 / 1024.0 / 1024.0
        return if (gb >= 1.0) {
            String.format(Locale.US, "%.1f GB", gb)
        } else {
            String.format(Locale.US, "%.0f MB", bytes / 1024.0 / 1024.0)
        }
    }

    private fun sizeOf(file: File): Long =
        if (file.isDirectory) file.listFiles()?.sumOf(::sizeOf) ?: 0L else file.length()
}
