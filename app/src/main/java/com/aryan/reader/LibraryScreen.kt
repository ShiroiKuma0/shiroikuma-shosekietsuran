/**
 * Shared Android chrome still owned by this file. The filename is a historical artifact: the
 * `LibraryScreen` this was named for was retired when Library Beta replaced it, and is now gone
 * (see `docs/shared-parity-migration.md` C4). What remains is the set of composables that its
 * neighbours still call, so the name no longer describes the contents.
 *
 * Live callers, for anyone re-homing these:
 * - `UnifiedLibrarySections` — `FolderSyncScreen`, `LibraryListItem`
 * - `UnifiedLibraryScreen` — `LibraryFilterSheet`, `OpdsTab`
 * - `UnifiedLibraryShelfCrud` — `LibraryListItem`
 *
 * Splitting this into per-concern files is mechanical and safe, but it is pure relocation with no
 * behavior change, so it is deliberately not done here: renaming churn is not worth a diff's worth
 * of review on its own. Do it when one of these symbols next needs to move for a real reason.
 */

package com.aryan.reader

import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.aryan.reader.shared.ui.whitebear.MenuRole
import android.annotation.SuppressLint
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.aryan.reader.shared.ui.whitebear.AlertDialog
import com.aryan.reader.shared.ui.whitebear.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.aryan.reader.shared.ui.whitebear.DropdownMenu
import com.aryan.reader.shared.ui.whitebear.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import com.aryan.reader.shared.ui.whitebear.ExtendedFloatingActionButton
import com.aryan.reader.shared.ui.whitebear.FilledTonalButton
import androidx.compose.material3.FilterChip
import com.aryan.reader.shared.ui.whitebear.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import com.aryan.reader.shared.ui.whitebear.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.data.TagEntity
import com.aryan.reader.opds.OpdsCatalog
import com.aryan.reader.opds.OpdsEntry
import com.aryan.reader.opds.OpdsRepository
import com.aryan.reader.opds.OpdsViewModel
import com.aryan.reader.shared.CloudFolderSyncSelection
import com.aryan.reader.shared.LOCAL_FOLDER_SYNC_DATA_DIR
import com.aryan.reader.shared.Tag
import com.aryan.reader.shared.ui.SharedAndroidFolderStats
import com.aryan.reader.shared.ui.SharedAndroidFolderSyncScreen
import com.aryan.reader.shared.ui.SharedAndroidFolderSyncStrings
import com.aryan.reader.shared.ui.SharedMobileLibraryBookListCardFrame
import com.aryan.reader.shared.ui.SharedMobileLibraryFilterDialog
import com.aryan.reader.shared.ui.SharedMobileLibraryFilterLabels
import com.aryan.reader.shared.ui.SharedMobileLibrarySearchTopBar
import com.aryan.reader.shared.ui.SharedMobileLibrarySortControl
import com.aryan.reader.shared.ui.SharedMobileShelfListCardFrame
import com.aryan.reader.shared.ui.sharedAnnotationExportFormatOptions
import com.aryan.reader.shared.opds.SharedOpdsLocalBookMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.jsoup.Jsoup
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// shiroikuma fork: restored from the 1.0.57 line — upstream 1.0.58 deleted the legacy library screen
// these lived in; the list item below still offers the cover menu.
/** 白い熊 UI: per-book actions offered by the cover hamburger menu. */
data class WhiteBearBookMenuActions(
    val onInfo: (RecentFileItem) -> Unit,
    val onTags: (RecentFileItem) -> Unit,
    val onShare: (RecentFileItem) -> Unit,
    val onSaveCopy: (RecentFileItem) -> Unit,
    val onAddParallel: (RecentFileItem) -> Unit,
    val onStartParallel: (RecentFileItem) -> Unit,
    val onDelete: (RecentFileItem) -> Unit
)

