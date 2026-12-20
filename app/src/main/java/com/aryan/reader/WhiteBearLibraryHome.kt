/*
 * 白い熊 書籍閲覧 — the library remake, on upstream's unified library.
 *
 * Upstream 1.0.58 deleted the legacy library screen the remake lived in. Everything of it that
 * is ours is kept here, in a file upstream does not have, so that a rebase never meets it:
 * the cover grid with its own metrics, the author / tag pull-downs, the fast scrollbar, the
 * layout menu, the parallel-reading order dialog, and [WhiteBearLibraryHome], which
 * `UnifiedLibraryHome` hands the book view to.
 */
package com.aryan.reader

import android.annotation.SuppressLint
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import com.aryan.reader.shared.ui.whitebear.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.aryan.reader.shared.ui.whitebear.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.rememberUpdatedState
import com.aryan.reader.shared.ui.whitebear.color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.data.TagEntity
import com.aryan.reader.opds.OpdsAcquisition
import com.aryan.reader.opds.OpdsCatalog
import com.aryan.reader.opds.OpdsDownloadState
import com.aryan.reader.opds.OpdsEntry
import com.aryan.reader.opds.OpdsRepository
import com.aryan.reader.opds.OpdsViewModel
import com.aryan.reader.shared.AnnotationExportFormat
import com.aryan.reader.shared.CloudFolderSyncSelection
import com.aryan.reader.shared.LOCAL_FOLDER_SYNC_DATA_DIR
import com.aryan.reader.shared.opds.SharedOpdsLocalBookMatcher
import com.aryan.reader.shared.ui.SharedAnnotationExportFormatDialog
import com.aryan.reader.shared.ui.SharedMobileLibraryBookListCardFrame
import com.aryan.reader.shared.ui.SharedMobileLibraryFilterChips
import com.aryan.reader.shared.ui.SharedMobileLibraryFilterDialog
import com.aryan.reader.shared.ui.SharedMobileLibraryFilterLabels
import com.aryan.reader.shared.ui.SharedMobileLibrarySearchTopBar
import com.aryan.reader.shared.ui.SharedMobileLibrarySortControl
import com.aryan.reader.shared.ui.SharedMobileShelfListCardFrame
import com.aryan.reader.shared.ui.sharedAnnotationExportFormatOptions
import com.aryan.reader.shared.ui.whitebear.Button
import com.aryan.reader.shared.ui.whitebear.DropdownMenu
import com.aryan.reader.shared.ui.whitebear.DropdownMenuItem
import com.aryan.reader.shared.ui.whitebear.ExtendedFloatingActionButton
import com.aryan.reader.shared.ui.whitebear.FilledTonalButton
import com.aryan.reader.shared.ui.whitebear.HorizontalDivider
import com.aryan.reader.shared.ui.whitebear.MenuRole
import com.aryan.reader.shared.ui.whitebear.TextButton
import com.aryan.reader.whitebear.FilterDragLayer
import com.aryan.reader.whitebear.WhiteBearLibraryState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.jsoup.Jsoup
import timber.log.Timber
import androidx.compose.ui.res.stringResource

