package com.aryan.reader.pdf

import android.graphics.RectF
import java.util.UUID
import kotlin.math.abs

// shiroikuma fork: a highlight that runs over the end of a page. It is kept as one ordinary
// highlight per page, so that storing, syncing and writing into the PDF stay as they are; the
// parts are tied by their ids: the first has a plain id, every other that id, a “~” and its own.
// Note and comments are on the first part. To the reader they are one highlight.

private const val PART = '~'

/** What the parts of one highlight share. */
internal fun whiteBearHighlightKey(id: String): String = id.substringBefore(PART)

/** The part of a highlight on one page; bounds in the page's own units. */
internal data class WhiteBearSpanPart(val page: Int, val range: Pair<Int, Int>, val text: String, val bounds: List<RectF>)

/** The highlight [key] takes these parts; a [key] that is not there yet is a new highlight. */
internal class WhiteBearSavedSpan(
    val key: String,
    val parts: List<WhiteBearSpanPart>,
    val color: PdfHighlightColor = PdfHighlightColor.YELLOW,
    val style: com.aryan.reader.shared.HighlightStyle = com.aryan.reader.shared.HighlightStyle.BACKGROUND,
)

/** Text of a selection as it is kept: without pdfium's mark of a word divided at a line's end. */
internal fun whiteBearSelectedText(text: String): String =
    text.trimEnd().let { if (it.endsWith('\uFFFE') || it.endsWith('\u0002')) it.dropLast(1) + "-" else text }
        .replace("\uFFFE", "").replace("\u0002", "")

/** The texts of the parts as one; a word divided at the end of a page is put together. */
internal fun whiteBearJoinedText(texts: List<String>): String = texts.map { it.trim() }.filter { it.isNotEmpty() }
    .fold("") { all, next ->
        when {
            all.isEmpty() -> next
            all.length > 1 && all.last() == '-' && all[all.length - 2].isLetter() && next.first().isLowerCase() ->
                all.dropLast(1) + next
            else -> "$all $next"
        }
    }

/** The parts of the highlight that [id] belongs to, by page. */
internal fun List<PdfUserHighlight>.whiteBearParts(id: String): List<PdfUserHighlight> =
    filter { whiteBearHighlightKey(it.id) == whiteBearHighlightKey(id) }.sortedBy { it.pageIndex }

/** One entry per highlight, with the whole of its text; it is the part that carries the note. */
internal fun List<PdfUserHighlight>.whiteBearWhole(): List<PdfUserHighlight> =
    groupBy { whiteBearHighlightKey(it.id) }.values.map { parts ->
        val sorted = parts.sortedBy { it.pageIndex }
        val head = parts.firstOrNull { PART !in it.id } ?: sorted.first()
        head.copy(pageIndex = sorted.first().pageIndex, text = whiteBearJoinedText(sorted.map { whiteBearSelectedText(it.text) }))
    }

/** The list with [saved] in it: a known highlight keeps all but its extent. */
internal fun List<PdfUserHighlight>.withSpan(saved: WhiteBearSavedSpan, colorArgb: Int?): List<PdfUserHighlight> {
    if (saved.parts.isEmpty()) return this
    val old = whiteBearParts(saved.key)
    val head = old.firstOrNull { it.id == saved.key } ?: old.firstOrNull()
    val base = head ?: PdfUserHighlight(
        id = saved.key, pageIndex = 0, bounds = emptyList(), color = saved.color, colorArgb = colorArgb,
        text = "", range = 0 to 0, style = saved.style
    )
    val free = old.filter { it.id != saved.key }.associateBy { it.pageIndex }
    val parts = saved.parts.sortedBy { it.page }.mapIndexed { index, part ->
        base.copy(
            // An id once removed is remembered as deleted, so a new part never takes an old one.
            id = if (index == 0) saved.key else free[part.page]?.id ?: "${saved.key}$PART${UUID.randomUUID().toString().take(8)}",
            pageIndex = part.page, range = part.range, text = part.text, bounds = part.bounds,
            note = if (index == 0) base.note else null,
            comments = if (index == 0) base.comments else emptyList()
        )
    }
    val at = indexOfFirst { whiteBearHighlightKey(it.id) == saved.key }.let { if (it < 0) size else it }
    val rest = filter { whiteBearHighlightKey(it.id) != saved.key }
    return rest.take(at) + parts + rest.drop(at)
}

/**
 * Where the letters of [highlight] stand on its page: its stored range if its text is there, else
 * the nearest place where the text is; null where the page does not carry it, as in a picture
 * whose letters were only recognised.
 */
internal suspend fun whiteBearHighlightRange(highlight: PdfUserHighlight, textPage: ReaderTextPage): Pair<Int, Int>? {
    val wanted = whiteBearSelectedText(highlight.text)
    val count = textPage.textPageCountChars()
    val (start, end) = highlight.range
    if (start >= 0 && end in (start + 1)..count) {
        val there = textPage.textPageGetText(start, end - start)
        if (there != null && whiteBearSelectedText(there) == wanted) return highlight.range
    }
    if (count <= 0 || highlight.text.isEmpty()) return null
    val page = textPage.textPageGetText(0, count) ?: return null
    return generateSequence(page.indexOf(highlight.text)) { page.indexOf(highlight.text, it + 1) }
        .takeWhile { it >= 0 }
        .minByOrNull { abs(it - start) }
        ?.let { it to it + highlight.text.length }
}

