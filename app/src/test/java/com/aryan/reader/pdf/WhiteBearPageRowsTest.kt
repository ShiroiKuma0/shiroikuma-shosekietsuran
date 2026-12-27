package com.aryan.reader.pdf

import androidx.compose.ui.unit.Density
import com.aryan.reader.pdf.WhiteBearPageSide.LEFT
import com.aryan.reader.pdf.WhiteBearPageSide.RIGHT
import com.aryan.reader.pdf.WhiteBearPageSide.SINGLE
import com.aryan.reader.pdf.data.VirtualPage
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** shiroikuma fork: two pages side by side in vertical scrolling (WhiteBearPageRows.kt). */
class WhiteBearPageRowsTest {

    private fun spec(mark: String?, rightToLeft: Boolean = false, firstPageAlone: Boolean = false) =
        WhiteBearRowsSpec(mark?.let { parseWhiteBearPageSides(it, it.length) }, rightToLeft, firstPageAlone)

    @Test
    fun `a mark is one letter a page`() {
        assertThat(parseWhiteBearPageSides("SLR", 3)).containsExactly(SINGLE, LEFT, RIGHT).inOrder()
    }

    @Test
    fun `a mark of another length or with another letter is ignored whole`() {
        assertThat(parseWhiteBearPageSides("SLR", 4)).isNull()
        assertThat(parseWhiteBearPageSides("SLRL", 3)).isNull()
        assertThat(parseWhiteBearPageSides("SLX", 3)).isNull()
        assertThat(parseWhiteBearPageSides("slr", 3)).isNull()
        assertThat(parseWhiteBearPageSides("", 0)).isNull()
        assertThat(parseWhiteBearPageSides(null, 3)).isNull()
    }

    @Test
    fun `a left page directly followed by a right page is one row`() {
        // The mark of Sōsa's sample "sides-left-to-right.pdf".
        assertThat(whiteBearRows(11, spec("SLRLRLSRLRS"))).containsExactly(
            WhiteBearRow.One(0, SINGLE),
            WhiteBearRow.Pair(left = 1, right = 2),
            WhiteBearRow.Pair(left = 3, right = 4),
            WhiteBearRow.One(5, LEFT),
            WhiteBearRow.One(6, SINGLE),
            WhiteBearRow.One(7, RIGHT),
            WhiteBearRow.Pair(left = 8, right = 9),
            WhiteBearRow.One(10, SINGLE),
        ).inOrder()
    }

    @Test
    fun `read from the right a right page comes first and stands on the right`() {
        // The mark of Sōsa's sample "sides-right-to-left.pdf".
        assertThat(whiteBearRows(11, spec("SRLRLRSLRLS", rightToLeft = true))).containsExactly(
            WhiteBearRow.One(0, SINGLE),
            WhiteBearRow.Pair(left = 2, right = 1),
            WhiteBearRow.Pair(left = 4, right = 3),
            WhiteBearRow.One(5, RIGHT),
            WhiteBearRow.One(6, SINGLE),
            WhiteBearRow.One(7, LEFT),
            WhiteBearRow.Pair(left = 9, right = 8),
            WhiteBearRow.One(10, SINGLE),
        ).inOrder()
    }

    @Test
    fun `a right page followed by a left page is no row in a book read from the left`() {
        assertThat(whiteBearRows(2, spec("RL"))).containsExactly(
            WhiteBearRow.One(0, RIGHT),
            WhiteBearRow.One(1, LEFT),
        ).inOrder()
    }

    @Test
    fun `without a mark the pages pair by position`() {
        assertThat(whiteBearRows(5, spec(null))).containsExactly(
            WhiteBearRow.Pair(left = 0, right = 1),
            WhiteBearRow.Pair(left = 2, right = 3),
            WhiteBearRow.One(4, LEFT),
        ).inOrder()
        assertThat(whiteBearRows(5, spec(null, firstPageAlone = true))).containsExactly(
            WhiteBearRow.One(0, SINGLE),
            WhiteBearRow.Pair(left = 1, right = 2),
            WhiteBearRow.Pair(left = 3, right = 4),
        ).inOrder()
        assertThat(whiteBearRows(3, spec(null, rightToLeft = true))).containsExactly(
            WhiteBearRow.Pair(left = 1, right = 0),
            WhiteBearRow.One(2, RIGHT),
        ).inOrder()
    }

