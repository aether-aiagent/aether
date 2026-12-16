package com.aether.app.ui.chat.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactSettingsModelOrderTest {
    @Test fun activeThenFavouritesThenRecentThenCatalog() {
        assertEquals(listOf("active", "star", "recent", "ordinary"), compactSettingsModelOrder(
            listOf("ordinary", "recent", "star", "active"), "active", listOf("star"), listOf("recent")))
    }

    @Test fun hiddenStaleAndForeignIdsCannotBeAddedFromShortcuts() {
        assertEquals(listOf("present"), compactSettingsModelOrder(
            listOf("present"), "hidden-active", listOf("foreign", "present"), listOf("stale")))
    }

    @Test fun duplicateIdsDoNotFillTheBoundedList() {
        assertEquals(listOf("b", "a", "c", "d", "e", "f"), compactSettingsModelOrder(
            listOf("a", "b", "a", "c", "d", "e", "f", "g"), "b", listOf("a", "b"), listOf("a", "c")))
    }

    @Test fun anEmptyEligibleCatalogDoesNotShowShortcuts() {
        assertEquals(emptyList<String>(), compactSettingsModelOrder(
            emptyList(), "unavailable", listOf("favourite"), listOf("recent")))
    }
}
