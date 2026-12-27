package com.aryan.reader.pdf

import android.graphics.RectF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** shiroikuma fork: the words of a PDF page for "screen_state" (WhiteBearScreenWords.kt). */
@RunWith(RobolectricTestRunner::class)
class WhiteBearScreenWordsTest {

    /** Page space: the origin at the bottom left. Letters 10 wide and 12 high, lines 20 apart. */
    private fun letter(column: Int, line: Int) =
        RectF(column * 10f, 700f - line * 20f, column * 10f + 9f, 688f - line * 20f)

    /** The boxes of [lines], one line under the other, a line break between them. */
    private fun page(vararg lines: String): Pair<String, Array<RectF?>> {
        val text = StringBuilder()
        val boxes = ArrayList<RectF?>()
        lines.forEachIndexed { line, content ->
            content.forEachIndexed { column, c ->
                text.append(c)
                boxes += if (whiteBearIsGap(c)) null else letter(column, line)
            }
            if (line < lines.lastIndex) {
                text.append("\r\n")
                boxes += null
                boxes += null
            }
        }
        return text.toString() to boxes.toTypedArray()
    }

    @Test
    fun `words are cut at spaces and each has the box of its letters`() {
        val (text, boxes) = page("The quick fox")
        val runs = whiteBearWordRuns(text, boxes)
        assertEquals(listOf("The", "quick", "fox"), runs.map { it.text })
        assertEquals(RectF(40f, 700f, 89f, 688f), runs[1].box)
    }

    @Test
    fun `a word over two lines gives two entries and the first keeps its hyphen`() {
        val (text, boxes) = page("a hyphen-", "ated word")
        val runs = whiteBearWordRuns(text, boxes)
        assertEquals(listOf("a", "hyphen-", "ated", "word"), runs.map { it.text })
        assertFalse(whiteBearSameLine(runs[1].box, runs[2].box))
    }

    @Test
    fun `the engine's mark for a hyphen at a line end becomes a hyphen`() {
        val (text, boxes) = page("a hyphen\u0002", "ated word")
        assertEquals(listOf("a", "hyphen-", "ated", "word"), whiteBearWordRuns(text, boxes).map { it.text })
    }

    @Test
    fun `a word that runs into the next line without a break is still cut there`() {
        val text = "abcd"
        val boxes = arrayOf<RectF?>(letter(30, 0), letter(31, 0), letter(0, 1), letter(1, 1))
        assertEquals(listOf("ab", "cd"), whiteBearWordRuns(text, boxes).map { it.text })
    }

    @Test
    fun `text without spaces is cut into parts that together are the whole`() {
        val word = "吾輩は猫である。"
        val parts = whiteBearWordParts(word)
        assertEquals(word, parts.joinToString("") { word.substring(it.first, it.last + 1) })
        // The full stop stands with the word before it, never alone.
        assertTrue(parts.none { word.substring(it.first, it.last + 1) == "。" })
        assertEquals(listOf(0..4), whiteBearWordParts("hello"))
    }

    @Test
    fun `upright lines are told from lines that run across`() {
        val across = arrayOf<RectF?>(letter(0, 0), letter(1, 0), letter(2, 0), null, letter(0, 1), letter(1, 1))
        assertFalse(whiteBearIsUpright(across))
        // One column: every letter under the one before it.
        val down = arrayOf<RectF?>(letter(5, 0), letter(5, 1), letter(5, 2), letter(5, 3))
        assertTrue(whiteBearIsUpright(down))
        assertTrue(whiteBearSameLine(down[0]!!, down[1]!!))
    }

    @Test
    fun `a paragraph begins after a wide gap or with an indent, not at an ordinary line`() {
        fun run(column: Int, line: Int) = WhiteBearWordRun("x", letter(column, line))
        // The next line, begun where the line before began.
        assertFalse(whiteBearNewBlock(run(8, 0), run(0, 1), lineStart = 0f, upright = false))
        // An empty line between them.
        assertTrue(whiteBearNewBlock(run(8, 0), run(0, 2), lineStart = 0f, upright = false))
        // The first line of a paragraph, indented by two letters.
        assertTrue(whiteBearNewBlock(run(8, 0), run(2, 1), lineStart = 0f, upright = false))
        // The line after an indented first line goes back out: the same paragraph.
        assertFalse(whiteBearNewBlock(run(8, 0), run(0, 1), lineStart = 20f, upright = false))
        // The top of the next column.
        assertTrue(whiteBearNewBlock(run(8, 30), run(40, 0), lineStart = 0f, upright = false))
    }
}
