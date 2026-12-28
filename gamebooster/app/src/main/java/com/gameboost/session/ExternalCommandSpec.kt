package com.gameboost.session

import com.gameboost.data.PackageRules

/**
 * Pure command contract so other apps can connect to Dominant Booster without
 * Shizuku, root or a companion service:
 * - Explicit broadcasts from Tasker, MacroDroid, OEM launchers or scripts.
 * - Deep links (`dominantbooster://boost?package=...&profile=...`, `dominantbooster://stop`).
 * - Internal notification / Quick Settings tile intents (separate actions, never
 *   confused with external input).
 *
 * Kept free of Android imports so parsing rules are unit tested on the JVM.
 */
data class ExternalCommand(
    val type: Type,
    val packageName: String? = null,
    val profileId: String? = null,
) {
    enum class Type { START, STOP, TOGGLE }
}

object ExternalCommandSpec {

    const val ACTION_EXTERNAL_START = "com.gameboost.action.EXTERNAL_START"
    const val ACTION_EXTERNAL_STOP = "com.gameboost.action.EXTERNAL_STOP"
    const val ACTION_EXTERNAL_TOGGLE = "com.gameboost.action.EXTERNAL_TOGGLE"

    /** Activity intent action for deep links / launcher shortcuts. */
    const val ACTION_BOOST_NOW = "com.gameboost.action.BOOST_NOW"

    const val EXTRA_PACKAGE = "package"
    const val EXTRA_PROFILE = "profile"

    const val DEEP_LINK_SCHEME = "dominantbooster"
    const val DEEP_LINK_HOST_BOOST = "boost"
    const val DEEP_LINK_HOST_STOP = "stop"

    fun isSafePackageName(value: String?): Boolean =
        value != null && PackageRules.isValidPackageName(value)

    fun sanitizePackage(value: String?): String? =
        value?.trim()?.takeIf { isSafePackageName(it) }

    fun sanitizeProfileId(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() && it.length <= 32 && it.all { c -> c.isLetterOrDigit() || c == '_' || c == '-' } }

    fun parse(
        action: String?,
        packageExtra: String?,
        profileExtra: String?,
        deepLinkHost: String? = null,
    ): ExternalCommand? {
        val pkg = sanitizePackage(packageExtra)
        val profile = sanitizeProfileId(profileExtra)
        return when (action) {
            ACTION_EXTERNAL_START, ACTION_BOOST_NOW -> ExternalCommand(ExternalCommand.Type.START, pkg, profile)
            ACTION_EXTERNAL_STOP -> ExternalCommand(ExternalCommand.Type.STOP)
            ACTION_EXTERNAL_TOGGLE -> ExternalCommand(ExternalCommand.Type.TOGGLE, pkg, profile)
            androidIntentViewAction() -> when (deepLinkHost) {
                DEEP_LINK_HOST_BOOST -> ExternalCommand(ExternalCommand.Type.START, pkg, profile)
                DEEP_LINK_HOST_STOP -> ExternalCommand(ExternalCommand.Type.STOP)
                else -> null
            }
            else -> null
        }
    }

    private fun androidIntentViewAction(): String = "android.intent.action.VIEW"
}
