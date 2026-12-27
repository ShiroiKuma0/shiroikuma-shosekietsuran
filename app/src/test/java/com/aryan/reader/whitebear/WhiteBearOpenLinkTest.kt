package com.aryan.reader.whitebear

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WhiteBearOpenLinkTest {

    @Test
    fun aLinkIsReadAndWhatIsNotKnownIsPassedOver() {
        val link = WhiteBearOpenLink.parse(
            Uri.parse(
                "shiroikuma-shosekietsuran://open?book=abc123&type=EPUB&chapter=8&cfi=%2F4%2F98%3A80&block=50&offset=80" +
                    "&progress=4.7&quote=as%20though%20they%E2%80%99d&later=1&file=..%2F..%2Fetc%2Fpasswd"
            )
        )!!
        assertEquals("abc123", link.book)
        assertEquals(8, link.chapter)
        assertEquals("/4/98:80", link.cfi)
        assertEquals(50, link.block)
        assertEquals(80, link.offset)
        assertNull(link.page)
        assertEquals("as though they’d", link.quote)
        assertTrue(link.hasPlace)
        // A file name is only ever compared with the names in the library.
        assertEquals("../../etc/passwd", link.file)
    }

    @Test
    fun anotherAddressIsNotALink() {
        assertNull(WhiteBearOpenLink.parse(Uri.parse("shiroikuma-shosekietsuran://delete?book=abc")))
        assertNull(WhiteBearOpenLink.parse(Uri.parse("https://open?book=abc")))
        assertNull(WhiteBearOpenLink.parse(Uri.parse("shiroikuma-shosekietsuran://open?book=abc&chapter=-3"))!!.chapter)
        assertFalse(WhiteBearOpenLink.parse(Uri.parse("shiroikuma-shosekietsuran://open?book=abc"))!!.hasPlace)
        assertNull(WhiteBearOpenLink.parse(Uri.parse("shiroikuma-shosekietsuran://open?book=abc&cfi=javascript%3Aalert(1)%3B%27"))!!.cfi)
    }
}
