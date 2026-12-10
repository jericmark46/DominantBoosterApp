package com.gameboost.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageRulesTest {

    private val own = "com.gameboost"
    private val game = "com.example.game"

    @Test
    fun networkExclusionsAlwaysIncludeOwnAppGameGoogleAndAllowList() {
        val result = PackageRules.networkExclusions(
            ownPackage = own,
            gamePackage = game,
            userAllowList = setOf("com.whatsapp", "com.discord"),
        )

        assertTrue(own in result)
        assertTrue(game in result)
        assertTrue("com.google.android.gms" in result)
        assertTrue("com.google.android.play.games" in result)
        assertTrue("com.whatsapp" in result)
        assertTrue("com.discord" in result)
        assertEquals(6, result.size)
    }

    @Test
    fun strictNetworkFocusDropsGoogleDefaultsButKeepsAllowList() {
        val result = PackageRules.networkExclusions(
            ownPackage = own,
            gamePackage = game,
            userAllowList = setOf("com.whatsapp"),
            keepGoogleDefaults = false,
        )

        assertTrue(own in result)
        assertTrue(game in result)
        assertFalse("com.google.android.gms" in result)
        assertFalse("com.google.android.play.games" in result)
        assertTrue("com.whatsapp" in result)
        assertEquals(3, result.size)
    }

    @Test
    fun networkExclusionsWorkWithoutAGameAndTrimBlankAllowEntries() {
        val result = PackageRules.networkExclusions(
            ownPackage = own,
            gamePackage = null,
            userAllowList = setOf("  ", "", "com.telegram"),
        )

        assertTrue(own in result)
        assertTrue("com.telegram" in result)
        assertFalse("" in result)
        assertFalse("  " in result)
        assertEquals(4, result.size)
    }

    @Test
    fun protectedPackagesCoverOwnGameLauncherAndKeyboard() {
        val launchers = setOf("com.android.launcher3")
        val keyboards = setOf("com.google.android.inputmethod.latin")

        assertTrue(PackageRules.isProtectedPackage(own, own, game, launchers, keyboards))
        assertTrue(PackageRules.isProtectedPackage(game, own, game, launchers, keyboards))
        assertTrue(
            PackageRules.isProtectedPackage(
                "com.android.launcher3",
                own,
                game,
                launchers,
                keyboards,
            ),
        )
        assertTrue(
            PackageRules.isProtectedPackage(
                "com.google.android.inputmethod.latin",
                own,
                game,
                launchers,
                keyboards,
            ),
        )
        assertFalse(
            PackageRules.isProtectedPackage(
                "com.example.background",
                own,
                game,
                launchers,
                keyboards,
            ),
        )
    }

    @Test
    fun stoppableTargetsRemoveProtectedAndSystemApps() {
        val requested = setOf(game, own, "com.example.chat", "com.example.system")
        val protected = setOf(game, own, "com.android.launcher3")
        val system = setOf("com.example.system")

        val result = PackageRules.stoppableTargets(requested, protected, system)

        assertEquals(setOf("com.example.chat"), result)
    }

    @Test
    fun packageNameValidationRejectsShellMetacharacters() {
        assertTrue(PackageRules.isValidPackageName("com.example.game"))
        assertTrue(PackageRules.isValidPackageName("com.example.game_2"))
        assertFalse(PackageRules.isValidPackageName("com"))
        assertFalse(PackageRules.isValidPackageName("com..game"))
        assertFalse(PackageRules.isValidPackageName("com.example; rm -rf /"))
        assertFalse(PackageRules.isValidPackageName("com.example game"))
        assertFalse(PackageRules.isValidPackageName("com.1example.game"))
    }
}
