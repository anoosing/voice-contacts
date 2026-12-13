
package com.voicecontact.app.language

interface LanguageProvider {
    val languageTag: String
    val displayName: String

    /** Convert the provider's script to Latin. */
    fun toLatin(text: String): String

    /** Convert Latin text into the provider's script where possible. */
    fun fromLatin(text: String): String = text
}
