package com.aryan.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.shared.IN_APP_STORAGE_SOURCE
import com.aryan.reader.shared.LibraryFilters
import com.aryan.reader.shared.SortOrder
import com.aryan.reader.shared.SyncedFolder
import com.aryan.reader.shared.ui.whitebear.DropdownMenu
import com.aryan.reader.shared.ui.whitebear.DropdownMenuItem
import com.aryan.reader.shared.ui.whitebear.HorizontalDivider
import com.aryan.reader.shared.ui.whitebear.MenuRole
import com.aryan.reader.whitebear.FilterChip
import com.aryan.reader.whitebear.FilterCount
import com.aryan.reader.whitebear.FilterGroup
import com.aryan.reader.whitebear.FilterItem
import com.aryan.reader.whitebear.FilterState
import com.aryan.reader.whitebear.WhiteBearFilterLayout
import com.aryan.reader.whitebear.WhiteBearLibraryState
import com.aryan.reader.whitebear.WhiteBearSlot
import com.aryan.reader.whitebear.wbFilterRole

/*
 * The filter head of the library's home section (black-yellow skill, “Filters”; 白い熊,
 * 2026-12-20). The search field sits in the library's top bar, which is drawn by another part
 * of the screen than the book view — [WhiteBearHomeHeadBridge] carries the count, the clearing
 * ✕ and the ⋮ menu across, so the top bar's lambdas capture nothing new.
 */

/** What the top bar's search field shows of the home head; written by the book view. */
internal object WhiteBearHomeHeadBridge {
    var active by mutableStateOf(false)
    var found by mutableIntStateOf(0)
    var total by mutableIntStateOf(0)
    var anythingOn by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var clearAll: () -> Unit = {}
    var host: WhiteBearLibraryHost? = null
}

/** Inside the search field, at the right: the count, the ✕ that clears every filter, the ⋮. */
@Composable
internal fun WhiteBearHomeSearchExtras() {
    val bridge = WhiteBearHomeHeadBridge
    if (!bridge.active) return
    val state = WhiteBearLibraryState.get(LocalContext.current)
    var menuOpen by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilterCount(bridge.found, bridge.total, bridge.anythingOn) { bridge.clearAll() }
        Box {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.wb_flt_more),
                tint = wbFilterRole(WhiteBearSlot.FILTER_ON),
                modifier = Modifier.padding(start = 6.dp, end = 4.dp).size(36.dp).clip(CircleShape)
                    .clickable { menuOpen = true }.padding(6.dp),
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.wb_lib_layout_list)) },
                    icon = Icons.AutoMirrored.Filled.List,
                    selected = !state.gridLayout,
                    onClick = { state.updateGridLayout(false); menuOpen = false },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.wb_lib_layout_grid)) },
                    leadingIcon = { Icon(painterResource(id = R.drawable.wb_grid), contentDescription = null) },
                    selected = state.gridLayout,
                    onClick = { state.updateGridLayout(true); menuOpen = false },
                )
                HorizontalDivider()
                WhiteBearLayoutMenuSlider(
                    label = stringResource(R.string.wb_lib_thumbnail_height),
                    value = state.thumbnailHeight,
                    valueText = "${state.thumbnailHeight.toInt()} dp",
                    range = 100f..320f,
                    steps = 21,
                    onChange = { state.updateThumbnailHeight(it) },
                )
                WhiteBearLayoutMenuSlider(
                    label = stringResource(R.string.wb_lib_title_size),
                    value = state.titleFontSize,
                    valueText = "${state.titleFontSize.toInt()} sp",
                    range = 9f..24f,
                    steps = 14,
                    onChange = { state.updateTitleFontSize(it) },
                )
                WhiteBearLayoutMenuSlider(
                    label = stringResource(R.string.wb_lib_author_size),
                    value = state.authorFontSize,
                    valueText = "${state.authorFontSize.toInt()} sp",
                    range = 8f..20f,
                    steps = 11,
                    onChange = { state.updateAuthorFontSize(it) },
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_rescan_library)) },
                    icon = Icons.Default.Refresh,
                    role = MenuRole.Connect,
                    enabled = !bridge.refreshing,
                    onClick = { menuOpen = false; bridge.host?.onRescan?.invoke() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.wb_lib_annotations)) },
                    icon = Icons.Default.CollectionsBookmark,
                    role = MenuRole.Mark,
                    opens = true,
                    onClick = { menuOpen = false; bridge.host?.onAnnotationLibrary?.invoke() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.wb_lib_ui_page)) },
                    icon = Icons.Default.Settings,
                    opens = true,
                    onClick = { menuOpen = false; bridge.host?.onUiPage?.invoke() },
                )
            }
        }
    }
}

