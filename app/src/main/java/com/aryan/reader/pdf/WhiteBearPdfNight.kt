package com.aryan.reader.pdf

import android.graphics.Rect
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.aryan.reader.R
import com.aryan.reader.TooltipIconButton
import com.aryan.reader.shared.ReaderTheme
import com.aryan.reader.whitebear.WhiteBearSlot
import com.aryan.reader.whitebear.WhiteBearUiState

/**
 * shiroikuma fork: night mode of the PDF reader. White paper becomes the night ground, black
 * print the night text (black and yellow unless set otherwise on the UI page). It is a switch
 * over the chosen page theme, not a theme of its own, so switching it off restores the page
 * exactly as it was.
 */
internal const val WHITE_BEAR_PDF_NIGHT_THEME_ID = "wb_pdf_night"

/** Share of a page covered by images from which the page counts as a scan. */
private const val SCANNED_PAGE_SHARE = 0.7f

@Composable
internal fun rememberWhiteBearUiState(): WhiteBearUiState {
    val context = LocalContext.current
    return remember(context) { WhiteBearUiState.get(context) }
}

/** The theme the pages are drawn in: [chosen], or the night colours while night mode is on. */
@Composable
internal fun whiteBearPdfTheme(chosen: ReaderTheme): ReaderTheme {
    val state = rememberWhiteBearUiState()
    if (!state.pdfNightMode) return chosen
    val ground = state.color(WhiteBearSlot.PDF_NIGHT_GROUND)
    val text = state.color(WhiteBearSlot.PDF_NIGHT_TEXT)
    return remember(ground, text) {
        ReaderTheme(
            id = WHITE_BEAR_PDF_NIGHT_THEME_ID,
            name = "Night Mode",
            backgroundColor = Color(ground),
            textColor = Color(text),
            isDark = Color(ground).luminance() < 0.5f,
        )
    }
}

/**
 * The images that keep their own colours. A scanned page is one image (or a few strips) from
 * edge to edge; kept as it is, it would stay white in night mode, so there it is recoloured.
 */
internal fun whiteBearPreservedImageRects(
    themeId: String,
    rects: List<Rect>,
    pageWidth: Int,
    pageHeight: Int,
): List<Rect> {
    if (themeId != WHITE_BEAR_PDF_NIGHT_THEME_ID || rects.isEmpty()) return rects
    val covered = rects.sumOf { (it.right - it.left).toLong() * (it.bottom - it.top).toLong() }
    val scanned = isWhiteBearScannedPage(covered, pageWidth, pageHeight)
    return if (scanned) emptyList() else rects
}

internal fun isWhiteBearScannedPage(coveredPx: Long, pageWidth: Int, pageHeight: Int): Boolean =
    pageWidth > 0 && pageHeight > 0 &&
        coveredPx >= pageWidth.toLong() * pageHeight * SCANNED_PAGE_SHARE

/** Shows what a tap brings: the moon by day, the sun by night. */
internal fun whiteBearPdfNightIcon(on: Boolean): Int = if (on) R.drawable.light_mode else R.drawable.dark_mode

@Composable
internal fun WhiteBearPdfNightButton() {
    val state = rememberWhiteBearUiState()
    val on = state.pdfNightMode
    val label = stringResource(if (on) R.string.wb_pdf_night_mode_off else R.string.wb_pdf_night_mode)
    TooltipIconButton(
        text = label,
        description = stringResource(if (on) R.string.wb_pdf_night_mode_off_desc else R.string.wb_pdf_night_mode_desc),
        onClick = { state.updatePdfNightMode(!on) },
        active = on,
    ) {
        Icon(
            painterResource(id = whiteBearPdfNightIcon(on)),
            contentDescription = label,
            tint = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
