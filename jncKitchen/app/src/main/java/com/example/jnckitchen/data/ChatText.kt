package com.example.jnckitchen.data

// This checks and cleans the text before a chat message is sent.
// It's separate from ChatRepository so it can be tested on the computer.
object ChatText {

    // The longest message allowed. (so nobody pastes a whole book into the chat)
    const val MAX_LENGTH = 1000

    // This removes extra spaces at the start and end.
    // It gives null if the message is empty or too long. (then it shouldn't be sent)
    fun clean(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return null
        return trimmed
    }
}