    @Test
    fun `a mark that does not fit the pages on the screen falls back to position`() {
        val threeSides = WhiteBearRowsSpec(listOf(SINGLE, LEFT, RIGHT), rightToLeft = false, firstPageAlone = false)
        assertThat(whiteBearRows(4, threeSides)).containsExactly(
            WhiteBearRow.Pair(left = 0, right = 1),
            WhiteBearRow.Pair(left = 2, right = 3),
        ).inOrder()
    }

    @Test
    fun `a blank page added in the reader is a single page and parts a pair`() {
        val file = listOf(SINGLE, LEFT, RIGHT)
        val pages = listOf(
            VirtualPage.PdfPage(0),
            VirtualPage.PdfPage(1),
            VirtualPage.BlankPage("blank", 100, 100),
            VirtualPage.PdfPage(2),
        )
        assertThat(whiteBearDisplaySides(file, pages, 4)).containsExactly(SINGLE, LEFT, SINGLE, RIGHT).inOrder()
        assertThat(whiteBearDisplaySides(file, emptyList(), 3)).isEqualTo(file)
        assertThat(whiteBearDisplaySides(file, emptyList(), 4)).isNull()
        assertThat(whiteBearDisplaySides(file, pages, 5)).isNull()
    }

    @Test
    fun `two pages of a row have one height, fill the width and meet at the spine`() {
        val layout = whiteBearRowLayoutPx(
            pageAspectRatios = listOf(0.5f, 0.5f, 0.5f, 0.5f),
            spec = spec(null),
            viewportWidthPx = 1000,
            viewportHeightPx = 800,
            rowGapPx = 10,
        )
        assertThat(layout.pages).containsExactly(
            WhiteBearPagePlacement(0, xPx = 0, topPx = 0, widthPx = 500, heightPx = 1000, endsRow = false),
            WhiteBearPagePlacement(1, xPx = 500, topPx = 0, widthPx = 500, heightPx = 1000, endsRow = true),
            WhiteBearPagePlacement(2, xPx = 0, topPx = 1010, widthPx = 500, heightPx = 1000, endsRow = false),
            WhiteBearPagePlacement(3, xPx = 500, topPx = 1010, widthPx = 500, heightPx = 1000, endsRow = true),
        ).inOrder()
        assertThat(layout.totalHeightPx).isEqualTo(2010)
        assertThat(layout.usualRowHeightPx).isEqualTo(1000)
    }

    @Test
    fun `pages of unlike shape still share the height and the width of their row`() {
        val layout = whiteBearRowLayoutPx(listOf(0.6f, 0.4f), spec(null), 1000, 500, 0)
        val (left, right) = layout.pages
        assertThat(left.heightPx).isEqualTo(right.heightPx)
        assertThat(left.xPx).isEqualTo(0)
        assertThat(right.xPx).isEqualTo(left.widthPx)
        assertThat(left.widthPx + right.widthPx).isEqualTo(1000)
        assertThat(left.widthPx).isEqualTo(600)
        assertThat(left.heightPx).isEqualTo(1000)
    }

    @Test
    fun `a row of pages too narrow for the width is as high as allowed and stands in the middle`() {
        val layout = whiteBearRowLayoutPx(listOf(0.1f, 0.1f), spec(null), 1000, 500, 0, maxPageHeightPx = 2000)
        assertThat(layout.pages).containsExactly(
            WhiteBearPagePlacement(0, xPx = 300, topPx = 0, widthPx = 200, heightPx = 2000, endsRow = false),
            WhiteBearPagePlacement(1, xPx = 500, topPx = 0, widthPx = 200, heightPx = 2000, endsRow = true),
        ).inOrder()
    }

    @Test
    fun `read from the right the first page stands on the right and the list stays in page order`() {
        val layout = whiteBearRowLayoutPx(listOf(0.5f, 0.5f), spec("RL", rightToLeft = true), 1000, 500, 0)
        assertThat(layout.pages.map { it.pageIndex }).containsExactly(0, 1).inOrder()
        assertThat(layout.pages[0].xPx).isEqualTo(500)
        assertThat(layout.pages[1].xPx).isEqualTo(0)
        assertThat(layout.pages[0].endsRow).isFalse()
        assertThat(layout.pages[1].endsRow).isTrue()
    }

