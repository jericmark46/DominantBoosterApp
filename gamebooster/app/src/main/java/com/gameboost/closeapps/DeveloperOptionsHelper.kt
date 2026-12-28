package com.gameboost.closeapps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * Android has no public API that force-stops another app on Android 14+. For
 * background limits, [ProcessLimitController] uses Android's own process-limit
 * override during a boost session and restores it on exit. This helper handles
 * Developer options shortcuts, battery exemption and the WRITE_SECURE_SETTINGS
 * ADB command (used by Private DNS). No Shizuku or Accessibility bridge is used.
 */
object DeveloperOptionsHelper {

    fun isDeveloperOptionsEnabled(context: Context): Boolean = runCatching {
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0,
        ) == 1
    }.getOrDefault(false)

    fun openDeveloperOptions(context: Context): Boolean =
        open(context, Intent("android.settings.APPLICATION_DEVELOPMENT_SETTINGS"))

    fun openAppSettings(context: Context): Boolean =
        open(context, Intent(Settings.ACTION_APPLICATION_SETTINGS))

    fun isIgnoringBatteryOptimizations(context: Context): Boolean = runCatching {
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName)
            ?: false
    }.getOrDefault(false)

    /**
     * Shows the system battery-optimization prompt (or the list when already
     * exempt). This helps the foreground service survive when the app is closed.
     */
    fun requestBatteryExemption(context: Context): Boolean {
        val intent = if (isIgnoringBatteryOptimizations(context)) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.fromParts("package", context.packageName, null),
            )
        }
        return open(context, intent)
    }

    fun adbGrantCommand(packageName: String): String =
        "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

    private fun open(context: Context, intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
