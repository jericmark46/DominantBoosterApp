package com.gameboost.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameExitPolicyTest {

    private val game = "com.mobile.legends"
    private val home = "com.android.launcher3"

    @Test
    fun latestMoveToForegroundEventIsCurrentApp() {
        val events = listOf(
            FgEvent(game, GameExitPolicy.EVENT_MOVE_TO_FOREGROUND, 1_000L),
            FgEvent(home, GameExitPolicy.EVENT_MOVE_TO_FOREGROUND, 2_000L),
            FgEvent("com.whatsapp", 2, 3_000L), // not a foreground event
        )
        val state = GameExitPolicy.summarize(events, game)
        assertEquals(home, state.foregroundPackage)
        assertEquals(1_000L, state.lastGameForegroundMs)
    }

    @Test
    fun longUninterruptedMatchStillFindsGameAsForeground() {
        // Game was resumed 2 hours ago and never left; it is still the last
        // MOVE_TO_FOREGROUND event, so it is correctly treated as in front.
        val events = listOf(
            FgEvent(home, GameExitPolicy.EVENT_MOVE_TO_FOREGROUND, 1_000L),
            FgEvent(game, GameExitPolicy.EVENT_MOVE_TO_FOREGROUND, 2_000L),
        )
        val state = GameExitPolicy.summarize(events, game)
        assertEquals(game, state.foregroundPackage)
        assertEquals(2_000L, state.lastGameForegroundMs)
    }

    @Test
    fun doesNotEndBeforeGracePeriod() {
        val now = 1_000_000L
        val lastGame = now - 30_000L // 30s away
        assertFalse(
            GameExitPolicy.shouldEndSession(
                gamePackage = game,
                foregroundPackage = home,
                gameSeenInSession = true,
                lastGameForegroundMs = lastGame,
                nowWallMs = now,
            ),
        )
    }

    @Test
    fun endsAfterGracePeriodWhenAnotherAppIsInFront() {
        val now = 1_000_000L
        val lastGame = now - GameExitPolicy.DEFAULT_GRACE_MS - 1_000L
        assertTrue(
            GameExitPolicy.shouldEndSession(
                gamePackage = game,
                foregroundPackage = home,
                gameSeenInSession = true,
                lastGameForegroundMs = lastGame,
                nowWallMs = now,
            ),
        )
    }

    @Test
    fun neverEndsIfGameWasNotSeenOrStillInFrontOrStateUnknown() {
        val now = 1_000_000L
        assertFalse(
            GameExitPolicy.shouldEndSession(game, home, false, now - 200_000L, now),
        )
        assertFalse(
            GameExitPolicy.shouldEndSession(game, game, true, now - 200_000L, now),
        )
        assertFalse(
            GameExitPolicy.shouldEndSession(game, null, true, now - 200_000L, now),
        )
    }

    @Test
    fun wallClockJumpForwardDoesNotFalseTrigger() {
        val now = 10_000_000L
        val lastGame = 1_000_000L // > 30 min sane limit
        assertFalse(
            GameExitPolicy.shouldEndSession(game, home, true, lastGame, now),
        )
    }

    @Test
    fun wallClockJumpBackwardDoesNotTrigger() {
        val now = 1_000_000L
        val lastGame = 5_000_000L
        assertFalse(
            GameExitPolicy.shouldEndSession(game, home, true, lastGame, now),
        )
    }
}
