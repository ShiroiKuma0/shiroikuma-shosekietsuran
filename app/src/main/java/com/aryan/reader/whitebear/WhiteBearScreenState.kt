package com.aryan.reader.whitebear

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.webkit.WebView
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextLayoutResult
import com.aryan.reader.EPUB_READER_FILE_TYPES
import com.aryan.reader.MainViewModel
import com.aryan.reader.data.AppDatabase
import com.aryan.reader.epub.EpubBook
import com.aryan.reader.epub.plainTextCharacterCount
import com.aryan.reader.epubreader.InteractiveWebView
import com.aryan.reader.epubreader.getBookIdForPrefs
import com.aryan.reader.paginatedreader.Locator
import com.aryan.reader.paginatedreader.LocatorConverter
import com.aryan.reader.paginatedreader.ReactiveBlockMap
import com.aryan.reader.paginatedreader.TextContentBlock
import com.aryan.reader.paginatedreader.data.BookCacheDatabase
import com.aryan.reader.paginatedreader.getTextBlockCharOffset
import com.aryan.reader.paginatedreader.semanticBlockModule
import com.aryan.reader.pdf.WhiteBearScreenWords
import com.aryan.reader.pdf.whiteBearHasNoSpaces
import com.aryan.reader.pdf.whiteBearIsGap
import com.aryan.reader.pdf.whiteBearWordParts
import com.aryan.reader.shared.reader.mobileEpubCharacterProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.json.JSONArray
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.util.IdentityHashMap
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * shiroikuma fork: what is on the screen now — which book, where in it, and its visible words with
 * their places — for the automation door's "screen_state".
 *
 * 自由作業盤 takes a screenshot and lets 白い熊 tap a sentence in it; the words and their places come
 * from here instead of from text recognition, so they have to sit exactly on the words of the
 * picture: whole screen pixels from the top left of the display, with zoom, scrolling, a spread and
 * the window's own place counted in.
 *
 * The position it answers is that of the first word on the screen at the moment of the call, not
 * the one the reader last stored: a screenshot without a ringed sentence has only this to come
 * back to. Each paragraph has its own place as well ("blocks"), for the sentence that is ringed.
 *
 * This is the one holder the readers fill. None of them was given a new parameter or a new
 * captured value: the PDF pages are those the selection over pages already knows
 * ([com.aryan.reader.pdf.WhiteBearPageSpans]), the EPUB readers' text blocks are in the map their
 * own selection uses ([ReactiveBlockMap]), and the scrolling EPUB is asked through its WebView.
 */
object WhiteBearScreenState {

    /** A word on the screen: its text, its place in screen pixels, and a number of its paragraph. */
    class Word(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float, var block: Int)

    /**
     * Where a paragraph on the screen is in its book, from its first word that can be seen: a CFI
     * and the reader's own place (chapter, block, letter) in an EPUB, the page in a PDF.
     */
    private data class Place(
        val cfi: String? = null,
        val blockIndex: Int? = null,
        val charOffset: Int? = null,
        val chapter: Int? = null,
        val page: Int? = null,
        /** Laid out by the app itself: the CFI is still to be made from the place. */
        val native: Boolean = false,
        /** The place's offset in the text of its chapter, by which progress is measured. */
        val textOffset: Int? = null,
    )

    /** A piece of the app's own chrome that lies over the text; see [whiteBearOverText]. */
    class Cover {
        @Volatile
        var at: LayoutCoordinates? = null
    }

    private const val GIVE_UP_MS = 1000L
    private const val MOST_WORDS = 6000

    /** How long the book's own index of a chapter may take to turn CFIs and places into each other. */
    private const val RESOLVE_MS = 350L

    private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var converter: Pair<String, LocatorConverter>? = null
    private val covers = ArrayList<Cover>()

    @Volatile
    private var model: MainViewModel? = null

    private val blockMaps = ArrayList<WeakReference<ReactiveBlockMap>>()
    private val webViews = ArrayList<WeakReference<WebView>>()

    /** The screen that is alive. */
    fun shows(screen: MainViewModel) {
        model = screen
    }

    fun left(screen: MainViewModel) {
        if (model === screen) model = null
    }

    /** The text blocks an EPUB reader has laid out; kept weakly, a reader that is gone drops out. */
    fun shows(blocks: ReactiveBlockMap) = synchronized(blockMaps) {
        blockMaps.removeAll { it.get() == null }
        blockMaps += WeakReference(blocks)
    }

