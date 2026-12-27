package com.aryan.reader.whitebear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteBearQuoteMarkTest {

    private fun marked(text: String, quote: String, byLines: Boolean = false): List<String> =
        whiteBearQuoteRanges(text, quote, byLines).map { text.substring(it.first, it.last + 1) }

    @Test
    fun theWholeSentenceIsMarkedOverTheEndOfALine() {
        val page = "second feature: redundancy. Like most human beings,\r\nMarcus runs into the same problems over and over again. Fi"
        assertEquals(
            listOf("Like most human beings,\r\nMarcus runs into the same problems over and over again."),
            marked(page, "Like most human beings, Marcus runs into the same problems over and over again.", byLines = true),
        )
    }

    @Test
    fun aWordDividedAtTheEndOfALineIsFound() {
        assertEquals(listOf("an exam-\r\nple of it"), marked("This is an exam-\r\nple of it.", "an exam- ple of it"))
        assertEquals(listOf("an exam\u0002ple of it"), marked("This is an exam\u0002ple of it.", "an example of it"))
        assertEquals(listOf("an example of it"), marked("This is an example of it.", "an exam- ple of it"))
    }

    @Test
    fun capitalsAndGapsMakeNoDifference() {
        assertEquals(listOf("Often,\u00A0we’re  left"), marked("x Often,\u00A0we’re  left y", "often, we’re left"))
        assertEquals(listOf("吾輩は猫である。"), marked("序 吾輩は猫である。名前は", "吾輩 は 猫 で ある 。"))
    }

    @Test
    fun everyPlaceOfTheWholeQuoteIsGiven() {
        assertEquals(listOf("know thyself", "Know thyself"), marked("To know thyself. Know thyself!", "know thyself"))
    }

    @Test
    fun aParagraphThatGoesOnOverleafIsMarkedInBothParts() {
        val quote = "Often, we’re left knowing less about life than we believed we knew at the beginning."
        assertEquals(
            listOf("Often, we’re left knowing less about"),
            marked("deepest beliefs to cross-examination. Often, we’re left knowing less about", quote),
        )
        assertEquals(
            listOf("life than we believed we knew at the beginning."),
            marked("life than we believed we knew at the beginning. Greek philosophy", quote),
        )
        // A paragraph that only holds the beginning somewhere in its middle is not one of its parts.
        assertTrue(marked("Often, we’re left knowing less about nothing at all.", quote).isEmpty())
    }

    @Test
    fun aParagraphInsideTheQuoteIsMarkedWhole() {
        assertEquals(listOf("the second paragraph"), marked("the second paragraph", "ends the first. The second paragraph And the third begins"))
        assertTrue(marked("second", "ends the first. The second paragraph").isEmpty())
    }

    @Test
    fun aPageOfAPdfHasAHeaderAndAFooterRoundThePieces() {
        val quote = "Like most human beings, Marcus runs into the same problems over and over again."
        val first = "Books That Matter\r\nwhich also explains redundancy. Like most human beings,\r\n6"
        val second = "Lecture 1\r\nMarcus runs into the same problems over and over again. First,\r\n7"
        assertEquals(listOf("Like most human beings,"), marked(first, quote, byLines = true))
        assertEquals(listOf("Marcus runs into the same problems over and over again."), marked(second, quote, byLines = true))
        // Not at the end of a line: the sentence does not go on from there.
        assertTrue(marked("Like most human beings, he slept.\r\n6", quote, byLines = true).isEmpty())
    }

    @Test
    fun aShortOrMissingQuoteMarksNothing() {
        assertTrue(marked("anything at all", "-").isEmpty())
        assertTrue(marked("", "anything").isEmpty())
        assertTrue(marked("anything at all", "something else").isEmpty())
    }

    @Test
    fun aQueryThatIsAQuoteIsToldFromASearch() {
        assertEquals("the quote", whiteBearMarkedQuote(WhiteBearQuoteMark.SIGN + "the quote"))
        assertNull(whiteBearMarkedQuote("the quote"))
        assertNull(whiteBearMarkedQuote(""))
    }
}
