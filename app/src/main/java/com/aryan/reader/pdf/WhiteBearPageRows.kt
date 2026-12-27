package com.aryan.reader.pdf

import com.aryan.reader.pdf.data.VirtualPage
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

// shiroikuma fork: two pages side by side in vertical scrolling. The reader stacks its pages; here
// they are put into rows of one or two first. This file is arithmetic only - no Android, no
// composables - so that the whole of it is covered by plain unit tests.
//
// Which pages belong together comes from the file where it says so: 白い熊 走査 writes one letter a
// page into the Info dictionary ("/SKSides (SLRLR…)") - L and R for the two pages of a
// photographed spread, S for a page that stands alone. A file without that mark is paired by
// position.

/** The side of a page in the book it was scanned from. */
internal enum class WhiteBearPageSide { LEFT, RIGHT, SINGLE }

/**
 * The sides out of the mark of a file, one a PDF page, or null where the mark does not fit the
 * file: another length than the page count, or another letter than S, L, R. Such a mark is
 * ignored as a whole, since a file changed by another program may have lost or gained pages.
 */
internal fun parseWhiteBearPageSides(mark: String?, pdfPageCount: Int): List<WhiteBearPageSide>? {
    if (mark == null || pdfPageCount <= 0 || mark.length != pdfPageCount) return null
    return mark.map { letter ->
        when (letter) {
            'L' -> WhiteBearPageSide.LEFT
            'R' -> WhiteBearPageSide.RIGHT
            'S' -> WhiteBearPageSide.SINGLE
            else -> return null
        }
    }
}

/**
 * The sides of the pages as the reader counts them. The mark counts the pages of the file; a
 * blank page added in the reader is a single page, and one standing between a left page and its
 * right page parts the two. Null where the entries do not fit [pageCount].
 */
internal fun whiteBearDisplaySides(
    fileSides: List<WhiteBearPageSide>,
    virtualPages: List<VirtualPage>,
    pageCount: Int,
): List<WhiteBearPageSide>? {
    if (virtualPages.isEmpty()) return fileSides.takeIf { it.size == pageCount }
    if (virtualPages.size != pageCount) return null
    return virtualPages.map { page ->
        when (page) {
            is VirtualPage.PdfPage -> fileSides.getOrNull(page.pdfIndex) ?: WhiteBearPageSide.SINGLE
            is VirtualPage.BlankPage -> WhiteBearPageSide.SINGLE
        }
    }
}

/**
 * How the pages on the screen are to be put into rows.
 *
 * [sides] has one entry a page as the reader counts them (a blank page added in the reader is a
 * single page), or is null for a file without the mark, which is paired by position:
 * [firstPageAlone] then leaves the cover by itself. [rightToLeft] is the reading direction of the
 * book, where the page that comes first stands on the right.
 */
internal data class WhiteBearRowsSpec(
    val sides: List<WhiteBearPageSide>?,
    val rightToLeft: Boolean,
    val firstPageAlone: Boolean,
)

/** One row: two pages, [left] and [right] as they stand on the screen, or one page at its [side]. */
internal sealed class WhiteBearRow {
    data class Pair(val left: Int, val right: Int) : WhiteBearRow()
    data class One(val page: Int, val side: WhiteBearPageSide) : WhiteBearRow()
}

/**
 * The rows of a book of [pageCount] pages.
 *
 * With the mark, a row of two is a page of the side that comes first directly followed by a page
 * of the other side - L then R, or R then L in a book read from the right. Every other page is a
 * row of its own and keeps its side, so that a left page whose mate is missing still stands on
 * the left.
 */
internal fun whiteBearRows(pageCount: Int, spec: WhiteBearRowsSpec): List<WhiteBearRow> {
    if (pageCount <= 0) return emptyList()
    val rows = ArrayList<WhiteBearRow>(pageCount)
    val sides = spec.sides?.takeIf { it.size == pageCount }
    var page = 0
    if (sides != null) {
        val first = if (spec.rightToLeft) WhiteBearPageSide.RIGHT else WhiteBearPageSide.LEFT
        val second = if (spec.rightToLeft) WhiteBearPageSide.LEFT else WhiteBearPageSide.RIGHT
        while (page < pageCount) {
            if (sides[page] == first && sides.getOrNull(page + 1) == second) {
                rows += pairInReadingOrder(page, spec.rightToLeft)
                page += 2
            } else {
                rows += WhiteBearRow.One(page, sides[page])
                page += 1
            }
        }
        return rows
    }
    if (spec.firstPageAlone) {
        rows += WhiteBearRow.One(0, WhiteBearPageSide.SINGLE)
        page = 1
    }
    while (page < pageCount) {
        if (page + 1 < pageCount) {
            rows += pairInReadingOrder(page, spec.rightToLeft)
            page += 2
        } else {
            // The last page of an odd count stands where the first of a pair would.
            rows += WhiteBearRow.One(page, if (spec.rightToLeft) WhiteBearPageSide.RIGHT else WhiteBearPageSide.LEFT)
            page += 1
        }
    }
    return rows
}

