package com.aryan.reader.whitebear

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.room.RoomDatabase
import com.aryan.reader.FileType
import com.aryan.reader.data.AndroidBookArtifactPaths
import com.aryan.reader.data.AppDatabase
import com.aryan.reader.data.FolderBookMetadata
import com.aryan.reader.data.LocalSyncUtils
import com.aryan.reader.data.ReadingProgressEntity
import com.aryan.reader.data.RecentFileEntity
import com.aryan.reader.paginatedreader.data.BookCacheDatabase
import com.aryan.reader.pdf.data.PdfTextDatabase
import com.aryan.reader.shared.LOCAL_FOLDER_SYNC_DATA_DIR
import com.aryan.reader.shared.SyncedFolder
import com.aryan.reader.shared.localFolderSyncAnnotationFileName
import com.aryan.reader.shared.localFolderSyncMetadataFileName
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * A renamed book keeps everything. The tables are not listed here: each database is asked which
 * of its tables hold a book's id, every one of them is given a row, and after the move no table,
 * no file name and no setting may still name the old id. A table added later is therefore in
 * this test without anybody writing it in.
 */
@RunWith(RobolectricTestRunner::class)
class WhiteBearBookRenameTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var library: AppDatabase
    private lateinit var pdfText: PdfTextDatabase
    private lateinit var bookCache: BookCacheDatabase
    private lateinit var databases: WhiteBearBookStores.Databases
    private lateinit var root: File

    private val folder = SyncedFolder(
        uriString = "content://com.android.externalstorage.documents/tree/primary%3ALib",
        name = "Lib",
        lastScanTime = 0L,
    )

    private val old = "Meditations (Marcus Aurelius) -- [06][607][1] (2002).epub"
    private val new = "Meditations (Marcus Aurelius) -- [06][607] (2002) stoic.epub"
    private val other = "方丈記 (鴨長明) -- [06][607][2] (1212).pdf"
    private val oldId = "local_$old"
    private val newId = "local_$new"
    private val otherId = "local_$other"

    @Before
    fun setUp() {
        library = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        pdfText = Room.inMemoryDatabaseBuilder(context, PdfTextDatabase::class.java).allowMainThreadQueries().build()
        bookCache = Room.inMemoryDatabaseBuilder(context, BookCacheDatabase::class.java).allowMainThreadQueries().build()
        databases = WhiteBearBookStores.Databases(library, listOf(pdfText, bookCache))
        root = File(context.cacheDir, "library-${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        library.close()
        pdfText.close()
        bookCache.close()
        root.deleteRecursively()
    }

    // ---------------------------------------------------------------- the move of the stores

    @Test
    fun `every table that holds a book id is carried and nothing is left under the old id`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        fill(otherId, other, FileType.PDF)
        val otherBefore = snapshot(otherId)
        assertTrue("the test must reach the tables", idTables(library).size >= 5)

        val moved = WhiteBearBookStores.move(context, oldId, newId, row(old, new), databases)

        for (database in listOf<RoomDatabase>(library, pdfText, bookCache)) {
            for ((table, column) in WhiteBearBookStores.idColumns(database.openHelper.writableDatabase)) {
                assertEquals("$table still names the old id", 0, count(database, table, column, oldId))
                assertEquals("$table does not name the new id", 1, count(database, table, column, newId))
                assertEquals("$table lost the other book", 1, count(database, table, column, otherId))
            }
            assertEquals("the old id is still somewhere in a table", emptyList<String>(), mentions(database, oldId))
        }
        // The made-up rows point at shelves and tags that do not exist; what must hold is that
        // no row points at a book that is not there.
        val owners = idTables(library).toSet()
        val orphans = ArrayList<String>()
        library.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(2) in owners) orphans += "${cursor.getString(0)} -> ${cursor.getString(2)}"
            }
        }
        assertEquals("a row points at a book that is gone", emptyList<String>(), orphans)
        assertEquals(otherBefore, snapshot(otherId))
        assertTrue(moved.toString(), moved.contains("recent_files:1"))
        assertTrue(moved.toString(), moved.contains("reading_progress:1"))
        assertTrue(moved.toString(), moved.contains("book_shelf_cross_ref:1"))
        assertTrue(moved.toString(), moved.contains("book_tag_cross_ref:1"))
    }

    @Test
    fun `the row keeps what was read and marked and takes the new name`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        WhiteBearBookStores.move(context, oldId, newId, row(old, new), databases)

        val row = library.recentFileDao().getFileByBookId(newId)!!
        assertNull(library.recentFileDao().getFileByBookId(oldId))
        assertEquals(new, row.displayName)
        assertEquals(row(old, new).newUri, row.uriString)
        // The title came from the file name, so it follows the name.
        assertEquals(new.substringBeforeLast('.'), row.title)
        assertEquals("/4/98:80", row.lastPositionCfi)
        assertEquals(41.5f, row.progressPercentage)
        assertEquals(50, row.locatorBlockIndex)
        assertEquals(80, row.locatorCharOffset)
        assertEquals("""[{"id":"b1"}]""", row.bookmarks)
        assertEquals("""[{"note":"my note"}]""", row.highlights)
        assertEquals(5L, row.fileSize)
        assertEquals(77L, row.fileContentModifiedTimestamp)
        val progress = library.readingProgressDao().getByBookId(newId)!!
        assertEquals("/4/100:2", progress.lastPositionCfi)
        assertEquals(51, progress.locatorBlockIndex)
    }

    @Test
    fun `a title of its own is not replaced by the new file name`() = runBlocking {
        fill(oldId, old, FileType.EPUB, title = "Meditations")
        WhiteBearBookStores.move(context, oldId, newId, row(old, new), databases)
        assertEquals("Meditations", library.recentFileDao().getFileByBookId(newId)!!.title)
    }

    @Test
    fun `the files of a book go to the new id with their content`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        fill(otherId, other, FileType.PDF)
        WhiteBearBookStores.move(context, oldId, newId, row(old, new), databases)

        val labels = WhiteBearBookStores.files(context, oldId).map { it.first }
        assertTrue(labels.size >= 7)
        for ((label, file) in WhiteBearBookStores.files(context, newId)) {
            assertEquals(label, "$label of $oldId", file.readText())
        }
        for ((label, file) in WhiteBearBookStores.files(context, oldId)) assertFalse(label, file.exists())
        for ((label, file) in WhiteBearBookStores.files(context, otherId)) {
            assertEquals(label, "$label of $otherId", file.readText())
        }
        val left = context.filesDir.walkTopDown()
            .filter { it.isFile && (oldId in it.name || AndroidBookArtifactPaths.safeBookId(oldId) in it.name) }
            .map { it.name }.toList()
        assertEquals("files still named after the old id", emptyList<String>(), left)
    }

    @Test
    fun `settings follow the book in every settings file, keys and values`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        fill(otherId, other, FileType.PDF)
        WhiteBearBookStores.move(context, oldId, newId, row(old, new), databases)

        val reader = context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE)
        assertEquals("vertical", reader.getString("wb_writing_$newId", null))
        assertEquals(2f, reader.getFloat("pdf_locked_scale_${newId}_single", 0f))
        assertTrue(reader.getBoolean("format_is_local_$newId", false))
        assertEquals("vertical", reader.getString("wb_writing_$otherId", null))
        assertEquals("""["$newId","$otherId"]""", reader.getString("open_books", null))
        assertEquals(setOf(newId, otherId), reader.getStringSet("some_books", null))
        // A settings file nobody has listed is found on disk.
        val unknown = context.getSharedPreferences("a_file_added_later", Context.MODE_PRIVATE)
        assertEquals(7, unknown.getInt("pages_$newId", 0))
        for (name in listOf("reader_prefs", "a_file_added_later")) {
            val all = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            assertTrue(name, all.none { (key, value) -> oldId in key || oldId in value.toString() })
        }
    }

    @Test
    fun `the reflowed reading of a pdf goes with it`() = runBlocking {
        val pdf = "Book.pdf"
        val renamed = "Book (Author).pdf"
        fill("local_$pdf", pdf, FileType.PDF)
        val reflow = AndroidBookArtifactPaths.reflowFile(context.filesDir, "local_$pdf")
        library.recentFileDao().insertOrUpdateFile(
            book("local_$pdf${WhiteBearBookStores.REFLOW}", pdf, FileType.EPUB)
                .copy(uriString = Uri.fromFile(reflow).toString(), sourceFolderUri = null),
        )
        WhiteBearBookStores.move(context, "local_$pdf", "local_$renamed", row(pdf, renamed), databases)

        val row = library.recentFileDao().getFileByBookId("local_$renamed${WhiteBearBookStores.REFLOW}")!!
        val now = AndroidBookArtifactPaths.reflowFile(context.filesDir, "local_$renamed")
        assertEquals(Uri.fromFile(now).toString(), row.uriString)
        assertTrue(now.isFile)
        assertEquals("/4/98:80", row.lastPositionCfi)
    }

    @Test
    fun `a move taken back leaves the book exactly as it was`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        val before = snapshot(oldId)
        val change = row(old, new)
        WhiteBearBookStores.move(context, oldId, newId, change, databases)
        WhiteBearBookStores.move(context, newId, oldId, change.back(), databases)
        assertEquals(before, snapshot(oldId))
    }

    @Test
    fun `ids of which one holds the other are refused`() {
        assertTrue(WhiteBearBookStores.distinct("local_A.pdf", "local_B.pdf"))
        assertFalse(WhiteBearBookStores.distinct("local_A.pdf", "local_A.pdf"))
        assertFalse(WhiteBearBookStores.distinct("local_A.pdf", "local_A.pdf.pdf"))
    }

    // ---------------------------------------------------------------- the rename itself

    @Test
    fun `a rename moves the file, the data, the sync files, and writes the record`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        File(root, old).apply { writeText("book") }.setLastModified(77_000L)
        syncFiles(oldId, old)

        val answer = WhiteBearBookRename.renameLocked(
            context, WhiteBearBookRename.Linked(folder, root), old, new, "shiroikuma.sehon", databases,
        )

        assertEquals("OK", answer.getString("result"))
        assertEquals(oldId, answer.getString("book_id_old"))
        assertEquals(newId, answer.getString("book_id_new"))
        assertTrue(answer.getBoolean("known"))
        assertTrue(answer.getStringArrayList("moved")!!.contains("sync_files"))
        assertFalse(File(root, old).exists())
        assertEquals("book", File(root, new).readText())
        assertEquals(77_000L, File(root, new).lastModified())
        assertNotNull(library.recentFileDao().getFileByBookId(newId))

        val sync = File(root, LOCAL_FOLDER_SYNC_DATA_DIR)
        assertFalse(File(sync, localFolderSyncMetadataFileName(oldId)).exists())
        assertFalse(File(sync, localFolderSyncAnnotationFileName(oldId)).exists())
        val metadata = FolderBookMetadata.fromJsonString(File(sync, localFolderSyncMetadataFileName(newId)).readText())
        assertEquals(newId, metadata.bookId)
        assertEquals("/4/98:80", metadata.lastPositionCfi)
        val annotations = JSONObject(File(sync, localFolderSyncAnnotationFileName(newId)).readText())
        assertEquals(newId, annotations.getString("bookId"))
        assertEquals(1, annotations.getJSONObject("data").getInt("marks"))

        val record = WhiteBearBookRename.read(root).single()
        assertEquals(old, record.old)
        assertEquals(new, record.new)
        assertEquals("shiroikuma.sehon", record.by)
        assertNotNull(record.done)
    }

    @Test
    fun `a file the library does not know is renamed and nothing is carried`() = runBlocking {
        File(root, old).writeText("book")
        val answer = WhiteBearBookRename.renameLocked(
            context, WhiteBearBookRename.Linked(folder, root), old, new, "test", databases,
        )
        assertEquals("OK", answer.getString("result"))
        assertFalse(answer.getBoolean("known"))
        assertTrue(File(root, new).isFile)
        assertTrue(answer.getStringArrayList("moved")!!.isEmpty())
    }

    @Test
    fun `a new name the library still lists is refused and nothing changes`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        library.recentFileDao().insertOrUpdateFile(book(newId, new, FileType.EPUB))
        File(root, old).writeText("book")
        val before = snapshot(oldId)

        val refused = runCatching {
            WhiteBearBookRename.renameLocked(
                context, WhiteBearBookRename.Linked(folder, root), old, new, "test", databases,
            )
        }.exceptionOrNull()

        assertEquals("listed", refused?.message)
        assertTrue(File(root, old).isFile)
        assertFalse(File(root, new).exists())
        assertEquals(before, snapshot(oldId))
        assertTrue(WhiteBearBookRename.read(root).isEmpty())
    }

    // ---------------------------------------------------------------- the repair before a scan

    @Test
    fun `a rename cut after the file was renamed is finished before the scan lists`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        File(root, new).writeText("book")
        syncFiles(oldId, old)
        record(WhiteBearBookRename.Record(old, new, 100L, "shiroikuma.sehon", WhiteBearBookRename.device(context), null))

        WhiteBearBookRename.repairAt(context, folder, root, databases)

        assertNull(library.recentFileDao().getFileByBookId(oldId))
        val row = library.recentFileDao().getFileByBookId(newId)!!
        assertEquals("/4/98:80", row.lastPositionCfi)
        assertEquals(1, count(library, "book_shelf_cross_ref", "bookId", newId))
        assertTrue(File(File(root, LOCAL_FOLDER_SYNC_DATA_DIR), localFolderSyncMetadataFileName(newId)).isFile)
        assertNotNull(WhiteBearBookRename.read(root).single().done)

        // Dealt with once: a second pass finds nothing to do and changes nothing.
        val after = snapshot(newId)
        WhiteBearBookRename.repairAt(context, folder, root, databases)
        assertEquals(after, snapshot(newId))
    }

    @Test
    fun `a rename cut before the file was renamed is taken out of the record`() = runBlocking {
        fill(oldId, old, FileType.EPUB)
        File(root, old).writeText("book")
        record(WhiteBearBookRename.Record(old, new, 100L, "shiroikuma.sehon", WhiteBearBookRename.device(context), null))
        val before = snapshot(oldId)

        WhiteBearBookRename.repairAt(context, folder, root, databases)

        assertEquals(before, snapshot(oldId))
        assertTrue(WhiteBearBookRename.read(root).isEmpty())
    }

    @Test
    fun `two renames in a row are one move from the first name to the last`() = runBlocking {
        val middle = "Meditations (Marcus Aurelius) -- [06][607] (2002).epub"
        fill(oldId, old, FileType.EPUB)
        File(root, new).writeText("book")
        record(
            WhiteBearBookRename.Record(old, middle, 100L, "a", "elsewhere", 101L),
            WhiteBearBookRename.Record(middle, new, 200L, "a", "elsewhere", 201L),
        )

        WhiteBearBookRename.repairAt(context, folder, root, databases)

        assertNull(library.recentFileDao().getFileByBookId(oldId))
        assertNull(library.recentFileDao().getFileByBookId("local_$middle"))
        assertEquals("/4/98:80", library.recentFileDao().getFileByBookId(newId)!!.lastPositionCfi)
        assertEquals(2, WhiteBearBookRename.read(root).size)
    }

    @Test
    fun `chains follow the names and drop a rename that came back`() {
        fun line(old: String, new: String, at: Long) = WhiteBearBookRename.Record(old, new, at, "a", "d", null)
        val chains = WhiteBearBookRename.chains(
            listOf(line("B", "C", 2), line("A", "B", 1), line("X", "Y", 3), line("P", "Q", 4), line("Q", "P", 5)),
        ).map { Triple(it.first, it.second, it.third.size) }.toSet()
        assertEquals(setOf(Triple("A", "C", 2), Triple("X", "Y", 1), Triple("P", "P", 2)), chains)
    }

    @Test
    fun `only a plain file name that a scan would take is accepted`() {
        assertTrue(WhiteBearBookRename.plain(old))
        assertTrue(WhiteBearBookRename.plain(other))
        for (bad in listOf("", " a.pdf", "a.pdf ", ".a.pdf", "a/b.pdf", "a\\b.pdf", "a\nb.pdf", "x".repeat(260) + ".pdf")) {
            assertFalse(bad, WhiteBearBookRename.plain(bad))
        }
        assertFalse(WhiteBearBookRename.plain(LOCAL_FOLDER_SYNC_DATA_DIR))
        assertTrue(WhiteBearBookRename.scanned("a.epub", folder))
        assertTrue(WhiteBearBookRename.scanned("a.PDF", folder))
        assertFalse(WhiteBearBookRename.scanned("a.sehon-part", folder))
        // 白い熊, 2026-12-28: "#" and "?" are ordinary characters of a name, and DjVu is a book.
        val makoto = "Makoto #99 (Clay Boutwell) -- [06][607][007] (2026) 日本語二ヶ国語.epub"
        assertTrue(WhiteBearBookRename.plain(makoto))
        assertTrue(WhiteBearBookRename.scanned(makoto, folder))
        assertTrue(WhiteBearBookRename.scanned("Who? What?.pdf", folder))
        assertTrue(WhiteBearBookRename.scanned("Study of history, volume 10, Arnold Joseph Toynbee, a.djvu", folder))
        assertFalse(WhiteBearBookRename.scanned("a.json", folder))
        assertFalse(WhiteBearBookRename.scanned("a.pdf", folder.copy(allowedFileTypes = setOf(FileType.EPUB))))
    }

    @Test
    fun `a line of the record reads back as it was written`() {
        val line = WhiteBearBookRename.Record("a \"b\".pdf", other, 5L, "shiroikuma.sehon", "d", null)
        val back = WhiteBearBookRename.Record.parse(line.line())!!
        assertEquals(line.key, back.key)
        assertEquals(other, back.new)
        assertNull(back.done)
        assertEquals(9L, WhiteBearBookRename.Record.parse(line.finished(9L).line())!!.done)
        assertNull(WhiteBearBookRename.Record.parse("not a line"))
    }

    // ---------------------------------------------------------------- what the tests stand on

    private fun row(old: String, new: String) = WhiteBearBookStores.Row(
        oldUri = uri(old), newUri = uri(new), oldName = old, newName = new,
    )

    private fun uri(name: String) =
        "${folder.uriString}/document/${Uri.encode("primary:Lib/$name")}"

    private fun book(id: String, name: String, type: FileType, title: String? = null) = RecentFileEntity(
        bookId = id,
        uriString = uri(name),
        type = type,
        displayName = name,
        timestamp = 10L,
        coverImagePath = null,
        title = title ?: name.substringBeforeLast('.'),
        author = "Author",
        lastChapterIndex = 3,
        lastPage = 12,
        lastPositionCfi = "/4/98:80",
        progressPercentage = 41.5f,
        isRecent = true,
        isAvailable = true,
        lastModifiedTimestamp = 20L,
        isDeleted = false,
        locatorBlockIndex = 50,
        locatorCharOffset = 80,
        bookmarks = """[{"id":"b1"}]""",
        sourceFolderUri = folder.uriString,
        isReflowPreferred = false,
        customName = null,
        highlights = """[{"note":"my note"}]""",
        fileSize = 5L,
        fileContentModifiedTimestamp = 77L,
        seriesName = null,
        seriesIndex = null,
        description = null,
        folderTextMetadataParsed = true,
    )

    /** A book with a row in every table that holds a book's id, every file and some settings. */
    private suspend fun fill(id: String, name: String, type: FileType, title: String? = null) {
        library.recentFileDao().insertOrUpdateFile(book(id, name, type, title))
        library.readingProgressDao().upsert(
            ReadingProgressEntity(id, 4, "/4/100:2", 42f, 51, 2, 30L),
        )
        for (database in listOf<RoomDatabase>(library, pdfText, bookCache)) {
            val sql = database.openHelper.writableDatabase
            // The made-up rows point at shelves and tags that are not there; only the book's id
            // is what this test is about, and the check of the references comes after the move.
            sql.execSQL("PRAGMA foreign_keys = OFF")
            for ((table, column) in WhiteBearBookStores.idColumns(sql)) {
                if (count(database, table, column, id) > 0) continue
                val names = ArrayList<String>()
                val values = ArrayList<Any?>()
                sql.query("PRAGMA table_info(`$table`)").use { cursor ->
                    while (cursor.moveToNext()) {
                        val columnName = cursor.getString(cursor.getColumnIndexOrThrow("name"))
                        val kind = cursor.getString(cursor.getColumnIndexOrThrow("type")).uppercase()
                        val required = cursor.getInt(cursor.getColumnIndexOrThrow("notnull")) == 1 &&
                            cursor.isNull(cursor.getColumnIndexOrThrow("dflt_value"))
                        when {
                            columnName == column -> { names += columnName; values += id }
                            required -> {
                                names += columnName
                                // Different for each book, for the columns that must be unique.
                                values += when {
                                    "INT" in kind -> id.hashCode()
                                    "REAL" in kind || "FLOA" in kind || "DOUB" in kind -> 1.0
                                    "BLOB" in kind -> ByteArray(1)
                                    else -> "x${id.hashCode()}"
                                }
                            }
                        }
                    }
                }
                sql.execSQL(
                    "INSERT INTO `$table` (${names.joinToString { "`$it`" }}) VALUES (${names.joinToString { "?" }})",
                    values.toTypedArray(),
                )
            }
            sql.execSQL("PRAGMA foreign_keys = ON")
        }
        for ((label, file) in WhiteBearBookStores.files(context, id)) {
            file.parentFile?.mkdirs()
            file.writeText("$label of $id")
        }
        val both = listOf(oldId, otherId)
        context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE).edit()
            .putString("wb_writing_$id", "vertical")
            .putFloat("pdf_locked_scale_${id}_single", 2f)
            .putBoolean("format_is_local_$id", true)
            .putString("open_books", both.joinToString(",", "[", "]") { "\"$it\"" })
            .putStringSet("some_books", both.toSet())
            .commit()
        context.getSharedPreferences("a_file_added_later", Context.MODE_PRIVATE).edit()
            .putInt("pages_$id", 7).commit()
    }

    private fun idTables(database: RoomDatabase) =
        WhiteBearBookStores.idColumns(database.openHelper.writableDatabase).map { it.first }

    private fun count(database: RoomDatabase, table: String, column: String, id: String): Int =
        database.openHelper.writableDatabase
            .query("SELECT COUNT(*) FROM `$table` WHERE `$column` = ?", arrayOf(id))
            .use { it.moveToFirst(); it.getInt(0) }

    /** Every table and column in which [id] still stands, anywhere in a value. */
    private fun mentions(database: RoomDatabase, id: String): List<String> {
        val sql = database.openHelper.writableDatabase
        val found = ArrayList<String>()
        val tables = ArrayList<String>()
        sql.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'").use {
            while (it.moveToNext()) tables += it.getString(0)
        }
        for (table in tables) {
            val columns = ArrayList<String>()
            sql.query("PRAGMA table_info(`$table`)").use {
                while (it.moveToNext()) columns += it.getString(it.getColumnIndexOrThrow("name"))
            }
            for (column in columns) {
                val hits = sql.query(
                    "SELECT COUNT(*) FROM `$table` WHERE instr(CAST(`$column` AS TEXT), ?) > 0", arrayOf(id),
                ).use { it.moveToFirst(); it.getInt(0) }
                if (hits > 0) found += "$table.$column"
            }
        }
        return found
    }

    /** All that is kept for [id]: its rows, its files and its settings, as text to compare. */
    private fun snapshot(id: String): String = buildString {
        for (database in listOf<RoomDatabase>(library, pdfText, bookCache)) {
            val sql = database.openHelper.writableDatabase
            for ((table, column) in WhiteBearBookStores.idColumns(sql)) {
                sql.query("SELECT * FROM `$table` WHERE `$column` = ? ORDER BY 1", arrayOf(id)).use { cursor ->
                    while (cursor.moveToNext()) {
                        append(table).append(':')
                        for (index in 0 until cursor.columnCount) {
                            append(cursor.getColumnName(index)).append('=')
                            append(if (cursor.getType(index) == android.database.Cursor.FIELD_TYPE_BLOB) "blob" else cursor.getString(index))
                            append(';')
                        }
                        append('\n')
                    }
                }
            }
        }
        for ((label, file) in WhiteBearBookStores.files(context, id)) {
            append(label).append('=').append(if (file.isFile) file.readText() else "none").append('\n')
        }
        for (name in listOf("reader_prefs", "a_file_added_later")) {
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all
                .filterKeys { id in it }.toSortedMap()
                .forEach { (key, value) -> append(key).append('=').append(value).append('\n') }
        }
    }

    private suspend fun syncFiles(id: String, name: String) {
        val saved = LocalSyncUtils.saveMetadataToAppStorage(
            root,
            FolderBookMetadata(
                bookId = id, title = "T", author = "A", displayName = name, type = "EPUB",
                lastChapterIndex = 3, lastPage = null, lastPositionCfi = "/4/98:80",
                progressPercentage = 41.5f, isRecent = true, lastModifiedTimestamp = 20L,
                bookmarksJson = null, locatorBlockIndex = 50, locatorCharOffset = 80,
                customName = null, highlightsJson = null,
            ),
        )
        assertTrue(saved)
        assertTrue(LocalSyncUtils.saveAnnotationSidecarToAppStorage(root, id, """{"marks":1}""", 5L))
    }

    private fun record(vararg lines: WhiteBearBookRename.Record) {
        val file = File(File(root, LOCAL_FOLDER_SYNC_DATA_DIR).apply { mkdirs() }, WhiteBearBookRename.RECORD)
        file.writeText(lines.joinToString("") { it.line() + "\n" })
    }
}
