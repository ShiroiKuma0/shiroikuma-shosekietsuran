package com.aryan.reader.whitebear

import org.junit.Assert.assertEquals
import org.junit.Test

class WhiteBearBrightnessSwipeTest {
    private fun swipe(dx: Float, dy: Float, held: Long = 100) = whiteBearSwipe(dx, dy, 10f, held, 400)

    @Test
    fun `only a prompt vertical swipe is brightness`() {
        assertEquals(WhiteBearSwipe.UNDECIDED, swipe(3f, -9f))
        assertEquals(WhiteBearSwipe.BRIGHTNESS, swipe(3f, -11f))
        assertEquals(WhiteBearSwipe.BRIGHTNESS, swipe(-11f, 14f))
        assertEquals(WhiteBearSwipe.LEFT_ALONE, swipe(14f, 11f))
        assertEquals(WhiteBearSwipe.LEFT_ALONE, swipe(0f, 30f, held = 400))
    }

    @Test
    fun `up is brighter and the rest of the travel is kept`() {
        assertEquals(2 to -4f, whiteBearSwipeSteps(-20f, 8f))
        assertEquals(-2 to 4f, whiteBearSwipeSteps(20f, 8f))
        assertEquals(0 to 7f, whiteBearSwipeSteps(7f, 8f))
    }
}
