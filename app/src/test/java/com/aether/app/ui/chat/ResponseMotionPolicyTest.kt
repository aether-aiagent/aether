package com.aether.app.ui.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponseMotionPolicyTest {
    @Test fun motionOnlyWhenDurationScaleAndDevicePolicyPermit() {
        assertTrue(responseMotionEnabled(false, .5f))
        assertTrue(responseMotionEnabled(false, 1f))
        assertFalse(responseMotionEnabled(false, 0f))
        assertFalse(responseMotionEnabled(false, Float.NaN))
        assertFalse(responseMotionEnabled(true, 1f))
    }

    @Test fun onlyMountedStreamingToCommitPlaysOnce() {
        val answer = AnswerSettleGate()
        assertFalse(answer.advance(false, true))
        assertFalse(answer.advance(true, true))
        assertFalse(answer.advance(true, true))
        assertTrue(answer.advance(false, true))
        assertFalse(answer.advance(false, true))
        assertFalse(AnswerSettleGate().advance(false, true))
    }

    @Test fun enablingAnimationLaterDoesNotReplayAQuietCommit() {
        val answer = AnswerSettleGate()
        assertFalse(answer.advance(true, false))
        assertFalse(answer.advance(false, false))
        assertFalse(answer.advance(false, true))
    }
}
