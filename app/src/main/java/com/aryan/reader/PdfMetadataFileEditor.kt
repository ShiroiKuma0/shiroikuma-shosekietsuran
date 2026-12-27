package com.aryan.reader

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.aryan.reader.data.BookMetadataEdit
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.data.getOpenableUri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class AndroidPdfMetadataEditResult(
    val title: String?,
    val author: String?,
    val description: String?,
    val fileSize: Long,
    val fileContentModifiedTimestamp: Long
)

/**
 * 白い熊 UI: writes user-edited metadata into the PDF file itself (document information
 * dictionary): Title, Author, Subject (= description) and Keywords (= library tags) - and the
 * same into the file's XMP block where it has one.
 * Mirrors EpubMetadataFileEditor: copy the source beside the app, back the original up once,
 * rewrite, then write the bytes back to the original URI.
 */
class PdfMetadataFileEditor(private val context: Context) {

    suspend fun writeMetadata(
        item: RecentFileItem,
        metadata: BookMetadataEdit
    ): Result<AndroidPdfMetadataEditResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(item.type == FileType.PDF) { "Only PDF metadata editing is supported here." }
            // As in the EPUB editor: the path stands in for a grant that is gone
            // (白い熊, 2026-09-25).
            val sourceUri = item.getOpenableUri(context) ?: error("Book file is not available.")
            PDFBoxResourceLoader.init(context.applicationContext)

            val token = UUID.randomUUID().toString()
            val sourceCopy = File(context.cacheDir, "pdf_metadata_source_$token.pdf")
            val editedCopy = File(context.cacheDir, "pdf_metadata_edited_$token.pdf")

            try {
                copyUriToFile(sourceUri, sourceCopy)
                backupOriginalIfNeeded(item, sourceCopy)

                whiteBearRewritePdfMetadata(sourceCopy, editedCopy, metadata)
                replaceUriBytes(sourceUri, editedCopy)

                AndroidPdfMetadataEditResult(
                    title = metadata.title?.trim()?.takeIf { it.isNotEmpty() },
                    author = metadata.author?.trim()?.takeIf { it.isNotEmpty() },
                    description = metadata.description?.trim()?.takeIf { it.isNotEmpty() },
                    fileSize = queryFileSize(sourceUri).takeIf { it > 0L } ?: editedCopy.length(),
                    fileContentModifiedTimestamp = queryLastModified(sourceUri).takeIf { it > 0L }
                        ?: System.currentTimeMillis()
                )
            } finally {
                sourceCopy.delete()
                editedCopy.delete()
            }
        }
    }

    private fun copyUriToFile(uri: Uri, destination: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Unable to read PDF source.")
    }

    private fun replaceUriBytes(uri: Uri, editedFile: File) {
        if (uri.scheme == "file") {
            val target = File(uri.path ?: error("Invalid file URI."))
            editedFile.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            return
        }

        context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            editedFile.inputStream().use { input -> input.copyTo(output) }
        } ?: error("Unable to write PDF source.")
    }

    private fun backupOriginalIfNeeded(item: RecentFileItem, sourceCopy: File) {
        val backupFile = File(
            File(context.filesDir, "metadata_backups").apply { mkdirs() },
            "${item.bookId.toSafePdfBackupName()}.pdf"
        )
        if (!backupFile.exists()) {
            sourceCopy.inputStream().use { input ->
                backupFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        return if (uri.scheme == "file") {
            uri.path?.let { File(it).length() } ?: 0L
        } else {
            DocumentFile.fromSingleUri(context, uri)?.length() ?: 0L
        }
    }

    private fun queryLastModified(uri: Uri): Long {
        return if (uri.scheme == "file") {
            uri.path?.let { File(it).lastModified() } ?: 0L
        } else {
            DocumentFile.fromSingleUri(context, uri)?.lastModified() ?: 0L
        }
    }
}

/**
 * Writes [source] to [edited] with the metadata of [metadata]: the Info dictionary, and the XMP
 * block of the catalog where the file has one (WhiteBearPdfXmp.kt). Everything else of the file
 * is carried over - in particular the page sides ("/SKSides") and the reading direction that
 * 白い熊 走査 writes, which the two-page view reads (pdf/WhiteBearPageRows.kt).
 *
 * Apart from the class so that plain unit tests can run it on a file.
 */
internal fun whiteBearRewritePdfMetadata(source: File, edited: File, metadata: BookMetadataEdit) {
    PDDocument.load(source).use { document ->
        require(!document.isEncrypted) { "Encrypted PDFs cannot be edited." }
        val info = document.documentInformation
        val title = metadata.title?.trim()?.takeIf { it.isNotEmpty() }
        val author = metadata.author?.trim()?.takeIf { it.isNotEmpty() }
        val description = metadata.description?.trim()?.takeIf { it.isNotEmpty() }
        val tags = metadata.tags?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct()
        // A field that is empty in the edit and was empty before has not been taken away.
        val leave = buildSet {
            if (title == null && info.title.isNullOrBlank()) add("title")
            if (author == null && info.author.isNullOrBlank()) add("creator")
            if (description == null && info.subject.isNullOrBlank()) add("description")
            if (tags != null && tags.isEmpty() && info.keywords.isNullOrBlank()) add("subject")
        }
        info.title = title
        info.author = author
        info.subject = description
        tags?.let { info.keywords = it.joinToString(", ").takeIf { joined -> joined.isNotEmpty() } }
        alignXmpBlock(document, WhiteBearXmpEdit(title, author, description, tags, leave))
        document.save(edited)
    }
}

/** The XMP block follows the edit; a block that cannot be read or edited stays as it is. */
private fun alignXmpBlock(document: PDDocument, edit: WhiteBearXmpEdit) {
    try {
        val block = document.documentCatalog.metadata ?: return
        val bytes = block.exportXMPMetadata().use { it.readBytes() }
        val edited = whiteBearEditXmp(bytes, edit) ?: return
        block.importXMPMetadata(edited)
    } catch (e: Exception) {
        timber.log.Timber.tag("PdfMetadataFileEditor").e(e, "The XMP block is left as it is")
    }
}

private fun String.toSafePdfBackupName(): String {
    return replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "book" }
}
