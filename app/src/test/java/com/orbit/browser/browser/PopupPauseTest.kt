package com.orbit.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupPauseTest {
    @Test fun site() {
        assertEquals("example.com", PopupPause.siteOf("https://www.Example.com/a"))
        assertEquals("m.example.com", PopupPause.siteOf("http://m.example.com/"))
        assertNull(PopupPause.siteOf("about:blank"))
        assertNull(PopupPause.siteOf("orbit://home"))
        assertNull(PopupPause.siteOf(null))
    }

    @Test fun sameSite() {
        assertTrue(PopupPause.matches("example.com", "https://example.com/x"))
        assertTrue(PopupPause.matches("example.com", "https://www.example.com/x"))
        assertTrue(PopupPause.matches("example.com", "https://video.example.com/x"))
        assertFalse(PopupPause.matches("example.com", "https://badexample.com/"))
        assertFalse(PopupPause.matches("example.com", "https://other.org/"))
        assertFalse(PopupPause.matches("example.com", "about:blank"))
    }
}
