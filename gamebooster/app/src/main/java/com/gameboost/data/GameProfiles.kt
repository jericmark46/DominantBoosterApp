package com.gameboost.data

/**
 * A per-game preset. It only touches settings this app is allowed to change on
 * the phone; it never claims a server-side advantage. Adding another game later
 * is just another entry here.
 */
data class GameProfile(
    val id: String,
    val title: String,
    val shortName: String,
    val packages: List<String>,
    val dnsProviderId: String,
    val enableNetworkFocus: Boolean,
    val enableDnd: Boolean,
    val applyDnsWhenGranted: Boolean,
    val changeSummary: List<String>,
    val inGameTips: List<String>,
    val disclaimer: String,
)

object GameProfiles {

    private const val MOONTON_DISCLAIMER =
        "Fan-made local tool. Not affiliated with Moonton or Mobile Legends: Bang Bang. " +
            "There is no special server route, priority matchmaking, official connection or " +
            "guaranteed ping improvement; it only changes settings on this phone."

    val mobileLegends = GameProfile(
        id = "mlbb",
        title = "Mobile Legends: Bang Bang",
        shortName = "MLBB",
        packages = listOf("com.mobile.legends", "com.vng.mlbbvn"),
        dnsProviderId = "cloudflare",
        enableNetworkFocus = true,
        enableDnd = true,
        applyDnsWhenGranted = true,
        changeSummary = listOf(
            "Selects Mobile Legends on the dashboard.",
            "Turns on network focus so social apps, ads and updates stop competing for " +
                "your connection. MLBB itself always stays connected.",
            "Turns on Do Not Disturb, so calls and notifications do not cover the match.",
            "Prefers Cloudflare Private DNS for name lookups when the one-time ADB grant " +
                "is present. DNS does not change in-match ping.",
            "Keeps the heat monitor, ping test and background-process checklist ready.",
        ),
        inGameTips = listOf(
            "Use stable Wi-Fi 5 GHz or mobile data and do not switch networks mid-match.",
            "Pick the highest graphics/FPS level your phone can hold without overheating; " +
                "a lower, stable FPS is better than a high, stuttering one.",
            "Do not charge while playing if the phone gets hot; heat causes CPU/GPU throttling.",
            "Remove a thick case and keep the phone cool.",
            "MLBB's own in-game network indicator is the source of truth for match ping; " +
                "this app can only measure your general connection.",
            "Close apps you do not need: App info > Force stop on Android 14+, or " +
                "Developer options > Background process limit.",
        ),
        disclaimer = MOONTON_DISCLAIMER,
    )

    val all: List<GameProfile> = listOf(mobileLegends)

    fun forPackage(packageName: String): GameProfile? =
        all.firstOrNull { profile ->
            profile.packages.any { known ->
                packageName == known || packageName.startsWith("$known.")
            }
        }

    fun byId(id: String): GameProfile? = all.firstOrNull { it.id == id }
}
