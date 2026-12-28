package com.gameboost.data

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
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
                        category = if (Build.VERSION.SDK_INT >= 26) {
                            info.category
                        } else {
                            GameDetector.CATEGORY_UNDEFINED
                        },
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
        return buildSet<String> {
            imm.enabledInputMethodList.forEach { add(it.packageName) }
            imm.inputMethodList.forEach { add(it.packageName) }
        }
    }

    /**
     * Full cross-brand protection set for force-stopping: this app, the selected game,
     * launchers, keyboards, default dialer/SMS, alarm/clock apps, assistant, enabled
     * accessibility services (force-stopping an app disables its accessibility
     * service on Android) and OEM game-mode services.
     */
    fun protectedPackages(gamePackage: String?): Set<String> {
        val raw = buildSet<String> {
            add(context.packageName)
            if (!gamePackage.isNullOrBlank()) add(gamePackage)
            addAll(homePackages())
            addAll(keyboardPackages())
            addAll(resolvePackages(Intent(Intent.ACTION_DIAL, Uri.parse("tel:100"))))
            addAll(resolvePackages(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:100"))))
            addAll(resolvePackages(Intent(AlarmClock.ACTION_SET_ALARM)))
            addAll(resolvePackages(Intent("android.intent.action.VOICE_ASSIST")))
            addAll(enabledAccessibilityPackages())
            addAll(PackageRules.NEVER_STOP_EXACT)
            addAll(PackageRules.OEM_GAME_MODE_PACKAGES)
            add("com.topjohnwu.magisk")
            runCatching {
                context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
            }.getOrNull()?.let { add(it) }
            Telephony.Sms.getDefaultSmsPackage(context)?.let { add(it) }
        }
        return raw.filter { it.isNotBlank() }.toSet()
    }

    /** Packages with an enabled accessibility service, so force-stop never turns them off. */
    fun enabledAccessibilityPackages(): Set<String> {
        val am = context.getSystemService(AccessibilityManager::class.java) ?: return emptySet()
        return runCatching {
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .mapNotNull { info ->
                    runCatching { info.resolveInfo?.serviceInfo?.packageName }.getOrNull()
                        ?: info.id?.substringBefore('/')?.takeIf { it.isNotBlank() }
                }
                .toSet()
        }.getOrDefault(emptySet())
    }

    /**
     * Finds an installed OEM game-mode app (Game Space, Game Launcher, Game Genie)
     * using known packages; returns null when none is installed.
     */
    fun findOemGameMode(): AppEntry? {
        for (pkg in PackageRules.OEM_GAME_MODE_PACKAGES) {
            val launch = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() ?: continue
            if (launch == null) continue
            val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
            return AppEntry(
                packageName = pkg,
                label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(pkg),
                isSystem = isSystemApp(info),
                isGame = false,
            )
        }
        return null
    }

    fun launchApp(packageName: String): Boolean {
        val launch = runCatching { pm.getLaunchIntentForPackage(packageName) }.getOrNull()
            ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch) }.isSuccess
    }

    fun openAppDetails(packageName: String): Boolean {
        val intent = android.content.Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun isPackageInstalled(packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        } != null
    }.getOrDefault(false)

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
