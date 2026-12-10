package com.gameboost.data

/**
 * Pure package rules, kept free of Android APIs so they can be unit tested on the JVM.
 */
object PackageRules {

    /** Google Play services and Play Games play nicely with the tunnel and are excluded by default. */
    val DEFAULT_NETWORK_EXCLUSIONS: Set<String> = setOf(
        "com.google.android.gms",
        "com.google.android.play.games",
    )

    private val PACKAGE_NAME = Regex("""^[a-zA-Z_][a-zA-Z0-9_]*(\.[a-zA-Z_][a-zA-Z0-9_]*)+$""")

    /**
     * Packages that must stay outside the local VPN tunnel: this app, the game, the
     * Google defaults and every app the user allow-listed (chat, voice, ...).
     * Set [keepGoogleDefaults] to false for strict mode, which also drops Google
     * Play services traffic (stops Google push, but can break game sign-in).
     */
    fun networkExclusions(
        ownPackage: String,
        gamePackage: String?,
        userAllowList: Set<String>,
        keepGoogleDefaults: Boolean = true,
    ): Set<String> = buildSet {
        add(ownPackage)
        if (!gamePackage.isNullOrBlank()) add(gamePackage)
        if (keepGoogleDefaults) addAll(DEFAULT_NETWORK_EXCLUSIONS)
        userAllowList.asSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .forEach(::add)
    }

    /**
     * Packages that may never be force-stopped: Dominant Booster itself, the selected game,
     * the current launcher and keyboards.
     */
    fun isProtectedPackage(
        packageName: String,
        ownPackage: String,
        gamePackage: String?,
        launcherPackages: Set<String>,
        keyboardPackages: Set<String>,
    ): Boolean =
        packageName == ownPackage ||
            (!gamePackage.isNullOrBlank() && packageName == gamePackage) ||
            packageName in launcherPackages ||
            packageName in keyboardPackages

    /**
     * Requested packages minus protected packages minus system apps. Anything that
     * cannot be verified as a user app is treated as system by the caller.
     */
    fun stoppableTargets(
        requested: Set<String>,
        protectedPackages: Set<String>,
        systemPackages: Set<String>,
    ): Set<String> = requested - protectedPackages - systemPackages

    /** Defensive check before a package name is handed to a shell command. */
    fun isValidPackageName(packageName: String): Boolean =
        packageName.length in 3..255 && PACKAGE_NAME.matches(packageName)
}
