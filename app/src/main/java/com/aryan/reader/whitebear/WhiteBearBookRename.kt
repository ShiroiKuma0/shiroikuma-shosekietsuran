package com.aryan.reader.whitebear

import android.content.Context
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.aryan.reader.FolderSyncWorker
import com.aryan.reader.SyncedFolderPrefs
import com.aryan.reader.data.FolderBookMetadata
import com.aryan.reader.data.LocalSyncUtils
import com.aryan.reader.isLocalFolderSyncEligibleFile
import com.aryan.reader.resolveFileTypeFromMetadata
import com.aryan.reader.shared.LOCAL_FOLDER_SYNC_DATA_DIR
import com.aryan.reader.shared.LocalFolderSyncEngine
import com.aryan.reader.shared.SyncedFolder
import com.aryan.reader.shared.localFolderSyncAnnotationFileName
import com.aryan.reader.shared.localFolderSyncMetadataFileName
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import timber.log.Timber

/**
 * A book's file renamed without the book losing what was read and marked in it — the method
 * `rename_book` of the automation door, asked by 白い熊 製本 (白い熊, 2026-12-27).
 *
 * The file is renamed **here**, not by the caller: a book is known by its file name, so a file
 * that another app renames is, at the next scan, one book whose data is deleted and one new
 * book. Here the rename and the move of the book's data ([WhiteBearBookStores]) are one step,
 * taken while no scan runs.
 *
 * ## The order, and what is left when it is cut short
 *
 * 1. A line is written to "ShiroikumaSyncData/renames.jsonl": old name, new name, when, by whom.
 * 2. The file is renamed.
 * 3. Everything under the old id is moved to the new id.
 * 4. The two sync files of the book are written under the new id, the old ones removed.
 * 5. The line is marked done.
 *
 * Cut after 1: the file still has its old name; the next scan takes the line out again. Cut
 * after 2: the next scan finds the line before it lists the directory and does 3 to 5 itself
 * ([repair]) — without the line it would delete the book's data. A failure in 3 puts the file's
 * old name back, and the answer is an error: nothing has changed.
 */
object WhiteBearBookRename {

    const val RECORD = "renames.jsonl"
    private const val RECORD_TEMP = ".renames.tmp"
    private const val KEY_APPLIED = "applied"
    private const val KEY_DEVICE = "device"

    /** How long a call waits for a scan that is running before it answers "busy". */
    private const val WAIT_FOR_SCAN_MS = 5000L

    /** The longest a call may take in all; a binder thread is held meanwhile. */
    private const val GIVE_UP_MS = 30000L

    private const val MOST_NAME_BYTES = 255
    private const val TAG = "WhiteBearRename"

    /** One line of the record. [done] is when the installation that renamed the file finished. */
    class Record(
        val old: String,
        val new: String,
        val at: Long,
        val by: String,
        val device: String,
        val done: Long?,
    ) {
        val key: String get() = "$at|$old|$new"

        fun finished(at: Long) = Record(old, new, this.at, by, device, at)

        fun line(): String = JSONObject()
            .put("old", old).put("new", new).put("at", at).put("by", by).put("device", device)
            .put("done", done ?: JSONObject.NULL)
            .toString()

        companion object {
            fun parse(line: String): Record? = runCatching {
                val json = JSONObject(line)
                Record(
                    old = json.getString("old"),
                    new = json.getString("new"),
                    at = json.getLong("at"),
                    by = json.optString("by"),
                    device = json.optString("device"),
                    done = if (json.isNull("done")) null else json.getLong("done"),
                )
            }.getOrNull()
        }
    }

    /** A linked directory that can be reached as a path. */
    class Linked(val folder: SyncedFolder, val root: File)

    private class Refused(val why: String) : Exception(why)

