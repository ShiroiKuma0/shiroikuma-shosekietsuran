package com.aryan.reader.whitebear

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import androidx.core.graphics.createBitmap
import com.aryan.reader.pdf.DummyTextPage
import com.aryan.reader.pdf.ReaderDocument
import com.aryan.reader.pdf.ReaderLink
import com.aryan.reader.pdf.ReaderPage
import com.aryan.reader.pdf.ReaderTextPage
import com.aryan.reader.pdf.ReaderTextRect
import com.aryan.reader.pdf.ReaderWebLinks
import io.legere.pdfiumandroid.api.Bookmark
import java.io.File
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * A DjVu file as a document of the PDF viewer (白い熊, 2026-12-28).
 *
 * The viewer was written for PDF, so a DjVu page speaks PDF's language: its size is given in
 * points (pixels × 72 ÷ the page's dots per inch) and its page space has the origin at the
 * bottom left with y upwards — the same as DjVu's own, scaled. Text, links and the outline come
 * from the file's hidden text, annotations and bookmarks; a file without hidden text has none,
 * like a scanned PDF.
 */
internal class WhiteBearDjvuDocument private constructor(
    private var handle: Long,
    private val file: File,
    private val deleteOnClose: Boolean,
) : ReaderDocument {

    /** Calls into the open document share this; closing takes it alone. */
    private val gate = ReentrantReadWriteLock()
    private val pages = WhiteBearDjvuNative.pageCount(handle)
    private val sizes = HashMap<Int, Size>()
    private val texts = object : LinkedHashMap<Int, WhiteBearDjvuText?>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, WhiteBearDjvuText?>?) = size > TEXTS_KEPT
    }

    /** A page's size: in pixels, and what one pixel is in points. */
    class Size(val widthPx: Int, val heightPx: Int, dpi: Int) {
        val scale = 72f / dpi
        val width = widthPx * scale
        val height = heightPx * scale
    }

    private inline fun <T> whileOpen(otherwise: T, call: (Long) -> T): T = gate.read {
        if (handle == 0L) otherwise else call(handle)
    }

    override suspend fun getPageCount(): Int = pages

    internal fun size(pageIndex: Int): Size? {
        if (pageIndex !in 0 until pages) return null
        synchronized(sizes) { sizes[pageIndex] }?.let { return it }
        val numbers = IntArray(4)
        if (!whileOpen(false) { WhiteBearDjvuNative.pageInfo(it, pageIndex, numbers) }) return null
        if (numbers[0] <= 0 || numbers[1] <= 0 || numbers[2] <= 0) return null
        return Size(numbers[0], numbers[1], numbers[2]).also { synchronized(sizes) { sizes[pageIndex] = it } }
    }

    override suspend fun openPage(pageIndex: Int): ReaderPage? = withContext(Dispatchers.IO) {
        size(pageIndex)?.let { WhiteBearDjvuPage(this@WhiteBearDjvuDocument, pageIndex, it) }
    }

    override suspend fun getPageAspectRatio(pageIndex: Int): Float? = withContext(Dispatchers.IO) {
        size(pageIndex)?.let { it.widthPx.toFloat() / it.heightPx.toFloat() }
    }

    override suspend fun renderPageThumbnail(pageIndex: Int, widthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val size = size(pageIndex) ?: return@withContext null
        if (widthPx <= 0) return@withContext null
        val height = (widthPx.toFloat() * size.heightPx / size.widthPx).toInt().coerceAtLeast(1)
        val bitmap = createBitmap(widthPx, height)
        bitmap.eraseColor(Color.WHITE)
        if (render(pageIndex, bitmap, 0, 0, widthPx, height)) bitmap else null
    }

    internal fun render(pageIndex: Int, bitmap: Bitmap, startX: Int, startY: Int, sizeX: Int, sizeY: Int): Boolean {
        if (bitmap.isRecycled || sizeX <= 0 || sizeY <= 0) return false
        return whileOpen(false) { WhiteBearDjvuNative.render(it, pageIndex, bitmap, startX, startY, sizeX, sizeY) }
    }

    /** The hidden text of a page, or null when it has none. The last few pages are kept. */
    internal fun text(pageIndex: Int, size: Size): WhiteBearDjvuText? {
        synchronized(texts) { if (texts.containsKey(pageIndex)) return texts[pageIndex] }
        val read = whileOpen(null) { WhiteBearDjvuNative.pageText(it, pageIndex) }
        val made = runCatching {
            @Suppress("UNCHECKED_CAST")
            val words = read?.getOrNull(0) as? Array<String?>
            val numbers = read?.getOrNull(1) as? IntArray
            if (words == null || numbers == null) null else WhiteBearDjvuText.of(words, numbers, size.scale)
        }.getOrNull()
        synchronized(texts) { texts[pageIndex] = made }
        return made
    }

    internal fun links(pageIndex: Int, size: Size): List<ReaderLink> {
        val read = whileOpen(null) { WhiteBearDjvuNative.links(it, pageIndex) } ?: return emptyList()
        @Suppress("UNCHECKED_CAST")
        val addresses = read.getOrNull(0) as? Array<String?> ?: return emptyList()
        val numbers = read.getOrNull(1) as? IntArray ?: return emptyList()
        return addresses.indices.mapNotNull { i ->
            if (numbers.size < (i + 1) * 5) return@mapNotNull null
            val target = numbers[i * 5]
            val address = addresses[i]?.takeIf { it.isNotBlank() }
            // A link that stays in the document is a page; any other is an address.
            if (target < 0 && (address == null || address.startsWith("#"))) return@mapNotNull null
            ReaderLink(
                uri = if (target >= 0) null else address,
                destPageIdx = target.takeIf { it >= 0 },
                // Page space: the upper edge is the greater value.
                bounds = RectF(
                    numbers[i * 5 + 1] * size.scale, numbers[i * 5 + 4] * size.scale,
                    numbers[i * 5 + 3] * size.scale, numbers[i * 5 + 2] * size.scale,
                ),
            )
        }
    }

    override suspend fun getTableOfContents(): List<Bookmark> = withContext(Dispatchers.IO) {
        val read = whileOpen(null) { WhiteBearDjvuNative.outline(it) } ?: return@withContext emptyList()
        @Suppress("UNCHECKED_CAST")
        val titles = read.getOrNull(0) as? Array<String?> ?: return@withContext emptyList()
        val numbers = read.getOrNull(1) as? IntArray ?: return@withContext emptyList()
        val top = ArrayList<Bookmark>()
        // The entries come in reading order with their depth; the last one seen at each depth
        // is the parent of what follows one deeper.
        val parents = ArrayList<Bookmark>()
        for (i in titles.indices) {
            if (numbers.size < (i + 1) * 2) break
            val depth = numbers[i * 2 + 1].coerceIn(0, parents.size)
            val entry = Bookmark().apply {
                title = titles[i]?.trim().orEmpty()
                pageIdx = numbers[i * 2].toLong()
            }
            if (depth == 0) top += entry else parents[depth - 1].children += entry
            while (parents.size > depth) parents.removeAt(parents.size - 1)
            parents += entry
        }
        top
    }

    /** Title, author and whatever else the file says of itself, by key in lower case. */
    internal fun metadata(): Map<String, String> {
        val read = whileOpen(null) { WhiteBearDjvuNative.metadata(it) } ?: return emptyMap()
        @Suppress("UNCHECKED_CAST")
        val pairs = read.getOrNull(0) as? Array<String?> ?: return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (i in 0 until pairs.size / 2) {
            val key = pairs[i * 2]?.trim()?.lowercase().orEmpty()
            val value = pairs[i * 2 + 1]?.trim().orEmpty()
            if (key.isNotEmpty() && value.isNotEmpty()) out.putIfAbsent(key, value)
        }
        return out
    }

    override fun close() {
        val was = gate.write { handle.also { handle = 0L } }
        if (was != 0L) WhiteBearDjvuNative.close(was)
        if (deleteOnClose) runCatching { file.delete() }
    }

    companion object {
        private const val TEXTS_KEPT = 6
        private const val TAG = "WhiteBearDjvu"

        /**
         * The file behind [uri], opened. DjVuLibre reads a file by its path: where the path is
         * ours to read it is read in place, otherwise a copy is made in the cache directory and
         * removed when the document is closed.
         */
        suspend fun open(context: Context, uri: Uri): WhiteBearDjvuDocument = withContext(Dispatchers.IO) {
            if (!WhiteBearDjvuNative.ensureLoaded()) throw IllegalStateException("The DjVu library is not there")
            val inPlace = when {
                uri.scheme.equals("file", ignoreCase = true) -> uri.path?.let(::File)
                else -> runCatching { WhiteBearPathAccess.fileFor(uri) }.getOrNull()
            }?.takeIf { it.isFile && it.canRead() }
            if (inPlace != null) {
                val handle = WhiteBearDjvuNative.open(inPlace.absolutePath.toByteArray(Charsets.UTF_8))
                if (handle != 0L) return@withContext WhiteBearDjvuDocument(handle, inPlace, deleteOnClose = false)
                // The library could not open it where it lies — its name, perhaps. A copy
                // under a plain name tells a file that is not DjVu from a path it cannot take.
                Timber.tag(TAG).w("Not opened in place, trying a copy: $uri")
            }
            val copy = copy(context, uri)
            val handle = try {
                WhiteBearDjvuNative.open(copy.absolutePath.toByteArray(Charsets.UTF_8))
            } catch (e: Throwable) {
                runCatching { copy.delete() }
                throw e
            }
            if (handle == 0L) {
                runCatching { copy.delete() }
                Timber.tag(TAG).w("Not a DjVu document that can be read: $uri")
                throw IllegalArgumentException("Failed to open DjVu")
            }
            WhiteBearDjvuDocument(handle, copy, deleteOnClose = true)
        }

        /** The first page, [targetHeight] high, as the book's picture in the library. */
        suspend fun cover(context: Context, uri: Uri, targetHeight: Int): Bitmap? = withContext(Dispatchers.IO) {
            runCatching {
                open(context, uri).use { document ->
                    val size = document.size(0) ?: return@use null
                    val height = targetHeight.coerceIn(1, 4096)
                    val width = (height.toFloat() * size.widthPx / size.heightPx).roundToInt().coerceIn(1, 4096)
                    val bitmap = createBitmap(width, height)
                    bitmap.eraseColor(Color.WHITE)
                    if (document.render(0, bitmap, 0, 0, width, height)) bitmap else null
                }
            }.onFailure { Timber.tag(TAG).w(it, "No cover from $uri") }.getOrNull()
        }

        /** What the file says of itself — "title", "author", "subject", "keywords", … */
        suspend fun describe(context: Context, uri: Uri): Map<String, String> = withContext(Dispatchers.IO) {
            runCatching { open(context, uri).use { it.metadata() } }
                .onFailure { Timber.tag(TAG).w(it, "No metadata from $uri") }
                .getOrDefault(emptyMap())
        }

        private fun copy(context: Context, uri: Uri): File {
            val copy = File(context.cacheDir, "temp_djvu_${System.nanoTime()}.djvu")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    copy.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalArgumentException("Failed to open DjVu")
            } catch (e: Exception) {
                runCatching { copy.delete() }
                throw e
            }
            return copy
        }
    }
}

