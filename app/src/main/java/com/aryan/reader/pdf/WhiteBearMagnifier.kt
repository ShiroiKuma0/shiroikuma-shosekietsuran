package com.aryan.reader.pdf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// shiroikuma fork: the lens of a text selection. The selection follows the point of contact, so
// the finger stands on the very line being selected, and a lens close above it is covered. The
// lens is wide and shows the lines around as well, so that one sees where on the page one is.

/** What the lens would like to be; it takes less where the window has less. */
internal val WhiteBearMagnifierWidth = 600.dp
internal val WhiteBearMagnifierHeight = 160.dp

/** Lower than this it is not squeezed in above the finger, but goes beside it. */
internal val WhiteBearMagnifierLeastHeight = 90.dp

/** From the bottom of the selected line to the lens: the line and the fingertip fit between. */
internal val WhiteBearMagnifierClearance = 80.dp

/** How much larger than on the screen the text is in the lens, at any zoom of the page. */
internal const val WHITE_BEAR_MAGNIFIER_ZOOM = 1.6f

/**
 * Where the lens stands, in the window: above the finger, lower where there is little room; where
 * there is too little, at the top edge and to the side of the finger that has more room.
 */
internal fun whiteBearMagnifierBounds(
    lineX: Float,
    lineBottom: Float,
    window: IntSize,
    wanted: IntSize,
    leastHeight: Int,
    clearance: Float,
    margin: Int,
): IntRect {
    val widest = (window.width - 2 * margin).coerceAtLeast(1)
    val room = (lineBottom - clearance - margin).roundToInt()
    if (room >= leastHeight) {
        val width = wanted.width.coerceAtMost(widest)
        val height = wanted.height.coerceAtMost(room)
        val left = (lineX - width / 2f).roundToInt().coerceIn(margin, margin + widest - width)
        val top = (lineBottom - clearance).roundToInt() - height
        return IntRect(left, top, left + width, top + height)
    }
    val toLeft = lineX > window.width / 2f
    val side = (if (toLeft) lineX - clearance - margin else window.width - margin - lineX - clearance).roundToInt()
    val width = side.coerceIn(minOf(leastHeight * 2, widest), maxOf(leastHeight * 2, widest)).coerceAtMost(minOf(wanted.width, widest))
    val left = if (toLeft) margin else margin + widest - width
    return IntRect(left, margin, left + width, margin + wanted.height)
}

/** How large one content pixel of the page is in the window now; null while it cannot be told. */
internal fun whiteBearContentScale(coordinates: LayoutCoordinates?, at: Offset, toScreen: (Offset) -> Offset): Float? {
    if (coordinates == null || !coordinates.isAttached) return null
    val a = coordinates.localToWindow(toScreen(at))
    val b = coordinates.localToWindow(toScreen(at + Offset(100f, 0f)))
    return ((b - a).getDistance() / 100f).takeIf { it.isFinite() && it > 0f }
}

/**
 * The part of the page in the lens, in content pixels: centred on [center] but kept on the page;
 * a page smaller than the lens is centred in it.
 */
internal fun whiteBearMagnifierWindow(center: Offset, content: Size, lens: Size, zoom: Float): Rect {
    fun start(at: Float, whole: Float, part: Float) =
        if (part >= whole) (whole - part) / 2f else (at - part / 2f).coerceIn(0f, whole - part)
    val size = Size(lens.width / zoom, lens.height / zoom)
    return Rect(Offset(start(center.x, content.width, size.width), start(center.y, content.height, size.height)), size)
}

