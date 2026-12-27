package com.aryan.reader

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** shiroikuma fork: the metadata editor brings a PDF's XMP block in line (WhiteBearPdfXmp.kt). */
class WhiteBearPdfXmpTest {

    /** The block 白い熊 走査 writes, as found in its sample "sides-right-to-left.pdf". */
    private val sosa = """<?xpacket begin="${'\uFEFF'}" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/">
<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
<rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
<dc:title><rdf:Alt><rdf:li xml:lang="x-default">sides-right-to-left</rdf:li></rdf:Alt></dc:title>
<dc:creator><rdf:Seq><rdf:li>白い熊</rdf:li></rdf:Seq></dc:creator>
<dc:format>application/pdf</dc:format>
</rdf:Description>
</rdf:RDF>
</x:xmpmeta>
<?xpacket end="w"?>"""

    private fun edit(
        title: String? = "sides-right-to-left",
        author: String? = "白い熊",
        description: String? = null,
        tags: List<String>? = null,
        leave: Set<String> = emptySet(),
    ) = WhiteBearXmpEdit(title, author, description, tags, leave)

    @Test
    fun `every field of the edit goes into the block and the rest stays`() {
        val edited = whiteBearEditXmpText(
            sosa,
            edit(
                title = "Edited & <title>",
                author = "First Writer & 二番目の著者",
                description = "About the book",
                tags = listOf("one", " two words ", "三", "one", ""),
            ),
        )
        assertThat(edited).isEqualTo(
            """<?xpacket begin="${'\uFEFF'}" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/">
<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
<rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
<dc:title><rdf:Alt><rdf:li xml:lang="x-default">Edited &amp; &lt;title&gt;</rdf:li></rdf:Alt></dc:title>
<dc:creator><rdf:Seq><rdf:li>First Writer</rdf:li><rdf:li>二番目の著者</rdf:li></rdf:Seq></dc:creator>
<dc:subject><rdf:Bag><rdf:li>one</rdf:li><rdf:li>two words</rdf:li><rdf:li>三</rdf:li></rdf:Bag></dc:subject>
<dc:description><rdf:Alt><rdf:li xml:lang="x-default">About the book</rdf:li></rdf:Alt></dc:description>
<dc:format>application/pdf</dc:format>
</rdf:Description>
</rdf:RDF>
</x:xmpmeta>
<?xpacket end="w"?>"""
        )
    }

    @Test
    fun `an edit that says what the block says changes nothing`() {
        assertThat(whiteBearEditXmpText(sosa, edit())).isEqualTo(sosa)
        assertThat(whiteBearEditXmp(sosa.toByteArray(), edit())).isNull()
    }

    @Test
    fun `the block is written as UTF-8`() {
        val edited = whiteBearEditXmp(sosa.toByteArray(), edit(title = "題名"))!!
        assertThat(String(edited, Charsets.UTF_8)).contains("""<rdf:li xml:lang="x-default">題名</rdf:li>""")
    }

    @Test
    fun `writers are split at the ampersand only`() {
        assertThat(splitWriters("A & B &  & C")).containsExactly("A", "B", "C").inOrder()
        assertThat(splitWriters("Smith, John; Black & White")).containsExactly("Smith, John; Black", "White").inOrder()
        assertThat(splitWriters("  ")).isEmpty()
        assertThat(splitWriters(null)).isEmpty()
    }

    @Test
    fun `the same writers joined another way are left as they stand`() {
        val two = sosa.replace("<rdf:li>白い熊</rdf:li>", "<rdf:li>A</rdf:li><rdf:li>B</rdf:li>")
        assertThat(whiteBearEditXmpText(two, edit(author = "A & B"))).isEqualTo(two)
        assertThat(whiteBearEditXmpText(two, edit(author = "A, B"))).isEqualTo(two)
        assertThat(whiteBearEditXmpText(two, edit(author = "A & C"))).contains("<rdf:li>A</rdf:li><rdf:li>C</rdf:li>")
    }

    @Test
    fun `an emptied field is taken out with its line`() {
        val edited = whiteBearEditXmpText(sosa, edit(title = null, author = " "))!!
        assertThat(edited).doesNotContain("dc:title")
        assertThat(edited).doesNotContain("dc:creator")
        assertThat(edited).contains(
            """<rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/">
<dc:format>application/pdf</dc:format>
</rdf:Description>"""
        )
    }

    @Test
    fun `a field that was empty before is left in the block`() {
        assertThat(whiteBearEditXmpText(sosa, edit(title = null, author = null, leave = setOf("title", "creator")))).isEqualTo(sosa)
    }

