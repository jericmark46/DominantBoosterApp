package com.gameboost.closeapps

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.gameboost.data.AppRepository
import com.gameboost.data.PackageRules
import com.gameboost.data.Prefs

object CloseAppsHelper {

    /** Opens the system App Info screen, where the user can tap "Force stop". */
    fun openAppInfo(context: Context, packageName: String) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /**
     * Only meaningful below Android 14. On Android 14+ the platform ignores this
     * call for other apps, so the UI does not offer it there.
     */
    fun killBackground(context: Context, packages: Set<String>): Int {
        if (Build.VERSION.SDK_INT >= 34) return 0
        val am = context.getSystemService(ActivityManager::class.java) ?: return 0
        return packages.count { pkg ->
            runCatching { am.killBackgroundProcesses(pkg) }.isSuccess
        }
    }

    /**
     * Filters user requests through the protected list and drops system apps.
     * This is the only path that reaches killBackgroundProcesses().
     */
    fun resolveTargets(context: Context, prefs: Prefs, requested: Set<String>): Set<String> {
        val repo = AppRepository(context)
        val protectedPackages = repo.protectedPackages(prefs.gamePackage)
        val systemPackages = requested.filter { repo.isSystemPackage(it) }.toSet()
        return PackageRules.stoppableTargets(
            requested,
            protectedPackages,
            systemPackages,
            prefs.allowPackages,
            context.packageName,
            gamePackage = prefs.gamePackage,
        )
    }
}