/** The lens: the page itself, every sharp tile that reaches into it, and the selection. */
@Composable
internal fun WhiteBearMagnifierLens(
    sourceBitmap: ImageBitmap,
    tiles: List<PdfTile>,
    center: Offset,
    content: Size,
    lens: IntSize,
    zoom: Float,
    selection: List<android.graphics.Rect>,
    highlightColor: Color,
    colorFilter: ColorFilter?,
) {
    val shape = RoundedCornerShape(18.dp)
    val size = with(LocalDensity.current) { Modifier.size(lens.width.toDp(), lens.height.toDp()) }
    Canvas(
        size
            .clip(shape)
            .background(MaterialTheme.colorScheme.background)
            .border(1.25.dp, MaterialTheme.colorScheme.primary, shape)
    ) {
        val part = whiteBearMagnifierWindow(center, content, this.size, zoom)
        withTransform({
            scale(zoom, zoom, Offset.Zero)
            translate(-part.left, -part.top)
        }) {
            drawInto(sourceBitmap, Rect(Offset.Zero, content), colorFilter)
            tiles.forEach { tile ->
                val at = Rect(
                    tile.renderRect.left.toFloat(), tile.renderRect.top.toFloat(),
                    tile.renderRect.right.toFloat(), tile.renderRect.bottom.toFloat()
                )
                // A recycled bitmap must never be drawn.
                if (!tile.bitmap.isRecycled && at.overlaps(part)) drawInto(tile.bitmap.asImageBitmap(), at, colorFilter)
            }
            selection.forEach {
                drawRect(
                    highlightColor,
                    Offset(it.left.toFloat(), it.top.toFloat()),
                    Size(it.width().toFloat(), it.height().toFloat())
                )
            }
        }
    }
}

private fun DrawScope.drawInto(image: ImageBitmap, at: Rect, filter: ColorFilter?) {
    if (image.width <= 0 || image.height <= 0 || at.isEmpty) return
    withTransform({
        translate(at.left, at.top)
        scale(at.width / image.width, at.height / image.height, Offset.Zero)
    }) { drawImage(image, colorFilter = filter) }
}

/** The bounds of the lens in a window of the size [window], from the measures above, with a [strip] over it. */
internal fun Density.whiteBearLensBounds(line: Offset, window: IntSize, strip: Dp = 0.dp): IntRect = whiteBearMagnifierBounds(
    lineX = line.x,
    lineBottom = line.y,
    window = window,
    wanted = IntSize(WhiteBearMagnifierWidth.roundToPx(), (WhiteBearMagnifierHeight + strip).roundToPx()),
    leastHeight = (WhiteBearMagnifierLeastHeight + strip).roundToPx(),
    clearance = WhiteBearMagnifierClearance.toPx(),
    margin = 8.dp.roundToPx()
)

/**
 * The same lens for the text of a book. There it is Android's own magnifier, which copies what the
 * screen shows, set to the size, the place and the enlargement of the one above. [line] is the
 * end of the selection within the node of the [root] size, unspecified while nothing is dragged;
 * the lens is centred [sourceAbove] over it.
 */
@Composable
internal fun whiteBearTextMagnifier(line: () -> Offset, root: () -> IntSize?, sourceAbove: Dp = 0.dp): Modifier {
    val density = LocalDensity.current
    val latestLine by rememberUpdatedState(line)
    val latestRoot by rememberUpdatedState(root)
    // Read when the lens is drawn, so that a move of the finger alone recomposes nothing.
    val bounds by remember(density) {
        derivedStateOf {
            val at = latestLine()
            val window = latestRoot()
            if (at.isSpecified && window != null) density.whiteBearLensBounds(at, window) else null
        }
    }
    val size by remember { derivedStateOf { bounds?.size } }
    val lens = size ?: return Modifier
    return Modifier.magnifier(
        sourceCenter = {
            val at = latestLine()
            if (at.isSpecified) Offset(at.x, at.y - sourceAbove.toPx()) else Offset.Unspecified
        },
        magnifierCenter = {
            bounds?.let { Offset((it.left + it.right) / 2f, (it.top + it.bottom) / 2f) } ?: Offset.Unspecified
        },
        zoom = WHITE_BEAR_MAGNIFIER_ZOOM,
        size = with(density) { DpSize(lens.width.toDp(), lens.height.toDp()) },
        cornerRadius = 18.dp,
        elevation = 8.dp
    )
}
