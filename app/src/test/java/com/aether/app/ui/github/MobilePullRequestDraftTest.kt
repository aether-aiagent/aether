package com.aether.app.ui.github

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MobilePullRequestDraftTest {
    @Test fun includesOnlyProvidedRouteAndVisibleDraftFields() {
        assertEquals("owner/repo: work → main\n\nA fix\n\n## Summary\nHandled",
            mobilePullRequestDraft(" A fix ", "## Summary\nHandled\n", "owner/repo: work → main"))
    }

    @Test fun usesDraftTitleWithoutInventingMissingBody() {
        assertEquals("work → main\n\nA fix", mobilePullRequestDraft("A fix", "  ", "work → main"))
    }

    @Test fun emptyTitleOrTooLargeDraftIsRejected() {
        assertNull(mobilePullRequestDraft(" ", "Body", "work → main"))
        assertNull(mobilePullRequestDraft("x".repeat(257), "Body", "work → main"))
        assertNull(mobilePullRequestDraft("Title", "x".repeat(24_001), "work → main"))
    }
}
