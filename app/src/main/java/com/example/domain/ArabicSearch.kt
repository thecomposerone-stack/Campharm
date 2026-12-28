package com.example.domain

/**
 * Normalizes Arabic text for tolerant offline search:
 * - Unifies alef/hamza variants (أ إ آ ٱ -> ا)
 * - Unifies alif maqsura and yaa (ى -> ي)
 * - Unifies taa marbuta and haa (ة -> ه)
 * - Strips Arabic diacritics (tashkeel) and tatweel (ـ)
 * - Collapses extra whitespace and lowercases Latin letters
 */
object ArabicSearch {
    private val DIACRITICS_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val stripped = DIACRITICS_REGEX.replace(input, "")
        val sb = StringBuilder(stripped.length)
        for (ch in stripped) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                else -> ch.lowercaseChar()
            }
            sb.append(mapped)
        }
        return MULTI_SPACE_REGEX.replace(sb.toString().trim(), " ")
    }

    fun matches(haystack: String, normalizedNeedle: String): Boolean {
        if (normalizedNeedle.isEmpty()) return true
        return normalize(haystack).contains(normalizedNeedle)
    }
}
