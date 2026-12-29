package com.aryan.reader.whitebear

import com.aryan.reader.paginatedreader.CssStyle
import com.aryan.reader.paginatedreader.EpubChapterTextIndex
import com.aryan.reader.paginatedreader.SemanticBlock
import com.aryan.reader.paginatedreader.SemanticParagraph
import com.aryan.reader.paginatedreader.whiteBearChapterTextBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** shiroikuma fork: the passage of "add_highlight" found in a chapter (WhiteBearAddHighlight.kt). */
class WhiteBearAddHighlightTest {

    private val first = "It was the best of times, it was the worst of times."
    private val second = "There were a king with a large jaw and a queen with a plain face."
    private val third = "It was the best of times, said the example of a sentence again."

    private fun chapter(): WhiteBearAddHighlight.Chapter {
        val blocks: List<SemanticBlock> = listOf(first, second, third).mapIndexed { i, text ->
            // As the parser gives them: each element counts its letters from its own start.
            SemanticParagraph(text, emptyList(), CssStyle(), null, "/4/${(i + 1) * 2}", 0, i)
        }
        return WhiteBearAddHighlight.Chapter(3, whiteBearChapterTextBlocks(blocks), EpubChapterTextIndex.of(3, blocks)!!)
    }

    private fun link(block: Int? = null, offset: Int? = null, cfi: String? = null) =
        WhiteBearOpenLink.Link("book", "EPUB", null, null, 3, cfi, block, offset, null, null, null)

    private fun wanted(note: String? = null) = WhiteBearAddHighlight.Wanted(null, null, WhiteBearAddHighlight.colour("#40C4FF"), note)

    @Test
    fun `a passage of one paragraph is a highlight of its letters`() {
        val chapter = chapter()
        // Put together from the words of a screen: a word divided at the end of a line.
        val made = WhiteBearAddHighlight.highlight(chapter, link(block = 1), "a king with a large jaw and a que- en", wanted("mine"))!!
        val start = first.length + 1 + second.indexOf("a king")
        val end = first.length + 1 + second.indexOf("queen") + "queen".length
        assertEquals(3, made.chapterIndex)
        assertEquals("a king with a large jaw and a queen", made.text)
        assertEquals(start, made.locator.startOffset)
        assertEquals(end, made.locator.endOffset)
        assertEquals(1, made.locator.blockIndex)
        assertEquals("/4/4:${second.indexOf("a king")}", made.cfi)
        assertEquals("mine", made.note)
        assertEquals(0xFF40C4FF.toInt(), made.colorArgb)
        // The reader places it by what was stored, without looking for its words.
        val placed = chapter.index.anchorFor(made)!!
        assertEquals(start, placed.absoluteStart)
        assertEquals(end, placed.absoluteEnd)
    }

    @Test
    fun `a passage over two paragraphs names both`() {
        val chapter = chapter()
        val made = WhiteBearAddHighlight.highlight(chapter, link(), "the worst of times. There were a king", wanted())!!
        assertEquals(first.indexOf("the worst"), made.locator.startOffset)
        assertEquals(first.length + 1 + "There were a king".length, made.locator.endOffset)
        assertEquals("/4/2:${first.indexOf("the worst")}|/4/4:${"There were a king".length}", made.cfi)
        assertNull(made.note)
    }

    @Test
    fun `of two equal passages the one at the place of the link is taken`() {
        val chapter = chapter()
        val passage = "It was the best of times"
        assertEquals(0, WhiteBearAddHighlight.highlight(chapter, link(), passage, wanted())!!.locator.startOffset)
        assertEquals(0, WhiteBearAddHighlight.highlight(chapter, link(block = 0, offset = 0), passage, wanted())!!.locator.startOffset)
        val later = first.length + 1 + second.length + 1
        assertEquals(later, WhiteBearAddHighlight.highlight(chapter, link(block = 2, offset = 0), passage, wanted())!!.locator.startOffset)
        assertEquals(later, WhiteBearAddHighlight.highlight(chapter, link(cfi = "/4/6:0"), passage, wanted())!!.locator.startOffset)
    }

    @Test
    fun `the same passage is the same highlight, and one that is not there is none`() {
        val chapter = chapter()
        val one = WhiteBearAddHighlight.highlight(chapter, link(), "a queen with a plain face", wanted("first"))
        val again = WhiteBearAddHighlight.highlight(chapter, link(block = 1), "a queen  with a plain face", wanted())
        assertNotNull(one)
        assertEquals(one!!.id, again!!.id)
        assertTrue(one.locator.sameLocation(again.locator))
        assertNull(WhiteBearAddHighlight.highlight(chapter, link(), "a queen with a plain hat", wanted()))
    }

    @Test
    fun `a colour is taken as six hexadecimal digits, the marker's yellow else`() {
        assertEquals(0xFF40C4FF.toInt(), WhiteBearAddHighlight.colour("#40c4ff"))
        assertEquals(0xFFFFF000.toInt(), WhiteBearAddHighlight.colour(null))
        assertEquals(0xFFFFF000.toInt(), WhiteBearAddHighlight.colour("yellow"))
    }

    @Test
    fun `a passage over the end of a page is its two pieces`() {
        val page = "RUNNING HEAD\r\nthe end of the page holds the first words of a sen\uFFFE\r\n12"
        val next = "RUNNING HEAD\r\ntence that goes on overleaf. And more.\r\n13"
        val passage = "the first words of a sentence that goes on overleaf."
        val here = whiteBearQuoteFound(page, passage, byLines = true)
        val there = whiteBearQuoteFound(next, passage, byLines = true)
        assertTrue(here.whole.isEmpty())
        assertEquals("the first words of a sen", page.substring(here.head!!.first, here.head!!.last + 1))
        assertNull(here.tail)
        assertEquals("tence that goes on overleaf.", next.substring(there.tail!!.first, there.tail!!.last + 1))
        assertEquals(
            whiteBearQuoteLetters(passage),
            whiteBearQuoteLetters(page.substring(here.head!!.first, here.head!!.last + 1)) +
                whiteBearQuoteLetters(next.substring(there.tail!!.first, there.tail!!.last + 1)),
        )
    }

    @Test
    fun `the language a book states is a tag, or nothing`() {
        assertEquals("en", whiteBearLanguageTag("en"))
        assertEquals("en-US", whiteBearLanguageTag("en_us"))
        assertEquals("cs", whiteBearLanguageTag(" cze "))
        assertEquals("ja", whiteBearLanguageTag("JPN"))
        assertEquals("de-AT", whiteBearLanguageTag("de-at"))
        assertNull(whiteBearLanguageTag(null))
        assertNull(whiteBearLanguageTag(""))
        assertNull(whiteBearLanguageTag("und"))
        assertNull(whiteBearLanguageTag("English"))
    }
}