    @Test
    fun `a page by itself keeps its half and a single page is centred at the height of a row`() {
        // A pair, a lone left page, a single page narrower than the screen, a single page wider
        // than it, a lone right page.
        val layout = whiteBearRowLayoutPx(
            pageAspectRatios = listOf(0.5f, 0.5f, 0.5f, 0.8f, 1.25f, 0.5f),
            spec = spec("LRLSSR"),
            viewportWidthPx = 1000,
            viewportHeightPx = 800,
            rowGapPx = 10,
        )
        assertThat(layout.pages).containsExactly(
            WhiteBearPagePlacement(0, xPx = 0, topPx = 0, widthPx = 500, heightPx = 1000, endsRow = false),
            WhiteBearPagePlacement(1, xPx = 500, topPx = 0, widthPx = 500, heightPx = 1000, endsRow = true),
            WhiteBearPagePlacement(2, xPx = 0, topPx = 1010, widthPx = 500, heightPx = 1000, endsRow = true),
            WhiteBearPagePlacement(3, xPx = 100, topPx = 2020, widthPx = 800, heightPx = 1000, endsRow = true),
            WhiteBearPagePlacement(4, xPx = 0, topPx = 3030, widthPx = 1000, heightPx = 800, endsRow = true),
            WhiteBearPagePlacement(5, xPx = 500, topPx = 3840, widthPx = 500, heightPx = 1000, endsRow = true),
        ).inOrder()
        assertThat(layout.totalHeightPx).isEqualTo(4840)
    }

    @Test
    fun `a book without any row of two is laid out one page a row at the full width`() {
        val layout = whiteBearRowLayoutPx(listOf(0.5f, 2f), spec("SS"), 1000, 800, 10)
        assertThat(layout.pages).containsExactly(
            WhiteBearPagePlacement(0, xPx = 0, topPx = 0, widthPx = 1000, heightPx = 2000, endsRow = true),
            WhiteBearPagePlacement(1, xPx = 0, topPx = 2010, widthPx = 1000, heightPx = 500, endsRow = true),
        ).inOrder()
    }

    @Test
    fun `a book of one row is centred on the screen`() {
        val layout = whiteBearRowLayoutPx(listOf(0.5f, 0.5f), spec(null), 1000, 3000, 10)
        assertThat(layout.pages.map { it.topPx }).containsExactly(1000, 1000)
        assertThat(layout.totalHeightPx).isEqualTo(2000)
    }

    @Test
    fun `the pages stay in page order with tops and bottoms that never go back`() {
        // The reader finds the visible pages by a binary search that relies on this.
        val ratios = listOf(0.7f, 0.66f, 0.71f, 0.5f, 0.9f, 0.68f, 1.18f, 0.7f, 0.69f, 0.72f, 0.7f)
        for (rightToLeft in listOf(false, true)) {
            for (mark in listOf("SLRLRLSRLRS", "SRLRLRSLRLS", null)) {
                val pages = whiteBearRowLayoutPx(ratios, spec(mark, rightToLeft), 2048, 2232, 16, maxPageHeightPx = 1500).pages
                assertThat(pages.map { it.pageIndex }).isEqualTo(ratios.indices.toList())
                pages.zipWithNext { a, b ->
                    assertThat(b.topPx).isAtLeast(a.topPx)
                    assertThat(b.topPx + b.heightPx).isAtLeast(a.topPx + a.heightPx)
                    if (b.topPx != a.topPx) assertThat(b.topPx).isAtLeast(a.topPx + a.heightPx)
                }
                pages.forEach { page ->
                    assertThat(page.xPx).isAtLeast(0)
                    assertThat(page.xPx + page.widthPx).isAtMost(2048)
                    assertThat(page.heightPx).isAtMost(1500)
                }
            }
        }
    }

    @Test
    fun `nothing to lay out gives an empty layout`() {
        assertThat(whiteBearRowLayoutPx(emptyList(), spec(null), 1000, 800, 10).pages).isEmpty()
        assertThat(whiteBearRowLayoutPx(listOf(0.5f), spec(null), 0, 800, 10).pages).isEmpty()
    }

    @Test
    fun `a row is shown whole at its fit zoom, never enlarged`() {
        assertThat(whiteBearRowFitZoom(1000, 832f)).isWithin(1e-6f).of(0.8f)
        assertThat(whiteBearRowFitZoom(1000, 2232f)).isEqualTo(1f)
        assertThat(whiteBearRowFitZoom(0, 800f)).isEqualTo(1f)
    }

