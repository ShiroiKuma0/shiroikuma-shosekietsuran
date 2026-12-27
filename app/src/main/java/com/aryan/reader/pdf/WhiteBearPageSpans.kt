package com.aryan.reader.pdf

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.R
import com.aryan.reader.shared.ui.whitebear.Switch
import com.aryan.reader.whitebear.whiteBearNoteColor
import java.util.IdentityHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

// shiroikuma fork: selecting over the end of a page. Every page has its own selection and knows of
// no other; what is here ties them. A handle dragged from one page onto another hands the
// selection over to [WhiteBearPageSpans], which tells each page which of its letters are taken.
// The borders of a saved highlight are moved through it as well: each time a handle is let go the
// highlight takes the new extent and keeps its colour, style, note and comments.

/** A page on the screen, so that a finger over it can be told its letter. */
internal class WhiteBearSpanPage(
    val index: Int,
    val pdfIndex: Int,
    val coordinates: () -> LayoutCoordinates?,
    val toContent: (Offset) -> Offset,
    val width: Int,
    val height: Int,
    val rotation: Int,
)

internal class WhiteBearPageSpans private constructor(private val document: ReaderDocument) {
    class Drag(val page: Int, val handle: Handle)
    class Menu(val page: Int, val text: String)

    /** The saved highlight whose borders are being moved, by its key. */
    var movingId by mutableStateOf<String?>(null)

    /** The highlights that have more than one part. */
    var grouped by mutableStateOf<Set<String>>(emptySet())

    var ends by mutableStateOf<WhiteBearSpanEnds?>(null)
        private set

    /** The letters taken on each page. */
    var ranges by mutableStateOf<Map<Int, Pair<Int, Int>>>(emptyMap())
        private set

    /** The page under the finger, which shows the lens, and the end in hand. */
    var drag by mutableStateOf<Drag?>(null)
        private set
    var edge by mutableStateOf<WhiteBearEdgeText?>(null)
        private set
    var menu by mutableStateOf<Menu?>(null)
    var parts: List<WhiteBearSpanPart> = emptyList()
        private set

    val active: Boolean get() = ends != null

    val saved = MutableSharedFlow<WhiteBearSavedSpan>(extraBufferCapacity = 16)

    val pages = ConcurrentHashMap<Int, WhiteBearSpanPage>()

    /** The pages, each by a token of its own, that show a selection, whose handles may be dragged. */
    val selecting: MutableSet<Any> = ConcurrentHashMap.newKeySet()
    private val texts = ConcurrentHashMap<Int, String>()
    private val bodies = ConcurrentHashMap<Int, Pair<Int, Int>>()
    private var cuts: Map<Int, Pair<Int?, Int?>> = emptyMap()
    private val open = WhiteBearOpenPage(document)

    fun clear() {
        ends = null
        ranges = emptyMap()
        drag = null
        edge = null
        menu = null
        parts = emptyList()
        cuts = emptyMap()
    }

    private fun pdfIndex(page: Int): Int =
        pages[page]?.pdfIndex ?: pages.values.minByOrNull { kotlin.math.abs(it.index - page) }?.let { page + it.pdfIndex - it.index } ?: page

    /** The letters of a page, one for each index of pdfium's. */
    private suspend fun text(pdfIndex: Int): String {
        texts[pdfIndex]?.let { return it }
        if (pdfIndex !in 0 until document.getPageCount()) return ""
        val text = try {
            document.openPage(pdfIndex)?.use { page ->
                page.openTextPage().use { letters ->
                    val count = letters.textPageCountChars()
                    val whole = if (count > 0) letters.textPageGetText(0, count).orEmpty() else ""
                    if (whole.length == count) whole
                    else buildString { for (i in 0 until count) append(letters.textPageGetUnicode(i).toChar()) }
                }
            }.orEmpty()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Timber.e(e, "Failed to read the text of page $pdfIndex")
            return ""
        }
        texts[pdfIndex] = text
        return text
    }

    suspend fun lines(pdfIndex: Int): List<WhiteBearLine> = whiteBearLines(text(pdfIndex))

