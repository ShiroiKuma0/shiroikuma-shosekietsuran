package com.aryan.reader.whitebear

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aryan.reader.data.AndroidBookArtifactPaths
import com.aryan.reader.data.AppDatabase
import com.aryan.reader.epub.ImportedFileCache
import com.aryan.reader.paginatedreader.data.BookCacheDatabase
import com.aryan.reader.pdf.PdfRichTextRepository
import com.aryan.reader.pdf.data.PageLayoutRepository
import com.aryan.reader.pdf.data.PdfAnnotationRepository
import com.aryan.reader.pdf.data.PdfHighlightRepository
import com.aryan.reader.pdf.data.PdfTextBoxRepository
import com.aryan.reader.pdf.data.PdfTextDatabase
import com.aryan.reader.search.GlobalSearchFileStorage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Everything this app keeps under a book's id, moved to another id (白い熊, 2026-12-27).
 *
 * A book of a linked directory is known by its file name alone (`local_<file name>`), so a file
 * that is renamed is, to the scan, one book gone and another one new — and a book that is gone
 * has its reading position, bookmarks, highlights, notes, annotations, shelves and tags deleted.
 * A rename that is meant to keep them has to move all of it, here, before a scan looks.
 *
 * The app's own [com.aryan.reader.data.RecentFilesRepository.migrateBookIdLocally] is not that
 * move: it copies the library row and renames the annotation files, and lets the shelves, the
 * tags and the live reading position go with the old row.
 *
 * Three kinds of store, three ways of finding them, each chosen so that a store added later is
 * carried without anybody remembering this file:
 * - **Database rows** — every table of a database that has a column named `bookId` or `book_id`,
 *   found by asking the database, not from a list.
 * - **Settings** — every key and every text value of every settings file that contains the id.
 * - **Files** — named by rules of their own (cleaned, cut, hashed), so these are a list:
 *   [files]. A new per-book file has to be added there, and the test fails until it is.
 *
 * The id is `local_` and a file name, so it is found inside a longer key without being mistaken
 * for part of another book's — unless one id contains the other, which the caller refuses.
 */
object WhiteBearBookStores {

    /** The id of the reflowed reading of a PDF: a book of its own that goes where its PDF goes. */
    const val REFLOW = "_reflow"

    private val ID_COLUMNS = setOf("bookId", "book_id")

    /** Settings files the app is known to write, asked for even when they are not on disk yet. */
    private val SETTINGS = listOf(
        "reader_prefs", "reader_user_prefs", "whitebear_tags_prefs", "reader_opds_prefs",
        "annotation_settings_global",
    )

    /** The settings this file's own callers keep; not searched. */
    const val OWN_SETTINGS = "wb_book_renames"

    /** What a renamed file changes in the book's own row. */
    class Row(val oldUri: String?, val newUri: String, val oldName: String, val newName: String) {
        fun back() = Row(newUri, oldUri ?: newUri, newName, oldName)
    }

    /** The databases a book has rows in. Those after the first only hold what can be made again. */
    class Databases(val library: AppDatabase, val rebuildable: List<RoomDatabase> = emptyList())

    class Failed(val what: String, cause: Throwable? = null) : Exception(what, cause)

    fun databases(context: Context) = Databases(
        library = AppDatabase.getDatabase(context),
        rebuildable = listOf(PdfTextDatabase.getDatabase(context), BookCacheDatabase.getDatabase(context)),
    )

    /** A book and what goes with it: itself and its reflowed reading. */
    fun pairs(from: String, to: String) = listOf(from to to, from + REFLOW to to + REFLOW)

    /** Whether the settings and the rows of [from] and [to] can be told apart at all. */
    fun distinct(from: String, to: String) = from != to && !from.contains(to) && !to.contains(from)

