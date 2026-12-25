package com.aryan.reader.whitebear

import com.aryan.reader.shared.ui.whitebear.Button
import com.aryan.reader.shared.ui.whitebear.OutlinedButton
import com.aryan.reader.shared.ui.whitebear.TextButton
import com.aryan.reader.shared.ui.whitebear.Switch
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.aryan.reader.shared.ui.whitebear.MenuRole
import com.aryan.reader.shared.ui.whitebear.WbMenuIcons
import com.aryan.reader.shared.ui.whitebear.color
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import com.aryan.reader.shared.ui.whitebear.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.aryan.reader.AppFontPreference
import com.aryan.reader.AppFontPreferenceKind
import com.aryan.reader.CustomTopAppBar
import com.aryan.reader.MainViewModel
import com.aryan.reader.R
import com.aryan.reader.WhiteBearAboutBlock
import com.aryan.reader.WhiteBearLanguageDialog
import com.aryan.reader.whiteBearLanguageName
import com.aryan.reader.shared.ui.whitebear.LocalWhiteBearItemColors
import com.aryan.reader.shared.ui.whitebear.orElse
import com.aryan.reader.shared.ui.whitebear.whiteBearDividerColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fonts
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import com.aryan.reader.data.CustomFontEntity
import com.aryan.reader.rememberFilePickerLauncher
import com.aryan.reader.supportedFontMimeTypes
import java.io.File
import kotlin.math.roundToInt

/** Indent per hierarchy level — deep on purpose, so orientation is instantaneous. */
private val IndentStep = 32.dp