    @Test
    fun `no tags in the edit leaves the tags, an empty list takes them out`() {
        val tagged = whiteBearEditXmpText(sosa, edit(tags = listOf("a", "b")))!!
        assertThat(tagged).contains("<dc:subject><rdf:Bag><rdf:li>a</rdf:li><rdf:li>b</rdf:li></rdf:Bag></dc:subject>")
        assertThat(whiteBearEditXmpText(tagged, edit(tags = null))).isEqualTo(tagged)
        assertThat(whiteBearEditXmpText(tagged, edit(tags = listOf("a", "b")))).isEqualTo(tagged)
        assertThat(whiteBearEditXmpText(tagged, edit(tags = emptyList()))).isEqualTo(sosa)
        assertThat(whiteBearEditXmpText(tagged, edit(tags = emptyList(), leave = setOf("subject")))).isEqualTo(tagged)
    }

    @Test
    fun `a property spread over lines, with entities, is read and replaced whole`() {
        val spread = """<x:xmpmeta xmlns:x="adobe:ns:meta/">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about="" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:xmp="http://ns.adobe.com/xap/1.0/">
   <dc:title>
    <rdf:Alt>
     <rdf:li xml:lang="x-default">Tom &amp; Jerry &#x4E09;</rdf:li>
    </rdf:Alt>
   </dc:title>
   <xmp:CreatorTool>Some Program</xmp:CreatorTool>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>"""
        assertThat(whiteBearEditXmpText(spread, edit(title = "Tom & Jerry 三", author = null, leave = setOf("creator")))).isEqualTo(spread)
        val edited = whiteBearEditXmpText(spread, edit(title = "New", author = "Writer"))!!
        assertThat(edited).contains(
            """   <dc:title><rdf:Alt><rdf:li xml:lang="x-default">New</rdf:li></rdf:Alt></dc:title>
<dc:creator><rdf:Seq><rdf:li>Writer</rdf:li></rdf:Seq></dc:creator>
   <xmp:CreatorTool>Some Program</xmp:CreatorTool>"""
        )
    }

    @Test
    fun `a block without Dublin Core gets it, and its Adobe keywords follow the tags`() {
        val adobe = """<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
<rdf:Description rdf:about="" xmlns:pdf="http://ns.adobe.com/pdf/1.3/" pdf:Keywords="a, b"/>
</rdf:RDF></x:xmpmeta>"""
        assertThat(whiteBearEditXmpText(adobe, edit(title = "T", author = null, tags = listOf("x", "y")))).isEqualTo(
            """<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
<rdf:Description rdf:about="" xmlns:pdf="http://ns.adobe.com/pdf/1.3/" pdf:Keywords="x, y" xmlns:dc="http://purl.org/dc/elements/1.1/">
<dc:title><rdf:Alt><rdf:li xml:lang="x-default">T</rdf:li></rdf:Alt></dc:title>
<dc:subject><rdf:Bag><rdf:li>x</rdf:li><rdf:li>y</rdf:li></rdf:Bag></dc:subject>
</rdf:Description>
</rdf:RDF></x:xmpmeta>"""
        )
        val element = adobe.replace(""" pdf:Keywords="a, b"/>""", "><pdf:Keywords>a, b</pdf:Keywords></rdf:Description>")
        assertThat(whiteBearEditXmpText(element, edit(title = null, author = null, tags = listOf("x & y"), leave = setOf("title", "creator"))))
            .contains("<pdf:Keywords>x &amp; y</pdf:Keywords>")
    }

    @Test
    fun `the block's own prefixes are used`() {
        val other = sosa.replace("dc:", "dcx:").replace("xmlns:dc=", "xmlns:dcx=").replace("rdf:", "r:").replace("xmlns:rdf=", "xmlns:r=")
        val edited = whiteBearEditXmpText(other, edit(title = "New"))!!
        assertThat(edited).contains("""<dcx:title><r:Alt><r:li xml:lang="x-default">New</r:li></r:Alt></dcx:title>""")
        assertThat(edited).doesNotContain("<dc:")
    }

    @Test
    fun `a block that cannot be edited safely is left alone`() {
        val change = edit(title = "New")
        assertThat(whiteBearEditXmp(byteArrayOf(0x3C, 0xFF.toByte(), 0xFE.toByte()), change)).isNull()
        assertThat(whiteBearEditXmp(sosa.toByteArray(Charsets.UTF_16LE), change)).isNull()
        assertThat(whiteBearEditXmp("not a block at all".toByteArray(), change)).isNull()
        assertThat(whiteBearEditXmp(("<!DOCTYPE x [<!ENTITY e \"v\">]>$sosa").toByteArray(), change)).isNull()
        // "dc" bound to something that is not Dublin Core.
        assertThat(
            whiteBearEditXmp(sosa.replace("http://purl.org/dc/elements/1.1/", "http://example.org/other/").toByteArray(), change)
        ).isNull()
        assertThat(whiteBearEditXmp(ByteArray(0), change)).isNull()
    }
}
