/*
 * 白い熊 書籍閲覧 — strings for code that holds no context: view-model helpers, mappers,
 * callbacks. The resources are read in the app's own language (the stored "App language"),
 * which the bare application context does not follow before Android 13.
 */
package com.aryan.reader

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import com.aryan.reader.shared.ui.whitebear.WhiteBearText
import java.util.Locale

@SuppressLint("StaticFieldLeak") // the application context, which lives as long as the process
internal object WhiteBearStrings {
    private var app: Context? = null
    private var localized: Context? = null
    private var localizedTag: String? = null

    fun install(context: Context) {
        app = context.applicationContext
        WhiteBearText.lookup = { name ->
            val c = context()
            c?.resources?.getIdentifier(name, "string", c.packageName)?.takeIf { it != 0 }?.let { c.getString(it) }
        }
    }

    private fun context(): Context? {
        val base = app ?: return null
        val locales = AppCompatDelegate.getApplicationLocales()
        val tag = if (locales.isEmpty) "" else locales.get(0)?.toLanguageTag().orEmpty()
        if (tag.isEmpty()) return base
        if (localized == null || localizedTag != tag) {
            val configuration = Configuration(base.resources.configuration)
            configuration.setLocale(Locale.forLanguageTag(tag))
            localized = base.createConfigurationContext(configuration)
            localizedTag = tag
        }
        return localized
    }

    fun get(id: Int, vararg args: Any?): String = context()?.getString(id, *args).orEmpty()
}

internal fun wbString(id: Int, vararg args: Any?): String = WhiteBearStrings.get(id, *args)
