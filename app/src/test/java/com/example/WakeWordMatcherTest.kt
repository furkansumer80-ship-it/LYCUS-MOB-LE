package com.example

import com.example.ai.WakeWordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordMatcherTest {

    @Test
    fun `matches exact hey lycus and strips prefix`() {
        val result = WakeWordMatcher.matchAndStrip("Hey Lycus, müziği durdur ve feneri aç")
        assertTrue(result.matched)
        assertEquals("müziği durdur ve feneri aç", result.remainingCommand)
    }

    @Test
    fun `matches Turkish phonetic misrecognitions`() {
        val res1 = WakeWordMatcher.matchAndStrip("hey laykıs YouTube'u aç")
        assertTrue(res1.matched)
        assertEquals("YouTube'u aç", res1.remainingCommand)

        val res2 = WakeWordMatcher.matchAndStrip("likus saat kaç")
        assertTrue(res2.matched)
        assertEquals("saat kaç", res2.remainingCommand)
    }

    @Test
    fun `does not false trigger on unrelated speech`() {
        val res = WakeWordMatcher.matchAndStrip("Bugün hava çok güzel")
        assertFalse(res.matched)
    }

    @Test
    fun `requireHeyPrefix rejects bare lycus`() {
        val res = WakeWordMatcher.matchAndStrip("Lycus feneri aç", requireHeyPrefix = true)
        assertFalse(res.matched)
    }
}
