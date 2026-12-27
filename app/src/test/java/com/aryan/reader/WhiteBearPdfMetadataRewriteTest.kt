package com.aryan.reader

import com.aryan.reader.data.BookMetadataEdit
import com.google.common.truth.Truth.assertThat
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDMetadata
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * shiroikuma fork: the guard for what the metadata editor's rewrite of a PDF must carry over.
 *
 * 白い熊 走査 marks the side of every page in the Info dictionary ("/SKSides") and the reading
 * direction in the viewer preferences; the two-page view reads both (pdf/WhiteBearPageRows.kt).
 * An edit of the title must not cost a book its pairs.
 */
class WhiteBearPdfMetadataRewriteTest {

    @get:Rule
    val directory = TemporaryFolder()

    private val block = """<?xpacket begin="${'\uFEFF'}" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/">
<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
<rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
<dc:title><rdf:Alt><rdf:li xml:lang="x-default">As scanned</rdf:li></rdf:Alt></dc:title>
<dc:creator><rdf:Seq><rdf:li>白い熊</rdf:li></rdf:Seq></dc:creator>
<dc:format>application/pdf</dc:format>
</rdf:Description>
</rdf:RDF>
</x:xmpmeta>
<?xpacket end="w"?>"""

    private val edit = BookMetadataEdit(
        title = "Edited & <title>",
        author = "First Writer & 二番目の著者",
        seriesName = null,
        seriesIndex = null,
        description = "About the book",
        tags = listOf("one", "two words", "三"),
    )

    /** A file in the shape 白い熊 走査 exports: five pages, the mark, the direction, [xmp]. */
    private fun scanned(xmp: ByteArray?): File {
        val file = directory.newFile("scanned.pdf")
        PDDocument().use { document ->
            repeat(5) { document.addPage(PDPage()) }
            val info = document.documentInformation
            info.title = "As scanned"
            info.author = "白い熊"
            info.setCustomMetadataValue("SKSides", "SRLRL")
            document.documentCatalog.cosObject.setItem(
                COSName.VIEWER_PREFERENCES,
                COSDictionary().apply { setName("Direction", "R2L") },
            )
            if (xmp != null) {
                document.documentCatalog.metadata = PDMetadata(document).apply { importXMPMetadata(xmp) }
            }
            document.save(file)
        }
        return file
    }

    private fun <T> read(file: File, block: (PDDocument) -> T): T = PDDocument.load(file).use(block)

    private fun sides(document: PDDocument): String? = document.documentInformation.getCustomMetadataValue("SKSides")

    private fun direction(document: PDDocument): String? =
        (document.documentCatalog.cosObject.getDictionaryObject(COSName.VIEWER_PREFERENCES) as? COSDictionary)
            ?.getNameAsString("Direction")

    private fun xmp(document: PDDocument): String? =
        document.documentCatalog.metadata?.exportXMPMetadata()?.use { String(it.readBytes(), Charsets.UTF_8) }

    @Test
    fun `the page sides and the reading direction survive the rewrite`() {
        val source = scanned(block.toByteArray())
        val edited = File(directory.root, "edited.pdf")
        whiteBearRewritePdfMetadata(source, edited, edit)

        read(edited) { document ->
            assertThat(sides(document)).isEqualTo("SRLRL")
            assertThat(direction(document)).isEqualTo("R2L")
            assertThat(document.numberOfPages).isEqualTo(5)
            assertThat(document.documentInformation.title).isEqualTo("Edited & <title>")
            assertThat(document.documentInformation.author).isEqualTo("First Writer & 二番目の著者")
            assertThat(document.documentInformation.subject).isEqualTo("About the book")
            assertThat(document.documentInformation.keywords).isEqualTo("one, two words, 三")
        }
    }

