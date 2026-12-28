package com.gameboost.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameProfilesTest {

    @Test
    fun mobileLegendsPackagesAreDetected() {
        assertEquals("mlbb", GameProfiles.forPackage("com.mobile.legends")?.id)
        assertEquals("mlbb", GameProfiles.forPackage("com.vng.mlbbvn")?.id)
    }

    @Test
    fun morePopularGamesHaveProfiles() {
        assertEquals("wildrift", GameProfiles.forPackage("com.riotgames.league.wildrift")?.id)
        assertEquals("pubg", GameProfiles.forPackage("com.tencent.ig")?.id)
        assertEquals("pubg", GameProfiles.forPackage("com.pubg.krmobile")?.id)
        assertEquals("freefire", GameProfiles.forPackage("com.dts.freefireth")?.id)
        assertEquals("freefire", GameProfiles.forPackage("com.dts.freefiremax")?.id)
        assertEquals("codm", GameProfiles.forPackage("com.activision.callofduty.shooter")?.id)
        assertEquals("codm", GameProfiles.forPackage("com.garena.game.codm")?.id)
        assertEquals("hok", GameProfiles.forPackage("com.levelinfinite.honorofkings")?.id)
        assertEquals("aov", GameProfiles.forPackage("com.garena.game.kgvn")?.id)
        assertEquals("roblox", GameProfiles.forPackage("com.roblox.client")?.id)
        assertEquals("genshin", GameProfiles.forPackage("com.miHoYo.GenshinImpact")?.id)
    }

    @Test
    fun otherAppsAreNotProfiles() {
        assertNull(GameProfiles.forPackage("com.whatsapp"))
        assertNull(GameProfiles.forPackage("com.google.android.play.games"))
    }

    @Test
    fun mobileLegendsPresetDoesNotEnableHeatMakingNetworkFocus() {
        // Dropped VPN packets cause retry loops that heat the modem and battery.
        assertTrue(!GameProfiles.mobileLegends.enableNetworkFocus)
    }

    @Test
    fun everyPresetIsHeatSafeWithTemporaryAutoLimitAndDnd() {
        assertTrue(GameProfiles.all.size >= 9)
        assertEquals(GameProfiles.all.size, GameProfiles.all.map { it.id }.toSet().size)
        assertEquals("mlbb", GameProfiles.all.first().id)
        GameProfiles.all.forEach { profile ->
            assertNotNull(GameProfiles.byId(profile.id))
            assertTrue("${profile.id} must not enable VPN network focus", !profile.enableNetworkFocus)
            assertTrue("${profile.id} must use temporary auto process limit", profile.enableAutoProcessLimit)
            assertTrue("${profile.id} must enable DND", profile.enableDnd)
            assertTrue("${profile.id} packages must be unique", profile.packages.isNotEmpty())
            assertTrue(
                "${profile.id} disclaimer must be fan-made",
                profile.disclaimer.contains("Not affiliated", ignoreCase = true),
            )
        }
    }

    @Test
    fun mobileLegendsPresetUsesTemporaryAutoProcessLimit() {
        assertTrue(GameProfiles.mobileLegends.enableAutoProcessLimit)
        assertTrue(GameProfiles.mobileLegends.enableDnd)
    }

    @Test
    fun profileIsExplicitlyFanMade() {
        val disclaimer = GameProfiles.mobileLegends.disclaimer
        assertTrue(disclaimer.contains("Not affiliated", ignoreCase = true))
        assertTrue(disclaimer.contains("no special server", ignoreCase = true))
        assertTrue(disclaimer.contains("guaranteed ping", ignoreCase = true))
    }

    @Test
    fun unknownProfileIdIsRejected() {
        assertNull(GameProfiles.byId(""))
        assertNull(GameProfiles.byId("not-a-game"))
        assertFalse(GameProfiles.byId("pubg") == null)
    }
}
