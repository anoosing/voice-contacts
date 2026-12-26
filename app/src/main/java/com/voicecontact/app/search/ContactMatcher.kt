
package com.voicecontact.app.search

import com.voicecontact.app.contacts.Contact
import com.voicecontact.app.language.LanguageProvider
import com.voicecontact.app.language.LanguageRegistry
import java.util.Locale

class ContactMatcher(
    private val providers: List<LanguageProvider>
) {

    private val commandWords = setOf(
        "call", "phone", "dial", "please", "to", "the",
        "i", "want", "speak", "talk", "with", "contact",
        "number",

        "lagao", "lagana", "karo", "karna",
        "mujhe", "baat", "karni", "hai",

        "फोन", "लगाओ", "लगाना", "करो", "करना",
        "मुझे", "बात", "करनी", "है",
        "मिलाओ", "डायल"
    )

    private val relationshipWords = setOf(
        "ki", "ka", "ke", "ko", "se",
        "कि", "की", "का", "के", "को", "से"
    )

    fun search(
        rawQuery: String,
        contacts: List<Contact>,
        limit: Int = 10
    ): List<SearchResult> {

        if (limit <= 0) return emptyList()

        val queryVariants = createVariants(rawQuery)

        if (queryVariants.isEmpty()) return emptyList()

        return contacts.mapNotNull { contact ->

            val contactVariants = createVariants(contact.displayName)

            val score = calculateBestScore(
                queryVariants,
                contactVariants
            )
            // android.util.Log.d(
            //     "VoiceContactSearch",
            //     """
            //     --------------------------------
            //     QUERY: $rawQuery
            //     QUERY VARIANTS: $queryVariants
            //     CONTACT: ${contact.displayName}
            //     CONTACT VARIANTS: $contactVariants
            //     SCORE: $score
            //     --------------------------------
            //     """.trimIndent()
            // )

            if (score == 100) {
                SearchResult(contact, score)
            } else {
                null
            }
        }
            .distinctBy { it.contact.id }
            .sortedWith(
                compareByDescending<SearchResult> { it.score }
                    .thenBy {
                        it.contact.displayName.lowercase(Locale.ROOT)
                    }
            )
            .take(limit)
    }

    private fun calculateBestScore(
        queryVariants: List<List<String>>,
        contactVariants: List<List<String>>
    ): Int {

        for (query in queryVariants) {
            for (candidate in contactVariants) {

                if (compareTokens(query, candidate) == 100) {
                    return 100
                }
            }
        }

        return 0
    }

    /**
     * Matches every meaningful query word against the contact.
     *
     * A single query word may match multiple adjacent tokens
     * produced by ICU transliteration.
     *
     * Example:
     * Query:   [mummy]
     * Contact: [mam, mi]
     *
     * "mummy" can match "mam" + "mi".
     *
     * Additional contact words are allowed, but every query
     * word must match.
     */
    private fun compareTokens(
        queryTokens: List<String>,
        contactTokens: List<String>
    ): Int {

        if (queryTokens.isEmpty() || contactTokens.isEmpty()) {
            return 0
        }

        val uniqueQueryTokens = queryTokens.distinct()

        return if (
            matchQueryTokens(
                queryTokens = uniqueQueryTokens,
                contactTokens = contactTokens,
                queryIndex = 0,
                contactStartIndex = 0
            )
        ) {
            100
        } else {
            0
        }
    }

    private fun matchQueryTokens(
        queryTokens: List<String>,
        contactTokens: List<String>,
        queryIndex: Int,
        contactStartIndex: Int
    ): Boolean {

        if (queryIndex >= queryTokens.size) {
            return true
        }

        if (contactStartIndex >= contactTokens.size) {
            return false
        }

        val queryToken = queryTokens[queryIndex]

        // Allow one query token to match up to four adjacent
        // transliteration tokens.
        val maximumGroupSize = minOf(
            4,
            contactTokens.size - contactStartIndex
        )

        // Try later contact positions too, allowing extra words
        // in the saved contact name.
        for (startIndex in contactStartIndex until contactTokens.size) {

            val available = minOf(
                4,
                contactTokens.size - startIndex
            )

            for (groupSize in 1..available) {

                val combinedCandidate = contactTokens
                    .subList(startIndex, startIndex + groupSize)
                    .joinToString("")

                if (
                    tokensMatch(
                        queryToken,
                        combinedCandidate
                    )
                ) {

                    if (
                        matchQueryTokens(
                            queryTokens = queryTokens,
                            contactTokens = contactTokens,
                            queryIndex = queryIndex + 1,
                            contactStartIndex = startIndex + groupSize
                        )
                    ) {
                        return true
                    }
                }
            }
        }

        return false
    }

    private fun tokensMatch(
        query: String,
        candidate: String
    ): Boolean {

        if (query.isBlank() || candidate.isBlank()) {
            return false
        }

        if (query == candidate) return true

        return PhoneticNormalizer.matches(
            query,
            candidate
        )
    }

    /**
     * Creates original-script and transliterated variants.
     */
    private fun createVariants(
        value: String
    ): List<List<String>> {

        val variants = linkedSetOf<List<String>>()

        val originalTokens = cleanTokens(value)

        if (originalTokens.isNotEmpty()) {
            variants.add(originalTokens)
        }

        providers.forEach { provider ->

            val converted = runCatching {
                provider.toLatin(value)
            }.getOrDefault(value)

            val latinTokens = cleanTokens(converted)

            if (latinTokens.isNotEmpty()) {

                variants.add(latinTokens)

                // Alternative without the final inherent vowel.
                val schwaReduced = latinTokens.map { token ->
                    if (
                        token.length > 3 &&
                        token.endsWith("a")
                    ) {
                        token.dropLast(1)
                    } else {
                        token
                    }
                }

                if (schwaReduced.isNotEmpty()) {
                    variants.add(schwaReduced)
                }
            }
        }

        return variants.toList()
    }

    /**
     * Removes commands and grammatical connectors.
     * Preserves all meaningful contact-name words.
     */
    private fun cleanTokens(value: String): List<String> {

        val normalized = LanguageRegistry.normalize(value)

        if (normalized.isBlank()) return emptyList()

        return normalized
            .split(" ")
            .filter { it.isNotBlank() }
            .filterNot { word ->
                word in commandWords ||
                    word in relationshipWords
            }
    }
}
