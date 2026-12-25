package com.aryan.reader.pdf

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteBearMagnifierTest {
    private fun bounds(x: Float, y: Float, window: IntSize = IntSize(2048, 2232)) =
        whiteBearMagnifierBounds(x, y, window, IntSize(1464, 390), 220, 195f, 20)

    @Test
    fun `stands above the finger and inside the window`() {
        assertEquals(IntRect(292, 815, 1756, 1205), bounds(1024f, 1400f))
        assertEquals(20, bounds(100f, 1400f).left)
        assertEquals(2028, bounds(2000f, 1400f).right)
    }

    @Test
    fun `gets lower where there is little room, never nearer to the finger`() {
        val b = bounds(1024f, 500f)
        assertEquals(20, b.top)
        assertEquals(305, b.bottom)
    }

    @Test
    fun `goes beside the finger at the top`() {
        assertTrue(bounds(1500f, 200f).right <= 1500 - 195)
        assertTrue(bounds(500f, 200f).left >= 500 + 195)
    }

    @Test
    fun `fits a narrow window`() {
        for (y in listOf(100f, 400f, 1500f)) for (x in listOf(0f, 500f, 1008f)) {
            val b = bounds(x, y, IntSize(1008, 2232))
            assertTrue("$x $y $b", b.left >= 20 && b.right <= 988 && b.top >= 0 && b.width >= 440)
        }
    }

    @Test
    fun `shows the page around the point and stays on the page`() {
        val page = Size(1000f, 2000f)
        val lens = Size(800f, 200f)
        assertEquals(Rect(300f, 950f, 700f, 1050f), whiteBearMagnifierWindow(Offset(500f, 1000f), page, lens, 2f))
        assertEquals(Rect(0f, 0f, 400f, 100f), whiteBearMagnifierWindow(Offset(5f, 5f), page, lens, 2f))
        assertEquals(Rect(-300f, 975f, 1300f, 1375f).left, whiteBearMagnifierWindow(Offset(5f, 1000f), page, lens, .5f).left, 0f)
    }
}
