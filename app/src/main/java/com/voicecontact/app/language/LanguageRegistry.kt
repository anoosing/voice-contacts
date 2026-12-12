package com.voicecontact.app.language

import android.icu.text.Transliterator
import java.util.Locale

class IcuScriptLanguageProvider(
    override val languageTag: String,
    override val displayName: String,
    transliteratorId: String
) : LanguageProvider {
    private val transliterator: Transliterator? = runCatching {
        Transliterator.getInstance(transliteratorId)
    }.getOrNull()
    private val latinAscii: Transliterator? = runCatching {
        Transliterator.getInstance("Latin-ASCII")
    }.getOrNull()

    override fun toLatin(text: String): String {
        // Preserve the Hindi "sh" sound before stripping macrons/diacritics.
        val scriptLatin = transliterator?.transliterate(text)
            ?.replace("ś", "sh", ignoreCase = false)
            ?.replace("ṣ", "sh", ignoreCase = false)
            ?: text
        return latinAscii?.transliterate(scriptLatin) ?: scriptLatin
    }
}

class EnglishLanguageProvider : LanguageProvider {
    override val languageTag = "en-IN"
    override val displayName = "English"
    override fun toLatin(text: String): String = text
}

object LanguageRegistry {
    /**
     * Add future providers here. Example:
     * IcuScriptLanguageProvider("mr-IN", "Marathi", "Devanagari-Latin; Latin-ASCII")
     * Gujarati can use "Gujarati-Latin; Latin-ASCII".
     */
    fun defaultProviders(): List<LanguageProvider> = listOf(
        EnglishLanguageProvider(),
        IcuScriptLanguageProvider(
            languageTag = "hi-IN",
            displayName = "Hindi",
            transliteratorId = "Devanagari-Latin"
        )
    )

    fun normalize(text: String): String = text
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
