/*
 * 白い熊 書籍閲覧 — two parts of the UI page that every 白い熊 app has in the same form:
 * the “App language” dialog and the “About this app” block.
 */
package com.aryan.reader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.os.LocaleListCompat
import com.aryan.reader.shared.ui.whitebear.LocalWhiteBearItemColors
import com.aryan.reader.shared.ui.whitebear.MenuRole
import com.aryan.reader.shared.ui.whitebear.OutlinedButton
import com.aryan.reader.shared.ui.whitebear.color
import com.aryan.reader.shared.ui.whitebear.orElse
import com.aryan.reader.shared.ui.whitebear.whiteBearDividerColor
import com.aryan.reader.shared.ui.whitebear.whiteBearNoteInk
import com.aryan.reader.shared.ui.whitebear.whiteBearSwitchOffColor
import com.aryan.reader.whitebear.WhiteBearUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------------------------------
// App language
// ------------------------------------------------------------------------------------------

/** One language of the picker: the declared tag, and what is shown for it. */
internal class WhiteBearLanguage(val tag: String) {
    private val declared: Locale = Locale.forLanguageTag(tag)

    /** The main country of a language declared without one, so a row never lacks its flag. */
    val country: String = declared.country.ifEmpty { LIKELY_COUNTRY[declared.language].orEmpty() }
    private val shown: Locale = if (country.isEmpty()) declared else Locale(declared.language, country)

    /** The language in its own language. */
    val name: String = shown.getDisplayLanguage(shown).replaceFirstChar { it.titlecase(shown) }
    val countryName: String = shown.getDisplayCountry(shown)
    val shownTag: String = shown.toLanguageTag()
    val flag: Int = FLAGS[country.lowercase()] ?: R.drawable.sk_flag_globe

    companion object {
        private val LIKELY_COUNTRY = mapOf(
            "en" to "US", "ja" to "JP", "ar" to "SA", "de" to "DE", "nl" to "NL", "tr" to "TR",
            "fr" to "FR", "ru" to "RU", "uk" to "UA", "be" to "BY", "es" to "ES", "pt" to "PT",
            "it" to "IT", "pl" to "PL", "id" to "ID", "vi" to "VN", "ko" to "KR", "hi" to "IN",
            "zh" to "CN", "et" to "EE",
        )

        // By resource id, so the resource shrinker keeps them.
        private val FLAGS = mapOf(
            "us" to R.drawable.sk_flag_us, "jp" to R.drawable.sk_flag_jp, "sa" to R.drawable.sk_flag_sa,
            "de" to R.drawable.sk_flag_de, "nl" to R.drawable.sk_flag_nl, "tr" to R.drawable.sk_flag_tr,
            "fr" to R.drawable.sk_flag_fr, "ru" to R.drawable.sk_flag_ru, "ua" to R.drawable.sk_flag_ua,
            "by" to R.drawable.sk_flag_by, "es" to R.drawable.sk_flag_es, "br" to R.drawable.sk_flag_br,
            "it" to R.drawable.sk_flag_it, "pl" to R.drawable.sk_flag_pl, "id" to R.drawable.sk_flag_id,
            "vn" to R.drawable.sk_flag_vn, "kr" to R.drawable.sk_flag_kr, "in" to R.drawable.sk_flag_in,
            "cn" to R.drawable.sk_flag_cn, "ee" to R.drawable.sk_flag_ee,
        )

        /** The languages the app declares — read from the declaration, so the two cannot drift. */
        fun declared(context: Context): List<WhiteBearLanguage> {
            val tags = mutableListOf<String>()
            runCatching {
                val parser = context.resources.getXml(R.xml.locales_config)
                while (parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "locale") {
                        parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
                            ?.let { tags += it }
                    }
                }
            }
            return tags.distinct().map { WhiteBearLanguage(it) }
        }

