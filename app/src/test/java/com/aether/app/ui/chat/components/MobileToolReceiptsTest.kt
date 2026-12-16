package com.aether.app.ui.chat.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MobileToolReceiptsTest {
    @Test fun noCallsOmitSummary() {
        assertNull(mobileToolReceipts(emptySequence()))
    }

    @Test fun missingResultsAreNotCountedAsSuccessOrError() {
        assertEquals(MobileToolReceipts(2, 0, 0), mobileToolReceipts(sequenceOf(null, null)))
    }

    @Test fun bothSuccessfulAndFailedResultsAreReceipts() {
        assertEquals(MobileToolReceipts(4, 3, 2), mobileToolReceipts(sequenceOf(false, true, null, true)))
    }
}
