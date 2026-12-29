package com.aryan.reader.whitebear

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
 * shiroikuma fork: the passage a link asks to be marked ([WhiteBearOpenLink]) — shown in the
 * book's ordinary reading view, and gone at the first touch or after a while.
 *
 * It is not a search: no bar, no list of results and no keyboard come with it, and nothing is
 * written into the book's annotations. It only uses the way a reader's search paints: the
 * readers are handed the quote in the place of the search's query, led by [SIGN], and where
 * they paint the hits of a query they paint the quote instead — the whole of it, also where a
 * line, a page or a paragraph ends inside it ([whiteBearQuoteRanges]). The scrolling EPUB is
 * told through its WebView.
 */
object WhiteBearQuoteMark {
    /** Leads a query that is a quote to be marked; no keyboard types it. */
    const val SIGN = '\uE000'

    /** How long the mark stays once a reader has painted it. */
    private const val SHOWN_MS = 12_000L

    /** How long a mark that no reader paints is waited for. */
    private const val WAIT_MS = 40_000L

    /** How often, and how many times, the scrolling EPUB is asked to paint it. */
    private const val ASK_MS = 400L
    private const val ASKS = 40

    private val main = Handler(Looper.getMainLooper())
    private val end = Runnable { clear() }
    private val ask = Runnable { askWebViews() }

    /** The quote that is marked now. */
    var quote by mutableStateOf<String?>(null)
        private set

    @Volatile
    private var painted = false

    @Volatile
    private var toScroll = false
    private var asksLeft = 0

    /** On the main thread: [text] is marked from now on. */
    fun mark(text: String?) {
        val wanted = text?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        clear()
        if (wanted.length < 2) return
        quote = wanted
        painted = false
        toScroll = true
        asksLeft = ASKS
        main.postDelayed(end, WAIT_MS)
        main.postDelayed(ask, ASK_MS)
    }

    /** What the readers are handed as their search's query: the search's own, else the quote. */
    fun over(query: String): String {
        if (query.isNotBlank()) return query
        return quote?.let { SIGN + it } ?: query
    }

    /** A reader has painted the quote: from now it stays for a while only. May come from any thread. */
    fun seen() {
        if (painted || quote == null) return
        painted = true
        main.removeCallbacks(end)
        main.postDelayed(end, SHOWN_MS)
    }

    /** Whether the reader that has found the quote is to bring it to the screen; true once for a mark. */
    fun takeScroll(): Boolean {
        if (!toScroll) return false
        toScroll = false
        return true
    }

    /** The screen was touched. */
    fun touched() {
        if (quote != null) main.post(end)
    }

    fun clear() {
        main.removeCallbacks(end)
        main.removeCallbacks(ask)
        if (quote == null) return
        quote = null
        toScroll = false
        WhiteBearScreenState.liveWebViews().forEach { view ->
            runCatching { view.evaluateJavascript("window.whiteBearClearQuoteMark && window.whiteBearClearQuoteMark();", null) }
        }
    }

    /**
     * The scrolling EPUB has no query to be handed: its page is asked to mark the quote, again
     * and again until the chapter is there and has it.
     */
    private fun askWebViews() {
        val text = quote ?: return
        if (asksLeft-- <= 0) return
        val views = WhiteBearScreenState.liveWebViews()
        if (views.isEmpty()) {
            main.postDelayed(ask, ASK_MS)
            return
        }
        var open = views.size
        var found = false
        val script = "window.whiteBearMarkQuote ? window.whiteBearMarkQuote(${JSONObject.quote(text)}) : \"\";"
        for (view in views) {
            val asked = runCatching {
                view.evaluateJavascript(script) { answer ->
                    if (answer?.contains("marked") == true) found = true
                    if (--open == 0) answered(found)
                }
            }
            if (asked.isFailure && --open == 0) answered(found)
        }
    }

    private fun answered(found: Boolean) {
        if (quote == null) return
        if (found) seen() else main.postDelayed(ask, ASK_MS)
    }
}

/** The quote [query] asks to be marked, or null where it is a search's own query. */
fun whiteBearMarkedQuote(query: String): String? =
    if (query.length > 2 && query[0] == WhiteBearQuoteMark.SIGN) query.substring(1) else null

/** The shortest piece of a quote that is marked where the quote goes on outside the text. */
private const val LEAST_PIECE = 8

/** [c] as the quote is compared, or 0 where it is passed over: a gap, a hyphen, a mark without width. */
private fun quoteKey(c: Char): Char = when {
    c <= ' ' || c.isWhitespace() || Character.isSpaceChar(c) -> 0.toChar()
    c == '-' || c == '\u00AD' || c == '\u2010' || c == '\u2011' -> 0.toChar()
    c == '\u200B' || c == '\u200C' || c == '\u200D' || c == '\u2060' || c == '\uFEFF' -> 0.toChar()
    c == '\uFFFE' || c == '\uFFFF' -> 0.toChar()
    else -> c.lowercaseChar()
}

