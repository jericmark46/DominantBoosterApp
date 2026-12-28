package com.gameboost.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundAdvisorTest {

    private val now = 1_700_000_000_000L

    @Test
    fun activeCandidatesOnlyReturnRecentlyUsedSortedMostRecentFirst() {
        val infos = mapOf(
            "com.old" to BackgroundAdvisor.ActivityInfo("com.old", now - 45 * 60_000L, 1000L),
            "com.recent2" to BackgroundAdvisor.ActivityInfo("com.recent2", now - 5 * 60_000L, 1000L),
            "com.recent1" to BackgroundAdvisor.ActivityInfo("com.recent1", now - 2 * 60_000L, 1000L),
            "com.never" to BackgroundAdvisor.ActivityInfo("com.never", 0L, 0L),
        )
        val result = BackgroundAdvisor.activeCandidates(infos, now)
        assertEquals(listOf("com.recent1", "com.recent2"), result.map { it.packageName })
    }

    @Test
    fun futureTimestampsFromClockSkewStillCountAsActiveButZeroDoesNot() {
        assertTrue(BackgroundAdvisor.isUsedWithin(BackgroundAdvisor.ActivityInfo("a.b", now + 5_000L, 0L), now, 60_000L))
        assertFalse(BackgroundAdvisor.isUsedWithin(BackgroundAdvisor.ActivityInfo("a.b", 0L, 0L), now, 60_000L))
        assertFalse(BackgroundAdvisor.isUsedWithin(BackgroundAdvisor.ActivityInfo("a.b", now - 61_000L, 0L), now, 60_000L))
    }

    @Test
    fun lastUsedLabelsAreHumanReadable() {
        assertEquals("just now", BackgroundAdvisor.lastUsedLabel(now - 10_000L, now))
        assertEquals("4m ago", BackgroundAdvisor.lastUsedLabel(now - 4 * 60_000L, now))
        assertEquals("2h 15m ago", BackgroundAdvisor.lastUsedLabel(now - (2 * 60 + 15) * 60_000L, now))
        assertEquals("never opened recently", BackgroundAdvisor.lastUsedLabel(0L, now))
    }

    @Test
    fun bucketLabelsAreClear() {
        assertEquals("restricted", BackgroundAdvisor.bucketLabel(BackgroundAdvisor.BUCKET_RESTRICTED))
        assertEquals("active bucket", BackgroundAdvisor.bucketLabel(BackgroundAdvisor.BUCKET_ACTIVE))
        assertEquals("rare (already limited)", BackgroundAdvisor.bucketLabel(BackgroundAdvisor.BUCKET_RARE))
        assertEquals("bucket unknown", BackgroundAdvisor.bucketLabel(BackgroundAdvisor.BUCKET_UNKNOWN))
    }

    @Test
    fun batteryGuideNeverPromisesSilentKill() {
        val text = BackgroundAdvisor.batteryRestrictionHowTo("TikTok")
        assertTrue(text.contains("Restricted"))
        assertTrue(text.contains("without kill", ignoreCase = true) || text.contains("without force-stopping", ignoreCase = true))
    }
}