    private suspend fun body(page: Int): Pair<Int, Int>? {
        val index = pdfIndex(page)
        bodies[index]?.let { return it }
        val around = listOf(index - 2, index - 1, index + 1, index + 2).map { lines(it) }
        return whiteBearBody(lines(index), around)?.also { bodies[index] = it }
    }

    private suspend fun rangesOf(ends: WhiteBearSpanEnds): Map<Int, Pair<Int, Int>> {
        if (ends.startPage == ends.endPage) return whiteBearSpanRanges(ends, { null })
        val body = (ends.startPage..ends.endPage).associateWith { body(it) }
        val last = text(pdfIndex(ends.startPage)).trimEnd().length
        return whiteBearSpanRanges(ends, { body[it] }, cuts) { last }
    }

    /** Takes a highlight of several parts in hand; what was left out at its page ends stays out. */
    suspend fun take(highlight: List<PdfUserHighlight>) {
        val sorted = highlight.sortedBy { it.pageIndex }
        val chosen = sorted.mapIndexed { i, part ->
            part.pageIndex to (part.range.first.takeIf { i > 0 } to part.range.second.takeIf { i < sorted.lastIndex })
        }.toMap()
        val whole = WhiteBearSpanEnds(
            sorted.first().pageIndex, sorted.first().range.first, sorted.last().pageIndex, sorted.last().range.second
        )
        cuts = chosen
        val found = withContext(Dispatchers.IO) { rangesOf(whole) }
        menu = null
        ends = whole
        ranges = found
    }

    private fun pageAt(window: Offset): Pair<WhiteBearSpanPage, Offset>? = pages.values.firstNotNullOfOrNull { page ->
        val at = page.coordinates()?.takeIf { it.isAttached } ?: return@firstNotNullOfOrNull null
        val local = at.windowToLocal(window)
        val inside = local.x in 0f..at.size.width.toFloat() && local.y in 0f..at.size.height.toFloat()
        if (inside && page.width > 0) page to page.toContent(local) else null
    }

    /**
     * The finger is at [at] of the page [from], where it took [handle] of the selection [own]. True
     * where the selection is over pages, and so dealt with here; false leaves it to the page.
     */
    suspend fun dragged(from: Int, handle: Handle, own: Pair<Int, Int>?, at: Offset): Boolean {
        val under = withContext(Dispatchers.Main) {
            pages[from]?.coordinates?.invoke()?.takeIf { it.isAttached }?.let { pageAt(it.localToWindow(at)) }
        }
        if (!active && (under == null || under.first.index == from || own == null)) return false
        val (page, content) = under ?: return true
        val now = ends ?: WhiteBearSpanEnds(from, own!!.first, from, own.second)
        val letter = letterAt(page, content) ?: return true
        val (next, end) = now.moved(drag?.handle ?: handle, page.index, letter)
        if (next == ends && drag?.page == page.index && drag?.handle == end) return true
        val found = rangesOf(next)
        val range = found[page.index]
        val text = text(page.pdfIndex)
        val around = range?.let {
            whiteBearEdgeText(it, text.length, end == Handle.START) { start, length -> text.substring(start, start + length) }
        }
        withContext(Dispatchers.Main) {
            menu = null
            ends = next
            ranges = found
            edge = around
            drag = Drag(page.index, end)
        }
        return true
    }

    private suspend fun letterAt(at: WhiteBearSpanPage, content: Offset): Int? = open.read(at.pdfIndex) { page, letters ->
        val point = page.mapDeviceCoordsToPage(0, 0, at.width, at.height, at.rotation, content.x.toInt(), content.y.toInt())
        val x = point.x.toDouble()
        val y = point.y.toDouble()
        letters.textPageGetCharIndexAtPos(x, y, 10.0, 10.0).takeIf { it >= 0 }
            ?: letters.textPageGetCharIndexAtPos(x, y, page.getPageWidthPoint().toDouble(), 15.0).takeIf { it >= 0 }
    }

    /** At the end of every drag, however it ended. */
    suspend fun closePage() = open.close()