/** How many letters of [text] count when a quote is compared: all but its gaps and hyphens. */
fun whiteBearQuoteLetters(text: CharSequence): Int = text.count { quoteKey(it).code != 0 }

private fun isLineBreak(c: Char): Boolean = c == '\n' || c == '\r' || c == '\u0002' || c == '\uFFFE'

/**
 * Where [quote] stands in [text]: the ranges of [text] to mark, first letter to last.
 *
 * The two are compared letter by letter without their gaps and hyphens, so a quote that was put
 * together from the words of a screen is found over the ends of lines and over a word that is
 * divided there. Every place where the whole quote stands is given.
 *
 * Where it does not stand whole, the text may hold a part of it, the rest being in the text
 * before or after — a paragraph that goes on overleaf, a sentence over two pages. Then the piece
 * is given with which the text ends and the quote begins, and the one with which the text begins
 * and the quote ends; and the whole text where it lies inside the quote. With [byLines] — a
 * page of a PDF, which has a header and a footer round its text — a piece may instead end with
 * any line of the text, or begin with one.
 */
fun whiteBearQuoteRanges(text: CharSequence, quote: String, byLines: Boolean = false): List<IntRange> {
    val found = whiteBearQuoteFound(text, quote, byLines)
    return found.whole.ifEmpty { listOfNotNull(found.head, found.tail).ifEmpty { listOfNotNull(found.inside) } }
}

/**
 * What [whiteBearQuoteRanges] finds, each kind by itself: every place where the quote stands
 * [whole]; else the piece the quote begins with ([head]) and the one it ends with ([tail]); else
 * the whole text where it lies [inside] the quote.
 */
class WhiteBearQuoteFound(
    val whole: List<IntRange> = emptyList(),
    val head: IntRange? = null,
    val tail: IntRange? = null,
    val inside: IntRange? = null,
)

fun whiteBearQuoteFound(text: CharSequence, quote: String, byLines: Boolean = false): WhiteBearQuoteFound {
    val needle = buildString { for (c in quote) quoteKey(c).takeIf { it.code != 0 }?.let(::append) }
    if (needle.length < 2 || text.isEmpty()) return WhiteBearQuoteFound()
    val keys = StringBuilder(text.length)
    val at = IntArray(text.length)
    // For each letter kept: whether a line ends between it and the next one.
    val ends = BooleanArray(text.length)
    var broke = false
    for (i in text.indices) {
        val c = text[i]
        val key = quoteKey(c)
        if (key.code == 0) {
            if (isLineBreak(c)) broke = true
            continue
        }
        if (broke && keys.isNotEmpty()) ends[keys.length - 1] = true
        broke = false
        at[keys.length] = i
        keys.append(key)
    }
    val count = keys.length
    if (count == 0) return WhiteBearQuoteFound()
    ends[count - 1] = true
    val hay = keys.toString()

    val whole = ArrayList<IntRange>()
    var from = 0
    while (from <= count - needle.length) {
        val found = hay.indexOf(needle, from)
        if (found < 0) break
        whole += at[found]..at[found + needle.length - 1]
        from = found + needle.length
    }
    if (whole.isNotEmpty()) return WhiteBearQuoteFound(whole = whole)

    val most = minOf(needle.length - 1, count)
    if (most < LEAST_PIECE) return WhiteBearQuoteFound()
    // The piece the quote begins with: it ends where the text ends, or with a line of it.
    var head = 0
    var headEnd = -1
    for (e in count - 1 downTo 0) {
        if (!(e == count - 1 || (byLines && ends[e]))) continue
        var k = minOf(most, e + 1)
        while (k >= LEAST_PIECE && k > head) {
            if (needle[k - 1] == hay[e] && hay.regionMatches(e - k + 1, needle, 0, k)) {
                head = k
                headEnd = e
                break
            }
            k--
        }
    }
    val headPiece = if (head > 0) at[headEnd - head + 1]..at[headEnd] else null
    // The piece the quote ends with: it begins where the text begins, or with a line of it.
    var tail = 0
    var tailStart = -1
    for (s in 0 until count) {
        if (!(s == 0 || (byLines && ends[s - 1]))) continue
        var k = minOf(most, count - s)
        while (k >= LEAST_PIECE && k > tail) {
            if (needle[needle.length - k] == hay[s] && hay.regionMatches(s, needle, needle.length - k, k)) {
                tail = k
                tailStart = s
                break
            }
            k--
        }
    }
    val tailPiece = if (tail > 0) at[tailStart]..at[tailStart + tail - 1] else null
    val inside = if (headPiece == null && tailPiece == null && !byLines && count >= LEAST_PIECE && needle.contains(hay)) {
        at[0]..at[count - 1]
    } else {
        null
    }
    return WhiteBearQuoteFound(head = headPiece, tail = tailPiece, inside = inside)
}
