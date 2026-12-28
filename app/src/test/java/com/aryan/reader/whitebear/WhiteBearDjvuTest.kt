package com.aryan.reader.whitebear

import com.aryan.reader.pdf.ReaderTextRect
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** DjVu (白い熊, 2026-12-28): the hidden text as the viewer reads it, and the linked directories. */
@RunWith(RobolectricTestRunner::class)
class WhiteBearDjvuTest {

    // Two lines of a page 600 dots per inch: one pixel is 0.12 points.
    private val words = arrayOf<String?>("THE", "INSPIRATIONS", " mounting\n", "", "sales")
    private val numbers = intArrayOf(
        600, 4400, 900, 4450, 0,
        1000, 4400, 2200, 4450, 0,
        300, 4250, 600, 4330, 1,
        0, 0, 0, 0, 1,
        650, 4270, 800, 4330, 1,
    )
    private val text = WhiteBearDjvuText.of(words, numbers, 72f / 600f)!!

    @Test
    fun `words of a line are a space apart and lines a line break`() {
        assertEquals("THE INSPIRATIONS\r\nmounting sales", text.text)
    }

    @Test
    fun `the letters of a word share its box and the upper edge is the greater value`() {
        val t = text.box(0)!!
        val e = text.box(2)!!
        assertEquals(72f, t.left, 0.01f)
        assertEquals(84f, t.right, 0.01f)
        assertEquals(108f, e.right, 0.01f)
        assertEquals(534f, t.top, 0.01f)
        assertEquals(528f, t.bottom, 0.01f)
        assertTrue(t.top > t.bottom)
        // The space after "THE" takes no room, at the right edge of the E.
        val gap = text.box(3)!!
        assertEquals(108f, gap.left, 0.01f)
        assertEquals(108f, gap.right, 0.01f)
        assertNull(text.box(text.text.length))
    }

    @Test
    fun `a range gives one box a line`() {
        val out = ArrayList<ReaderTextRect>()
        text.rects(0, text.text.length, out)
        assertEquals(2, out.size)
        assertEquals(72f, out[0].rect.left, 0.01f)
        assertEquals(264f, out[0].rect.right, 0.01f)
        assertEquals(36f, out[1].rect.left, 0.01f)
        assertEquals(96f, out[1].rect.right, 0.01f)
        assertEquals(519.6f, out[1].rect.top, 0.01f)
        assertEquals(510f, out[1].rect.bottom, 0.01f)
    }

    @Test
    fun `a point finds the letter under it or the nearest within the tolerance`() {
        assertEquals(0, text.indexAt(73.0, 530.0, 0.0, 0.0))
        assertEquals(text.text.indexOf("sales"), text.indexAt(79.0, 515.0, 0.0, 0.0))
        assertEquals(-1, text.indexAt(400.0, 100.0, 10.0, 10.0))
        // Far to the right of the second line: its last letter.
        assertEquals(text.text.length - 1, text.indexAt(400.0, 515.0, 1000.0, 5.0))
    }

    @Test
    fun `a page without words has no text`() {
        assertNull(WhiteBearDjvuText.of(arrayOf("", " "), intArrayOf(0, 0, 1, 1, 0, 0, 0, 1, 1, 0), 0.24f))
    }

    @Test
    fun `a linked directory that takes PDF takes DjVu and nothing else of it changes`() {
        val stored = """[
            {"uri":"content://a","name":"A","lastScanTime":5,"allowedFileTypes":["EPUB","PDF"],"kept":"as it is"},
            {"uri":"content://b","name":"B","allowedFileTypes":["EPUB"]},
            {"uri":"content://c","name":"C","allowedFileTypes":["PDF","DJVU"]},
            {"uri":"content://d","name":"D"}
        ]"""
        val widened = JSONArray(WhiteBearDjvuDirectories.widened(stored)!!)
        fun types(i: Int) = widened.getJSONObject(i).optJSONArray("allowedFileTypes")?.let { a -> (0 until a.length()).map(a::getString) }
        assertEquals(listOf("EPUB", "PDF", "DJVU"), types(0))
        assertEquals("as it is", widened.getJSONObject(0).getString("kept"))
        assertEquals(5L, widened.getJSONObject(0).getLong("lastScanTime"))
        assertEquals(listOf("EPUB"), types(1))
        assertEquals(listOf("PDF", "DJVU"), types(2))
        assertNull(types(3))
        assertNull(WhiteBearDjvuDirectories.widened("""[{"uri":"content://b","allowedFileTypes":["EPUB"]}]"""))
    }
}
