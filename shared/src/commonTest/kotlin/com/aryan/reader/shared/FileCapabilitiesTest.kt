package com.aryan.reader.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileCapabilitiesTest {

    @Test
    fun `shared file capabilities expose Android and desktop readable formats`() {
        assertEquals(
            PDF_VIEWER_FILE_TYPES + EPUB_READER_FILE_TYPES,
            SharedFileCapabilities.readableTypesFor(ReaderPlatform.ANDROID)
        )
        assertEquals(
            PDF_VIEWER_FILE_TYPES,
            SharedFileCapabilities.readableTypesFor(ReaderPlatform.ANDROID, ReaderFeatureSurface.PDF_VIEWER)
        )
        assertEquals(
            EPUB_READER_FILE_TYPES,
            SharedFileCapabilities.readableTypesFor(ReaderPlatform.ANDROID, ReaderFeatureSurface.EPUB_READER)
        )
        assertFalse(FileType.UNKNOWN in SharedFileCapabilities.knownFileTypes)
        assertFalse(FileType.UNKNOWN in SharedFileCapabilities.readableTypesFor(ReaderPlatform.ANDROID))
        assertNull(SharedFileCapabilities.primaryExtensionFor(FileType.UNKNOWN))
        assertNull(SharedFileCapabilities.mimeTypeFor(FileType.UNKNOWN))
        assertEquals("epub", SharedFileCapabilities.primaryExtensionFor(FileType.EPUB))
        assertEquals("application/pdf", SharedFileCapabilities.mimeTypeFor(FileType.PDF))
        assertEquals("pptx", SharedFileCapabilities.primaryExtensionFor(FileType.PPTX))
        assertEquals("doc", SharedFileCapabilities.primaryExtensionFor(FileType.DOC))
        assertEquals("application/msword", SharedFileCapabilities.mimeTypeFor(FileType.DOC))
        assertEquals(FileType.DOC, SharedFileCapabilities.fileTypeForName("report.doc"))
        assertEquals(FileType.DOC, SharedFileCapabilities.fileTypeForName("template.DOT"))
        assertTrue("application/msword" in SharedFileCapabilities.androidFilePickerMimeTypes)
        assertEquals(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            SharedFileCapabilities.mimeTypeFor(FileType.PPTX)
        )
        assertTrue("application/pdf" in SharedFileCapabilities.androidFilePickerMimeTypes)
        assertTrue("application/x-tar" in SharedFileCapabilities.androidFilePickerMimeTypes)
        assertTrue("text/x-kotlin" in SharedFileCapabilities.androidFilePickerMimeTypes)
        assertFalse("*/*" in SharedFileCapabilities.androidFilePickerMimeTypes)
        assertEquals(
            setOf(
                FileType.EPUB,
                FileType.PDF,
                FileType.TXT,
                FileType.MD,
                FileType.HTML,
                FileType.MOBI,
                FileType.FB2,
                FileType.CBZ,
                FileType.CBR,
                FileType.CB7,
                FileType.CBT,
                FileType.DOCX,
                FileType.PPTX,
                FileType.ODT,
                FileType.FODT
            ),
            SharedFileCapabilities.readableTypesFor(ReaderPlatform.DESKTOP)
        )
        assertEquals(
            SharedFileCapabilities.readableTypesFor(ReaderPlatform.DESKTOP),
            SharedFileCapabilities.syncableTypesFor(ReaderPlatform.DESKTOP)
        )
    }

    @Test
    fun `iOS library filter exposes the Android readable type set`() {
        val androidTypes = SharedFileCapabilities.readableTypesFor(ReaderPlatform.ANDROID)
        val iosTypes = SharedFileCapabilities.readableTypesFor(ReaderPlatform.IOS)

        // shiroikuma fork: DjVu is read on Android only.
        assertEquals(androidTypes - FileType.DJVU, iosTypes)
        assertFalse(FileType.UNKNOWN in iosTypes)
        assertFalse(FileType.AUDIOBOOK in iosTypes)
    }

    @Test
    fun `shared file capabilities map reader surfaces per platform`() {
        assertEquals(
            ReaderFeatureSurface.PDF_VIEWER,
            SharedFileCapabilities.surfaceFor(FileType.PDF, ReaderPlatform.DESKTOP)
        )
        assertEquals(
            ReaderFeatureSurface.PDF_VIEWER,
            SharedFileCapabilities.surfaceFor(FileType.PPTX, ReaderPlatform.ANDROID)
        )
        assertEquals(
            ReaderFeatureSurface.PDF_VIEWER,
            SharedFileCapabilities.surfaceFor(FileType.PPTX, ReaderPlatform.DESKTOP)
        )
        assertEquals(
            ReaderFeatureSurface.TEXT_READER,
            SharedFileCapabilities.surfaceFor(FileType.MD, ReaderPlatform.DESKTOP)
        )
        assertEquals(
            ReaderFeatureSurface.TEXT_READER,
            SharedFileCapabilities.surfaceFor(FileType.DOCX, ReaderPlatform.DESKTOP)
        )
        assertEquals(
            ReaderFeatureSurface.PDF_VIEWER,
            SharedFileCapabilities.surfaceFor(FileType.CBT, ReaderPlatform.DESKTOP)
        )
        assertEquals(
            ReaderFeatureSurface.EPUB_READER,
            SharedFileCapabilities.surfaceFor(FileType.MD, ReaderPlatform.ANDROID)
        )
        assertEquals(
            ReaderFeatureSurface.EPUB_READER,
            SharedFileCapabilities.surfaceFor(FileType.DOC, ReaderPlatform.ANDROID)
        )
        assertEquals(
            ReaderFeatureSurface.EPUB_READER,
            SharedFileCapabilities.surfaceFor(FileType.DOC, ReaderPlatform.IOS)
        )
        assertNull(SharedFileCapabilities.surfaceFor(FileType.DOC, ReaderPlatform.DESKTOP))
        assertTrue(SharedFileCapabilities.canOpen(FileType.DOC, ReaderPlatform.ANDROID))
        assertTrue(SharedFileCapabilities.canOpen(FileType.DOC, ReaderPlatform.IOS))
        assertTrue(SharedFileCapabilities.canOpen(FileType.CBZ, ReaderPlatform.ANDROID))
        assertTrue(SharedFileCapabilities.canOpen(FileType.CBT, ReaderPlatform.ANDROID))
        assertTrue(SharedFileCapabilities.canOpen(FileType.CBT, ReaderPlatform.DESKTOP))
        assertTrue(SharedFileCapabilities.isComicArchive(FileType.CBT))
    }

    // shiroikuma fork (白い熊, 2026-12-28).
    @Test
    fun `a hash sign or a question mark in the name of a file does not hide its ending`() {
        val makoto = "Makoto #99 (Clay Boutwell) -- [06][607][007] (2026) 日本語二ヶ国語.epub"
        assertEquals(FileType.EPUB, SharedFileCapabilities.resolveFileTypeForName(makoto))
        assertEquals(FileType.EPUB, SharedFileCapabilities.resolveFileTypeForMetadata(makoto, null))
        assertTrue(SharedFileCapabilities.isLocalFolderSyncEligibleFile(makoto, null))
        assertEquals(".epub", SharedFileCapabilities.fileExtensionSuffixForName(makoto))
        assertEquals(FileType.PDF, SharedFileCapabilities.resolveFileTypeForName("Who? What? #1.PDF"))
        assertEquals(FileType.TXT, SharedFileCapabilities.resolveFileTypeForName("notes #2?.txt"))
        assertEquals(FileType.EPUB, SharedFileCapabilities.resolveFileTypeForName("a #1.epub.txt"))
        assertTrue(SharedFileCapabilities.isCodeOrDataFileName("list #3.csv"))
        // An address is still cut at its query and its fragment, with or without its front part.
        assertEquals(FileType.EPUB, SharedFileCapabilities.resolveFileTypeForName("https://host/book.epub?token=a.b#c"))
        assertEquals(FileType.EPUB, SharedFileCapabilities.resolveFileTypeForName("book.epub?download=1"))
        assertEquals(FileType.PDF, SharedFileCapabilities.resolveFileTypeForName("paper.pdf#page=3"))
        assertNull(SharedFileCapabilities.resolveFileTypeForName("Makoto #99"))
    }

    // shiroikuma fork (白い熊, 2026-12-28).
    @Test
    fun `DjVu is a book of the PDF viewer on Android`() {
        assertEquals(FileType.DJVU, SharedFileCapabilities.resolveFileTypeForName("A study of history, volume 10.djvu"))
        assertEquals(FileType.DJVU, SharedFileCapabilities.resolveFileTypeForName("scan.DJV"))
        assertEquals(FileType.DJVU, SharedFileCapabilities.resolveFileTypeForMetadata("scan", "image/vnd.djvu"))
        assertEquals(FileType.DJVU, SharedFileCapabilities.resolveFileTypeForMetadata("scan.djvu", "application/octet-stream"))
        assertTrue(FileType.DJVU in PDF_VIEWER_FILE_TYPES)
        assertTrue(FileType.DJVU in SharedFileCapabilities.syncableTypesFor(ReaderPlatform.ANDROID))
        assertTrue(SharedFileCapabilities.isLocalFolderSyncEligibleFile("scan.djvu", null))
        assertNull(SharedFileCapabilities.surfaceFor(FileType.DJVU, ReaderPlatform.DESKTOP))
        assertNull(SharedFileCapabilities.surfaceFor(FileType.DJVU, ReaderPlatform.IOS))
        assertEquals("image/vnd.djvu", SharedFileCapabilities.mimeTypeFor(FileType.DJVU))
        assertTrue("image/vnd.djvu" in SharedFileCapabilities.androidFilePickerMimeTypes)
    }

    @Test
    fun `shared file type resolver recognizes aliases used by desktop imports`() {
        assertEquals(FileType.MD, SharedFileCapabilities.fileTypeForName("notes.markdown"))
        assertEquals(FileType.HTML, SharedFileCapabilities.fileTypeForName("chapter.xhtml"))
        assertEquals(FileType.HTML, "chapter.xhtml".toFileType())
        assertEquals(FileType.MOBI, SharedFileCapabilities.fileTypeForName("book.azw3"))
        assertEquals(FileType.FB2, SharedFileCapabilities.fileTypeForName("book.fb2.zip"))
        assertEquals(FileType.CBT, SharedFileCapabilities.fileTypeForName("comic.cbt"))
        assertEquals(FileType.PPTX, SharedFileCapabilities.fileTypeForName("slides.pptx"))
        assertEquals(FileType.HTML, SharedFileCapabilities.fileTypeForName("payload.json.txt"))
        assertEquals(FileType.EPUB, SharedFileCapabilities.fileTypeForName("book.epub.txt"))
        assertEquals(FileType.UNKNOWN, SharedFileCapabilities.fileTypeForName("archive.zip"))
    }

    @Test
    fun `shared metadata resolver handles provider mime types and guarded archive fallbacks`() {
        assertEquals(FileType.DOC, SharedFileCapabilities.resolveFileTypeForMetadata("report", "application/msword"))
        assertEquals(FileType.PDF, SharedFileCapabilities.resolveFileTypeForMetadata("download", "application/pdf"))
        assertEquals(
            FileType.DOCX,
            SharedFileCapabilities.resolveFileTypeForMetadata(
                "download",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            )
        )
        assertEquals(
            FileType.MD,
            SharedFileCapabilities.resolveFileTypeForMetadata("notes.md.txt", "text/plain; charset=utf-8")
        )
        assertEquals(FileType.HTML, SharedFileCapabilities.resolveFileTypeForMetadata("payload", "application/json"))
        assertEquals(FileType.CBZ, SharedFileCapabilities.resolveFileTypeForMetadata("comic.cbz", "application/zip"))
        assertEquals(FileType.CBT, SharedFileCapabilities.resolveFileTypeForMetadata("comic.cbt", "application/x-tar"))
        assertEquals(FileType.FB2, SharedFileCapabilities.resolveFileTypeForMetadata("book.fb2.zip", "application/zip"))
        assertNull(SharedFileCapabilities.resolveFileTypeForMetadata("archive.zip", "application/zip"))
        assertNull(SharedFileCapabilities.resolveFileTypeForMetadata("archive.tar", "application/x-tar"))
    }

    @Test
    fun `shared file name policy detects manual only files and suffixes`() {
        assertTrue(SharedFileCapabilities.isCodeOrDataFileName("table.csv"))
        assertTrue(SharedFileCapabilities.isManualOnlyReaderFileName("script.kt.txt"))
        assertFalse(SharedFileCapabilities.isManualOnlyReaderFileName("chapter.html"))
        assertFalse(SharedFileCapabilities.isLocalFolderSyncEligibleFile("table.csv", "text/csv"))
        assertFalse(SharedFileCapabilities.isLocalFolderSyncEligibleFile("payload", "application/json; charset=utf-8"))
        assertTrue(SharedFileCapabilities.isLocalFolderSyncEligibleFile("book.fodt", "text/xml"))
        assertEquals(".md.txt", SharedFileCapabilities.fileExtensionSuffixForName("notes.md.txt"))
        assertEquals(".fb2.zip.txt", SharedFileCapabilities.fileExtensionSuffixForName("book.fb2.zip.txt"))
    }

    @Test
    fun `desktop parity gaps list Android readable formats not yet available on desktop`() {
        // DOC is the first intentional gap: no desktop native bridge and no
        // pure-JVM CFB parser, so desktop stays unsupported until Phase 3.
        // shiroikuma fork: DjVu is the second — its decoder is a native library of the Android app.
        assertEquals(listOf(FileType.DOC, FileType.DJVU), SharedFileCapabilities.desktopParityGaps())
    }
}
