package com.gameboost.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameDetectorTest {

    @Test
    fun categoryGameIsDetected() {
        assertTrue(GameDetector.isGame(GameDetector.CATEGORY_GAME, "com.example.unknown"))
    }

    @Test
    fun knownPublishersAreDetectedWithoutCategory() {
        assertTrue(GameDetector.isGame(0, "com.mobile.legends"))
        assertTrue(GameDetector.isGame(0, "com.dts.freefireth"))
        assertTrue(GameDetector.isGame(0, "com.miHoYo.GenshinImpact"))
        assertTrue(GameDetector.isGame(0, "com.supercell.clashofclans"))
    }

    @Test
    fun chatAppsAndStoresAreNotGames() {
        assertFalse(GameDetector.isGame(0, "com.whatsapp"))
        assertFalse(GameDetector.isGame(0, "com.google.android.play.games"))
        assertFalse(GameDetector.isGame(0, "com.example.gamestore"))
    }
}