private fun pairInReadingOrder(first: Int, rightToLeft: Boolean): WhiteBearRow.Pair =
    if (rightToLeft) WhiteBearRow.Pair(left = first + 1, right = first) else WhiteBearRow.Pair(left = first, right = first + 1)

/**
 * For every page the page it shares its row with, or -1 where it stands alone - what the header
 * needs to name both pages of a row.
 */
internal fun whiteBearRowMates(pageCount: Int, spec: WhiteBearRowsSpec): IntArray {
    val mates = IntArray(pageCount.coerceAtLeast(0)) { -1 }
    for (row in whiteBearRows(pageCount, spec)) {
        if (row is WhiteBearRow.Pair) {
            mates[row.left] = row.right
            mates[row.right] = row.left
        }
    }
    return mates
}

/** "48–49/193" for a page that shares its row with [mate], "48/193" for one alone ([mate] below 0). */
internal fun whiteBearRowLabel(pageIndex: Int, mate: Int, pageCount: Int): String {
    val page = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    return if (mate < 0 || mate == page) "${page + 1}/$pageCount" else "${minOf(page, mate) + 1}–${maxOf(page, mate) + 1}/$pageCount"
}

/**
 * Whether a page stands on the left of its row - the left page of two, or a left page alone.
 * A page that fills the width or is centred does not.
 */
internal fun whiteBearPageIsOnLeft(page: PdfPageLayout, viewportWidthPx: Int): Boolean =
    page.xPx + page.widthPx < viewportWidthPx && page.xPx + page.widthPx / 2f < viewportWidthPx / 2f

/** Where one page stands, in the pixels of the document at zoom 1. */
internal data class WhiteBearPagePlacement(
    val pageIndex: Int,
    val xPx: Int,
    val topPx: Int,
    val widthPx: Int,
    val heightPx: Int,
    /** False for the earlier page of a row of two: the gap under a row is drawn once. */
    val endsRow: Boolean,
)

internal data class WhiteBearRowLayout(
    /** In page order, which the reader's search for the visible pages relies on. */
    val pages: List<WhiteBearPagePlacement>,
    val totalHeightPx: Int,
    /** The height of a usual row; the zoom at which one row fits the screen comes from it. */
    val usualRowHeightPx: Int,
)

/**
 * Lays the rows out from the top.
 *
 * One scale holds for the whole book, as the pages of a real book have one height. The two pages
 * of a row are brought to the same height and fill the width together, meeting at the spine. A
 * page by itself is as high as a usual row of two: a left page then ends at the middle, a right
 * page begins there, and a single page is centred - a cover comes out at about half the width, a
 * double page taken as one picture at about the whole of it. A book without any row of two is
 * laid out one page a row at the full width, as in the single view.
 *
 * [pageAspectRatios] is width by height, one a page. [maxPageHeightPx] bounds one page, as in
 * the reader's own layout.
 */
