package com.gameboost.closeapps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.gameboost.data.Prefs

data class ProcessLimitApplyResult(
    val limitApplied: Boolean,
    val limitPermissionGranted: Boolean,
    val developerOptionsOn: Boolean,
    val secureSettingsGranted: Boolean,
    val activeLimit: Int,
) {
    val fullyAutomatic: Boolean
        get() = limitApplied && developerOptionsOn
}

/**
 * Controls Android's real Background process limit (`IActivityManager.setProcessLimit`)
 * and temporarily enables Developer options during a boost session, restoring the
 * exact previous values afterwards.
 *
 * Verified against AOSP `android14-release`:
 * - `ActivityManagerService.setProcessLimit(int)` requires `SET_PROCESS_LIMIT`
 *   (`signature|privileged|development`), sets `mOverrideMaxCachedProcesses` and
 *   immediately runs `trimApplicationsLocked(...)` on cached processes.
 * - The override lives in memory only (`mOverrideMaxCachedProcesses`, default -1),
 *   so a reboot always resets it to Standard. Turning
 *   `development_settings_enabled` off in Settings.Global does NOT reset it in AMS,
 *   so [restore] explicitly sets the saved limit back before restoring Developer
 *   options.
 * - Both `SET_PROCESS_LIMIT` and `WRITE_SECURE_SETTINGS` carry the `development`
 *   protection flag, so one-time `adb shell pm grant` grants them without root or
 *   Shizuku. The app still never force-stops other apps.
 *
 * Binder access uses reflection on `ActivityManager.getService()` and the
 * `IActivityManager` interface methods (both marked plain `@UnsupportedAppUsage`
 * with no maxTargetSdk on Android 14+). Every write is verified by reading back
 * from system_server; nothing is reported as applied unless the read-back matches.
 */
object ProcessLimitController {

    const val PERMISSION_SET_PROCESS_LIMIT = "android.permission.SET_PROCESS_LIMIT"

    fun hasLimitPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION_SET_PROCESS_LIMIT) ==
            PackageManager.PERMISSION_GRANTED

    fun hasSecureSettingsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /** Can set the cached background process limit right now. */
    fun canSetLimit(context: Context): Boolean = hasLimitPermission(context)

    /** Can also switch Developer options on/off silently (same grant as Private DNS). */
    fun canToggleDeveloperOptions(context: Context): Boolean = hasSecureSettingsPermission(context)

    /**
     * Single-line command that runs both grants inside the phone's shell (`;` inside
     * quotes), so it pastes cleanly into PowerShell 5.1, PowerShell 7, cmd or bash.
     */
    fun adbGrantCommand(packageName: String): String =
        "adb shell \"pm grant $packageName $PERMISSION_SET_PROCESS_LIMIT; " +
            "pm grant $packageName ${Manifest.permission.WRITE_SECURE_SETTINGS}\""

    fun isDeveloperOptionsEnabled(context: Context): Boolean =
        DeveloperOptionsHelper.isDeveloperOptionsEnabled(context)

    /** Current override from system_server: -1 = Standard, 0 = none, 1..4 = max N. Null if unreadable. */
    fun readCurrentLimit(): Int? = runCatching { callProcessLimit(null) }.getOrNull()

    /**
     * Applies the user's limit for a session. Snapshots the previous process limit
     * and Developer options flag ONLY ONCE (while `prefs.limitOverridden` is false),
     * so a sticky service restart or a second apply never overwrites the snapshot
     * with our own boosted values.
     */
    fun applyForSession(context: Context, prefs: Prefs, limitValue: Int): ProcessLimitApplyResult {
        val target = ProcessLimitOptions.sanitize(limitValue)
        val limitPerm = hasLimitPermission(context)
        val securePerm = hasSecureSettingsPermission(context)

        if (!prefs.limitOverridden) {
            prefs.prevProcessLimit = readCurrentLimit() ?: ProcessLimitOptions.STANDARD
            prefs.prevDevOptionsEnabled = readDevOptionsRaw(context)
            prefs.limitOverridden = true
        }
        prefs.appliedProcessLimit = target

        if (securePerm) {
            runCatching {
                Settings.Global.putInt(
                    context.contentResolver,
                    Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                    1,
                )
            }
        }
        val devOn = isDeveloperOptionsEnabled(context)

        var limitOk = false
        if (limitPerm) {
            limitOk = runCatching { callProcessLimit(target) == target }.getOrDefault(false)
        }
        prefs.limitAppliedInSession = limitOk

        return ProcessLimitApplyResult(
            limitApplied = limitOk,
            limitPermissionGranted = limitPerm,
            developerOptionsOn = devOn,
            secureSettingsGranted = securePerm,
            activeLimit = if (limitOk) target else (readCurrentLimit() ?: ProcessLimitOptions.STANDARD),
        )
    }

    /**
     * Restores the saved background process limit FIRST, then the previous
     * Developer options setting. Safe to call repeatedly; a no-op when nothing is
     * overridden. Returns true when everything that needed restoring is back.
     */
    fun restore(context: Context, prefs: Prefs): Boolean {
        if (!prefs.limitOverridden) return true

        var limitOk = true
        if (prefs.limitAppliedInSession || hasLimitPermission(context)) {
            if (hasLimitPermission(context)) {
                limitOk = runCatching { callProcessLimit(prefs.prevProcessLimit) == prefs.prevProcessLimit }
                    .getOrDefault(false)
            } else {
                // Permission was revoked mid-session. The override is in-memory only
                // and clears on reboot, and we cannot restore silently without it.
                limitOk = false
            }
        }

        var devOk = true
        if (hasSecureSettingsPermission(context)) {
            // Default behavior requested by the user: Developer options closes
            // when the game session ends. Opt-out restores its exact prior value.
            val target = if (prefs.closeDevOptionsAfter) 0 else prefs.prevDevOptionsEnabled
            runCatching {
                Settings.Global.putInt(
                    context.contentResolver,
                    Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                    target,
                )
            }
            devOk = readDevOptionsRaw(context) == target
        }

        // Keep the snapshot only if a write failed transiently while we still hold
        // the permission needed to finish it; that lets the next cleanup/app-open retry.
        val retryUseful = (!limitOk && hasLimitPermission(context)) ||
            (!devOk && hasSecureSettingsPermission(context))
        if (!retryUseful) {
            prefs.limitOverridden = false
            prefs.limitAppliedInSession = false
        }
        return limitOk && devOk
    }

    private fun readDevOptionsRaw(context: Context): Int = runCatching {
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0,
        )
    }.getOrDefault(0)

    /**
     * Single reflection point. Invoking `IActivityManager` interface `Method`
     * objects checks hidden-API access on the annotated interface method (plain
     * `@UnsupportedAppUsage`, greylist, not blocked). Returns the process limit
     * AFTER an optional `setProcessLimit(valueToSet)` call.
     */
    @SuppressLint("BlockedPrivateApi", "DiscouragedApi", "PrivateApi")
    private fun callProcessLimit(valueToSet: Int?): Int? {
        val amClass = Class.forName("android.app.ActivityManager")
        val iam = amClass.getMethod("getService").invoke(null) ?: return null
        val iface = Class.forName("android.app.IActivityManager")
        if (valueToSet != null) {
            iface.getMethod("setProcessLimit", Int::class.javaPrimitiveType)
                .invoke(iam, valueToSet)
        }
        return (iface.getMethod("getProcessLimit").invoke(iam) as? Number)?.toInt()
    }
}