internal class WhiteBearDjvuPage(
    private val document: WhiteBearDjvuDocument,
    private val index: Int,
    private val size: WhiteBearDjvuDocument.Size,
) : ReaderPage {
    override suspend fun getPageWidthPoint(): Int = size.width.roundToInt().coerceAtLeast(1)
    override suspend fun getPageHeightPoint(): Int = size.height.roundToInt().coerceAtLeast(1)

    // The page's own rotation is applied when it is drawn, and its size is given as shown.
    override suspend fun getPageRotation(): Int = 0

    override suspend fun renderPageBitmap(
        bitmap: Bitmap, startX: Int, startY: Int, drawSizeX: Int, drawSizeY: Int, renderAnnot: Boolean,
    ) {
        withContext(Dispatchers.IO) { document.render(index, bitmap, startX, startY, drawSizeX, drawSizeY) }
    }

    override suspend fun mapRectToDevice(startX: Int, startY: Int, sizeX: Int, sizeY: Int, rotate: Int, coords: RectF): Rect {
        val x = sizeX / size.width
        val y = sizeY / size.height
        return Rect(
            (startX + coords.left * x).roundToInt(),
            (startY + (size.height - coords.top) * y).roundToInt(),
            (startX + coords.right * x).roundToInt(),
            (startY + (size.height - coords.bottom) * y).roundToInt(),
        )
    }

    override suspend fun mapDeviceCoordsToPage(
        startX: Int, startY: Int, sizeX: Int, sizeY: Int, rotate: Int, deviceX: Int, deviceY: Int,
    ): PointF {
        if (sizeX <= 0 || sizeY <= 0) return PointF()
        return PointF(
            (deviceX - startX) * size.width / sizeX,
            size.height - (deviceY - startY) * size.height / sizeY,
        )
    }

    override suspend fun openTextPage(): ReaderTextPage = withContext(Dispatchers.IO) {
        document.text(index, size)?.let(::WhiteBearDjvuTextPage) ?: DummyTextPage()
    }

    override suspend fun getLinks(): List<ReaderLink> = withContext(Dispatchers.IO) { document.links(index, size) }

    override fun getNativePointer(): Long = 0L
    override fun close() = Unit
}

