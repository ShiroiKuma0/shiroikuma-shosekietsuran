package com.aryan.reader.whitebear

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aryan.reader.R
import com.aryan.reader.WhiteBearLanguage
import java.text.Normalizer
import java.util.Locale

// The search of the UI page: a field above the chip index finds any item of the page, in every
// language the app carries at once; a tap on a hit goes to the item itself, which flashes.
//
// The index is written, not gathered, because a folded section draws no rows. Colour roles and
// filter measures come from their tables; every other row is listed in [whiteBearSearchRows]. A
// row added to a section of the page is added there in the same change.

/** A row the search finds: its label, and what else leads to it — its description, its options. */
internal class WbSearchRow(@StringRes val label: Int, val words: List<Int>)

private fun row(@StringRes label: Int, @StringRes vararg words: Int) = WbSearchRow(label, words.toList())

private fun roles(group: WhiteBearSlotGroup) = WhiteBearSlot.entries.filter { it.group == group }.map { row(it.labelRes) }

/** The rows of the section [id], in its order. */
internal fun whiteBearSearchRows(id: String): List<WbSearchRow> = when (id) {
    "language" -> listOf(row(R.string.wb_lang_row, R.string.wb_lang_summary, R.string.wb_lang_system))
    "exim" -> listOf(
        row(R.string.wb_ui_055, R.string.wb_ui_056),
        row(R.string.wb_ui_047, R.string.wb_ui_003),
        row(R.string.wb_ui_048, R.string.wb_ui_004),
        row(R.string.wb_ui_049, R.string.wb_ui_050),
        row(R.string.wb_ui_046, R.string.wb_regenerate_summary),
        row(R.string.wb_ui_009, R.string.wb_ui_010),
    )
    "general" -> listOf(row(R.string.wb_ui_011), row(R.string.wb_ui_012, R.string.wb_ui_013))
    "foundation" -> roles(WhiteBearSlotGroup.FOUNDATION)
    "text" -> roles(WhiteBearSlotGroup.TEXT)
    "buttons" -> roles(WhiteBearSlotGroup.BUTTONS)
    "switches" -> roles(WhiteBearSlotGroup.SWITCHES)
    "dialogs" -> roles(WhiteBearSlotGroup.DIALOGS)
    "menus" -> roles(WhiteBearSlotGroup.MENUS)
    "lists" -> roles(WhiteBearSlotGroup.LISTS)
    "bars" -> roles(WhiteBearSlotGroup.BARS)
    "filters" -> roles(WhiteBearSlotGroup.FILTERS) + WhiteBearFilterMeasure.entries.map { row(it.labelRes) }
    "sectionicons" -> roles(WhiteBearSlotGroup.SECTION_ICONS)
    "typography" -> listOf(
        row(R.string.wb_ui_014, R.string.wb_lang_system, R.string.wb_ui_059, R.string.wb_ui_060, R.string.wb_ui_061),
        row(R.string.wb_ui_063, R.string.wb_ui_064),
        row(R.string.wb_ui_016),
        row(R.string.wb_ui_017),
    )
    "shape" -> listOf(row(R.string.wb_ui_018), row(R.string.wb_ui_019))
    "library" -> listOf(row(R.string.wb_ui_020), row(R.string.wb_ui_021), row(R.string.wb_ui_022), row(R.string.wb_ui_023))
    "pdf" -> listOf(row(R.string.wb_pdf_night_mode, R.string.wb_pdf_night_mode_desc)) + roles(WhiteBearSlotGroup.PDF)
    "gestures" -> listOf(
        row(R.string.wb_ui_024, R.string.wb_ui_025),
        row(R.string.wb_ui_027),
        row(R.string.wb_ui_028),
        row(R.string.wb_ui_057, R.string.wb_ui_066),
        WbSearchRow(R.string.wb_ui_058, WhiteBearPageTurnAnimation.entries.map { it.labelRes } + R.string.wb_ui_030),
        row(R.string.wb_ui_029),
        row(R.string.wb_ui_032),
        row(R.string.wb_ui_033),
    )
    "split" -> listOf(row(R.string.wb_ui_034))
    "writing" -> listOf(row(R.string.wb_ui_035, R.string.wb_ui_036))
    "maintenance" -> listOf(
        row(R.string.wb_reset_colors, R.string.wb_reset_colors_summary),
        row(R.string.wb_ui_037, R.string.wb_ui_038),
        row(R.string.wb_flt_reset_order, R.string.wb_flt_reset_order_summary),
    )
    else -> emptyList()
}

/**
 * A hit: the section, the row in it (null: the section's heading), the text the words were found
 * in where the hit itself does not show it, and its rank: 0 heading, 1 label, 2 the rest.
 */
internal class WbHit(val section: String, @StringRes val label: Int?, val note: String?, val rank: Int)

