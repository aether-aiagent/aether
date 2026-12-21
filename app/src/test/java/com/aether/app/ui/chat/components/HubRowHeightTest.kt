package com.aether.app.ui.chat.components

import org.junit.Assert.assertEquals
import org.junit.Test

class HubRowHeightTest {
    @Test fun wrappedPeerInEitherColumnExpandsOnlyItsOwnRow() {
        assertEquals(listOf(129, 108, 153),
            hubRowHeights(listOf(24, 60, 24, 24, 84, 48), 2, 108, 69))
    }

    @Test fun filtersOrPinningRegroupTheActualVisibleLabelsIncludingAnOddLastTile() {
        assertEquals(listOf(153, 108),
            hubRowHeights(listOf(84, 48, 24), 2, 108, 69))
        assertEquals(emptyList<Int>(), hubRowHeights(emptyList(), 2, 108, 69))
    }

    @Test fun accessibleSingleColumnAllowsEachLargeLabelToGrow() {
        assertEquals(listOf(156, 225, 165),
            hubRowHeights(listOf(48, 156, 96), 1, 156, 69))
    }
}
