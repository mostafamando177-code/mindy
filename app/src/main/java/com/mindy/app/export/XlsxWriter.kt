package com.mindy.app.export

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * كاتب ملفات XLSX بسيط يعمل بدون إنترنت أو مكتبات خارجية.
 * يستخدم Inline Strings لتفادي الحاجة إلى جدول النصوص المشتركة.
 */
object XlsxWriter {

    /**
     * خلية في الشيت: نص أو رقم. الأرقام بتتكتب كأرقام حقيقية (t="n") عشان تتجمع وتتفرز،
     * والعناوين والملاحظات بتفضل نص. البنّاءات بتخلي الكتابة العادية لسه سهلة.
     */
    sealed class Cell {
        data class Text(val value: String) : Cell()
        data class Number(val value: Double) : Cell()

        companion object {
            fun of(value: String): Cell = Text(value)
            fun of(value: Int): Cell = Number(value.toDouble())
            fun of(value: Long): Cell = Number(value.toDouble())
            fun of(value: Double): Cell = Number(value)
        }
    }

    data class Sheet(val name: String, val rows: List<List<Cell>>) {
        companion object {
            /** ورقة نصية بحتة (عناوين، ملاحظات) من غير أي تحويل. */
            fun text(name: String, rows: List<List<String>>): Sheet =
                Sheet(name, rows.map { row -> row.map { Cell.Text(it) } })
        }
    }

    fun build(sheets: List<Sheet>): ByteArray {
        require(sheets.isNotEmpty()) { "لا توجد أوراق للتصدير" }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            put(zip, "[Content_Types].xml", contentTypes(sheets.size))
            put(zip, "_rels/.rels", rootRels())
            put(zip, "xl/workbook.xml", workbook(sheets))
            put(zip, "xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
            put(zip, "xl/styles.xml", styles())
            sheets.forEachIndexed { index, sheet ->
                put(zip, "xl/worksheets/sheet${index + 1}.xml", sheetXml(sheet))
            }
        }
        return out.toByteArray()
    }

    private fun put(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypes(count: Int): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        sb.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        sb.append("""<Default Extension="xml" ContentType="application/xml"/>""")
        sb.append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        sb.append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..count) {
            sb.append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        sb.append("</Types>")
        return sb.toString()
    }

    private fun rootRels(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun workbook(sheets: List<Sheet>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" """)
        sb.append("""xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        sheets.forEachIndexed { index, sheet ->
            val safeName = escape(sheet.name.take(31))
            sb.append("""<sheet name="$safeName" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        sb.append("</sheets></workbook>")
        return sb.toString()
    }

    private fun workbookRels(count: Int): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..count) {
            sb.append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        sb.append("""<Relationship Id="rId${count + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        sb.append("</Relationships>")
        return sb.toString()
    }

    private fun styles(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="1"><font><sz val="11"/><name val="Arial"/></font></fonts>""" +
            """<fills count="1"><fill><patternFill patternType="none"/></fill></fills>""" +
            """<borders count="1"><border/></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>""" +
            """</styleSheet>"""

    private fun sheetXml(sheet: Sheet): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        sheet.rows.forEachIndexed { rowIndex, row ->
            val rowNumber = rowIndex + 1
            sb.append("""<row r="$rowNumber">""")
            row.forEachIndexed { columnIndex, cell ->
                val ref = columnName(columnIndex) + rowNumber
                when (cell) {
                    is Cell.Text -> {
                        if (cell.value.isEmpty()) return@forEachIndexed
                        sb.append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">""")
                        sb.append(escape(cell.value))
                        sb.append("</t></is></c>")
                    }
                    is Cell.Number -> {
                        // الرقم بيتكتب زي ما هو بفاصلة عشرية نقطية (صيغة XLSX)، والصف المالي بيتجمع عادي.
                        val text = if (cell.value == Math.floor(cell.value) && !cell.value.isInfinite()) {
                            cell.value.toLong().toString()
                        } else {
                            String.format(java.util.Locale.US, "%.2f", cell.value)
                        }
                        sb.append("""<c r="$ref" t="n"><v>""")
                        sb.append(text)
                        sb.append("</v></c>")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    fun columnName(index: Int): String {
        var value = index
        val sb = StringBuilder()
        while (true) {
            sb.insert(0, ('A' + (value % 26)))
            value = value / 26 - 1
            if (value < 0) break
        }
        return sb.toString()
    }

    fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
