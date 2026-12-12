
package com.voicecontact.app.search

import com.voicecontact.app.contacts.Contact
import com.voicecontact.app.language.LanguageProvider
import java.util.Locale

class ContactMatcher(
    private val providers: List<LanguageProvider>
) {
    private val commandWords = setOf(
        "call", "phone", "dial", "please", "to", "the",
        "i", "want", "speak", "talk", "with", "contact",
        "number", "lagao", "lagana", "karo", "karna",
        "ko", "ka", "ki", "ke", "se", "mujhe",
        "baat", "karni", "hai",
        "फोन", "लगाओ", "लगाना", "करो", "करना",
        "को", "का", "की", "के", "से", "मुझे",
        "बात", "करनी", "है", "मिलाओ", "डायल"
    )

    fun search(
        rawQuery: String,
        contacts: List<Contact>,
        limit: Int = 10
    ): List<SearchResult> {

        val query = normalize(rawQuery)
            .split(" ")
            .filter { it.isNotBlank() }
            .filterNot { it in commandWords }
            .joinToString(" ")

        if (query.isBlank()) return emptyList()

        return contacts.mapNotNull { contact ->

            val name = normalize(contact.displayName)

            if (name.isBlank()) return@mapNotNull null

            val directScore = directMatchScore(query, name)

            val score = if (directScore > 0) {
                directScore
            } else {
                transliterationScore(query, name)
            }

            if (score >= 55) {
                SearchResult(contact, score)
            } else {
                null
            }

        }.distinctBy { it.contact.id }
            .sortedWith(
                compareByDescending<SearchResult> { it.score }
                    .thenBy { it.contact.displayName }
            )
            .take(limit)
    }

    private fun directMatchScore(
        query: String,
        name: String
    ): Int {

        if (query == name) return 100

        if (name.startsWith(query)) return 98

        if (name.contains(query)) return 95

        val queryWords = query.split(" ")
        val nameWords = name.split(" ")

        // Every search word must match a contact word.
        val scores = queryWords.map { queryWord ->

            nameWords.maxOfOrNull { nameWord ->
                wordScore(queryWord, nameWord)
            } ?: 0

        }

        if (scores.any { it < 55 }) return 0

        return scores.average().toInt()
    }

    private fun transliterationScore(
        query: String,
        name: String
    ): Int {

        var bestScore = 0

        for (provider in providers) {

            try {

                val queryLatin = normalize(provider.toLatin(query))
                val nameLatin = normalize(provider.toLatin(name))

                if (queryLatin.isBlank() || nameLatin.isBlank()) {
                    continue
                }

                val score = directMatchScore(queryLatin, nameLatin)

                if (score > bestScore) {
                    bestScore = score
                }

            } catch (_: Exception) {
                // Ignore an unavailable transliteration provider.
            }
        }

        return bestScore
    }

    private fun wordScore(
        query: String,
        candidate: String
    ): Int {

        if (query == candidate) return 100

        if (candidate.startsWith(query)) return 95

        if (candidate.contains(query)) return 90

        if (query.length < 4 || candidate.length < 4) {
            return 0
        }

        val distance = levenshtein(query, candidate)
        val maxLength = maxOf(query.length, candidate.length)

        val similarity = 1.0 - distance.toDouble() / maxLength

        return if (similarity >= 0.72) {
            (similarity * 85).toInt()
        } else {
            0
        }
    }

    private fun normalize(value: String): String {

        return value
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun levenshtein(a: String, b: String): Int {

        if (a.length > b.length) {
            return levenshtein(b, a)
        }

        var previous = IntArray(a.length + 1) { it }

        for (j in b.indices) {

            val current = IntArray(a.length + 1)
            current[0] = j + 1

            for (i in a.indices) {

                val cost = if (a[i] == b[j]) 0 else 1

                current[i + 1] = minOf(
                    current[i] + 1,
                    previous[i + 1] + 1,
                    previous[i] + cost
                )
            }

            previous = current
        }

        return previous[a.length]
    }
}