// The lines of a page, and which of them are a running head or foot.

/** A line of a page: its place among the page's letters (the end exclusive) and its text. */
internal data class WhiteBearLine(val start: Int, val end: Int, val text: String)

/** The lines that carry anything; pdfium's mark of a divided word ends a line as a break does. */
internal fun whiteBearLines(page: String): List<WhiteBearLine> {
    val lines = mutableListOf<WhiteBearLine>()
    var from = 0
    fun close(to: Int) {
        val text = page.substring(from, to)
        val lead = text.length - text.trimStart().length
        val trail = text.length - text.trimEnd().length
        if (text.isNotBlank()) lines += WhiteBearLine(from + lead, to - trail, whiteBearOneLine(text).trim())
    }
    page.forEachIndexed { i, c ->
        when (c) {
            '\r', '\n' -> { close(i); from = i + 1 }
            '\uFFFE', '\u0002' -> { close(i + 1); from = i + 1 }
            else -> Unit
        }
    }
    close(page.length)
    return lines
}

private fun letters(line: String) = whiteBearLetters.replace(line, "").lowercase()
private val whiteBearLetters = Regex("[^\\p{L}]+")
private val whiteBearNumberAtEdge = Regex("^\\W*\\d{1,4}\\b|\\b\\d{1,4}\\W*$")

/** From 0, nothing alike, to 1, the same. */
private fun likeness(a: String, b: String): Float {
    if (a.isEmpty() || b.isEmpty()) return 0f
    var row = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val next = IntArray(b.length + 1)
        next[0] = i
        for (j in 1..b.length) {
            next[j] = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        }
        row = next
    }
    return 1f - row[b.length].toFloat() / maxOf(a.length, b.length)
}

/**
 * Whether [line], at the edge of a page, is a running head or foot: a page number alone; what
 * [others], the same edge of the pages around, say too; or a number beside capitals.
 */
internal fun whiteBearIsRunning(line: String, others: List<String>): Boolean {
    val own = letters(line)
    if (own.isEmpty()) return line.any { it.isDigit() } && line.length <= 12
    if (own.length >= 3 && own.length <= 90 && others.any { likeness(own, letters(it)) >= 0.8f }) return true
    val all = line.filter { it.isLetter() }
    return own.length in 3..90 && whiteBearNumberAtEdge.containsMatchIn(line) &&
        all.count { it.isUpperCase() } >= all.length * 0.8f
}

private const val EDGE_LINES = 2

/** The letters of a page between its running head and foot; [around] are the lines of the pages near it. */
internal fun whiteBearBody(lines: List<WhiteBearLine>, around: List<List<WhiteBearLine>>): Pair<Int, Int>? {
    if (lines.isEmpty()) return null
    var first = 0
    while (first < EDGE_LINES && first < lines.lastIndex &&
        whiteBearIsRunning(lines[first].text, around.flatMap { it.take(EDGE_LINES) }.map { it.text })
    ) first++
    var last = lines.lastIndex
    while (lines.lastIndex - last < EDGE_LINES && last > first &&
        whiteBearIsRunning(lines[last].text, around.flatMap { it.takeLast(EDGE_LINES) }.map { it.text })
    ) last--
    return lines[first].start to lines[last].end
}

/** The two ends of a selection over pages, each the page and the letter; the end is exclusive. */
internal data class WhiteBearSpanEnds(val startPage: Int, val start: Int, val endPage: Int, val end: Int) {
    /** One end moved onto the letter [letter] of [page]; past the other end they change places. */
    fun moved(handle: Handle, page: Int, letter: Int): Pair<WhiteBearSpanEnds, Handle> {
        fun before(p: Int, c: Int) = page < p || (page == p && letter < c)
        return if (handle == Handle.START) {
            if (before(endPage, end)) copy(startPage = page, start = letter) to Handle.START
            else WhiteBearSpanEnds(endPage, end, page, letter + 1) to Handle.END
        } else {
            if (!before(startPage, start)) copy(endPage = page, end = letter + 1) to Handle.END
            else WhiteBearSpanEnds(page, letter, startPage, start) to Handle.START
        }
    }
}

/**
 * The letters taken on each page of [ends]. Where it runs on over a page's edge, it leaves out the
 * running head or foot there: up to [cuts], what was chosen for that page, else up to [body]. An
 * end that itself stands in the head or foot takes it in.
 */
internal fun whiteBearSpanRanges(
    ends: WhiteBearSpanEnds,
    body: (page: Int) -> Pair<Int, Int>?,
    cuts: Map<Int, Pair<Int?, Int?>> = emptyMap(),
    pageEnd: (page: Int) -> Int = { Int.MAX_VALUE },
): Map<Int, Pair<Int, Int>> {
    if (ends.startPage == ends.endPage) {
        return if (ends.end > ends.start) mapOf(ends.startPage to (ends.start to ends.end)) else emptyMap()
    }
    return (ends.startPage..ends.endPage).mapNotNull { page ->
        val (top, bottom) = body(page) ?: return@mapNotNull null
        val from = cuts[page]?.first ?: top
        val to = cuts[page]?.second ?: bottom
        val range = when (page) {
            ends.startPage -> ends.start to (if (to > ends.start) to else pageEnd(page))
            ends.endPage -> (if (from < ends.end) from else 0) to ends.end
            else -> from to to
        }
        if (range.second > range.first) page to range else null
    }.toMap()
}