    @Test
    fun `a point finds the page of its side`() {
        val layout = whiteBearRowLayoutPx(listOf(0.5f, 0.5f, 0.5f, 0.5f), spec(null), 1000, 800, 10)
        val pages = whiteBearPageLayouts(layout, Density(1f))
        assertThat(pages.map { it.xPx }).containsExactly(0, 500, 0, 500).inOrder()
        assertThat(whiteBearPageAt(pages, 100f, 500f)?.index).isEqualTo(0)
        assertThat(whiteBearPageAt(pages, 600f, 500f)?.index).isEqualTo(1)
        assertThat(whiteBearPageAt(pages, 600f, 1500f)?.index).isEqualTo(3)
        // In the gap between two rows there is no page.
        assertThat(whiteBearPageAt(pages, 600f, 1005f)).isNull()
        // Beside a page that stands by itself, the page is still the nearest one.
        val lone = whiteBearPageLayouts(whiteBearRowLayoutPx(listOf(0.5f, 0.5f, 0.5f), spec("LRL"), 1000, 800, 10), Density(1f))
        assertThat(whiteBearPageAt(lone, 900f, 1500f)?.index).isEqualTo(2)

        assertThat(whiteBearNearestPage(pages, 700f, 1004f)?.index).isEqualTo(1)
        assertThat(whiteBearNearestPage(pages, 200f, 1006f)?.index).isEqualTo(2)
    }

    // One page a row and two, for a book of 100 pages of 1000 x 1600 on a screen of 1000 x 1100
    // with bars of 100 at the top and at the bottom: a page is 1600 high, a row of two 800.
    private val onePage = whiteBearPageLayouts(whiteBearRowLayoutPx(List(100) { 0.625f }, spec("S".repeat(100)), 1000, 1100, 0), Density(1f))
    private val twoPages = whiteBearPageLayouts(whiteBearRowLayoutPx(List(100) { 0.625f }, spec(null), 1000, 1100, 0), Density(1f))
    private val onePageFit = 0.6675f
    private val twoPagesFit = 1f

    private fun WhiteBearViewSwitch.showsOnePage(page: Int, camera: WhiteBearCamera) =
        observe(spec = null, pages = onePage, totalHeight = 160_000f, fitZoom = onePageFit, currentPage = page, camera = camera)

    private fun WhiteBearViewSwitch.showsTwoPages(page: Int, camera: WhiteBearCamera) =
        observe(spec = spec(null), pages = twoPages, totalHeight = 40_000f, fitZoom = twoPagesFit, currentPage = page, camera = camera)

    private fun WhiteBearViewSwitch.follow(toRows: Boolean): WhiteBearCamera {
        val before = waiting()!!
        val camera = cameraAfter(
            before = before,
            pages = if (toRows) twoPages else onePage,
            totalHeight = if (toRows) 40_000f else 160_000f,
            fitZoom = if (toRows) twoPagesFit else onePageFit,
            screenWidth = 1000f,
            screenHeight = 1100f,
            headerPx = 100f,
            footerPx = 100f,
        )!!
        followed(before, 1000f, 1100f)
        return camera
    }

    @Test
    fun `the layouts of the switch tests are what they are taken for`() {
        assertThat(onePage[48].yPx).isEqualTo(76_800)
        assertThat(onePage[48].heightPx).isEqualTo(1600)
        assertThat(twoPages[48].yPx).isEqualTo(19_200)
        assertThat(twoPages[49].yPx).isEqualTo(19_200)
        assertThat(twoPages[49].xPx).isEqualTo(500)
        assertThat(twoPages[48].heightPx).isEqualTo(800)
    }

    @Test
    fun `switching to two pages shows the row of the page that was in front`() {
        // Page 49 of the book (index 48) at the full width, its top 480 below the top of the
        // screen: with the old camera the new layout would show the end of the book.
        val switch = WhiteBearViewSwitch()
        val reading = WhiteBearCamera(1f, 0f, 480f - 76_800f)
        switch.showsOnePage(48, reading)
        assertThat(switch.waiting()).isNull()
        switch.showsTwoPages(48, reading)
        assertThat(switch.waiting()!!.page).isEqualTo(48)

        // The row is 800 high and stands in the middle of the 900 between the bars.
        assertThat(switch.follow(toRows = true)).isEqualTo(WhiteBearCamera(1f, 0f, 150f - 19_200f))
        assertThat(switch.waiting()).isNull()
    }

