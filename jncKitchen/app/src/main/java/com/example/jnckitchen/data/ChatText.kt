package com.example.jnckitchen.data

// cleans the text before sending a chat message
// (separate from ChatRepository so we can test it)
object ChatText {

    // max length so nobody pastes a whole essay
    const val MAX_LENGTH = 1000

    // trims the spaces
    // null = empty or too long, dont send it
    fun clean(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return null
        return trimmed
    }
}