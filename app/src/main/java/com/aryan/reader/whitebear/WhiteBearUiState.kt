package com.aryan.reader.whitebear

import android.content.Context
import android.content.SharedPreferences
import com.aryan.reader.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Fork-local (白い熊) UI customization. Everything lives in its own prefs file and its own
 * package so upstream rebases never conflict with it.
 */
/**
 * The role table — the one place a colour of the theme is written down. Every item 白い熊 can
 * see as a separate thing has a role of its own; [group] is the section of the UI page it is
 * set in, [labelRes] its name there. The two primaries are defaults and nothing more.
 */
enum class WhiteBearSlot(
    val key: String,
    val group: WhiteBearSlotGroup,
    val labelRes: Int,
    val defaultArgb: Int,
) {
    // Foundation
    BACKGROUND("wb_color_background", WhiteBearSlotGroup.FOUNDATION, R.string.wb_slot_background, PRIMARY_GROUND),
    ACCENT("wb_color_accent", WhiteBearSlotGroup.FOUNDATION, R.string.wb_slot_accent, PRIMARY_INK),
    BORDER("wb_color_border", WhiteBearSlotGroup.FOUNDATION, R.string.wb_slot_border, PRIMARY_INK),
    /** The 1 px / 1 dp line between sections and groups: an opaque darker accent. */
    DIVIDER("wb_color_divider", WhiteBearSlotGroup.FOUNDATION, R.string.wb_slot_divider, 0xFFB3B300.toInt()),
    WARNING("wb_color_warning", WhiteBearSlotGroup.FOUNDATION, R.string.wb_slot_warning, 0xFFFF5252.toInt()),
    // Text
    TEXT("wb_color_text", WhiteBearSlotGroup.TEXT, R.string.wb_slot_text, PRIMARY_INK),
    TEXT_SECONDARY("wb_color_text_secondary", WhiteBearSlotGroup.TEXT, R.string.wb_slot_text_secondary, 0xFFBFBF00.toInt()),
    HEADING("wb_color_heading", WhiteBearSlotGroup.TEXT, R.string.wb_slot_heading, PRIMARY_INK),
    /** Dim gold of explanations and of the rule down their left edge. */
    NOTE("wb_color_note", WhiteBearSlotGroup.TEXT, R.string.wb_slot_note, 0xFFC8C800.toInt()),
    // Buttons
    BUTTON_FRAME("wb_color_button_frame", WhiteBearSlotGroup.BUTTONS, R.string.wb_slot_button_frame, PRIMARY_INK),
    BUTTON_TEXT("wb_color_button_text", WhiteBearSlotGroup.BUTTONS, R.string.wb_slot_button_text, PRIMARY_INK),
    // Switches
    SWITCH_ON("wb_color_switch_on", WhiteBearSlotGroup.SWITCHES, R.string.wb_slot_switch_on, PRIMARY_INK),
    /** A switch that is off: a darker, opaque yellow — never a faded one. */
    SWITCH_OFF("wb_color_switch_off", WhiteBearSlotGroup.SWITCHES, R.string.wb_slot_switch_off, 0xFF8C8C00.toInt()),
    SELECTION_GROUND("wb_color_selection_ground", WhiteBearSlotGroup.SWITCHES, R.string.wb_slot_selection_ground, PRIMARY_GROUND),
    SELECTION_TEXT("wb_color_selection_text", WhiteBearSlotGroup.SWITCHES, R.string.wb_slot_selection_text, PRIMARY_INK),
    // Dialogs
    SURFACE_HIGH("wb_color_surface_high", WhiteBearSlotGroup.DIALOGS, R.string.wb_slot_dialog_ground, PRIMARY_GROUND),
    DIALOG_FRAME("wb_color_dialog_frame", WhiteBearSlotGroup.DIALOGS, R.string.wb_slot_dialog_frame, PRIMARY_INK),
    // Menus
    MENU_GROUND("wb_color_menu_ground", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_ground, PRIMARY_GROUND),
    MENU_LABEL("wb_color_menu_label", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_label, PRIMARY_INK),
    MENU_FRAME("wb_color_menu_frame", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_frame, PRIMARY_INK),
    /** Menu icons, coloured by what the row does. Plain view / open / settings rows use the accent. */
    MENU_CONNECT("wb_color_menu_connect", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_connect, 0xFF00A550.toInt()),
    MENU_MARK("wb_color_menu_mark", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_mark, 0xFF0066FF.toInt()),
    MENU_CONTACT("wb_color_menu_contact", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_contact, 0xFF00B0FF.toInt()),
    MENU_SHARE("wb_color_menu_share", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_share, 0xFFFF8000.toInt()),
    MENU_BLOCK("wb_color_menu_block", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_block, 0xFFFF3D7F.toInt()),
    MENU_DELETE("wb_color_menu_delete", WhiteBearSlotGroup.MENUS, R.string.wb_slot_menu_delete, 0xFFFF0000.toInt()),
    // Lists, sheets and cards
    SURFACE("wb_color_surface", WhiteBearSlotGroup.LISTS, R.string.wb_slot_list_ground, PRIMARY_GROUND),
    SHEET_FRAME("wb_color_sheet_frame", WhiteBearSlotGroup.LISTS, R.string.wb_slot_sheet_frame, PRIMARY_INK),
    FIELD_GROUND("wb_color_field_ground", WhiteBearSlotGroup.LISTS, R.string.wb_slot_field_ground, PRIMARY_GROUND),
    // Bars
    BAR_GROUND("wb_color_bar_ground", WhiteBearSlotGroup.BARS, R.string.wb_slot_bar_ground, PRIMARY_GROUND),
    // PDF pages in night mode (pdf/WhiteBearPdfNight.kt).
    PDF_NIGHT_GROUND("wb_color_pdf_night_ground", WhiteBearSlotGroup.PDF, R.string.wb_slot_pdf_night_ground, PRIMARY_GROUND),
    PDF_NIGHT_TEXT("wb_color_pdf_night_text", WhiteBearSlotGroup.PDF, R.string.wb_slot_pdf_night_text, PRIMARY_INK),
    // Section icons of this page — seven colours, each with one meaning.
    SECTION_BASE("wb_color_section_base", WhiteBearSlotGroup.SECTION_ICONS, R.string.wb_slot_section_base, PRIMARY_INK),
    SECTION_CONTROLS("wb_color_section_controls", WhiteBearSlotGroup.SECTION_ICONS, R.string.wb_slot_section_controls, 0xFF00A550.toInt()),
    SECTION_WORDS("wb_color_section_words", WhiteBearSlotGroup.SECTION_ICONS, R.string.wb_slot_section_words, 0xFF00B0FF.toInt()),
    SECTION_FRAME("wb_color_section_frame", WhiteBearSlotGroup.SECTION_ICONS, R.string.wb_slot_section_frame, 0xFF0066FF.toInt()),
    SECTION_REACH("wb_color_section_reach", WhiteBearSlotGroup.SECTION_ICONS, R.string.wb_slot_section_reach, 0xFFFF8000.toInt()),
    SECTION_WARNING("wb_color_section_warning", WhiteBearSlotGroup.SECTION_ICONS, R.string.wb_slot_section_warning, 0xFFFF0000.toInt()),
    SECTION_FLASH("wb_color_section_flash", WhiteBearSlotGroup.SECTION_ICONS, R.string.wb_slot_section_flash, 0xFFFF3D7F.toInt()),
    // Filters — the head of every list that is narrowed (WhiteBearFilterHead.kt).
    FILTER_ON("wb_color_filter_on", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_on, PRIMARY_INK),
    FILTER_OFF("wb_color_filter_off", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_off, PRIMARY_INK),
    FILTER_GLOW("wb_color_filter_glow", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_glow, PRIMARY_INK),
    FILTER_COUNT("wb_color_filter_count", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_count, PRIMARY_INK),
    FILTER_BADGE("wb_color_filter_badge", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_badge, PRIMARY_INK),
    FILTER_UNREAD("wb_color_filter_unread", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_unread, 0xFF0066FF.toInt()),
    FILTER_READING("wb_color_filter_reading", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_reading, 0xFFFF8000.toInt()),
    FILTER_FINISHED("wb_color_filter_finished", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_finished, 0xFF00A550.toInt()),
    FILTER_TYPE("wb_color_filter_type", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_type, 0xFF00B0FF.toInt()),
    FILTER_SOURCE("wb_color_filter_source", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_source, 0xFFFF8000.toInt()),
    FILTER_AUTHOR("wb_color_filter_author", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_author, 0xFF00A550.toInt()),
    FILTER_TAG("wb_color_filter_tag", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_tag, 0xFFFF3D7F.toInt()),
    FILTER_SORT("wb_color_filter_sort", WhiteBearSlotGroup.FILTERS, R.string.wb_slot_filter_sort, PRIMARY_INK),
}

