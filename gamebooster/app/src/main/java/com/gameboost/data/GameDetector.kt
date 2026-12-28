package com.gameboost.data

/**
 * Heuristics for finding games on the device. Android exposes
 * [android.content.pm.ApplicationInfo.CATEGORY_GAME], but many games do not set
 * it, so a small list of well-known game publishers is used as a fallback.
 * Everything here is a pure function so it can be unit tested on the JVM.
 */
object GameDetector {

    /** Same value as [android.content.pm.ApplicationInfo.CATEGORY_GAME] (0, not 2). */
    const val CATEGORY_GAME = 0

    /** Same value as [android.content.pm.ApplicationInfo.CATEGORY_UNDEFINED] (-1). */
    const val CATEGORY_UNDEFINED = -1

    /**
     * Package prefixes used by popular game publishers. A package matches when it
     * equals the prefix or starts with "<prefix>.".
     */
    private val KNOWN_GAME_PREFIXES: List<String> = listOf(
        "com.mobile.legends",
        "com.tencent.ig",
        "com.tencent.lolm",
        "com.tencent.tmgp",
        "com.pubg",
        "com.pubg.krmobile",
        "com.rekoo",
        "com.garena",
        "com.dts.freefire",
        "com.dts.freefireth",
        "com.mojang.minecraftpe",
        "com.roblox.client",
        "com.supercell",
        "com.epicgames",
        "com.activision",
        "com.riotgames",
        "com.miHoYo",
        "com.HoYoverse",
        "com.netease",
        "com.netease.games",
        "com.gameloft",
        "com.ea.game",
        "com.ea.gp",
        "com.elex",
        "com.king",
        "com.playrix",
        "com.outfit7",
        "com.vectorunit",
        "com.innersloth",
        "com.miniclip",
        "com.dreamgames",
        "com.scopely",
        "com.zynga",
        "com.peakgames",
        "com.playtika",
        "com.nexon",
        "com.ncsoft",
        "com.krafton",
        "com.smilegate",
        "com.archosaur",
        "com.eyougame",
        "com.herogame",
        "com.igg",
        "com.lilithgame",
        "com.wooga",
        "com.gramgames",
        "com.funplus",
        "com.droidhang",
        "com.pixonic",
        "com.superevilmegacorp",
        "com.criticalforce",
        "com.naturalmotion",
        "com.sega",
        "com.square_enix",
        "com.bandainamco",
        "com.capcom",
        "com.konami",
        "com.ubisoft",
        "com.wb.goog",
        "com.rovio",
        "com.cygames",
        "com.and.games505",
        "com.fivebn",
        "com.paradoxplaza",
        "com.stardewvalley",
        "com.terraria",
    )

    /**
     * Apps that must never be listed as games: stores/launchers plus major video/social
     * apps whose manifest category or mislabeling can otherwise misclassify them.
     */
    private val NEVER_GAMES: Set<String> = setOf(
        "com.google.android.play.games",
        "com.valvesoftware.android.steam.community",
        "com.epicgames.portal",
        "com.android.vending",
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.aweme",
    )

    fun isGame(category: Int, packageName: String): Boolean {
        if (packageName in NEVER_GAMES) return false
        if (category == CATEGORY_GAME) return true
        return KNOWN_GAME_PREFIXES.any { prefix ->
            packageName == prefix || packageName.startsWith("$prefix.")
        }
    }
}
