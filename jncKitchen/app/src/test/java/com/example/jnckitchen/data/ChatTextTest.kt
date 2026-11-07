package com.example.jnckitchen.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// tests for ChatText (right click -> Run)
class ChatTextTest {

    // spaces at start/end get removed
    @Test
    fun trimsSpaces() {
        assertEquals("Hello!", ChatText.clean("   Hello!  "))
    }

    // empty or only spaces = not sent
    @Test
    fun emptyMessageIsBlocked() {
        assertNull(ChatText.clean(""))
        assertNull(ChatText.clean("    "))
    }

    // max length (1000 ok, 1001 too long)
    @Test
    fun tooLongMessageIsBlocked() {
        assertEquals(1000, ChatText.clean("a".repeat(1000))?.length)
        assertNull(ChatText.clean("a".repeat(1001)))
    }

    // line breaks are kept
    @Test
    fun keepsLineBreaksInside() {
        assertEquals("Hi\nwho bought milk?", ChatText.clean("Hi\nwho bought milk?\n"))
    }
}