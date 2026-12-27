package com.aryan.reader

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

// shiroikuma fork: a PDF says its title, author and tags in two places - the Info dictionary and
// the XMP block of the catalog - and programs differ in which they believe (白い熊 走査 reads the
// XMP block first). The metadata editor used to write the Info dictionary only, so an edit made
// here was not seen there. This brings the XMP block in line.
//
// The block is edited as text, on purpose: only the properties the edit carries are replaced, and
// every other byte of the block stays as its writer left it. Nothing here depends on an XML
// library, so the result is the same on the phone as in the unit tests.

/**
 * What an edit sets. A null [title], [author] or [description] and an empty list of [tags] take
 * the property out; null [tags] leave it, and so does every property named in [leave].
 */
internal data class WhiteBearXmpEdit(
    val title: String?,
    /** The author as the reader holds it: one string, several writers joined with " & ". */
    val author: String?,
    val description: String?,
    val tags: List<String>?,
    /**
     * Dublin Core properties to keep as they are: "title", "creator", "subject", "description".
     * The editor names a field here that is empty in the edit and was empty in the Info
     * dictionary before - nothing was taken away, so nothing is taken out of the block.
     */
    val leave: Set<String> = emptySet(),
)

private const val DC_NAMESPACE = "http://purl.org/dc/elements/1.1/"
private const val RDF_NAMESPACE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#"
private const val PDF_NAMESPACE = "http://ns.adobe.com/pdf/1.3/"

/**
 * The XMP block [xmp] with [edit] applied, or null where the block is left as it is: nothing in
 * it would change, or it is not a block this can safely edit (not UTF-8, no RDF description, a
 * document type declaration, a prefix bound to something unexpected). A null never fails the
 * edit of the Info dictionary.
 */
internal fun whiteBearEditXmp(xmp: ByteArray, edit: WhiteBearXmpEdit): ByteArray? {
    val text = decodeUtf8(xmp) ?: return null
    val edited = whiteBearEditXmpText(text, edit) ?: return null
    return if (edited == text) null else edited.toByteArray(Charsets.UTF_8)
}

internal fun whiteBearEditXmpText(text: String, edit: WhiteBearXmpEdit): String? {
    if (text.contains("<!DOCTYPE") || text.contains("<!ENTITY")) return null
    val rdf = prefixOf(text, RDF_NAMESPACE) ?: return null
    if (descriptionStart(rdf).find(text) == null) return null
    // The Dublin Core prefix of the block; "dc" where the block has none yet, unless that name
    // is taken by something else.
    val declared = prefixOf(text, DC_NAMESPACE)
    val dc = declared ?: "dc".takeIf { !Regex("""xmlns:dc\s*=""").containsMatchIn(text) } ?: return null

    var out = text
    /** What the property [name] holds now: its entries, or null where it is not in the block. */
    fun standing(name: String): List<String>? = property(dc, name).find(out)?.let { items(rdf, it.value) }
    fun set(name: String, element: String?, after: List<String>) {
        if (name in edit.leave) return
        out = setProperty(out, rdf, dc, prefixOf(out, DC_NAMESPACE) != null, name, element, after) ?: return
    }

    // A property that already says what the edit says is not rewritten: the block keeps the
    // form its writer gave it.
    val title = edit.title?.trim()?.takeIf { it.isNotEmpty() }
    if (title == null || standing("title") != listOf(title)) {
        set("title", title?.let { langAlt(rdf, dc, "title", it) }, emptyList())
    }

    val author = edit.author?.trim()?.takeIf { it.isNotEmpty() }
    val writers = splitWriters(author)
    // The same writers under another way of joining them are left as they stand.
    val sameWriters = author != null && standing("creator")?.let { now ->
        now == writers || listOf(" & ", ", ", "; ").any { now.joinToString(it) == author }
    } == true
    if (!sameWriters) {
        set("creator", writers.takeIf { it.isNotEmpty() }?.let { array(rdf, dc, "creator", "Seq", it) }, listOf("title"))
    }

    edit.tags?.let { tags ->
        val clean = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty() || standing("subject") != clean) {
            set("subject", clean.takeIf { it.isNotEmpty() }?.let { array(rdf, dc, "subject", "Bag", it) }, listOf("creator", "title"))
        }
        if ("subject" !in edit.leave) out = setPdfKeywords(out, clean.joinToString(", ").takeIf { it.isNotEmpty() })
    }

    val description = edit.description?.trim()?.takeIf { it.isNotEmpty() }
    if (description == null || standing("description") != listOf(description)) {
        set("description", description?.let { langAlt(rdf, dc, "description", it) }, listOf("subject", "creator", "title"))
    }
    return out
}

/** Several writers of one book, as 白い熊 走査 and Calibre hold them: joined with " & ". */
internal fun splitWriters(author: String?): List<String> =
    author?.split(" & ")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

