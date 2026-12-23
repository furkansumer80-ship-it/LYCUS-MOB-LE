package com.example.ai

import java.util.Locale

object WakeWordMatcher {
    private val trLocale = Locale.forLanguageTag("tr-TR")

    private val wakePrefixes = listOf(
        "hey lycus", "hey lykus", "hey likus", "hey likıs", "hey laykus", "hey laykıs",
        "hey laykis", "hey laikus", "hey laıkus", "hey lucas", "hey lukas", "hey lycıs",
        "ey lycus", "ey lykus", "ey laykıs", "ey likus", "ey lucas",
        "selam lycus", "selam laykıs", "selam likus", "merhaba lycus", "merhaba laykıs",
        "lycus", "lykus", "likus", "likıs", "laykus", "laykıs", "laykis", "laikus",
        "laıkus", "lycıs", "layk", "lucas", "lukas", "lıcus"
    ).sortedByDescending { it.length }

    data class MatchResult(
        val matched: Boolean,
        val remainingCommand: String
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

    fun matchAndStrip(rawText: String, requireHeyPrefix: Boolean = false): MatchResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return MatchResult(false, "")

        val normalized = normalize(trimmed)
        val candidates = if (requireHeyPrefix) {
            wakePrefixes.filter { it.startsWith("hey ") || it.startsWith("ey ") || it.startsWith("selam ") || it.startsWith("merhaba ") }
        } else {
            wakePrefixes
        }

        for (prefix in candidates) {
            val normPrefix = normalize(prefix)
            if (normalized == normPrefix) {
                return MatchResult(true, "")
            }
            if (normalized.startsWith("$normPrefix ")) {
                // Match case-insensitively allowing Turkish ı/i/ş/ğ/ü/ö/ç approximations at the start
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
                return MatchResult(true, remainder)
            }
        }

        return MatchResult(false, trimmed)
    }

    fun isLikelyWakeWord(rawText: String, requireHeyPrefix: Boolean = false): Boolean {
        return matchAndStrip(rawText, requireHeyPrefix).matched
    }
}