/** The two primaries, written once. */
private const val PRIMARY_INK = 0xFFFFFF00.toInt()
private const val PRIMARY_GROUND = 0xFF000000.toInt()

/** A measure of the filter head, set by a slider in the UI page's section “Filters”. */
enum class WhiteBearFilterMeasure(
    val key: String,
    val labelRes: Int,
    val default: Float,
    val min: Float,
    val max: Float,
    val step: Float,
    val unit: String,
) {
    ON_FRAME("wb_filter_on_frame", R.string.wb_flt_m_on_frame, 3f, 1f, 6f, 0.25f, "dp"),
    OFF_FRAME("wb_filter_off_frame", R.string.wb_flt_m_off_frame, 1.25f, 0.5f, 4f, 0.25f, "dp"),
    GLOW("wb_filter_glow", R.string.wb_flt_m_glow, 100f, 0f, 200f, 10f, "%"),
    BAR("wb_filter_bar", R.string.wb_flt_m_bar, 5f, 2f, 12f, 1f, "dp"),
    BAR_CHOSEN("wb_filter_bar_chosen", R.string.wb_flt_m_bar_chosen, 9f, 4f, 18f, 1f, "dp"),
    DIM("wb_filter_dim", R.string.wb_flt_m_dim, 38f, 10f, 100f, 2f, "%"),
    BADGE("wb_filter_badge", R.string.wb_flt_m_badge, 16f, 12f, 24f, 1f, "dp"),
    CHIP("wb_filter_chip", R.string.wb_flt_m_chip, 32f, 26f, 48f, 1f, "dp"),
}

