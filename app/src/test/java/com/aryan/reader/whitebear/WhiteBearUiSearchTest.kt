package com.aryan.reader.whitebear

import com.aryan.reader.R
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteBearUiSearchTest {
    private val source = File("src/main/java/com/aryan/reader/whitebear/WhiteBearUiScreen.kt").readText()
    private val ids = Regex("WbSection\\(\"(\\w+)\"").findAll(source).map { it.groupValues[1] }.toList()

    @Test
    fun `every section of the page has rows in the search and a place in the default order`() {
        assertTrue(ids.size >= 20)
        ids.forEach { assertTrue(it, whiteBearSearchRows(it).isNotEmpty()) }
        val order = source.substringAfter("val defaultOrder = listOf(").substringBefore(")")
        ids.forEach { assertTrue(it, "\"$it\"" in order) }
    }

    @Test
    fun `every colour role and every labelled row is in the search`() {
        val listed = ids.flatMap { whiteBearSearchRows(it) }.map { it.label }.toSet()
        WhiteBearSlot.entries.forEach { assertTrue(it.name, it.labelRes in listed) }
        WhiteBearFilterMeasure.entries.forEach { assertTrue(it.name, it.labelRes in listed) }
        val page = source.substringAfter("val sections = mutableListOf<WbSection>()").substringBefore("val scrollState")
        Regex("label = stringResource\\(R\\.string\\.(\\w+)").findAll(page).forEach {
            val id = R.string::class.java.getField(it.groupValues[1]).getInt(null)
            assertTrue(it.groupValues[1], id in listed)
        }
    }

    @Test
    fun `finds in every language and says where`() {
        val title = R.string.wb_sec_pdf
        val index = WbSearchIndex(listOf("pdf" to title)) { id ->
            when (id) {
                title -> listOf("PDF pages", "PDFのページ")
                R.string.wb_pdf_night_mode -> listOf("Night Mode", "夜間モード", "Noční režim")
                else -> listOf("other")
            }
        }
        val shown = { id: Int -> if (id == title) "PDFのページ" else "夜間モード" }
        val hit = index.search("night", shown).single()
        assertEquals(R.string.wb_pdf_night_mode, hit.label)
        assertEquals("Night Mode", hit.note)
        assertNull(index.search("夜間", shown).single().note)
        assertEquals(1, index.search("nocni REZIM", shown).size)
        assertEquals(0, index.search("night missing", shown).size)
        assertEquals(0, index.search("  ", shown).size)
    }

    @Test
    fun `folding keeps kana apart and labels lose their placeholder`() {
        assertEquals("cestina", whiteBearFold("Čeština"))
        assertNotEquals(whiteBearFold("か"), whiteBearFold("が"))
        assertEquals("Language", whiteBearPlainLabel("Language: %1\$s"))
    }
}
