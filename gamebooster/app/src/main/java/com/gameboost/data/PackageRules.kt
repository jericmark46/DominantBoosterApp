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

    /**
     * Packages that are never stopped even if a caller asks explicitly, on top of
     * system/protected checks. Stopping any of these can freeze the screen, lock
     * the user out, silence alarms, cut calls or kill Shizuku / the booster itself.
     */
    val NEVER_STOP_EXACT: Set<String> = setOf(
        "com.android.systemui",
        "com.android.settings",
        "com.android.keyguard",
        "com.android.phone",
        "com.android.providers.telephony",
        "moe.shizuku.privileged.api",
        "com.topjohnwu.magisk",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
    )

    /** Prefixes of system UI / lockscreen / OEM game-mode engines that must keep running. */
    val NEVER_STOP_PREFIXES: List<String> = listOf(
        "com.android.systemui",
        "com.android.keyguard",
        "com.transsion.gamemode",
        "com.transsion.gamespace",
        "com.samsung.android.game",
        "com.xiaomi.joyose",
        "com.xiaomi.gameturbo",
        "com.coloros.gamespace",
        "com.oplus.games",
        "com.vivo.gamecube",
    )

    /**
     * Known OEM game-mode / Game Space packages. Connected apps: Dominant Booster
     * can open them so their native performance mode runs alongside boost, and
     * they are permanently protected from close lists / process stops.
     */
    val OEM_GAME_MODE_PACKAGES: List<String> = listOf(
        "com.transsion.gamespace.app",
        "com.transsion.gamemode",
        "com.samsung.android.game.gamehome",
        "com.samsung.android.game.gametools",
        "com.coloros.gamespace",
        "com.oplus.games",
        "com.xiaomi.gameturbo",
        "com.asus.gamecenter",
        "cn.nubia.gamelauncher",
        "com.vivo.gamecube",
    )

    /**
     * Heavy background social/video/shopping apps that are reasonable one-tap close-list
     * suggestions. Messengers/call apps (WhatsApp, Messenger, Telegram, Viber, WeChat)
     * are deliberately NOT auto-suggested so calls and messages are not silenced.
     */
    val SUGGESTED_HEAVY_PREFIXES: List<String> = listOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.ss.android.ugc.aweme",
        "com.facebook.katana",
        "com.instagram.android",
        "com.google.android.youtube",
        "com.shopee.",
        "com.lazada.",
        "com.einnovation.temu",
        "com.alibaba.aliexpresshd",
        "com.pinterest",
        "com.snapchat.android",
        "com.twitter.android",
        "com.x.android",
        "tv.twitch.android.app",
        "com.netflix.mediaclient",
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

    fun isNeverStopPackage(packageName: String, ownPackage: String? = null): Boolean {
        if (packageName.isBlank()) return true
        if (!ownPackage.isNullOrBlank() && packageName == ownPackage) return true
        if (packageName in NEVER_STOP_EXACT) return true
        return NEVER_STOP_PREFIXES.any { prefix ->
            packageName == prefix || packageName.startsWith("$prefix.")
        }
    }

    /**
     * Requested packages minus protected packages, allow-listed apps and system apps.
     * Anything that cannot be verified as a user app is treated as system by the caller.
     */
    fun stoppableTargets(
        requested: Set<String>,
        protectedPackages: Set<String>,
        systemPackages: Set<String>,
        allowPackages: Set<String> = emptySet(),
        ownPackage: String? = null,
        gamePackage: String? = null,
    ): Set<String> = requested
        .asSequence()
        .filter { isValidPackageName(it) }
        .filter { it != gamePackage }
        .filterNot { isNeverStopPackage(it, ownPackage) }
        .toSet() - protectedPackages - systemPackages - allowPackages

    /**
     * One-tap suggestion helper: returns heavy background apps among [candidateUserApps]
     * (caller passes non-system apps), never touching protected or allow-listed apps.
     */
    fun suggestedCloseTargets(
        candidateUserApps: Set<String>,
        protectedPackages: Set<String>,
        allowPackages: Set<String>,
        ownPackage: String? = null,
    ): Set<String> = candidateUserApps
        .asSequence()
        .filter { candidate ->
            SUGGESTED_HEAVY_PREFIXES.any { prefix ->
                candidate == prefix.removeSuffix(".") ||
                    (prefix.endsWith('.') && candidate.startsWith(prefix)) ||
                    (!prefix.endsWith('.') && candidate.startsWith("$prefix."))
            }
        }
        .filter { isValidPackageName(it) && !isNeverStopPackage(it, ownPackage) }
        .toSet() - protectedPackages - allowPackages

    /** Defensive check before a package name is handed to a shell command. */
    fun isValidPackageName(packageName: String): Boolean =
        packageName.length in 3..255 && PACKAGE_NAME.matches(packageName)
}
