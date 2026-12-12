package com.voicecontact.app.contacts

data class Contact(
    val id: Long,
    val displayName: String,
    val numbers: List<String>
)