    /** The WebView of a scrolling EPUB, while it is on the screen. */
    fun shows(view: WebView) = synchronized(webViews) {
        webViews.removeAll { it.get().let { held -> held == null || held === view } }
        webViews += WeakReference(view)
    }

    fun left(view: WebView) = synchronized(webViews) {
        webViews.removeAll { it.get().let { held -> held == null || held === view } }
    }

    fun shows(cover: Cover) = synchronized(covers) {
        if (cover !in covers) covers += cover
    }

    fun left(cover: Cover) = synchronized(covers) {
        covers.remove(cover)
    }

    /** The screen that is alive, and what it shows; null while the app has no screen. */
    internal fun model(): MainViewModel? = model

    internal fun state() = model?.uiState?.value

    /** The books that are open now: the one in the reader and those in its tabs. */
    fun openBooks(): Set<String> {
        val state = model?.uiState?.value ?: return emptySet()
        val open = HashSet<String>()
        state.readerSession.bookId?.takeIf { state.readerSession.hasActiveReader }?.let { open += it }
        state.openTabs.forEach { open += it.bookId }
        return open
    }

    /**
     * The answer to "screen_state", from a binder thread. It gives up after a second with an
     * ERROR line rather than hold the caller: the words are for a picture that was just taken.
     */
    fun answer(context: Context): Bundle {
        val began = SystemClock.elapsedRealtime()
        val read = try {
            runBlocking { withTimeoutOrNull(GIVE_UP_MS) { read(context.applicationContext) } }
        } catch (e: Exception) {
            return Bundle().apply { putString("result", "ERROR:${e.message ?: e.javaClass.simpleName}") }
        } ?: return Bundle().apply { putString("result", "ERROR:no answer within ${GIVE_UP_MS} ms") }
        read.putInt("took_ms", (SystemClock.elapsedRealtime() - began).toInt())
        return read
    }

