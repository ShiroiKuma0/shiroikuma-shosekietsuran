package com.aryan.reader

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import com.aryan.reader.data.RecentFileItem

/*
 * Books with several authors carry them in one author tag, joined by an ampersand:
 * “John Doe & Jane Doe”. The stored tag stays as the file has it; everything that filters by or
 * offers an author goes through the functions here and sees the single names.
 */

/** An ampersand with a space on at least one side, so that a name like “AT&T” stays whole. */
private val AUTHOR_SEPARATOR = Regex("""\s+[&＆]\s*|\s*[&＆]\s+""")

/** The single authors of an author tag, in its order; empty when it names nobody. */
internal fun splitAuthors(tag: String?): List<String> =
    tag.orEmpty()
        .split(AUTHOR_SEPARATOR)
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) }
        .distinct()

/** The authors a book can be filtered by. */
fun RecentFileItem.filterAuthors(): List<String> = splitAuthors(author)

/** Whether the book passes the author filter; null is no filter. */
internal fun RecentFileItem.matchesAuthor(chosen: String?): Boolean =
    chosen == null || chosen in filterAuthors()

/** Every single author of the books, once each, by name. */
internal fun List<RecentFileItem>.distinctAuthors(): List<String> =
    flatMap { it.filterAuthors() }.distinct().sortedBy { it.lowercase() }

/** The author whose name stands at the character [offset] of the author line [line]. */
internal fun authorAt(line: String, authors: List<String>, offset: Int): String? {
    var from = 0
    var hit = authors.firstOrNull()
    for (author in authors) {
        val start = line.indexOf(author, from)
        if (start < 0) continue
        if (start > offset) break
        hit = author
        from = start + author.length
    }
    return hit
}

/** What precedes the author being typed in an author field, its “&” and space included. */
internal fun authorFieldHead(value: String): String {
    val last = AUTHOR_SEPARATOR.findAll(value).lastOrNull() ?: return ""
    return value.substring(0, last.range.last + 1)
}

/** Remembers where the author line was pressed and how it is laid out. */
internal class AuthorLineTap {
    var layout: TextLayoutResult? = null
    var press: Offset = Offset.Zero
}

@Composable
internal fun rememberAuthorLineTap(): AuthorLineTap = remember { AuthorLineTap() }

/**
 * Makes an author line clickable: a tap picks the author whose name was tapped. Long press
 * keeps selecting the book, so the line does not become a hole in the selection gesture.
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.authorLineClickable(
    tap: AuthorLineTap,
    line: String,
    authors: List<String>,
    onAuthorClick: (String) -> Unit,
    onLongClick: () -> Unit,
): Modifier = this
    .pointerInput(tap) {
        awaitEachGesture {
            tap.press = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
        }
    }
    .combinedClickable(
        onClick = {
            val offset = tap.layout?.getOffsetForPosition(tap.press) ?: 0
            authorAt(line, authors, offset)?.let(onAuthorClick)
        },
        onLongClick = onLongClick,
    )

/**
 * The authors of a Kindle file. It has one record per author, or one record with semicolons,
 * and the native parser joins the records by semicolons; all three come out as “A & B”.
 */
internal fun kindleAuthorLine(records: List<String>): String? =
    records.flatMap { it.split(';') }
        .map { it.replace(Regex("\\s+"), " ").trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(" & ")
        .takeIf { it.isNotEmpty() }

/**
 * Collects the authors of an FB2 file while its tags are read. The maker of the file
 * (“document-info”), the authors of the original of a translation (“src-title-info”) and names in
 * the text are not the book's authors. A nickname counts only for an author without a name.
 */
internal class Fb2AuthorCollector {
    private val authors = mutableListOf<String>()
    private val names = mutableListOf<String>()
    private var nickname: String? = null
    private var foreign = 0

    var inAuthor = false
        private set

    fun start(tag: String) {
        when (tag) {
            in FOREIGN_SECTIONS -> foreign++
            "author" -> if (foreign == 0) {
                inAuthor = true
                names.clear()
                nickname = null
            }
        }
    }

    /** The text of a name tag. */
    fun part(tag: String, text: String?) {
        val value = text?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (!inAuthor) return
        if (tag == "nickname") nickname = value else names += value
    }

    fun end(tag: String) {
        when (tag) {
            in FOREIGN_SECTIONS -> foreign--
            "author" -> if (inAuthor) {
                val name = names.joinToString(" ").ifEmpty { nickname.orEmpty() }
                if (name.isNotEmpty()) authors += name.replace(Regex("\\s+"), " ")
                inAuthor = false
            }
        }
    }

    fun line(): String? = authors.distinct().joinToString(" & ").takeIf { it.isNotEmpty() }

    private companion object {
        val FOREIGN_SECTIONS = setOf("document-info", "src-title-info", "body")
    }
}