@Composable
fun WhiteBearUiScreen(
    viewModel: MainViewModel,
    onBackClick: () -> Unit,
    onOpenAppSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val state = remember { WhiteBearUiState.get(context) }
    val gestureState = remember { WhiteBearGestureState.get(context) }
    val libraryState = remember { WhiteBearLibraryState.get(context) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val customFonts by viewModel.customFonts.collectAsStateWithLifecycle()

    var pickerSlot by remember { mutableStateOf<WhiteBearSlot?>(null) }
    var pickerOriginal by remember { mutableIntStateOf(0) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showResetColorsDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    // Export/Import: the export directory is queried for the latest export when the page
    // opens, and again whenever the panel closes (a fresh export changes the answer).
    var showExim by remember { mutableStateOf(false) }
    var eximStatus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(showExim) {
        if (!showExim) {
            eximStatus = withContext(Dispatchers.IO) { WhiteBearExport.lastExportStatus(context) }
        }
    }

    // 保存復元 automation (contract v2): a sister app may trigger this app's export headlessly
    // and back its data up, gated by the switch below. The token is an extra 白い熊 may ask
    // for — off by default, because a pasted secret cannot survive the wipe this exists to
    // recover from. All three rows live in the Export/Import section, because that is where
    // 白い熊 looks for anything to do with backups.
    var automationOn by remember { mutableStateOf(WhiteBearAutomation.isEnabled(context)) }
    var automationRequireToken by remember {
        mutableStateOf(WhiteBearAutomation.requiresToken(context))
    }
    var automationToken by remember { mutableStateOf(WhiteBearAutomation.token(context)) }
    var allFilesAccess by remember { mutableStateOf(hasAllFilesAccess()) }
    var showRegenerateTokenDialog by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        allFilesAccess = hasAllFilesAccess()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            CustomTopAppBar(
                title = { Text(stringResource(R.string.wb_ui_007)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.wb_ui_008))
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.navigationBars
    ) { padding ->
        // The page is a folding accordion: every section is folded by default and remembers
        // whether it is open; the chip index on top jumps to a section (tap) and reorders the
        // sections (long-press drag). Order and fold state live in the UI prefs, so they travel
        // with an export.
        val sections = mutableListOf<WbSection>()
        sections += WbSection("language", R.string.wb_sec_language, Icons.Default.Translate, WhiteBearSlot.SECTION_WORDS) {
            PillActionRow(
                label = stringResource(R.string.wb_lang_row, whiteBearLanguageName(state.appLanguage)),
                icon = Icons.Default.Translate,
                role = MenuRole.View,
                level = 1,
                main = true,
                opens = true,
                searchText = whiteBearPlainLabel(stringResource(R.string.wb_lang_row)),
                summary = stringResource(R.string.wb_lang_summary),
                onClick = { showLanguageDialog = true }
            )
        }
        sections += WbSection("exim", R.string.wb_sec_exim, Icons.Default.ImportExport, WhiteBearSlot.SECTION_REACH) {
            EximEntryRow(status = eximStatus) { showExim = true }
            AutomationSwitchRow(
                checked = automationOn,
                onToggle = { value ->
                    automationOn = value
                    WhiteBearAutomation.setEnabled(context, value)
                }
            )
            if (automationOn) {
                AutomationTokenSwitchRow(
                    checked = automationRequireToken,
                    onToggle = { value ->
                        automationRequireToken = value
                        WhiteBearAutomation.setRequiresToken(context, value)
                        if (value) automationToken = WhiteBearAutomation.token(context)
                    }
                )
            }
            // Hidden while the token is not being asked for: a 48-character secret sitting
            // under an off switch invites 白い熊 to paste it somewhere it will do nothing.
            if (automationOn && automationRequireToken) {
                AutomationTokenRow(
                    token = automationToken,
                    onCopy = {
                        clipboard.setText(AnnotatedString(automationToken))
                        Toast.makeText(context, context.getString(R.string.wb_ui_001), Toast.LENGTH_SHORT).show()
                    },
                    onRegenerate = { showRegenerateTokenDialog = true }
                )
            }
            if (automationOn && !allFilesAccess) {
                PillActionRow(
                    label = stringResource(R.string.wb_ui_009),
                    icon = WbMenuIcons.Security,
                    role = MenuRole.Connect,
                    level = 1,
                    opens = true,
                    summary = stringResource(R.string.wb_ui_010),
                    onClick = { openAllFilesAccessSettings(context) }
                )
            }
        }
        sections += WbSection("general", R.string.wb_sec_general, Icons.Default.Settings, WhiteBearSlot.SECTION_BASE) {
            SwitchRow(
                label = stringResource(R.string.wb_ui_011),
                icon = WbMenuIcons.Sparkle,
                role = MenuRole.View,
                checked = state.enabled,
                level = 1,
                onToggle = { state.updateEnabled(it) }
            )
            PillActionRow(
                label = stringResource(R.string.wb_ui_012),
                icon = WbMenuIcons.Delete,
                role = MenuRole.Delete,
                level = 1,
                opens = false,
                summary = stringResource(R.string.wb_ui_013),
                onClick = { showResetDialog = true }
            )
        }
        @Composable
        fun roleRows(group: WhiteBearSlotGroup) {
            WhiteBearSlot.entries.filter { it.group == group }.forEach { slot ->
                ColorRow(slot = slot, argb = state.color(slot), level = 1) {
                    pickerOriginal = state.color(slot)
                    pickerSlot = slot
                }
            }
        }
        sections += WbSection("foundation", R.string.wb_sec_foundation, Icons.Default.Palette, WhiteBearSlot.SECTION_BASE) {
            roleRows(WhiteBearSlotGroup.FOUNDATION)
            WhiteBearColorsPreview(state)
        }
        sections += WbSection("text", R.string.wb_sec_text, Icons.Default.TextFields, WhiteBearSlot.SECTION_WORDS) {
            roleRows(WhiteBearSlotGroup.TEXT)
        }
        sections += WbSection("buttons", R.string.wb_sec_buttons, Icons.Default.TouchApp, WhiteBearSlot.SECTION_CONTROLS) {
            roleRows(WhiteBearSlotGroup.BUTTONS)
        }
        sections += WbSection("switches", R.string.wb_sec_switches, Icons.Default.Tune, WhiteBearSlot.SECTION_CONTROLS) {
            roleRows(WhiteBearSlotGroup.SWITCHES)
        }
        sections += WbSection("dialogs", R.string.wb_sec_dialogs, Icons.Default.Feedback, WhiteBearSlot.SECTION_REACH) {
            roleRows(WhiteBearSlotGroup.DIALOGS)
        }
        sections += WbSection("menus", R.string.wb_sec_menus, Icons.Default.Menu, WhiteBearSlot.SECTION_REACH) {
            roleRows(WhiteBearSlotGroup.MENUS)
        }
        sections += WbSection("lists", R.string.wb_sec_lists, Icons.AutoMirrored.Filled.List, WhiteBearSlot.SECTION_FRAME) {
            roleRows(WhiteBearSlotGroup.LISTS)
        }
        sections += WbSection("bars", R.string.wb_sec_bars, Icons.Default.Fullscreen, WhiteBearSlot.SECTION_FRAME) {
            roleRows(WhiteBearSlotGroup.BARS)
        }
        sections += WbSection("filters", R.string.wb_sec_filters, Icons.Default.FilterList, WhiteBearSlot.SECTION_CONTROLS) {
            roleRows(WhiteBearSlotGroup.FILTERS)
            WhiteBearFilterMeasure.entries.forEach { m ->
                val value = state.filterMeasure(m)
                SliderRow(
                    label = stringResource(m.labelRes),
                    value = value,
                    valueText = (if (m.step < 1f) String.format("%.2f", value) else value.roundToInt().toString()) + " " + m.unit,
                    range = m.min..m.max,
                    steps = ((m.max - m.min) / m.step).roundToInt() - 1,
                    level = 1,
                    onChange = { state.updateFilterMeasure(m, (it / m.step).roundToInt() * m.step) }
                )
            }
        }
        sections += WbSection("sectionicons", R.string.wb_sec_section_icons, Icons.Default.Star, WhiteBearSlot.SECTION_BASE) {
            roleRows(WhiteBearSlotGroup.SECTION_ICONS)
        }
        sections += WbSection("typography", R.string.wb_sec_typography, Icons.Default.Fonts, WhiteBearSlot.SECTION_WORDS) {
            SubHeader(stringResource(R.string.wb_ui_014), level = 1)
            FontChoices(
                current = uiState.appFontPreference.sanitized(),
                customFonts = customFonts,
                level = 2,
                onSelect = viewModel::setAppFontPreference
            )
            AddFontRow(level = 2, viewModel = viewModel)
            SubHeader(stringResource(R.string.wb_ui_015), level = 1)
            SliderRow(
                label = stringResource(R.string.wb_ui_016),
                value = state.fontScale,
                valueText = String.format("×%.2f", state.fontScale),
                range = 0.8f..1.4f,
                steps = 11,
                level = 2,
                onChange = { state.updateFontScale(it) }
            )
            SliderRow(
                label = stringResource(R.string.wb_ui_017),
                value = state.fontWeight.toFloat(),
                valueText = if (state.fontWeight == 0) stringResource(R.string.wb_picker_default) else state.fontWeight.toString(),
                range = 0f..900f,
                steps = 8,
                level = 2,
                onChange = { state.updateFontWeight((it / 100f).roundToInt() * 100) }
            )
            WhiteBearTypographyPreview(state)
        }
        sections += WbSection("shape", R.string.wb_sec_shape, Icons.Default.Edit, WhiteBearSlot.SECTION_FRAME) {
            SliderRow(
                label = stringResource(R.string.wb_ui_018),
                value = state.cornerRadius,
                valueText = "${state.cornerRadius.roundToInt()} dp",
                range = 0f..28f,
                steps = 27,
                level = 1,
                onChange = { state.updateCornerRadius(it.roundToInt().toFloat()) }
            )
            SliderRow(
                label = stringResource(R.string.wb_ui_019),
                value = state.borderWidth,
                valueText = String.format("%.1f dp", state.borderWidth),
                range = 0f..6f,
                steps = 11,
                level = 1,
                onChange = { state.updateBorderWidth((it * 2).roundToInt() / 2f) }
            )
            WhiteBearShapePreview(state)
        }
        sections += WbSection("library", R.string.wb_sec_library, Icons.AutoMirrored.Filled.LibraryBooks, WhiteBearSlot.SECTION_BASE) {
            SwitchRow(
                label = stringResource(R.string.wb_ui_020),
                icon = WbMenuIcons.Tools,
                role = MenuRole.View,
                checked = libraryState.gridLayout,
                level = 1,
                onToggle = { libraryState.updateGridLayout(it) }
            )
            SliderRow(
                label = stringResource(R.string.wb_ui_021),
                value = libraryState.thumbnailHeight,
                valueText = "${libraryState.thumbnailHeight.toInt()} dp",
                range = 100f..320f,
                steps = 21,
                level = 1,
                onChange = { libraryState.updateThumbnailHeight(it) }
            )
            SliderRow(
                label = stringResource(R.string.wb_ui_022),
                value = libraryState.titleFontSize,
                valueText = "${libraryState.titleFontSize.toInt()} sp",
                range = 9f..24f,
                steps = 14,
                level = 1,
                onChange = { libraryState.updateTitleFontSize(it) }
            )
            SliderRow(
                label = stringResource(R.string.wb_ui_023),
                value = libraryState.authorFontSize,
                valueText = "${libraryState.authorFontSize.toInt()} sp",
                range = 8f..20f,
                steps = 11,
                level = 1,
                onChange = { libraryState.updateAuthorFontSize(it) }
            )
        }
        sections += WbSection("pdf", R.string.wb_sec_pdf, Icons.Default.Description, WhiteBearSlot.SECTION_FRAME) {
            SwitchRow(
                label = stringResource(R.string.wb_pdf_night_mode),
                icon = ImageVector.vectorResource(R.drawable.dark_mode),
                role = MenuRole.View,
                checked = state.pdfNightMode,
                level = 1,
                onToggle = { state.updatePdfNightMode(it) }
            )
            roleRows(WhiteBearSlotGroup.PDF)
        }
        sections += WbSection("gestures", R.string.wb_sec_gestures, Icons.Default.TouchApp, WhiteBearSlot.SECTION_CONTROLS) {
            SwitchRow(
                label = stringResource(R.string.wb_ui_024),
                icon = WbMenuIcons.Touch,
                role = MenuRole.View,
                checked = gestureState.enabled,
                level = 1,
                onToggle = { gestureState.updateEnabled(it) }
            )
            GestureHelpText(stringResource(R.string.wb_ui_025), level = 1)
            SubHeader(stringResource(R.string.wb_ui_026), level = 1)
            SwitchRow(
                label = stringResource(R.string.wb_ui_027),
                icon = WbMenuIcons.PageTurn,
                role = MenuRole.View,
                checked = gestureState.tapToTurnPages,
                level = 2,
                onToggle = { gestureState.updateTapToTurnPages(it) }
            )
            SliderRow(
                label = stringResource(R.string.wb_ui_028),
                value = gestureState.pageTurnStepPercent.toFloat(),
                valueText = "${gestureState.pageTurnStepPercent}%",
                range = 70f..100f,
                steps = 5,
                level = 2,
                onChange = { gestureState.updatePageTurnStepPercent((it / 5f).roundToInt() * 5) }
            )
            PageTurnSoundChooser(
                selected = gestureState.pageTurnSound,
                level = 2,
                onSelect = { choice ->
                    gestureState.updatePageTurnSound(choice)
                    if (choice in 1..WhiteBearSound.SOUND_COUNT) {
                        WhiteBearSound.get(context).play(choice)
                    }
                }
            )
            PageTurnAnimationChooser(
                selected = gestureState.pageTurnAnimation,
                level = 2,
                onSelect = { gestureState.updatePageTurnAnimation(it) }
            )
            SliderRow(
                label = stringResource(R.string.wb_ui_029),
                value = gestureState.pageTurnAnimMs.toFloat(),
                valueText = "${gestureState.pageTurnAnimMs} ms",
                range = 150f..1500f,
                steps = 26,
                level = 2,
                onChange = { gestureState.updatePageTurnAnimMs((it / 50f).roundToInt() * 50) }
            )
            Row(modifier = Modifier.padding(start = IndentStep * 2, top = 6.dp, bottom = 4.dp)) {
                WhiteBearPageTurnPreview(
                    style = gestureState.pageTurnAnimation,
                    durationMs = gestureState.pageTurnAnimMs
                )
            }
            GestureHelpText(
                stringResource(R.string.wb_ui_030),
                level = 2
            )
            SubHeader(stringResource(R.string.wb_ui_031), level = 1)
            SwitchRow(
                label = stringResource(R.string.wb_ui_032),
                icon = WbMenuIcons.Text,
                role = MenuRole.View,
                checked = gestureState.rightSwipeFontSize,
                level = 2,
                onToggle = { gestureState.updateRightSwipeFontSize(it) }
            )
            SwitchRow(
                label = stringResource(R.string.wb_ui_033),
                icon = WbMenuIcons.Brightness,
                role = MenuRole.View,
                checked = gestureState.leftSwipeBrightness,
                level = 2,
                onToggle = { gestureState.updateLeftSwipeBrightness(it) }
            )
        }
        sections += WbSection("split", R.string.wb_sec_split, Icons.Default.SwapHoriz, WhiteBearSlot.SECTION_FRAME) {
            SliderRow(
                label = stringResource(R.string.wb_ui_034),
                value = gestureState.companionFontScale,
                valueText = String.format("×%.2f", gestureState.companionFontScale),
                range = 0.5f..3.0f,
                steps = 24,
                level = 1,
                onChange = { gestureState.updateCompanionFontScale(it) }
            )
        }
        sections += WbSection("writing", R.string.wb_sec_writing, Icons.Default.Translate, WhiteBearSlot.SECTION_WORDS) {
            var rubySpace by remember { mutableStateOf(WhiteBearWritingMode.loadRubySpace(context)) }
            SwitchRow(
                label = stringResource(R.string.wb_ui_035),
                icon = WbMenuIcons.LineSpacing,
                role = MenuRole.View,
                checked = rubySpace,
                level = 1,
                onToggle = {
                    rubySpace = it
                    WhiteBearWritingMode.saveRubySpace(context, it)
                }
            )
            GestureHelpText(
                stringResource(R.string.wb_ui_036),
                level = 1
            )
        }
        sections += WbSection("maintenance", R.string.wb_sec_maintenance, Icons.Default.Restore, WhiteBearSlot.SECTION_WARNING) {
            PillActionRow(
                label = stringResource(R.string.wb_reset_colors),
                icon = WbMenuIcons.Delete,
                role = MenuRole.Delete,
                level = 1,
                opens = false,
                summary = stringResource(R.string.wb_reset_colors_summary),
                onClick = { showResetColorsDialog = true }
            )
            PillActionRow(
                label = stringResource(R.string.wb_ui_037),
                icon = WbMenuIcons.Refresh,
                role = MenuRole.View,
                level = 1,
                opens = false,
                summary = stringResource(R.string.wb_ui_038),
                onClick = { state.resetSectionOrder() }
            )
            PillActionRow(
                label = stringResource(R.string.wb_flt_reset_order),
                icon = WbMenuIcons.Refresh,
                role = MenuRole.View,
                level = 1,
                opens = false,
                summary = stringResource(R.string.wb_flt_reset_order_summary),
                onClick = { state.resetFilterLayout() }
            )
        }
        val scrollState = rememberScrollState()
        val scope = rememberCoroutineScope()
        val headerTops = remember { mutableStateMapOf<String, Float>() }
        val byId = sections.associateBy { it.id }
        val defaultOrder = listOf(
            "language", "exim", "general", "buttons", "text", "lists", "dialogs", "foundation", "switches",
            "typography", "bars", "menus", "filters", "library", "pdf", "gestures", "writing", "split", "sectionicons",
            "shape", "maintenance"
        ).mapNotNull { byId[it] }.let { known -> known + sections.filter { it !in known } }
        // A stored order is 白い熊's and is never touched — except that a section this build
        // adds takes its default place: "App language" first, the others after their neighbour.
        val stored = state.sectionOrder.mapNotNull { byId[it] }
        val ordered = if (stored.isEmpty()) defaultOrder else {
            val result = stored.toMutableList()
            defaultOrder.forEachIndexed { index, section ->
                if (section !in result) {
                    val before = defaultOrder.take(index).lastOrNull { it in result }
                    result.add(if (before == null) 0 else result.indexOf(before) + 1, section)
                }
            }
            result
        }
        // The search: the index is read once, off the main thread; a tapped hit is gone to below.
        var query by remember { mutableStateOf("") }
        var listing by remember { mutableStateOf(false) }
        val focus = LocalFocusManager.current
        val jump = remember { WbJump() }
        val searchIndex by produceState<WbSearchIndex?>(null) {
            val told = sections.map { it.id to it.title }
            value = withContext(Dispatchers.Default) { WbSearchIndex.read(context, told) }
        }
        val hits = remember(query, searchIndex, ordered.map { it.id }) {
            val place = ordered.withIndex().associate { it.value.id to it.index }
            // Headings first, then labels, then the rest; within each the order of the page.
            searchIndex?.search(query) { context.getString(it) }.orEmpty()
                .sortedWith(compareBy({ it.rank }, { place[it.section] ?: 0 }))
        }
        var viewTop by remember { mutableIntStateOf(0) }
        val margin = with(LocalDensity.current) { 96.dp.roundToPx() }
        LaunchedEffect(jump.target) {
            val target = jump.target ?: return@LaunchedEffect
            state.setSectionOpen(target.section, true)
            // A row shown only at times may not be there; the page then stops at its section.
            val seen = withTimeoutOrNull(1500) { snapshotFlow { jump.top }.filterNotNull().first() }
            if (seen == null) {
                headerTops[target.section]?.let { scrollState.animateScrollTo(it.roundToInt()) }
                jump.done(target)
                return@LaunchedEffect
            }
            // More than once: the rows just unfolded may still move while the page scrolls.
            repeat(4) {
                val by = (jump.top ?: return@LaunchedEffect) - viewTop - margin
                if (kotlin.math.abs(by) > 4) scrollState.animateScrollBy(by.toFloat())
                repeat(2) { androidx.compose.runtime.withFrameNanos { } }
            }
        }
        CompositionLocalProvider(LocalWbJump provides jump) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .onGloballyPositioned { viewTop = it.positionInRoot().y.toInt() }
                .verticalScroll(scrollState)
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
        ) {
            // The link to the app's own settings: the first, thick pill under the page title.
            Spacer(Modifier.height(6.dp))
            PillActionRow(
                label = stringResource(R.string.wb_ui_039),
                icon = Icons.Default.Settings,
                role = MenuRole.View,
                level = 0,
                main = true,
                opens = true,
                summary = stringResource(R.string.wb_ui_040),
                onClick = onOpenAppSettings
            )
            WhiteBearSearchField(
                query = query,
                onChange = { query = it; listing = true },
                onFocus = { listing = true }
            )
            if (listing && query.isNotBlank() && searchIndex != null) {
                SearchHits(hits, byId, state) { section, text ->
                    focus.clearFocus()
                    listing = false
                    jump.go(section, text)
                }
            }
            SectionIndex(
                sections = ordered,
                onJump = { id ->
                    state.setSectionOpen(id, true)
                    scope.launch {
                        // Two frames, so the rows just unfolded are measured and can be scrolled to.
                        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                        headerTops[id]?.let { top -> scrollState.animateScrollTo(top.roundToInt()) }
                    }
                },
                onReorder = { state.updateSectionOrder(it) }
            )
            WhiteBearAboutBlock(open = "about" in state.openSections, onToggle = { state.setSectionOpen("about", "about" !in state.openSections) })
            ordered.forEachIndexed { index, section ->
                key(section.id) {
                    CompositionLocalProvider(LocalWbSection provides section.id) {
                    val open = section.id in state.openSections
                    SectionHeader(
                        text = stringResource(section.title),
                        icon = section.icon,
                        iconColor = Color(state.color(section.color)),
                        first = false,
                        open = open,
                        modifier = Modifier.onGloballyPositioned { headerTops[section.id] = it.positionInParent().y }.wbFound(WB_FOUND_HEADING),
                        onToggle = { state.setSectionOpen(section.id, !open) }
                    )
                    if (open) section.content(this@Column)
                    }
                }
            }
        }
        }
    }

    if (showExim) {
        WhiteBearExportImportSheet(
            onDismiss = { showExim = false },
            onFinished = {
                showExim = false
                onBackClick()
            }
        )
    }

    pickerSlot?.let { slot ->
        WhiteBearColorPickerDialog(
            title = stringResource(slot.labelRes),
            initialArgb = pickerOriginal,
            defaultArgb = slot.defaultArgb,
            recentColors = state.recentColors,
            onPreview = { state.setColor(slot, it, persist = false) },
            onConfirm = { argb ->
                state.setColor(slot, argb)
                state.addRecentColor(argb)
                pickerSlot = null
            },
            onCancel = {
                state.setColor(slot, pickerOriginal, persist = false)
                pickerSlot = null
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.wb_ui_041)) },
            text = { Text(stringResource(R.string.wb_ui_042)) },
            confirmButton = {
                Button(colors = androidx.compose.material3.ButtonDefaults.buttonColors(contentColor = MenuRole.Delete.color()), onClick = {
                    state.resetAll()
                    showResetDialog = false
                }) { Text(stringResource(R.string.wb_ui_043)) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.wb_ui_044)) }
            }
        )
    }

    if (showLanguageDialog) {
        WhiteBearLanguageDialog(onDismiss = { showLanguageDialog = false })
    }

    if (showResetColorsDialog) {
        AlertDialog(
            onDismissRequest = { showResetColorsDialog = false },
            title = { Text(stringResource(R.string.wb_reset_colors)) },
            text = { Text(stringResource(R.string.wb_reset_colors_text)) },
            confirmButton = {
                Button(colors = androidx.compose.material3.ButtonDefaults.buttonColors(contentColor = MenuRole.Delete.color()), onClick = {
                    state.resetColors()
                    showResetColorsDialog = false
                }) { Text(stringResource(R.string.wb_ui_043)) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showResetColorsDialog = false }) { Text(stringResource(R.string.wb_ui_044)) }
            }
        )
    }

    if (showRegenerateTokenDialog) {
        AlertDialog(
            onDismissRequest = { showRegenerateTokenDialog = false },
            title = { Text(stringResource(R.string.wb_ui_045)) },
            text = {
                Text(
                    stringResource(R.string.wb_ui_005)
                )
            },
            confirmButton = {
                Button(onClick = {
                    automationToken = WhiteBearAutomation.regenerate(context)
                    showRegenerateTokenDialog = false
                    Toast.makeText(context, context.getString(R.string.wb_ui_002), Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.wb_ui_046)) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showRegenerateTokenDialog = false }) { Text(stringResource(R.string.wb_ui_044)) }
            }
        )
    }
}