    private suspend fun read(context: Context): Bundle {
        val out = Bundle()
        out.putString("result", "OK")
        val state = model?.uiState?.value
        out.putBoolean("secure", state?.isScreenCaptureProtectionEnabled == true)
        val session = state?.readerSession
        val bookId = session?.bookId?.takeIf { session.hasActiveReader }
        if (state == null || bookId == null) {
            out.putString("kind", "none")
            return out
        }
        out.putString("kind", "book")
        out.putString("book_id", bookId)
        val item = state.rawLibraryFiles.firstOrNull { it.bookId == bookId }
        val book = state.selectedEpubBook
        val type = session.fileType ?: item?.type
        type?.let { out.putString("type", it.name) }
        (item?.customName?.takeIf { it.isNotBlank() } ?: item?.title?.takeIf { it.isNotBlank() }
            ?: book?.title?.takeIf { it.isNotBlank() } ?: item?.displayName)?.let { out.putString("title", it) }
        (item?.author?.takeIf { it.isNotBlank() } ?: book?.author?.takeIf { it.isNotBlank() })
            ?.let { out.putString("author", it) }
        item?.displayName?.let { out.putString("file", it) }
        // The language the book itself states; left out where it states none.
        whiteBearLanguageTag(book?.whiteBearLanguage)?.let { out.putString("language", it) }

        // The places are taken on the main thread, all at one moment; the reading that may wait
        // (the PDF engine, the WebView) comes after.
        val began = SystemClock.elapsedRealtime()
        val taken = withContext(Dispatchers.Main.immediate) {
            val over = coverRects()
            Taken(WhiteBearScreenWords.places(), blockPieces(over), shownWebViews(), over)
        }
        val afterMain = SystemClock.elapsedRealtime()
        out.putInt("main_ms", (afterMain - began).toInt())

        val words = ArrayList<Word>()
        val places = HashMap<Int, Place>()
        val renderers = ArrayList<String>()
        if (taken.pages.isNotEmpty()) {
            val found = withContext(Dispatchers.IO) { WhiteBearScreenWords.words(taken.pages) }
            words += found.words
            found.pages.forEach { (block, page) -> places[block] = Place(page = page) }
            out.putBoolean("text_layer", found.textLayer)
            found.page?.let { out.putInt("page", it) }
            out.putBoolean("live", found.page != null)
            renderers += "pdf"
        }
        var paragraphs = (words.maxOfOrNull { it.block } ?: -1) + 1
        if (taken.pieces.isNotEmpty()) {
            // A paragraph that goes on over the fold of a spread is one paragraph.
            val numbers = HashMap<Pair<Int, Int>, Int>()
            for (piece in taken.pieces) {
                val number = numbers.getOrPut((piece.chapter ?: -1 - piece.page) to piece.block.blockIndex) { paragraphs++ }
                piece.words.forEach { it.block = number }
                words += piece.words
                if (number !in places) {
                    places[number] = Place(
                        cfi = piece.block.cfi,
                        blockIndex = piece.block.blockIndex,
                        charOffset = getTextBlockCharOffset(piece.block) + piece.firstLetter,
                        chapter = piece.chapter,
                        native = true,
                    )
                }
            }
            renderers += "epub_native"
        }
        for (view in taken.views) {
            val found = webWords(view, paragraphs, taken.covers) ?: continue
            if (found.words.isEmpty()) continue
            words += found.words
            val chapter = book?.let { chapterOf(it, view) }
            found.cfis.forEach { (block, cfi) -> places[block] = Place(cfi = cfi, chapter = chapter) }
            paragraphs = found.words.maxOf { it.block } + 1
            if ("epub_webview" !in renderers) renderers += "epub_webview"
        }
        if (renderers.isNotEmpty()) out.putString("renderer", renderers.joinToString("+"))
        // What lies under the app's own chrome cannot be seen in the picture.
        words.removeAll { word -> taken.covers.any { it.holds(word) } }
        val afterWords = SystemClock.elapsedRealtime()
        out.putInt("words_ms", (afterWords - afterMain).toInt())

        if (type != null && type in EPUB_READER_FILE_TYPES) {
            // The reader's own row, for what the screen cannot say; the library's row is only
            // brought up to it when the book is closed.
            val row = withContext(Dispatchers.IO) {
                runCatching { AppDatabase.getDatabase(context).readingProgressDao().getByBookId(bookId) }.getOrNull()
            }
            val stored = row?.lastChapterIndex ?: item?.lastChapterIndex
            if (book != null && places.isNotEmpty()) {
                // A WebView that could not be told its chapter shows the one the reader stored.
                places.entries.forEach { if (it.value.chapter == null && it.value.page == null) it.setValue(it.value.copy(chapter = stored)) }
                val cacheId = state.selectedBookId
                    ?: if (book.fileName.length > 20) book.fileName else getBookIdForPrefs(book.title)
                resolved(context, book, cacheId, places)?.let { places.putAll(it) }
            }
            val first = words.firstOrNull()?.let { places[it.block] }?.takeIf { it.cfi != null || it.blockIndex != null }
            val chapter = first?.chapter ?: stored
            chapter?.let { out.putInt("chapter", it) }
            chapter?.let { book?.chapters?.getOrNull(it)?.title }?.takeIf { it.isNotBlank() }
                ?.let { out.putString("chapter_title", it) }
            if (first != null) {
                out.putBoolean("live", true)
                first.cfi?.takeIf { it.isNotBlank() }?.let { out.putString("cfi", it) }
                first.blockIndex?.let { out.putInt("block_index", it) }
                first.charOffset?.let { out.putInt("char_offset", it) }
                // By the offset in the chapter's text; the letter of a locator counts inside its block.
                val progress = if (book != null && chapter != null && first.textOffset != null) {
                    progressOf(book, chapter, first.textOffset)
                } else {
                    null
                }
                (progress ?: row?.progressPercentage ?: item?.progressPercentage)?.let { out.putFloat("progress", it) }
            } else {
                // Nothing of the text could be read off the screen: the place the reader stored.
                out.putBoolean("live", false)
                (row?.lastPositionCfi ?: item?.lastPositionCfi)?.takeIf { it.isNotBlank() }?.let { out.putString("cfi", it) }
                (row?.locatorBlockIndex ?: item?.locatorBlockIndex)?.let { out.putInt("block_index", it) }
                (row?.locatorCharOffset ?: item?.locatorCharOffset)?.let { out.putInt("char_offset", it) }
                (row?.progressPercentage ?: item?.progressPercentage)?.let { out.putFloat("progress", it) }
            }
        } else {
            if (!out.containsKey("page")) item?.lastPage?.let { out.putInt("page", it) }
            item?.progressPercentage?.let { out.putFloat("progress", it) }
        }
        out.putInt("position_ms", (SystemClock.elapsedRealtime() - afterWords).toInt())

        val shown = words.take(MOST_WORDS)
        val json = JSONArray()
        for (word in shown) {
            json.put(
                JSONArray().put(word.text)
                    .put(word.left.roundToInt()).put(word.top.roundToInt())
                    .put(word.right.roundToInt()).put(word.bottom.roundToInt())
                    .put(word.block)
            )
        }
        out.putString("words", json.toString())
        // For each paragraph number of the words: [cfi, block_index, char_offset, chapter] in an
        // EPUB — two chapters can be on one screen — and [page] in a PDF.
        val blocks = JSONObject()
        for (block in shown.mapTo(LinkedHashSet()) { it.block }) {
            val place = places[block] ?: continue
            blocks.put(
                block.toString(),
                if (place.page != null) JSONArray().put(place.page)
                else JSONArray().put(place.cfi ?: JSONObject.NULL).put(place.blockIndex ?: JSONObject.NULL)
                    .put(place.charOffset ?: JSONObject.NULL).put(place.chapter ?: JSONObject.NULL)
            )
        }
        out.putString("blocks", blocks.toString())
        return out
    }