    /**
     * Moves everything from [from] to [to] and says what it carried. On a failure everything
     * already moved is put back and [Failed] is thrown: the book is then as it was.
     */
    suspend fun move(
        context: Context,
        from: String,
        to: String,
        row: Row?,
        databases: Databases = databases(context),
    ): List<String> = withContext(Dispatchers.IO) {
        val moved = ArrayList<String>()
        val pairs = pairs(from, to)
        val rows = try {
            moveRows(databases.library, pairs, row, reflowAt(context, from, to))
        } catch (e: Exception) {
            throw Failed("database", e)
        }
        rows.forEach { (table, count) -> moved += "$table:$count" }

        val renamed = ArrayList<Pair<File, File>>()
        var settings = 0
        try {
            for ((old, new) in pairs) {
                val target = files(context, new).toMap()
                for ((label, file) in files(context, old)) {
                    if (!file.exists()) continue
                    val there = target.getValue(label)
                    if (there.exists() && !there.deleteRecursively()) throw Failed("file:$label")
                    there.parentFile?.mkdirs()
                    if (!file.renameTo(there)) throw Failed("file:$label")
                    renamed += file to there
                    moved += "file:$label"
                }
            }
            settings = moveSettings(context, from, to)
            if (settings > 0) moved += "settings:$settings"
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Move $from -> $to failed after the rows; putting everything back")
            runCatching { if (settings > 0) moveSettings(context, to, from) }
            renamed.asReversed().forEach { (was, now) -> runCatching { now.renameTo(was) } }
            runCatching {
                moveRows(databases.library, pairs(to, from), row?.back(), reflowAt(context, to, from))
            }.onFailure { Timber.tag(TAG).e(it, "The rows of $to could not be put back under $from") }
            throw e as? Failed ?: Failed("stores", e)
        }

        // What can be made again: carried when that is easy, dropped when it is not.
        for (database in databases.rebuildable) {
            runCatching { moveRows(database, pairs, null, null) }
                .onFailure { Timber.tag(TAG).w(it, "A rebuildable store did not follow $from -> $to") }
        }
        runCatching {
            for ((old, new) in pairs) {
                ImportedFileCache.clearTemporaryBookDirs(context, old)
                val was = ImportedFileCache.activeBookDir(context, old)
                val now = ImportedFileCache.activeBookDir(context, new)
                if (was.exists()) {
                    if (now.exists()) now.deleteRecursively()
                    if (!was.renameTo(now)) was.deleteRecursively()
                }
                GlobalSearchFileStorage.fromFilesDir(context.filesDir).deleteBook(old)
            }
        }.onFailure { Timber.tag(TAG).w(it, "A cache did not follow $from -> $to") }
        moved
    }

    /**
     * The files of a book that cannot be made again, by a label that is the same for every book.
     * The directories are those the repositories themselves use; nothing is read or parsed here.
     */
    fun files(context: Context, id: String): List<Pair<String, File>> {
        val annotations = PdfAnnotationRepository(context)
        return listOf(
            "pdf_annotations" to annotations.getAnnotationFilePath(id),
            "pdf_deleted_annotations" to annotations.getDeletedAnnotationsFilePath(id),
            "pdf_highlights" to PdfHighlightRepository(context).getFileForSync(id),
            "pdf_text_boxes" to PdfTextBoxRepository(context).getFileForSync(id),
            "pdf_rich_text" to PdfRichTextRepository(context).getFileForSync(id),
            "pdf_page_layout" to PageLayoutRepository(context).getLayoutFile(id),
            "pdf_reflow" to AndroidBookArtifactPaths.reflowFile(context.filesDir, id),
        )
    }

    /** The reflowed reading's file is in its row twice over: as a path and as a file address. */
    private fun reflowAt(context: Context, from: String, to: String): List<Pair<String, String>> {
        val was = AndroidBookArtifactPaths.reflowFile(context.filesDir, from)
        val now = AndroidBookArtifactPaths.reflowFile(context.filesDir, to)
        return listOf(
            Uri.fromFile(was).toString() to Uri.fromFile(now).toString(),
            was.absolutePath to now.absolutePath,
        )
    }

