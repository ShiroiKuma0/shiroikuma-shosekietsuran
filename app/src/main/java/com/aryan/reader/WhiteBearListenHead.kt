package com.aryan.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Verified
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aryan.reader.shared.SharedAudiobookSort
import com.aryan.reader.shared.SharedAudiobookStatus
import com.aryan.reader.shared.ui.SharedListenHeadModel
import com.aryan.reader.whitebear.FilterGroup
import com.aryan.reader.whitebear.FilterHeadState
import com.aryan.reader.whitebear.FilterItem
import com.aryan.reader.whitebear.FilterRow
import com.aryan.reader.whitebear.FilterSearchField
import com.aryan.reader.whitebear.FilterShareBar
import com.aryan.reader.whitebear.FilterState
import com.aryan.reader.whitebear.WhiteBearFilterLayout
import com.aryan.reader.whitebear.WhiteBearSlot
import com.aryan.reader.whitebear.wbFilterRole

/*
 * The filter head of the “Listen” section (black-yellow skill, “Filters”; 白い熊, 2026-12-20):
 * the search field with the count, a share bar of the three listening states, the row, and a
 * fold-under with “State”, “Source” and “Sort by”. The section itself is upstream's shared
 * composable, which hands over its state as a [SharedListenHeadModel].
 */

internal class WhiteBearListenHeadParts(
    val states: List<FilterState>,
    val chosen: String?,
    val onChoose: (String?) -> Unit,
    val groups: List<FilterGroup>,
    val tokens: List<FilterItem>,
    val clear: () -> Unit,
)

@Composable
internal fun whiteBearListenHead(model: SharedListenHeadModel): WhiteBearListenHeadParts {
    val base = wbFilterRole(WhiteBearSlot.FILTER_ON)
    val sourceColor = wbFilterRole(WhiteBearSlot.FILTER_SOURCE)
    val sortColor = wbFilterRole(WhiteBearSlot.FILTER_SORT)
    val stateNote = stringResource(R.string.wb_flt_note_listen_state)
    fun label(status: SharedAudiobookStatus) = model.statusLabels[status].orEmpty()
    fun count(status: SharedAudiobookStatus) = model.statusCounts[status] ?: 0
    val states = listOf(
        FilterState(
            SharedAudiobookStatus.NOT_STARTED.name, label(SharedAudiobookStatus.NOT_STARTED),
            wbFilterRole(WhiteBearSlot.FILTER_UNREAD), Icons.Default.BookmarkBorder, count(SharedAudiobookStatus.NOT_STARTED),
        ),
        FilterState(
            SharedAudiobookStatus.IN_PROGRESS.name, label(SharedAudiobookStatus.IN_PROGRESS),
            wbFilterRole(WhiteBearSlot.FILTER_READING), Icons.Default.PlayCircle, count(SharedAudiobookStatus.IN_PROGRESS),
        ),
        FilterState(
            SharedAudiobookStatus.COMPLETED.name, label(SharedAudiobookStatus.COMPLETED),
            wbFilterRole(WhiteBearSlot.FILTER_FINISHED), Icons.Default.Verified, count(SharedAudiobookStatus.COMPLETED),
        ),
    )
    val chosen = model.status.takeIf { it != SharedAudiobookStatus.ALL }?.name
    val choose: (String?) -> Unit = { key ->
        model.onStatus(SharedAudiobookStatus.entries.firstOrNull { it.name == key } ?: SharedAudiobookStatus.ALL)
    }
    val stateItems = listOf(
        FilterItem(
            "state:ALL", label(SharedAudiobookStatus.ALL), base, Icons.Default.SelectAll,
            count = count(SharedAudiobookStatus.ALL), on = chosen == null, fixed = true, note = stateNote,
        ) { choose(null) },
    ) + states.map { s ->
        FilterItem("state:${s.key}", s.label, s.color, s.icon, count = s.count, on = chosen == s.key, note = stateNote) {
            choose(if (chosen == s.key) null else s.key)
        }
    }
    val sourceNote = stringResource(R.string.wb_flt_note_listen_source)
    val sourceIcons = listOf(Icons.Default.SelectAll, Icons.Default.GraphicEq, Icons.AutoMirrored.Filled.VolumeUp)
    val sourceItems = model.sourceLabels.mapIndexed { index, name ->
        FilterItem(
            "source:$index", name, if (index == 0) base else sourceColor, sourceIcons[index],
            on = model.source == index, fixed = index == 0, note = sourceNote,
        ) { model.onSource(if (model.source == index) 0 else index) }
    }
    val sortNote = stringResource(R.string.wb_flt_note_sort)
    val sortItems = SharedAudiobookSort.entries.map { order ->
        FilterItem("sort:${order.name}", model.sortLabels[order].orEmpty(), sortColor, on = model.sort == order, note = sortNote) {
            model.onSort(order)
        }
    }
    val groups = listOf(
        FilterGroup("state", stringResource(R.string.wb_flt_g_state), base, Icons.Default.SelectAll, stateItems),
        FilterGroup("source", stringResource(R.string.wb_flt_g_source), sourceColor, Icons.AutoMirrored.Filled.MenuBook, sourceItems),
        FilterGroup(WhiteBearFilterLayout.LAST_GROUP, stringResource(R.string.wb_flt_g_sort), sortColor, Icons.AutoMirrored.Filled.Sort, sortItems),
    )
    val tokens = buildList {
        addAll(stateItems.filter { it.on && !it.fixed })
        addAll(sourceItems.filter { it.on && !it.fixed })
        if (model.sort != SharedAudiobookSort.RECENTLY_LISTENED) {
            add(
                sortItems.first { it.on }.copy(
                    icon = Icons.AutoMirrored.Filled.Sort,
                    onToggle = { model.onSort(SharedAudiobookSort.RECENTLY_LISTENED) },
                )
            )
        }
    }
    return WhiteBearListenHeadParts(
        states = states,
        chosen = chosen,
        onChoose = choose,
        groups = groups,
        tokens = tokens,
        clear = {
            model.onStatus(SharedAudiobookStatus.ALL)
            model.onSource(0)
            model.onSort(SharedAudiobookSort.RECENTLY_LISTENED)
        },
    )
}

/** What stays at the top of the “Listen” section: search field, share bar, filter row. */
@Composable
internal fun WhiteBearListenHead(filterHead: FilterHeadState, model: SharedListenHeadModel) {
    val head = whiteBearListenHead(model)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        FilterSearchField(
            query = model.query,
            onQueryChange = model.onQuery,
            hint = model.searchHint,
            found = model.found,
            total = model.total,
            anythingOn = head.tokens.isNotEmpty(),
            onClearAll = head.clear,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        FilterShareBar(
            states = head.states,
            chosen = head.chosen,
            onChoose = head.onChoose,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        FilterRow(
            head = filterHead,
            tokens = head.tokens,
            groups = head.groups,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