    private class Taken(
        val pages: List<WhiteBearScreenWords.Place>,
        val pieces: List<Piece>,
        val views: List<WebView>,
        val covers: List<Rect>,
    )

    /** A word is under a piece of chrome when its middle is: its box may reach a little past the edge. */
    private fun Rect.holds(word: Word): Boolean {
        val x = (word.left + word.right) / 2f
        val y = (word.top + word.bottom) / 2f
        return x >= left && x <= right && y >= top && y <= bottom
    }

    /** On the main thread: where the app's own chrome lies over the text now, in screen pixels. */
    private fun coverRects(): List<Rect> = synchronized(covers) { covers.toList() }.mapNotNull { cover ->
        val at = cover.at?.takeIf { it.isAttached } ?: return@mapNotNull null
        val seen = at.boundsInWindow()
        if (seen.width <= 0f || seen.height <= 0f) return@mapNotNull null
        seen.translate(at.localToScreen(Offset.Zero) - at.localToWindow(Offset.Zero))
    }

    // --- the place in the book ---

    /** The reader's own measure: the letters before the place over the letters of the book. */
    private fun progressOf(book: EpubBook, chapter: Int, offset: Int): Float? {
        val chapters = book.chapters
        if (chapter !in chapters.indices) return null
        val total = chapters.sumOf { it.plainTextCharacterCount().toLong() }
        if (total <= 0L) return null
        val length = chapters[chapter].plainTextCharacterCount().toLong()
        val within = offset.toLong().coerceIn(0L, length)
        val before = chapters.take(chapter).sumOf { it.plainTextCharacterCount().toLong() }
        return mobileEpubCharacterProgress(
            totalBookCharacters = total,
            completedChapterCharacters = before,
            currentChapterOffset = within,
            isAtEndOfBook = chapter == chapters.lastIndex && length > 0L && within >= length,
        )
    }

    /** The chapter a WebView shows, by the key its composable gave it. */
    private fun chapterOf(book: EpubBook, view: WebView): Int? {
        val key = (view as? InteractiveWebView)?.whiteBearChapterKey ?: return null
        return book.chapters.indexOfFirst { key.startsWith("${book.extractionBasePath}/${it.htmlFilePath}?") }
            .takeIf { it >= 0 }
    }

    @OptIn(ExperimentalSerializationApi::class)
    internal fun converterFor(context: Context, cacheId: String): LocatorConverter = synchronized(work) {
        converter?.takeIf { it.first == cacheId }?.second ?: LocatorConverter(
            bookCacheDao = BookCacheDatabase.getDatabase(context).bookCacheDao(),
            proto = ProtoBuf { serializersModule = semanticBlockModule },
            context = context,
            stableBookId = cacheId,
        ).also { converter = cacheId to it }
    }