/** Lower case, without Latin diacritics — never every combining mark, or が would equal か. */
internal fun whiteBearFold(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKD).replace(Regex("[\\u0300-\\u036f]"), "").lowercase(Locale.ROOT)

/** “Language: %1$s” as a bare label, “Language”. */
internal fun whiteBearPlainLabel(text: String): String = text.replace(Regex("\\s*[:：]?\\s*%\\d\\$[a-z]"), "")

/** Every heading and row of the page; [texts] gives a string in every language of the app. */
internal class WbSearchIndex(sections: List<Pair<String, Int>>, texts: (Int) -> List<String>) {
    private class Words(val raw: String, val folded: String)
    private class Entry(val section: String, val title: Int, val label: Int?, val own: List<Words>, val more: List<Words>)

    private val entries: List<Entry>

    init {
        fun words(ids: List<Int>) =
            ids.flatMap(texts).map(::whiteBearPlainLabel).distinct().map { Words(it, whiteBearFold(it)) }
        entries = sections.flatMap { (id, title) ->
            listOf(Entry(id, title, null, words(listOf(title)), emptyList())) +
                whiteBearSearchRows(id).map { Entry(id, title, it.label, words(listOf(it.label)), words(it.words)) }
        }
    }

    /** Every word of [query] must stand in the entry; [shown] is the text a hit will show. */
    fun search(query: String, shown: (Int) -> String): List<WbHit> {
        val words = whiteBearFold(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return entries.mapNotNull { e ->
            val all = e.own + e.more
            if (!words.all { w -> all.any { w in it.folded } }) return@mapNotNull null
            val byLabel = words.all { w -> e.own.any { w in it.folded } }
            val seen = whiteBearFold(whiteBearPlainLabel(shown(e.label ?: e.title)))
            val note = if (words.all { it in seen }) null
            else all.firstOrNull { t -> t.folded != seen && words.any { it in t.folded } }?.raw
            WbHit(e.section, e.label, note, if (e.label == null) 0 else if (byLabel) 1 else 2)
        }
    }

    companion object {
        /** Reads every language the app declares; call it off the main thread. */
        fun read(context: Context, sections: List<Pair<String, Int>>): WbSearchIndex {
            val app = context.applicationContext
            val languages = WhiteBearLanguage.declared(app).map { language ->
                val configuration = Configuration(app.resources.configuration)
                configuration.setLocale(Locale.forLanguageTag(language.tag))
                app.createConfigurationContext(configuration).resources
            }
            return WbSearchIndex(sections) { id -> languages.map { it.getString(id) } }
        }
    }
}

/** Where the page is going: the item a hit was tapped for, and where that item says it stands. */
internal class WbJump {
    class Target(val section: String, val text: String)

    var target by mutableStateOf<Target?>(null)
        private set

    /** The item's top in the window, once it is drawn. */
    var top by mutableStateOf<Int?>(null)

    fun go(section: String, text: String) {
        top = null
        target = Target(section, text)
    }

    fun done(of: Target) {
        if (target === of) target = null
    }
}

/** What a section's heading answers to in [WbJump.Target.text]. */
internal const val WB_FOUND_HEADING = "\u0000"

internal val LocalWbJump = staticCompositionLocalOf<WbJump?> { null }
internal val LocalWbSection = compositionLocalOf { "" }

/**
 * Marks an item the search can go to, by the [text] it shows. While it is the one gone to, it
 * says where it stands and its ground pulses in the accent colour for about three seconds.
 */
@Composable
internal fun Modifier.wbFound(text: String): Modifier {
    val jump = LocalWbJump.current ?: return this
    val target = jump.target ?: return this
    if (target.text != text || target.section != LocalWbSection.current) return this
    val pulse = remember(target) { Animatable(0f) }
    LaunchedEffect(target) {
        repeat(5) {
            pulse.animateTo(1f, tween(280))
            pulse.animateTo(0f, tween(360))
        }
        jump.done(target)
    }
    val ink = MaterialTheme.colorScheme.primary
    return onGloballyPositioned { jump.top = it.positionInRoot().y.toInt() }
        .drawBehind { drawRect(ink, alpha = 0.45f * pulse.value) }
}

/** The search field: always there, above the chip index; its ✕ empties it. */
@Composable
internal fun WhiteBearSearchField(query: String, onChange: (String) -> Unit, onFocus: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val hint = stringResource(R.string.wb_search_hint)
    val shape = RoundedCornerShape(50)
    val style = MaterialTheme.typography.bodyLarge
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.25.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(hint, color = whiteBearNoteColor(), style = style, maxLines = 1)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = style.copy(color = ink),
                cursorBrush = SolidColor(accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .onFocusChanged { if (it.isFocused) onFocus() }
                    .semantics { contentDescription = hint }
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.wb_flt_empty_field),
                tint = accent,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onChange("") }.padding(6.dp)
            )
        }
    }
}
