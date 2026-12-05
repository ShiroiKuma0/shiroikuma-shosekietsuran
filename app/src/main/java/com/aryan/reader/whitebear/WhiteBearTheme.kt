package com.aryan.reader.whitebear

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.aryan.reader.shared.ui.whitebear.LocalWhiteBearMenuColors
import com.aryan.reader.shared.ui.whitebear.LocalWhiteBearNote
import com.aryan.reader.shared.ui.whitebear.WhiteBearMenuColors
import com.aryan.reader.shared.ui.whitebear.LocalWhiteBearSwitchOff
import com.aryan.reader.shared.ui.whitebear.LocalWhiteBearItemColors
import com.aryan.reader.shared.ui.whitebear.WhiteBearItemColors

/** Border thickness for fork-drawn chrome rules (e.g. the top-bar underline). 0 = none. */
val LocalWhiteBearBorderWidth = compositionLocalOf<Dp> { 0.dp }

/**
 * Wraps the app content and, when enabled, overrides the Material theme with the
 * 白い熊 black-yellow scheme built from [WhiteBearUiState]. Sits inside AppTheme so the
 * app-wide font family chosen upstream stays in effect.
 */
@Composable
fun WhiteBearTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val state = remember { WhiteBearUiState.get(context) }

    if (!state.enabled) {
        CompositionLocalProvider(LocalWhiteBearBorderWidth provides 0.dp, content = content)
        return
    }

    fun role(slot: WhiteBearSlot) = Color(state.color(slot))
    val fontScale = state.fontScale
    val fontWeight = state.fontWeight
    val cornerRadius = state.cornerRadius
    val borderWidth = state.borderWidth

    val base = MaterialTheme.colorScheme
    // Upstream's screens read Material's colour scheme, so each slot of the scheme is fed from
    // the role of the item that slot draws; two items that share a slot upstream share a role.
    val roles = WhiteBearSlot.entries.map { state.color(it) }
    val scheme = remember(base, roles) { whiteBearColorScheme(base, ::role) }

    val baseTypography = MaterialTheme.typography
    val typography = remember(baseTypography, fontScale, fontWeight) {
        baseTypography.withWhiteBearText(fontScale, fontWeight)
    }

    val shapes = remember(cornerRadius) { whiteBearShapes(cornerRadius) }

    CompositionLocalProvider(
        LocalWhiteBearBorderWidth provides borderWidth.dp,
        LocalWhiteBearNote provides Color(state.color(WhiteBearSlot.NOTE)),
        LocalWhiteBearSwitchOff provides Color(state.color(WhiteBearSlot.SWITCH_OFF)),
        LocalWhiteBearMenuColors provides WhiteBearMenuColors(
            connect = role(WhiteBearSlot.MENU_CONNECT),
            mark = role(WhiteBearSlot.MENU_MARK),
            contact = role(WhiteBearSlot.MENU_CONTACT),
            share = role(WhiteBearSlot.MENU_SHARE),
            block = role(WhiteBearSlot.MENU_BLOCK),
            delete = role(WhiteBearSlot.MENU_DELETE)
        ),
        LocalWhiteBearItemColors provides WhiteBearItemColors(
            buttonFrame = role(WhiteBearSlot.BUTTON_FRAME),
            buttonText = role(WhiteBearSlot.BUTTON_TEXT),
            switchOn = role(WhiteBearSlot.SWITCH_ON),
            menuGround = role(WhiteBearSlot.MENU_GROUND),
            menuLabel = role(WhiteBearSlot.MENU_LABEL),
            menuFrame = role(WhiteBearSlot.MENU_FRAME),
            divider = role(WhiteBearSlot.DIVIDER),
            heading = role(WhiteBearSlot.HEADING),
            dialogFrame = role(WhiteBearSlot.DIALOG_FRAME),
            sheetFrame = role(WhiteBearSlot.SHEET_FRAME),
            warning = role(WhiteBearSlot.WARNING),
        ),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

/** Dim gold of explanations and their left rule — the settable [WhiteBearSlot.NOTE] role. */
@Composable
fun whiteBearNoteColor(): Color = com.aryan.reader.shared.ui.whitebear.whiteBearNoteInk()

private fun whiteBearColorScheme(base: ColorScheme, role: (WhiteBearSlot) -> Color): ColorScheme {
    val background = role(WhiteBearSlot.BACKGROUND)
    val accent = role(WhiteBearSlot.ACCENT)
    val text = role(WhiteBearSlot.TEXT)
    // What stands on a filled accent area reads against it; derived, never a constant.
    val onAccent = if (accent.luminance() > 0.5f) background else text
    val selectionGround = role(WhiteBearSlot.SELECTION_GROUND)
    val selectionText = role(WhiteBearSlot.SELECTION_TEXT)
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = selectionGround,
        onPrimaryContainer = selectionText,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = selectionGround,
        onSecondaryContainer = selectionText,
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = selectionGround,
        onTertiaryContainer = selectionText,
        background = background,
        onBackground = text,
        // Bars and the screens under them.
        surface = role(WhiteBearSlot.BAR_GROUND),
        onSurface = text,
        surfaceVariant = role(WhiteBearSlot.FIELD_GROUND),
        onSurfaceVariant = role(WhiteBearSlot.TEXT_SECONDARY),
        // Transparent tint: Material3 tonal elevation must not tint bars/cards toward the
        // yellow accent (that produced an olive cast over the black surfaces).
        surfaceTint = Color.Transparent,
        inverseSurface = text,
        inverseOnSurface = background,
        inversePrimary = background,
        outline = role(WhiteBearSlot.BORDER),
        outlineVariant = role(WhiteBearSlot.DIVIDER),
        scrim = background,
        error = role(WhiteBearSlot.MENU_DELETE),
        surfaceBright = role(WhiteBearSlot.FIELD_GROUND),
        surfaceDim = background,
        surfaceContainerLowest = background,
        // Lists, sheets and cards.
        surfaceContainerLow = role(WhiteBearSlot.SURFACE),
        // Menus and the navigation drawer.
        surfaceContainer = role(WhiteBearSlot.MENU_GROUND),
        // Dialogs.
        surfaceContainerHigh = role(WhiteBearSlot.SURFACE_HIGH),
        // Text fields and chips.
        surfaceContainerHighest = role(WhiteBearSlot.FIELD_GROUND)
    )
}