/** The section of the UI page a role is set in. */
enum class WhiteBearSlotGroup { FOUNDATION, TEXT, BUTTONS, SWITCHES, DIALOGS, MENUS, LISTS, BARS, PDF, SECTION_ICONS, FILTERS }

class WhiteBearUiState private constructor(private val prefs: SharedPreferences) {

    var enabled by mutableStateOf(prefs.getBoolean(KEY_ENABLED, true))
        private set

    var fontScale by mutableFloatStateOf(prefs.getFloat(KEY_FONT_SCALE, 1.0f))
        private set

    /** 0 = keep each text style's own weight; otherwise 100..900. */
    var fontWeight by mutableIntStateOf(prefs.getInt(KEY_FONT_WEIGHT, 0))
        private set

    /** Corner radius in dp of the "medium" shape; the other shape sizes scale from it. */
    var cornerRadius by mutableFloatStateOf(prefs.getFloat(KEY_CORNER_RADIUS, 12f))
        private set

    /** Border / rule thickness in dp; 0 removes borders entirely. */
    var borderWidth by mutableFloatStateOf(prefs.getFloat(KEY_BORDER_WIDTH, 1f))
        private set

    private val colorMap = mutableStateMapOf<WhiteBearSlot, Int>().apply {
        // Migration: the raised-surface default used to be #FF1C1C00 (yellow-tinted black),
        // which "Reset to defaults" may have persisted; pure black is the default now.
        if (prefs.getInt(WhiteBearSlot.SURFACE_HIGH.key, 0) == 0xFF1C1C00.toInt()) {
            prefs.edit().remove(WhiteBearSlot.SURFACE_HIGH.key).apply()
        }
        WhiteBearSlot.entries.forEach { slot ->
            // A role split off an older one starts from what 白い熊 had set the older one to.
            val inherited = INHERITS[slot]?.takeIf { prefs.contains(it.key) && !prefs.contains(slot.key) }
            put(slot, prefs.getInt((inherited ?: slot).key, slot.defaultArgb))
        }
    }

    /** Most-recently-used picker colors, newest first. */
    val recentColors = mutableStateListOf<Int>().apply {
        val stored = prefs.getString(KEY_RECENT_COLORS, null)
        if (stored.isNullOrBlank()) {
            addAll(DEFAULT_RECENTS)
        } else {
            addAll(stored.split(',').mapNotNull { it.trim().toIntOrNull() })
        }
    }

