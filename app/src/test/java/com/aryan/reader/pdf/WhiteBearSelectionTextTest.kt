package com.aryan.reader.pdf

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhiteBearSelectionTextTest {
    private val page = "známový okruh. Výraz je\r\nodvozen"

    private suspend fun edge(range: Pair<Int, Int>, atStart: Boolean, page: String = this.page) =
        whiteBearEdgeText(range, page.length, atStart) { from, length -> page.substring(from, from + length) }

    @Test
    fun `shows the letters left out beside the ones taken`() = runTest {
        val at = page.indexOf("ýraz")
        assertEquals(
            WhiteBearEdgeText("známový okruh. V", "ýraz", " je odvozen", true),
            edge(at to at + 4, true)
        )
    }

    @Test
    fun `reaches both ends of the page`() = runTest {
        assertEquals(WhiteBearEdgeText("", whiteBearOneLine(page), "", false), edge(0 to page.length, false))
        assertNull(edge(3 to 3, true))
    }

    @Test
    fun `a long selection shows only what is near the dragged end`() = runTest {
        val long = "x".repeat(50) + "a".repeat(200) + "y".repeat(50)
        val start = edge(50 to 250, true, long)!!
        assertEquals("x".repeat(50), start.before)
        assertEquals("a".repeat(80), start.selected)
        assertEquals("", start.after)
        val end = edge(50 to 250, false, long)!!
        assertEquals("", end.before)
        assertEquals("y".repeat(50), end.after)
    }

    @Test
    fun `breaks become spaces and the hyphen mark a hyphen`() {
        assertEquals("francouz- ského", whiteBearOneLine("francouz\uFFFE\r\nského"))
    }
}
