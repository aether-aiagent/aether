package com.aether.app.ui.chat.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPickerChoiceTest {
    @Test fun reselectingCurrentModelDoesNotMakeAnApplyActionAvailable() {
        assertFalse(modelChoiceChanged("provider", "model", "provider", "model"))
    }

    @Test fun selectingTheSameModelIdFromAnotherProviderIsADifferentChoice() {
        assertTrue(modelChoiceChanged("first", "model", "second", "model"))
    }

    @Test fun choosingAnotherModelOnTheSameProviderIsADifferentChoice() {
        assertTrue(modelChoiceChanged("provider", "first", "provider", "second"))
    }

    @Test fun canChooseFromAnEmptyStartingState() {
        assertFalse(modelChoiceChanged(null, null, null, null))
        assertTrue(modelChoiceChanged(null, null, "provider", "model"))
    }
}