    /** The handle is let go: a highlight in hand takes the extent, a new selection gets its menu. */
    suspend fun finish(from: Int) {
        val last = drag?.page ?: from
        val taken = ranges
        val found = withContext(Dispatchers.IO) {
            taken.toSortedMap().mapNotNull { (page, range) -> part(page, pdfIndex(page), range) }
        }
        parts = found
        drag = null
        val moving = movingId
        if (moving != null) {
            if (found.isNotEmpty()) saved.tryEmit(WhiteBearSavedSpan(moving, found))
        } else {
            menu = Menu(last, whiteBearJoinedText(found.map { it.text }))
        }
    }

    suspend fun part(page: Int, pdfIndex: Int, range: Pair<Int, Int>): WhiteBearSpanPart? = try {
        document.openPage(pdfIndex)?.use { opened ->
            opened.openTextPage().use { letters ->
                val length = range.second - range.first
                val text = whiteBearSelectedText(letters.textPageGetText(range.first, length).orEmpty())
                val bounds = mergePdfRectsIntoLines(
                    letters.textPageGetRectsForRanges(intArrayOf(range.first, length))?.map { it.rect }.orEmpty()
                )
                if (text.isBlank() || bounds.isEmpty()) null else WhiteBearSpanPart(page, range, text, bounds)
            }
        }
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Timber.e(e, "Failed to read a part of a highlight")
        null
    }

    companion object {
        private val all = IdentityHashMap<ReaderDocument, WhiteBearPageSpans>()

        /** The one of a document; its pages and its viewer share it. */
        fun of(document: ReaderDocument): WhiteBearPageSpans = synchronized(all) {
            all[document] ?: WhiteBearPageSpans(document).also { all[document] = it }
        }

        /** Every page on the screen with its document, for [WhiteBearScreenWords]. */
        fun shown(): List<Pair<ReaderDocument, WhiteBearSpanPage>> = synchronized(all) {
            all.values.flatMap { spans -> spans.pages.values.map { spans.document to it } }
        }

        /** Once its viewer is gone, so that the document is not held. */
        fun release(document: ReaderDocument) {
            synchronized(all) { all.remove(document) }
        }
    }
}

/** The middle of the line at the end in hand, for the lens; in the page's content pixels. */
internal fun whiteBearEdgeCenter(handle: Handle, start: Offset?, end: Offset?, lines: List<android.graphics.Rect>): Offset {
    val line = if (handle == Handle.START) lines.firstOrNull() else lines.lastOrNull()
    val at = (if (handle == Handle.START) start else end) ?: Offset.Zero
    return if (line == null) at else Offset(at.x, line.exactCenterY())
}

/** The viewer's side: puts what the pages tell into the list of highlights. */
@Composable
internal fun WhiteBearHighlightSpans(
    document: ReaderDocument?,
    highlights: MutableList<PdfUserHighlight>,
    colorArgb: (PdfHighlightColor) -> Int,
    onCreated: (String) -> Unit,
) {
    val spans = document?.let { WhiteBearPageSpans.of(it) } ?: return
    val argb by rememberUpdatedState(colorArgb)
    val created by rememberUpdatedState(onCreated)
    val grouped = highlights.groupBy { whiteBearHighlightKey(it.id) }.filterValues { it.size > 1 }.keys.toSet()
    SideEffect { if (spans.grouped != grouped) spans.grouped = grouped }
    LaunchedEffect(spans, highlights) {
        spans.saved.collect { saved ->
            val known = highlights.any { whiteBearHighlightKey(it.id) == saved.key }
            val next = highlights.toList().withSpan(saved, argb(saved.color))
            highlights.clear()
            highlights.addAll(next)
            if (!known) created(saved.key)
        }
    }
    LaunchedEffect(spans, spans.movingId) {
        spans.clear()
        val moving = spans.movingId ?: return@LaunchedEffect
        val parts = highlights.whiteBearParts(moving)
        if (parts.size > 1) spans.take(parts)
    }
    DisposableEffect(spans) {
        onDispose {
            spans.movingId = null
            spans.clear()
            WhiteBearPageSpans.release(document)
        }
    }
}

