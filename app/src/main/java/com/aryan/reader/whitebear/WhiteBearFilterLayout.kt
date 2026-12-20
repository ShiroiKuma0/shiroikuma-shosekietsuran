package com.aryan.reader.whitebear

import org.json.JSONArray
import org.json.JSONObject

/**
 * The order of a filter head's groups and chips, and its pins — per screen, kept in the UI
 * prefs ([WhiteBearUiState.filterLayout]) so that it travels in the UI page's export, and wiped
 * by Maintenance → “Reset filter order” (black-yellow skill, “Filters”, “Dragging”).
 *
 * Stored as JSON: `{"<screen>": {"g": [group keys], "i": {"<group>": [item keys]}, "p": [pins]}}`.
 * Keys that no longer exist are ignored, new ones follow in their built-in order, so a stored
 * layout never hides a filter that was added later. Fixed: an item marked fixed (“All”) stays
 * first in its group, and the group [LAST_GROUP] (“Sort by”) stays last.
 */
object WhiteBearFilterLayout {

    /** The key of the group that always stays last. */
    const val LAST_GROUP = "sort"

    data class Screen(
        val groups: List<String> = emptyList(),
        val items: Map<String, List<String>> = emptyMap(),
        val pins: List<String> = emptyList(),
    )

    /** The stored layout of [screen], or null when 白い熊 has never arranged it. */
    fun read(encoded: String, screen: String): Screen? = runCatching {
        if (encoded.isBlank()) return null
        val o = JSONObject(encoded).optJSONObject(screen) ?: return null
        fun list(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
        val items = o.optJSONObject("i")?.let { i -> i.keys().asSequence().associateWith { list(i.optJSONArray(it)) } }.orEmpty()
        Screen(list(o.optJSONArray("g")), items, list(o.optJSONArray("p")))
    }.getOrNull()

    fun write(encoded: String, screen: String, layout: Screen): String {
        val root = runCatching { JSONObject(encoded) }.getOrDefault(JSONObject())
        val o = JSONObject()
        o.put("g", JSONArray(layout.groups))
        o.put("i", JSONObject().apply { layout.items.forEach { (k, v) -> put(k, JSONArray(v)) } })
        o.put("p", JSONArray(layout.pins))
        root.put(screen, o)
        return root.toString()
    }

    /** [items] in the stored [order]: known ones first as stored, the rest in their own order. */
    fun <T> arrange(
        items: List<T>,
        order: List<String>,
        key: (T) -> String,
        fixedFirst: (T) -> Boolean = { false },
        fixedLast: (T) -> Boolean = { false },
    ): List<T> {
        val byKey = items.associateBy(key)
        val head = items.filter(fixedFirst)
        val tail = items.filter(fixedLast)
        val free = items.filter { !fixedFirst(it) && !fixedLast(it) }
        val stored = order.mapNotNull { byKey[it] }.filter { it in free }.distinct()
        return head + stored + free.filter { it !in stored } + tail
    }

    /** [list] with [key] moved to [index] (counted in the list without it). */
    fun moved(list: List<String>, key: String, index: Int): List<String> {
        val rest = list.filter { it != key }
        val at = index.coerceIn(0, rest.size)
        return rest.subList(0, at) + key + rest.subList(at, rest.size)
    }
}
