package com.mindy.app

import com.mindy.app.export.XlsxWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class XlsxWriterTest {

    private fun entries(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val content = zip.readBytes().toString(Charsets.UTF_8)
                map[entry.name] = content
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return map
    }

    @Test
    fun buildsValidPackageStructure() {
        val bytes = XlsxWriter.build(
            listOf(
                XlsxWriter.Sheet.text("ملخص", listOf(listOf("البند", "القيمة"), listOf("الدخل", "100"))),
                XlsxWriter.Sheet.text("المصروفات", listOf(listOf("التصنيف", "المبلغ")))
            )
        )
        val files = entries(bytes)
        assertTrue(files.containsKey("[Content_Types].xml"))
        assertTrue(files.containsKey("_rels/.rels"))
        assertTrue(files.containsKey("xl/workbook.xml"))
        assertTrue(files.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(files.containsKey("xl/styles.xml"))
        assertTrue(files.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(files.containsKey("xl/worksheets/sheet2.xml"))
        assertTrue(files["xl/workbook.xml"]!!.contains("ملخص"))
        assertTrue(files["xl/worksheets/sheet1.xml"]!!.contains("الدخل"))
        assertTrue(files["xl/worksheets/sheet1.xml"]!!.contains("""t="inlineStr""""))
    }

    @Test
    fun escapesXmlSpecialCharacters() {
        val bytes = XlsxWriter.build(
            listOf(XlsxWriter.Sheet.text("test", listOf(listOf("""a<b&c>"d""""))))
        )
        val sheet = entries(bytes)["xl/worksheets/sheet1.xml"]!!
        assertTrue(sheet.contains("&lt;"))
        assertTrue(sheet.contains("&amp;"))
        assertTrue(sheet.contains("&quot;"))
    }

    @Test
    fun columnNamesAreCorrect() {
        assertEquals("A", XlsxWriter.columnName(0))
        assertEquals("Z", XlsxWriter.columnName(25))
        assertEquals("AA", XlsxWriter.columnName(26))
        assertEquals("AB", XlsxWriter.columnName(27))
    }
}