    /** The answer to "rename_book", from a binder thread. */
    fun answer(context: Context, extras: Bundle?, caller: String?): Bundle {
        val app = context.applicationContext
        val old = extras?.getString("old")
        val new = extras?.getString("new")
        val dir = extras?.getString("dir")
        return try {
            runBlocking {
                withTimeoutOrNull(GIVE_UP_MS) { rename(app, old, new, dir, caller ?: "") }
            } ?: error("failed:timeout")
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "rename_book failed")
            error("failed:${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun error(reason: String) = Bundle().apply { putString("result", "ERROR:$reason") }

    private suspend fun rename(context: Context, old: String?, new: String?, dir: String?, by: String): Bundle {
        if (old == null || new == null || !plain(old) || !plain(new) || old == new) return error("bad_name")
        if (!extension(old).equals(extension(new), ignoreCase = true)) return error("bad_name")

        val linked = linked(context)
        if (linked.isEmpty()) return error("failed:no_directory")
        val holding = linked.filter { File(it.root, old).isFile }
            .filter { dir == null || it.root.absolutePath.trimEnd('/') == dir.trimEnd('/') }
        if (holding.isEmpty()) return error("not_found")
        if (holding.size > 1) return error("failed:several_directories")
        val here = holding.single()
        // The name is a proper file name, but a scan of this directory takes no file of that
        // name for a book: an ending the reader does not read, or a kind this directory is not
        // set to take. "bad_name" is left for a name that is no plain file name (白い熊, 2026-12-28).
        if (!scanned(new, here.folder)) return error("not_a_book")
        val target = File(here.root, new)
        if (target.exists() && !new.equals(old, ignoreCase = true)) return error("exists")

        val oldId = LocalFolderSyncEngine.buildStableBookId(old, old)
        val newId = LocalFolderSyncEngine.buildStableBookId(new, new)
        if (!WhiteBearBookStores.distinct(oldId, newId)) return error("failed:name_overlap")
        val open = WhiteBearScreenState.openBooks()
        if (WhiteBearBookStores.pairs(oldId, newId).any { it.first in open || it.second in open }) {
            return error("open")
        }

        val lock = FolderSyncWorker.whiteBearScanLock
        withTimeoutOrNull(WAIT_FOR_SCAN_MS) { lock.lock() } ?: return error("busy")
        try {
            return withContext(Dispatchers.IO) {
                renameLocked(context, here, old, new, by, WhiteBearBookStores.databases(context))
            }
        } catch (refused: Refused) {
            return error(refused.why)
        } finally {
            lock.unlock()
        }
    }

    /** The rename itself, with the scan's lock held and the names already checked. */
    internal suspend fun renameLocked(
        context: Context,
        here: Linked,
        old: String,
        new: String,
        by: String,
        databases: WhiteBearBookStores.Databases,
    ): Bundle {
        val oldId = LocalFolderSyncEngine.buildStableBookId(old, old)
        val newId = LocalFolderSyncEngine.buildStableBookId(new, new)
        val database = databases.library
        val dao = database.recentFileDao()
        val row = dao.getFileByBookId(oldId)?.takeIf { it.sourceFolderUri == here.folder.uriString }
        if (dao.getFileByBookId(newId) != null) throw Refused("listed")
        if (overlaps(database, oldId, newId)) throw Refused("failed:name_overlap")

        val record = Record(old, new, System.currentTimeMillis(), by, device(context), null)
        if (!append(here.root, record)) throw Refused("failed:record")
        val source = File(here.root, old)
        val target = File(here.root, new)
        if (!source.renameTo(target)) {
            rewrite(here.root) { it.filterNot { line -> line.key == record.key } }
            throw Refused("failed:rename")
        }

        val moved = ArrayList<String>()
        if (row != null) {
            try {
                moved += WhiteBearBookStores.move(
                    context, oldId, newId, change(here, row.uriString, old, new), databases,
                )
            } catch (failed: WhiteBearBookStores.Failed) {
                Timber.tag(TAG).e(failed, "Stores did not move for $old -> $new")
                if (target.renameTo(source)) {
                    rewrite(here.root) { it.filterNot { line -> line.key == record.key } }
                    throw Refused("failed:${failed.what}")
                }
                // The name could not be put back. The line stays, so that the next scan moves
                // the data after the file instead of deleting it.
                throw Refused("failed:${failed.what};renamed")
            }
            if (syncFiles(here.root, oldId, newId)) moved += "sync_files"
        }
        applied(context, listOf(record))
        rewrite(here.root) { lines ->
            lines.map { if (it.key == record.key) it.finished(System.currentTimeMillis()) else it }
        }
        Timber.tag(TAG).i("Renamed $old -> $new known=${row != null} moved=$moved")
        return Bundle().apply {
            putString("result", "OK")
            putString("book_id_old", oldId)
            putString("book_id_new", newId)
            putBoolean("known", row != null)
            putStringArrayList("moved", moved)
        }
    }

    /**
     * Before a scan lists [folder]: every line of the record that this installation has not
     * dealt with. A file that has its new name while the library still knows the book by the old
     * one has its data moved now; a line whose rename never happened is taken out. Called with
     * the scan's own lock held.
     */
    suspend fun repair(context: Context, folder: SyncedFolder) {
        val root = runCatching { WhiteBearPathAccess.fileFor(folder.uriString.toUri()) }.getOrNull()
            ?.takeIf { it.isDirectory } ?: return
        if (!record(root).isFile) return
        repairAt(context, folder, root, WhiteBearBookStores.databases(context))
    }

    internal suspend fun repairAt(
        context: Context,
        folder: SyncedFolder,
        root: File,
        databases: WhiteBearBookStores.Databases,
    ) = withContext(Dispatchers.IO) {
        try {
            val done = applied(context)
            val open = read(root).filterNot { it.key in done }
            if (open.isEmpty()) return@withContext
            val mine = device(context)
            val dao = databases.library.recentFileDao()
            val settled = ArrayList<Record>()
            val dropped = HashSet<String>()
            for ((first, last, lines) in chains(open)) {
                if (first == last) {
                    settled += lines
                    continue
                }
                val was = File(root, first).exists()
                val now = File(root, last).exists()
                when {
                    now && (!was || first.equals(last, ignoreCase = true)) -> {
                        val oldId = LocalFolderSyncEngine.buildStableBookId(first, first)
                        val newId = LocalFolderSyncEngine.buildStableBookId(last, last)
                        val row = dao.getFileByBookId(oldId)?.takeIf { it.sourceFolderUri == folder.uriString }
                        if (row != null && WhiteBearBookStores.distinct(oldId, newId)) {
                            val moved = WhiteBearBookStores.move(
                                context, oldId, newId,
                                change(Linked(folder, root), row.uriString, first, last), databases,
                            )
                            syncFiles(root, oldId, newId)
                            Timber.tag(TAG).i("Repaired $first -> $last moved=$moved")
                        }
                        settled += lines
                    }
                    was && !now -> if (lines.all { it.device == mine && it.done == null }) {
                        // Written here, never carried out: the call was cut before the rename.
                        dropped += lines.map { it.key }
                    }
                    was && now -> settled += lines
                }
            }
            if (settled.isNotEmpty()) applied(context, settled)
            if (settled.isNotEmpty() || dropped.isNotEmpty()) {
                val finished = settled.filter { it.device == mine && it.done == null }.map { it.key }.toSet()
                rewrite(root) { lines ->
                    lines.filterNot { it.key in dropped }
                        .map { if (it.key in finished) it.finished(System.currentTimeMillis()) else it }
                }
            }
        } catch (e: Exception) {
            // Never the scan's failure. A line that could not be dealt with is tried again.
            Timber.tag(TAG).e(e, "The record of renames could not be applied")
        }
    }

    /**
     * Lines that follow each other (A to B, then B to C) as one rename from the first name to
     * the last, each with the lines it is made of.
     */
    internal fun chains(lines: List<Record>): List<Triple<String, String, List<Record>>> {
        val first = LinkedHashMap<String, String>()
        val made = HashMap<String, MutableList<Record>>()
        val back = ArrayList<Triple<String, String, List<Record>>>()
        for (line in lines.sortedBy { it.at }) {
            val origin = first.remove(line.old) ?: line.old
            val chain = made.remove(line.old) ?: ArrayList()
            chain += line
            if (origin == line.new) {
                back += Triple(origin, origin, chain)
            } else {
                first[line.new] = origin
                made[line.new] = chain
            }
        }
        return back + first.map { (last, origin) -> Triple(origin, last, made.getValue(last)) }
    }

    /** The linked directories of the library that this app reads as plain paths. */
    fun linked(context: Context): List<Linked> {
        val settings = context.getSharedPreferences("reader_user_prefs", Context.MODE_PRIVATE)
        return SyncedFolderPrefs.decodeSyncedFolders(
            jsonString = settings.getString(SyncedFolderPrefs.KEY_SYNCED_FOLDERS_JSON, null),
            legacyUri = settings.getString(SyncedFolderPrefs.KEY_LEGACY_SYNCED_FOLDER_URI, null),
        ).filter { it.localSyncEnabled && !it.isAppManaged && it.uriString.isNotBlank() }
            .mapNotNull { folder ->
                WhiteBearPathAccess.fileFor(folder.uriString.toUri())
                    ?.takeIf { it.isDirectory }
                    ?.let { Linked(folder, it) }
            }
    }

    /** A file name and nothing else: no path, not hidden, not the sync directory, not too long. */
    internal fun plain(name: String): Boolean =
        name.isNotBlank() && name == name.trim() && !name.startsWith(".") &&
            name.none { it == '/' || it == '\\' || it == '\u0000' || it == '\n' || it == '\r' } &&
            name != LOCAL_FOLDER_SYNC_DATA_DIR &&
            name.toByteArray(Charsets.UTF_8).size <= MOST_NAME_BYTES

    private fun extension(name: String) = name.substringAfterLast('.', missingDelimiterValue = "")

    /** Whether a scan of [folder] would take a file of this name for a book — as the scan asks. */
    internal fun scanned(name: String, folder: SyncedFolder): Boolean {
        val type = resolveFileTypeFromMetadata(name, null) ?: return false
        return type in folder.allowedFileTypes && isLocalFolderSyncEligibleFile(name, null) &&
            !name.endsWith(".json", ignoreCase = true) && !name.startsWith(".")
    }

    /** Another book whose id holds one of the two ids would have its settings taken along. */
    private fun overlaps(database: com.aryan.reader.data.AppDatabase, oldId: String, newId: String): Boolean =
        database.openHelper.readableDatabase.query(
            "SELECT COUNT(*) FROM recent_files WHERE " +
                "(instr(bookId, ?) > 0 AND bookId NOT IN (?, ?)) OR instr(bookId, ?) > 0",
            arrayOf(oldId, oldId, oldId + WhiteBearBookStores.REFLOW, newId),
        ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) > 0 }

    /** The book's row after the rename: the address the scan itself gives a file of that name. */
    private fun change(here: Linked, oldUri: String?, old: String, new: String): WhiteBearBookStores.Row {
        val tree = here.folder.uriString.toUri()
        val root = WhiteBearPathAccess.documentIdOf(tree)
        val newUri = if (root != null) {
            DocumentsContract.buildDocumentUriUsingTree(tree, WhiteBearPathAccess.childDocumentId(root, new)).toString()
        } else {
            android.net.Uri.fromFile(File(here.root, new)).toString()
        }
        return WhiteBearBookStores.Row(oldUri, newUri, old, new)
    }

    /**
     * The book's two files in the sync directory, which are named by a hash of its id: written
     * again under the new id, then removed under the old. True when there was something to carry
     * and it was carried; the old files are only removed when it was.
     */
    internal suspend fun syncFiles(root: File, oldId: String, newId: String): Boolean {
        val dir = File(root, LOCAL_FOLDER_SYNC_DATA_DIR)
        if (!dir.isDirectory) return false
        val metadata = File(dir, localFolderSyncMetadataFileName(oldId)).takeIf { it.isFile }
        val annotations = File(dir, localFolderSyncAnnotationFileName(oldId)).takeIf { it.isFile }
        if (metadata == null && annotations == null) return false
        var carried = true
        if (metadata != null) {
            carried = runCatching { FolderBookMetadata.fromJsonString(metadata.readText()) }.getOrNull()
                ?.let { LocalSyncUtils.saveMetadataToAppStorage(root, it.copy(bookId = newId)) } == true
        }
        if (annotations != null) {
            carried = runCatching { JSONObject(annotations.readText()) }.getOrNull()?.let { json ->
                val data = json.optJSONObject("data") ?: return@let false
                LocalSyncUtils.saveAnnotationSidecarToAppStorage(root, newId, data.toString(), json.optLong("timestamp"))
            } == true && carried
        }
        if (carried) LocalSyncUtils.deleteBookSidecarsFromAppStorage(root, oldId)
        else Timber.tag(TAG).w("The sync files of $oldId were not carried to $newId; they stay as they are")
        return carried
    }

    private fun record(root: File) = File(File(root, LOCAL_FOLDER_SYNC_DATA_DIR), RECORD)

    internal fun read(root: File): List<Record> =
        runCatching { record(root).readLines().mapNotNull { Record.parse(it) } }.getOrDefault(emptyList())

    /** One more line at the end of the record, on disk before this returns. */
    private fun append(root: File, line: Record): Boolean = runCatching {
        val file = record(root)
        file.parentFile?.let { if (!it.isDirectory && !it.mkdirs()) return false }
        FileOutputStream(file, true).use { output ->
            output.write((line.line() + "\n").toByteArray(Charsets.UTF_8))
            output.flush()
            runCatching { output.fd.sync() }
        }
        true
    }.getOrDefault(false)

    /** The record written anew, whole or not at all. Lines that cannot be read are kept as they are. */
    private fun rewrite(root: File, change: (List<Record>) -> List<Record>) {
        runCatching {
            val file = record(root)
            if (!file.isFile) return
            val raw = file.readLines()
            val unread = raw.filter { it.isNotBlank() && Record.parse(it) == null }
            val lines = change(raw.mapNotNull { Record.parse(it) }).map { it.line() } + unread
            val temp = File(file.parentFile, RECORD_TEMP)
            FileOutputStream(temp).use { output ->
                output.write(lines.joinToString("") { "$it\n" }.toByteArray(Charsets.UTF_8))
                output.flush()
                runCatching { output.fd.sync() }
            }
            if (!temp.renameTo(file)) temp.delete()
        }.onFailure { Timber.tag(TAG).w(it, "The record of renames could not be rewritten") }
    }

    private fun settings(context: Context) =
        context.getSharedPreferences(WhiteBearBookStores.OWN_SETTINGS, Context.MODE_PRIVATE)

    /** This installation's own name in the record, made once. */
    internal fun device(context: Context): String {
        val settings = settings(context)
        settings.getString(KEY_DEVICE, null)?.let { return it }
        val made = UUID.randomUUID().toString()
        settings.edit().putString(KEY_DEVICE, made).commit()
        return made
    }

    private fun applied(context: Context): Set<String> =
        settings(context).getStringSet(KEY_APPLIED, null).orEmpty()

    /** Lines this installation has dealt with; kept in its own settings, not in the shared record. */
    private fun applied(context: Context, lines: List<Record>) {
        val all = HashSet(applied(context))
        all += lines.map { it.key }
        settings(context).edit().putStringSet(KEY_APPLIED, all).commit()
    }
}
