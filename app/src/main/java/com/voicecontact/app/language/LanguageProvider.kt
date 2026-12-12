package com.voicecontact.app.language

interface LanguageProvider {
    val languageTag: String
    val displayName: String

    /** Convert the provider's script to a Latin search representation where possible. */
    fun toLatin(text: String): String
}