/** Yellow hamburger in the cover's bottom-left corner with the per-book action menu. */
@Composable
internal fun WhiteBearBookCoverMenu(
    item: RecentFileItem,
    actions: WhiteBearBookMenuActions,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    val wbContext = LocalContext.current
    val wbFrame = remember { com.aryan.reader.whitebear.WhiteBearUiState.get(wbContext) }
    Box(modifier = modifier) {
        // Bare three yellow dots — no pill behind them. A black outline (offset copies
        // of the glyph drawn underneath) keeps them visible on yellow and white covers.
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { open = true },
            contentAlignment = Alignment.Center
        ) {
            val wbOutline = 1.2.dp
            listOf(
                -wbOutline to -wbOutline, wbOutline to -wbOutline,
                -wbOutline to wbOutline, wbOutline to wbOutline,
                0.dp to -wbOutline, 0.dp to wbOutline,
                -wbOutline to 0.dp, wbOutline to 0.dp
            ).forEach { (dx, dy) ->
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.offset(x = dx, y = dy)
                )
            }
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.wb_lib_book_actions),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.border(
                wbFrame.borderWidth.coerceAtLeast(1f).dp,
                MaterialTheme.colorScheme.outline,
                MaterialTheme.shapes.extraSmall
            )
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wb_lib_menu_start_parallel)) },
                leadingIcon = { Icon(painterResource(id = R.drawable.wb_parallel), contentDescription = null) },
                onClick = { open = false; actions.onStartParallel(item) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wb_lib_menu_add_parallel)) },
                leadingIcon = { Icon(painterResource(id = R.drawable.wb_parallel), contentDescription = null) },
                onClick = { open = false; actions.onAddParallel(item) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wb_lib_menu_info)) },
                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                onClick = { open = false; actions.onInfo(item) }, opens = true)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wb_lib_menu_tags)) },
                leadingIcon = { Icon(painterResource(id = R.drawable.tag), contentDescription = null) },
                onClick = { open = false; actions.onTags(item) }, role = MenuRole.Mark, opens = true)
            if (item.canExportOriginalFile()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.wb_lib_menu_share)) },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                    onClick = { open = false; actions.onShare(item) }, role = MenuRole.Share)
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.wb_lib_menu_save_copy)) },
                    leadingIcon = { Icon(painterResource(id = R.drawable.wb_save_alt), contentDescription = null) },
                    onClick = { open = false; actions.onSaveCopy(item) }, role = MenuRole.Share, opens = true)
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                onClick = { open = false; actions.onDelete(item) }, role = MenuRole.Delete)
        }
    }
}

