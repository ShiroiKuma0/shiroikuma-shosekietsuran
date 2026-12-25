package com.aryan.reader.pdf

import android.graphics.RectF
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteBearSpanTextTest {
    private class Page(val text: String) : ReaderTextPage {
        override suspend fun textPageCountChars() = text.length
        override suspend fun textPageGetText(startIndex: Int, count: Int): String = text.substring(startIndex, startIndex + count)
        override suspend fun textPageGetRectsForRanges(ranges: IntArray): List<ReaderTextRect>? = null
        override suspend fun textPageGetCharIndexAtPos(x: Double, y: Double, xTolerance: Double, yTolerance: Double) = -1
        override suspend fun textPageGetCharBox(index: Int): RectF? = null
        override suspend fun textPageGetUnicode(index: Int) = text[index].code
        override suspend fun loadWebLink(): ReaderWebLinks? = null
        override fun close() = Unit
    }

    private fun highlight(id: String, page: Int, text: String, range: Pair<Int, Int> = 0 to 5, note: String? = null) =
        PdfUserHighlight(
            id = id, pageIndex = page, bounds = emptyList(), color = PdfHighlightColor.BLUE,
            text = text, range = range, note = note
        )

    private fun part(page: Int, text: String, range: Pair<Int, Int> = 0 to 5) = WhiteBearSpanPart(page, range, text, emptyList())

    @Test
    fun `finds the letters by the range, else by the text`() = runTest {
        val page = Page("a sport, francouz\uFFFEského sport")
        assertEquals(2 to 7, whiteBearHighlightRange(highlight("a", 0, "sport", 2 to 7), page))
        assertEquals(24 to 29, whiteBearHighlightRange(highlight("a", 0, "sport", 20 to 25), page))
        assertEquals(9 to 23, whiteBearHighlightRange(highlight("a", 0, "francouzského", 9 to 23), page))
        assertNull(whiteBearHighlightRange(highlight("a", 0, "other", -1 to -1), page))
    }

    @Test
    fun `text is put together over the page end`() {
        assertEquals("do úzké skupiny", whiteBearJoinedText(listOf("do úzké\r\n", "skupiny")))
        assertEquals("a počínaje", whiteBearJoinedText(listOf(whiteBearSelectedText("a počí\uFFFE"), "naje")))
        assertEquals("francouzského", whiteBearSelectedText("francouz\uFFFEského"))
    }

    @Test
    fun `a new highlight over pages is one, and its parts stay tied`() {
        val other = highlight("x", 1, "other")
        val made = listOf(other).withSpan(WhiteBearSavedSpan("k", listOf(part(12, "do úzké"), part(13, "skupiny"))), 7)
        assertEquals(3, made.size)
        assertEquals(listOf(12, 13), made.whiteBearParts(made.last().id).map { it.pageIndex })
        val whole = made.whiteBearWhole()
        assertEquals(listOf("other", "do úzké skupiny"), whole.map { it.text })
        assertEquals("k", whole.last().id)
        assertEquals(7, whole.last().colorArgb)
    }

    @Test
    fun `moved borders keep colour, note and the ids`() {
        val start = listOf(highlight("k", 12, "a", note = "note"), highlight("k~1", 13, "b"), highlight("x", 1, "c"))
        val shorter = start.withSpan(WhiteBearSavedSpan("k", listOf(part(12, "aa"))), null)
        assertEquals(listOf("k", "x"), shorter.map { it.id })
        assertEquals("note", shorter.first().note)
        val moved = start.withSpan(WhiteBearSavedSpan("k", listOf(part(13, "bb"), part(14, "d"))), null)
        assertEquals("k", moved.first().id)
        assertEquals(13, moved.first().pageIndex)
        assertEquals("note", moved.first().note)
        assertNull(moved[1].note)
        assertTrue(moved[1].id.startsWith("k~") && moved[1].id != "k~1")
        val same = start.withSpan(WhiteBearSavedSpan("k", listOf(part(12, "aa"), part(13, "bb"))), null)
        assertEquals(listOf("k", "k~1", "x"), same.map { it.id })
        assertTrue(same.all { it.color == PdfHighlightColor.BLUE })
    }

    private val head = "14 JEAN-MANUEL ROUBINEAU"
    private val next = "$head\r\nskupiny historických fenoménů,\r\nkteré se zrodily"

    @Test
    fun `running heads and feet are told from the text`() {
        assertTrue(whiteBearIsRunning("14", emptyList()))
        assertTrue(whiteBearIsRunning("– 14 –", emptyList()))
        assertTrue(whiteBearIsRunning(head, emptyList()))
        assertTrue(whiteBearIsRunning("ZNALA ANTIKA SPORT? 11", emptyList()))
        assertTrue(whiteBearIsRunning("Znala antika sport?", listOf("body", "Znala antlka sport? 13")))
        assertFalse(whiteBearIsRunning("skupiny historických fenoménů", listOf("dvakrát. Mezi zrodem", head)))
        assertFalse(whiteBearIsRunning("v roce 1896", emptyList()))
    }

    @Test
    fun `the head of the next page is left out, unless the end stands in it`() {
        val pages = mapOf(12 to "Sport je\r\ndo úzké\r\n13", 13 to next)
        val body = { page: Int -> whiteBearBody(whiteBearLines(pages.getValue(page)), emptyList()) }
        val end = next.indexOf(" zrodily")
        val ranges = whiteBearSpanRanges(WhiteBearSpanEnds(12, 6, 13, end), body)
        assertEquals("je\r\ndo úzké", pages.getValue(12).substring(ranges.getValue(12).first, ranges.getValue(12).second))
        assertEquals(next.indexOf("skupiny") to end, ranges[13])
        assertEquals(0 to 5, whiteBearSpanRanges(WhiteBearSpanEnds(12, 6, 13, 5), body)[13])
        val chosen = whiteBearSpanRanges(WhiteBearSpanEnds(12, 6, 13, end), body, mapOf(13 to (0 to null)))
        assertEquals(0 to end, chosen[13])
    }

    @Test
    fun `an end dragged past the other changes places with it`() {
        val ends = WhiteBearSpanEnds(12, 10, 12, 20)
        assertEquals(WhiteBearSpanEnds(12, 10, 13, 6) to Handle.END, ends.moved(Handle.END, 13, 5))
        assertEquals(WhiteBearSpanEnds(11, 5, 12, 10) to Handle.START, ends.moved(Handle.END, 11, 5))
        assertEquals(WhiteBearSpanEnds(12, 20, 13, 6) to Handle.END, ends.moved(Handle.START, 13, 5))
    }

    @Test
    fun `lines at the page end can be switched off and on`() {
        val lines = whiteBearLines(next)
        val top = whiteBearTopChoices(lines, 0 to next.length, whole = false)
        assertEquals(listOf(true, true), top.map { it.taken })
        val without = top[0].switched
        assertEquals(next.indexOf("skupiny") to next.length, without)
        val back = whiteBearTopChoices(lines, without, whole = false)[0]
        assertFalse(back.taken)
        assertEquals(0 to next.length, back.switched)

        val page = "Sport je\r\ndo úzké\r\n13"
        val foot = whiteBearBottomChoices(whiteBearLines(page), 3 to page.length, whole = false)
        assertEquals(listOf("do úzké", "13"), foot.map { it.text })
        assertEquals(3 to page.indexOf("\r\n13"), foot[1].switched)
        assertEquals(3 to page.length, whiteBearBottomChoices(whiteBearLines(page), foot[1].switched, whole = false)[1].switched)
    }
}
