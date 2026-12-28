package com.gameboost.session

/**
 * Pure policy deciding when a boost session should close because the user has
 * left the game for a sustained period ("when out of the game, close Developer
 * options and restore the limit").
 *
 * Uses Android UsageStatsManager MOVE_TO_FOREGROUND (type 1) events. The most
 * recent MOVE_TO_FOREGROUND event is always the app currently in front, even if
 * the user has been playing for hours without switching apps. A generous grace
 * period avoids churn when briefly checking chat or settings mid-match.
 *
 * Free of Android imports so it can be unit tested on the JVM.
 */
data class FgEvent(
    val packageName: String,
    val eventType: Int,
    val timestampMs: Long,
)

data class ForegroundState(
    /** Package of the latest foreground event, or null if none seen. */
    val foregroundPackage: String?,
    /** Timestamp of the latest foreground event for the target game, or 0L. */
    val lastGameForegroundMs: Long,
)

object GameExitPolicy {

    /** UsageEvents.Event.MOVE_TO_FOREGROUND / ACTIVITY_RESUMED (both equal 1). */
    const val EVENT_MOVE_TO_FOREGROUND = 1

    /** 90 seconds continuously outside the game before closing the session. */
    const val DEFAULT_GRACE_MS = 90_000L

    /** Poll every 15 seconds from BoostService. */
    const val POLL_INTERVAL_MS = 15_000L

    /** Look back 24h so a long uninterrupted match still has its resume event. */
    const val EVENT_LOOKBACK_MS = 24 * 60 * 60_000L

    /** Guard against wall-clock jumps (manual clock change / timezone NTP jump). */
    const val MAX_SANE_AWAY_MS = 30 * 60_000L

    fun summarize(events: List<FgEvent>, gamePackage: String?): ForegroundState {
        val resumed = events
            .asSequence()
            .filter { it.eventType == EVENT_MOVE_TO_FOREGROUND && it.packageName.isNotBlank() }
            .sortedBy { it.timestampMs }
            .toList()
        val foreground = resumed.lastOrNull()?.packageName
        val lastGame = gamePackage
            ?.takeIf { it.isNotBlank() }
            ?.let { game ->
                resumed.asReversed().firstOrNull { it.packageName == game }?.timestampMs ?: 0L
            } ?: 0L
        return ForegroundState(foreground, lastGame)
    }

    /**
     * True only when:
     * - the game was actually seen in the foreground during this session,
     * - a DIFFERENT app is currently foreground (never ends on unknown state),
     * - at least [graceMs] elapsed since the game was last in front, and
     * - the delta is within [MAX_SANE_AWAY_MS] (wall-clock jump guard).
     */
    fun shouldEndSession(
        gamePackage: String?,
        foregroundPackage: String?,
        gameSeenInSession: Boolean,
        lastGameForegroundMs: Long,
        nowWallMs: Long,
        graceMs: Long = DEFAULT_GRACE_MS,
    ): Boolean {
        if (gamePackage.isNullOrBlank()) return false
        if (!gameSeenInSession) return false
        if (foregroundPackage.isNullOrBlank() || foregroundPackage == gamePackage) return false
        if (lastGameForegroundMs <= 0L) return false
        val awayMs = nowWallMs - lastGameForegroundMs
        if (awayMs < graceMs) return false
        return awayMs <= MAX_SANE_AWAY_MS
    }
}