/**
 * In the sheet of a highlight over pages: the lines at each page end it runs over, each with a
 * switch. A line switched off is left out, and with it those between it and the page's edge.
 */
@Composable
internal fun WhiteBearHeaderFooterRows(document: ReaderDocument, parts: List<PdfUserHighlight>, ink: Color) {
    if (parts.size < 2) return
    val spans = WhiteBearPageSpans.of(document)
    val scope = rememberCoroutineScope()
    val pages = parts.map { it.pageIndex }
    val lines by produceState<Map<Int, List<WhiteBearLine>>>(emptyMap(), document, pages) {
        value = withContext(Dispatchers.IO) { pages.associateWith { spans.lines(it) } }
    }
    fun take(part: PdfUserHighlight, range: Pair<Int, Int>) {
        scope.launch {
            val next = parts.mapNotNull {
                if (it.id != part.id) WhiteBearSpanPart(it.pageIndex, it.range, it.text, it.bounds)
                else withContext(Dispatchers.IO) { spans.part(it.pageIndex, it.pageIndex, range) }
            }
            if (next.size == parts.size) spans.saved.tryEmit(WhiteBearSavedSpan(whiteBearHighlightKey(part.id), next))
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(stringResource(R.string.wb_header_footer), color = ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.wb_header_footer_desc), color = whiteBearNoteColor(), style = MaterialTheme.typography.bodySmall)
        parts.forEachIndexed { index, part ->
            val all = lines[part.pageIndex].orEmpty()
            if (index > 0) {
                val top = whiteBearTopChoices(all, part.range, whole = index < parts.lastIndex)
                EdgeTitle(stringResource(R.string.wb_header_of_page, part.pageIndex + 1), top.isNotEmpty())
                top.forEach { EdgeLine(it, ink) { range -> take(part, range) } }
            }
            if (index < parts.lastIndex) {
                val bottom = whiteBearBottomChoices(all, part.range, whole = index > 0)
                EdgeTitle(stringResource(R.string.wb_footer_of_page, part.pageIndex + 1), bottom.isNotEmpty())
                bottom.forEach { EdgeLine(it, ink) { range -> take(part, range) } }
            }
        }
    }
}

/** A line that can be left out: whether it is taken now, and the part's range once switched. */
internal data class WhiteBearEdgeChoice(val text: String, val taken: Boolean, val switched: Pair<Int, Int>)

private const val CHOICES = 3

/** The first lines of a page a highlight comes to from the page before. The last one taken stays. */
internal fun whiteBearTopChoices(lines: List<WhiteBearLine>, range: Pair<Int, Int>, whole: Boolean): List<WhiteBearEdgeChoice> {
    val own = lines.filter { it.start < range.second }
    return own.dropLast(1).take(if (whole) minOf(CHOICES, own.size / 2) else CHOICES).mapIndexed { i, line ->
        val taken = line.end > range.first
        WhiteBearEdgeChoice(line.text, taken, (if (taken) own[i + 1].start else line.start) to range.second)
    }
}

/** The last lines of a page a highlight goes on from to the next. The first one taken stays. */
internal fun whiteBearBottomChoices(lines: List<WhiteBearLine>, range: Pair<Int, Int>, whole: Boolean): List<WhiteBearEdgeChoice> {
    val own = lines.filter { it.end > range.first }
    val shown = own.drop(1).takeLast(if (whole) minOf(CHOICES, own.size / 2) else CHOICES)
    return shown.mapIndexed { i, line ->
        val taken = line.start < range.second
        val before = own[own.size - shown.size + i - 1]
        WhiteBearEdgeChoice(line.text, taken, range.first to (if (taken) before.end else line.end))
    }
}

@Composable
private fun EdgeTitle(text: String, shown: Boolean) {
    if (shown) Text(text, color = whiteBearNoteColor(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
}

@Composable
private fun EdgeLine(choice: WhiteBearEdgeChoice, ink: Color, onSwitch: (Pair<Int, Int>) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onSwitch(choice.switched) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            choice.text, color = if (choice.taken) ink else whiteBearNoteColor(), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(checked = choice.taken, onCheckedChange = { onSwitch(choice.switched) })
    }
}