        /**
         * The stored choice put in force again. EMUI does not keep the system's per-app locale
         * across a sideload update, so the app's own copy is the one that counts; done in
         * `Application.onCreate`, no screen flashes in the wrong language.
         */
        fun reassert(context: Context) {
            val stored = WhiteBearUiState.get(context).appLanguage
            val current = AppCompatDelegate.getApplicationLocales()
            if (stored.isEmpty()) {
                // A choice made with upstream's picker before this build: adopt it.
                if (!current.isEmpty) current.get(0)?.toLanguageTag()?.let {
                    WhiteBearUiState.get(context).updateAppLanguage(it)
                }
                return
            }
            if (current.isEmpty || current.get(0)?.toLanguageTag() != stored) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(stored))
            }
        }

        fun apply(context: Context, tag: String) {
            WhiteBearUiState.get(context).updateAppLanguage(tag)
            AppCompatDelegate.setApplicationLocales(
                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
            )
            context.findActivity()?.recreate()
        }
    }
}

/** “日本語”, “English”, … or “System default” for the empty tag. */
@Composable
fun whiteBearLanguageName(tag: String): String =
    if (tag.isEmpty()) stringResource(R.string.wb_lang_system) else remember(tag) { WhiteBearLanguage(tag).name }

/**
 * The language picker: 日本語 and English as two pills on top, which never scroll; under them
 * one framed box that scrolls, with “System default” first and the other languages by name.
 */
