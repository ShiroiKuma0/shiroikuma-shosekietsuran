package com.aryan.reader.pdf

import android.content.Context
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.core.content.edit
import com.aryan.reader.R
import com.aryan.reader.TooltipIconButton
import com.aryan.reader.pdf.data.VirtualPage
import com.aryan.reader.shared.reader.ReaderPageSpreadMode
import java.util.Collections
import java.util.WeakHashMap
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * shiroikuma fork: one page or two side by side, chosen by hand and remembered for each book -
 * and with it whether the first page of that book stands alone, which decides the pairs of a
 * file that does not mark them (the cover alone: 2-3, 4-5; not alone: 1-2, 3-4).
 *
 * Both hold in both reading modes: in vertical scrolling the pages are put into rows
 * (WhiteBearPageRows.kt), in page-turning mode the reader's own two-page spread is switched. A
 * book that was never switched follows the reader's general settings, which are what was chosen
 * last for any book.
 */
internal object WhiteBearTwoPages {
    private const val KEY_PREFIX = "wb_pdf_two_pages_"
    private const val KEY_ALONE_PREFIX = "wb_pdf_first_page_alone_"

    private val chosen = mutableStateMapOf<String, Boolean>()
    private val aloneChosen = mutableStateMapOf<String, Boolean>()
    private var general by mutableStateOf<Boolean?>(null)
    private var firstAlone by mutableStateOf<Boolean?>(null)

    /** The rows the vertical reader shows, by book: for every page its mate in the row, or -1. */
    private val shownRows = mutableStateMapOf<String, IntArray>()

    fun rowsShown(key: String, mates: IntArray?) {
        if (mates == null) shownRows.remove(key) else shownRows[key] = mates
    }

    /** The page that shares its row with [page] in the book [key]; null while it shows no rows. */
    fun mateOf(key: String, page: Int): Int? = shownRows[key]?.let { it.getOrNull(page) ?: -1 }

    /** The book in front, which the toolbar button switches; null while no PDF is open. */
    var activeKey by mutableStateOf<String?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)

    fun isOn(context: Context, key: String): Boolean {
        chosen[key]?.let { return it }
        val prefs = prefs(context)
        return if (prefs.contains(KEY_PREFIX + key)) {
            prefs.getBoolean(KEY_PREFIX + key, false)
        } else {
            general ?: (loadPdfPageSpreadMode(context) == ReaderPageSpreadMode.TWO_PAGE)
        }
    }

    fun set(context: Context, key: String, on: Boolean) {
        chosen[key] = on
        prefs(context).edit { putBoolean(KEY_PREFIX + key, on) }
    }

    /** The general setting was changed in the visual options; books never switched follow it. */
    fun generalChanged(on: Boolean) {
        general = on
    }

    /** Whether the first page of the book [key] stands alone, where the pages pair by position. */
    fun firstPageAlone(context: Context, key: String): Boolean {
        aloneChosen[key]?.let { return it }
        val prefs = prefs(context)
        return if (prefs.contains(KEY_ALONE_PREFIX + key)) {
            prefs.getBoolean(KEY_ALONE_PREFIX + key, false)
        } else {
            firstAlone ?: loadPdfFirstPageStandaloneInSpread(context)
        }
    }

    /** Chosen in the visual options: for the book [key], and for books never switched. */
    fun setFirstPageAlone(context: Context, key: String, on: Boolean) {
        aloneChosen[key] = on
        prefs(context).edit { putBoolean(KEY_ALONE_PREFIX + key, on) }
        firstAlone = on
    }
}

/** Names [key] as the book in front for as long as its reader is on the screen. */
@Composable
internal fun WhiteBearTwoPagesActive(key: String) {
    DisposableEffect(key) {
        WhiteBearTwoPages.activeKey = key
        onDispose {
            if (WhiteBearTwoPages.activeKey == key) WhiteBearTwoPages.activeKey = null
        }
    }
}

