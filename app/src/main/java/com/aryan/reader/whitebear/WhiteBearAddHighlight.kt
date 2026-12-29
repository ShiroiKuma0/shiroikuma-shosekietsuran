package com.aryan.reader.whitebear

import android.content.Context
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.aryan.reader.EPUB_READER_FILE_TYPES
import com.aryan.reader.FolderAnnotationExportWorker
import com.aryan.reader.data.AppDatabase
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.data.RecentFilesRepository
import com.aryan.reader.epub.EpubBook
import com.aryan.reader.paginatedreader.EpubChapterTextIndex
import com.aryan.reader.paginatedreader.SemanticTextBlock
import com.aryan.reader.paginatedreader.whiteBearChapterTextBlocks
import com.aryan.reader.pdf.DocumentFactory
import com.aryan.reader.pdf.PdfHighlightColor
import com.aryan.reader.pdf.PdfUserHighlight
import com.aryan.reader.pdf.PdfiumCoreProvider
import com.aryan.reader.pdf.ReaderDocument
import com.aryan.reader.pdf.data.PageLayoutRepository
import com.aryan.reader.pdf.data.PdfHighlightRepository
import com.aryan.reader.pdf.data.VirtualPage
import com.aryan.reader.pdf.loadCustomHighlightColors
import com.aryan.reader.pdf.mergePdfRectsIntoLines
import com.aryan.reader.pdf.whiteBearHighlightKey
import com.aryan.reader.pdf.whiteBearSelectedText
import com.aryan.reader.readerSurfaceOnAndroid
import com.aryan.reader.shared.EpubAnnotationSerializer
import com.aryan.reader.shared.HighlightColor
import com.aryan.reader.shared.HighlightStyle
import com.aryan.reader.shared.ReaderFeatureSurface
import com.aryan.reader.shared.ReaderLocator
import com.aryan.reader.shared.UserHighlight
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * shiroikuma fork: a highlight made in a screenshot becomes a highlight in the book — the method
 * "add_highlight" of the automation door, asked by 白い熊 自由作業盤 (白い熊, 2026-12-29).
 *
 * 自由作業盤 sends the link it stores in the picture for that highlight ([WhiteBearOpenLink]): the
 * book, the place and the quoted passage. The passage is found as the link finds it — in the
 * chapter or on the page the link names, the words compared without their gaps and hyphens — and
 * stored as one of the book's own highlights, in the form a highlight made by selecting text has.
 *
 * The book need not be on the screen. If it is open in a reader, the highlight goes into the
 * reader's own list, so that it shows at once and the reader's next save keeps it; it is written
 * to the book's store as well, at once, because a reader that is not in front saves late.
 *
 * Only ever one more highlight: nothing of the book is removed or changed, and a passage that is
 * highlighted already is answered with the highlight that is there. Nothing is shown for a
 * failure; the caller files its picture all the same.
 */
object WhiteBearAddHighlight {

    /** The caller waits four seconds. */
    private const val GIVE_UP_MS = 3500L

    /** How long a reader that has just opened the book is waited for to have its highlights. */
    private const val READER_MS = 1000L

    private const val MOST_NOTE = 4000
    private const val TAG = "WhiteBearAddHighlight"

    internal class Wanted(val quote: String?, val line: String?, val argb: Int, val note: String?) {
        /** The passage to look for: the whole quote, then its first line. */
        val passages: List<Pair<String, String>>
            get() = listOfNotNull(quote?.let { "quote" to it }, line?.takeIf { it != quote }?.let { "line" to it })
    }

    private class Refused(val why: String) : Exception(why)

