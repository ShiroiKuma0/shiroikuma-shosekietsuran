package com.aryan.reader.whitebear

import android.content.Context
import com.aryan.reader.FileType
import com.aryan.reader.SyncedFolderPrefs
import org.json.JSONArray
import timber.log.Timber

/**
 * Once, on the first start of a build that reads DjVu: every linked directory that takes PDF
 * takes DjVu too (白い熊, 2026-12-28).
 *
 * A linked directory stores the list of file types it takes, written out in full — so a type
 * the app learns later is in none of them, and the DjVu files already lying there would never
 * be scanned. A directory narrowed to other kinds (EPUB only, say) is left as it is; after this
 * one pass the choice is 白い熊's again, in the directory's own settings.
 */
internal object WhiteBearDjvuDirectories {
    private const val SETTINGS = "reader_user_prefs"
    private const val KEY_DONE = "wb_djvu_in_directories"

    fun addOnce(context: Context) {
        runCatching {
            val settings = context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)
            if (settings.getBoolean(KEY_DONE, false)) return
            val edit = settings.edit().putBoolean(KEY_DONE, true)
            settings.getString(SyncedFolderPrefs.KEY_SYNCED_FOLDERS_JSON, null)?.let { stored ->
                widened(stored)?.let { edit.putString(SyncedFolderPrefs.KEY_SYNCED_FOLDERS_JSON, it) }
            }
            edit.apply()
        }.onFailure { Timber.tag("WhiteBearDjvu").w(it, "DjVu was not added to the linked directories") }
    }

    /**
     * The stored list with DjVu added where PDF is taken, or null when nothing changes. Only
     * the lists of types are touched; whatever else an entry holds stays as it is.
     */
    internal fun widened(stored: String): String? {
        val directories = JSONArray(stored)
        var changed = false
        for (i in 0 until directories.length()) {
            val types = directories.optJSONObject(i)?.optJSONArray("allowedFileTypes") ?: continue
            val names = (0 until types.length()).map { types.optString(it) }
            if (FileType.PDF.name in names && FileType.DJVU.name !in names) {
                types.put(FileType.DJVU.name)
                changed = true
            }
        }
        return if (changed) directories.toString() else null
    }
}