@Composable
internal fun LibraryListItem(
    item: RecentFileItem,
    isSelected: Boolean,
    isPinned: Boolean = false,
    onItemClick: () -> Unit,
    onItemLongClick: () -> Unit,
    isDownloading: Boolean,
    usePdfFileNameAsDisplayName: Boolean = false,
    menuActions: WhiteBearBookMenuActions? = null,
    onAuthorClick: ((String) -> Unit)? = null,
    isAuthorFilterActive: Boolean = false,
) {
    // Only a real author name can be filtered on; "No author listed" stays inert and lets
    // the tap through to the card. Null on the shelf and add-books screens, where the
    // library author filter does not apply.
    val filterableAuthor = item.filterAuthor()?.takeIf { onAuthorClick != null }
    SharedMobileLibraryBookListCardFrame(
        isAvailable = item.isAvailable,
        isSelected = isSelected,
        onClick = onItemClick,
        onLongClick = onItemLongClick,
        modifier = Modifier.testTag("LibraryBookItem_${item.bookId}"),
        cover = {
            ThemedBookCover(
                item = item,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isSelected) {
                Box(
                    modifier = Modifier.matchParentSize().background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = stringResource(R.string.content_desc_selected),
                        modifier = Modifier.size(36.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(6.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                if (menuActions != null && !isSelected) {
                    WhiteBearBookCoverMenu(
                        item = item,
                        actions = menuActions,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(3.dp)
                    )
                }
            }
        },
        header = {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.cardTitle(usePdfFileNameAsDisplayName),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.cardAuthor(),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    minLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (filterableAuthor != null && isAuthorFilterActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = if (filterableAuthor != null && onAuthorClick != null) {
                        // Long press keeps selecting the book, so the author line does not
                        // become a hole in the list's selection gesture.
                        Modifier.combinedClickable(
                            onClick = { onAuthorClick(filterableAuthor) },
                            onLongClick = onItemLongClick
                        )
                    } else {
                        Modifier
                    },
                )
            }
            if (item.sourceFolderUri != null || item.isOpdsStream() || isPinned) {
                FileStatusBadges(item = item, isPinned = isPinned)
            }
        },
        metadata = {
            FileTypeBadge(type = item.type, overlay = false)
            if (item.tags.isNotEmpty()) {
                BookTagChipsRow(
                    tags = item.tags,
                    compact = true,
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (!item.isAvailable) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isDownloading) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    contentColor = if (isDownloading) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Filled.Info,
                                contentDescription = stringResource(R.string.not_available_locally),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = if (isDownloading) {
                                stringResource(R.string.status_downloading)
                            } else {
                                stringResource(R.string.not_available_locally)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        },
        progress = {
            ReadingProgressSection(
                progressPercentage = item.progressPercentage,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
internal fun FolderSyncScreen(
    syncedFolders: List<SyncedFolder>,
    allRecentFiles: List<RecentFileItem>,
    onAddFolderClick: () -> Unit,
    onRemoveFolderClick: (SyncedFolder) -> Unit,
    onFolderLocalSyncChange: (SyncedFolder, Boolean, Boolean) -> Unit,
    onEditFolderFiltersClick: (SyncedFolder, Set<FileType>) -> Unit,
    onScanNowClick: () -> Unit,
    onSyncMetadataClick: () -> Unit,
    isLoading: Boolean,
    // 白い熊: rescan a single folder instead of every linked folder.
    onScanFolderClick: (SyncedFolder) -> Unit = {},
    cloudFolderSelection: CloudFolderSyncSelection? = null,
    cloudSyncEnabled: Boolean = false,
    isProUser: Boolean = false,
    onCloudFolderSettingsClick: (() -> Unit)? = null,
    onIncomingCloudFolderClick: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val folderStatsByUri = remember(allRecentFiles) {
        allRecentFiles.asSequence()
            .filter { it.sourceFolderUri != null }
            .groupBy { it.sourceFolderUri!! }
            .mapValues { (_, files) ->
                com.aryan.reader.shared.ui.SharedAndroidFolderStats(
                    totalBooks = files.size,
                    countsByType = files.groupingBy { it.type }.eachCount(),
                )
            }
    }
    com.aryan.reader.shared.ui.SharedAndroidFolderSyncScreen(
        onScanFolder = onScanFolderClick,
        scanFolderLabel = stringResource(R.string.menu_scan_this_folder),
        folders = syncedFolders,
        statsByFolderUri = folderStatsByUri,
        syncableFileTypes = ANDROID_SYNCABLE_FILE_TYPES.toList(),
        isLoading = isLoading,
        strings = com.aryan.reader.shared.ui.SharedAndroidFolderSyncStrings(
            addFolder = stringResource(R.string.fab_add_folder),
            addDescription = stringResource(R.string.action_add),
            scanning = stringResource(R.string.scanning),
            scanAll = stringResource(R.string.scan_all),
            syncMetadata = stringResource(R.string.sync_meta),
            emptyTitle = stringResource(R.string.sync_local_folders),
            emptyMessage = stringResource(R.string.sync_folders_desc),
            selectFolder = stringResource(R.string.action_select_folder),
            localSyncDisabled = stringResource(R.string.folder_local_sync_disabled),
            optionsDescription = stringResource(R.string.content_desc_options),
            editFilters = stringResource(R.string.menu_edit_filters),
            disableLocalSync = stringResource(R.string.menu_disable_folder_local_sync),
            enableLocalSync = stringResource(R.string.menu_enable_folder_local_sync),
            removeFolder = stringResource(R.string.menu_remove_folder),
            lastSync = stringResource(R.string.last_sync),
            never = stringResource(R.string.never),
            booksCount = stringResource(R.string.books_count),
            filterCount = { type, count -> context.getString(R.string.folder_filter_count, type.name, count) },
            filterFileTypes = stringResource(R.string.filter_file_types),
            filterFileTypesDescription = stringResource(R.string.filter_file_types_desc),
            save = stringResource(R.string.action_save),
            cancel = stringResource(R.string.action_cancel),
            disableDialogTitle = stringResource(R.string.dialog_disable_folder_local_sync_title),
            disableDialogDescription = stringResource(R.string.dialog_disable_folder_local_sync_desc, LOCAL_FOLDER_SYNC_DATA_DIR),
            disableRemoveData = stringResource(R.string.action_disable_remove_sync_data),
            disableKeepData = stringResource(R.string.action_disable_keep_sync_data),
            cloudSettings = stringResource(R.string.folder_sync_settings_title),
            cloudSyncOn = stringResource(R.string.folder_sync_cloud_backup_on),
            cloudSyncOff = stringResource(R.string.folder_sync_cloud_sync_off),
            cloudDeviceOnly = stringResource(R.string.folder_sync_device_only),
            cloudDownloaded = stringResource(R.string.folder_sync_cloud_downloaded),
            cloudAvailable = stringResource(R.string.folder_sync_cloud_available),
            cloudChooseAction = stringResource(R.string.folder_sync_cloud_choose_action),
        ),
        onAddFolder = onAddFolderClick,
        onRemoveFolder = onRemoveFolderClick,
        onLocalSyncChange = onFolderLocalSyncChange,
        onFileTypesChange = onEditFolderFiltersClick,
        onScanAll = onScanNowClick,
        onSyncMetadata = onSyncMetadataClick,
        formatLastScan = { dateFormat.format(Date(it)) },
        syncIcon = { Icon(painterResource(R.drawable.sync), null, Modifier.size(18.dp)) },
        cloudFolderSelection = cloudFolderSelection,
        cloudSyncEnabled = cloudSyncEnabled,
        isProUser = isProUser,
        onCloudFolderSettingsClick = onCloudFolderSettingsClick,
        onOpenIncomingCloudFolder = onIncomingCloudFolderClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryFilterSheet(
    filters: LibraryFilters,
    allTags: List<TagEntity>,
    syncedFolders: List<SyncedFolder>,
    onApply: (LibraryFilters) -> Unit,
    onDismiss: () -> Unit
) {
    SharedMobileLibraryFilterDialog(
        filters = filters,
        allTags = allTags.map { Tag(it.id, it.name, it.color) },
        syncedFolders = syncedFolders,
        readableFileTypes = ANDROID_READABLE_FILE_TYPES,
        fileTypeLabels = ANDROID_READABLE_FILE_TYPES.associateWith { it.name },
        readStatusLabels = ReadStatusFilter.entries.associateWith { stringResource(it.labelRes) },
        labels = SharedMobileLibraryFilterLabels(
            title = stringResource(R.string.filter_library),
            fileType = stringResource(R.string.filter_file_type),
            sourceFolder = stringResource(R.string.filter_source_folder),
            inAppStorage = stringResource(R.string.filter_in_app_storage),
            readStatus = stringResource(R.string.filter_read_status),
            tags = stringResource(R.string.section_tags),
            clearAll = stringResource(R.string.clear_all),
            apply = stringResource(R.string.action_apply),
        ),
        onApply = onApply,
        onDismiss = onDismiss,
    )
}

@Composable
fun OpdsTab(
    localLibraryFiles: List<RecentFileItem>,
    onBookDownloaded: (Uri, String) -> Unit,
    onReadBook: (RecentFileItem) -> Unit,
    onStreamBook: (OpdsEntry, OpdsCatalog?) -> Unit,
    onDeleteCatalogStreams: (String) -> Unit,
    onShowBanner: (String) -> Unit,
    syncedFolders: List<SyncedFolder>,
    opdsViewModel: OpdsViewModel = viewModel()
) {
    val uiState by opdsViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coverImageLoader = rememberOpdsCoverImageLoader(uiState.currentCatalog)
    val sharedLibraryBooks = remember(localLibraryFiles) {
        localLibraryFiles.map(RecentFileItem::toSharedBookItem)
    }

    BackHandler(enabled = uiState.isViewingCatalog) {
        opdsViewModel.navigateBack()
    }

    com.aryan.reader.shared.ui.SharedOpdsScreen(
        state = uiState,
        localLibraryBooks = sharedLibraryBooks,
        onOpenCatalog = opdsViewModel::openCatalog,
        onOpenFeedUrl = opdsViewModel::openFeedUrl,
        onNavigateBack = opdsViewModel::navigateBack,
        onSearch = opdsViewModel::search,
        onLoadNextPage = opdsViewModel::loadNextPage,
        onAddCatalog = opdsViewModel::addCatalog,
        onUpdateCatalog = opdsViewModel::updateCatalog,
        onRemoveCatalog = { opdsViewModel.removeCatalog(it.id) },
        onDeleteCatalogStreams = onDeleteCatalogStreams,
        onDownloadBook = { entry, acquisition ->
            opdsViewModel.downloadBook(
                entry, acquisition, context,
                onDownloaded = { downloadedUri ->
                    onBookDownloaded(downloadedUri, entry.title)
                },
                onDownloadedToFolder = { folderName ->
                    onShowBanner(context.getString(R.string.banner_downloaded_to_folder, entry.title, folderName))
                }
            )
        },
        onDownloadLocationChange = opdsViewModel::setDownloadLocation,
        syncedFolders = syncedFolders,
        onReadBook = { sharedBook ->
            localLibraryFiles.firstOrNull { it.bookId == sharedBook.id }?.let(onReadBook)
        },
        onStreamBook = onStreamBook,
        onClearError = opdsViewModel::clearError,
        coverContent = { entry, modifier ->
            AsyncImage(
                model = entry.coverUrl,
                contentDescription = null,
                imageLoader = coverImageLoader,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
        mobileLayout = true,
    )
}

@Composable
private fun rememberOpdsCoverImageLoader(catalog: OpdsCatalog?): ImageLoader {
    val context = LocalContext.current.applicationContext
    val username = catalog?.username
    val password = catalog?.password
    val imageLoader = remember(context, username, password) {
        ImageLoader.Builder(context)
            .okHttpClient {
                OpdsRepository.sharedHttpClient.newBuilder()
                    .authenticator(OpdsRepository.OpdsAuthenticator(username, password))
                    .build()
            }
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
    }
    DisposableEffect(imageLoader) {
        onDispose { imageLoader.shutdown() }
    }
    return imageLoader
}
