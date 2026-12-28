package com.aryan.reader.whitebear

import android.graphics.Bitmap
import timber.log.Timber

/**
 * The native side of DjVu: DjVuLibre and our layer over it (`app/src/main/cpp/djvu`), in a
 * library of its own, "whitebear-djvu", which is loaded when the first DjVu file is opened.
 *
 * A handle is a document held open in native memory; [close] ends it, and no call may be made
 * on it afterwards — [WhiteBearDjvuDocument] sees to that.
 */
object WhiteBearDjvuNative {
    @Volatile
    private var loaded: Boolean? = null

    fun ensureLoaded(): Boolean {
        loaded?.let { return it }
        return synchronized(this) {
            loaded ?: run {
                val isLoaded = try {
                    System.loadLibrary("whitebear-djvu")
                    true
                } catch (error: UnsatisfiedLinkError) {
                    Timber.tag("WhiteBearDjvu").e(error, "The DjVu library could not be loaded")
                    false
                }
                loaded = isLoaded
                isLoaded
            }
        }
    }

    /** [path] in UTF-8. Zero when the file is not a DjVu document that can be read. */
    @JvmStatic external fun open(path: ByteArray): Long
    @JvmStatic external fun close(handle: Long)
    @JvmStatic external fun pageCount(handle: Long): Int

    /** Into [out]: width and height in pixels of the page as shown, dots per inch, rotation. */
    @JvmStatic external fun pageInfo(handle: Long, page: Int, out: IntArray): Boolean

    /**
     * The page scaled to [sizeX] by [sizeY] and put at ([startX], [startY]) of [bitmap], as the
     * PDF engine draws a page. The bitmap is ARGB_8888 or RGB_565.
     */
    @JvmStatic external fun render(
        handle: Long, page: Int, bitmap: Bitmap, startX: Int, startY: Int, sizeX: Int, sizeY: Int,
    ): Boolean

    /**
     * The hidden text: the words (`String[]`), and five numbers a word (`int[]`) — left, bottom,
     * right, top in pixels with the origin at the bottom left, and the number of its line.
     */
    @JvmStatic external fun pageText(handle: Long, page: Int): Array<Any?>?

    /** The outline: titles (`String[]`), and two numbers an entry (`int[]`) — page or -1, depth. */
    @JvmStatic external fun outline(handle: Long): Array<Any?>?

    /**
     * The links of a page: addresses (`String[]`), and five numbers a link (`int[]`) — the page
     * it leads to or -1, then left, bottom, right, top as in [pageText].
     */
    @JvmStatic external fun links(handle: Long, page: Int): Array<Any?>?

    /** The document's metadata: key, value, key, value, … (`String[]`), and an empty `int[]`. */
    @JvmStatic external fun metadata(handle: Long): Array<Any?>?
}