/** The spread of the page-turning mode for the book [key]: its own choice before the general one. */
@Composable
internal fun whiteBearSpreadMode(key: String): ReaderPageSpreadMode {
    val context = LocalContext.current
    return if (WhiteBearTwoPages.isOn(context, key)) ReaderPageSpreadMode.TWO_PAGE else ReaderPageSpreadMode.SINGLE
}

/** The spread was chosen in the visual options: for the book [key], and for books never switched. */
internal fun whiteBearSpreadChosen(context: Context, key: String, mode: ReaderPageSpreadMode) {
    val on = mode == ReaderPageSpreadMode.TWO_PAGE
    WhiteBearTwoPages.generalChanged(on)
    WhiteBearTwoPages.set(context, key, on)
}

/**
 * Keeps the page of the page-turning mode when [mode] changes. That mode counts spreads while
 * two pages are shown and pages while one is, so the same position means another page after the
 * switch; [restore] is handed the page that was shown before it.
 */
@Composable
internal fun WhiteBearKeepPageOverSpreadSwitch(mode: ReaderPageSpreadMode, currentPage: Int, restore: (Int) -> Unit) {
    val seen = remember { arrayOf<Any>(mode, currentPage) }
    if (seen[0] != mode) {
        val pageBefore = seen[1] as Int
        androidx.compose.runtime.SideEffect {
            seen[0] = mode
            restore(pageBefore)
        }
    } else {
        androidx.compose.runtime.SideEffect { seen[1] = currentPage }
    }
}

/** Whether the first page of the book [key] stands alone: its own choice before the general one. */
@Composable
internal fun whiteBearFirstPageAlone(key: String): Boolean = WhiteBearTwoPages.firstPageAlone(LocalContext.current, key)

/** True for a page on the left of its row: its page-number label goes to the outer corner. */
internal val LocalWhiteBearPageNumberAtStart = compositionLocalOf { false }

/** Tells the header which pages the vertical reader shows side by side in the book [key]. */
@Composable
internal fun WhiteBearRowsShown(key: String, spec: WhiteBearRowsSpec?, pageCount: Int) {
    val mates = remember(spec, pageCount) { spec?.let { whiteBearRowMates(pageCount, it) } }
    DisposableEffect(key, mates) {
        WhiteBearTwoPages.rowsShown(key, mates)
        onDispose { WhiteBearTwoPages.rowsShown(key, null) }
    }
}

/**
 * The page label of the header and of the slider. In vertical scrolling a page that stands in a
 * row of two is named with its mate ("48–49/193"); everything else is the reader's own label,
 * with a proper dash in the range of a spread.
 */
internal fun whiteBearPageRangeLabel(
    key: String,
    pageIndex: Int,
    pageCount: Int,
    displayMode: DisplayMode,
    settings: com.aryan.reader.shared.reader.ReaderSettings,
): String {
    if (displayMode != DisplayMode.PAGINATION) {
        WhiteBearTwoPages.mateOf(key, pageIndex)?.let { return whiteBearRowLabel(pageIndex, it, pageCount) }
    }
    return pdfPageRangeLabel(pageIndex, pageCount, displayMode, settings).replace('-', '–')
}

/** What a file says about its pages; [sides] is null where it carries no usable mark. */
internal data class WhiteBearFileSides(val sides: List<WhiteBearPageSide>?, val rightToLeft: Boolean)

private val readFileSides: MutableMap<ReaderDocument, WhiteBearFileSides> =
    Collections.synchronizedMap(WeakHashMap())

/**
 * Reads the page sides ("/SKSides" in the Info dictionary) and the reading direction
 * ("/ViewerPreferences /Direction") once for an open document. A file that is not a PDF, or
 * that has neither, comes back without sides and reads from the left.
 */