    fun color(slot: WhiteBearSlot): Int = colorMap[slot] ?: slot.defaultArgb

    /** [persist] = false is used for live preview while a picker is open. */
    fun setColor(slot: WhiteBearSlot, argb: Int, persist: Boolean = true) {
        colorMap[slot] = argb
        if (persist) prefs.edit().putInt(slot.key, argb).apply()
    }

    /** Section ids of the UI page in the order 白い熊 arranged them; unknown ids go last. */
    var sectionOrder by mutableStateOf(
        prefs.getString(KEY_SECTION_ORDER, null)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    )
        private set

    /** Sections of the UI page that are unfolded; every section starts folded. */
    var openSections by mutableStateOf(
        prefs.getString(KEY_SECTIONS_OPEN, null)?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    )
        private set

    fun updateSectionOrder(value: List<String>) {
        sectionOrder = value
        prefs.edit().putString(KEY_SECTION_ORDER, value.joinToString(",")).apply()
    }

    fun resetSectionOrder() {
        sectionOrder = emptyList()
        prefs.edit().remove(KEY_SECTION_ORDER).apply()
    }

    fun setSectionOpen(id: String, open: Boolean) {
        openSections = if (open) openSections + id else openSections - id
        prefs.edit().putString(KEY_SECTIONS_OPEN, openSections.joinToString(",")).apply()
    }

