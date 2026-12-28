package com.gameboost.data

/**
 * Pure logic for choosing WHICH background apps are worth stopping.
 *
 * Why not blind-kill everything? Cached apps sitting in RAM use ~0 CPU. Force-stopping
 * them only makes Android restart their sticky services, alarms and sync jobs, which
 * burns CPU, battery and heats the phone. Stopping ONLY apps that were active recently
 * (or putting heavy apps into Battery > Restricted once) avoids that restart churn.
 *
 * Free of Android imports so it runs in plain JUnit tests.
 */
object BackgroundAdvisor {

    /** Window in which an app counts as "active recently" by default: 30 minutes. */
    const val DEFAULT_RECENT_WINDOW_MS: Long = 30 * 60_000L

    // Mirrors UsageStatsManager bucket constants so pure code needs no Android classes.
    const val BUCKET_EXEMPTED = 5
    const val BUCKET_ACTIVE = 10
    const val BUCKET_WORKING_SET = 20
    const val BUCKET_FREQUENT = 30
    const val BUCKET_RARE = 40
    const val BUCKET_RESTRICTED = 45
    const val BUCKET_UNKNOWN = -1

    data class ActivityInfo(
        val packageName: String,
        val lastTimeUsedMs: Long,
        val foregroundMs: Long,
        val standbyBucket: Int = BUCKET_UNKNOWN,
    )

    fun isUsedWithin(
        info: ActivityInfo,
        nowMs: Long,
        windowMs: Long = DEFAULT_RECENT_WINDOW_MS,
    ): Boolean {
        if (info.lastTimeUsedMs <= 0L || windowMs <= 0L) return false
        val age = nowMs - info.lastTimeUsedMs
        return age <= windowMs
    }

    /**
     * Apps among [infoByPackage] (already filtered by the caller to non-system,
     * non-protected packages) that were used within [windowMs], sorted most recent first.
     */
    fun activeCandidates(
        infoByPackage: Map<String, ActivityInfo>,
        nowMs: Long,
        windowMs: Long = DEFAULT_RECENT_WINDOW_MS,
    ): List<ActivityInfo> = infoByPackage.values
        .asSequence()
        .filter { isUsedWithin(it, nowMs, windowMs) }
        .sortedWith(compareByDescending<ActivityInfo> { it.lastTimeUsedMs }.thenBy { it.packageName })
        .toList()

    fun bucketLabel(bucket: Int): String = when (bucket) {
        BUCKET_EXEMPTED -> "battery-exempt"
        BUCKET_ACTIVE -> "active bucket"
        BUCKET_WORKING_SET -> "working set"
        BUCKET_FREQUENT -> "frequent"
        BUCKET_RARE -> "rare (already limited)"
        BUCKET_RESTRICTED -> "restricted"
        else -> "bucket unknown"
    }

    /** Short human label like "just now", "4 min ago", "2 h ago", or "2 d ago". */
    fun lastUsedLabel(lastTimeUsedMs: Long, nowMs: Long): String {
        if (lastTimeUsedMs <= 0L) return "never opened recently"
        val diffMs = (nowMs - lastTimeUsedMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            diffMs < 60_000L -> "just now"
            hours < 1L -> "${minutes}m ago"
            days < 1L -> "${hours}h ${minutes % 60}m ago"
            else -> "${days}d ago"
        }
    }

    /**
     * Pure explanation text shown in the Battery > Restricted guide. Kept in pure
     * code so wording never promises silent force-stops on Android 14+.
     */
    fun batteryRestrictionHowTo(packageLabel: String): String =
        "To stop $packageLabel draining battery without restart heat: in the screen that opens, " +
            "tap Battery (or Battery usage) and choose Restricted / Restrict background activity " +
            "(on Infinix/Tecno XOS also check Background activity or Power saving). Leave calls/SMS " +
            "apps unrestricted so you still receive calls. You only do this once — Android keeps " +
            "the app quiet in the background without force-stopping it over and over."
}
