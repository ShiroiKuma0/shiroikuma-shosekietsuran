package com.aryan.reader.pdf

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * shiroikuma fork: the page under a dragged handle, kept open from one move to the next.
 *
 * Closing a page takes the lock of the PDF engine by itself. It must never be done while that lock
 * is held: the engine would wait for itself, and with it every page and every later selection.
 */
internal class WhiteBearOpenPage(private val document: ReaderDocument) {
    private class Opened(val index: Int, val page: ReaderPage, val letters: ReaderTextPage)

    private val turn = Mutex()
    private var opened: Opened? = null

    /** What [read] finds on the page [index]; null where the page cannot be opened. */
    suspend fun <T> read(index: Int, read: suspend (ReaderPage, ReaderTextPage) -> T): T? = turn.withLock {
        if (opened?.index != index) {
            closeOpened()
            val page = document.openPage(index) ?: return@withLock null
            opened = Opened(index, page, page.openTextPage())
        }
        opened?.let { PdfiumEngineProvider.withPdfium { read(it.page, it.letters) } }
    }

    suspend fun close() = turn.withLock { closeOpened() }

    private fun closeOpened() {
        val old = opened ?: return
        opened = null
        runCatching { old.letters.close() }
        runCatching { old.page.close() }
    }
}
