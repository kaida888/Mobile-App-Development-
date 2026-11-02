package com.example.jnckitchen.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// These are the tests for ChatText. (right click this file -> Run to check them)
class ChatTextTest {

    // This checks that the spaces at the start and end are removed.
    @Test
    fun trimsSpaces() {
        assertEquals("Hello!", ChatText.clean("   Hello!  "))
    }

    // This checks that empty messages and messages with only spaces are not sent.
    @Test
    fun emptyMessageIsBlocked() {
        assertNull(ChatText.clean(""))
        assertNull(ChatText.clean("    "))
    }

    // This checks the max length. (1000 is ok, 1001 is too long)
    @Test
    fun tooLongMessageIsBlocked() {
        assertEquals(1000, ChatText.clean("a".repeat(1000))?.length)
        assertNull(ChatText.clean("a".repeat(1001)))
    }

    // This checks that line breaks inside the message are kept.
    @Test
    fun keepsLineBreaksInside() {
        assertEquals("Hi\nwho bought milk?", ChatText.clean("Hi\nwho bought milk?\n"))
    }
}