    /** The answer to "add_highlight", from a binder thread. */
    fun answer(context: Context, extras: Bundle?): Bundle {
        val app = context.applicationContext
        val began = SystemClock.elapsedRealtime()
        // The work is this app's own from here: the files of the book are opened as the app.
        val caller = Binder.clearCallingIdentity()
        return try {
            (runBlocking { withTimeoutOrNull(GIVE_UP_MS) { add(app, extras) } }
                ?: error("no answer within $GIVE_UP_MS ms"))
                .apply { putInt("took_ms", (SystemClock.elapsedRealtime() - began).toInt()) }
        } catch (refused: Refused) {
            error(refused.why)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "add_highlight failed")
            error("failed:${e.javaClass.simpleName}")
        } finally {
            Binder.restoreCallingIdentity(caller)
        }
    }

    /** No answer may hold the word by which the caller tells a door that has no such method. */
    private fun error(reason: String) = Bundle().apply {
        putString("result", if (reason.contains("unknown", ignoreCase = true)) "ERROR:failed" else "ERROR:$reason")
    }

    private fun done(id: String, added: Boolean, matched: String) = Bundle().apply {
        putString("result", "OK")
        putString("highlight_id", id)
        putBoolean("added", added)
        putString("matched", matched)
    }

    private suspend fun add(context: Context, extras: Bundle?): Bundle {
        val link = extras?.getString("link")?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?.let { WhiteBearOpenLink.parse(it) } ?: return error("bad link")
        if (link.quote == null && link.line == null) return error("no passage")
        val wanted = Wanted(
            quote = link.quote,
            line = link.line,
            argb = colour(extras.getString("colour")),
            note = extras.getString("note")?.trim()?.takeIf { it.isNotEmpty() }?.take(MOST_NOTE),
        )
        val store = RecentFilesRepository(context)
        val item = book(store, link) ?: return error("book not in the library")
        return when {
            item.type in EPUB_READER_FILE_TYPES -> epub(context, store, item, link, wanted)
            item.type.readerSurfaceOnAndroid() == ReaderFeatureSurface.PDF_VIEWER -> pdf(context, store, item, link, wanted)
            else -> error("no text in this kind of book")
        }
    }

    /** `#RRGGBB`, opaque; the marker's yellow where none is given. */
    internal fun colour(given: String?): Int {
        val hex = given?.trim()?.removePrefix("#")?.takeIf { it.length == 6 }?.toIntOrNull(16) ?: 0xFFF000
        return 0xFF000000.toInt() or hex
    }

    /** The book the link names, as the link itself finds it; from the store where no screen is alive. */
    private suspend fun book(store: RecentFilesRepository, link: WhiteBearOpenLink.Link): RecentFileItem? {
        link.book?.let { id -> store.getFileByBookId(id)?.let { return it } }
        val library = WhiteBearScreenState.state()?.rawLibraryFiles?.takeIf { it.isNotEmpty() } ?: store.getAllFilesForSync()
        return whiteBearLinkBook(library, link)
    }

    // --- a book of the EPUB reader ---

    /** A chapter's text as [EpubChapterTextIndex] lays it out: each block, then one gap. */
    internal class Chapter(val number: Int, val blocks: List<SemanticTextBlock>, val index: EpubChapterTextIndex) {
        val starts = IntArray(blocks.size)
        val text: String

        init {
            val all = StringBuilder()
            blocks.forEachIndexed { i, block ->
                starts[i] = all.length
                all.append(block.text).append(' ')
            }
            text = all.toString()
        }

        fun blockAt(position: Int): Int {
            val found = starts.binarySearch(position)
            return if (found >= 0) found else -found - 2
        }

        /** Where in [text] the place a link names is, to choose among several equal passages. */
        fun near(link: WhiteBearOpenLink.Link): Int? {
            link.block?.let { wanted ->
                val i = blocks.indexOfFirst { it.blockIndex == wanted }
                if (i >= 0) {
                    val within = (link.offset ?: blocks[i].startCharOffsetInSource) - blocks[i].startCharOffsetInSource
                    return starts[i] + within.coerceIn(0, blocks[i].text.length)
                }
            }
            val cfi = link.cfi?.substringBefore('|') ?: return null
            val i = blocks.indexOfFirst { it.cfi != null && it.cfi == cfi.substringBefore(':') }
            if (i < 0) return null
            return starts[i] + (cfi.substringAfter(':', "").toIntOrNull() ?: 0).coerceIn(0, blocks[i].text.length)
        }
    }

    private suspend fun epub(
        context: Context,
        store: RecentFilesRepository,
        item: RecentFileItem,
        link: WhiteBearOpenLink.Link,
        wanted: Wanted,
    ): Bundle {
        val bookId = item.bookId
        val state = WhiteBearScreenState.state()
        val open: EpubBook? = state?.selectedEpubBook?.takeIf { state.selectedBookId == bookId }
        val first = link.chapter
            ?: withContext(Dispatchers.IO) {
                runCatching { AppDatabase.getDatabase(context).readingProgressDao().getByBookId(bookId) }.getOrNull()
            }?.lastChapterIndex
            ?: item.lastChapterIndex
            ?: return error("no place")
        val converter = WhiteBearScreenState.converterFor(context, bookId)
        val chapters = HashMap<Int, Chapter?>()
        suspend fun chapter(number: Int): Chapter? = chapters.getOrPut(number) {
            if (number < 0 || (open != null && number > open.chapters.lastIndex)) return@getOrPut null
            val blocks = converter.whiteBearChapterBlocks(open, number, bookId) ?: return@getOrPut null
            val index = EpubChapterTextIndex.of(number, blocks) ?: return@getOrPut null
            Chapter(number, whiteBearChapterTextBlocks(blocks), index)
        }

        var made: UserHighlight? = null
        var matched = ""
        search@ for ((kind, passage) in wanted.passages) {
            // The chapter the link names; a screen can show the end of one and the start of the next.
            for (number in listOf(first, first + 1, first - 1)) {
                val here = chapter(number) ?: continue
                made = highlight(here, link, passage, wanted) ?: continue
                matched = kind
                break@search
            }
        }
        if (made == null) {
            // Nothing is known of the chapter while the book is closed and the reader never indexed it.
            return error(if (open == null && chapters.values.all { it == null }) "book not open" else "passage not found")
        }
        val highlight = made

        fun same(other: UserHighlight) = other.id == highlight.id ||
            (other.chapterIndex == highlight.chapterIndex &&
                (other.cfi == highlight.cfi || other.locator.sameLocation(highlight.locator)))

        val live = WhiteBearLiveHighlights.epub(bookId)
        if (live != null) {
            val stored = EpubAnnotationSerializer.parseHighlightsJson(store.getFileByBookId(bookId)?.highlightsJson)
            if (stored.isNotEmpty()) awaitFilled { live.isNotEmpty() }
            val there = withContext(Dispatchers.Main) {
                val there = live.firstOrNull(::same)
                if (there == null) live.add(highlight)
                there
            }
            if (there != null) return done(there.id, false, matched)
            // At once, and not only at the reader's next save: a reader that is not in front saves late.
            store.updateHighlights(bookId, EpubAnnotationSerializer.highlightsToJson(withContext(Dispatchers.Main) { live.toList() }))
            return done(highlight.id, true, matched)
        }
        val stored = EpubAnnotationSerializer.parseHighlightsJson(store.getFileByBookId(bookId)?.highlightsJson)
        stored.firstOrNull(::same)?.let { return done(it.id, false, matched) }
        store.updateHighlights(bookId, EpubAnnotationSerializer.highlightsToJson(stored + highlight))
        return done(highlight.id, true, matched)
    }

    /** The highlight of [passage] in [chapter], in the form a selection there is stored in; null where it is not. */
    internal fun highlight(chapter: Chapter, link: WhiteBearOpenLink.Link, passage: String, wanted: Wanted): UserHighlight? {
        val whole = whiteBearQuoteFound(chapter.text, passage).whole
        if (whole.isEmpty()) return null
        val near = chapter.near(link)
        val range = if (near == null) whole.first() else whole.minBy { abs(it.first - near) }
        val start = range.first
        val end = range.last + 1
        val from = chapter.blockAt(start)
        val to = chapter.blockAt(range.last)
        if (from !in chapter.blocks.indices || to !in chapter.blocks.indices) return null
        fun anchor(byCfi: Boolean) = chapter.index.anchorForSelection(
            startBlockIndex = chapter.blocks[from].blockIndex,
            startBlockCfi = chapter.blocks[from].cfi.takeIf { byCfi },
            startFragmentSourceStart = chapter.blocks[from].startCharOffsetInSource,
            startLocal = start - chapter.starts[from],
            endBlockIndex = chapter.blocks[to].blockIndex,
            endBlockCfi = chapter.blocks[to].cfi.takeIf { byCfi },
            endFragmentSourceStart = chapter.blocks[to].startCharOffsetInSource,
            endLocal = end - chapter.starts[to],
        )?.takeIf { it.absoluteStart == start && it.absoluteEnd == end }
        val anchor = anchor(byCfi = true) ?: anchor(byCfi = false) ?: return null
        val text = chapter.text.substring(start, end)
        val cfi = chapter.index.cfiFor(anchor) ?: "wb:${chapter.number}:$start:$end"
        val locator = ReaderLocator(
            chapterIndex = chapter.number,
            startOffset = anchor.absoluteStart,
            endOffset = anchor.absoluteEnd,
            blockIndex = anchor.segments.firstOrNull()?.blockIndex,
            charOffset = anchor.absoluteStart,
            textQuote = text,
            cfi = cfi,
        )
        // Through the reader's own way of adding one, for the id it gives a highlight of this place.
        val list = ArrayList<UserHighlight>()
        EpubAnnotationSerializer.processAndAddHighlight(
            newCfi = cfi,
            newText = text,
            newColor = HighlightColor.YELLOW,
            chapterIndex = chapter.number,
            currentList = list,
            locator = locator,
            newColorArgb = wanted.argb,
            newStyle = HighlightStyle.BACKGROUND,
        )
        return list.firstOrNull()?.recoloredTo(wanted.argb)?.copy(note = wanted.note)
    }

    // --- a book of the PDF viewer: PDF, DjVu ---

    /** A part of the passage on one page: the page as it is shown, and the letters of the file's page. */
    private class Part(val shown: Int, val start: Int, val end: Int, val text: String, val bounds: List<android.graphics.RectF>)

    private suspend fun pdf(
        context: Context,
        store: RecentFilesRepository,
        item: RecentFileItem,
        link: WhiteBearOpenLink.Link,
        wanted: Wanted,
    ): Bundle {
        val bookId = item.bookId
        val live = WhiteBearLiveHighlights.pdf(bookId)
        var own: ReaderDocument? = null
        val document = live?.document?.invoke() ?: run {
            val uri = item.uriString?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return error("cannot open the book")
            val core = PdfiumCoreProvider.coreOrNull ?: return error("cannot open the book")
            try {
                DocumentFactory.loadDocument(context, uri, item.type, null, core).also { own = it }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Timber.tag(TAG).w(e, "The book could not be opened")
                return error("cannot open the book")
            }
        }
        val (parts, matched) = try {
            var found: List<Part>? = null
            var kind = ""
            val pages = Pages(context, bookId, document)
            for ((name, passage) in wanted.passages) {
                found = pages.parts(link.page ?: item.lastPage, passage) ?: continue
                kind = name
                break
            }
            (found ?: return error("passage not found")) to kind
        } finally {
            withContext(Dispatchers.IO) { runCatching { own?.close() } }
        }

        // The nearest of the reader's four colours, as the reader itself has them set.
        val slots = loadCustomHighlightColors(context)
        val slot = PdfHighlightColor.entries.minBy { distance((slots[it] ?: it.color).toArgb(), wanted.argb) }
        val key = UUID.randomUUID().toString()
        val made = parts.mapIndexed { n, part ->
            PdfUserHighlight(
                id = if (n == 0) key else "$key~${UUID.randomUUID().toString().take(8)}",
                pageIndex = part.shown,
                bounds = part.bounds,
                color = slot,
                colorArgb = (slots[slot] ?: slot.color).toArgb(),
                text = part.text,
                range = part.start to part.end,
                note = wanted.note.takeIf { n == 0 },
            )
        }
        val head = made.first()

        fun same(other: PdfUserHighlight) = other.pageIndex == head.pageIndex && other.range == head.range

        val repository = PdfHighlightRepository(context)
        if (live != null) {
            if (repository.loadHighlights(bookId).isNotEmpty()) awaitFilled { live.highlights.isNotEmpty() }
            val there = withContext(Dispatchers.Main) {
                val there = live.highlights.firstOrNull(::same)
                if (there == null) live.highlights.addAll(made)
                there
            }
            if (there != null) return done(whiteBearHighlightKey(there.id), false, matched)
            repository.saveHighlights(bookId, withContext(Dispatchers.Main) { live.highlights.toList() })
            committed(context, item)
            return done(key, true, matched)
        }
        val stored = repository.loadHighlights(bookId)
        stored.firstOrNull(::same)?.let { return done(whiteBearHighlightKey(it.id), false, matched) }
        repository.saveHighlights(bookId, stored + made)
        committed(context, item)
        return done(key, true, matched)
    }

    /** The pages of a document as they are shown, each with the page of the file it stands for. */
    private class Pages(val context: Context, val bookId: String, val document: ReaderDocument) {
        private var count = -1
        private var layout: List<VirtualPage>? = null
        private val texts = HashMap<Int, String>()

        private suspend fun count(): Int {
            if (count < 0) count = document.getPageCount()
            return count
        }

        /** The page of the file behind the page shown as [shown]; a page put in by hand has none. */
        private suspend fun inFile(shown: Int): Int? {
            val pages = layout ?: PageLayoutRepository(context).loadLayout(bookId, count()).also { layout = it }
            if (pages.isEmpty()) return shown.takeIf { it in 0 until count() }
            return (pages.getOrNull(shown) as? VirtualPage.PdfPage)?.pdfIndex?.takeIf { it in 0 until count() }
        }

        private suspend fun text(page: Int): String = texts.getOrPut(page) {
            document.openPage(page)?.use { opened ->
                opened.openTextPage().use { letters ->
                    val length = letters.textPageCountChars()
                    if (length > 0) letters.textPageGetText(0, length) else null
                }
            }.orEmpty()
        }

        private suspend fun part(shown: Int, range: IntRange): Part? {
            val page = inFile(shown) ?: return null
            return document.openPage(page)?.use { opened ->
                opened.openTextPage().use { letters ->
                    val start = range.first
                    val end = range.last + 1
                    val text = whiteBearSelectedText(letters.textPageGetText(start, end - start) ?: return@use null)
                    val rects = letters.textPageGetRectsForRanges(intArrayOf(start, end - start))?.map { it.rect }.orEmpty()
                    Part(shown, start, end, text, mergePdfRectsIntoLines(rects))
                }
            }
        }

        /**
         * [passage] on the page shown as [named] or beside it: whole on one page, or begun at the
         * foot of one and ended at the head of the next. Without a page, the book is gone through.
         */
        suspend fun parts(named: Int?, passage: String): List<Part>? {
            val around = if (named != null) listOf(named, named + 1, named - 1) else (0 until (layout?.size ?: count())).toList()
            for (shown in around) {
                val page = inFile(shown) ?: continue
                val whole = whiteBearQuoteFound(text(page), passage, byLines = true).whole.firstOrNull() ?: continue
                return listOfNotNull(part(shown, whole)).takeIf { it.isNotEmpty() }
            }
            if (named == null) return null
            val letters = whiteBearQuoteLetters(passage)
            for (shown in listOf(named, named - 1)) {
                val page = inFile(shown) ?: continue
                val next = inFile(shown + 1) ?: continue
                val head = whiteBearQuoteFound(text(page), passage, byLines = true).head ?: continue
                val tail = whiteBearQuoteFound(text(next), passage, byLines = true).tail ?: continue
                // The two pieces are the passage only if nothing of it is missing between them.
                val held = whiteBearQuoteLetters(text(page).substring(head.first, head.last + 1)) +
                    whiteBearQuoteLetters(text(next).substring(tail.first, tail.last + 1))
                if (held != letters) continue
                return listOf(part(shown, head) ?: continue, part(shown + 1, tail) ?: continue)
            }
            return null
        }
    }

    private fun distance(a: Int, b: Int): Int {
        val red = Color(a).red - Color(b).red
        val green = Color(a).green - Color(b).green
        val blue = Color(a).blue - Color(b).blue
        return ((red * red + green * green + blue * blue) * 1_000_000).toInt()
    }

    /** As the viewer says after it has saved: the copy in the book's linked directory is due. */
    private suspend fun committed(context: Context, item: RecentFileItem) {
        runCatching {
            val model = WhiteBearScreenState.model()
            if (model != null) {
                model.onPdfSidecarsCommitted(item.bookId, "automation_add_highlight", immediate = false)
            } else if (item.sourceFolderUri != null) {
                FolderAnnotationExportWorker.markPending(context, item.bookId, "automation_add_highlight")
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    /**
     * A reader that has only just opened the book fills its list a moment later; a highlight put
     * into the empty list would stand in the place of those the book has. So it is waited for,
     * and the call refused if they do not come.
     */
    private suspend fun awaitFilled(filled: () -> Boolean) {
        val waited = withTimeoutOrNull(READER_MS) {
            while (!withContext(Dispatchers.Main) { filled() }) delay(100)
            true
        }
        if (waited == null) throw Refused("busy")
    }
}

/**
 * shiroikuma fork: the lists of highlights the readers that are open hold, so that the automation
 * door's "add_highlight" puts a new one where the reader itself keeps them
 * ([WhiteBearAddHighlight]). A reader names its list while it is composed; nothing is kept of a
 * reader that is gone.
 */
object WhiteBearLiveHighlights {
    class Pdf(val highlights: SnapshotStateList<PdfUserHighlight>, val document: () -> ReaderDocument?)

    private val epubs = HashMap<String, SnapshotStateList<UserHighlight>>()
    private val pdfs = HashMap<String, Pdf>()

    fun epub(bookId: String): SnapshotStateList<UserHighlight>? = synchronized(this) { epubs[bookId] }

    fun pdf(bookId: String): Pdf? = synchronized(this) { pdfs[bookId] }

    internal fun shows(bookId: String, highlights: SnapshotStateList<UserHighlight>) = synchronized(this) {
        epubs[bookId] = highlights
    }

    internal fun left(bookId: String, highlights: SnapshotStateList<UserHighlight>) = synchronized(this) {
        if (epubs[bookId] === highlights) epubs.remove(bookId)
    }

    internal fun shows(bookId: String, reader: Pdf) = synchronized(this) {
        pdfs[bookId] = reader
    }

    internal fun left(bookId: String, reader: Pdf) = synchronized(this) {
        if (pdfs[bookId] === reader) pdfs.remove(bookId)
    }
}

/** The EPUB reader's list of highlights for [bookId], known to the automation door while it is composed. */
@Composable
fun WhiteBearLiveEpubHighlights(bookId: String, highlights: SnapshotStateList<UserHighlight>) {
    DisposableEffect(bookId, highlights) {
        WhiteBearLiveHighlights.shows(bookId, highlights)
        onDispose { WhiteBearLiveHighlights.left(bookId, highlights) }
    }
}

/** The PDF viewer's list of highlights for [bookId] and its open document, known to the automation door. */
@Composable
fun WhiteBearLivePdfHighlights(bookId: String?, highlights: SnapshotStateList<PdfUserHighlight>, document: () -> ReaderDocument?) {
    DisposableEffect(bookId, highlights) {
        val reader = WhiteBearLiveHighlights.Pdf(highlights, document)
        if (bookId != null) WhiteBearLiveHighlights.shows(bookId, reader)
        onDispose { if (bookId != null) WhiteBearLiveHighlights.left(bookId, reader) }
    }
}
