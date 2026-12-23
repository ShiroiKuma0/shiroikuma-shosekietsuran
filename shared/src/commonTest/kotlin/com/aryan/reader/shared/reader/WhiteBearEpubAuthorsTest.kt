package com.aryan.reader.shared.reader

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WhiteBearEpubAuthorsTest {
    private fun line(opf: String) = epubAuthorLine(parseEpubCreators(opf), parseMobileOpfMetaElements(opf))

    @Test
    fun everyAuthorTagIsRead() {
        assertEquals(
            "John Doe & Jane O'Doe",
            line("""<dc:creator opf:file-as="Doe > John" opf:role="aut">John
                Doe</dc:creator><dc:creator/><dc:creator>Jane O&#39;Doe</dc:creator><dc:creator>John Doe</dc:creator>"""),
        )
        assertEquals("A & B", line("<dc:creator>A &amp; B</dc:creator>"))
        assertNull(line("<dc:title>None</dc:title>"))
    }

    @Test
    fun otherRolesAreNotAuthors() {
        assertEquals("A", line("""<dc:creator opf:role="aut">A</dc:creator><dc:creator opf:role="ill">B</dc:creator>"""))
        assertEquals(
            "A & B",
            line("""<dc:creator id="a">A</dc:creator><dc:creator id="b">B</dc:creator><dc:creator id="c">C</dc:creator>
                <meta refines="#b" property="role">ill</meta><meta refines="#b" property="role">aut</meta>
                <meta refines="#c" property="role">trl</meta>"""),
        )
        assertEquals("E", line("""<dc:creator opf:role="edt">E</dc:creator>"""))
    }
}