// `hasAllFilesAccess` and `openAllFilesAccessSettings` live in WhiteBearAllFilesGate.kt — the
// startup gate and this settings row must never disagree about what「granted」means or about
// which Settings page actually opens on EMUI, and two copies of that is how they would.

/**
 * The 保存復元 master switch — nothing in the automation contract answers until this is on.
 *
 * **Default ON** since contract v2: a phone that has just been wiped has nothing configured on
 * it, so an app that ships closed cannot be restored. It stays a switch rather than going away
 * because closing one app off has to remain possible, and a feature that can be turned on but
 * never off is one 白い熊 cannot retreat from.
 */
@Composable
private fun AutomationSwitchRow(checked: Boolean, onToggle: (Boolean) -> Unit) {
    ExplainedRow(
        label = stringResource(R.string.wb_ui_047),
        description = stringResource(R.string.wb_ui_003),
        level = 1,
        icon = WbMenuIcons.Refresh,
        role = MenuRole.Connect,
        onClick = { onToggle(!checked) }
    ) { Switch(checked = checked, onCheckedChange = onToggle) }
}

/**
 * 「Use authorization token?」 — **default OFF**.
 *
 * Off means any sister app may drive the automation; on means a caller must also present the
 * token below. Either way the data door checks the caller's package name, its uid and its
 * signing certificate, which is what actually keeps a stranger out — see
 * `automation/AutomationCallers`.
 */