internal fun whiteBearRowLayoutPx(
    pageAspectRatios: List<Float>,
    spec: WhiteBearRowsSpec,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    rowGapPx: Int,
    maxPageHeightPx: Int = Int.MAX_VALUE,
): WhiteBearRowLayout {
    val width = viewportWidthPx.coerceAtLeast(0)
    if (pageAspectRatios.isEmpty() || width == 0) return WhiteBearRowLayout(emptyList(), 0, 0)
    val maxHeight = maxPageHeightPx.coerceAtLeast(1)
    val gap = rowGapPx.coerceAtLeast(0)
    fun ratio(page: Int): Double = pageAspectRatios[page].let { if (it > 0f && it.isFinite()) it.toDouble() else 1.0 }
    fun heightAtWidth(page: Int, widthPx: Int): Int = floor(widthPx / ratio(page)).toInt().coerceIn(1, maxHeight)

    val rows = whiteBearRows(pageAspectRatios.size, spec)
    // The small addend keeps a height that is whole but for the rounding of the ratios (0.6 and
    // 0.4 add up to a hair above 1) from losing a pixel.
    val pairHeights = rows.filterIsInstance<WhiteBearRow.Pair>().map { row ->
        floor(width / (ratio(row.left) + ratio(row.right)) + 1e-3).toInt().coerceIn(1, maxHeight)
    }
    val usualHeight = pairHeights.sorted().getOrNull(pairHeights.size / 2)

    val pages = ArrayList<WhiteBearPagePlacement>(pageAspectRatios.size)
    var top = 0
    var pair = 0
    rows.forEachIndexed { index, row ->
        val rowHeight: Int
        when (row) {
            is WhiteBearRow.Pair -> {
                rowHeight = pairHeights[pair++]
                val ratios = ratio(row.left) + ratio(row.right)
                val leftWidth: Int
                val rightWidth: Int
                if (width / ratios <= maxHeight + 1.0) {
                    // The width is shared out in the proportion of the two pages.
                    leftWidth = (width * ratio(row.left) / ratios).roundToInt().coerceIn(1, (width - 1).coerceAtLeast(1))
                    rightWidth = (width - leftWidth).coerceAtLeast(1)
                } else {
                    // Pages so narrow that the row would be higher than a page may be: the row
                    // is as high as allowed and stands in the middle.
                    leftWidth = (rowHeight * ratio(row.left)).roundToInt().coerceAtLeast(1)
                    rightWidth = (rowHeight * ratio(row.right)).roundToInt().coerceAtLeast(1)
                }
                val start = ((width - leftWidth - rightWidth) / 2).coerceAtLeast(0)
                val left = WhiteBearPagePlacement(row.left, start, top, leftWidth, rowHeight, endsRow = row.left > row.right)
                val right = WhiteBearPagePlacement(row.right, start + leftWidth, top, rightWidth, rowHeight, endsRow = row.right > row.left)
                if (row.left < row.right) { pages += left; pages += right } else { pages += right; pages += left }
            }
            is WhiteBearRow.One -> {
                var pageHeight = usualHeight ?: heightAtWidth(row.page, width)
                var pageWidth = if (usualHeight == null) width else (pageHeight * ratio(row.page)).roundToInt().coerceAtLeast(1)
                if (pageWidth > width) {
                    pageWidth = width
                    pageHeight = heightAtWidth(row.page, width)
                }
                val x = when (row.side) {
                    WhiteBearPageSide.LEFT -> (width / 2 - pageWidth).coerceAtLeast(0)
                    WhiteBearPageSide.RIGHT -> (width / 2).coerceAtMost(width - pageWidth)
                    WhiteBearPageSide.SINGLE -> (width - pageWidth) / 2
                }
                rowHeight = pageHeight
                pages += WhiteBearPagePlacement(row.page, x, top, pageWidth, pageHeight, endsRow = true)
            }
        }
        top += rowHeight
        if (index < rows.lastIndex) top += gap
    }

    // A book of one row is centred on the screen, as the reader does with a book of one page.
    val total = top
    val shift = if (rows.size == 1 && total < viewportHeightPx) (viewportHeightPx - total) / 2 else 0
    val placed = if (shift == 0) pages else pages.map { it.copy(topPx = it.topPx + shift) }
    return WhiteBearRowLayout(
        pages = placed,
        totalHeightPx = total + shift,
        usualRowHeightPx = usualHeight ?: placed.first().heightPx,
    )
}

/**
 * The zoom at which a usual row is seen whole, never above 1 - the reader's own rule for one page
 * (`pdfVerticalFitZoomScale`), taken for a row.
 */
internal fun whiteBearRowFitZoom(usualRowHeightPx: Int, viewportHeightPx: Float): Float {
    if (usualRowHeightPx <= 0 || viewportHeightPx <= 0f) return 1f
    return ((viewportHeightPx - 32f) / usualRowHeightPx).coerceAtMost(1f)
}

/**
 * The page at a point of the document. With two pages in a row the height alone no longer tells
 * the page: of the pages at that height it is the one the point lies in, or else the nearest.
 */