    @Test
    fun `the XMP block says what the Info dictionary says and keeps the rest`() {
        val source = scanned(block.toByteArray())
        val edited = File(directory.root, "edited.pdf")
        whiteBearRewritePdfMetadata(source, edited, edit)

        val after = read(edited, ::xmp)!!
        assertThat(after).contains("""<dc:title><rdf:Alt><rdf:li xml:lang="x-default">Edited &amp; &lt;title&gt;</rdf:li></rdf:Alt></dc:title>""")
        assertThat(after).contains("<dc:creator><rdf:Seq><rdf:li>First Writer</rdf:li><rdf:li>二番目の著者</rdf:li></rdf:Seq></dc:creator>")
        assertThat(after).contains("<dc:subject><rdf:Bag><rdf:li>one</rdf:li><rdf:li>two words</rdf:li><rdf:li>三</rdf:li></rdf:Bag></dc:subject>")
        assertThat(after).contains("""<dc:description><rdf:Alt><rdf:li xml:lang="x-default">About the book</rdf:li></rdf:Alt></dc:description>""")
        assertThat(after).contains("<dc:format>application/pdf</dc:format>")
        assertThat(after).startsWith("<?xpacket begin=")
        assertThat(after).endsWith("""<?xpacket end="w"?>""")
        // 白い熊 走査 finds the block by these and reads it only when it is not compressed.
        val raw = String(edited.readBytes(), Charsets.ISO_8859_1)
        val start = raw.indexOf("<?xpacket begin=")
        assertThat(start).isGreaterThan(0)
        val dictionary = raw.substring(raw.lastIndexOf("obj", start), start)
        assertThat(dictionary).contains("/Metadata")
        assertThat(dictionary).contains("/XML")
        assertThat(dictionary).doesNotContain("/Filter")
    }

    @Test
    fun `an edit that empties nothing takes nothing out of the block`() {
        val source = scanned(block.toByteArray())
        val edited = File(directory.root, "edited.pdf")
        // The description and the tags were empty before and are empty in the edit.
        whiteBearRewritePdfMetadata(source, edited, edit.copy(title = "As scanned", author = "白い熊", description = null, tags = emptyList()))
        assertThat(read(edited, ::xmp)).isEqualTo(block)
    }

    @Test
    fun `a file without an XMP block gets none`() {
        val source = scanned(xmp = null)
        val edited = File(directory.root, "edited.pdf")
        whiteBearRewritePdfMetadata(source, edited, edit)
        read(edited) { document ->
            assertThat(document.documentCatalog.metadata).isNull()
            assertThat(document.documentInformation.title).isEqualTo("Edited & <title>")
            assertThat(sides(document)).isEqualTo("SRLRL")
        }
    }

    @Test
    fun `a block that cannot be read is left as it is and the edit still goes through`() {
        val broken = byteArrayOf(0x3C, 0xFF.toByte(), 0xFE.toByte(), 0x00, 0x21)
        val source = scanned(broken)
        val edited = File(directory.root, "edited.pdf")
        whiteBearRewritePdfMetadata(source, edited, edit)
        read(edited) { document ->
            assertThat(document.documentCatalog.metadata.exportXMPMetadata().use { it.readBytes() }).isEqualTo(broken)
            assertThat(document.documentInformation.title).isEqualTo("Edited & <title>")
            assertThat(sides(document)).isEqualTo("SRLRL")
            assertThat(direction(document)).isEqualTo("R2L")
        }
    }

    @Test
    fun `the real exports of 白い熊 走査 keep their marks`() {
        // The two samples are large and stay out of the repository: ".scratch/sides/" beside it.
        val samples = listOf("sides-left-to-right.pdf" to null, "sides-right-to-left.pdf" to "R2L")
            .map { (name, direction) -> File("../.scratch/sides/$name") to direction }
        assumeTrue(samples.all { it.first.isFile })
        for ((sample, wantedDirection) in samples) {
            val before = read(sample) { document -> Triple(sides(document), direction(document), document.numberOfPages) }
            assertThat(before.first).hasLength(before.third)
            assertThat(before.second).isEqualTo(wantedDirection)

            val edited = File(directory.root, "edited-${sample.name}")
            whiteBearRewritePdfMetadata(sample, edited, edit)
            read(edited) { document ->
                assertThat(sides(document)).isEqualTo(before.first)
                assertThat(direction(document)).isEqualTo(wantedDirection)
                assertThat(document.numberOfPages).isEqualTo(before.third)
                assertThat(xmp(document)).contains("<rdf:li>First Writer</rdf:li><rdf:li>二番目の著者</rdf:li>")
                assertThat(xmp(document)).contains("<dc:format>application/pdf</dc:format>")
            }
        }
    }
}
