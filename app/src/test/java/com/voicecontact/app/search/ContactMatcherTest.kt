package com.voicecontact.app.search

import com.voicecontact.app.contacts.Contact
import com.voicecontact.app.language.LanguageProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMatcherTest {
    private val testHindiProvider = object : LanguageProvider {
        override val languageTag = "hi-IN"
        override val displayName = "Hindi test transliterator"
        override fun toLatin(text: String): String = text
            .replace("राहुल", "rahul", ignoreCase = false)
            .replace("वर्मा", "verma", ignoreCase = false)
            .replace("शर्मा", "sharma", ignoreCase = false)
    }
    private val matcher = ContactMatcher(listOf(testHindiProvider))

    private val contacts = listOf(
        Contact(1, "Rahul Sharma", listOf("9876543210")),
        Contact(2, "राहुल वर्मा", listOf("9876543211")),
        Contact(3, "Amit Kumar", listOf("9876543212"))
    )

    @Test fun englishQueryFindsEnglishContact() {
        assertEquals(1L, matcher.search("Rahul Sharma", contacts).first().contact.id)
    }

    @Test fun hindiQueryFindsEnglishContactByTransliteration() {
        assertEquals(1L, matcher.search("राहुल शर्मा", contacts).first().contact.id)
    }

    @Test fun englishQueryFindsHindiContactByTransliteration() {
        assertEquals(2L, matcher.search("Rahul Verma", contacts).first().contact.id)
    }

    @Test fun removesCallingPhraseBeforeSearching() {
        assertEquals(1L, matcher.search("Rahul ko phone lagao", contacts).first().contact.id)
    }

    @Test fun returnsAtMostTenResults() {
        assertTrue(matcher.search("Rahul", contacts, 10).size <= 10)
    }
}