/** Everything the home head draws: the bar's states, the fold-under's groups, the tokens. */
internal class WhiteBearHomeHead(
    val states: List<FilterState>,
    val chosen: String?,
    val onChoose: (String?) -> Unit,
    val groups: List<FilterGroup>,
    val tokens: List<FilterItem>,
    val clear: () -> Unit,
)

internal const val WB_HOME_PIN_AUTHOR = "by:author"
internal const val WB_HOME_PIN_TAG = "by:tag"

/**
 * The home head's model. [unread], [reading] and [finished] count the books that pass every
 * filter but the state; a book is in exactly one of the three.
 */
@Composable
internal fun whiteBearHomeHead(
    unread: Int,
    reading: Int,
    finished: Int,
    filter: UnifiedLibraryFilter,
    onFilterChange: (UnifiedLibraryFilter) -> Unit,
    filters: LibraryFilters,
    folders: List<SyncedFolder>,
    onFilters: (LibraryFilters) -> Unit,
    sortOrder: SortOrder,
    onSortOrder: (SortOrder) -> Unit,
    author: String?,
    tagName: String?,
    onAuthorPanel: () -> Unit,
    onTagPanel: () -> Unit,
    onAuthor: (String?) -> Unit,
    onTag: (String?) -> Unit,
): WhiteBearHomeHead {
    val base = wbFilterRole(WhiteBearSlot.FILTER_ON)
    val unreadColor = wbFilterRole(WhiteBearSlot.FILTER_UNREAD)
    val readingColor = wbFilterRole(WhiteBearSlot.FILTER_READING)
    val finishedColor = wbFilterRole(WhiteBearSlot.FILTER_FINISHED)
    val typeColor = wbFilterRole(WhiteBearSlot.FILTER_TYPE)
    val sourceColor = wbFilterRole(WhiteBearSlot.FILTER_SOURCE)
    val authorColor = wbFilterRole(WhiteBearSlot.FILTER_AUTHOR)
    val tagColor = wbFilterRole(WhiteBearSlot.FILTER_TAG)
    val sortColor = wbFilterRole(WhiteBearSlot.FILTER_SORT)

    val states = listOf(
        FilterState("unread", stringResource(R.string.unified_library_unread), unreadColor, Icons.Default.BookmarkBorder, unread),
        FilterState("reading", stringResource(R.string.unified_library_reading), readingColor, Icons.AutoMirrored.Filled.MenuBook, reading),
        FilterState("finished", stringResource(R.string.unified_library_finished), finishedColor, Icons.Default.Verified, finished),
    )
    fun filterOf(key: String?) = when (key) {
        "unread" -> UnifiedLibraryFilter.UNREAD
        "reading" -> UnifiedLibraryFilter.READING
        "finished" -> UnifiedLibraryFilter.FINISHED
        else -> UnifiedLibraryFilter.ALL
    }
    val chosen = when (filter) {
        UnifiedLibraryFilter.UNREAD -> "unread"
        UnifiedLibraryFilter.READING -> "reading"
        UnifiedLibraryFilter.FINISHED -> "finished"
        UnifiedLibraryFilter.ALL -> null
    }
    val stateItems = listOf(
        FilterItem(
            "state:all", stringResource(R.string.unified_library_all), base, Icons.Default.SelectAll,
            count = unread + reading + finished, on = chosen == null, fixed = true,
            note = stringResource(R.string.wb_flt_note_all),
        ) { onFilterChange(UnifiedLibraryFilter.ALL) },
    ) + states.map { s ->
        FilterItem(
            "state:${s.key}", s.label, s.color, s.icon, count = s.count, on = chosen == s.key,
            note = stringResource(R.string.wb_flt_note_state),
        ) { onFilterChange(if (chosen == s.key) UnifiedLibraryFilter.ALL else filterOf(s.key)) }
    }
    val typeItems = ANDROID_READABLE_FILE_TYPES.map { type ->
        FilterItem(
            "type:${type.name}", type.name, typeColor, Icons.Default.Description, on = type in filters.fileTypes,
            note = stringResource(R.string.wb_flt_note_type),
        ) { onFilters(filters.copy(fileTypes = if (type in filters.fileTypes) filters.fileTypes - type else filters.fileTypes + type)) }
    }
    val sourceNote = stringResource(R.string.wb_flt_note_source)
    val sourceItems = listOf(
        FilterItem(
            "src:$IN_APP_STORAGE_SOURCE", stringResource(R.string.filter_in_app_storage), sourceColor, Icons.Default.Folder,
            on = IN_APP_STORAGE_SOURCE in filters.sourceFolders, note = sourceNote,
        ) {
            val set = filters.sourceFolders
            onFilters(filters.copy(sourceFolders = if (IN_APP_STORAGE_SOURCE in set) set - IN_APP_STORAGE_SOURCE else set + IN_APP_STORAGE_SOURCE))
        },
    ) + folders.map { folder ->
        // A stored selection may name the directory by its address or by its name.
        val aliases = setOf(folder.uriString, folder.name)
        val on = filters.sourceFolders.any { it in aliases }
        FilterItem("src:${folder.uriString}", folder.name, sourceColor, Icons.Default.Folder, on = on, note = sourceNote) {
            val set = filters.sourceFolders
            onFilters(filters.copy(sourceFolders = if (on) set - aliases else set + folder.uriString))
        }
    }
    val authorLabel = stringResource(R.string.wb_lib_author)
    val tagLabel = stringResource(R.string.wb_lib_tag)
    val byItems = listOf(
        FilterItem(
            WB_HOME_PIN_AUTHOR, author ?: authorLabel, authorColor, Icons.Default.AccountCircle, on = author != null, opens = true,
            note = stringResource(R.string.wb_flt_note_author), onToggle = onAuthorPanel,
        ),
        FilterItem(
            WB_HOME_PIN_TAG, tagName ?: tagLabel, tagColor, Icons.Default.Tag, on = tagName != null, opens = true,
            note = stringResource(R.string.wb_flt_note_tag), onToggle = onTagPanel,
        ),
    )
    val sortNote = stringResource(R.string.wb_flt_note_sort)
    val sortItems = SortOrder.entries.map { order ->
        FilterItem("sort:${order.name}", stringResource(order.labelRes), sortColor, on = order == sortOrder, note = sortNote) {
            onSortOrder(order)
        }
    }
    val groups = listOf(
        FilterGroup("state", stringResource(R.string.wb_flt_g_state), base, Icons.Default.SelectAll, stateItems),
        FilterGroup("type", stringResource(R.string.wb_flt_g_type), typeColor, Icons.Default.Description, typeItems),
        FilterGroup("source", stringResource(R.string.wb_flt_g_source), sourceColor, Icons.Default.Folder, sourceItems),
        FilterGroup("by", stringResource(R.string.wb_flt_g_by), tagColor, Icons.Default.FilterList, byItems),
        FilterGroup(WhiteBearFilterLayout.LAST_GROUP, stringResource(R.string.wb_flt_g_sort), sortColor, Icons.AutoMirrored.Filled.Sort, sortItems),
    )
    // The chosen state first (never “All”), then the switches that are on, then a sort order
    // that is not the default. A token's ✕ switches that one off.
    val tokens = buildList {
        addAll(stateItems.filter { it.on && !it.fixed })
        addAll(typeItems.filter { it.on })
        addAll(sourceItems.filter { it.on })
        if (author != null) add(byItems[0].copy(opens = false, onToggle = { onAuthor(null) }))
        if (tagName != null) add(byItems[1].copy(opens = false, onToggle = { onTag(null) }))
        if (sortOrder != SortOrder.RECENT) {
            add(sortItems.first { it.on }.copy(icon = Icons.AutoMirrored.Filled.Sort, onToggle = { onSortOrder(SortOrder.RECENT) }))
        }
    }
    return WhiteBearHomeHead(
        states = states,
        chosen = chosen,
        onChoose = { onFilterChange(filterOf(it)) },
        groups = groups,
        tokens = tokens,
        clear = {
            onFilterChange(UnifiedLibraryFilter.ALL)
            if (filters != LibraryFilters()) onFilters(LibraryFilters())
            onAuthor(null)
            onTag(null)
            if (sortOrder != SortOrder.RECENT) onSortOrder(SortOrder.RECENT)
        },
    )
}

