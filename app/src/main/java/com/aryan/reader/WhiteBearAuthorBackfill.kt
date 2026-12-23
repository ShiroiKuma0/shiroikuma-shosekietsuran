package com.aryan.reader

import android.content.Context
import com.aryan.reader.data.RecentFilesRepository
import com.aryan.reader.data.getOpenableUri
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * Builds before 1.0.62+003 stored only the first <dc:creator> of an EPUB, builds before +004 only
 * the first author of a Kindle file, or its authors joined by semicolons, and those of an FB2 file
 * joined by commas or run together. This reads the books already in the library once more and
 * corrects the authors. Only a book that still carries exactly what an earlier build read is
 * changed, so an author edited by hand stays. A book that cannot be
 * read now is tried again on the next start; once every book was read, nothing runs any more.
 */
internal object WhiteBearAuthorBackfill {
    private const val PREFS = "whitebear_authors_prefs"
    private const val KEY_DONE = "wb_all_creators_done"
    private const val KEY_BOOKS = "wb_all_creators_books"

    suspend fun run(context: Context, repository: RecentFilesRepository) {
        pass(context, repository, setOf(FileType.EPUB), KEY_DONE, KEY_BOOKS)
        pass(context, repository, setOf(FileType.MOBI, FileType.FB2), "${KEY_DONE}_mobi_fb2", "${KEY_BOOKS}_mobi_fb2")
    }

    private suspend fun pass(
        context: Context,
        repository: RecentFilesRepository,
        types: Set<FileType>,
        doneKey: String,
        booksKey: String,
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(doneKey, false)) return
        val processed = prefs.getStringSet(booksKey, emptySet()).orEmpty().toMutableSet()
        val books = repository.getAllFilesForSync().filter { item ->
            !item.isDeleted && item.type in types && !item.author.isNullOrBlank() &&
                item.uriString != null && item.uriString?.startsWith("opds") != true &&
                item.bookId !in processed
        }
        var changed = 0
        var failed = 0
        books.forEachIndexed { index, item ->
            try {
                val metadata = EmbeddedEbookMetadataExtractor.extract(
                    type = item.type,
                    displayName = item.displayName,
                    openStream = {
                        val uri = checkNotNull(item.getOpenableUri(context)) { "no readable address" }
                        checkNotNull(context.contentResolver.openInputStream(uri)) { "not readable" }
                    },
                    extractCover = false,
                )
                val stored = item.author.orEmpty()
                val completed = completedAuthor(stored, item.originalAuthor, metadata.earlierAuthors, metadata.author)
                if (completed != null &&
                    repository.completeExtractedAuthor(item.bookId, stored, item.originalAuthor, completed)
                ) {
                    changed++
                }
                processed.add(item.bookId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++
                Timber.tag("WhiteBearAuthors").w(e, "Reading the authors failed")
            }
            if (index % 25 == 24) prefs.edit().putStringSet(booksKey, processed.toSet()).apply()
        }
        prefs.edit().apply {
            if (failed == 0) putBoolean(doneKey, true).remove(booksKey) else putStringSet(booksKey, processed.toSet())
        }.apply()
        Timber.tag("WhiteBearAuthors").i("Authors completed: $changed of ${books.size}, unread: $failed")
    }

    /**
     * The full author line when [stored] is one an earlier build read from the file, null when it
     * is to stay. [original] is the author the file had before any edit, where it is known.
     */
    internal fun completedAuthor(
        stored: String,
        original: String?,
        earlier: List<String>,
        allAuthors: String?,
    ): String? {
        fun plain(name: String) = name.replace(Regex("\\s+"), " ").trim()
        val readings = earlier.map(::plain)
        return allAuthors?.takeIf {
            plain(stored) != it && plain(stored) in readings && (original == null || plain(original) in readings)
        }
    }
}
