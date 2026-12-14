package com.astrix.badge.data.export

import com.astrix.badge.data.local.Category
import com.astrix.badge.data.local.MonthCategoryTotal
import com.astrix.badge.data.util.CurrencyStore
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// One line of the year summary: a month, or the total row
class YearSummaryRow(
    val label: String,
    val values: List<Double>,   // one amount per category column
    val total: Double,
    val count: Int
)

class YearSummaryTable(
    val year: Int,
    val columns: List<String>,  // category names
    val rows: List<YearSummaryRow>, // January to December
    val totals: YearSummaryRow
)

// Builds the table from the per-month, per-category totals the list screen already has
fun buildYearSummary(
    year: Int,
    data: List<MonthCategoryTotal>,
    categories: List<Category>
): YearSummaryTable {
    val known = categories.map { it.id }.toSet()
    // A category that no longer exists is counted under "No category"
    fun keyOf(id: Long?): Long? = if (id != null && id in known) id else null

    val inYear = data.filter { it.month.startsWith("$year-") }
    val usedKeys = inYear.map { keyOf(it.categoryId) }.toSet()

    val columnIds = mutableListOf<Long?>()
    categories.forEach { if (it.id in usedKeys) columnIds.add(it.id) }
    if (null in usedKeys) columnIds.add(null)

    val columns = columnIds.map { id ->
        if (id == null) "No category" else categories.first { it.id == id }.name
    }

    val months = (1..12).map { m ->
        val key = String.format(Locale.US, "%d-%02d", year, m)
        val monthRows = inYear.filter { it.month == key }
        val values = columnIds.map { id ->
            monthRows.filter { keyOf(it.categoryId) == id }.sumOf { it.total }
        }
        YearSummaryRow(
            label = Month.of(m).getDisplayName(TextStyle.FULL, Locale.getDefault()),
            values = values,
            total = values.sum(),
            count = monthRows.sumOf { it.expenseCount }
        )
    }
    val totals = YearSummaryRow(
        label = "Total",
        values = columnIds.indices.map { i -> months.sumOf { it.values[i] } },
        total = months.sumOf { it.total },
        count = months.sumOf { it.count }
    )
    return YearSummaryTable(year, columns, months, totals)
}

private fun plainNumber(value: Double): String = BigDecimal.valueOf(value).toPlainString()

// CSV. The BOM makes Excel read emoji and accents correctly.
fun buildYearCsv(table: YearSummaryTable, bom: Boolean): String {
    fun cell(text: String): String =
        if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + text.replace("\"", "\"\"") + "\""
        } else text

    fun amount(v: Double): String = String.format(Locale.US, "%.2f", v)

    val sb = StringBuilder()
    if (bom) sb.append('\uFEFF')
    sb.append(cell("Month"))
    table.columns.forEach { sb.append(',').append(cell(it)) }
    sb.append(',').append(cell("Total (" + CurrencyStore.symbol + ")")).append(",Expenses\r\n")
    (table.rows + table.totals).forEach { r ->
        sb.append(cell(r.label))
        r.values.forEach { sb.append(',').append(amount(it)) }
        sb.append(',').append(amount(r.total)).append(',').append(r.count).append("\r\n")
    }
    return sb.toString()
}

private fun xmlText(text: String): String =
    text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun inlineText(ref: String, text: String, style: Int = 0): String =
    "<c r=\"$ref\" s=\"$style\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
            xmlText(text) + "</t></is></c>"

// Column letters: 0 = A, 25 = Z, 26 = AA ...
private fun columnLetters(index: Int): String {
    var n = index
    var s = ""
    do {
        s = ('A' + n % 26) + s
        n = n / 26 - 1
    } while (n >= 0)
    return s
}

// Excel (.xlsx): header row frozen, amounts as real numbers, total row in bold
fun buildYearXlsx(table: YearSummaryTable): ByteArray {
    val head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
    val main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    val rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    val pkgRel = "http://schemas.openxmlformats.org/package/2006/relationships"

    val columnCount = table.columns.size + 3 // Month + categories + Total + Expenses
    val sheet = StringBuilder()
    sheet.append(head)
    sheet.append("<worksheet xmlns=\"$main\">")
    sheet.append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
    sheet.append("<cols><col min=\"1\" max=\"1\" width=\"16\" customWidth=\"1\"/>")
    sheet.append("<col min=\"2\" max=\"$columnCount\" width=\"14\" customWidth=\"1\"/></cols>")
    sheet.append("<sheetData><row r=\"1\">")

    val headers = listOf("Month") + table.columns +
            listOf("Total (" + CurrencyStore.symbol + ")", "Expenses")
    headers.forEachIndexed { i, h -> sheet.append(inlineText(columnLetters(i) + "1", h, 1)) }
    sheet.append("</row>")

    (table.rows + table.totals).forEachIndexed { index, r ->
        val n = index + 2
        val isTotal = r === table.totals
        val moneyStyle = if (isTotal) 3 else 2
        sheet.append("<row r=\"$n\">")
        sheet.append(inlineText("A$n", r.label, if (isTotal) 1 else 0))
        r.values.forEachIndexed { i, v ->
            sheet.append("<c r=\"${columnLetters(i + 1)}$n\" s=\"$moneyStyle\"><v>${plainNumber(v)}</v></c>")
        }
        sheet.append("<c r=\"${columnLetters(table.columns.size + 1)}$n\" s=\"$moneyStyle\"><v>${plainNumber(r.total)}</v></c>")
        sheet.append("<c r=\"${columnLetters(table.columns.size + 2)}$n\" s=\"${if (isTotal) 1 else 0}\"><v>${r.count}</v></c>")
        sheet.append("</row>")
    }
    sheet.append("</sheetData></worksheet>")

    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        fun add(name: String, text: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        add(
            "[Content_Types].xml",
            head + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                    "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                    "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                    "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                    "</Types>"
        )
        add(
            "_rels/.rels",
            "$head<Relationships xmlns=\"$pkgRel\"><Relationship Id=\"rId1\" Type=\"$rel/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"
        )
        add(
            "xl/workbook.xml",
            head + "<workbook xmlns=\"$main\" xmlns:r=\"$rel\"><sheets><sheet name=\"Year ${table.year}\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"
        )
        add(
            "xl/_rels/workbook.xml.rels",
            head + "<Relationships xmlns=\"$pkgRel\">" +
                    "<Relationship Id=\"rId1\" Type=\"$rel/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                    "<Relationship Id=\"rId2\" Type=\"$rel/styles\" Target=\"styles.xml\"/></Relationships>"
        )
        // Styles: 0 normal, 1 bold, 2 amount, 3 bold amount
        add(
            "xl/styles.xml",
            head + "<styleSheet xmlns=\"$main\">" +
                    "<numFmts count=\"1\"><numFmt numFmtId=\"166\" formatCode=\"#,##0.00\"/></numFmts>" +
                    "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
                    "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
                    "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
                    "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                    "<cellXfs count=\"4\">" +
                    "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
                    "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
                    "<xf numFmtId=\"166\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
                    "<xf numFmtId=\"166\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\"/>" +
                    "</cellXfs></styleSheet>"
        )
        add("xl/worksheets/sheet1.xml", sheet.toString())
    }
    return out.toByteArray()
}
