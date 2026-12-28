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
    val enableAutoProcessLimit: Boolean = true,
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
        // Heat-safe default: local-VPN network focus drops other apps' packets, so
        // chat/video/Google push apps keep retrying connections and wake the radio,
        // which raises battery/modem temperature instead of cooling the phone.
        enableNetworkFocus = false,
        enableDnd = true,
        applyDnsWhenGranted = true,
        enableAutoProcessLimit = true,
        changeSummary = listOf(
            "Selects Mobile Legends on the dashboard.",
            "Turns ON auto background process limit during boost: temporarily enables Developer " +
                "options and sets Background process limit to your chosen value (default At most " +
                "1 process). When you stop or leave, it restores your previous limit and closes " +
                "Developer options again. Needs the one-time ADB grant.",
            "Keeps network focus OFF by default: a packet-dropping VPN makes blocked " +
                "apps retry nonstop and heats the modem/CPU. Turn it on manually only if you need it.",
            "Turns off strict 'Block Google push' so Play services do not retry-loop.",
            "Turns on Do Not Disturb, so calls and notifications do not cover the match.",
            "Prefers Cloudflare Private DNS for name lookups when the one-time ADB grant " +
                "is present. DNS does not change in-match ping.",
            "Keeps the heat monitor, ping test and no-heat background guides ready.",
        ),
        inGameTips = listOf(
            "Use stable Wi-Fi 5 GHz or mobile data and do not switch networks mid-match.",
            "Pick the highest graphics/FPS level your phone can hold without overheating; " +
                "a lower, stable FPS is better than a high, stuttering one.",
            "Do not charge while playing if the phone gets hot; heat causes CPU/GPU throttling.",
            "Turn Battery Saver OFF while gaming if the phone feels sluggish, and remove a thick case.",
            "MLBB's own in-game network indicator is the source of truth for match ping; " +
                "this app can only measure your general connection.",
            "While the background process limit is active, idle chat apps are trimmed as cached " +
                "processes so their notifications can be delayed until you leave the game.",
            "For lasting background quiet without killing anything, also set heavy apps to " +
                "Battery > Restricted once in the Background apps card.",
        ),
        disclaimer = MOONTON_DISCLAIMER,
    )

    private fun fanMadeDisclaimer(gameTitle: String, publisher: String): String =
        "Fan-made local tool. Not affiliated with $publisher or $gameTitle. " +
            "There is no special server route, priority matchmaking, official connection or " +
            "guaranteed ping improvement; it only changes settings on this phone."

    private fun standardChangeSummary(gameLabel: String): List<String> = listOf(
        "Selects $gameLabel (if installed) on the dashboard.",
        "Turns ON auto background process limit during boost: temporarily enables Developer " +
            "options and sets Background process limit to your chosen value (default At most " +
            "1 process). When the session ends it restores your previous limit and closes " +
            "Developer options. Needs the one-time ADB grant.",
        "Keeps network focus OFF by default and 'Block Google push' OFF so dropped VPN packets " +
            "do not cause modem/CPU retry heat.",
        "Turns on Do Not Disturb (when DND access is granted) so calls do not cover the match.",
        "Prefers Cloudflare Private DNS when the WRITE_SECURE_SETTINGS grant is present. DNS " +
            "does not change in-match ping.",
    )

    private fun standardTips(gameLabel: String): List<String> = listOf(
        "Use stable Wi-Fi 5 GHz or mobile data and do not switch networks mid-match.",
        "Pick the graphics/FPS level your phone can hold steady without overheating.",
        "Do not charge while playing if the phone gets hot; heat throttles CPU/GPU.",
        "Keep Battery Saver OFF while gaming and remove a thick case when hot.",
        "While the process limit is active, idle chat apps are cached-trimmed so their " +
            "notifications can be delayed until after the session.",
        "$gameLabel's own network indicator is the source of truth for in-match ping.",
    )

    private fun heatSafeProfile(
        id: String,
        title: String,
        shortName: String,
        packages: List<String>,
        publisher: String,
    ): GameProfile = GameProfile(
        id = id,
        title = title,
        shortName = shortName,
        packages = packages,
        dnsProviderId = "cloudflare",
        enableNetworkFocus = false,
        enableDnd = true,
        applyDnsWhenGranted = true,
        enableAutoProcessLimit = true,
        changeSummary = standardChangeSummary(title),
        inGameTips = standardTips(shortName),
        disclaimer = fanMadeDisclaimer(title, publisher),
    )

    val wildRift = heatSafeProfile(
        id = "wildrift",
        title = "League of Legends: Wild Rift",
        shortName = "Wild Rift",
        packages = listOf("com.riotgames.league.wildrift", "com.riotgames.league.wildriftvn"),
        publisher = "Riot Games",
    )

    val pubgMobile = heatSafeProfile(
        id = "pubg",
        title = "PUBG Mobile / BGMI",
        shortName = "PUBG",
        packages = listOf(
            "com.tencent.ig",
            "com.pubg.krmobile",
            "com.rekoo.pubgm",
            "com.vng.pubgmobile",
            "com.battlegroundsmobile.india",
        ),
        publisher = "PUBG / Krafton / Tencent",
    )

    val freeFire = heatSafeProfile(
        id = "freefire",
        title = "Free Fire",
        shortName = "Free Fire",
        packages = listOf("com.dts.freefireth", "com.dts.freefiremax"),
        publisher = "Garena",
    )

    val codMobile = heatSafeProfile(
        id = "codm",
        title = "Call of Duty: Mobile",
        shortName = "CODM",
        packages = listOf(
            "com.activision.callofduty.shooter",
            "com.garena.game.codm",
            "com.vng.codmvn",
            "com.tencent.tmgp.cod",
        ),
        publisher = "Activision / Tencent / Garena",
    )

    val honorOfKings = heatSafeProfile(
        id = "hok",
        title = "Honor of Kings",
        shortName = "HoK",
        packages = listOf(
            "com.levelinfinite.honorofkings",
            "com.tencent.honorofkings",
            "com.tencent.tmgp.sgame",
        ),
        publisher = "TiMi / Level Infinite",
    )

    val arenaOfValor = heatSafeProfile(
        id = "aov",
        title = "Arena of Valor",
        shortName = "AoV",
        packages = listOf(
            "com.garena.game.kgvn",
            "com.garena.game.kgth",
            "com.garena.game.kgtw",
            "com.garena.game.kgid",
            "com.garena.game.kgmy",
            "com.garena.game.kges",
        ),
        publisher = "TiMi / Garena",
    )

    val roblox = heatSafeProfile(
        id = "roblox",
        title = "Roblox",
        shortName = "Roblox",
        packages = listOf("com.roblox.client"),
        publisher = "Roblox Corporation",
    )

    val genshin = heatSafeProfile(
        id = "genshin",
        title = "Genshin Impact",
        shortName = "Genshin",
        packages = listOf("com.miHoYo.GenshinImpact"),
        publisher = "HoYoverse",
    )

    val all: List<GameProfile> = listOf(
        mobileLegends,
        wildRift,
        pubgMobile,
        freeFire,
        codMobile,
        honorOfKings,
        arenaOfValor,
        roblox,
        genshin,
    )

    fun forPackage(packageName: String): GameProfile? =
        all.firstOrNull { profile ->
            profile.packages.any { known ->
                packageName == known || packageName.startsWith("$known.")
            }
        }

    fun byId(id: String): GameProfile? = all.firstOrNull { it.id == id }
}