@Composable
private fun WhiteBearFastScrollbar(
    gridState: LazyGridState,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }

    val scrollable by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            info.totalItemsCount > info.visibleItemsInfo.size
        }
    }
    // Fraction of the way through the library, by item index — coarse but plenty
    // smooth at thousands of items.
    val scrollFraction by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val denominator = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
            (gridState.firstVisibleItemIndex.toFloat() / denominator).coerceIn(0f, 1f)
        }
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(gridState.isScrollInProgress, isDragging, scrollable) {
        if ((gridState.isScrollInProgress || isDragging) && scrollable) {
            visible = true
        } else if (visible) {
            delay(2000)
            visible = false
        }
    }
    val barAlpha by animateFloatAsState(if (visible) 1f else 0f, label = "wbFastScrollAlpha")
    if (barAlpha == 0f) return

    // Bottom inset keeps the track clear of the “+” FAB corner; the track's bottom
    // still means “end of the library”, so the last books stay one tap away.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 8.dp, bottom = 96.dp, end = 2.dp)
            .width(40.dp)
    ) {
        val density = LocalDensity.current
        val thumbHeight = 88.dp
        val trackPx = with(density) { maxHeight.toPx() }
        val thumbPx = with(density) { thumbHeight.toPx() }
        val maxOffsetPx = (trackPx - thumbPx).coerceAtLeast(0f)
        var dragOffsetPx by remember { mutableStateOf(0f) }
        val thumbOffsetPx = if (isDragging) dragOffsetPx else scrollFraction * maxOffsetPx

        fun scrollToOffset(offsetPx: Float) {
            dragOffsetPx = offsetPx.coerceIn(0f, maxOffsetPx)
            val fraction = if (maxOffsetPx > 0f) dragOffsetPx / maxOffsetPx else 0f
            val lastIndex = gridState.layoutInfo.totalItemsCount - 1
            if (lastIndex >= 0) {
                val target = (fraction * lastIndex).roundToInt().coerceIn(0, lastIndex)
                scope.launch { gridState.scrollToItem(target) }
            }
        }

        // The black track: tap to jump, or drag from anywhere on it to scrub.
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(40.dp)
                .graphicsLayer { alpha = barAlpha }
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                .pointerInput(maxOffsetPx) {
                    detectTapGestures { tap -> scrollToOffset(tap.y - thumbPx / 2f) }
                }
                .pointerInput(maxOffsetPx) {
                    detectVerticalDragGestures(
                        onDragStart = { start ->
                            isDragging = true
                            scrollToOffset(start.y - thumbPx / 2f)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            scrollToOffset(dragOffsetPx + dragAmount)
                        }
                    )
                }
        )
        // The yellow thumb rides on the track; touches pass through to the track.
        Box(
            modifier = Modifier
                .offset { IntOffset(0, thumbOffsetPx.roundToInt()) }
                .size(width = 40.dp, height = thumbHeight)
                .graphicsLayer { alpha = barAlpha }
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                .border(3.dp, MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Grip: three short black bars, so the thumb reads as grabbable.
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(width = 20.dp, height = 3.dp)
                            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun WhiteBearParallelOrderDialog(
    items: List<RecentFileItem>,
    onStart: (List<String>) -> Unit,
    onClearSet: () -> Unit,
    onDismiss: () -> Unit
) {
    var order by remember { mutableStateOf(items) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wb_lib_parallel_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.wb_lib_parallel_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                order.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${index + 1}.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(28.dp)
                        )
                        Text(
                            item.cardTitle(false),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    order = order.toMutableList().also {
                                        val tmp = it[index]
                                        it[index] = it[index - 1]
                                        it[index - 1] = tmp
                                    }
                                }
                            },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.wb_lib_move_left))
                        }
                        IconButton(
                            onClick = {
                                if (index < order.lastIndex) {
                                    order = order.toMutableList().also {
                                        val tmp = it[index]
                                        it[index] = it[index + 1]
                                        it[index + 1] = tmp
                                    }
                                }
                            },
                            enabled = index < order.lastIndex,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.wb_lib_move_right))
                        }
                    }
                }
                TextButton(onClick = onClearSet) {
                    Text(stringResource(R.string.wb_lib_parallel_clear))
                }
            }
        },
        confirmButton = {
            Button(onClick = { onStart(order.map { it.bookId }) }) {
                Text(stringResource(R.string.wb_lib_parallel_start))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

/** Compact slider row inside the layout dropdown menu; the grid reflows live. */
@Composable
internal fun WhiteBearLayoutMenuSlider(
    label: String,
    value: Float,
    valueText: String,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .width(280.dp)
            .padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(
                valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )
    }
}

/** Grid cell: cover thumbnail with bold title and author under it; sizes are user-set. */
@Composable
private fun WhiteBearLibraryGridItem(
    item: RecentFileItem,
    isSelected: Boolean,
    thumbnailHeightDp: Float,
    titleFontSp: Float,
    authorFontSp: Float,
    onItemClick: () -> Unit,
    onItemLongClick: () -> Unit,
    usePdfFileNameAsDisplayName: Boolean,
    menuActions: WhiteBearBookMenuActions? = null,
    onAuthorClick: ((String) -> Unit)? = null,
    isAuthorFilterActive: Boolean = false
) {
    // Only a real author name can be filtered on; "No author listed" stays inert and lets
    // the tap through to the cell, so those covers still open on a single tap.
    val filterableAuthor = item.filterAuthor()?.takeIf { onAuthorClick != null }
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
                } else Modifier
            )
            .combinedClickable(onClick = onItemClick, onLongClick = onItemLongClick)
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbnailHeightDp.dp)
                .clip(MaterialTheme.shapes.medium)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
        ) {
            ThemedBookCover(
                item = item,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.type == FileType.PDF) {
                FileTypeBadge(
                    type = item.type,
                    overlay = true,
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                )
            }
            if (menuActions != null) {
                WhiteBearBookCoverMenu(
                    item = item,
                    actions = menuActions,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                )
            }
        }
        Text(
            item.cardTitle(usePdfFileNameAsDisplayName),
            fontSize = titleFontSp.sp,
            lineHeight = (titleFontSp * 1.15f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            item.cardAuthor(),
            fontSize = authorFontSp.sp,
            lineHeight = (authorFontSp * 1.15f).sp,
            color = if (filterableAuthor != null && isAuthorFilterActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (filterableAuthor != null && onAuthorClick != null) {
                // Long press keeps selecting the book, so the author line does not
                // become a hole in the grid's selection gesture.
                Modifier.combinedClickable(
                    onClick = { onAuthorClick(filterableAuthor) },
                    onLongClick = onItemLongClick
                )
            } else {
                Modifier
            }
        )
    }
}