@Composable
private fun AutomationTokenSwitchRow(checked: Boolean, onToggle: (Boolean) -> Unit) {
    ExplainedRow(
        label = stringResource(R.string.wb_ui_048),
        description = stringResource(R.string.wb_ui_004),
        level = 1,
        icon = WbMenuIcons.Security,
        role = MenuRole.Contact,
        onClick = { onToggle(!checked) }
    ) { Switch(checked = checked, onCheckedChange = onToggle) }
}

/** Tap copies the whole token; Regenerate replaces it. */
@Composable
private fun AutomationTokenRow(token: String, onCopy: () -> Unit, onRegenerate: () -> Unit) {
    ExplainedRow(
        label = stringResource(R.string.wb_ui_049),
        description = stringResource(R.string.wb_ui_050),
        tag = WhiteBearAutomation.abbreviated(token),
        level = 1,
        icon = WbMenuIcons.Save,
        role = MenuRole.Share,
        onClick = onCopy
    ) { }
    PillActionRow(
        label = stringResource(R.string.wb_ui_046),
        icon = WbMenuIcons.Refresh,
        role = MenuRole.Connect,
        level = 1,
        opens = false,
        summary = stringResource(R.string.wb_regenerate_summary),
        onClick = onRegenerate
    )
}

/**
 * A settings item that carries an explanation (black-yellow-theme skill): bold accent label,
 * an optional bold-monospace tag line, the description in dim gold, and a thin dim-gold rule
 * down the item's left edge. The control sits on the right; the row is only as tall as its
 * content.
 */
