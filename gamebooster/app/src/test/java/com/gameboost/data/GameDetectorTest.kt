package com.gameboost.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameDetectorTest {

    @Test
    fun categoryGameConstantMatchesAndroidValue() {
        // ApplicationInfo.CATEGORY_GAME is 0 (CATEGORY_VIDEO is 2).
        assertTrue(GameDetector.CATEGORY_GAME == 0)
        assertTrue(GameDetector.isGame(GameDetector.CATEGORY_GAME, "com.example.unknown"))
    }

    @Test
    fun knownPublishersAreDetectedWithoutCategory() {
        val undef = GameDetector.CATEGORY_UNDEFINED
        assertTrue(GameDetector.isGame(undef, "com.mobile.legends"))
        assertTrue(GameDetector.isGame(undef, "com.dts.freefireth"))
        assertTrue(GameDetector.isGame(undef, "com.miHoYo.GenshinImpact"))
        assertTrue(GameDetector.isGame(undef, "com.supercell.clashofclans"))
    }

    @Test
    fun videoAndSocialAppsAreNeverGamesEvenWhenMislabeledAsCategoryGame() {
        // Reported bug: TikTok and YouTube had CATEGORY_VIDEO (2) and showed up as games.
        val categoryVideo = 2
        assertFalse(GameDetector.isGame(categoryVideo, "com.google.android.youtube"))
        assertFalse(GameDetector.isGame(categoryVideo, "app.revanced.android.youtube"))
        assertFalse(GameDetector.isGame(categoryVideo, "com.ss.android.ugc.trill"))
        assertFalse(GameDetector.isGame(categoryVideo, "com.zhiliaoapp.musically"))
        // Also excluded if a store/manifest labels them category 0.
        assertFalse(GameDetector.isGame(GameDetector.CATEGORY_GAME, "com.google.android.youtube"))
        assertFalse(GameDetector.isGame(GameDetector.CATEGORY_GAME, "com.zhiliaoapp.musically"))
    }

    @Test
    fun chatAppsAndStoresAreNotGames() {
        val undef = GameDetector.CATEGORY_UNDEFINED
        assertFalse(GameDetector.isGame(undef, "com.whatsapp"))
        assertFalse(GameDetector.isGame(undef, "com.google.android.play.games"))
        assertFalse(GameDetector.isGame(undef, "com.example.gamestore"))
        assertFalse(GameDetector.isGame(category = 4, "com.example.social")) // CATEGORY_SOCIAL
    }
}
