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

    @Test
    fun neverStopCoversDialerSystemUiShizukuOemGameModeAndOwnApp() {
        assertTrue(PackageRules.isNeverStopPackage("com.android.systemui"))
        assertTrue(PackageRules.isNeverStopPackage("com.android.systemui.overlay"))
        assertTrue(PackageRules.isNeverStopPackage("com.android.phone"))
        assertTrue(PackageRules.isNeverStopPackage("moe.shizuku.privileged.api"))
        assertTrue(PackageRules.isNeverStopPackage("com.transsion.gamemode"))
        assertTrue(PackageRules.isNeverStopPackage("com.transsion.gamemode.service"))
        assertTrue(PackageRules.isNeverStopPackage("com.example.anything", ownPackage = "com.example.anything"))
        assertFalse(PackageRules.isNeverStopPackage("com.example.userapp"))
    }

    @Test
    fun stoppableTargetsNeverIncludeAllowListOwnOrNeverStopPackages() {
        val requested = setOf(
            game,
            own,
            "com.example.chat",
            "com.android.systemui",
            "com.transsion.gamemode",
            "bad;rm",
            "com.example.allowed",
        )
        val result = PackageRules.stoppableTargets(
            requested = requested,
            protectedPackages = setOf("com.android.launcher3"),
            systemPackages = emptySet(),
            allowPackages = setOf("com.example.allowed"),
            ownPackage = own,
            gamePackage = game,
        )
        assertEquals(setOf("com.example.chat"), result)
        assertFalse(game in result)
    }

    @Test
    fun oemGameModeAppsAreNeverStoppable() {
        assertTrue(PackageRules.isNeverStopPackage("com.transsion.gamemode"))
        assertTrue(PackageRules.isNeverStopPackage("com.samsung.android.game.gamehome"))
        assertTrue(PackageRules.isNeverStopPackage("com.samsung.android.game.gametools"))
        assertTrue(PackageRules.isNeverStopPackage("com.coloros.gamespace"))
        assertTrue(PackageRules.isNeverStopPackage("com.xiaomi.gameturbo"))
        assertTrue("com.transsion.gamespace.app" in PackageRules.OEM_GAME_MODE_PACKAGES)
        assertTrue("com.transsion.gamemode" in PackageRules.OEM_GAME_MODE_PACKAGES)
    }

    @Test
    fun suggestedHeavyAppsIncludeTiktokYoutubeButNeverMessengers() {
        val candidates = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.google.android.youtube",
            "com.whatsapp",
            "org.telegram.messenger",
            "com.facebook.orca",
        )
        val result = PackageRules.suggestedCloseTargets(
            candidateUserApps = candidates,
            protectedPackages = emptySet(),
            allowPackages = emptySet(),
        )
        assertTrue("com.zhiliaoapp.musically" in result)
        assertTrue("com.ss.android.ugc.trill" in result)
        assertTrue("com.google.android.youtube" in result)
        assertFalse("com.whatsapp" in result)
        assertFalse("org.telegram.messenger" in result)
        assertFalse("com.facebook.orca" in result)
    }
}
