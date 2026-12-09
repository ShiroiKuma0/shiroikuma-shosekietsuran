/*
 * 白い熊 書籍閲覧 — the theme's dialog: Material's AlertDialog with the dialog-frame role drawn
 * around it, and its two button slots told apart so that the confirming button is the thick
 * pill and the dismissing one the thin pill, whatever kind of button the caller wrote.
 */
package com.aryan.reader.shared.ui.whitebear

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** Which button slot of a dialog a pill is drawn in; null outside a dialog. */
enum class WhiteBearDialogSlot { Confirm, Dismiss }

val LocalWhiteBearDialogSlot = compositionLocalOf<WhiteBearDialogSlot?> { null }

/** True inside a dialog whose confirmation deletes, removes or resets something. */
val LocalWhiteBearDestructive = compositionLocalOf { false }

/** The frame of a floating panel drawn in a plain dialog window: the dialog-frame role. */
@Composable
fun Modifier.whiteBearDialogFrame(shape: Shape): Modifier =
    border(DIALOG_FRAME, LocalWhiteBearItemColors.current.dialogFrame.orElse(MaterialTheme.colorScheme.outline), shape)

/** Material's bottom sheet with the sheet-frame role drawn around it. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: androidx.compose.material3.SheetState = androidx.compose.material3.rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = androidx.compose.material3.BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = androidx.compose.material3.BottomSheetDefaults.ExpandedShape,
    containerColor: Color = androidx.compose.material3.BottomSheetDefaults.ContainerColor,
    contentColor: Color = androidx.compose.material3.contentColorFor(containerColor),
    scrimColor: Color = androidx.compose.material3.BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> androidx.compose.foundation.layout.WindowInsets = { androidx.compose.material3.BottomSheetDefaults.windowInsets },
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val frame = LocalWhiteBearItemColors.current.sheetFrame.orElse(MaterialTheme.colorScheme.outline)
    // The frame is drawn by the sheet's own content, not by `modifier`: Material applies the
    // caller's modifier before it slides the sheet into place, so a border there stayed at the
    // sheet's starting position (top of the screen) instead of following the sheet.
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        scrimColor = scrimColor,
        dragHandle = null,
        contentWindowInsets = contentWindowInsets,
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier
                .fillMaxWidth()
                .border(DIALOG_FRAME, frame, shape),
        ) {
            if (dragHandle != null) {
                androidx.compose.foundation.layout.Box(
                    Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally),
                ) { dragHandle() }
            }
            content()
        }
    }
}

private val DIALOG_FRAME = 2.dp

@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
    destructive: Boolean = false,
) {
    val frame = LocalWhiteBearItemColors.current.dialogFrame.orElse(MaterialTheme.colorScheme.outline)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            CompositionLocalProvider(
                LocalWhiteBearDialogSlot provides WhiteBearDialogSlot.Confirm,
                LocalWhiteBearDestructive provides destructive,
                content = confirmButton
            )
        },
        modifier = modifier.border(DIALOG_FRAME, frame, shape),
        dismissButton = dismissButton?.let { button ->
            { CompositionLocalProvider(LocalWhiteBearDialogSlot provides WhiteBearDialogSlot.Dismiss, content = button) }
        },
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties,
    )
}