@Composable
private fun ExplainedRow(
    label: String,
    description: String,
    level: Int,
    onClick: () -> Unit,
    tag: String? = null,
    icon: ImageVector = Icons.Default.Settings,
    role: MenuRole = MenuRole.View,
    control: @Composable () -> Unit
) {
    val note = whiteBearNoteColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .wbFound(label)
            .clickable(onClick = onClick)
            .padding(start = IndentStep * level, top = 2.dp, bottom = 2.dp)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(note)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            val inset = rowIconSize(MaterialTheme.typography.bodyLarge) + 10.dp
            LabelWithIcon(icon, role, MaterialTheme.typography.bodyLarge) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (tag != null) {
                Text(
                    tag,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = inset)
                )
            }
            Text(description, fontSize = 13.sp, lineHeight = 17.sp, color = note, modifier = Modifier.padding(start = inset))
        }
        Spacer(Modifier.width(10.dp))
        control()
    }
}

/** Live sample of text, icons, borders, corners and buttons — restyles as settings change. */
@Composable
private fun WhiteBearPreviewBox(
    state: WhiteBearUiState,
    level: Int = 1,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val borderWidth = state.borderWidth.dp
    var boxModifier = Modifier
        .fillMaxWidth()
        .padding(start = IndentStep * level, top = 8.dp)
        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
    if (state.borderWidth > 0f) {
        boxModifier = boxModifier.border(
            borderWidth, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium
        )
    }
    Column(modifier = boxModifier.padding(12.dp), content = content)
}