    fun updateEnabled(value: Boolean) {
        enabled = value
        prefs.edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun updateFontScale(value: Float) {
        fontScale = value
        prefs.edit().putFloat(KEY_FONT_SCALE, value).apply()
    }

    fun updateFontWeight(value: Int) {
        fontWeight = value
        prefs.edit().putInt(KEY_FONT_WEIGHT, value).apply()
    }

    fun updateCornerRadius(value: Float) {
        cornerRadius = value
        prefs.edit().putFloat(KEY_CORNER_RADIUS, value).apply()
    }

    fun updateBorderWidth(value: Float) {
        borderWidth = value
        prefs.edit().putFloat(KEY_BORDER_WIDTH, value).apply()
    }

    fun addRecentColor(argb: Int) {
        recentColors.remove(argb)
        recentColors.add(0, argb)
        while (recentColors.size > MAX_RECENTS) recentColors.removeAt(recentColors.size - 1)
        prefs.edit().putString(KEY_RECENT_COLORS, recentColors.joinToString(",")).apply()
    }

    /** Every colour role back to its default. Stored values are dropped, not rewritten. */
    fun resetColors() {
        WhiteBearSlot.entries.forEach { colorMap[it] = it.defaultArgb }
        prefs.edit().apply { WhiteBearSlot.entries.forEach { remove(it.key) } }.apply()
    }

    fun resetAll() {
        resetColors()
        enabled = true
        fontScale = 1.0f
        fontWeight = 0
        cornerRadius = 12f
        borderWidth = 1f
        prefs.edit().apply {
            putBoolean(KEY_ENABLED, true)
            putFloat(KEY_FONT_SCALE, 1.0f)
            putInt(KEY_FONT_WEIGHT, 0)
            putFloat(KEY_CORNER_RADIUS, 12f)
            putFloat(KEY_BORDER_WIDTH, 1f)
        }.apply()
    }

    // ---- Filters: the measures of the head, its order and pins, and what is unfolded ----

    private val filterMeasures = mutableStateMapOf<WhiteBearFilterMeasure, Float>().apply {
        WhiteBearFilterMeasure.entries.forEach { put(it, prefs.getFloat(it.key, it.default)) }
    }

    fun filterMeasure(m: WhiteBearFilterMeasure): Float = filterMeasures[m] ?: m.default

    fun updateFilterMeasure(m: WhiteBearFilterMeasure, value: Float) {
        filterMeasures[m] = value
        prefs.edit().putFloat(m.key, value).apply()
    }

    /** Order and pins of every filter head, as JSON per screen ([WhiteBearFilterLayout]). */
    var filterLayout by mutableStateOf(prefs.getString(KEY_FILTER_LAYOUT, "").orEmpty())
        private set

    fun updateFilterLayout(value: String) {
        filterLayout = value
        prefs.edit().putString(KEY_FILTER_LAYOUT, value).apply()
    }

    fun resetFilterLayout() {
        filterLayout = ""
        prefs.edit().remove(KEY_FILTER_LAYOUT).apply()
    }

    fun filterFlag(name: String): Boolean = prefs.getBoolean("wb_filter_$name", false)

    fun setFilterFlag(name: String, value: Boolean) {
        prefs.edit().putBoolean("wb_filter_$name", value).apply()
    }

    /** The app's own language as a BCP-47 tag; empty follows the phone. */
    var appLanguage by mutableStateOf(prefs.getString(KEY_APP_LANGUAGE, "").orEmpty())
        private set

    fun updateAppLanguage(tag: String) {
        appLanguage = tag
        prefs.edit().putString(KEY_APP_LANGUAGE, tag).apply()
    }

    /** Night mode of the PDF reader: one switch for every PDF, laid over the chosen theme. */
    var pdfNightMode by mutableStateOf(prefs.getBoolean(KEY_PDF_NIGHT_MODE, false))
        private set

    fun updatePdfNightMode(value: Boolean) {
        if (pdfNightMode == value) return
        pdfNightMode = value
        prefs.edit().putBoolean(KEY_PDF_NIGHT_MODE, value).apply()
    }

    companion object {
        private const val PREFS_NAME = "whitebear_ui_prefs"
        private const val KEY_ENABLED = "wb_enabled"
        private const val KEY_SECTION_ORDER = "wb_ui_section_order"
        private const val KEY_SECTIONS_OPEN = "wb_ui_sections_open"
        private const val KEY_FONT_SCALE = "wb_font_scale"
        private const val KEY_FONT_WEIGHT = "wb_font_weight"
        private const val KEY_CORNER_RADIUS = "wb_corner_radius"
        private const val KEY_BORDER_WIDTH = "wb_border_width"
        private const val KEY_RECENT_COLORS = "wb_recent_colors"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_FILTER_LAYOUT = "wb_filter_layout"
        private const val KEY_PDF_NIGHT_MODE = "wb_pdf_night_mode"
        private const val MAX_RECENTS = 8

        private val INHERITS = mapOf(
            WhiteBearSlot.HEADING to WhiteBearSlot.ACCENT,
            WhiteBearSlot.BUTTON_FRAME to WhiteBearSlot.ACCENT,
            WhiteBearSlot.BUTTON_TEXT to WhiteBearSlot.ACCENT,
            WhiteBearSlot.SWITCH_ON to WhiteBearSlot.ACCENT,
            WhiteBearSlot.SELECTION_TEXT to WhiteBearSlot.ACCENT,
            WhiteBearSlot.MENU_FRAME to WhiteBearSlot.ACCENT,
            WhiteBearSlot.MENU_LABEL to WhiteBearSlot.ACCENT,
            WhiteBearSlot.DIALOG_FRAME to WhiteBearSlot.BORDER,
            WhiteBearSlot.SHEET_FRAME to WhiteBearSlot.BORDER,
            WhiteBearSlot.MENU_GROUND to WhiteBearSlot.SURFACE_HIGH,
            WhiteBearSlot.BAR_GROUND to WhiteBearSlot.SURFACE,
            WhiteBearSlot.FIELD_GROUND to WhiteBearSlot.SURFACE_HIGH,
            WhiteBearSlot.SELECTION_GROUND to WhiteBearSlot.SURFACE_HIGH,
        )

        private val DEFAULT_RECENTS = listOf(
            WhiteBearSlot.ACCENT.defaultArgb,
            WhiteBearSlot.BACKGROUND.defaultArgb,
            WhiteBearSlot.MENU_DELETE.defaultArgb,
            WhiteBearSlot.MENU_CONNECT.defaultArgb,
            WhiteBearSlot.MENU_CONTACT.defaultArgb,
            WhiteBearSlot.MENU_MARK.defaultArgb,
            WhiteBearSlot.MENU_SHARE.defaultArgb,
            WhiteBearSlot.MENU_BLOCK.defaultArgb
        )

        @Volatile
        private var instance: WhiteBearUiState? = null

        fun get(context: Context): WhiteBearUiState {
            return instance ?: synchronized(this) {
                instance ?: WhiteBearUiState(
                    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ).also { instance = it }
            }
        }
    }
}
