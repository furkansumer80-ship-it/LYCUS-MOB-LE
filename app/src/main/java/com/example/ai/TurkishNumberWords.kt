package com.example.ai

/**
 * Converts Turkish spoken number words (0–100+) into integers for voice-first commands.
 * Example: "kırk" -> 40, "otuz beş" -> 35, "on beş" -> 15, "yedi" -> 7, "yüz" -> 100.
 */
object TurkishNumberWords {

    private val units = mapOf(
        "sifir" to 0,
        "bir" to 1,
        "iki" to 2,
        "uc" to 3,
        "dort" to 4,
        "bes" to 5,
        "alti" to 6,
        "yedi" to 7,
        "sekiz" to 8,
        "dokuz" to 9
    )

    private val tens = mapOf(
        "on" to 10,
        "yirmi" to 20,
        "otuz" to 30,
        "kirk" to 40,
        "elli" to 50,
        "altmis" to 60,
        "yetmis" to 70,
        "seksen" to 80,
        "doksan" to 90
    )

    /**
     * Replaces Turkish spoken number phrases in an already-normalized lowercase ASCII string
     * (e.g. "sesi kirk yap" -> "sesi 40 yap", "otuz saniye ilerlet" -> "30 saniye ilerlet").
     * Leaves standalone conversational words like "bir" before non-unit words cautious:
     * "biraz" / "bir tik" / "bir sonraki" are preserved intact.
     */
    fun normalizeSpokenNumbers(normText: String): String {
        val tokens = normText.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return normText

        val out = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val cur = tokens[i]
            val next = tokens.getOrNull(i + 1)

            // Guard idiomatic Turkish phrases so we don't break "biraz", "bir tik", "bir sonraki", "on dakikalik" handled nicely
            if (cur == "bir" && next in setOf("tik", "sonraki", "sonrakine", "onceki", "de", "tane", "saniye", "dakika", "saat", "daha", "sey")) {
                if (next in setOf("saniye", "dakika", "saat")) {
                    out.add("1")
                } else {
                    out.add(cur)
                }
                i++
                continue
            }

            // "yuz" as 100 (avoid colliding with "yuzde" which is a distinct token)
            if (cur == "yuz") {
                if (next != null && next in tens) {
                    val afterNext = tokens.getOrNull(i + 2)
                    if (afterNext != null && afterNext in units) {
                        out.add((100 + tens.getValue(next) + units.getValue(afterNext)).toString())
                        i += 3
                        continue
                    }
                    out.add((100 + tens.getValue(next)).toString())
                    i += 2
                    continue
                }
                if (next != null && next in units) {
                    out.add((100 + units.getValue(next)).toString())
                    i += 2
                    continue
                }
                out.add("100")
                i++
                continue
            }

            // Tens + optional unit: "otuz bes" -> 35, "on bes" -> 15, "kirk" -> 40
            if (cur in tens) {
                val base = tens.getValue(cur)
                if (next != null && next in units && !(next == "bir" && tokens.getOrNull(i + 2) in setOf("sonraki", "tik", "de"))) {
                    out.add((base + units.getValue(next)).toString())
                    i += 2
                    continue
                }
                out.add(base.toString())
                i++
                continue
            }

            // Standalone unit word (avoid converting standalone "bir" in ambiguous prose)
            if (cur in units) {
                if (cur == "bir") {
                    out.add(cur)
                } else {
                    out.add(units.getValue(cur).toString())
                }
                i++
                continue
            }

            // Turkish suffix forms like "yedide", "sekize", "dokuza", "ona", "altida", "bese", "ikide", "ucte"
            val stripped = stripCaseSuffix(cur)
            if (stripped != null) {
                val number = parseSingleWordOrNull(stripped.first)
                if (number != null) {
                    out.add("$number${stripped.second}")
                    i++
                    continue
                }
            }

            out.add(cur)
            i++
        }

        return out.joinToString(" ")
    }

    fun extractFirstInt(normText: String): Int? {
        val replaced = normalizeSpokenNumbers(normText)
        return Regex("(\\d{1,3})").find(replaced)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun parseSingleWordOrNull(word: String): Int? =
        units[word] ?: tens[word] ?: if (word == "yuz") 100 else null

    private fun stripCaseSuffix(word: String): Pair<String, String>? {
        if (word in setOf("yuzde", "yuzden", "yuzdeye", "yuzdesi", "ona", "onde", "birde", "ikide")) {
            // "yuzde" means "percent", "ona" often means "to him/her" (handled separately only in alarm context if needed)
            if (word.startsWith("yuzde")) return null
        }
        val suffixes = listOf("ye", "ya", "te", "ta", "de", "da", "e", "a")
        for (suffix in suffixes) {
            if (word.endsWith(suffix) && word.length > suffix.length + 1) {
                val stem = word.removeSuffix(suffix)
                if (stem == "yuz" && (suffix == "de" || suffix == "da")) return null
                if (parseSingleWordOrNull(stem) != null) {
                    return stem to " $suffix"
                }
            }
        }
        return null
    }
}
