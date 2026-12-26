
package com.voicecontact.app.search

import java.text.Normalizer
import java.util.Locale

internal object PhoneticNormalizer {

    fun normalize(value: String): String {
        if (value.isBlank()) return ""

        var result = value.lowercase(Locale.ROOT)

        result = Normalizer.normalize(
            result,
            Normalizer.Form.NFD
        )

        result = result.replace(
            Regex("\\p{M}+"),
            ""
        )

        // Normalize common nasal assimilation.
        result = result.replace(
            Regex("n(?=[bmp])"),
            "m"
        )

        // Normalize common Romanized Hindi vowel spellings.
        result = result
            .replace("aa", "a")
            .replace("ee", "i")
            .replace("ii", "i")
            .replace("oo", "u")
            .replace("uu", "u")
            .replace("ou", "u")
            .replace("yy", "i")

        // Normalize final i-like y.
        if (result.endsWith("ya") && result.length > 3) {
            result = result.dropLast(2) + "i"
        } else if (result.endsWith("y") && result.length > 2) {
            result = result.dropLast(1) + "i"
        }

        return result.replace(
            Regex("[^a-z]"),
            ""
        )
    }

    private fun consonants(value: String): String =
        value.replace(Regex("[aeiou]"), "")

    private fun vowels(value: String): String =
        value.filter { it in "aeiou" }

    fun matches(first: String, second: String): Boolean {
        val a = normalize(first)
        val b = normalize(second)

        if (a.isBlank() || b.isBlank()) return false

        if (a == b) return true

        // Consonants must match exactly.
        if (consonants(a) != consonants(b)) return false

        val vowelA = vowels(a)
        val vowelB = vowels(b)

        if (vowelA.length != vowelB.length) return false

        // Permit at most ONE vowel substitution.
        val differences = vowelA.indices.count {
            vowelA[it] != vowelB[it]
        }

        return differences <= 1
    }
}