    /**
     * The [places] made whole by the book's own index of each chapter: the reader's place for a
     * CFI the page gave, and the CFI for a place the layout gave. It runs beside the answer and is
     * left behind when it takes too long — a chapter the reader has not indexed yet is indexed
     * for the next call — so that the answer is never held for it; the places then stay as they are.
     */
    private suspend fun resolved(context: Context, book: EpubBook, cacheId: String, places: Map<Int, Place>): Map<Int, Place>? {
        val asked = places.filterValues { it.chapter != null && it.page == null }
        if (asked.isEmpty()) return null
        val job = work.async {
            val out = HashMap<Int, Place>()
            val index = converterFor(context, cacheId)
            for ((chapter, group) in asked.entries.groupBy { it.value.chapter!! }) {
                // A place the layout gave has its locator and wants its CFI; one the page gave
                // has its CFI and wants its locator. Both want the offset in the chapter's text.
                val given = group.map { (_, place) ->
                    if (place.native && place.blockIndex != null && place.charOffset != null) {
                        LocatorConverter.WhiteBearPlace(
                            cfi = null,
                            locator = Locator(chapterIndex = chapter, blockIndex = place.blockIndex, charOffset = place.charOffset),
                        )
                    } else {
                        LocatorConverter.WhiteBearPlace(cfi = place.cfi, locator = null)
                    }
                }
                index.whiteBearPlaces(book, chapter, given, cacheId).forEachIndexed { n, found ->
                    if (found == null) return@forEachIndexed
                    val place = group[n].value
                    out[group[n].key] = place.copy(
                        cfi = found.cfi ?: place.cfi,
                        blockIndex = found.locator?.blockIndex ?: place.blockIndex,
                        charOffset = found.locator?.charOffset ?: place.charOffset,
                        textOffset = found.textOffset,
                    )
                }
            }
            out
        }
        return try {
            withTimeoutOrNull(RESOLVE_MS) { job.await() }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
    }

    // --- the EPUB readers that lay their text out themselves: page turning and native scrolling ---

    private fun liveBlockMaps(): List<ReactiveBlockMap> = synchronized(blockMaps) {
        blockMaps.removeAll { it.get() == null }
        blockMaps.mapNotNull { it.get() }
    }

    /** A text block on the screen: its words, and the letter of the block its first shown word begins at. */
    private class Piece(
        val page: Int,
        val chapter: Int?,
        val top: Float,
        val left: Float,
        val block: TextContentBlock,
        val words: List<Word>,
        val firstLetter: Int,
    )

    /** On the main thread: every text block that can be seen with its words, in reading order. */
    private fun blockPieces(covers: List<Rect>): List<Piece> {
        val shown = ArrayList<Piece>()
        val taken = IdentityHashMap<LayoutCoordinates, Boolean>()
        for (map in liveBlockMaps()) {
            for ((key, placed) in map.entries.toList()) {
                val (layout, at, block) = placed
                if (!at.isAttached || taken.put(at, true) != null) continue
                val seen = at.boundsInWindow()
                if (seen.width <= 0f || seen.height <= 0f) continue
                val (words, firstLetter) = runCatching { wordsOf(layout, at, seen, covers) }.getOrNull() ?: continue
                if (words.isEmpty()) continue
                val origin = at.localToScreen(Offset.Zero)
                // The number that ends the key: a page of the book, or the chapter itself.
                val page = key.substringAfterLast('_').toIntOrNull() ?: 0
                val chapter = runCatching { map.whiteBearChapterOf?.invoke(page) }.getOrNull()
                shown += Piece(page, chapter, origin.y, origin.x, block, words, firstLetter)
            }
        }
        return shown.sortedWith(compareBy({ it.page }, { it.top }, { it.left }))
    }

    private fun wordsOf(layout: TextLayoutResult, at: LayoutCoordinates, seenInWindow: Rect, covers: List<Rect>): Pair<List<Word>, Int> {
        val text = layout.layoutInput.text.text
        val seen = seenInWindow.translate(at.localToScreen(Offset.Zero) - at.localToWindow(Offset.Zero))
        val out = ArrayList<Word>()
        var firstLetter = 0
        var start = 0
        while (start < text.length) {
            if (whiteBearIsGap(text[start])) {
                start++
                continue
            }
            var end = start
            while (end < text.length && !whiteBearIsGap(text[end])) end++
            val token = text.substring(start, end)
            val spaced = token.none { whiteBearHasNoSpaces(it) }
            for (part in whiteBearWordParts(token)) {
                var from = start + part.first
                val to = start + part.last + 1
                while (from < to) {
                    // A word that goes on in the next line gives an entry for each line.
                    val line = layout.getLineForOffset(from)
                    val until = min(to, max(layout.getLineEnd(line), from + 1))
                    val first = layout.getBoundingBox(from)
                    val last = layout.getBoundingBox(until - 1)
                    val left = min(first.left, last.left)
                    val right = max(first.right, last.right)
                    var shown = text.substring(from, until).replace("\u00AD", "")
                    if (until < to && spaced && shown.lastOrNull()?.isLetter() == true) shown += "-"
                    if (shown.isNotEmpty() && right > left) {
                        val a = at.localToScreen(Offset(left, layout.getLineTop(line)))
                        val b = at.localToScreen(Offset(right, layout.getLineBottom(line)))
                        val word = Word(shown, min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y), 0)
                        if (word.right > seen.left && word.left < seen.right && word.bottom > seen.top && word.top < seen.bottom &&
                            covers.none { it.holds(word) }
                        ) {
                            if (out.isEmpty()) firstLetter = from
                            out += word
                        }
                    }
                    from = until
                }
            }
            start = end
        }
        return out to firstLetter
    }

