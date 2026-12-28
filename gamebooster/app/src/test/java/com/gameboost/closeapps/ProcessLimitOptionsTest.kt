package com.gameboost.closeapps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessLimitOptionsTest {

    @Test
    fun labelsMatchAospDeveloperOptionsWording() {
        assertEquals("Standard limit", ProcessLimitOptions.label(-1))
        assertEquals("No background processes", ProcessLimitOptions.label(0))
        assertEquals("At most 1 process", ProcessLimitOptions.label(1))
        assertEquals("At most 2 processes", ProcessLimitOptions.label(2))
        assertEquals("At most 3 processes", ProcessLimitOptions.label(3))
        assertEquals("At most 4 processes", ProcessLimitOptions.label(4))
    }

    @Test
    fun choicesAreValidAndroidValuesAndDefaultToRecommended() {
        assertEquals(listOf(1, 2, 3, 4, 0), ProcessLimitOptions.CHOICES)
        assertTrue(ProcessLimitOptions.CHOICES.all { ProcessLimitOptions.isValid(it) })
        assertEquals(ProcessLimitOptions.DEFAULT_CHOICE, 1)
        assertEquals(1, ProcessLimitOptions.sanitize(99))
        assertEquals(1, ProcessLimitOptions.sanitize(-5))
        assertEquals(0, ProcessLimitOptions.sanitize(0))
        assertEquals(-1, ProcessLimitOptions.sanitize(-1))
    }

    @Test
    fun zeroBackgroundChoiceWarnsAboutDelayedNotifications() {
        assertTrue(ProcessLimitOptions.choiceNote(0).contains("delayed", ignoreCase = true))
        assertTrue(ProcessLimitOptions.choiceNote(1).contains("cached", ignoreCase = true))
        assertFalse(ProcessLimitOptions.shortLabel(0) == ProcessLimitOptions.shortLabel(1))
    }
}