/**
 * The hidden text of a page, letter by letter as the viewer asks for it.
 *
 * DjVu keeps a box for each word (or line, where the file goes no deeper). The letters of a
 * word share its box in equal parts; between two words of a line stands a space, between two
 * lines a line break, as the PDF engine gives them.
 */
internal class WhiteBearDjvuText(
    val text: String,
    /** Four numbers a letter: left, top, right, bottom in points; the top is the greater. */
    private val boxes: FloatArray,
    /** The line of each letter. */
    private val lines: IntArray,
) {
    fun box(index: Int): RectF? {
        if (index !in text.indices) return null
        return RectF(boxes[index * 4], boxes[index * 4 + 1], boxes[index * 4 + 2], boxes[index * 4 + 3])
    }

    /** One box for each line that the letters from [start] on, [count] of them, lie in. */
    fun rects(start: Int, count: Int, into: MutableList<ReaderTextRect>) {
        val from = start.coerceIn(0, text.length)
        val to = (from + count.coerceAtLeast(0)).coerceAtMost(text.length)
        var line = Int.MIN_VALUE
        var rect: RectF? = null
        for (i in from until to) {
            if (text[i].isWhitespace()) continue
            val left = boxes[i * 4]
            val top = boxes[i * 4 + 1]
            val right = boxes[i * 4 + 2]
            val bottom = boxes[i * 4 + 3]
            val current = rect
            if (current == null || lines[i] != line) {
                current?.let { into += ReaderTextRect(it) }
                rect = RectF(left, top, right, bottom)
                line = lines[i]
            } else {
                current.left = minOf(current.left, left)
                current.right = maxOf(current.right, right)
                current.top = maxOf(current.top, top)
                current.bottom = minOf(current.bottom, bottom)
            }
        }
        rect?.let { into += ReaderTextRect(it) }
    }

    /** The letter at a point, the nearest one where several are within the tolerance; or -1. */
    fun indexAt(x: Double, y: Double, xTolerance: Double, yTolerance: Double): Int {
        var best = -1
        var bestDistance = Double.MAX_VALUE
        for (i in text.indices) {
            if (text[i].isWhitespace()) continue
            val left = boxes[i * 4]
            val top = boxes[i * 4 + 1]
            val right = boxes[i * 4 + 2]
            val bottom = boxes[i * 4 + 3]
            if (x < left - xTolerance || x > right + xTolerance) continue
            if (y < bottom - yTolerance || y > top + yTolerance) continue
            val dx = if (x < left) left - x else if (x > right) x - right else 0.0
            val dy = if (y < bottom) bottom - y else if (y > top) y - top else 0.0
            // A letter on the right line wins over a nearer one a line away.
            val distance = dx + dy * 4
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        return best
    }

    companion object {
        fun of(words: Array<String?>, numbers: IntArray, scale: Float): WhiteBearDjvuText? {
            val text = StringBuilder()
            val boxes = ArrayList<Float>()
            val lines = ArrayList<Int>()
            var lastLine = Int.MIN_VALUE
            // A gap takes no room: it sits at the right edge of the letter before it.
            fun gap(with: String, line: Int) {
                val at = boxes.size - 4
                for (c in with) {
                    text.append(c)
                    boxes += boxes[at + 2]; boxes += boxes[at + 1]; boxes += boxes[at + 2]; boxes += boxes[at + 3]
                    lines += line
                }
            }
            for (i in words.indices) {
                if (numbers.size < (i + 1) * 5) break
                val word = words[i]?.trim { it.isWhitespace() || it.isISOControl() }.orEmpty()
                if (word.isEmpty()) continue
                val left = numbers[i * 5] * scale
                val bottom = numbers[i * 5 + 1] * scale
                val right = numbers[i * 5 + 2] * scale
                val top = numbers[i * 5 + 3] * scale
                val line = numbers[i * 5 + 4]
                if (text.isNotEmpty()) gap(if (line == lastLine) " " else "\r\n", lastLine)
                lastLine = line
                val width = right - left
                val height = top - bottom
                // Text set downwards: a narrow, tall box of more than one letter.
                val downwards = word.length > 1 && height > width * 1.5f
                for (k in word.indices) {
                    val c = word[k]
                    text.append(if (c == '\n' || c == '\r') ' ' else c)
                    if (downwards) {
                        boxes += left
                        boxes += top - height * k / word.length
                        boxes += right
                        boxes += top - height * (k + 1) / word.length
                    } else {
                        boxes += left + width * k / word.length
                        boxes += top
                        boxes += left + width * (k + 1) / word.length
                        boxes += bottom
                    }
                    lines += line
                }
            }
            if (text.isEmpty()) return null
            return WhiteBearDjvuText(text.toString(), boxes.toFloatArray(), lines.toIntArray())
        }
    }
}

internal class WhiteBearDjvuTextPage(private val page: WhiteBearDjvuText) : ReaderTextPage {
    override suspend fun textPageCountChars(): Int = page.text.length

    override suspend fun textPageGetText(startIndex: Int, count: Int): String? {
        if (count <= 0 || startIndex !in 0..page.text.length) return ""
        return page.text.substring(startIndex, (startIndex + count).coerceAtMost(page.text.length))
    }

    override suspend fun textPageGetRectsForRanges(ranges: IntArray): List<ReaderTextRect>? {
        val out = ArrayList<ReaderTextRect>()
        var i = 0
        while (i + 1 < ranges.size) {
            page.rects(ranges[i], ranges[i + 1], out)
            i += 2
        }
        return out
    }

    override suspend fun textPageGetCharIndexAtPos(x: Double, y: Double, xTolerance: Double, yTolerance: Double): Int =
        page.indexAt(x, y, xTolerance, yTolerance)

    override suspend fun textPageGetCharBox(index: Int): RectF? = page.box(index)
    override suspend fun textPageGetUnicode(index: Int): Int = page.text.getOrNull(index)?.code ?: 0
    override suspend fun loadWebLink(): ReaderWebLinks? = null
    override fun close() = Unit
}