    // --- the scrolling EPUB in a WebView ---

    /** On the main thread: the WebViews of the scrolling EPUB that are on the screen. */
    fun liveWebViews(): List<WebView> = shownWebViews()

    private fun shownWebViews(): List<WebView> = synchronized(webViews) {
        webViews.mapNotNull { it.get() }.filter { it.isAttachedToWindow && it.isShown }
    }

    /**
     * The words the page of [view] shows. The page answers in its own pixels; they are brought to
     * the screen by its scale and by where the view stands.
     */
    private class WebFound(val words: List<Word>, val cfis: Map<Int, String>)

    private suspend fun webWords(view: WebView, firstBlock: Int, covers: List<Rect>): WebFound? {
        class Asked(val x: Int, val y: Int, val seen: android.graphics.Rect, val answer: String?)

        val asked = withContext(Dispatchers.Main) {
            if (!view.isAttachedToWindow || !view.isShown) return@withContext null
            val at = IntArray(2)
            view.getLocationOnScreen(at)
            val seen = android.graphics.Rect()
            if (!view.getGlobalVisibleRect(seen)) return@withContext null
            val root = IntArray(2)
            view.rootView.getLocationOnScreen(root)
            seen.offset(root[0], root[1])
            // The chrome over the text, in the view's own pixels; the page brings it to its own.
            val over = JSONArray()
            for (cover in covers) {
                over.put(JSONArray().put(cover.left - at[0]).put(cover.top - at[1]).put(cover.right - at[0]).put(cover.bottom - at[1]))
            }
            val answer = suspendCancellableCoroutine<String?> { waiting ->
                view.evaluateJavascript("($WORDS_OF_PAGE)($over)") { if (waiting.isActive) waiting.resume(it) }
            }
            Asked(at[0], at[1], seen, answer)
        } ?: return null
        val page = runCatching { JSONObject(asked.answer.orEmpty()) }.getOrNull() ?: return null
        val list = page.optJSONArray("w") ?: return null
        val scale = page.optDouble("s", 1.0).toFloat()
        val shiftX = page.optDouble("x", 0.0).toFloat()
        val shiftY = page.optDouble("y", 0.0).toFloat()
        val out = ArrayList<Word>(list.length())
        for (i in 0 until list.length()) {
            val entry = list.optJSONArray(i) ?: continue
            val word = Word(
                entry.optString(0),
                asked.x + (entry.optDouble(1).toFloat() - shiftX) * scale,
                asked.y + (entry.optDouble(2).toFloat() - shiftY) * scale,
                asked.x + (entry.optDouble(3).toFloat() - shiftX) * scale,
                asked.y + (entry.optDouble(4).toFloat() - shiftY) * scale,
                firstBlock + entry.optInt(5),
            )
            val seen = asked.seen
            if (word.right > seen.left && word.left < seen.right && word.bottom > seen.top && word.top < seen.bottom) {
                out += word
            }
        }
        val cfis = HashMap<Int, String>()
        page.optJSONArray("c")?.let { given ->
            for (i in 0 until given.length()) {
                if (!given.isNull(i)) given.optString(i).takeIf { it.isNotBlank() }?.let { cfis[firstBlock + i] = it }
            }
        }
        return WebFound(out, cfis)
    }

