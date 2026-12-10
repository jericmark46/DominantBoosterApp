package com.gameboost.data

import org.junit.Assert.assertEquals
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
    fun otherAppsAreNotProfiles() {
        assertNull(GameProfiles.forPackage("com.whatsapp"))
        assertNull(GameProfiles.forPackage("com.google.android.play.games"))
    }

    @Test
    fun profileIsExplicitlyFanMade() {
        val disclaimer = GameProfiles.mobileLegends.disclaimer
        assertTrue(disclaimer.contains("Not affiliated", ignoreCase = true))
        assertTrue(disclaimer.contains("no special server", ignoreCase = true))
        assertTrue(disclaimer.contains("guaranteed ping", ignoreCase = true))
    }
}
