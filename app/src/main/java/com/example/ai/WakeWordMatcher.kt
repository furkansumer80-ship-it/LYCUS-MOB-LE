package com.example.ai

import com.example.domain.WakeWordState
import java.util.Locale

object WakeWordMatcher {
    private val trLocale = Locale.forLanguageTag("tr-TR")

    // Priority order: explicit multi-word wake phrases first ("Lycus, sistemi başlat", "Lycus, uyan", "Sistemi başlat")
    private val wakePhrases = listOf(
        "lycus sistemi baslat", "lykus sistemi baslat", "likus sistemi baslat", "laykus sistemi baslat",
        "lucas sistemi baslat", "lukas sistemi baslat", "hey lycus sistemi baslat",
        "sistemi baslat lycus", "sistemi baslat", "sistem baslat",
        "lycus uyan artik", "hey lycus uyan",
        "lycus uyan", "lykus uyan", "likus uyan", "likis uyan", "laykus uyan", "laykis uyan",
        "laikus uyan", "lucas uyan", "lukas uyan", "lycus basla", "lykus basla", "likus basla",
        "hey lycus", "hey lykus", "hey likus", "hey likıs", "hey laykus", "hey laykıs",
        "hey laykis", "hey laikus", "hey laıkus", "hey lucas", "hey lukas", "hey lycıs",
        "ey lycus", "ey lykus", "ey laykıs", "ey laykus", "ey likus", "ey lucas",
        "selam lycus", "selam laykıs", "selam likus", "merhaba lycus", "merhaba laykıs",
        "lycus", "lykus", "likus", "likıs", "laykus", "laykıs", "laykis", "laikus",
        "laıkus", "lycıs", "lucas", "lukas", "lıcus"
    ).sortedByDescending { it.length }

    data class MatchResult(
        val matched: Boolean,
        val remainingCommand: String,
        val matchedPhrase: String = ""
    )

    fun normalize(text: String): String {
        return text
            .lowercase(trLocale)
            .replace('ı', 'i')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ş', 's')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun matchAndStrip(
        rawText: String,
        requireHeyPrefix: Boolean = false,
        preferredPhrase: String? = null
    ): MatchResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return MatchResult(false, "")

        val normalized = normalize(trimmed)
        val candidates = when {
            !preferredPhrase.isNullOrBlank() &&
                (normalize(preferredPhrase).contains("uyan") || normalize(preferredPhrase).contains("baslat")) -> {
                wakePhrases.filter { it.contains("uyan") || it.contains("baslat") } +
                    wakePhrases.filter { it.startsWith("hey ") } +
                    wakePhrases.filterNot { it.contains("uyan") || it.contains("baslat") || it.startsWith("hey ") }
            }
            requireHeyPrefix -> {
                wakePhrases.filter {
                    it.contains("uyan") || it.contains("baslat") || it.startsWith("hey ") || it.startsWith("ey ") ||
                        it.startsWith("selam ") || it.startsWith("merhaba ")
                }
            }
            else -> wakePhrases
        }

        for (prefix in candidates) {
            val normPrefix = normalize(prefix)
            if (normalized == normPrefix) {
                return MatchResult(true, "", prefix)
            }
            if (normalized.startsWith("$normPrefix ")) {
                val leadingTrim = trimmed.replace(Regex("^[^\\p{L}\\p{N}]+"), "")
                val wordCount = normPrefix.split(" ").size
                var idx = 0
                var matchedWords = 0
                while (idx < leadingTrim.length && matchedWords < wordCount) {
                    while (idx < leadingTrim.length && !leadingTrim[idx].isLetterOrDigit()) idx++
                    if (idx >= leadingTrim.length) break
                    while (idx < leadingTrim.length && leadingTrim[idx].isLetterOrDigit()) idx++
                    matchedWords++
                }
                val remainder = leadingTrim.substring(idx).trimStart(' ', ',', ';', ':', '.', '!', '?').trim()
                return MatchResult(true, remainder, prefix)
            }
        }

        return MatchResult(false, trimmed)
    }

    fun isLikelyWakeWord(rawText: String, requireHeyPrefix: Boolean = false): Boolean {
        return matchAndStrip(rawText, requireHeyPrefix).matched
    }
}

/**
 * Pure Kotlin state machine for wake-word detection with cooldown & duplicate-trigger protection.
 * Separated from Android SpeechRecognizer so it is directly unit-testable.
 */
class WakeWordStateMachine(
    private val cooldownMs: Long = 2_200L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    var state: WakeWordState = WakeWordState.DISABLED
        private set

    private var lastTriggerMs: Long = 0L

    fun arm(enabled: Boolean) {
        state = if (enabled) WakeWordState.ARMED else WakeWordState.DISABLED
    }

    fun onListeningStarted() {
        if (state == WakeWordState.ARMED || state == WakeWordState.COOLDOWN) {
            state = WakeWordState.LISTENING
        }
    }

    fun tryAcceptWakePhrase(rawText: String, preferredPhrase: String): WakeWordMatcher.MatchResult {
        if (state == WakeWordState.DISABLED || state == WakeWordState.SPEAKING || state == WakeWordState.PROCESSING) {
            return WakeWordMatcher.MatchResult(false, rawText)
        }
        val now = clockMs()
        if (lastTriggerMs > 0L && (now - lastTriggerMs) < cooldownMs) {
            state = WakeWordState.COOLDOWN
            return WakeWordMatcher.MatchResult(false, rawText)
        }
        val match = WakeWordMatcher.matchAndStrip(
            rawText = rawText,
            requireHeyPrefix = preferredPhrase.startsWith("Hey", ignoreCase = true),
            preferredPhrase = preferredPhrase
        )
        if (match.matched) {
            lastTriggerMs = now
            state = WakeWordState.WAKE_DETECTED
        }
        return match
    }

    fun onProcessingStarted() {
        state = WakeWordState.PROCESSING
    }

    fun onSpeakingStarted() {
        state = WakeWordState.SPEAKING
    }

    fun onSpeakingFinished(rearm: Boolean) {
        lastTriggerMs = clockMs()
        state = if (rearm) WakeWordState.COOLDOWN else WakeWordState.DISABLED
    }

    fun onError() {
        state = WakeWordState.ERROR
    }

    fun isCooldownActive(): Boolean {
        val now = clockMs()
        return lastTriggerMs > 0L && (now - lastTriggerMs) < cooldownMs
    }

    fun reset(enabled: Boolean) {
        lastTriggerMs = 0L
        state = if (enabled) WakeWordState.ARMED else WakeWordState.DISABLED
    }
}
