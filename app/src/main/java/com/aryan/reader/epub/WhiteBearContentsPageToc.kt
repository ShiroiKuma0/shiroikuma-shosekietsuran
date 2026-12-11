/*
 * 白い熊 書籍閲覧 — a table of contents read from the book's own contents page.
 *
 * Some EPUBs (old conversions above all) carry a machine-readable table of contents with a
 * single entry such as “Start”, while the real contents are an ordinary page of links inside
 * the book. When the NCX is that poor, the links of that page become the table of contents.
 */
package com.aryan.reader.epub

import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URLDecoder

private val wbPageNumberLabel = Regex("^[\\divxlcdm.\\s]+$", RegexOption.IGNORE_CASE)
private val wbWhitespace = Regex("\\s+")

/** [href] as seen from a document in [baseDir]: the book-relative path and the fragment. */
private fun wbResolveBookHref(baseDir: String, href: String): Pair<String, String?>? {
    val raw = href.trim()
    if (raw.contains("://") || raw.startsWith("mailto:", ignoreCase = true)) return null
    fun decode(value: String) =
        runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrDefault(value)
    val pathPart = decode(raw.substringBefore('#'))
    if (pathPart.isEmpty()) return null
    val fragment = raw.substringAfter('#', "").takeIf { it.isNotBlank() }?.let(::decode)
    val segments = if (pathPart.startsWith("/")) mutableListOf() else
        baseDir.split('/').filter { it.isNotEmpty() }.toMutableList()
    pathPart.split('/').forEach { segment ->
        when (segment) {
            "", "." -> Unit
            ".." -> segments.removeLastOrNull()
            else -> segments.add(segment)
        }
    }
    return segments.joinToString("/") to fragment
}

/** The page the OPF `<guide>` names as the table of contents, book-relative, or null. */
internal fun whiteBearGuideTocPath(opfBytes: ByteArray?, opfFilePath: String): String? {
    if (opfBytes == null) return null
    return runCatching {
        val opf = Jsoup.parse(String(opfBytes, Charsets.UTF_8), "", Parser.xmlParser())
        val href = opf.select("reference").firstOrNull { it.attr("type").equals("toc", ignoreCase = true) }
            ?.attr("href")?.takeIf { it.isNotBlank() } ?: return null
        wbResolveBookHref(opfFilePath.substringBeforeLast('/', ""), href)?.first
    }.getOrNull()
}

private fun wbContentsPageEntries(
    pagePath: String,
    bytes: ByteArray,
    spinePaths: Set<String>
): List<EpubTocEntry> {
    val page = Jsoup.parse(String(bytes, Charsets.UTF_8))
    val baseDir = pagePath.substringBeforeLast('/', "")
    val labels = LinkedHashMap<Pair<String, String?>, String>()
    page.select("a[href]").forEach { link ->
        val target = wbResolveBookHref(baseDir, link.attr("href")) ?: return@forEach
        if (target.first == pagePath || target.first !in spinePaths) return@forEach
        val label = link.text().replace(' ', ' ').replace(wbWhitespace, " ").trim().take(200)
        if (label.isEmpty()) return@forEach
        val known = labels[target]
        // A contents line usually links twice — the title and the page number. Keep the title.
        if (known == null || (wbPageNumberLabel.matches(known) && !wbPageNumberLabel.matches(label))) {
            labels[target] = label
        }
    }
    return labels.filterValues { !wbPageNumberLabel.matches(it) }
        .map { (target, label) -> EpubTocEntry(label = label, absolutePath = target.first, fragmentId = target.second, depth = 0) }
}

/**
 * The contents page's links as a table of contents — or null when the NCX is good enough, or
 * the book has no such page. [ncxDocumentCount] is how many documents the NCX names.
 */
internal fun whiteBearContentsPageToc(
    spinePaths: List<String>,
    ncxDocumentCount: Int,
    guideTocPath: String?,
    readDocument: (String) -> ByteArray?
): List<EpubTocEntry>? {
    if (spinePaths.size < 4 || ncxDocumentCount * 4 >= spinePaths.size) return null
    val spineSet = spinePaths.toSet()
    fun entriesOf(path: String, maxBytes: Int): List<EpubTocEntry> = runCatching {
        val bytes = readDocument(path)?.takeIf { it.isNotEmpty() && it.size <= maxBytes } ?: return emptyList()
        wbContentsPageEntries(path, bytes, spineSet)
    }.getOrDefault(emptyList())
    fun documents(entries: List<EpubTocEntry>) = entries.map { it.absolutePath }.distinct().size

    val fromGuide = guideTocPath?.takeIf { it in spineSet }?.let { entriesOf(it, 2_000_000) }.orEmpty()
    val best = if (documents(fromGuide) >= 3) fromGuide else {
        // No usable guide: the contents page is the early page that links to the most documents.
        spinePaths.take(20).asSequence()
            .filter { it.endsWith("html", ignoreCase = true) || it.endsWith(".htm", ignoreCase = true) }
            .map { entriesOf(it, 300_000) }
            .maxByOrNull { documents(it) }
            ?.takeIf { documents(it) >= 5 }
            .orEmpty()
    }
    val found = documents(best)
    return best.takeIf { found >= 3 && found > ncxDocumentCount * 2 }
}