private fun decodeUtf8(bytes: ByteArray): String? = try {
    Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes))
        .toString()
        // UTF-16 text is valid UTF-8 only by accident, and then it is full of zero characters.
        .takeIf { '\u0000' !in it }
} catch (_: CharacterCodingException) {
    null
}

private fun prefixOf(text: String, namespace: String): String? =
    Regex("""xmlns:([A-Za-z_][\w.\-]*)\s*=\s*["']""" + Regex.escape(namespace) + """["']""")
        .find(text)?.groupValues?.get(1)

private fun descriptionStart(rdf: String) = Regex("<" + Regex.escape(rdf) + """:Description(?=[\s/>])[^>]*>""")

/** A property as an element, with its content or empty. */
private fun property(prefix: String, name: String): Regex {
    val tag = Regex.escape("$prefix:$name")
    return Regex("<$tag(?=[\\s/>])(?:[^>]*?/>|[^>]*>[\\s\\S]*?</$tag\\s*>)")
}

private fun items(rdf: String, element: String): List<String> {
    val li = Regex.escape("$rdf:li")
    return Regex("<$li(?=[\\s>])[^>]*>([\\s\\S]*?)</$li\\s*>").findAll(element)
        .map { unescape(it.groupValues[1]).trim() }
        .toList()
}

private fun langAlt(rdf: String, dc: String, name: String, value: String): String =
    "<$dc:$name><$rdf:Alt><$rdf:li xml:lang=\"x-default\">${escape(value)}</$rdf:li></$rdf:Alt></$dc:$name>"

private fun array(rdf: String, dc: String, name: String, kind: String, values: List<String>): String =
    "<$dc:$name><$rdf:$kind>" + values.joinToString("") { "<$rdf:li>${escape(it)}</$rdf:li>" } + "</$rdf:$kind></$dc:$name>"

/**
 * Puts [element] in the place of the property [name], or takes the property out where [element]
 * is null. A property that is not there yet goes on a line of its own behind the last of
 * [after] that is, or else to the front of the description - the order 白い熊 走査 writes.
 */
private fun setProperty(
    text: String,
    rdf: String,
    dc: String,
    dcDeclared: Boolean,
    name: String,
    element: String?,
    after: List<String>,
): String? {
    val found = property(dc, name).findAll(text).toList()
    if (found.isNotEmpty()) {
        var out = text
        // From the back, so that the places before stay true.
        for (match in found.asReversed()) {
            val keep = element != null && match === found.first()
            out = if (keep) {
                out.replaceRange(match.range, element!!)
            } else {
                val start = if (match.range.first > 0 && out[match.range.first - 1] == '\n') match.range.first - 1 else match.range.first
                out.removeRange(start, match.range.last + 1)
            }
        }
        return out
    }
    if (element == null) return text

    for (previous in after) {
        val last = property(dc, previous).findAll(text).lastOrNull() ?: continue
        return text.replaceRange(last.range.last + 1, last.range.last + 1, "\n" + element)
    }
    val start = descriptionStart(rdf).find(text) ?: return null
    var tag = start.value
    val selfClosing = tag.endsWith("/>")
    if (selfClosing) tag = tag.removeSuffix("/>").trimEnd() + ">"
    if (!dcDeclared) tag = tag.removeSuffix(">") + " xmlns:$dc=\"$DC_NAMESPACE\">"
    val tail = if (selfClosing) "\n</$rdf:Description>" else ""
    return text.replaceRange(start.range, tag + "\n" + element + tail)
}

/** The keywords of the Adobe PDF schema, changed only where the block already has them. */
private fun setPdfKeywords(text: String, keywords: String?): String {
    val pdf = prefixOf(text, PDF_NAMESPACE) ?: return text
    val element = property(pdf, "Keywords").find(text)
    if (element != null) {
        return if (keywords == null) {
            val start = if (element.range.first > 0 && text[element.range.first - 1] == '\n') element.range.first - 1 else element.range.first
            text.removeRange(start, element.range.last + 1)
        } else {
            text.replaceRange(element.range, "<$pdf:Keywords>${escape(keywords)}</$pdf:Keywords>")
        }
    }
    val attribute = Regex("""\s""" + Regex.escape("$pdf:Keywords") + """\s*=\s*("[^"]*"|'[^']*')""").find(text) ?: return text
    return if (keywords == null) {
        text.removeRange(attribute.range)
    } else {
        val value = escape(keywords).replace("\"", "&quot;")
        text.replaceRange(attribute.range, " $pdf:Keywords=\"$value\"")
    }
}

private fun escape(value: String): String =
    value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun unescape(value: String): String =
    Regex("""&(#x[0-9A-Fa-f]+|#[0-9]+|amp|lt|gt|quot|apos);""").replace(value) { match ->
        when (val name = match.groupValues[1]) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            else -> {
                val code = if (name.startsWith("#x")) name.drop(2).toIntOrNull(16) else name.drop(1).toIntOrNull()
                if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else match.value
            }
        }
    }
