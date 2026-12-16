package com.aether.app.ui.chat.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ComposerActiveModelLabelTest {
    @Test fun prefersProviderCatalogTitle() {
        assertEquals("Muse Ember 1.1", composerActiveModelLabel(" Muse Ember 1.1 ", "meta/muse-ember-1.1:free", "Provider"))
    }

    @Test fun fullIdIsNeverCollapsedToAmbiguousFree() {
        assertEquals("openrouter/free", composerActiveModelLabel(" ", "openrouter/free", "Provider"))
        assertEquals("kilo-auto/free", composerActiveModelLabel(null, "kilo-auto/free", "Provider"))
    }

    @Test fun fallsBackToProviderOnlyWithoutDisplayNameOrId() {
        assertEquals("Kilo", composerActiveModelLabel(null, null, "Kilo"))
        assertEquals("Kilo", composerActiveModelLabel("", " ", "Kilo"))
    }
}
