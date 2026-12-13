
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

        val query = cleanQuery(rawQuery)

        if (query.isBlank()) return emptyList()

        val queryForms = forms(query)

        return contacts.mapNotNull { contact ->

            val candidateForms = forms(contact.displayName)

            val bestScore = queryForms.maxOfOrNull { queryForm ->
                candidateForms.maxOfOrNull { candidateForm ->
                    score(queryForm, candidateForm)
                } ?: 0
            } ?: 0

            if (bestScore >= 55) {
                SearchResult(contact, bestScore)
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

    private fun cleanQuery(value: String): String {

        val words = normalize(value)
            .split(" ")
            .filter { it.isNotBlank() }

        val filtered = words.filterNot {
            it in commandWords
        }

        return normalize(
            (if (filtered.isNotEmpty()) filtered else words)
                .joinToString(" ")
        )
    }

    private fun forms(value: String): Set<String> {

        val output = linkedSetOf<String>()

        fun addForm(form: String) {

            val normalized = normalize(form)

            if (normalized.isBlank()) return

            output.add(normalized)

            // Common Hindi transliteration spelling variation.
            val reduced = normalized.split(" ").joinToString(" ") { word ->
                if (word.length > 3 && word.endsWith("a")) {
                    word.dropLast(1)
                } else {
                    word
                }
            }

            if (reduced.isNotBlank()) {
                output.add(reduced)
            }
        }

        addForm(value)

        providers.forEach { provider ->

            runCatching {
                addForm(provider.toLatin(value))
            }

            runCatching {
                addForm(provider.fromLatin(value))
            }
        }

        return output
    }

    private fun score(query: String, candidate: String): Int {

        if (query.isBlank() || candidate.isBlank()) return 0

        if (query == candidate) return 100

        if (candidate.startsWith(query)) return 98

        if (candidate.contains(query)) return 95

        val queryWords = query.split(" ").filter { it.isNotBlank() }
        val candidateWords = candidate.split(" ").filter { it.isNotBlank() }

        if (queryWords.isEmpty() || candidateWords.isEmpty()) return 0

        // Every query word must match a contact word.
        val wordScores = queryWords.map { queryWord ->

            candidateWords.maxOfOrNull { candidateWord ->
                wordScore(queryWord, candidateWord)
            } ?: 0
        }

        if (wordScores.any { it < 55 }) return 0

        return wordScores.average().toInt()
    }

    private fun wordScore(query: String, candidate: String): Int {

        if (query == candidate) return 100

        if (candidate.startsWith(query)) return 95

        if (candidate.contains(query)) return 90

        if (query.length < 4 || candidate.length < 4) return 0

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
