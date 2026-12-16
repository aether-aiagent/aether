package com.aether.app.ui.stats

import java.time.Instant
import java.time.ZoneId

/** Unknown prices are excluded, not reported as zero-cost usage. */
internal fun usageShares(values: List<Double?>): List<Double?> {
    val valid = values.map { v -> v?.takeIf { it.isFinite() && it >= 0.0 } }
    val total = valid.filterNotNull().sum()
    return valid.map { v ->
        if (v == null || !total.isFinite() || total <= 0.0) null else (v / total).coerceIn(0.0, 1.0)
    }
}

internal fun usagePeriod(window: StatsWindow, label: String, zone: ZoneId = ZoneId.systemDefault()): String {
    if (window.until == Long.MAX_VALUE) return label
    val start = Instant.ofEpochMilli(window.since).atZone(zone).toLocalDate()
    val end = Instant.ofEpochMilli(window.until - 1).atZone(zone).toLocalDate()
    return if (start == end) "$label · $start" else "$label · $start – $end"
}
