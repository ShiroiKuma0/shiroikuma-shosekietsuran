package com.aryan.reader.pdf

import android.graphics.Rect
import com.aryan.reader.whitebear.whiteBearQuoteRanges
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * shiroikuma fork: where the passage a link asks to be marked stands on a page of a PDF, in the
 * pixels of the page as it is shown ([width] by [height], turned by [rotation]) — the way the
 * page finds the hits of its search, but for the whole passage: over the ends of its lines, and
 * for the part of it this page holds where it goes on overleaf
 * ([com.aryan.reader.whitebear.WhiteBearQuoteMark]). Empty where the page does not have it.
 */
internal suspend fun whiteBearQuoteRects(
    document: ReaderDocument,
    pdfPageIndex: Int,
    quote: String,
    width: Int,
    height: Int,
    rotation: Int,
): List<Rect> {
    if (width <= 0 || height <= 0) return emptyList()
    return try {
        document.openPage(pdfPageIndex)?.use { page ->
            page.openTextPage().use { letters ->
                val count = letters.textPageCountChars()
                val text = if (count > 0) letters.textPageGetText(0, count) else null
                if (text.isNullOrBlank()) return@use emptyList<Rect>()
                whiteBearQuoteRanges(text, quote, byLines = true).flatMap { range ->
                    letters.textPageGetRectsForRanges(intArrayOf(range.first, range.last - range.first + 1))
                        ?.map { it.rect }.orEmpty()
                }.mapNotNull { box ->
                    page.mapRectToDevice(0, 0, width, height, rotation, box)
                        .takeIf { it.width() > 0 && it.height() > 0 }
                }
            }
        }.orEmpty()
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Timber.e(e, "Failed to find the quoted passage on page $pdfPageIndex")
        emptyList()
    }
}