internal fun whiteBearPageAt(pages: List<PdfPageLayout>, docX: Float, docY: Float): PdfPageLayout? {
    var best: PdfPageLayout? = null
    var bestDistance = Float.MAX_VALUE
    for (page in pages) {
        if (page.y > docY) break
        if (docY > page.y + page.height) continue
        val distance = when {
            docX < page.x -> page.x - docX
            docX > page.x + page.width -> docX - (page.x + page.width)
            else -> 0f
        }
        if (distance < bestDistance) {
            best = page
            bestDistance = distance
        }
    }
    return best
}

/** The page whose middle is nearest to a point of the document; a dropped text box lands on it. */
internal fun whiteBearNearestPage(pages: List<PdfPageLayout>, docX: Float, docY: Float): PdfPageLayout? {
    val byHeight = pages.minByOrNull { abs(docY - (it.y + it.height / 2f)) } ?: return null
    // Side by side the pages share their row, so the side decides between them.
    return pages.filter { it.yPx == byHeight.yPx }.minByOrNull { page ->
        when {
            docX < page.x -> page.x - docX
            docX > page.x + page.width -> docX - (page.x + page.width)
            else -> 0f
        }
    }
}

/**
 * The smallest zoom of the vertical reader: half of the zoom at which one page - or one row -
 * is seen whole, so that two of them fit the screen under each other. The reader used to stop
 * at the whole page.
 */
internal fun whiteBearMinZoom(fitZoom: Float): Float =
    if (fitZoom.isFinite() && fitZoom > 0f) (fitZoom * 0.5f).coerceAtLeast(0.1f) else 0.1f

/** Zoom and pan of the reader: a point of the document is at `pan + point * zoom` on the screen. */
internal data class WhiteBearCamera(val zoom: Float, val panX: Float, val panY: Float)

/** What the reader showed at the moment the book was switched between one page and two. */
internal data class WhiteBearViewBefore(
    val rows: Boolean,
    /** Whether the view after the change is one of rows; equal to [rows] where only the rows changed. */
    val toRows: Boolean,
    /** The page the reader counted as the one in front. */
    val page: Int,
    val camera: WhiteBearCamera,
    val pages: List<PdfPageLayout>,
    val totalHeight: Float,
    val fitZoom: Float,
)

/**
 * Keeps the page over a switch between one page and two side by side.
 *
 * The switch moves every page of the book, so the camera has to follow the page that was in
 * front. The reader's own count of that page cannot be asked after the switch: it is taken anew
 * from the new layout and the old camera, which is how page 49 became page 191. So the view is
 * noted here in the very composition that sees the switch, before anything else has run.
 *
 * Switching back returns to exactly the view that was left, as long as the book is still on that
 * page: one tap shows the facing page, the next tap is back where the reading stopped.
 */
internal class WhiteBearViewSwitch {
    private var rows: Boolean? = null
    private var spec: WhiteBearRowsSpec? = null
    private var pages: List<PdfPageLayout> = emptyList()
    private var totalHeight = 0f
    private var fitZoom = 1f
    private var pending: WhiteBearViewBefore? = null
    private var left: Left? = null

    /** The view that was left by the last switch, to come back to. */
    private class Left(
        val rows: Boolean,
        val pages: Set<Int>,
        val camera: WhiteBearCamera,
        val totalHeight: Float,
        val screenWidth: Float,
        val screenHeight: Float,
    )

    /**
     * Told in every composition what the reader shows; notes the view when the rows have come,
     * gone or changed. [spec] is how the pages go into rows, null with one page a row: with
     * "First page alone" switched, or the mark of the file read, every pair is another one.
     */
    fun observe(
        spec: WhiteBearRowsSpec?,
        pages: List<PdfPageLayout>,
        totalHeight: Float,
        fitZoom: Float,
        currentPage: Int,
        camera: WhiteBearCamera,
    ) {
        val rows = spec != null
        val was = this.rows
        if (was != null && (was != rows || this.spec != spec) && this.pages.isNotEmpty()) {
            val waiting = pending
            if (waiting == null) {
                pending = WhiteBearViewBefore(was, rows, currentPage, camera, this.pages, this.totalHeight, this.fitZoom)
            } else if (waiting.pages == pages) {
                // Switched and switched back before the camera had moved: nothing to do.
                pending = null
            } else {
                pending = waiting.copy(toRows = rows)
            }
        }
        this.rows = rows
        this.spec = spec
        this.pages = pages
        this.totalHeight = totalHeight
        this.fitZoom = fitZoom
    }

