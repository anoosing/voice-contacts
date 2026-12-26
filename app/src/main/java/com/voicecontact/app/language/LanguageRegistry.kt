
package com.voicecontact.app.language

import android.icu.text.Transliterator
import java.util.Locale

class IcuScriptLanguageProvider(
    override val languageTag: String,
    override val displayName: String,
    transliteratorId: String,
    reverseTransliteratorId: String? = null
) : LanguageProvider {

    private val transliterator: Transliterator? = runCatching {
        Transliterator.getInstance(transliteratorId)
    }.getOrNull()

    private val reverseTransliterator: Transliterator? =
        reverseTransliteratorId?.let { id ->
            runCatching {
                Transliterator.getInstance(id)
            }.getOrNull()
        }

    private val latinAscii: Transliterator? = runCatching {
        Transliterator.getInstance("Latin-ASCII")
    }.getOrNull()

    override fun toLatin(text: String): String {

        val converted = transliterator
            ?.transliterate(text)
            ?.replace("ś", "sh")
            ?.replace("ṣ", "sh")
            ?: text

        return latinAscii?.transliterate(converted) ?: converted
    }

    override fun fromLatin(text: String): String {
        return reverseTransliterator?.transliterate(text) ?: text
    }
}

class EnglishLanguageProvider : LanguageProvider {

    override val languageTag = "en-IN"
    override val displayName = "English"

    override fun toLatin(text: String): String = text

    override fun fromLatin(text: String): String = text
}

object LanguageRegistry {

    fun defaultProviders(): List<LanguageProvider> = listOf(
        EnglishLanguageProvider(),

        IcuScriptLanguageProvider(
            languageTag = "hi-IN",
            displayName = "Hindi",
            transliteratorId = "Devanagari-Latin",
            reverseTransliteratorId = "Latin-Devanagari"
        )
    )

    fun normalize(text: String): String = text
        .lowercase(Locale.ROOT)
        .replace(
            Regex("[^\\p{L}\\p{M}\\p{N}\\s]"),
            " "
        )
        .replace(Regex("\\s+"), " ")
        .trim()
}