    @Test
    fun `switching back returns to the view that was left`() {
        val switch = WhiteBearViewSwitch()
        val reading = WhiteBearCamera(1f, 0f, 480f - 76_800f)
        switch.showsOnePage(48, reading)
        switch.showsTwoPages(48, reading)
        val twoUp = switch.follow(toRows = true)

        // The reader now counts the facing page as the one in front; it is the same row.
        switch.showsTwoPages(49, twoUp)
        switch.showsOnePage(49, twoUp)
        assertThat(switch.follow(toRows = false)).isEqualTo(reading)

        // And once more: back to the row as it stood.
        switch.showsOnePage(48, reading)
        switch.showsTwoPages(48, reading)
        assertThat(switch.follow(toRows = true)).isEqualTo(twoUp)
    }

    @Test
    fun `after scrolling on, switching back shows the page now in front, not the view left`() {
        val switch = WhiteBearViewSwitch()
        val reading = WhiteBearCamera(1f, 0f, 480f - 76_800f)
        switch.showsOnePage(48, reading)
        switch.showsTwoPages(48, reading)
        switch.follow(toRows = true)

        // Three rows further on: pages 55 and 56 (indices 54 and 55) stand whole on the screen.
        val further = WhiteBearCamera(1f, 0f, 150f - 21_600f)
        switch.showsTwoPages(54, further)
        switch.showsOnePage(54, further)
        // A row seen whole becomes a page seen whole, from its top since it is higher than
        // the space between the bars.
        val camera = switch.follow(toRows = false)
        assertThat(camera.zoom).isEqualTo(onePageFit)
        assertThat(camera.panY).isWithin(0.01f).of(100f - 54 * 1600f * onePageFit)
        assertThat(camera.panX).isWithin(0.01f).of((1000f - 1000f * onePageFit) / 2f)
    }

    @Test
    fun `a page read enlarged keeps its zoom and the part that was in the middle`() {
        val switch = WhiteBearViewSwitch()
        // Zoom 2; a quarter down page 49 and 0.55 across it is in the middle of the screen.
        val reading = WhiteBearCamera(2f, 500f - 550f * 2f, 550f - (76_800f + 400f) * 2f)
        switch.showsOnePage(48, reading)
        switch.showsTwoPages(48, reading)
        val camera = switch.follow(toRows = true)
        assertThat(camera.zoom).isEqualTo(2f)
        assertThat(camera.panY).isWithin(0.01f).of(550f - (19_200f + 200f) * 2f)
        assertThat(camera.panX).isWithin(0.01f).of(500f - 275f * 2f)
    }

    @Test
    fun `the right page of a row stays the one shown when it was read enlarged`() {
        val switch = WhiteBearViewSwitch()
        val reading = WhiteBearCamera(2f, -500f, 550f - (49 * 1600f + 800f) * 2f)
        switch.showsOnePage(49, reading)
        switch.showsTwoPages(49, reading)
        val camera = switch.follow(toRows = true)
        // The middle of page 50 (index 49), which is the right half of its row.
        assertThat(camera.panX).isWithin(0.01f).of(500f - 750f * 2f)
        assertThat(camera.panY).isWithin(0.01f).of(550f - (19_200f + 400f) * 2f)
    }

    @Test
    fun `switched and switched back before the camera followed, nothing is left to do`() {
        val switch = WhiteBearViewSwitch()
        val reading = WhiteBearCamera(1f, 0f, 480f - 76_800f)
        switch.showsOnePage(48, reading)
        switch.showsTwoPages(48, reading)
        // The reader has meanwhile counted its page anew from the new layout: it must not count.
        switch.showsOnePage(190, reading)
        assertThat(switch.waiting()).isNull()
    }

    @Test
    fun `with the first page alone switched, the camera follows its page into the new pair`() {
        // Pairs 49-50 become 48-49: the row of page 49 moves, and it stays the one shown.
        val alone = spec(null, firstPageAlone = true)
        val layout = whiteBearRowLayoutPx(List(100) { 0.625f }, alone, 1000, 1100, 0)
        val alonePages = whiteBearPageLayouts(layout, Density(1f))
        assertThat(alonePages[48].xPx).isEqualTo(500)
        assertThat(alonePages[47].yPx).isEqualTo(alonePages[48].yPx)

        val switch = WhiteBearViewSwitch()
        val reading = WhiteBearCamera(1f, 0f, 150f - 19_200f)
        switch.showsTwoPages(48, reading)
        switch.observe(alone, alonePages, layout.totalHeightPx.toFloat(), twoPagesFit, 48, reading)
        val before = switch.waiting()!!
        assertThat(before.rows).isTrue()
        assertThat(before.toRows).isTrue()
        val camera = switch.cameraAfter(before, alonePages, layout.totalHeightPx.toFloat(), twoPagesFit, 1000f, 1100f, 100f, 100f)!!
        switch.followed(before, 1000f, 1100f)
        assertThat(camera).isEqualTo(WhiteBearCamera(1f, 0f, 150f - alonePages[48].yPx))
        assertThat(switch.waiting()).isNull()
    }