    /**
     * A function for the page, called with the chrome that lies over it (`[left, top, right,
     * bottom]` in the view's pixels): every word that is at least partly in the viewport, as
     * `[text, left, top, right, bottom, block]` in the page's own pixels, with the scale (`s`) and
     * the shift of the visible part (`x`, `y`) that bring them to the view. A word that goes on in
     * the next line gives an entry for each line, the first with a hyphen; Japanese and Chinese
     * are cut into words. Upright text needs nothing of its own: the rectangles are as they stand.
     * `c` holds, for each paragraph number, the CFI of its first word that is given — made by the
     * page's own function, against the paragraph's element, as the reader's highlights are.
     */
    private val WORDS_OF_PAGE = """
function (covers) {
  try {
    var W = window.innerWidth, H = window.innerHeight;
    var vv = window.visualViewport;
    var scale = (window.devicePixelRatio || 1) * (vv ? vv.scale : 1);
    var shiftX = vv ? vv.offsetLeft : 0, shiftY = vv ? vv.offsetTop : 0;
    var over = (covers || []).map(function (c) {
      return [c[0] / scale + shiftX, c[1] / scale + shiftY, c[2] / scale + shiftX, c[3] / scale + shiftY];
    });
    var out = [], blocks = new Map(), next = 0, elements = [], places = [];
    var root = document.getElementById('content-container') || document.body;
    var noSpaces = /[\u3040-\u30ff\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff\u0e00-\u0e7f]/;
    var endsInLetter = /[A-Za-z\u00c0-\u024f\u0370-\u03ff\u0400-\u04ff]${'$'}/;
    var seg = (typeof Intl !== 'undefined' && Intl.Segmenter) ? new Intl.Segmenter('ja', { granularity: 'word' }) : null;
    var range = document.createRange();
    function blockOf(el) {
      var b = el.closest('p,li,h1,h2,h3,h4,h5,h6,blockquote,td,th,dd,dt,pre,figcaption,div,section,article') || document.body;
      var id = blocks.get(b);
      if (id === undefined) { id = next++; blocks.set(b, id); elements[id] = b; }
      return id;
    }
    function covered(r) {
      for (var i = 0; i < over.length; i++) {
        var c = over[i];
        var mx = (r.left + r.right) / 2, my = (r.top + r.bottom) / 2;
        if (mx >= c[0] && mx <= c[2] && my >= c[1] && my <= c[3]) return true;
      }
      return false;
    }
    function placeOf(block, node, start) {
      try {
        if (typeof window.getCfiPathForElement !== 'function') return null;
        var b = elements[block], got;
        if (b && b !== root && root.contains(b)) {
          var before = document.createRange();
          before.setStart(b, 0); before.setEnd(node, start);
          got = window.getCfiPathForElement(b, before.toString().length);
        } else {
          got = window.getCfiPathForElement(node, start);
        }
        return got && got.cfi ? got.cfi : null;
      } catch (e) {
        return null;
      }
    }
    function seen(r) {
      return r.right > 0 && r.left < W && r.bottom > 0 && r.top < H && (r.right > r.left || r.bottom > r.top);
    }
    function sameLine(a, b) {
      var h = Math.min(a.bottom - a.top, b.bottom - b.top), w = Math.min(a.right - a.left, b.right - b.left);
      var v = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
      var x = Math.min(a.right, b.right) - Math.max(a.left, b.left);
      return (h > 0 && v >= h * 0.5) || (w > 0 && x >= w * 0.5);
    }
    function put(text, r, block, node, start) {
      if (!text || !seen(r) || covered(r)) return;
      if (places[block] === undefined) places[block] = placeOf(block, node, start);
      out.push([text, r.left, r.top, r.right, r.bottom, block]);
    }
    function word(node, s, e, block, spaced) {
      var text = node.nodeValue;
      range.setStart(node, s); range.setEnd(node, e);
      var rects = range.getClientRects(), n = 0, only = null;
      for (var i = 0; i < rects.length; i++) {
        if (rects[i].width > 0 || rects[i].height > 0) { n++; only = rects[i]; }
      }
      if (n === 0) return;
      if (n === 1) { put(text.substring(s, e), only, block, node, s); return; }
      var from = s, box = null;
      for (var k = s; k < e; k++) {
        var code = text.charCodeAt(k);
        var step = (code >= 0xd800 && code <= 0xdbff && k + 1 < e) ? 2 : 1;
        range.setStart(node, k); range.setEnd(node, k + step);
        var r = range.getBoundingClientRect();
        if (r.width > 0 || r.height > 0) {
          if (box && !sameLine(box.last, r)) {
            var part = text.substring(from, k);
            if (spaced && endsInLetter.test(part)) part += '-';
            put(part, box, block, node, from);
            from = k; box = null;
          }
          if (!box) box = { left: r.left, top: r.top, right: r.right, bottom: r.bottom, last: r };
          else {
            box.left = Math.min(box.left, r.left); box.top = Math.min(box.top, r.top);
            box.right = Math.max(box.right, r.right); box.bottom = Math.max(box.bottom, r.bottom);
            box.last = r;
          }
        }
        k += step - 1;
      }
      if (box) put(text.substring(from, e), box, block, node, from);
    }
    var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null);
    var node;
    while ((node = walker.nextNode())) {
      var text = node.nodeValue;
      if (!text || !/\S/.test(text)) continue;
      var parent = node.parentElement;
      if (!parent) continue;
      var tag = parent.tagName;
      if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT' || tag === 'RT' || tag === 'RP') continue;
      range.selectNodeContents(node);
      if (!seen(range.getBoundingClientRect())) continue;
      var block = blockOf(parent);
      var re = /\S+/g, m;
      while ((m = re.exec(text))) {
        var s = m.index, token = m[0];
        if (!noSpaces.test(token)) { word(node, s, s + token.length, block, true); continue; }
        if (!seg) { word(node, s, s + token.length, block, false); continue; }
        var parts = [];
        for (var p of seg.segment(token)) {
          if (!p.isWordLike && parts.length) parts[parts.length - 1][1] = p.index + p.segment.length;
          else parts.push([p.index, p.index + p.segment.length]);
        }
        for (var j = 0; j < parts.length; j++) word(node, s + parts[j][0], s + parts[j][1], block, false);
      }
    }
    var cfis = [];
    for (var q = 0; q < next; q++) cfis.push(places[q] === undefined ? null : places[q]);
    return { s: scale, x: shiftX, y: shiftY, w: out, c: cfis };
  } catch (e) {
    return { e: String(e), w: [] };
  }
}
""".trimIndent()
}

