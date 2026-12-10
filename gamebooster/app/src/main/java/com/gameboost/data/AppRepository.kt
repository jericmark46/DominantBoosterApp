package com.gameboost.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.inputmethod.InputMethodManager
import java.text.Collator

data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val isGame: Boolean,
)

class AppRepository(private val context: Context) {

    private val pm = context.packageManager

    /**
     * Lists launchable apps without decoding icons. Icons are loaded lazily by
     * [AppIcons] only for rows that are actually on screen, which keeps app
     * startup cheap on phones with many installed apps.
     */
    fun launchableApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val seen = HashSet<String>()
        val collator = Collator.getInstance()
        return resolved.asSequence()
            .mapNotNull { it.activityInfo?.applicationInfo }
            .filter { it.packageName != context.packageName }
            .filter { seen.add(it.packageName) }
            .map { info ->
                AppEntry(
                    packageName = info.packageName,
                    label = pm.getApplicationLabel(info).toString(),
                    isSystem = isSystemApp(info),
                    isGame = GameDetector.isGame(
                        category = if (Build.VERSION.SDK_INT >= 26) info.category else 0,
                        packageName = info.packageName,
                    ),
                )
            }
            .sortedWith(Comparator { a, b -> collator.compare(a.label, b.label) })
            .toList()
    }

    fun homePackages(): Set<String> = resolvePackages(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
    )

    fun keyboardPackages(): Set<String> {
        val imm = context.getSystemService(InputMethodManager::class.java) ?: return emptySet()
        return buildSet {
            imm.enabledInputMethodList.forEach { add(it.packageName) }
            imm.inputMethodList.forEach { add(it.packageName) }
        }.filterNotNull().toSet()
    }

    fun protectedPackages(gamePackage: String?): Set<String> = buildSet {
        add(context.packageName)
        if (!gamePackage.isNullOrBlank()) add(gamePackage)
        addAll(homePackages())
        addAll(keyboardPackages())
    }

    /**
     * Missing or unreadable packages are treated as system so they can never be
     * selected for a force stop.
     */
    fun isSystemPackage(packageName: String): Boolean = runCatching {
        isSystemApp(pm.getApplicationInfo(packageName, 0))
    }.getOrDefault(true)

    private fun resolvePackages(intent: Intent): Set<String> {
        val resolved = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun isSystemApp(info: ApplicationInfo): Boolean =
        (info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
}
