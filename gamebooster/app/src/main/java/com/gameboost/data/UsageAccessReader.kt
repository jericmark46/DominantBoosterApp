package com.gameboost.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * Reads Android's own usage statistics ("Apps with usage access") so the app can
 * show which user apps were genuinely used recently, instead of blindly killing
 * sleeping cached apps and causing restart heat.
 */
object UsageAccessReader {

    private const val LOOKBACK_MS: Long = 3 * 24 * 60 * 60 * 1000L // 3 days

    fun hasAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            runCatching {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            }.getOrDefault(AppOpsManager.MODE_IGNORED)
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            }.getOrDefault(AppOpsManager.MODE_IGNORED)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun readActivity(context: Context, nowMs: Long = System.currentTimeMillis()): Map<String, BackgroundAdvisor.ActivityInfo> {
        if (!hasAccess(context)) return emptyMap()
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, nowMs - LOOKBACK_MS, nowMs)
        }.getOrNull().orEmpty()

        val byPkg = HashMap<String, BackgroundAdvisor.ActivityInfo>()
        for (s in stats) {
            val pkg = s.packageName ?: continue
            if (pkg.isBlank()) continue
            val prev = byPkg[pkg]
            val lastUsed = maxOf(prev?.lastTimeUsedMs ?: 0L, s.lastTimeUsed)
            val fg = (prev?.foregroundMs ?: 0L) + s.totalTimeInForeground
            val bucket = if (Build.VERSION.SDK_INT >= 28) {
                runCatching { usm.appStandbyBucket }.getOrDefault(BackgroundAdvisor.BUCKET_UNKNOWN)
            } else {
                BackgroundAdvisor.BUCKET_UNKNOWN
            }
            byPkg[pkg] = BackgroundAdvisor.ActivityInfo(pkg, lastUsed, fg, bucket)
        }
        return byPkg
    }

    fun openUsageAccessSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
        val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    /**
     * Opens the per-app Battery screen ("Unrestricted / Optimized / Restricted")
     * on AOSP/Pixel/Samsung/Transsion builds that handle APP_BATTERY_SETTINGS, and
     * falls back to App info (where Battery usage is one tap away) on OEMs that don't.
     */
    fun openAppBatterySettings(context: Context, packageName: String): Boolean {
        val battery = Intent(
            "android.intent.action.APP_BATTERY_SETTINGS",
            Uri.parse("package:$packageName"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(battery) }.isSuccess) return true
        return AppRepository(context).openAppDetails(packageName)
    }

    /** Opens the system battery optimization list (no prompt loop). */
    fun openBatteryOptimizationList(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
