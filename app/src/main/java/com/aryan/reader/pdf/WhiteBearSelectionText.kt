package com.aryan.reader.pdf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aryan.reader.whitebear.whiteBearNoteColor

// shiroikuma fork: what a selection really holds. In a scanned PDF the letters of the text layer
// stand a little beside the printed ones, so the coloured ground on the page does not tell which
// letters are taken. The strip over the lens shows them as text, read as the saved text is.

/** The strip and the gap to the lens beneath it. */
internal val WhiteBearSelectionStripHeight = 44.dp
internal val WhiteBearSelectionStripGap = 6.dp

/** So many characters to either side of the dragged end; more than the widest strip shows. */
private const val AROUND = 80

/** The text around the dragged end of a selection: at the start of [selected] or at its end. */
data class WhiteBearEdgeText(
    val before: String,
    val selected: String,
    val after: String,
    val atStart: Boolean,
)

/** One line of it: a line break is a space, pdfium's mark of a hyphen at a line's end a hyphen. */
internal fun whiteBearOneLine(text: String): String =
    text.replace('\uFFFE', '-').replace('\u0002', '-').replace(Regex("[\\s\\u0000-\\u001F]+"), " ")

/**
 * The text around one end of [range] (its end exclusive) among [count] characters. [text] gives
 * the characters from an index on, so many of them; [gap] what stands between a character and the
 * one before it without being a character itself.
 */
internal suspend fun whiteBearEdgeText(
    range: Pair<Int, Int>,
    count: Int,
    atStart: Boolean,
    gap: (Int) -> String = { "" },
    text: suspend (from: Int, length: Int) -> String?,
): WhiteBearEdgeText? {
    val start = range.first.coerceIn(0, count)
    val end = range.second.coerceIn(start, count)
    if (start == end) return null
    suspend fun part(from: Int, to: Int) = if (to > from) text(from, to - from).orEmpty() else ""
    val from = if (atStart) start else maxOf(start, end - AROUND)
    val to = if (atStart) minOf(end, start + AROUND) else end
    // Where the selection is longer than the excerpt, its far end is out of sight.
    val before = if (from == start) part(maxOf(0, start - AROUND), start) + (if (start > 0) gap(start) else "") else ""
    val after = if (to == end) (if (end < count) gap(end) else "") + part(end, minOf(count, end + AROUND)) else ""
    return WhiteBearEdgeText(whiteBearOneLine(before), whiteBearOneLine(part(from, to)), whiteBearOneLine(after), atStart)
}

/** The same from the letters recognised in a picture. */
internal suspend fun whiteBearEdgeText(symbols: List<OcrSymbolInfo>, range: Pair<Int, Int>, atStart: Boolean): WhiteBearEdgeText? {
    fun gap(at: Int) = when {
        symbols[at - 1].parentLine !== symbols[at].parentLine -> "\n"
        symbols[at - 1].parentElement !== symbols[at].parentElement -> " "
        else -> ""
    }
    return whiteBearEdgeText(range, symbols.size, atStart, ::gap) { from, length ->
        buildString {
            for (i in from until from + length) {
                if (i > from) append(gap(i))
                append(symbols[i].symbol.text)
            }
        }
    }
}

private fun String.isRightToLeft(): Boolean = firstNotNullOfOrNull {
    when (it.directionality) {
        CharDirectionality.LEFT_TO_RIGHT -> false
        CharDirectionality.RIGHT_TO_LEFT, CharDirectionality.RIGHT_TO_LEFT_ARABIC -> true
        else -> null
    }
} ?: false

/**
 * The strip: the dragged end stands in the middle as an upright line, the taken letters bold on
 * the colour of the selection, the ones left out dim beside them.
 */
@Composable
internal fun WhiteBearSelectionStrip(edge: WhiteBearEdgeText?, height: Dp, highlightColor: Color) {
    val accent = MaterialTheme.colorScheme.primary
    val dim = whiteBearNoteColor()
    val shape = RoundedCornerShape(14.dp)
    val measurer = rememberTextMeasurer()
    val sides = remember(edge, accent, dim, highlightColor) {
        edge?.let {
            val out = SpanStyle(color = dim)
            val taken = SpanStyle(color = accent, fontWeight = FontWeight.Bold, background = highlightColor)
            fun side(vararg parts: Pair<String, SpanStyle>): AnnotatedString = buildAnnotatedString {
                parts.forEach { (text, style) -> withStyle(style) { append(text) } }
            }
            val style = TextStyle(fontSize = 20.sp)
            val first = if (it.atStart) side(it.before to out) else side(it.before to out, it.selected to taken)
            val second = if (it.atStart) side(it.selected to taken, it.after to out) else side(it.after to out)
            fun measured(text: AnnotatedString) = measurer.measure(text, style, softWrap = false, maxLines = 1)
            // Read from the right, what comes first stands at the right of the middle.
            if (it.selected.isRightToLeft()) measured(second) to measured(first) else measured(first) to measured(second)
        }
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.background)
            .border(1.25.dp, accent, shape)
    ) {
        val (left, right) = sides ?: return@Canvas
        val middle = size.width / 2f
        val line = 2.dp.toPx()
        drawText(left, topLeft = Offset(middle - line / 2 - left.size.width, (size.height - left.size.height) / 2f))
        drawText(right, topLeft = Offset(middle + line / 2, (size.height - right.size.height) / 2f))
        drawRect(accent, Offset(middle - line / 2, 6.dp.toPx()), Size(line, size.height - 12.dp.toPx()))
    }
}
