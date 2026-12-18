package com.orbit.browser.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FsRotateButtonTest {
    @Test fun tapStaysInsideSlop() {
        assertFalse(FsRotateButton.movedBeyond(0f, 0f, 16f))
        assertFalse(FsRotateButton.movedBeyond(10f, 10f, 16f))
    }

    @Test fun swipeLeavesSlop() {
        assertTrue(FsRotateButton.movedBeyond(40f, 0f, 16f))
        assertTrue(FsRotateButton.movedBeyond(-40f, 3f, 16f))
        assertTrue(FsRotateButton.movedBeyond(0f, 17f, 16f))
    }
}