@Composable
fun WhiteBearLanguageDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = WhiteBearUiState.get(context).appLanguage
    val all = remember { WhiteBearLanguage.declared(context) }
    fun isCurrent(language: WhiteBearLanguage) =
        current.isNotEmpty() && (language.tag == current || language.shownTag == current)
    val pinned = listOfNotNull(
        all.firstOrNull { Locale.forLanguageTag(it.tag).language == "ja" },
        all.firstOrNull { Locale.forLanguageTag(it.tag).language == "en" },
    )
    // A language chosen earlier that is no longer declared stays in force and is shown.
    val extra = if (current.isNotEmpty() && all.none { isCurrent(it) }) listOf(WhiteBearLanguage(current)) else emptyList()
    val rest = ((all - pinned.toSet()) + extra).sortedBy { it.name.lowercase() }
    val frame = LocalWhiteBearItemColors.current.dialogFrame.orElse(MaterialTheme.colorScheme.outline)
    val choose: (String) -> Unit = { tag ->
        onDismiss()
        WhiteBearLanguage.apply(context, tag)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(2.dp, frame, MaterialTheme.shapes.extraLarge),
        icon = { Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(stringResource(R.string.wb_sec_language)) },
        text = {
            Column {
                pinned.forEach { language ->
                    LanguageRow(language, isCurrent(language), pill = true) { choose(language.tag) }
                    Spacer(Modifier.height(6.dp))
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .border(1.25.dp, frame, RoundedCornerShape(14.dp))
                        .padding(vertical = 4.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    val systemCurrent = current.isEmpty()
                    LanguageRow(null, systemCurrent, pill = systemCurrent) { choose("") }
                    rest.forEachIndexed { index, language ->
                        val selected = isCurrent(language)
                        val previousSelected = if (index == 0) systemCurrent else isCurrent(rest[index - 1])
                        // A hairline between rows, but none against the thick pill of the current one.
                        if (!selected && !previousSelected) {
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(1.dp)
                                    .background(whiteBearDividerColor())
                            )
                        }
                        LanguageRow(language, selected, pill = selected) { choose(language.tag) }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/** Selection mark, flag, name in its own language over its country, tag at the right. */
@Composable
private fun LanguageRow(language: WhiteBearLanguage?, selected: Boolean, pill: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val dim = whiteBearNoteInk()
    val shape = RoundedCornerShape(50)
    var modifier = Modifier.fillMaxWidth().padding(horizontal = if (language == null || !pill) 4.dp else 0.dp)
    if (pill || selected) {
        modifier = modifier.clip(shape).border(if (selected) 3.dp else 1.25.dp, accent, shape)
    }
    Row(
        modifier = modifier.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The radio mark: accent with a dot on the current one, the dim switch-off yellow otherwise.
        val mark = if (selected) accent else whiteBearSwitchOffColor()
        Box(Modifier.size(18.dp).border(2.dp, mark, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(8.dp).background(mark, CircleShape))
        }
        Spacer(Modifier.width(10.dp))
        Image(
            painterResource(language?.flag ?: R.drawable.sk_flag_globe),
            contentDescription = null,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                language?.name ?: stringResource(R.string.wb_lang_system),
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = accent
            )
            if (language != null && language.countryName.isNotEmpty()) {
                Text(language.countryName, fontSize = 12.sp, color = dim)
            }
        }
        if (language != null) {
            Text(language.shownTag, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = dim)
        }
    }
}

// ------------------------------------------------------------------------------------------
// About this app
// ------------------------------------------------------------------------------------------

private const val SOURCE_URL = "https://github.com/ShiroiKuma0/shiroikuma-shosekietsuran"

/**
 * What the app is, in one folding block under the chip index: headed by the app's own launcher
 * icon in its own colours, a table read from the installed package, and a link to the source.
 * It is not a section: no chip, no place in the order.
 */
@Composable
fun WhiteBearAboutBlock(open: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val heading = LocalWhiteBearItemColors.current.heading.orElse(MaterialTheme.colorScheme.primary)
    val dim = whiteBearNoteInk()
    val info = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    }
    val label = remember { context.applicationInfo.loadLabel(context.packageManager).toString() }
    val iconSize = with(LocalDensity.current) { (20.sp * 1.25f).toDp() }.coerceAtLeast(18.dp)
    val icon = remember {
        runCatching { context.packageManager.getApplicationIcon(context.packageName).toBitmap(128, 128).asImageBitmap() }
            .getOrNull()
    }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(whiteBearDividerColor()))
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Image(icon, contentDescription = null, modifier = Modifier.size(iconSize))
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.width(IntrinsicSize.Max).padding(top = 8.dp, bottom = 6.dp)) {
                Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = heading, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(heading))
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (open) "⌄" else "›", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = heading,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        if (!open) return@Column
        val stamp = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT) }
        val startedAt = remember {
            System.currentTimeMillis() - (SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime())
        }
        val minutes = (System.currentTimeMillis() - startedAt) / 60_000L
        val rows = listOfNotNull(
            R.string.wb_about_package to context.packageName,
            R.string.wb_about_version to BuildConfig.VERSION_NAME,
            R.string.wb_about_version_code to BuildConfig.VERSION_CODE.toString(),
            R.string.wb_about_upstream to "Episteme ${BuildConfig.VERSION_NAME.substringBefore('+')}",
            R.string.wb_about_build to "${BuildConfig.FLAVOR} · ${BuildConfig.BUILD_TYPE}",
            info?.let { R.string.wb_about_first to stamp.format(Date(it.firstInstallTime)) },
            info?.let { R.string.wb_about_updated to stamp.format(Date(it.lastUpdateTime)) },
            R.string.wb_about_running to stamp.format(Date(startedAt)) + " " + stringResource(
                R.string.wb_about_running_for, (minutes / 1440).toInt(), ((minutes / 60) % 24).toInt(), (minutes % 60).toInt()
            ),
            R.string.wb_about_author to "白い熊",
            R.string.wb_about_based_on to stringResource(R.string.wb_about_based_on_value),
            R.string.wb_about_licence to "AGPL-3.0-or-later",
        )
        // The label column is as wide as its widest label; the values are selectable.
        Row(Modifier.padding(start = 4.dp, top = 4.dp)) {
            Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                rows.forEach { (labelRes, _) -> Text(stringResource(labelRes), fontSize = 13.sp, lineHeight = 19.sp, color = dim, maxLines = 1) }
            }
            Spacer(Modifier.width(14.dp))
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    rows.forEach { (_, value) ->
                        Text(value, fontSize = 14.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                }
            }
        }
        val noBrowser = stringResource(R.string.wb_about_no_browser)
        val accent = MaterialTheme.colorScheme.primary
        val shape = RoundedCornerShape(50)
        Row(
            modifier = Modifier
                .padding(top = 8.dp)
                .clip(shape)
                .border(1.25.dp, accent, shape)
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show() }
                }
                .padding(start = 18.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = MenuRole.View.color(), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.wb_about_source), color = accent)
            Text("›", fontSize = 22.sp, color = accent, modifier = Modifier.padding(start = 10.dp))
        }
        Text(SOURCE_URL, fontSize = 13.sp, color = dim, modifier = Modifier.padding(start = 48.dp, top = 3.dp, bottom = 4.dp))
    }
}