    /** The view before a switch that the camera has not followed yet. */
    fun waiting(): WhiteBearViewBefore? = pending

    /** The switch moved no page - a book without any row of two - so there is nothing to follow. */
    fun nothingMoved() {
        pending = null
    }

    /** The camera has followed the switch from [before]. */
    fun followed(before: WhiteBearViewBefore, screenWidth: Float, screenHeight: Float) {
        if (pending === before) pending = null
        // Only a switch between one page and two leaves a view to come back to.
        if (before.rows != before.toRows) {
            left = Left(before.rows, before.rowOf(before.page), before.camera, before.totalHeight, screenWidth, screenHeight)
        }
    }

    /**
     * The camera for the layout [pages] that shows the page of [before], or null where that page
     * is not in it.
     */
    fun cameraAfter(
        before: WhiteBearViewBefore,
        pages: List<PdfPageLayout>,
        totalHeight: Float,
        fitZoom: Float,
        screenWidth: Float,
        screenHeight: Float,
        headerPx: Float,
        footerPx: Float,
    ): WhiteBearCamera? {
        val old = before.pages.firstOrNull { it.index == before.page } ?: return null
        val page = pages.firstOrNull { it.index == before.page } ?: return null
        fun clamped(camera: WhiteBearCamera): WhiteBearCamera {
            val available = screenHeight - headerPx - footerPx
            val zoomedWidth = screenWidth * camera.zoom
            val zoomedHeight = totalHeight * camera.zoom
            val panX = if (zoomedWidth <= screenWidth) (screenWidth - zoomedWidth) / 2f else camera.panX.coerceIn(screenWidth - zoomedWidth, 0f)
            val minPanY = if (zoomedHeight < available) headerPx else (screenHeight - footerPx - zoomedHeight).coerceAtMost(headerPx)
            return WhiteBearCamera(camera.zoom, panX, camera.panY.coerceIn(minPanY, headerPx))
        }

        // Back to the view that was left, while the book is still on that page.
        left?.let { view ->
            if (before.rows != before.toRows && view.rows == before.toRows &&
                view.totalHeight == totalHeight && view.screenWidth == screenWidth &&
                view.screenHeight == screenHeight && before.rowOf(before.page).any { it in view.pages }
            ) {
                return clamped(view.camera.copy(zoom = view.camera.zoom.coerceAtLeast(whiteBearMinZoom(fitZoom))))
            }
        }

        val oldZoom = before.camera.zoom.coerceAtLeast(0.01f)
        // A page seen whole stays a page - or a row - seen whole; any other zoom is kept.
        val wasAtFit = abs(oldZoom - before.fitZoom) <= 0.02f * before.fitZoom
        val zoom = if (wasAtFit) fitZoom else oldZoom.coerceAtLeast(whiteBearMinZoom(fitZoom))

        val available = (screenHeight - headerPx - footerPx).coerceAtLeast(1f)
        val oldTop = old.y * oldZoom + before.camera.panY
        val wasWhole = oldTop >= headerPx - 1f && oldTop + old.height * oldZoom <= screenHeight - footerPx + 1f
        val panY = when {
            // The page, or its row, fits: it stands in the middle between the bars.
            page.height * zoom <= available -> headerPx + (available - page.height * zoom) / 2f - page.y * zoom
            // It was seen whole and no longer fits: from its top.
            wasWhole -> headerPx - page.y * zoom
            // It was read somewhere in the middle: the same part of it stays in the middle.
            else -> {
                val part = (((screenHeight / 2f - before.camera.panY) / oldZoom - old.y) / old.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
                screenHeight / 2f - (page.y + page.height * part) * zoom
            }
        }
        val partX = (((screenWidth / 2f - before.camera.panX) / oldZoom - old.x) / old.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val panX = screenWidth / 2f - (page.x + page.width * partX) * zoom
        return clamped(WhiteBearCamera(zoom, panX, panY))
    }

    /** The pages that stand in one row with [page], itself included. */
    private fun WhiteBearViewBefore.rowOf(page: Int): Set<Int> {
        val top = pages.firstOrNull { it.index == page }?.yPx ?: return setOf(page)
        return pages.filter { it.yPx == top }.mapTo(HashSet()) { it.index }
    }
}
