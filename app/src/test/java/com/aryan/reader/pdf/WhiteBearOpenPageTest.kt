package com.aryan.reader.pdf

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import io.legere.pdfiumandroid.api.Bookmark
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** The pages here close as the real ones do: each takes the lock of the PDF engine by itself. */
class WhiteBearOpenPageTest {
    private val log = mutableListOf<String>()

    private inner class Letters(val index: Int) : ReaderTextPage {
        override suspend fun textPageCountChars() = PdfiumEngineProvider.withPdfium { index }
        override suspend fun textPageGetText(startIndex: Int, count: Int): String? = null
        override suspend fun textPageGetRectsForRanges(ranges: IntArray): List<ReaderTextRect>? = null
        override suspend fun textPageGetCharIndexAtPos(x: Double, y: Double, xTolerance: Double, yTolerance: Double) = -1
        override suspend fun textPageGetCharBox(index: Int): RectF? = null
        override suspend fun textPageGetUnicode(index: Int) = 0
        override suspend fun loadWebLink(): ReaderWebLinks? = null
        override fun close() = PdfiumEngineProvider.withPdfiumBlocking { log += "letters $index closed"; Unit }
    }

    private inner class Page(val index: Int) : ReaderPage {
        override suspend fun getPageWidthPoint() = 0
        override suspend fun getPageHeightPoint() = 0
        override suspend fun getPageRotation() = 0
        override suspend fun renderPageBitmap(bitmap: Bitmap, startX: Int, startY: Int, drawSizeX: Int, drawSizeY: Int, renderAnnot: Boolean) = Unit
        override suspend fun mapRectToDevice(startX: Int, startY: Int, sizeX: Int, sizeY: Int, rotate: Int, coords: RectF) = Rect()
        override suspend fun mapDeviceCoordsToPage(startX: Int, startY: Int, sizeX: Int, sizeY: Int, rotate: Int, deviceX: Int, deviceY: Int) = PointF()
        override suspend fun openTextPage(): ReaderTextPage = PdfiumEngineProvider.withPdfium { Letters(index) }
        override suspend fun getLinks(): List<ReaderLink> = emptyList()
        override fun getNativePointer() = 0L
        override fun close() = PdfiumEngineProvider.withPdfiumBlocking { log += "page $index closed"; Unit }
    }

    private val document = object : ReaderDocument {
        override suspend fun getPageCount() = 20
        override suspend fun openPage(pageIndex: Int): ReaderPage? =
            PdfiumEngineProvider.withPdfium { log += "open $pageIndex"; Page(pageIndex) }
        override suspend fun getTableOfContents(): List<Bookmark> = emptyList()
        override fun close() = Unit
    }

    @Test
    fun `a drag over pages ends without the engine waiting for itself`() {
        val thread = Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }
        val found = thread.submit<List<Int?>> {
            runBlocking {
                val open = WhiteBearOpenPage(document)
                val found = listOf(13, 13, 14).map { index -> open.read(index) { _, letters -> letters.textPageCountChars() } }
                open.close()
                open.close()
                // The engine is free again for the next selection.
                found + PdfiumEngineProvider.withPdfium { 0 }
            }
        }.get(10, TimeUnit.SECONDS)
        assertEquals(listOf(13, 13, 14, 0), found)
        assertEquals(
            listOf("open 13", "letters 13 closed", "page 13 closed", "open 14", "letters 14 closed", "page 14 closed"), log
        )
    }
}