private fun Typography.withWhiteBearText(scale: Float, weight: Int): Typography {
    if (scale == 1.0f && weight == 0) return this
    val weightOverride = if (weight in 100..900) FontWeight(weight) else null
    fun TextStyle.adjust(): TextStyle = copy(
        fontSize = fontSize.scaled(scale),
        lineHeight = lineHeight.scaled(scale),
        fontWeight = weightOverride ?: fontWeight
    )
    return copy(
        displayLarge = displayLarge.adjust(),
        displayMedium = displayMedium.adjust(),
        displaySmall = displaySmall.adjust(),
        headlineLarge = headlineLarge.adjust(),
        headlineMedium = headlineMedium.adjust(),
        headlineSmall = headlineSmall.adjust(),
        titleLarge = titleLarge.adjust(),
        titleMedium = titleMedium.adjust(),
        titleSmall = titleSmall.adjust(),
        bodyLarge = bodyLarge.adjust(),
        bodyMedium = bodyMedium.adjust(),
        bodySmall = bodySmall.adjust(),
        labelLarge = labelLarge.adjust(),
        labelMedium = labelMedium.adjust(),
        labelSmall = labelSmall.adjust()
    )
}

private fun TextUnit.scaled(scale: Float): TextUnit =
    if (this == TextUnit.Unspecified || scale == 1.0f) this else this * scale

/** Scales all M3 shape sizes from the "medium" radius; 12dp reproduces the M3 defaults. */
private fun whiteBearShapes(mediumRadiusDp: Float): Shapes {
    val r = mediumRadiusDp.coerceAtLeast(0f)
    return Shapes(
        extraSmall = RoundedCornerShape((r / 3f).dp),
        small = RoundedCornerShape((r * 2f / 3f).dp),
        medium = RoundedCornerShape(r.dp),
        large = RoundedCornerShape((r * 4f / 3f).dp),
        extraLarge = RoundedCornerShape((r * 7f / 3f).dp)
    )
}
