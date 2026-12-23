package com.aryan.reader

import com.aryan.reader.data.RecentFileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteBearAuthorsTest {
    private fun book(id: String, author: String?) = RecentFileItem(
        bookId = id, uriString = null, type = FileType.EPUB, displayName = id, timestamp = 0L, author = author,
    )

    @Test
    fun `an ampersand separates authors`() {
        assertEquals(listOf("John Doe", "Jane Doe"), splitAuthors(" John Doe & Jane Doe "))
        assertEquals(listOf("A", "B", "C"), splitAuthors("A & B& C"))
        assertEquals(listOf("AT&T"), splitAuthors("AT&T"))
        assertEquals(listOf("Doe, John"), splitAuthors("Doe, John"))
        assertEquals(listOf("Jane Doe"), splitAuthors("Unknown & Jane Doe &"))
        assertEquals(emptyList<String>(), splitAuthors("Unknown"))
        assertEquals(emptyList<String>(), splitAuthors(null))
    }

    @Test
    fun `the menu lists single authors and each finds the shared book`() {
        val shared = book("shared", "John Doe & Jane Doe")
        val books = listOf(shared, book("own", "Jane Doe"), book("none", null))
        assertEquals(listOf("Jane Doe", "John Doe"), books.distinctAuthors())
        assertEquals(listOf("shared", "own"), books.filter { it.matchesAuthor("Jane Doe") }.map { it.bookId })
        assertTrue(shared.matchesAuthor("John Doe"))
        assertFalse(shared.matchesAuthor("John Doe & Jane Doe"))
        assertEquals(3, books.count { it.matchesAuthor(null) })
    }

    @Test
    fun `a tap picks the name under it`() {
        val line = "John Doe & Jane Doe"
        val authors = splitAuthors(line)
        assertEquals("John Doe", authorAt(line, authors, 0))
        assertEquals("John Doe", authorAt(line, authors, 7))
        assertEquals("Jane Doe", authorAt(line, authors, 11))
        assertEquals("Jane Doe", authorAt(line, authors, line.length))
    }

    @Test
    fun `only what an earlier build read is completed`() {
        val all = "John Doe & Jane Doe"
        val earlier = listOf("John Doe", "John Doe; Jane Doe")
        fun completed(stored: String, original: String? = stored) =
            WhiteBearAuthorBackfill.completedAuthor(stored, original, earlier, all)
        assertEquals(all, completed("John  Doe"))
        assertEquals(all, completed("John Doe", original = null))
        assertEquals(all, completed("John Doe; Jane Doe", original = "John Doe"))
        assertEquals(null, completed("Edited"))
        assertEquals(null, completed("John Doe", original = "Somebody else"))
        assertEquals(null, completed(all))
    }

    @Test
    fun `kindle authors come in several forms`() {
        assertEquals("John Doe & Jane Doe", kindleAuthorLine(listOf("John Doe", "Jane Doe", "John Doe")))
        assertEquals("Doe, John & Doe, Jane", kindleAuthorLine(listOf("Doe, John; Doe, Jane")))
        assertEquals(null, kindleAuthorLine(listOf(" ; ")))
    }

    @Test
    fun `the author field completes the last name`() {
        assertEquals("", authorFieldHead("Ja"))
        assertEquals("John Doe & ", authorFieldHead("John Doe & Ja"))
    }
}
