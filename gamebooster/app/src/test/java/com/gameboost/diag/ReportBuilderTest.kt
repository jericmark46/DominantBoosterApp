package com.gameboost.diag

import org.junit.Assert.assertEquals
import org.junit.Test

class ReportBuilderTest {

    @Test
    fun durationFormatsSecondsMinutesAndHours() {
        assertEquals("0s", ReportBuilder.duration(0))
        assertEquals("59s", ReportBuilder.duration(59_000))
        assertEquals("1m 5s", ReportBuilder.duration(65_000))
        assertEquals("1h 2m 3s", ReportBuilder.duration(3_723_000))
    }
}