// ---------------------------------------------------------------------------------------------
// The host side: what the unified library screen hands this file, and the book view itself.
// ---------------------------------------------------------------------------------------------

/**
 * Everything the 白い熊 book view needs from the screen around it. Built once in
 * `UnifiedLibraryScreen` by [rememberWhiteBearLibraryHost] and handed down as one value, so
 * upstream's signatures grow by a single parameter.
 */
internal class WhiteBearLibraryHost(
    val menuActions: WhiteBearBookMenuActions,
    val onRescan: () -> Unit,
    val onAnnotationLibrary: () -> Unit,
    val onUiPage: () -> Unit,
    val onBanner: (String) -> Unit,
    val onDeletePermanently: (String) -> Unit,
    val onOpenBook: (RecentFileItem) -> Unit,
    val onClearSelection: () -> Unit,
) {
    var deleteCandidate by mutableStateOf<RecentFileItem?>(null)
    var showParallelOrder by mutableStateOf(false)
}

@Composable
internal fun rememberWhiteBearLibraryHost(
    onInfo: (RecentFileItem) -> Unit,
    onTags: (RecentFileItem) -> Unit,
    onShare: (RecentFileItem) -> Unit,
    onSaveCopy: (RecentFileItem) -> Unit,
    onRescan: () -> Unit,
    onAnnotationLibrary: () -> Unit,
    onUiPage: () -> Unit,
    onBanner: (String) -> Unit,
    onDeletePermanently: (String) -> Unit,
    onOpenBook: (RecentFileItem) -> Unit,
    onClearSelection: () -> Unit,
): WhiteBearLibraryHost {
    val context = LocalContext.current
    // The callbacks close over state of the screen; always call the latest ones.
    val info by rememberUpdatedState(onInfo)
    val tags by rememberUpdatedState(onTags)
    val share by rememberUpdatedState(onShare)
    val saveCopy by rememberUpdatedState(onSaveCopy)
    val rescan by rememberUpdatedState(onRescan)
    val annotations by rememberUpdatedState(onAnnotationLibrary)
    val uiPage by rememberUpdatedState(onUiPage)
    val banner by rememberUpdatedState(onBanner)
    val delete by rememberUpdatedState(onDeletePermanently)
    val open by rememberUpdatedState(onOpenBook)
    val clear by rememberUpdatedState(onClearSelection)
    return remember(context) {
        lateinit var host: WhiteBearLibraryHost
        host = WhiteBearLibraryHost(
            menuActions = WhiteBearBookMenuActions(
                onInfo = { info(it) },
                onTags = { tags(it) },
                onShare = { share(it) },
                onSaveCopy = { saveCopy(it) },
                onAddParallel = { item ->
                    val parallel = com.aryan.reader.whitebear.WhiteBearParallelState.get(context)
                    val ids = (parallel.bookIds + item.bookId).distinct().take(3)
                    parallel.updateSet(ids)
                    banner(context.getString(R.string.wb_lib_parallel_added, ids.size))
                },
                onStartParallel = { item ->
                    com.aryan.reader.whitebear.WhiteBearParallelState.get(context).startNewSet(item.bookId)
                    banner(context.getString(R.string.wb_lib_parallel_new))
                },
                onDelete = { item -> host.deleteCandidate = item },
            ),
            onRescan = { rescan() },
            onAnnotationLibrary = { annotations() },
            onUiPage = { uiPage() },
            onBanner = { banner(it) },
            onDeletePermanently = { delete(it) },
            onOpenBook = { open(it) },
            onClearSelection = { clear() },
        )
        host
    }
}

