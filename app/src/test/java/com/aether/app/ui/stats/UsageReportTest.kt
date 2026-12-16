package com.aether.app.ui.stats

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageReportTest {
    @Test fun unknownAndInvalidValuesAreNotFree() {
        assertEquals(listOf(0.75, null, 0.25, 0.0, null, null),
            usageShares(listOf(3.0, null, 1.0, 0.0, -1.0, Double.NaN)))
        assertEquals(listOf(null, null), usageShares(listOf(null, 0.0)))
        assertEquals(emptyList<Double?>(), usageShares(emptyList()))
    }

    @Test fun summaryReportsInclusiveDatesEvenAcrossDst() {
        val zone = ZoneId.of("America/New_York")
        val now = Instant.parse("2026-03-08T16:00:00Z").toEpochMilli()
        assertEquals("Week · 2026-03-02 – 2026-03-08", usagePeriod(StatsRange.WEEK.window(now, zone), "Week", zone))
        assertEquals("Day · 2026-03-08", usagePeriod(StatsRange.DAY.window(now, zone), "Day", zone))
        assertEquals("Lifetime", usagePeriod(StatsRange.LIFETIME.window(now, zone), "Lifetime", zone))
    }
}
