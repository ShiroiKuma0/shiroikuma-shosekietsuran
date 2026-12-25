package com.aryan.reader

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class EmbeddedEbookMetadataExtractorTest {

    @Test
    fun `epub extracts text metadata and explicitly referenced cover image`() {
        val coverBytes = onePixelPngBytes()
        val epubBytes = zipBytes(
            "META-INF/container.xml" to """
                <container>
                    <rootfiles>
                        <rootfile full-path="OEBPS/content.opf"/>
                    </rootfiles>
                </container>
            """.trimIndent().toByteArray(Charsets.UTF_8),
            "OEBPS/content.opf" to """
                <package xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <metadata>
                        <dc:title>Folder EPUB</dc:title>
                        <dc:creator>Octavia Butler</dc:creator>
                        <dc:creator>Jane Doe</dc:creator>
                        <dc:description>&lt;p&gt;Folder summary&lt;/p&gt;</dc:description>
                        <meta content="Baldur's Gate" name="calibre:series"/>
                        <meta content="3" name="calibre:series_index"/>
                        <meta name="cover" content="cover-image"/>
                    </metadata>
                    <manifest>
                        <item id="cover-image" href="images/cover.png" media-type="image/png"/>
                    </manifest>
                </package>
            """.trimIndent().toByteArray(Charsets.UTF_8),
            "OEBPS/images/cover.png" to coverBytes
        )

        val metadata = EmbeddedEbookMetadataExtractor.extract(
            type = FileType.EPUB,
            displayName = "folder.epub",
            openStream = { ByteArrayInputStream(epubBytes) }
        )

        assertEquals("Folder EPUB", metadata.title)
        assertEquals("Octavia Butler & Jane Doe", metadata.author)
        assertEquals(listOf("Octavia Butler"), metadata.earlierAuthors)
        assertEquals("<p>Folder summary</p>", metadata.description)
        assertEquals("Baldur's Gate", metadata.seriesName)
        assertEquals(3.0, metadata.seriesIndex)
        val cover = metadata.cover
        assertNotNull(cover)
        assertEquals("png", cover!!.extension)
        assertArrayEquals(coverBytes, cover.bytes)
    }

    @Test
    fun `epub extracts epub3 belongs-to-collection series metadata`() {
        val epubBytes = zipBytes(
            "META-INF/container.xml" to """
                <container>
                    <rootfiles>
                        <rootfile full-path="OEBPS/content.opf"/>
                    </rootfiles>
                </container>
            """.trimIndent().toByteArray(Charsets.UTF_8),
            "OEBPS/content.opf" to """
                <package xmlns:dc="http://purl.org/dc/elements/1.1/" version="3.0">
                    <metadata>
                        <dc:title>The Adventures of Sherlock Holmes</dc:title>
                        <dc:creator>Arthur Conan Doyle</dc:creator>
                        <meta property="dcterms:modified">2026-07-12T00:00:00Z</meta>
                        <meta id="c1" property="belongs-to-collection">Sherlock Holmes</meta>
                        <meta refines="#c1" property="collection-type">series</meta>
                        <meta refines="#c1" property="group-position">3</meta>
                    </metadata>
                    <manifest/>
                </package>
            """.trimIndent().toByteArray(Charsets.UTF_8)
        )

        val metadata = EmbeddedEbookMetadataExtractor.extract(
            type = FileType.EPUB,
            displayName = "adventures.epub",
            openStream = { ByteArrayInputStream(epubBytes) }
        )

        assertEquals("The Adventures of Sherlock Holmes", metadata.title)
        assertEquals("Arthur Conan Doyle", metadata.author)
        assertEquals("Sherlock Holmes", metadata.seriesName)
        assertEquals(3.0, metadata.seriesIndex)
    }

    @Test
    fun `epub prefers epub3 collection series over legacy calibre metas`() {
        val epubBytes = zipBytes(
            "META-INF/container.xml" to """
                <container>
                    <rootfiles>
                        <rootfile full-path="content.opf"/>
                    </rootfiles>
                </container>
            """.trimIndent().toByteArray(Charsets.UTF_8),
            "content.opf" to """
                <package version="3.0">
                    <metadata>
                        <title>Collection wins</title>
                        <meta name="calibre:series" content="Legacy Series"/>
                        <meta name="calibre:series_index" content="9"/>
                        <meta id="c1" property="belongs-to-collection">Collection Series</meta>
                        <meta refines="#c1" property="collection-type">series</meta>
                        <meta refines="#c1" property="group-position">2.5</meta>
                    </metadata>
                    <manifest/>
                </package>
            """.trimIndent().toByteArray(Charsets.UTF_8)
        )

        val metadata = EmbeddedEbookMetadataExtractor.extract(
            type = FileType.EPUB,
            displayName = "collection.epub",
            openStream = { ByteArrayInputStream(epubBytes) }
        )

        assertEquals("Collection Series", metadata.seriesName)
        assertEquals(2.5, metadata.seriesIndex)
    }

    @Test
    fun `epub extracts calibre series written as prefixed opf metas beside plain metas`() {
        val epubBytes = zipBytes(
            "META-INF/container.xml" to """
                <container>
                    <rootfiles>
                        <rootfile full-path="OEBPS/9781101947906.opf"/>
                    </rootfiles>
                </container>
            """.trimIndent().toByteArray(Charsets.UTF_8),
            "OEBPS/9781101947906.opf" to """
                <package xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:opf="http://www.idpf.org/2007/opf" version="3.0">
                    <metadata>
                        <dc:title>Exhalation: Stories</dc:title>
                        <dc:creator>Ted Chiang</dc:creator>
                        <meta content="2019-04-18T00:00:00Z" name="created"/>
                        <meta content="Knopf" name="imprint"/>
                        <opf:meta refines="#title" property="title-type">main</opf:meta>
                        <opf:meta property="belongs-to-collection" id="id-2">1, aryan</opf:meta>
                        <opf:meta refines="#id-2" property="collection-type">series</opf:meta>
                        <opf:meta refines="#id-2" property="group-position">1</opf:meta>
                    </metadata>
                    <manifest/>
                </package>
            """.trimIndent().toByteArray(Charsets.UTF_8)
        )

        val metadata = EmbeddedEbookMetadataExtractor.extract(
            type = FileType.EPUB,
            displayName = "exhalation.epub",
            openStream = { ByteArrayInputStream(epubBytes) }
        )

        assertEquals("Exhalation: Stories", metadata.title)
        assertEquals("Ted Chiang", metadata.author)
        assertEquals("1, aryan", metadata.seriesName)
        assertEquals(1.0, metadata.seriesIndex)
    }

    @Test
    fun `fb2 extracts coverpage binary without parsing book body`() {
        val coverBytes = onePixelPngBytes()
        val fb2 = """
            <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
                <description>
                    <title-info>
                        <book-title>Folder FB2</book-title>
                        <author>
                            <first-name>Ursula</first-name>
                            <last-name>Le Guin</last-name>
                        </author>
                        <annotation><image l:href="#not-cover.png"/></annotation>
                        <coverpage><image l:href="#cover.png"/></coverpage>
                    </title-info>
                </description>
                <body><section><p>Body text should not matter.</p></section></body>
                <binary id="not-cover.png" content-type="image/png">${Base64.getEncoder().encodeToString(ByteArray(0))}</binary>
                <binary id="cover.png" content-type="image/png">${Base64.getEncoder().encodeToString(coverBytes)}</binary>
            </FictionBook>
        """.trimIndent()

        val metadata = EmbeddedEbookMetadataExtractor.extract(
            type = FileType.FB2,
            displayName = "folder.fb2",
            openStream = { ByteArrayInputStream(fb2.toByteArray(Charsets.UTF_8)) }
        )

        assertEquals("Folder FB2", metadata.title)
        assertEquals("Ursula Le Guin", metadata.author)
        val cover = metadata.cover
        assertNotNull(cover)
        assertEquals("png", cover!!.extension)
        assertArrayEquals(coverBytes, cover.bytes)
    }

    @Test
    fun `mobi extracts EXTH text metadata and embedded cover record`() {
        val coverBytes = onePixelPngBytes()
        val mobiBytes = minimalMobiBytes(
            title = "Folder MOBI",
            author = "N K Jemisin",
            coverBytes = coverBytes
        )

        val metadata = EmbeddedEbookMetadataExtractor.extract(
            type = FileType.MOBI,
            displayName = "folder.mobi",
            openStream = { ByteArrayInputStream(mobiBytes) }
        )

        assertEquals("Folder MOBI", metadata.title)
        assertEquals("N K Jemisin", metadata.author)
        val cover = metadata.cover
        assertNotNull(cover)
        assertEquals("png", cover!!.extension)
        assertArrayEquals(coverBytes, cover.bytes)
    }

    @Test
    fun `mobi extracts EXTH series records written by Calibre`() {
        val mobiBytes = minimalMobiBytes(
            title = "Folder MOBI",
            author = "N K Jemisin",
            coverBytes = onePixelPngBytes(),
            extraRecords = listOf(
                exthStringRecord(508, "The Broken Earth"),
                exthStringRecord(509, "2.0")
            )
        )

        val metadata = EmbeddedEbookMetadataExtractor.extract(
            type = FileType.MOBI,
            displayName = "folder.mobi",
            openStream = { ByteArrayInputStream(mobiBytes) }
        )

        assertEquals("The Broken Earth", metadata.seriesName)
        assertEquals(2.0, metadata.seriesIndex)
    }

    @Test
    fun `fb2 lists the authors of the book only`() {
        val fb2 = """
            <FictionBook><description>
              <title-info><book-title>T</book-title>
                <author><first-name>John</first-name><last-name>Doe</last-name><nickname>jd</nickname></author>
                <author><nickname>Jane</nickname></author>
                <translator><first-name>Tom</first-name></translator>
              </title-info>
              <src-title-info><author><first-name>Original</first-name></author></src-title-info>
              <document-info><author><nickname>Scanner</nickname></author></document-info>
            </description><body><section><author><first-name>Body</first-name></author></section></body></FictionBook>
        """.trimIndent()
        val metadata = EmbeddedEbookMetadataExtractor.extract(
            FileType.FB2, "a.fb2", { ByteArrayInputStream(fb2.toByteArray()) }
        )
        assertEquals("John Doe & Jane", metadata.author)
        assertEquals(
            listOf("John Doe jd, Jane, Original, Scanner", "John Doe Tom Original Body"),
            metadata.earlierAuthors
        )
        val opened = kotlinx.coroutines.runBlocking {
            com.aryan.reader.epub.Fb2Parser(org.robolectric.RuntimeEnvironment.getApplication())
                .createFb2Book(ByteArrayInputStream(fb2.toByteArray()), "fb2-authors", "a.fb2")
        }
        assertEquals("John Doe & Jane", opened.author)
    }

    @Test
    fun `mobi reads every author record`() {
        val bytes = minimalMobiBytes(
            title = "T", author = "John Doe", coverBytes = onePixelPngBytes(),
            extraRecords = listOf(exthStringRecord(100, "Jane O&#39;Doe"))
        )
        val metadata = EmbeddedEbookMetadataExtractor.extract(
            FileType.MOBI, "a.mobi", { ByteArrayInputStream(bytes) }
        )
        assertEquals("John Doe & Jane O'Doe", metadata.author)
        assertEquals("John Doe", metadata.earlierAuthors.first())
    }

    private val lateOpfEntries = arrayOf(
        "META-INF/container.xml" to
            """<container><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>"""
                .toByteArray(),
        "OEBPS/chapter.xhtml" to ByteArray(200_000) { (it * 31 % 251).toByte() },
        "OEBPS/content.opf" to """
            <package><metadata><dc:title>Late</dc:title><dc:creator>Jane Doe</dc:creator>
            <meta name="cover" content="c"/></metadata>
            <manifest><item id="c" href="cover.png" media-type="image/png"/></manifest></package>
        """.trimIndent().toByteArray(),
        "OEBPS/cover.png" to onePixelPngBytes()
    )

    private fun extractFromFile(bytes: ByteArray): EmbeddedEbookMetadata {
        val file = java.io.File.createTempFile("book", ".epub").apply { writeBytes(bytes) }
        return try {
            EmbeddedEbookMetadataExtractor.extract(FileType.EPUB, "book.epub", { file.inputStream() })
        } finally {
            file.delete()
        }
    }

    private fun assertLateBook(metadata: EmbeddedEbookMetadata) {
        assertEquals("Late", metadata.title)
        assertEquals("Jane Doe", metadata.author)
        assertArrayEquals(onePixelPngBytes(), metadata.cover!!.bytes)
    }

    @Test
    fun `epub file is read without unpacking the entries before the wanted ones`() {
        val bytes = zipBytes(*lateOpfEntries)
        // Broken chapter data: only a reader that unpacks the chapter can stumble over it.
        val name = "OEBPS/chapter.xhtml".toByteArray()
        val dataStart = String(bytes, Charsets.ISO_8859_1).indexOf(String(name, Charsets.ISO_8859_1)) + name.size
        for (at in dataStart until dataStart + 200) bytes[at] = 0xFF.toByte()

        assertLateBook(extractFromFile(bytes))
        assertThrows(java.util.zip.ZipException::class.java) {
            EmbeddedEbookMetadataExtractor.extract(FileType.EPUB, "book.epub", { ByteArrayInputStream(bytes) })
        }
    }

    @Test
    fun `epub file with a zip comment is read`() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.setComment("A comment")
            lateOpfEntries.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        assertLateBook(extractFromFile(out.toByteArray()))
    }

    @Test
    fun `epub file without a usable zip directory is read from the start`() {
        val bytes = zipBytes(*lateOpfEntries)
        assertLateBook(extractFromFile(bytes.copyOf(bytes.size - 10)))
    }

    private fun zipBytes(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun minimalMobiBytes(
        title: String,
        author: String,
        coverBytes: ByteArray,
        extraRecords: List<ByteArray> = emptyList()
    ): ByteArray {
        val exthRecords = listOf(
            exthStringRecord(99, title),
            exthStringRecord(100, author),
            exthIntRecord(201, 0)
        ) + extraRecords
        val exthSize = 12 + exthRecords.sumOf { it.size }
        val mobiHeaderLength = 232
        val record0 = ByteArray(16 + mobiHeaderLength + exthSize)
        putU16(record0, 0, 1)
        putU32(record0, 4, 0)
        putU16(record0, 8, 0)
        putU16(record0, 12, 0)
        putAscii(record0, 16, "MOBI")
        putU32(record0, 20, mobiHeaderLength)
        putU32(record0, 16 + 12, 65001)
        putU32(record0, 16 + 68, 0)
        putU32(record0, 16 + 72, 0)
        putU32(record0, 16 + 92, 1)

        val exthOffset = 16 + mobiHeaderLength
        putAscii(record0, exthOffset, "EXTH")
        putU32(record0, exthOffset + 4, exthSize)
        putU32(record0, exthOffset + 8, exthRecords.size)
        var cursor = exthOffset + 12
        exthRecords.forEach { record ->
            record.copyInto(record0, cursor)
            cursor += record.size
        }

        val palmHeader = ByteArray(78 + 8 * 2)
        putU16(palmHeader, 76, 2)
        val record0Offset = palmHeader.size
        val coverOffset = record0Offset + record0.size
        putU32(palmHeader, 78, record0Offset)
        putU32(palmHeader, 86, coverOffset)

        return palmHeader + record0 + coverBytes
    }

    private fun exthStringRecord(type: Int, value: String): ByteArray {
        val data = value.toByteArray(Charsets.UTF_8)
        return exthRecord(type, data)
    }

    private fun exthIntRecord(type: Int, value: Int): ByteArray {
        val data = ByteArray(4)
        putU32(data, 0, value)
        return exthRecord(type, data)
    }

    private fun exthRecord(type: Int, data: ByteArray): ByteArray {
        val record = ByteArray(8 + data.size)
        putU32(record, 0, type)
        putU32(record, 4, record.size)
        data.copyInto(record, 8)
        return record
    }

    private fun putAscii(target: ByteArray, offset: Int, value: String) {
        value.toByteArray(Charsets.US_ASCII).copyInto(target, offset)
    }

    private fun putU16(target: ByteArray, offset: Int, value: Int) {
        target[offset] = ((value ushr 8) and 0xFF).toByte()
        target[offset + 1] = (value and 0xFF).toByte()
    }

    private fun putU32(target: ByteArray, offset: Int, value: Int) {
        target[offset] = ((value ushr 24) and 0xFF).toByte()
        target[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        target[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        target[offset + 3] = (value and 0xFF).toByte()
    }

    private fun onePixelPngBytes(): ByteArray {
        return Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p9sAAAAASUVORK5CYII="
        )
    }
}