/** The two dialogs of the 白い熊 library: delete one book, and order a parallel-reading set. */
@Composable
internal fun WhiteBearLibraryDialogs(
    host: WhiteBearLibraryHost,
    selectedItems: Collection<RecentFileItem>,
    usePdfFileNameAsDisplayName: Boolean,
) {
    val context = LocalContext.current
    host.deleteCandidate?.let { candidate ->
        val wbFrame = remember { com.aryan.reader.whitebear.WhiteBearUiState.get(context) }
        val deleteColor = MenuRole.Delete.color()
        AlertDialog(
            destructive = true,
            onDismissRequest = { host.deleteCandidate = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = deleteColor) },
            title = { Text(stringResource(R.string.wb_lib_delete_title)) },
            text = {
                Text(stringResource(R.string.wb_lib_delete_text, candidate.cardTitle(usePdfFileNameAsDisplayName)))
            },
            confirmButton = {
                // Destructive: the red goes to frame and label, the pill stays unfilled.
                Button(
                    onClick = {
                        host.deleteCandidate = null
                        host.onDeletePermanently(candidate.bookId)
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(contentColor = deleteColor),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                com.aryan.reader.shared.ui.whitebear.OutlinedButton(onClick = { host.deleteCandidate = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
    if (host.showParallelOrder) {
        val items = selectedItems.toList()
        WhiteBearParallelOrderDialog(
            items = items,
            onStart = { orderedIds ->
                com.aryan.reader.whitebear.WhiteBearParallelState.get(context).updateSet(orderedIds)
                host.showParallelOrder = false
                val first = items.firstOrNull { it.bookId == orderedIds.firstOrNull() }
                host.onClearSelection()
                first?.let { host.onOpenBook(it) }
            },
            onClearSet = {
                com.aryan.reader.whitebear.WhiteBearParallelState.get(context).clear()
                host.showParallelOrder = false
                host.onBanner(context.getString(R.string.wb_lib_parallel_cleared))
            },
            onDismiss = { host.showParallelOrder = false }
        )
    }
}

/**
 * The 白い熊 book view of the unified library: the filter head (share bar of the reading
 * states, the filter row, the fold-under as the first item of the list — the search field with
 * the count is in the top bar), then the cover grid (or the list) with its fast scrollbar.
 * Pulling down looks for new books.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhiteBearLibraryHome(
    host: WhiteBearLibraryHost,
    modifier: Modifier,
    books: List<RecentFileItem>,
    authorSource: List<RecentFileItem>,
    allTags: List<TagEntity>,
    filter: UnifiedLibraryFilter,
    query: String,
    libraryFilters: com.aryan.reader.shared.LibraryFilters,
    syncedFolders: List<com.aryan.reader.shared.SyncedFolder>,
    sortOrder: com.aryan.reader.shared.SortOrder,
    selectedBookIds: Set<String>,
    pinnedBookIds: Set<String>,
    downloadingBookIds: Set<String>,
    usePdfFileNameAsDisplayName: Boolean,
    isRefreshing: Boolean,
    isLoading: Boolean,
    emptyActionLabel: String?,
    onEmptyAction: (() -> Unit)?,
    onFilterChange: (UnifiedLibraryFilter) -> Unit,
    onLibraryFilters: (com.aryan.reader.shared.LibraryFilters) -> Unit,
    onSortOrder: (com.aryan.reader.shared.SortOrder) -> Unit,
    onBookClick: (RecentFileItem) -> Unit,
    onBookLongClick: (RecentFileItem) -> Unit,
) {
    val context = LocalContext.current
    val state = remember { WhiteBearLibraryState.get(context) }
    var authorFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var tagFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    // The two filters compound: with a tag chosen the author menu lists only the authors of
    // that tag's books, and with an author chosen the tag menu lists only that author's tags.
    // A tag no book carries is not offered at all.
    val authors = remember(authorSource, tagFilterId) {
        authorSource
            .filter { item -> tagFilterId == null || item.tags.any { it.id == tagFilterId } }
            .mapNotNull { it.filterAuthor() }.distinct().sortedBy { it.lowercase() }
    }
    val menuTags = remember(authorSource, allTags, authorFilter, tagFilterId) {
        val carried = HashSet<String>()
        authorSource.forEach { item ->
            if (authorFilter == null || item.filterAuthor() == authorFilter) {
                item.tags.forEach { carried.add(it.id) }
            }
        }
        allTags.filter { it.id in carried || it.id == tagFilterId }
    }
    // Tapping an author under a cover filters to that author, tapping it again clears the
    // filter. Off while books are being selected, so the tap toggles the selection instead.
    val onAuthorTap: ((String) -> Unit)? = if (selectedBookIds.isNotEmpty()) null else {
        { author -> authorFilter = if (authorFilter == author) null else author }
    }
    // “Add book for parallel reading” in the reader arms picking: the next book tapped here
    // joins the set and opens.
    val openBook: (RecentFileItem) -> Unit = { item ->
        val parallel = com.aryan.reader.whitebear.WhiteBearParallelState.get(context)
        if (parallel.pickingArmed && selectedBookIds.isEmpty()) {
            parallel.disarmPicking()
            parallel.addBook(item.bookId)
            host.onBanner(context.getString(R.string.wb_lib_parallel_added, parallel.bookIds.size))
        }
        onBookClick(item)
    }
    val visible = remember(books, authorFilter, tagFilterId) {
        books.filter { item ->
            (authorFilter == null || item.filterAuthor() == authorFilter) &&
                (tagFilterId == null || item.tags.any { it.id == tagFilterId })
        }
    }

    // The state filter lives in two places upstream (the chips and the sheet's “Read status”),
    // and the sheet could choose several tags. The head has one state and one tag, so what an
    // older build left in the stored filters is carried over once and then cleared there.
    LaunchedEffect(libraryFilters.readStatus, libraryFilters.tagIds) {
        if (libraryFilters.readStatus != com.aryan.reader.shared.ReadStatusFilter.ALL || libraryFilters.tagIds.isNotEmpty()) {
            if (tagFilterId == null) tagFilterId = libraryFilters.tagIds.firstOrNull()
            onLibraryFilters(libraryFilters.copy(readStatus = com.aryan.reader.shared.ReadStatusFilter.ALL, tagIds = emptySet()))
        }
    }
    // What passes every filter but the state: the share bar's and the “State” chips' counts.
    val beforeState = remember(authorSource, libraryFilters, query, authorFilter, tagFilterId) {
        filterUnifiedLibraryBooks(
            applyLibraryFilters(authorSource, libraryFilters.copy(readStatus = com.aryan.reader.shared.ReadStatusFilter.ALL)),
            UnifiedLibraryFilter.ALL,
            query,
        ).filter { item ->
            (authorFilter == null || item.filterAuthor() == authorFilter) &&
                (tagFilterId == null || item.tags.any { it.id == tagFilterId })
        }
    }
    val stateCounts = remember(beforeState) {
        val counts = IntArray(3)
        beforeState.forEach { item ->
            val progress = item.progressPercentage ?: 0f
            counts[if (progress >= 100f) 2 else if (progress >= 0.01f) 1 else 0]++
        }
        counts
    }
    val filterHead = com.aryan.reader.whitebear.rememberFilterHead("library_home", listOf(WB_HOME_PIN_AUTHOR, WB_HOME_PIN_TAG))
    // Which panel of the fold-under is open: the authors, the tags, or none.
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    var authorSortByLastName by rememberSaveable { mutableStateOf(false) }
    val openPanel: (String) -> Unit = { name ->
        panel = if (panel == name && filterHead.open) null else name
        filterHead.setOpenTo(true)
    }
    val head = whiteBearHomeHead(
        unread = stateCounts[0],
        reading = stateCounts[1],
        finished = stateCounts[2],
        filter = filter,
        onFilterChange = onFilterChange,
        filters = libraryFilters,
        folders = syncedFolders,
        onFilters = onLibraryFilters,
        sortOrder = sortOrder,
        onSortOrder = onSortOrder,
        author = authorFilter,
        tagName = allTags.firstOrNull { it.id == tagFilterId }
            ?.let { com.aryan.reader.shared.ui.whitebear.wbTagName(it.id, it.name) },
        onAuthorPanel = { openPanel("author") },
        onTagPanel = { openPanel("tag") },
        onAuthor = { authorFilter = it },
        onTag = { tagFilterId = it },
    )
    // The search field is in the top bar: hand it the count, the clearing ✕ and the ⋮ menu.
    androidx.compose.runtime.SideEffect {
        WhiteBearHomeHeadBridge.found = visible.size
        WhiteBearHomeHeadBridge.total = authorSource.size
        WhiteBearHomeHeadBridge.anythingOn = head.tokens.isNotEmpty()
        WhiteBearHomeHeadBridge.refreshing = isRefreshing
        WhiteBearHomeHeadBridge.clearAll = head.clear
        WhiteBearHomeHeadBridge.host = host
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        WhiteBearHomeHeadBridge.active = true
        onDispose { WhiteBearHomeHeadBridge.active = false }
    }
    val foldUnder: @Composable () -> Unit = {
        com.aryan.reader.whitebear.FilterFoldUnder(
            head = filterHead,
            groups = head.groups,
            onClear = head.clear,
            modifier = Modifier.padding(bottom = 4.dp),
            below = {
                when (panel) {
                    "author" -> {
                        val color = com.aryan.reader.whitebear.wbFilterRole(com.aryan.reader.whitebear.WhiteBearSlot.FILTER_AUTHOR)
                        val sorted = remember(authors, authorSortByLastName) {
                            if (authorSortByLastName) authors.sortedBy { it.trim().substringAfterLast(' ').lowercase() } else authors
                        }
                        WhiteBearFilterPickPanel(
                            values = sorted,
                            label = { it },
                            selected = { it == authorFilter },
                            color = color,
                            searchHint = stringResource(R.string.wb_lib_search_authors),
                            onPick = { authorFilter = if (authorFilter == it) null else it },
                            modes = { WhiteBearAuthorOrderChips(authorSortByLastName, color) { authorSortByLastName = it } },
                        )
                    }
                    "tag" -> {
                        val sorted = remember(menuTags) {
                            menuTags.sortedBy { com.aryan.reader.shared.ui.whitebear.wbTagName(it.id, it.name).lowercase() }
                        }
                        WhiteBearFilterPickPanel(
                            values = sorted,
                            label = { com.aryan.reader.shared.ui.whitebear.wbTagName(it.id, it.name) },
                            selected = { it.id == tagFilterId },
                            color = com.aryan.reader.whitebear.wbFilterRole(com.aryan.reader.whitebear.WhiteBearSlot.FILTER_TAG),
                            searchHint = stringResource(R.string.wb_lib_search_tags),
                            onPick = { tagFilterId = if (tagFilterId == it.id) null else it.id },
                            dot = { tag -> tag.color?.let { androidx.compose.ui.graphics.Color(it) } },
                        )
                    }
                }
            },
        )
    }

    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        com.aryan.reader.whitebear.FilterShareBar(
            states = head.states,
            chosen = head.chosen,
            onChoose = head.onChoose,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        com.aryan.reader.whitebear.FilterRow(
            head = filterHead,
            tokens = head.tokens,
            groups = head.groups,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        // Pulling down forces the “find new books” rescan; re-reading sidecars alone can never
        // surface a file that is not in the library yet.
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = host.onRescan,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            when {
                isLoading && books.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                books.isEmpty() || visible.isEmpty() -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (filterHead.open) foldUnder()
                    Spacer(Modifier.height(48.dp))
                    if (books.isEmpty()) {
                        Text(stringResource(R.string.unified_library_no_books))
                        if (emptyActionLabel != null && onEmptyAction != null) {
                            Spacer(Modifier.height(12.dp))
                            com.aryan.reader.shared.ui.whitebear.OutlinedButton(onClick = onEmptyAction) {
                                Text(emptyActionLabel)
                            }
                        }
                    } else {
                        Text(stringResource(R.string.wb_lib_no_match))
                    }
                }
                state.gridLayout -> {
                    val gridState = rememberLazyGridState()
                    // A filter change re-shortens the grid, so jump back to the top — dropping
                    // the first emission keeps the restored position when merely re-entering.
                    LaunchedEffect(gridState) {
                        androidx.compose.runtime.snapshotFlow { authorFilter to tagFilterId }
                            .drop(1)
                            .collect { gridState.scrollToItem(0) }
                    }
                    // The fold-under is the grid's first item: opening it brings it into view.
                    LaunchedEffect(gridState) {
                        androidx.compose.runtime.snapshotFlow { filterHead.open to panel }
                            .drop(1)
                            .collect { if (it.first) gridState.scrollToItem(0) }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(
                                minSize = (state.thumbnailHeight * 0.7f).dp.coerceAtLeast(72.dp)
                            ),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (filterHead.open) {
                                item(
                                    key = "wb-fold-under",
                                    span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
                                ) { foldUnder() }
                            }
                            gridItems(visible, key = { it.bookId }) { item ->
                                WhiteBearLibraryGridItem(
                                    item = item,
                                    isSelected = item.bookId in selectedBookIds,
                                    thumbnailHeightDp = state.thumbnailHeight,
                                    titleFontSp = state.titleFontSize,
                                    authorFontSp = state.authorFontSize,
                                    onItemClick = { openBook(item) },
                                    onItemLongClick = { onBookLongClick(item) },
                                    usePdfFileNameAsDisplayName = usePdfFileNameAsDisplayName,
                                    menuActions = host.menuActions,
                                    onAuthorClick = onAuthorTap,
                                    isAuthorFilterActive = authorFilter != null,
                                )
                            }
                        }
                        WhiteBearFastScrollbar(gridState = gridState, modifier = Modifier.align(Alignment.TopEnd))
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    LaunchedEffect(listState) {
                        androidx.compose.runtime.snapshotFlow { authorFilter to tagFilterId }
                            .drop(1)
                            .collect { listState.scrollToItem(0) }
                    }
                    LaunchedEffect(listState) {
                        androidx.compose.runtime.snapshotFlow { filterHead.open to panel }
                            .drop(1)
                            .collect { if (it.first) listState.scrollToItem(0) }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (filterHead.open) item(key = "wb-fold-under") { foldUnder() }
                        items(visible, key = { it.bookId }) { item ->
                            LibraryListItem(
                                item = item,
                                isSelected = item.bookId in selectedBookIds,
                                isPinned = item.bookId in pinnedBookIds,
                                onItemClick = { openBook(item) },
                                onItemLongClick = { onBookLongClick(item) },
                                isDownloading = item.bookId in downloadingBookIds,
                                usePdfFileNameAsDisplayName = usePdfFileNameAsDisplayName,
                                menuActions = host.menuActions,
                                onAuthorClick = onAuthorTap,
                                isAuthorFilterActive = authorFilter != null,
                            )
                        }
                    }
                }
            }
        }
    }
    FilterDragLayer(filterHead, onOpenUiPage = host.onUiPage)
    }
}
