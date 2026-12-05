package com.aryan.reader.whitebear

import com.aryan.reader.shared.ui.whitebear.Button
import com.aryan.reader.shared.ui.whitebear.OutlinedButton
import com.aryan.reader.shared.ui.whitebear.MenuRole
import com.aryan.reader.shared.ui.whitebear.color
import com.aryan.reader.shared.ui.whitebear.LocalWhiteBearSwitchOff
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.res.stringResource
import com.aryan.reader.R
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

/** Warning color for the unset-directory / no-export states, as in the sister forks. */

/**
 * Where one export is going, in the three steps that keep a half-written one from being mistaken
 * for a backup: [open] the file it streams into, [place] it under the name a backup really wears
 * once the archive is closed and whole, and [discard] whatever is there when it never gets that
 * far. Only [place] may leave a file behind. A backup written by hand is interrupted exactly as
 * easily as an automated one, and 白い熊 cannot tell from the directory listing which is which —
 * see [WhiteBearExport.PART_SUFFIX].
 */
private class Destination(
    val open: () -> OutputStream?,
    /** Where the finished archive ended up, for the result dialog — null if it could not be placed. */
    val place: () -> String?,
    val discard: () -> Unit
)

/**
 * 白い熊 export/import panel — same idea and flow as the sister forks: a bordered box
 * with the persisted export directory (tap to choose via SAF), the last-export line,
 * a category checklist, and the pill button row (Cancel alone on the left, Import and
 * Export grouped on the right).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhiteBearExportImportSheet(
    onDismiss: () -> Unit,
    /** Called after a successful export/import is acknowledged — closes panel AND page. */
    onFinished: () -> Unit = onDismiss
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dirName by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("" to false) }
    val checks = remember {
        mutableStateMapOf<WhiteBearExport.Cat, Boolean>().apply {
            WhiteBearExport.Cat.entries.forEach { put(it, it.defaultSelected) }
        }
    }
    var resultTitle by remember { mutableStateOf<String?>(null) }
    var resultText by remember { mutableStateOf("") }
    var offerRestart by remember { mutableStateOf(false) }
    var resultSuccess by remember { mutableStateOf(false) }

    // Import is chosen from the archive, not from the catalogue: once a file is picked it is
    // read for what it really holds, and only that is offered — everything in it ticked, and a
    // category that is not in there not shown at all, so the list can never promise a restore
    // the file cannot deliver.
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var importName by remember { mutableStateOf("") }
    val importChecks = remember { mutableStateMapOf<WhiteBearExport.Cat, Boolean>() }
    var busyText by remember { mutableStateOf<String?>(null) }
    val warnColor = com.aryan.reader.shared.ui.whitebear.LocalWhiteBearItemColors.current.warning
        .let { if (it == Color.Unspecified) MaterialTheme.colorScheme.error else it }
    // What the running job last reported, and how far through the archive it is (0..1, or
    // null while that is unknown). While [busyText] is set the panel shows these and **no
    // buttons at all** — a live 「Import」 under 「Importing…」 read as "not started yet", and a
    // second tap on it would have started a second restore over the first (白い熊, 2026-12-05).
    var busyDetail by remember { mutableStateOf<String?>(null) }
    var busyFraction by remember { mutableStateOf<Float?>(null) }
    val textReadingArchive = stringResource(R.string.whitebear_backup_reading_archive)
    val textImporting = stringResource(R.string.whitebear_backup_importing)
    val textExporting = stringResource(R.string.whitebear_backup_exporting)
    val textKeepOpen = stringResource(R.string.whitebear_backup_keep_open)

    fun selectedCats(): Set<WhiteBearExport.Cat> =
        checks.filterValues { it }.keys.toSet()

    fun failed(what: String) {
        resultTitle = context.getString(R.string.wb_bk_import)
        resultText = what
        offerRestart = false
        resultSuccess = false
    }

    suspend fun refresh() {
        val (name, st) = withContext(Dispatchers.IO) {
            WhiteBearExport.dirDisplayName(context) to WhiteBearExport.lastExportStatus(context)
        }
        dirName = name
        status = st
    }
    LaunchedEffect(Unit) { refresh() }

    val dirPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            WhiteBearExport.setDirUri(context, uri)
            scope.launch { refresh() }
        }
    }

    fun exportTo(destination: Destination) {
        val cats = selectedCats()
        if (cats.isEmpty()) {
            resultTitle = context.getString(R.string.wb_bk_export)
            resultText = context.getString(R.string.wb_bk_none_selected)
            offerRestart = false
            resultSuccess = false
            return
        }
        busyText = textExporting
        busyDetail = null
        busyFraction = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val out = destination.open() ?: error(context.getString(R.string.wb_bk_err_open_output))
                    val written = out.use { WhiteBearExport.export(context, cats, it) }
                    written to (destination.place() ?: error(context.getString(R.string.wb_bk_err_place)))
                    // Anything that stopped us short of a placed file — including failing to
                    // place it — takes the half-written archive away with it.
                }.onFailure { destination.discard() }
            }
            refresh()
            busyText = null
            resultTitle = context.getString(R.string.wb_bk_export)
            resultText = outcome.fold(
                onSuccess = { (written, where) ->
                    // A backup that had to give up on something says so here too — a partial
                    // one is only safe to keep if it is visibly partial.
                    buildString {
                        append(context.resources.getQuantityString(R.plurals.wb_bk_exported, written.categories, written.categories, where))
                        if (written.skipped.isNotEmpty()) append(" " + context.resources.getQuantityString(R.plurals.wb_bk_skipped_count, written.skipped.size, written.skipped.size))
                        if (written.skipped.isNotEmpty()) {
                            append("\n\n" + context.getString(R.string.wb_bk_skipped) + "\n")
                            append(written.skipped.take(10).joinToString("\n"))
                            if (written.skipped.size > 10) {
                                append("\n" + context.getString(R.string.wb_bk_and_more, written.skipped.size - 10))
                            }
                        }
                    }
                },
                onFailure = { context.getString(R.string.wb_bk_export_failed, it.message.orEmpty()) }
            )
            offerRestart = false
            resultSuccess = outcome.isSuccess
        }
    }

    /** The configured export directory: a `.part` beside the backups, renamed onto its name at the end. */
    fun directoryDestination(dir: DocumentFile, name: String): Destination {
        var part: DocumentFile? = null
        val shown = "${dirName ?: context.getString(R.string.wb_bk_the_export_dir)}/$name"
        return Destination(
            open = {
                WhiteBearExport.sweepStaleParts(dir)
                val created = WhiteBearExport.createPart(dir, name) ?: error(context.getString(R.string.wb_bk_err_create))
                part = created
                context.contentResolver.openOutputStream(created.uri)
            },
            place = {
                val created = part
                if (created != null && created.renameTo(name)) shown else null
            },
            discard = { runCatching { part?.delete() } }
        )
    }

    /**
     * A location 白い熊 picked by hand. The system's picker creates the file under its final name
     * before a byte is written, so keeping that name off a half-written archive means moving the
     * file aside first and moving it back once the archive is whole. A provider that will not
     * rename gets the plain write — and either way, a run that fails takes the file with it
     * instead of leaving a corpse under a backup's name.
     */
    fun chosenFileDestination(uri: Uri): Destination {
        var writing = uri
        var shown = uri.lastPathSegment?.substringAfterLast('/') ?: context.getString(R.string.wb_bk_the_chosen_file)
        return Destination(
            open = {
                // Here rather than in the picker callback: every line of this talks to the
                // provider, and the callback runs on the main thread.
                val name = DocumentFile.fromSingleUri(context, uri)?.name?.takeIf { it.isNotBlank() }
                if (name != null) {
                    shown = name
                    writing = WhiteBearExport.renameDocument(context, uri, WhiteBearExport.partName(name))
                        ?: uri
                }
                context.contentResolver.openOutputStream(writing)
            },
            place = {
                // Unmoved means it is already under the name 白い熊 chose, and there is nothing
                // to put back.
                if (writing == uri) shown
                else WhiteBearExport.renameDocument(context, writing, shown)?.let { shown }
            },
            discard = { WhiteBearExport.deleteDocument(context, writing) }
        )
    }

    val exportSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) exportTo(chosenFileDestination(uri)) }

    fun openImport(uri: Uri) = context.contentResolver.openInputStream(uri)
        ?: error(context.getString(R.string.wb_bk_err_read))

    /** Step one: find out what the picked archive holds, and offer exactly that. */
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busyText = textReadingArchive
            busyDetail = null
            busyFraction = null
            scope.launch {
                val found = withContext(Dispatchers.IO) {
                    runCatching { WhiteBearExport.categoriesIn { openImport(uri) } }
                }
                busyText = null
                found.fold(
                    onSuccess = { cats ->
                        if (cats.isEmpty()) {
                            failed(context.getString(R.string.wb_bk_nothing_in_file))
                        } else {
                            importUri = uri
                            importName = uri.lastPathSegment?.substringAfterLast('/') ?: context.getString(R.string.wb_bk_the_chosen_file)
                            importChecks.clear()
                            cats.forEach { importChecks[it] = true }
                        }
                    },
                    onFailure = { failed(context.getString(R.string.wb_bk_err_read_that, it.message.orEmpty())) }
                )
            }
        }
    }

    /** Step two: restore what is still ticked of it. */
    fun onImport() {
        val uri = importUri ?: return
        val cats = importChecks.filterValues { it }.keys.toSet()
        if (cats.isEmpty()) {
            failed(context.getString(R.string.wb_bk_none_selected))
            return
        }
        busyText = textImporting
        busyDetail = null
        busyFraction = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    // The archive's size, so the bar has something to run against; 0 when the
                    // provider cannot say, and the bar then stays indeterminate.
                    val total = runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
                    }.getOrNull()?.takeIf { it > 0L } ?: 0L
                    WhiteBearExport.import(
                        context, { openImport(uri) }, cats,
                        onProgress = { step ->
                            val what = localizedStep(context, step.text)
                            busyDetail = if (step.bytesTotal > 0L) {
                                "$what — ${WhiteBearExport.humanSize(step.bytes)} / " +
                                    WhiteBearExport.humanSize(step.bytesTotal)
                            } else what
                            busyFraction = if (step.bytesTotal > 0L) {
                                (step.bytes.toFloat() / step.bytesTotal).coerceIn(0f, 1f)
                            } else null
                        },
                        totalBytes = total
                    )
                }
            }
            busyText = null
            importUri = null
            resultTitle = context.getString(R.string.wb_bk_import)
            resultText = outcome.fold(
                onSuccess = { localizedImportSummary(context, it) + "\n\n" + context.getString(R.string.wb_bk_restart_note) },
                onFailure = { context.getString(R.string.wb_bk_import_failed, it.message.orEmpty()) }
            )
            offerRestart = outcome.isSuccess
            resultSuccess = outcome.isSuccess
        }
    }

    fun onExport() {
        val dir = WhiteBearExport.exportDir(context)
        val name = WhiteBearExport.exportFileName()
        if (dir != null) exportTo(directoryDestination(dir, name)) else exportSaver.launch(name)
    }

    ModalBottomSheet(
        onDismissRequest = { if (busyText == null) onDismiss() },
        // Open at full height straight away — the panel is taller than the half-expanded
        // stop, which would otherwise cut it off until a second upward swipe.
        // …and not swiped away mid-job: the job lives in this panel's scope, so closing the
        // panel would cut a restore off half-applied.
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { busyText == null }
        ),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .verticalScroll(rememberScrollState())
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 20.dp)
        ) {
            Text(
                stringResource(R.string.wb_bk_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)
            )
            Text(
                stringResource(R.string.wb_bk_intro),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Persisted export directory — a bordered, clearly-tappable box, warn-red when unset.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                    .clickable { dirPicker.launch(WhiteBearExport.dirUri(context)) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    stringResource(R.string.wb_bk_dir_label),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    dirName ?: stringResource(R.string.wb_bk_dir_unset),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (dirName == null) warnColor else MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                status.first,
                fontSize = 14.sp,
                color = if (status.second) warnColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
            )

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))

            when {
                busyText != null -> Column(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                    Text(
                        busyText.orEmpty(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val fraction = busyFraction
                    val barModifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(6.dp)
                    if (fraction != null) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { fraction },
                            modifier = barModifier,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        )
                    } else {
                        androidx.compose.material3.LinearProgressIndicator(
                            modifier = barModifier,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        )
                    }
                    busyDetail?.let {
                        Text(
                            it,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                    Text(
                        textKeepOpen,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                // Importing: the archive's own contents, all taken unless unticked.
                importUri != null -> {
                    Text(
                        stringResource(R.string.wb_bk_from, importName),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                    )
                    CheckRow(
                        label = stringResource(R.string.wb_bk_select_all),
                        checked = importChecks.values.all { it },
                        bold = true,
                        onToggle = { value ->
                            importChecks.keys.toList().forEach { importChecks[it] = value }
                        }
                    )
                    val present = WhiteBearExport.Cat.entries.filter { importChecks.containsKey(it) }
                    present.forEach { cat ->
                        CheckRow(
                            label = catLabel(cat), icon = catIcon(cat), role = catRole(cat),
                            checked = importChecks[cat] == true,
                            // Indented only under a parent the archive also holds — an orphan
                            // sub-option stands on its own.
                            indent = if (present.any { it.id == cat.parentId }) 28.dp else 0.dp,
                            onToggle = { importChecks[cat] = it }
                        )
                    }
                }

                else -> {
                    CheckRow(
                        label = stringResource(R.string.wb_bk_select_all),
                        checked = checks.values.all { it },
                        bold = true,
                        onToggle = { value -> WhiteBearExport.Cat.entries.forEach { checks[it] = value } }
                    )
                    // Top-level categories, each followed by its indented sub-options; toggling
                    // a parent carries its children with it, and each child stays selectable
                    // alone.
                    WhiteBearExport.Cat.entries.filter { it.parentId == null }.forEach { cat ->
                        CheckRow(
                            label = catLabel(cat), icon = catIcon(cat), role = catRole(cat),
                            checked = checks[cat] == true,
                            onToggle = { value ->
                                checks[cat] = value
                                cat.children.forEach { checks[it] = value }
                            }
                        )
                        cat.children.forEach { child ->
                            CheckRow(
                                label = catLabel(child), icon = catIcon(child), role = catRole(child),
                                checked = checks[child] == true,
                                indent = 28.dp,
                                onToggle = { checks[child] = it }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                modifier = Modifier.padding(top = 8.dp)
            )

            // ArcaneChat-style dialog button row: round pills, Cancel alone on the left,
            // the Import / Export actions grouped on the right.
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (busyText != null) {
                    // Nothing to press while a job runs — see [busyDetail].
                } else if (importUri != null) {
                    PillButton(stringResource(R.string.wb_bk_back)) { importUri = null }
                    Spacer(Modifier.weight(1f))
                    PillButton(stringResource(R.string.wb_bk_import), main = true) { onImport() }
                } else {
                    PillButton(stringResource(R.string.action_cancel)) { onDismiss() }
                    Spacer(Modifier.weight(1f))
                    PillButton(stringResource(R.string.wb_bk_import_open), opens = true) {
                        importPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    }
                    Spacer(Modifier.width(8.dp))
                    PillButton(stringResource(R.string.wb_bk_export), main = true) { onExport() }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    resultTitle?.let { title ->
        // Acknowledging a successful export/import closes the whole chain: this info
        // dialog, the Export/Import panel underneath, and the UI settings page.
        fun acknowledge() {
            resultTitle = null
            if (resultSuccess) onFinished()
        }
        AlertDialog(
            onDismissRequest = { acknowledge() },
            title = { Text(title) },
            text = { Text(resultText) },
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(28.dp)),
            confirmButton = {
                if (offerRestart) {
                    Button(onClick = { restartApp(context) }) { Text(stringResource(R.string.wb_bk_restart_now)) }
                } else {
                    Button(onClick = { acknowledge() }) { Text(stringResource(android.R.string.ok)) }
                }
            },
            dismissButton = if (offerRestart) {
                { OutlinedButton(onClick = { acknowledge() }) { Text(stringResource(R.string.wb_bk_later)) } }
            } else null
        )
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    bold: Boolean = false,
    indent: Dp = 0.dp,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    role: MenuRole = MenuRole.View,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(start = indent),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // A selection mark, not a switch: it says which entries of the list are chosen.
        Checkbox(
            checked = checked,
            onCheckedChange = onToggle,
            colors = androidx.compose.material3.CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.primary,
                uncheckedColor = com.aryan.reader.shared.ui.whitebear.whiteBearSwitchOffColor(),
                checkmarkColor = MaterialTheme.colorScheme.background
            )
        )
        // One icon column for every row, coloured by what the category holds.
        Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterStart) {
            if (icon != null) {
                androidx.compose.material3.Icon(
                    icon, contentDescription = null, tint = role.color(),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun catLabel(cat: WhiteBearExport.Cat): String = stringResource(catLabelRes(cat))

private fun catLabelRes(cat: WhiteBearExport.Cat): Int = when (cat) {
    WhiteBearExport.Cat.WB_UI -> R.string.wb_bk_cat_wb_ui
    WhiteBearExport.Cat.WB_GESTURES -> R.string.wb_bk_cat_wb_gestures
    WhiteBearExport.Cat.WB_LIBRARY -> R.string.wb_bk_cat_wb_library
    WhiteBearExport.Cat.WB_WRITING -> R.string.wb_bk_cat_wb_writing
    WhiteBearExport.Cat.APP_SETTINGS -> R.string.wb_bk_cat_app_settings
    WhiteBearExport.Cat.READER_SETTINGS -> R.string.wb_bk_cat_reader_settings
    WhiteBearExport.Cat.LIBRARY -> R.string.wb_bk_cat_library
    WhiteBearExport.Cat.LIBRARY_SHELVES -> R.string.wb_bk_cat_shelves
    WhiteBearExport.Cat.LIBRARY_ANNOTATIONS -> R.string.wb_bk_cat_annotations
    WhiteBearExport.Cat.LIBRARY_FONTS -> R.string.wb_bk_cat_fonts
    WhiteBearExport.Cat.LIBRARY_COVERS -> R.string.wb_bk_cat_covers
}

private fun catIcon(cat: WhiteBearExport.Cat): androidx.compose.ui.graphics.vector.ImageVector = when (cat) {
    WhiteBearExport.Cat.WB_UI -> Icons.Default.Palette
    WhiteBearExport.Cat.WB_GESTURES -> Icons.Default.TouchApp
    WhiteBearExport.Cat.WB_LIBRARY -> Icons.AutoMirrored.Filled.LibraryBooks
    WhiteBearExport.Cat.WB_WRITING -> Icons.Default.TextFields
    WhiteBearExport.Cat.APP_SETTINGS -> Icons.Default.Settings
    WhiteBearExport.Cat.READER_SETTINGS -> Icons.Default.Tune
    WhiteBearExport.Cat.LIBRARY -> Icons.AutoMirrored.Filled.MenuBook
    WhiteBearExport.Cat.LIBRARY_SHELVES -> Icons.Default.Tag
    WhiteBearExport.Cat.LIBRARY_ANNOTATIONS -> Icons.Default.Edit
    WhiteBearExport.Cat.LIBRARY_FONTS -> Icons.Default.Fonts
    WhiteBearExport.Cat.LIBRARY_COVERS -> Icons.Default.Book
}

/** Settings in the accent, the library's own data blue, what is written by hand light blue. */
private fun catRole(cat: WhiteBearExport.Cat): MenuRole = when (cat) {
    WhiteBearExport.Cat.LIBRARY, WhiteBearExport.Cat.LIBRARY_SHELVES,
    WhiteBearExport.Cat.LIBRARY_COVERS -> MenuRole.Mark
    WhiteBearExport.Cat.LIBRARY_ANNOTATIONS, WhiteBearExport.Cat.LIBRARY_FONTS,
    WhiteBearExport.Cat.WB_WRITING -> MenuRole.Contact
    else -> MenuRole.View
}

/** The short name of a category as the core reports it → the same name in the app's language. */
private fun localizedShort(context: Context, english: String): String? =
    WhiteBearExport.Cat.entries.firstOrNull { it.shortLabel == english }
        ?.let { context.getString(catLabelRes(it)).substringBefore(" —").substringBefore(" — ") }

/** “Book covers (2,527 表紙)” → the category in the app's language, the count kept. */
private fun localizedStep(context: Context, text: String): String {
    val name = text.substringBeforeLast(" (", text)
    val local = localizedShort(context, name) ?: return text
    return local + text.removePrefix(name)
}

/** The core's import summary — one “Category: n” line each — in the app's language. */
private fun localizedImportSummary(context: Context, summary: String): String =
    if (summary == "Nothing imported.") context.getString(R.string.wb_bk_nothing_imported)
    else summary.lines().joinToString("\n") { line ->
        val name = line.substringBeforeLast(": ", line)
        localizedShort(context, name)?.let { it + line.removePrefix(name) } ?: line
    }

/** The black-yellow pill: thick frame and bold for the panel's main action, thin otherwise. */
@Composable
private fun PillButton(label: String, main: Boolean = false, opens: Boolean = false, onClick: () -> Unit) {
    val padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 10.dp)
    // › on a pill that opens something (the file picker), none on one that acts in place.
    val text = if (opens) "$label  ›" else label
    if (main) {
        Button(onClick = onClick, contentPadding = padding) { Text(text) }
    } else {
        OutlinedButton(onClick = onClick, contentPadding = padding) { Text(text) }
    }
}

/** Relaunch the app so freshly imported prefs are re-read by every settings singleton. */
private fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