    /**
     * In one transaction: every row of every table that names one of the old ids names the new
     * one afterwards. Rows already under a new id are stale — a book of that name that is gone,
     * or an empty row a scan made a moment ago — and give way.
     *
     * The tables refer to each other (shelves, tags and the reading position to the library row,
     * deleting with it), so the references are checked at the end of the transaction, not at
     * each statement: on the way some row always points at an id that is not there yet.
     */
    fun moveRows(
        database: RoomDatabase,
        pairs: List<Pair<String, String>>,
        row: Row?,
        reflow: List<Pair<String, String>>?,
    ): Map<String, Int> {
        val moved = LinkedHashMap<String, Int>()
        database.runInTransaction {
            val sql = database.openHelper.writableDatabase
            sql.execSQL("PRAGMA defer_foreign_keys = ON")
            val columns = idColumns(sql)
            for ((from, to) in pairs) {
                for ((table, column) in columns) change(sql, "DELETE FROM `$table` WHERE `$column` = ?", to)
                for ((table, column) in columns) {
                    val count = change(sql, "UPDATE `$table` SET `$column` = ? WHERE `$column` = ?", to, from)
                    if (count > 0) moved[table] = (moved[table] ?: 0) + count
                }
            }
            if (columns.any { it.first == LIBRARY }) {
                val (from, to) = pairs.first()
                if (row != null) {
                    change(
                        sql,
                        "UPDATE `$LIBRARY` SET uriString = ?, displayName = ?, " +
                            "title = CASE WHEN title = ? THEN ? ELSE title END WHERE bookId = ?",
                        row.newUri, row.newName, stem(row.oldName), stem(row.newName), to,
                    )
                }
                reflow?.forEach { (was, now) ->
                    change(
                        sql,
                        "UPDATE `$LIBRARY` SET uriString = replace(uriString, ?, ?) WHERE bookId = ?",
                        was, now, to + REFLOW,
                    )
                }
                Timber.tag(TAG).i("Rows moved $from -> $to: $moved")
            }
        }
        return moved
    }

    /** Every table with a column that holds a book's id, as the database itself lists them. */
    fun idColumns(sql: SupportSQLiteDatabase): List<Pair<String, String>> {
        val tables = ArrayList<String>()
        sql.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0)
                if (!name.startsWith("sqlite_") && name != "android_metadata" && name != "room_master_table") {
                    tables += name
                }
            }
        }
        val found = ArrayList<Pair<String, String>>()
        for (table in tables) {
            sql.query("PRAGMA table_info(`$table`)").use { cursor ->
                val name = cursor.getColumnIndex("name")
                while (name >= 0 && cursor.moveToNext()) {
                    val column = cursor.getString(name)
                    if (column in ID_COLUMNS) found += table to column
                }
            }
        }
        return found
    }

    private fun change(sql: SupportSQLiteDatabase, statement: String, vararg values: String?): Int =
        sql.compileStatement(statement).use { compiled ->
            values.forEachIndexed { index, value ->
                if (value == null) compiled.bindNull(index + 1) else compiled.bindString(index + 1, value)
            }
            compiled.executeUpdateDelete()
        }

    /**
     * Every setting whose key holds [from] is kept under the same key with [to] in its place, and
     * a text value that names [from] names [to]. The settings files are those on disk and those
     * the app is known to write. Returns how many entries changed.
     */
    fun moveSettings(context: Context, from: String, to: String): Int {
        val names = LinkedHashSet(SETTINGS)
        File(context.applicationInfo.dataDir, "shared_prefs").list()?.forEach { name ->
            if (name.endsWith(".xml")) names += name.removeSuffix(".xml")
        }
        names -= OWN_SETTINGS
        val quotedFrom = quoted(from)
        val quotedTo = quoted(to)
        fun String.renamed(): String {
            val plain = replace(from, to)
            return if (quotedFrom == from) plain else plain.replace(quotedFrom, quotedTo)
        }
        var changed = 0
        for (name in names) {
            val settings = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val edit = settings.edit()
            var here = 0
            for ((key, value) in settings.all) {
                val newKey = key.replace(from, to)
                val newValue: Any? = when (value) {
                    is String -> value.renamed()
                    is Set<*> -> value.mapTo(LinkedHashSet()) { (it as? String)?.renamed() ?: it }
                    else -> value
                }
                if (newKey == key && newValue == value) continue
                if (newKey != key) edit.remove(key)
                edit.put(newKey, newValue)
                here++
            }
            if (here > 0 && !edit.commit()) throw Failed("settings:$name")
            changed += here
        }
        return changed
    }

    @Suppress("UNCHECKED_CAST")
    private fun SharedPreferences.Editor.put(key: String, value: Any?) {
        when (value) {
            is String -> putString(key, value)
            is Boolean -> putBoolean(key, value)
            is Int -> putInt(key, value)
            is Long -> putLong(key, value)
            is Float -> putFloat(key, value)
            is Set<*> -> putStringSet(key, value as Set<String>)
        }
    }

    /** The id as it stands inside a JSON text, where a quote and a backslash are escaped. */
    private fun quoted(id: String) = id.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun stem(name: String) = name.substringBeforeLast('.', missingDelimiterValue = name)

    private const val LIBRARY = "recent_files"
    private const val TAG = "WhiteBearRename"
}