    @Test
    fun `the first and the last row stay inside the book`() {
        val switch = WhiteBearViewSwitch()
        switch.showsOnePage(0, WhiteBearCamera(1f, 0f, 100f))
        switch.showsTwoPages(0, WhiteBearCamera(1f, 0f, 100f))
        assertThat(switch.follow(toRows = true).panY).isEqualTo(100f)

        val end = WhiteBearViewSwitch()
        val last = WhiteBearCamera(1f, 0f, 1000f - 160_000f)
        end.showsOnePage(99, last)
        end.showsTwoPages(99, last)
        assertThat(end.follow(toRows = true).panY).isEqualTo(1000f - 40_000f)
    }

    @Test
    fun `the header names both pages of a row`() {
        val mates = whiteBearRowMates(11, spec("SLRLRLSRLRS"))
        assertThat(mates.toList()).containsExactly(-1, 2, 1, 4, 3, -1, -1, -1, 9, 8, -1).inOrder()
        assertThat(whiteBearRowLabel(0, mates[0], 11)).isEqualTo("1/11")
        assertThat(whiteBearRowLabel(1, mates[1], 11)).isEqualTo("2–3/11")
        assertThat(whiteBearRowLabel(2, mates[2], 11)).isEqualTo("2–3/11")
        assertThat(whiteBearRowLabel(5, mates[5], 11)).isEqualTo("6/11")
        // Read from the right the lower number still comes first.
        val fromRight = whiteBearRowMates(11, spec("SRLRLRSLRLS", rightToLeft = true))
        assertThat(whiteBearRowLabel(9, fromRight[9], 11)).isEqualTo("9–10/11")
        // With the first page alone the pairs are 2–3, 4–5.
        val alone = whiteBearRowMates(193, spec(null, firstPageAlone = true))
        assertThat(whiteBearRowLabel(48, alone[48], 193)).isEqualTo("48–49/193")
        assertThat(whiteBearRowLabel(47, alone[47], 193)).isEqualTo("48–49/193")
        assertThat(whiteBearRowLabel(0, alone[0], 193)).isEqualTo("1/193")
    }

    @Test
    fun `only a page on the left of its row has its label at the outer left corner`() {
        val layout = whiteBearRowLayoutPx(
            pageAspectRatios = listOf(0.5f, 0.5f, 0.5f, 0.8f, 1.25f, 0.5f),
            spec = spec("LRLSSR"),
            viewportWidthPx = 1000,
            viewportHeightPx = 800,
            rowGapPx = 10,
        )
        val onLeft = whiteBearPageLayouts(layout, Density(1f)).map { whiteBearPageIsOnLeft(it, 1000) }
        // Left of two, right of two, left alone, single centred, single at the full width, right alone.
        assertThat(onLeft).containsExactly(true, false, true, false, false, false).inOrder()
        // One page a row: never.
        assertThat(onePage.none { whiteBearPageIsOnLeft(it, 1000) }).isTrue()
        // Read from the right the page that comes first stands on the right.
        val fromRight = whiteBearPageLayouts(whiteBearRowLayoutPx(listOf(0.5f, 0.5f), spec("RL", rightToLeft = true), 1000, 500, 0), Density(1f))
        assertThat(fromRight.map { whiteBearPageIsOnLeft(it, 1000) }).containsExactly(false, true).inOrder()
    }

    @Test
    fun `zooming out goes on to half of the zoom that shows a page whole`() {
        assertThat(whiteBearMinZoom(0.7f)).isWithin(1e-6f).of(0.35f)
        assertThat(whiteBearMinZoom(1f)).isEqualTo(0.5f)
        assertThat(whiteBearMinZoom(0.12f)).isEqualTo(0.1f)
        assertThat(whiteBearMinZoom(Float.NaN)).isEqualTo(0.1f)
    }
}
