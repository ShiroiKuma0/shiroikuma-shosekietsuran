/*
 * 白い熊 書籍閲覧 — texts for code that has no screen around it. Upstream's `readerString` needs a
 * composable; models, callbacks and default arguments have none, and wrote English. [wbText]
 * looks the key up through the resolver the app installs at start and falls back to English.
 */
package com.aryan.reader.shared.ui.whitebear

import com.aryan.reader.shared.ui.formatAndroidString

object WhiteBearText {
    /** Installed by the app: resource name → the text in the app's language, or null. */
    @Volatile
    var lookup: ((String) -> String?)? = null
}

fun wbText(key: String, fallback: String, vararg args: Any?): String {
    val template = runCatching { WhiteBearText.lookup?.invoke(key) }.getOrNull()?.takeUnless { it.isBlank() } ?: fallback
    return formatAndroidString(template, args.toList())
}

/**
 * A label a model carries in English (an enum title, a preset name, a voice description):
 * looked up as `wb_lbl_<the words, lower case, joined by _>`, shown as written when no such
 * text exists — which is right for a name the reader typed themselves.
 */
fun wbLabel(english: String): String {
    if (english.isBlank()) return english
    val slug = buildString {
        for (c in english.lowercase()) {
            if (c in 'a'..'z' || c in '0'..'9') append(c) else if (isNotEmpty() && last() != '_') append('_')
        }
    }.trim('_')
    if (slug.isEmpty() || slug.length > 60) return english
    return runCatching { WhiteBearText.lookup?.invoke("wb_lbl_$slug") }.getOrNull()?.takeUnless { it.isBlank() } ?: english
}

/** The five tags upstream seeds in English, by their fixed ids, with the names they are seeded with. */
private val seededTagNames = mapOf(
    "default_to_read" to "To Read",
    "default_reading" to "Reading",
    "default_finished" to "Finished",
    "default_favorites" to "Favorites",
    "default_reference" to "Reference",
)

/**
 * The name to show for a tag. A seeded tag that still carries its seeded English name is shown
 * in the app's language; the stored row is not touched, and a tag the reader renamed keeps
 * the reader's name.
 */
fun wbTagName(id: String, name: String): String =
    if (seededTagNames[id] == name) wbText("wb_tag_$id", name) else name

/** A search finds a tag by the name it is shown under as well as by the stored one. */
fun wbTagMatches(id: String, name: String, query: String, exact: Boolean = false): Boolean {
    val shown = wbTagName(id, name)
    return if (exact) name.equals(query, ignoreCase = true) || shown.equals(query, ignoreCase = true)
    else name.contains(query, ignoreCase = true) || shown.contains(query, ignoreCase = true)
}
