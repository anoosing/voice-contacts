package com.voicecontact.app.search

import com.voicecontact.app.contacts.Contact

data class SearchResult(
    val contact: Contact,
    val score: Int
)
