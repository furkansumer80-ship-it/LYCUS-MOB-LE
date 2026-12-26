package com.example

import com.example.ai.WakeWordMatcher
import com.example.ai.WakeWordStateMachine
import com.example.domain.WakeWordState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordMatcherTest {

    @Test
    fun matchesPrimaryWakePhraseLycusUyan() {
        val r1 = WakeWordMatcher.matchAndStrip("Lycus, uyan.")
        assertTrue(r1.matched)
        assertEquals("", r1.remainingCommand)

        val r2 = WakeWordMatcher.matchAndStrip("Lycus uyan, feneri aç")
        assertTrue(r2.matched)
        assertEquals("feneri aç", r2.remainingCommand)
    }

    @Test
    fun matchesTurkishAndPhoneticVariants() {
        assertTrue(WakeWordMatcher.isLikelyWakeWord("Hey Lycus"))
        assertTrue(WakeWordMatcher.isLikelyWakeWord("hey likıs"))
        assertTrue(WakeWordMatcher.isLikelyWakeWord("ey laykus"))
        assertTrue(WakeWordMatcher.isLikelyWakeWord("likus uyan"))
        assertTrue(WakeWordMatcher.isLikelyWakeWord("Lycus, sistemi başlat."))
        assertTrue(WakeWordMatcher.isLikelyWakeWord("Sistemi başlat."))
        assertTrue(WakeWordMatcher.isLikelyWakeWord("Lycus, başla."))

        val combined = WakeWordMatcher.matchAndStrip("Lycus, sistemi başlat, müziği durdur.")
        assertTrue(combined.matched)
        assertEquals("müziği durdur.", combined.remainingCommand)
    }

    @Test
    fun preservesInternalCommasWhenStrippingWakePrefix() {
        val r = WakeWordMatcher.matchAndStrip("Lycus, müziği durdur, feneri aç ve kamerayı aç.")
        assertTrue(r.matched)
        assertEquals("müziği durdur, feneri aç ve kamerayı aç.", r.remainingCommand)
    }

    @Test
    fun wakeWordStateMachineEnforcesCooldownAndTtsLock() {
        var now = 1_000L
        val sm = WakeWordStateMachine(cooldownMs = 2_000L) { now }
        sm.arm(true)
        assertEquals(WakeWordState.ARMED, sm.state)

        // First trigger succeeds
        val m1 = sm.tryAcceptWakePhrase("Lycus, uyan", "Lycus, uyan")
        assertTrue(m1.matched)
        assertEquals(WakeWordState.WAKE_DETECTED, sm.state)

        // Immediate duplicate trigger blocked by cooldown
        now += 500L
        val m2 = sm.tryAcceptWakePhrase("Lycus, uyan", "Lycus, uyan")
        assertFalse(m2.matched)
        assertEquals(WakeWordState.COOLDOWN, sm.state)

        // Trigger blocked while TTS speaking
        now += 5_000L
        sm.onSpeakingStarted()
        val m3 = sm.tryAcceptWakePhrase("Lycus, uyan", "Lycus, uyan")
        assertFalse(m3.matched)
        assertEquals(WakeWordState.SPEAKING, sm.state)

        // After speaking finished + cooldown passed, accepts again
        sm.onSpeakingFinished(rearm = true)
        now += 3_000L
        val m4 = sm.tryAcceptWakePhrase("Lycus, uyan", "Lycus, uyan")
        assertTrue(m4.matched)
    }
}