@Composable
private fun WhiteBearColorsPreview(state: WhiteBearUiState) {
    WhiteBearPreviewBox(state) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                painterResource(id = R.drawable.palette),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.wb_ui_051),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = {}) { Text(stringResource(R.string.wb_ui_052)) }
            OutlinedButton(onClick = {}) { Text(stringResource(R.string.wb_ui_053)) }
            var sampleOn by remember { mutableStateOf(true) }
            Switch(checked = sampleOn, onCheckedChange = { sampleOn = it })
            Switch(checked = !sampleOn, onCheckedChange = { sampleOn = !it })
        }
    }
}

@Composable
private fun WhiteBearTypographyPreview(state: WhiteBearUiState) {
    WhiteBearPreviewBox(state) {
        Text(
            "白い熊 書籍閲覧 — AaBb 012 あ亜",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            stringResource(R.string.wb_ui_054),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WhiteBearShapePreview(state: WhiteBearUiState) {
    WhiteBearPreviewBox(state) {
        Text(
            stringResource(R.string.wb_ui_006, state.cornerRadius.roundToInt(), state.borderWidth),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (state.borderWidth > 0f) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                thickness = state.borderWidth.dp,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/**
 * kxkb-style section header: a thin full-width hairline separating it from the previous
 * section (omitted on the first), then a 20 sp bold accent title with a 2 dp underline
 * exactly as wide as the text.
 */
@Composable
private fun SectionHeader(
    text: String,
    first: Boolean = false,
    open: Boolean = true,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color = Color.Unspecified,
    leading: (@Composable () -> Unit)? = null,
    onToggle: () -> Unit = {}
) {
    val heading = LocalWhiteBearItemColors.current.heading.orElse(MaterialTheme.colorScheme.primary)
    Column(modifier.fillMaxWidth()) {
        // The line above a section stays whether the section is folded or open.
        if (!first) {
            HorizontalDivider(
                modifier = Modifier.padding(top = if (open) 20.dp else 6.dp),
                thickness = 1.dp,
                color = whiteBearDividerColor()
            )
        }
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The icon is as tall as the heading's line: 1.25 × its text size, 18 dp at least.
            val iconSize = with(LocalDensity.current) { (20.sp * 1.25f).toDp() }.coerceAtLeast(18.dp)
            if (leading != null) {
                Box(Modifier.padding(top = if (open) 12.dp else 4.dp).size(iconSize)) { leading() }
                Spacer(Modifier.width(10.dp))
            } else if (icon != null) {
                Icon(
                    icon, contentDescription = null, tint = iconColor.orElse(heading),
                    modifier = Modifier.padding(top = if (open) 12.dp else 4.dp).size(iconSize)
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.width(IntrinsicSize.Max).padding(top = if (open) 16.dp else 8.dp, bottom = 6.dp)) {
                Text(
                    text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = heading,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(heading)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (open) "⌄" else "›",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = heading,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

/**
 * What the search found: one outlined pill per hit, full width, “Section › Item” with the icon
 * and colour of its section; text found elsewhere (another language, a description) beneath.
 */
@Composable
private fun SearchHits(
    hits: List<WbHit>,
    sections: Map<String, WbSection>,
    state: WhiteBearUiState,
    onGo: (section: String, text: String) -> Unit
) {
    val items = LocalWhiteBearItemColors.current
    val frame = items.buttonFrame.orElse(MaterialTheme.colorScheme.primary)
    val ink = items.buttonText.orElse(MaterialTheme.colorScheme.primary)
    val style = MaterialTheme.typography.bodyMedium
    val iconSize = rowIconSize(style)
    val shape = RoundedCornerShape(percent = 50)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (hits.isEmpty()) {
            Text(stringResource(R.string.wb_search_none), fontSize = 13.sp, color = whiteBearNoteColor(), modifier = Modifier.padding(start = 14.dp))
        }
        hits.forEach { hit ->
            val section = sections[hit.section] ?: return@forEach
            val item = hit.label?.let { whiteBearPlainLabel(stringResource(it)) }
            val title = stringResource(section.title)
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .border(1.25.dp, frame, shape)
                        .clickable { onGo(hit.section, item ?: WB_FOUND_HEADING) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(section.icon, contentDescription = null, tint = Color(state.color(section.color)), modifier = Modifier.size(iconSize))
                    Spacer(Modifier.width(10.dp))
                    Text(if (item == null) title else "$title \u203A $item", style = style, color = ink, modifier = Modifier.weight(1f))
                    Text("\u203A", fontSize = 20.sp, color = ink, modifier = Modifier.padding(start = 8.dp))
                }
                hit.note?.let {
                    Text(
                        it, fontSize = 13.sp, lineHeight = 17.sp, color = whiteBearNoteColor(), maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 24.dp + iconSize, end = 14.dp, top = 2.dp)
                    )
                }
            }
        }
    }
}

/** One foldable section of the page: a stable id (persisted), its heading, its rows. */
private class WbSection(
    val id: String,
    @androidx.annotation.StringRes val title: Int,
    val icon: ImageVector,
    /** One of the seven section-icon roles, by what kind of thing the section is. */
    val color: WhiteBearSlot,
    val content: @Composable ColumnScope.() -> Unit
)

/**
 * The jump index: a wrapping grid of small outlined chips, one per section. A tap unfolds the
 * section and scrolls to it; a long-press lifts the chip into a drag, and the chips reorder
 * live under the finger — the sections below follow, and the order is saved on drop.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionIndex(
    sections: List<WbSection>,
    onJump: (String) -> Unit,
    onReorder: (List<String>) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val ids = sections.map { it.id }
    val titles = sections.associate { it.id to stringResource(it.title) }
    val icons = sections.associate { it.id to it.icon }
    val uiState = WhiteBearUiState.get(LocalContext.current)
    val iconColors = sections.associate { it.id to Color(uiState.color(it.color)) }
    var order by remember(ids) { mutableStateOf(ids) }
    val latestOrder by rememberUpdatedState(order)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var dragging by remember { mutableStateOf<String?>(null) }
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        order.forEach { id ->
            key(id) {
                val lifted = dragging == id
                val shape = RoundedCornerShape(percent = 50)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .onGloballyPositioned { bounds[id] = Rect(it.positionInParent(), it.size.toSize()) }
                        .clip(shape)
                        .border(if (lifted) 3.dp else 1.25.dp, accent, shape)
                        .pointerInput(id) { detectTapGestures(onTap = { onJump(id) }) }
                        .pointerInput(id) {
                            var finger = Offset.Zero
                            detectDragGesturesAfterLongPress(
                                onDragStart = { start ->
                                    dragging = id
                                    finger = (bounds[id]?.topLeft ?: Offset.Zero) + start
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    finger += amount
                                    val over = bounds.entries.firstOrNull { it.key != id && it.value.contains(finger) }?.key
                                    if (over != null) {
                                        val current = latestOrder
                                        val to = current.indexOf(over)
                                        if (to >= 0) {
                                            order = current.toMutableList().apply {
                                                remove(id)
                                                add(to.coerceIn(0, size), id)
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    dragging = null
                                    latestOnReorder(latestOrder)
                                },
                                onDragCancel = {
                                    dragging = null
                                    latestOnReorder(latestOrder)
                                }
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    // The same glyph and the same colour as the section's heading.
                    icons[id]?.let { glyph ->
                        Icon(
                            glyph, contentDescription = null,
                            tint = iconColors[id] ?: accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        titles[id].orEmpty(),
                        fontSize = 13.sp,
                        fontWeight = if (lifted) FontWeight.Bold else FontWeight.Normal,
                        color = accent,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** kxkb-style subgroup header: 16 sp medium accent title, 1.5 dp text-wide underline. */
@Composable
private fun SubHeader(text: String, level: Int) {
    val heading = LocalWhiteBearItemColors.current.heading.orElse(MaterialTheme.colorScheme.primary)
    Column(
        Modifier
            .wbFound(text)
            .padding(start = IndentStep * level, top = 10.dp, bottom = 2.dp)
            .width(IntrinsicSize.Max)
    ) {
        Text(
            text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = heading,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(heading)
        )
    }
}

/**
 * The Export/Import entry row under the page's first heading — title, description, and
 * the last-export line for the persisted export directory (red when unset or empty).
 */
@Composable
private fun EximEntryRow(status: Pair<String, Boolean>?, onClick: () -> Unit) {
    PillActionRow(
        label = stringResource(R.string.wb_ui_055),
        icon = WbMenuIcons.Save,
        role = MenuRole.Share,
        level = 1,
        main = true,
        opens = true,
        summary = stringResource(R.string.wb_ui_056),
        onClick = onClick
    ) {
        status?.let { (message, warn) ->
            Text(
                message,
                fontSize = 13.sp,
                color = if (warn) LocalWhiteBearItemColors.current.warning.orElse(MaterialTheme.colorScheme.error) else whiteBearNoteColor(),
                modifier = Modifier.padding(start = PillTextInset, top = 3.dp)
            )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PageTurnSoundChooser(selected: Int, level: Int, onSelect: (Int) -> Unit) {
    Column(modifier = Modifier.wbFound(stringResource(R.string.wb_ui_057)).padding(start = IndentStep * level, top = 4.dp, bottom = 2.dp)) {
        Text(
            stringResource(R.string.wb_ui_057),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val labels = listOf(0 to stringResource(R.string.wb_ui_066), 1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "5")
            labels.forEach { (value, label) ->
                androidx.compose.material3.FilterChip(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
private fun PageTurnAnimationChooser(
    selected: WhiteBearPageTurnAnimation,
    level: Int,
    onSelect: (WhiteBearPageTurnAnimation) -> Unit
) {
    Column(modifier = Modifier.wbFound(stringResource(R.string.wb_ui_058)).padding(start = IndentStep * level, top = 4.dp, bottom = 2.dp)) {
        Text(
            stringResource(R.string.wb_ui_058),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WhiteBearPageTurnAnimation.entries.forEach { style ->
                androidx.compose.material3.FilterChip(
                    selected = selected == style,
                    onClick = { onSelect(style) },
                    label = { Text(stringResource(style.labelRes)) }
                )
            }
        }
    }
}

@Composable
private fun GestureHelpText(text: String, level: Int) {
    Text(
        text,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        color = whiteBearNoteColor(),
        modifier = Modifier.padding(start = IndentStep * level, top = 2.dp, bottom = 2.dp)
    )
}

@Composable
private fun ColorRow(slot: WhiteBearSlot, argb: Int, level: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .wbFound(stringResource(slot.labelRes))
            .clickable(onClick = onClick)
            .padding(start = IndentStep * level, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LabelWithIcon(Icons.Default.Palette, MenuRole.View, MaterialTheme.typography.bodyMedium, Modifier.weight(1f)) {
            Text(stringResource(slot.labelRes), style = MaterialTheme.typography.bodyMedium)
        }
        ColorSwatchBox(argb = argb, size = 26.dp)
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    level: Int,
    icon: ImageVector? = null,
    role: MenuRole = MenuRole.View,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .wbFound(label)
            .clickable { onToggle(!checked) }
            .padding(start = IndentStep * level, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LabelWithIcon(icon ?: Icons.Default.Tune, role, MaterialTheme.typography.bodyMedium, Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

/** A row's icon is as tall as its label's line: 1.25 × the text size, never under 18 dp. */
@Composable
private fun rowIconSize(style: TextStyle): androidx.compose.ui.unit.Dp =
    with(LocalDensity.current) { (style.fontSize * 1.25f).toDp() }.coerceAtLeast(18.dp)

/**
 * The icon of a row, centred on the FIRST line of its label, not on the row: it stands in a box
 * one text line tall, and the caller places that box at the top of the label ([LabelWithIcon]).
 */
@Composable
private fun RowIcon(icon: ImageVector, role: MenuRole, style: TextStyle) {
    val size = rowIconSize(style)
    val line = with(LocalDensity.current) {
        (if (style.lineHeight.isSpecified) style.lineHeight else style.fontSize * 1.25f).toDp()
    }.coerceAtLeast(size)
    Box(Modifier.height(line).width(size), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(size), tint = role.color())
    }
    Spacer(Modifier.width(10.dp))
}

/** Icon and label as one unit, top-aligned, so that a label of several lines keeps its icon on line one. */
@Composable
private fun LabelWithIcon(
    icon: ImageVector,
    role: MenuRole,
    style: TextStyle,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit
) {
    Row(modifier = modifier, verticalAlignment = Alignment.Top) {
        RowIcon(icon, role, style)
        label()
    }
}

/** Horizontal inset of a pill's label; its explanation beneath is aligned to it. */
private val PillTextInset = 18.dp

/**
 * A row that does something when tapped (black-yellow-theme skill, “every pressable row is a
 * pill”, 白い熊 2026-11-07): an outlined pill as wide as its label, never filled — 3 dp frame and bold
 * label for the main action of its section, 1.25 dp otherwise — with › when it opens
 * something, and its explanation beneath in dim gold. Only the pill is the touch target.
 */
@Composable
private fun PillActionRow(
    label: String,
    level: Int,
    opens: Boolean,
    onClick: () -> Unit,
    main: Boolean = false,
    summary: String? = null,
    icon: ImageVector? = null,
    role: MenuRole = MenuRole.View,
    searchText: String = label,
    below: @Composable () -> Unit = {}
) {
    // A destructive row lends its red to frame and label; any other row only colours its icon.
    val items = LocalWhiteBearItemColors.current
    val frame = if (role == MenuRole.Delete) role.color() else items.buttonFrame.orElse(MaterialTheme.colorScheme.primary)
    val ink = if (role == MenuRole.Delete) role.color() else items.buttonText.orElse(MaterialTheme.colorScheme.primary)
    val iconInset = rowIconSize(MaterialTheme.typography.bodyLarge) + 10.dp
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    Column(
        Modifier
            .fillMaxWidth()
            .wbFound(searchText)
            .padding(start = IndentStep * level, top = 3.dp, bottom = 3.dp)
    ) {
        // The pill hugs its label — never stretched across the line.
        Row(
            modifier = Modifier
                .clip(shape)
                .border(if (main) 3.dp else 1.25.dp, frame, shape)
                .clickable(onClick = onClick)
                .padding(start = PillTextInset, end = 16.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LabelWithIcon(icon ?: Icons.Default.Settings, role, MaterialTheme.typography.bodyLarge, Modifier.weight(1f, fill = false)) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (main) FontWeight.Bold else FontWeight.Normal,
                    color = ink
                )
            }
            if (opens) {
                Text(
                    "\u203A",
                    fontSize = 22.sp,
                    fontWeight = if (main) FontWeight.Bold else FontWeight.Normal,
                    color = ink,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }
        if (!summary.isNullOrEmpty()) {
            Text(
                summary,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = whiteBearNoteColor(),
                modifier = Modifier.padding(start = PillTextInset + iconInset, top = 3.dp)
            )
        }
        below()
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    valueText: String,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    level: Int,
    icon: ImageVector = Icons.Default.Tune,
    role: MenuRole = MenuRole.View,
    onChange: (Float) -> Unit
) {
    Column(Modifier.wbFound(label).padding(start = IndentStep * level)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LabelWithIcon(icon, role, MaterialTheme.typography.bodyMedium, Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
            }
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
                .height(32.dp)
        )
    }
}

private data class FontChoice(
    val label: String,
    val preference: AppFontPreference,
    val family: FontFamily?
)

/** Every option is rendered in its own glyphs; custom fonts come from the app's font store. */
@Composable
private fun FontChoices(
    current: AppFontPreference,
    customFonts: List<CustomFontEntity>,
    level: Int,
    onSelect: (AppFontPreference) -> Unit
) {
    val resources = LocalContext.current.resources
    val systemLabel = stringResource(R.string.wb_lang_system)
    fun labelOf(id: Int) = resources.getString(id)
    val choices = remember(customFonts, systemLabel) {
        buildList {
            add(FontChoice(labelOf(R.string.wb_lang_system), AppFontPreference.System, null))
            add(FontChoice(labelOf(R.string.wb_ui_059), AppFontPreference.Serif, FontFamily.Serif))
            add(FontChoice(labelOf(R.string.wb_ui_060), AppFontPreference.SansSerif, FontFamily.SansSerif))
            add(FontChoice(labelOf(R.string.wb_ui_061), AppFontPreference.Monospace, FontFamily.Monospace))
            customFonts
                .filterNot { it.isDeleted }
                .sortedBy { it.displayName.lowercase() }
                .forEach { font ->
                    val family = runCatching {
                        FontFamily(Font(File(font.path)))
                    }.getOrNull() ?: return@forEach
                    add(FontChoice(font.displayName, AppFontPreference.custom(font.id), family))
                }
        }
    }
    choices.forEach { choice ->
        val selected = current == choice.preference.sanitized()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(choice.preference) }
                .padding(start = IndentStep * level, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(26.dp), contentAlignment = Alignment.CenterStart) {
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = stringResource(R.string.wb_ui_062),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                choice.label,
                fontFamily = choice.family,
                fontSize = 16.sp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun AddFontRow(level: Int, viewModel: MainViewModel) {
    val pickFontLauncher = rememberFilePickerLauncher(viewModel::importFonts)
    val fontMimeTypes = remember { supportedFontMimeTypes() }
    PillActionRow(
        label = stringResource(R.string.wb_ui_063),
        icon = WbMenuIcons.Add,
        role = MenuRole.Mark,
        level = level,
        opens = true,
        summary = stringResource(R.string.wb_ui_064),
        onClick = { pickFontLauncher.launch(fontMimeTypes) }
    )
}

/** The boxed entry card injected under the Settings search bar. */
@Composable
fun WhiteBearSettingsEntryRow(onClick: () -> Unit) {
    PillActionRow(
        label = stringResource(R.string.wb_ui_007),
        icon = Icons.Default.Palette,
        role = MenuRole.View,
        level = 0,
        main = true,
        opens = true,
        summary = stringResource(R.string.wb_ui_065),
        onClick = onClick
    )
}