/** Codes of three letters that books carry for a language which has one of two. */
private val LANGUAGES_OF_THREE = mapOf(
    "eng" to "en", "ces" to "cs", "cze" to "cs", "deu" to "de", "ger" to "de", "jpn" to "ja",
    "fra" to "fr", "fre" to "fr", "rus" to "ru", "spa" to "es", "ita" to "it", "pol" to "pl",
    "slk" to "sk", "slo" to "sk", "lat" to "la", "zho" to "zh", "chi" to "zh", "kor" to "ko",
    "por" to "pt", "nld" to "nl", "dut" to "nl", "ukr" to "uk", "ell" to "el", "gre" to "el",
    "hun" to "hu", "swe" to "sv", "dan" to "da", "nor" to "no", "fin" to "fi", "heb" to "he",
    "ara" to "ar", "tur" to "tr", "ron" to "ro", "rum" to "ro", "bul" to "bg", "hrv" to "hr",
    "srp" to "sr", "slv" to "sl", "cat" to "ca", "vie" to "vi", "tha" to "th", "hin" to "hi",
)

/**
 * shiroikuma fork: what a book states as its language (`dc:language`) as a BCP 47 tag — `en`,
 * `cs`, `ja`, `en-GB` — for "screen_state". Null where the book states none, or something that
 * is no language tag.
 */
internal fun whiteBearLanguageTag(stated: String?): String? {
    val parts = stated?.trim()?.replace('_', '-')?.split('-')?.filter { it.isNotEmpty() } ?: return null
    if (parts.isEmpty() || !Regex("[A-Za-z]{2,3}").matches(parts[0])) return null
    if (parts.drop(1).any { !Regex("[A-Za-z0-9]{1,8}").matches(it) }) return null
    val first = parts[0].lowercase()
    val language = LANGUAGES_OF_THREE[first] ?: first
    if (language == "und" || language == "zxx" || language == "mul") return null
    val tag = java.util.Locale.forLanguageTag((listOf(language) + parts.drop(1)).joinToString("-")).toLanguageTag()
    return tag.takeIf { it.isNotEmpty() && it != "und" }
}

/**
 * shiroikuma fork: marks a piece of the app's own chrome that lies over the text — a bar, the
 * line with the clock and the chapter — so that "screen_state" leaves out the words under it
 * (those whose middle it covers): they cannot be seen in the picture that was taken. A piece that is hidden takes no room and
 * counts for nothing.
 */
fun Modifier.whiteBearOverText(): Modifier = composed {
    val cover = remember { WhiteBearScreenState.Cover() }
    DisposableEffect(cover) {
        WhiteBearScreenState.shows(cover)
        onDispose {
            cover.at = null
            WhiteBearScreenState.left(cover)
        }
    }
    onGloballyPositioned { cover.at = it }
}