/**
 * The panel of a filter with too many values for chips — the authors, the tags: a search
 * field and the values beneath it, inside the fold-under. A tap on the chosen one clears it.
 */
@Composable
internal fun <T> WhiteBearFilterPickPanel(
    values: List<T>,
    label: (T) -> String,
    selected: (T) -> Boolean,
    color: Color,
    searchHint: String,
    onPick: (T) -> Unit,
    dot: ((T) -> Color?)? = null,
    modes: @Composable () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(values, query) {
        if (query.isBlank()) values else values.filter { label(it).contains(query.trim(), ignoreCase = true) }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(searchHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        modes()
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
            items(shown) { value ->
                val on = selected(value)
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(value) }.padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val dotColor = dot?.invoke(value)
                    if (dotColor != null) {
                        androidx.compose.foundation.Canvas(Modifier.size(10.dp)) { drawCircle(dotColor) }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        label(value),
                        color = if (on) color else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (on) Icon(Icons.Default.Check, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** The two orders of the author panel, as chips. */
@Composable
internal fun WhiteBearAuthorOrderChips(byLastName: Boolean, color: Color, onChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(stringResource(R.string.wb_lib_first_name), color, on = !byLastName, onClick = { onChange(false) })
        FilterChip(stringResource(R.string.wb_lib_last_name), color, on = byLastName, onClick = { onChange(true) })
    }
}
