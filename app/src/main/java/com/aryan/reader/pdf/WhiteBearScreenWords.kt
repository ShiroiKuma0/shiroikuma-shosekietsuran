package com.aryan.reader.pdf

import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import com.aryan.reader.whitebear.WhiteBearScreenState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.min

/**
 * shiroikuma fork: the words of the PDF pages on the screen, each with its place in screen pixels —
 * what "screen_state" of the automation door answers for a PDF (see [WhiteBearScreenState]).
 *
 * The pages on the screen are those [WhiteBearPageSpans] already knows, so nothing is added to the
 * page composable. A page's words are read once and kept as fractions of the page, so that a later
 * call only has to put them where the page stands now. Once the door has been asked in this run of
 * the app, the pages that come to the screen are read ahead as soon as they rest, behind the
 * engine's own work, so that the answer does not have to wait for the reading.
 */
internal object WhiteBearScreenWords {

    /** A page on the screen: where its content stands, and what of it can be seen. */
    class Place(
        val document: ReaderDocument,
        val index: Int,
        val pdfIndex: Int,
        val rotation: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val seen: Rect,
    ) {
        /** How much of the screen the page takes, to tell the page that is being read. */
        val seenArea: Float
            get() = (min(right, seen.right) - max(left, seen.left)).coerceAtLeast(0f) *
                (min(bottom, seen.bottom) - max(top, seen.top)).coerceAtLeast(0f)
    }

    /** [pages]: for each paragraph number of [words], the page it stands on, counted from 0. */
    class Found(
        val words: List<WhiteBearScreenState.Word>,
        val textLayer: Boolean,
        val page: Int?,
        val pages: Map<Int, Int>,
    )

    /** A word in fractions of its page's content, from its top left. */
    private class PageWord(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float, val block: Int)

    private val read = WeakHashMap<ReaderDocument, LinkedHashMap<Int, List<PageWord>>>()
    private const val KEPT_PAGES = 12

    /** The length, in page units, of the two sides from which the way to the shown page is taken. */
    private const val SPAN = 1000f

    /** The size the page is mapped to for the fractions; large, so that nothing is lost to whole pixels. */
    private const val UNIT = 1 shl 16

    /** How long the pages have to stand before they are read ahead. */
    private const val REST_MS = 500L

    private val ahead = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resting: Job? = null

    /** Whether the door has been asked in this run; nothing is read ahead for one who never asks. */
    @Volatile
    private var asked = false

    /**
     * A page came to the screen. Once the pages have stood for a moment their words are read, in
     * the background and behind what the reader itself wants of the engine; a page that comes
     * before that starts the wait again, so that nothing is read while the pages move.
     */
    fun pageCame() {
        if (!asked) return
        synchronized(this) {
            resting?.cancel()
            resting = ahead.launch {
                delay(REST_MS)
                for ((document, page) in WhiteBearPageSpans.shown()) {
                    ensureActive()
                    pageWords(document, page.pdfIndex, page.rotation, background = true)
                }
            }
        }
    }

    /** On the main thread: the pages on the screen, in the order of the book. */
    fun places(): List<Place> = WhiteBearPageSpans.shown().mapNotNull { (document, page) ->
        val at = page.coordinates()?.takeIf { it.isAttached } ?: return@mapNotNull null
        if (page.width <= 0 || page.height <= 0) return@mapNotNull null
        val seen = at.boundsInWindow()
        if (seen.width <= 0f || seen.height <= 0f) return@mapNotNull null
        // The page gives the way from itself to its content only; it is a scale and a shift, so
        // two points give the way back.
        val origin = page.toContent(Offset.Zero)
        val far = page.toContent(Offset(1000f, 1000f))
        val scaleX = (far.x - origin.x) / 1000f
        val scaleY = (far.y - origin.y) / 1000f
        if (!(scaleX > 0f) || !(scaleY > 0f)) return@mapNotNull null
        fun onScreen(content: Offset) =
            at.localToScreen(Offset((content.x - origin.x) / scaleX, (content.y - origin.y) / scaleY))
        val topLeft = onScreen(Offset.Zero)
        val bottomRight = onScreen(Offset(page.width.toFloat(), page.height.toFloat()))
        val window = at.localToScreen(Offset.Zero) - at.localToWindow(Offset.Zero)
        Place(
            document, page.index, page.pdfIndex, page.rotation,
            topLeft.x, topLeft.y, bottomRight.x, bottomRight.y, seen.translate(window)
        )
    }.sortedBy { it.index }