internal suspend fun whiteBearFileSides(document: ReaderDocument): WhiteBearFileSides {
    readFileSides[document]?.let { return it }
    val none = WhiteBearFileSides(sides = null, rightToLeft = false)
    val read = try {
        val wrapper = document as? PdfDocumentWrapper
        if (wrapper == null) {
            none
        } else {
            val pageCount = document.getPageCount()
            PdfiumEngineProvider.withPdfium {
                val pointer = wrapper.getNativeDocumentPointerForLockedAccess()
                if (pointer == 0L || !NativePdfiumBridge.isAvailable()) {
                    none
                } else {
                    WhiteBearFileSides(
                        sides = parseWhiteBearPageSides(NativePdfiumBridge.getMetaText(pointer, "SKSides"), pageCount),
                        rightToLeft = NativePdfiumBridge.getViewerPreferenceName(pointer, "Direction") == "R2L",
                    )
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        // An engine without the two functions (a link error) is no reason to fail a book.
        Timber.tag("WhiteBearTwoPages").e(e, "Reading the page sides failed")
        none
    }
    readFileSides[document] = read
    Timber.tag("WhiteBearTwoPages").i("sides: ${read.sides?.size ?: "none"} rightToLeft=${read.rightToLeft}")
    return read
}

/**
 * How the pages of [document] go into rows, or null while the book [documentKey] shows one page
 * a row. Until the file has been read the pages are paired by position.
 */
@Composable
internal fun rememberWhiteBearRowsSpec(
    document: ReaderDocument,
    documentKey: String,
    virtualPages: List<VirtualPage>,
    pageCount: Int,
): WhiteBearRowsSpec? {
    val context = LocalContext.current
    // Read when the book opens, not when the view is switched: the rows would otherwise be laid
    // out by position first and by the mark a moment later, moving the pages twice.
    val file by produceState(initialValue = readFileSides[document], document) {
        value = whiteBearFileSides(document)
    }
    if (!WhiteBearTwoPages.isOn(context, documentKey)) return null
    val firstPageAlone = WhiteBearTwoPages.firstPageAlone(context, documentKey)
    return remember(file, virtualPages, pageCount, firstPageAlone) {
        WhiteBearRowsSpec(
            sides = file?.sides?.let { whiteBearDisplaySides(it, virtualPages, pageCount) },
            rightToLeft = file?.rightToLeft == true,
            firstPageAlone = firstPageAlone,
        )
    }
}

/** The reader's own page entries for a row layout. */
internal fun whiteBearPageLayouts(layout: WhiteBearRowLayout, density: Density): List<PdfPageLayout> =
    layout.pages.map { page ->
        PdfPageLayout(
            index = page.pageIndex,
            yPx = page.topPx,
            heightPx = page.heightPx,
            widthPx = page.widthPx,
            widthDp = with(density) { page.widthPx.toDp() },
            heightDp = with(density) { page.heightPx.toDp() },
            xPx = page.xPx,
            endsRow = page.endsRow,
        )
    }

/** Shows what a tap brings: two pages while one is shown, one page while two are. */
internal fun whiteBearTwoPagesIcon(on: Boolean): Int = if (on) R.drawable.wb_one_page else R.drawable.wb_two_pages

@Composable
internal fun WhiteBearTwoPagesButton() {
    val context = LocalContext.current
    val key = WhiteBearTwoPages.activeKey
    val on = key != null && WhiteBearTwoPages.isOn(context, key)
    val label = stringResource(if (on) R.string.wb_pdf_one_page else R.string.wb_pdf_two_pages)
    TooltipIconButton(
        text = label,
        description = stringResource(if (on) R.string.wb_pdf_one_page_desc else R.string.wb_pdf_two_pages_desc),
        onClick = { key?.let { WhiteBearTwoPages.set(context, it, !on) } },
        enabled = key != null,
        active = on,
    ) {
        Icon(
            painterResource(id = whiteBearTwoPagesIcon(on)),
            contentDescription = label,
            tint = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
