package com.aryan.reader.whitebear

import android.content.Intent
import android.net.Uri
import com.aryan.reader.MainViewModel
import com.aryan.reader.R
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.shared.ReaderLocator
import com.aryan.reader.shared.search.SharedGlobalSearchHit
import com.aryan.reader.shared.search.SharedLibrarySearchDeepLink
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * shiroikuma fork: the link that opens a book of the library at a place and marks a quote —
 *
 *     shiroikuma-shosekietsuran://open?book=…&type=…&file=…&title=…&chapter=…&cfi=…&block=…
 *         &offset=…&page=…&progress=…&quote=…&line=…
 *
 * 自由作業盤 stores it in a screenshot it took of this app, with the values "screen_state" gave
 * ([WhiteBearScreenState]); 書類管理 opens it. Every parameter but `book` may be missing, and one
 * that is not known is passed over, so that the link can grow.
 *
 * The link comes out of a picture and is not trusted. It can name a book of the library and a
 * place in it, and nothing else: no path is taken from it, nothing is imported, nothing is
 * changed. The book is opened at the place in its ordinary reading view — no search comes with
 * it — and the quoted passage is marked there for a while ([WhiteBearQuoteMark]); the place the
 * reader had stored is kept in its jump history as the way back. A passage that is not found
 * leaves the book open at the place the link names.
 */
object WhiteBearOpenLink {
    const val SCHEME = "shiroikuma-shosekietsuran"
    const val HOST = "open"

    /** How long the library may take to be there when the link starts the app. */
    private const val LIBRARY_MS = 5000L

    /** The mark of a hit that comes from a link, in a field the readers do not read. */
    const val LINK_CHUNK = -7

    class Link(
        val book: String?,
        val type: String?,
        val file: String?,
        val title: String?,
        val chapter: Int?,
        val cfi: String?,
        val block: Int?,
        val offset: Int?,
        val page: Int?,
        val quote: String?,
        val line: String?,
    ) {
        /** Whether it names a place, and not only a book. */
        val hasPlace: Boolean
            get() = chapter != null || cfi != null || block != null || page != null
    }

    fun takes(intent: Intent?): Boolean {
        val uri = intent?.data ?: return false
        return intent.action == Intent.ACTION_VIEW && uri.scheme == SCHEME && uri.host == HOST
    }

    fun parse(uri: Uri): Link? {
        if (uri.scheme != SCHEME || uri.host != HOST || !uri.isHierarchical) return null
        fun text(name: String, most: Int): String? = runCatching { uri.getQueryParameter(name) }.getOrNull()
            ?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotEmpty() }?.take(most)
        fun number(name: String): Int? = text(name, 12)?.toIntOrNull()?.takeIf { it >= 0 }
        return Link(
            book = text("book", 300),
            type = text("type", 40),
            file = text("file", 300),
            title = text("title", 300),
            chapter = number("chapter"),
            // A CFI of this reader: steps and a letter offset, nothing else.
            cfi = text("cfi", 300)?.takeIf { Regex("[/0-9:|\\[\\]!,.A-Za-z_-]+").matches(it) },
            block = number("block"),
            offset = number("offset"),
            page = number("page"),
            quote = text("quote", 1200),
            line = text("line", 200),
        )
    }

    /** Opens what [uri] names. Called on the main thread; waits for the library when the app has just started. */
    suspend fun open(viewModel: MainViewModel, uri: Uri?) {
        val context = viewModel.getApplication<android.app.Application>()
        WhiteBearQuoteMark.clear()
        val link = uri?.let { parse(it) }
        if (link == null || (link.book == null && link.file == null && link.title == null)) {
            viewModel.showBanner(context.getString(R.string.wb_link_no_book), isError = true)
            return
        }
        val library = withTimeoutOrNull(LIBRARY_MS) {
            viewModel.uiState.first { it.rawLibraryFiles.isNotEmpty() }.rawLibraryFiles
        } ?: viewModel.uiState.value.rawLibraryFiles
        val item = whiteBearLinkBook(library, link)
        if (item == null) {
            viewModel.showBanner(
                context.getString(R.string.wb_link_book_not_found, link.title ?: link.file ?: link.book.orEmpty()),
                isError = true,
            )
            return
        }
        WhiteBearQuoteMark.mark(link.quote ?: link.line)
        if (!link.hasPlace) {
            // Only a book, or a book and a passage: it opens where it was left.
            viewModel.onRecentFileClicked(item)
            return
        }
        val hit = SharedGlobalSearchHit(
            bookId = item.bookId,
            chunkIndex = LINK_CHUNK,
            locator = ReaderLocator(
                chapterIndex = link.chapter,
                pageIndex = link.page,
                blockIndex = link.block,
                charOffset = link.offset,
                textQuote = link.quote ?: link.line,
                cfi = link.cfi,
            ),
            snippet = link.quote ?: link.line.orEmpty(),
            score = 1.0,
            chapterIndex = link.chapter,
            pageIndex = link.page,
        )
        viewModel.whiteBearOpenAtPlace(item, hit, "")
    }
}

/** Whether the reader was sent here by a link: it then opens no search, and marks the quoted passage itself. */
fun SharedLibrarySearchDeepLink.whiteBearIsLink(): Boolean = hit.chunkIndex == WhiteBearOpenLink.LINK_CHUNK

/**
 * The book of the library a link names: by its id, else by its file name, else by its title —
 * and of the link's type where several fit. Nothing outside the library can be named.
 */
internal fun whiteBearLinkBook(library: List<RecentFileItem>, link: WhiteBearOpenLink.Link): RecentFileItem? {
    fun pick(found: List<RecentFileItem>): RecentFileItem? =
        found.firstOrNull { link.type != null && it.type.name == link.type } ?: found.firstOrNull()
    link.book?.let { id -> library.firstOrNull { it.bookId == id }?.let { return it } }
    link.file?.let { name -> pick(library.filter { it.displayName == name })?.let { return it } }
    link.title?.let { title ->
        pick(library.filter { it.customName == title || it.title == title || it.displayName == title })?.let { return it }
    }
    return null
}