    /** The words of [places] that can be seen at least in part. */
    suspend fun words(places: List<Place>): Found {
        asked = true
        val out = ArrayList<WhiteBearScreenState.Word>()
        val pages = HashMap<Int, Int>()
        var textLayer = false
        var blocks = 0
        for (place in places) {
            val words = pageWords(place.document, place.pdfIndex, place.rotation, background = false)
            if (words.isNotEmpty()) textLayer = true
            val width = place.right - place.left
            val height = place.bottom - place.top
            var last = -1
            for (word in words) {
                val left = place.left + word.left * width
                val top = place.top + word.top * height
                val right = place.left + word.right * width
                val bottom = place.top + word.bottom * height
                last = max(last, word.block)
                val seen = place.seen
                if (right <= seen.left || left >= seen.right || bottom <= seen.top || top >= seen.bottom) continue
                out += WhiteBearScreenState.Word(word.text, left, top, right, bottom, blocks + word.block)
                pages[blocks + word.block] = place.index
            }
            blocks += last + 1
        }
        return Found(out, textLayer, places.maxByOrNull { it.seenArea }?.index, pages)
    }

    private suspend fun pageWords(document: ReaderDocument, pdfIndex: Int, rotation: Int, background: Boolean): List<PageWord> {
        val key = pdfIndex * 4 + ((rotation / 90) and 3)
        synchronized(read) { read[document]?.get(key) }?.let { return it }
        if (background) PdfiumEngineProvider.awaitBackgroundPdfiumTurn()
        val words = try {
            // The page is closed outside the engine's lock: closing takes that lock by itself.
            document.openPage(pdfIndex)?.use { page ->
                page.openTextPage().use { letters ->
                    PdfiumEngineProvider.withPdfium { readWords(page, letters, rotation) }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Timber.e(e, "Failed to read the words of page $pdfIndex")
            null
        } ?: return emptyList()
        synchronized(read) {
            val pages = read.getOrPut(document) { LinkedHashMap() }
            pages[key] = words
            while (pages.size > KEPT_PAGES) pages.remove(pages.keys.first())
        }
        return words
    }

    private suspend fun readWords(page: ReaderPage, letters: ReaderTextPage, rotation: Int): List<PageWord> {
        val count = letters.textPageCountChars()
        if (count <= 0) return emptyList()
        val whole = letters.textPageGetText(0, count).orEmpty()
        val text = if (whole.length == count) whole
        else buildString { for (i in 0 until count) append(letters.textPageGetUnicode(i).toChar()) }
        // Page space: the origin at the bottom left, so the upper edge is the greater value.
        // All boxes come in one call where the engine's own bridge is there; asking letter by
        // letter changes the thread for every letter, which was most of the time of a first reading.
        val all = (letters as? PdfTextPageWrapper)?.whiteBearCharBoxes(count)?.takeIf { it.size >= count * 4 }
        val boxes = arrayOfNulls<RectF>(count)
        for (i in 0 until count) {
            if (whiteBearIsGap(text[i])) continue
            val box = if (all != null) RectF(all[i * 4], all[i * 4 + 3], all[i * 4 + 2], all[i * 4 + 1])
            else letters.textPageGetCharBox(i) ?: continue
            val left = min(box.left, box.right)
            val right = max(box.left, box.right)
            val low = min(box.top, box.bottom)
            val high = max(box.top, box.bottom)
            if (right - left <= 0f && high - low <= 0f) continue
            boxes[i] = RectF(left, high, right, low)
        }
        // The way from page space to the page as it is shown is a turn, a scale and a shift:
        // three points give it, and every word is then placed by arithmetic.
        val origin = page.mapRectToDevice(0, 0, UNIT, UNIT, rotation, RectF(0f, 0f, 0f, 0f))
        val across = page.mapRectToDevice(0, 0, UNIT, UNIT, rotation, RectF(SPAN, 0f, SPAN, 0f))
        val up = page.mapRectToDevice(0, 0, UNIT, UNIT, rotation, RectF(0f, SPAN, 0f, SPAN))
        fun shownX(x: Float, y: Float) =
            (origin.left + (across.left - origin.left) * x / SPAN + (up.left - origin.left) * y / SPAN) / UNIT.toFloat()
        fun shownY(x: Float, y: Float) =
            (origin.top + (across.top - origin.top) * x / SPAN + (up.top - origin.top) * y / SPAN) / UNIT.toFloat()
        val upright = whiteBearIsUpright(boxes)
        val runs = whiteBearWordRuns(text, boxes)
        val out = ArrayList<PageWord>(runs.size)
        var block = 0
        var before: WhiteBearWordRun? = null
        var lineStart = 0f
        for (run in runs) {
            val earlier = before
            if (earlier == null) {
                lineStart = run.along(upright)
            } else if (!whiteBearSameLine(earlier.box, run.box)) {
                if (whiteBearNewBlock(earlier, run, lineStart, upright)) block++
                lineStart = run.along(upright)
            }
            before = run
            val ax = shownX(run.box.left, run.box.top)
            val ay = shownY(run.box.left, run.box.top)
            val bx = shownX(run.box.right, run.box.bottom)
            val by = shownY(run.box.right, run.box.bottom)
            out += PageWord(run.text, min(ax, bx), min(ay, by), max(ax, bx), max(ay, by), block)
        }
        return out
    }
}

/** The native handle of the engine's text page, found the way the reflow of a PDF finds it. */
internal fun whiteBearNativePointer(value: Any, depth: Int = 0): Long {
    if (depth > 3) return 0L
    for (name in listOf("pagePtr", "mNativePage", "page")) {
        try {
            val field = value.javaClass.getDeclaredField(name)
            field.isAccessible = true
            val held = field.get(value)
            if (held is Long && held != 0L) return held
            if (held != null && held !is Long) whiteBearNativePointer(held, depth + 1).takeIf { it != 0L }?.let { return it }
        } catch (_: Exception) {
        }
    }
    return 0L
}

/** A run of letters that stands on one line: a word, or the part of a word on that line. */
internal class WhiteBearWordRun(val text: String, val box: RectF) {
    /** Where the run begins along its line: from the left, or from the top where the text is upright. */
    fun along(upright: Boolean): Float = if (upright) -box.top else box.left

    /** The run's extent across the lines, in the order in which the lines are read. */
    fun across(upright: Boolean): Pair<Float, Float> = if (upright) -box.right to -box.left else -box.top to -box.bottom
}

/** A character that stands between words. */
internal fun whiteBearIsGap(c: Char): Boolean = c.isWhitespace() || c == '\u00A0' || c < ' ' || c == '\uFFFE' || c == '\uFFFF'

/** pdfium's mark for a hyphen at the end of a line, where the word goes on in the next one. */
private fun isLineHyphen(c: Char): Boolean = c == '\u0002' || c == '\uFFFE'

private fun overlap(a0: Float, a1: Float, b0: Float, b1: Float): Float = min(a1, b1) - max(a0, b0)

/**
 * Whether two boxes (page space, top above bottom) stand on one line — side by side in a line
 * that runs across, or one under the other in an upright line.
 */
internal fun whiteBearSameLine(a: RectF, b: RectF): Boolean {
    val heights = min(a.top - a.bottom, b.top - b.bottom)
    val widths = min(a.right - a.left, b.right - b.left)
    val shared = overlap(a.bottom, a.top, b.bottom, b.top)
    val sharedAcross = overlap(a.left, a.right, b.left, b.right)
    return (heights > 0f && shared >= heights * 0.5f) || (widths > 0f && sharedAcross >= widths * 0.5f)
}

/** Whether the page is written in upright lines (Japanese tategaki): letters follow each other downwards. */
internal fun whiteBearIsUpright(boxes: Array<RectF?>): Boolean {
    var across = 0
    var down = 0
    var before: RectF? = null
    for (box in boxes) {
        if (box == null) {
            before = null
            continue
        }
        val earlier = before
        if (earlier != null) {
            val shared = overlap(earlier.bottom, earlier.top, box.bottom, box.top)
            val sharedAcross = overlap(earlier.left, earlier.right, box.left, box.right)
            if (shared > 0f && sharedAcross <= 0f) across++
            if (sharedAcross > 0f && shared <= 0f) down++
        }
        before = box
    }
    return down > across * 2
}

/**
 * The words of a page's [text], each with the box round its letters. A word that goes on in the
 * next line gives one run for each line, the first with its hyphen. Text without spaces (Japanese,
 * Chinese) is cut into its words.
 */
internal fun whiteBearWordRuns(text: String, boxes: Array<RectF?>): List<WhiteBearWordRun> {
    val out = ArrayList<WhiteBearWordRun>()
    var start = -1
    var last: RectF? = null
    fun flush(end: Int, hyphen: Boolean) {
        if (start >= 0) out += runsOf(text, boxes, start, end, hyphen)
        start = -1
        last = null
    }
    for (i in text.indices) {
        val c = text[i]
        if (isLineHyphen(c)) {
            flush(i, hyphen = true)
            continue
        }
        if (whiteBearIsGap(c)) {
            flush(i, hyphen = false)
            continue
        }
        val box = boxes.getOrNull(i)
        val earlier = last
        if (start >= 0 && box != null && earlier != null && !whiteBearSameLine(earlier, box)) {
            flush(i, hyphen = false)
        }
        if (start < 0) start = i
        if (box != null) last = box
    }
    flush(text.length, hyphen = false)
    return out
}

private fun runsOf(text: String, boxes: Array<RectF?>, start: Int, end: Int, hyphen: Boolean): List<WhiteBearWordRun> {
    val word = text.substring(start, end)
    val parts = whiteBearWordParts(word)
    return parts.mapIndexedNotNull { n, part ->
        var box: RectF? = null
        for (i in start + part.first until start + part.last + 1) {
            val letter = boxes.getOrNull(i) ?: continue
            val sofar = box
            box = if (sofar == null) RectF(letter) else RectF(
                min(sofar.left, letter.left), max(sofar.top, letter.top),
                max(sofar.right, letter.right), min(sofar.bottom, letter.bottom)
            )
        }
        val found = box ?: return@mapIndexedNotNull null
        val shown = word.substring(part.first, part.last + 1) + if (hyphen && n == parts.lastIndex) "-" else ""
        WhiteBearWordRun(shown, found)
    }
}

/** Whether [c] is of a script that is written without spaces between its words. */
internal fun whiteBearHasNoSpaces(c: Char): Boolean {
    val block = Character.UnicodeScript.of(c.code)
    return block == Character.UnicodeScript.HAN || block == Character.UnicodeScript.HIRAGANA ||
        block == Character.UnicodeScript.KATAKANA || block == Character.UnicodeScript.THAI
}

/**
 * The parts of [word], a run without spaces: itself, or — where it is in a script that is written
 * without spaces — its words. Marks that stand alone go with the word before them.
 */
internal fun whiteBearWordParts(word: String): List<IntRange> {
    if (word.none { whiteBearHasNoSpaces(it) }) return listOf(word.indices)
    val breaks = java.text.BreakIterator.getWordInstance(java.util.Locale.JAPANESE)
    breaks.setText(word)
    val parts = ArrayList<IntRange>()
    var from = breaks.first()
    var to = breaks.next()
    while (to != java.text.BreakIterator.DONE) {
        val lettered = (from until to).any { word[it].isLetterOrDigit() }
        if (!lettered && parts.isNotEmpty()) parts[parts.lastIndex] = parts.last().first until to
        else parts += from until to
        from = to
        to = breaks.next()
    }
    return parts.ifEmpty { listOf(word.indices) }
}

/**
 * Whether [next], the first run of a line, begins a paragraph after [before], the last run of the
 * line before it: a wide gap between the lines, a jump back (the next column), or a first-line
 * indent against [lineStart], where the line before began.
 */
internal fun whiteBearNewBlock(before: WhiteBearWordRun, next: WhiteBearWordRun, lineStart: Float, upright: Boolean): Boolean {
    val (beforeFrom, beforeTo) = before.across(upright)
    val (nextFrom, nextTo) = next.across(upright)
    val line = min(beforeTo - beforeFrom, nextTo - nextFrom).coerceAtLeast(0.01f)
    val gap = nextFrom - beforeTo
    val indent = next.along(upright) - lineStart
    return gap > line * 0.9f || gap < -line * 1.5f || (indent > line * 0.7f && indent < line * 4f)
}
