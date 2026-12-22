package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context
import android.content.res.Configuration

import androidx.test.platform.app.InstrumentationRegistry

import com.itextpdf.text.pdf.PdfReader
import com.itextpdf.text.pdf.parser.ImageRenderInfo
import com.itextpdf.text.pdf.parser.PdfReaderContentParser
import com.itextpdf.text.pdf.parser.PdfTextExtractor
import com.itextpdf.text.pdf.parser.RenderListener
import com.itextpdf.text.pdf.parser.TextRenderInfo
import com.itextpdf.text.pdf.parser.Vector
import com.oriondev.moneywallet.R

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

class TransactionPdfWriterTest {

    private val rowCount = 120
    private val longNoteRow = 40

    private fun localeContext(locale: Locale): Context {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        return context.createConfigurationContext(configuration)
    }

    private fun marker(row: Int): String {
        return String.format(Locale.ROOT, "row %04d", row + 1)
    }

    private fun buildTable(headers: List<String>): TransactionTable {
        val columns = listOf(TableColumn(headers[0], true), TableColumn(headers[1], false),
                TableColumn(headers[2], true), TableColumn(headers[3], false), TableColumn(headers[4], false))
        val categories = listOf("Groceries", "خواربار", "പലചരക്ക്", "杂货")
        val notes = listOf("", "یادداشت برای خرید هفته", "ആഴ്ചയിലെ വാങ്ങലിന്റെ കുറിപ്പ്", "本周购物的备注")
        val longNote = List(200) { "a note that keeps going" }.joinToString(" ")
        val rows = List(rowCount) { row ->
            val direction = if (row % 2 == 0) AmountDirection.EXPENSE else AmountDirection.INCOME
            listOf(TableCell("12/12/2026", null),
                    TableCell(categories[row % categories.size], null),
                    TableCell(if (direction == AmountDirection.EXPENSE) "€ -12.50" else "€ 300.00", direction),
                    TableCell(marker(row), null),
                    TableCell(if (row == longNoteRow) longNote else notes[row % notes.size], null))
        }
        return TransactionTable(columns, rows)
    }

    private fun writeCategoryReport(context: Context, parentName: String, childName: String, file: File) {
        val rows = listOf(CategoryRow(CategoryRowKind.PARENT, parentName, null, null, 0f),
                CategoryRow(CategoryRowKind.CHILD, childName, null, null, 0f))
        val report = PdfReport("Report", "December 2026", "Generated today", listOf(SummaryLine("Total", null, false)),
                CategoryPart("Categories", rows), emptyList())
        TransactionPdfWriter(context).writeReport(report, file)
    }

    private fun lineEdgesTopToBottom(file: File, page: Int): List<ClosedFloatingPointRange<Float>> {
        val edges = sortedMapOf<Int, ClosedFloatingPointRange<Float>>(compareByDescending { it })
        val reader = PdfReader(file.path)
        try {
            PdfReaderContentParser(reader).processContent(page, object : RenderListener {
                override fun renderText(renderInfo: TextRenderInfo) {
                    val start = renderInfo.baseline.startPoint
                    val end = renderInfo.baseline.endPoint
                    val left = minOf(start.get(Vector.I1), end.get(Vector.I1))
                    val right = maxOf(start.get(Vector.I1), end.get(Vector.I1))
                    val y = start.get(Vector.I2).roundToInt()
                    val known = edges[y]
                    edges[y] = if (known == null) left..right else minOf(known.start, left)..maxOf(known.endInclusive, right)
                }

                override fun beginTextBlock() {}

                override fun endTextBlock() {}

                override fun renderImage(renderInfo: ImageRenderInfo) {}
            })
        } finally {
            reader.close()
        }
        return edges.values.toList()
    }

    @Test
    fun everyRowIsWrittenOnceAndTheHeaderIsOnEveryPage() {
        val context = localeContext(Locale.ENGLISH)
        val headers = listOf(R.string.hint_date, R.string.hint_category, R.string.hint_money,
                R.string.hint_description, R.string.hint_note).map { context.getString(it) }
        val file = File(context.cacheDir, "transaction_table.pdf")
        val writer = TransactionPdfWriter(context)
        writer.writeTable(context.getString(R.string.hint_unknown), buildTable(headers), List(rowCount) { true })
        writer.writeAndClose(file)

        val pages = ArrayList<String>()
        val reader = PdfReader(file.path)
        try {
            for (page in 1..reader.numberOfPages) {
                pages.add(PdfTextExtractor.getTextFromPage(reader, page))
            }
        } finally {
            reader.close()
        }

        assertTrue(pages.size.toString(), pages.size >= 3)
        for (page in pages) {
            for (header in headers) {
                assertTrue(header + " in " + page, page.contains(header))
            }
        }
        val document = pages.joinToString("\n")
        for (row in 0 until rowCount) {
            assertEquals(marker(row), 1, Regex(Regex.escape(marker(row))).findAll(document).count())
        }
    }

    @Test
    fun aLatinChildIsIndentedFromTheLeftUnderPersian() {
        val context = localeContext(Locale.forLanguageTag("fa"))
        val file = File(context.cacheDir, "latin_child_under_persian.pdf")
        writeCategoryReport(context, "Food", "Fruit", file)
        val lines = try {
            lineEdgesTopToBottom(file, 2)
        } finally {
            file.delete()
        }

        assertEquals(lines.toString(), 3, lines.size)
        val parent = lines[1]
        val child = lines[2]
        assertTrue("parent $parent child $child", child.start - parent.start >= 8f)
    }

    @Test
    fun aPersianChildIsIndentedFromTheRightUnderEnglish() {
        val context = localeContext(Locale.ENGLISH)
        val file = File(context.cacheDir, "persian_child_under_english.pdf")
        writeCategoryReport(context, "خوراک", "میوه", file)
        val lines = try {
            lineEdgesTopToBottom(file, 2)
        } finally {
            file.delete()
        }

        assertEquals(lines.toString(), 3, lines.size)
        val parent = lines[1]
        val child = lines[2]
        assertTrue("parent $parent child $child", parent.endInclusive - child.endInclusive >= 8f)
    }

    private fun pagesOfCategoryReport(context: Context, rows: List<CategoryRow>, file: File): List<String> {
        val report = PdfReport("Report", "December 2026", "Generated today", listOf(SummaryLine("Total", null, false)),
                CategoryPart("Categories", rows), emptyList())
        TransactionPdfWriter(context).writeReport(report, file)
        try {
            val reader = PdfReader(file.path)
            try {
                return (1..reader.numberOfPages).map { PdfTextExtractor.getTextFromPage(reader, it) }
            } finally {
                reader.close()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun aParentIsOnTheSamePageAsItsFirstChild() {
        val context = localeContext(Locale.ENGLISH)
        val numbers = (1..120).map { String.format(Locale.ROOT, "%03d", it) }
        val pairs = numbers.flatMap {
            listOf(CategoryRow(CategoryRowKind.PARENT, "Parent $it", null, null, 0f),
                    CategoryRow(CategoryRowKind.CHILD, "Child $it", null, null, 0f))
        }
        val reports = listOf(
                pagesOfCategoryReport(context, pairs, File(context.cacheDir, "parents_at_even_rows.pdf")),
                pagesOfCategoryReport(context, listOf(CategoryRow(CategoryRowKind.PARENT, "Parent 000", null, null, 0f)) + pairs,
                        File(context.cacheDir, "parents_at_odd_rows.pdf")))

        for (pages in reports) {
            val document = pages.joinToString("\n")
            for (number in numbers) {
                val parentPages = pages.indices.filter { pages[it].contains("Parent $number") }
                val childPages = pages.indices.filter { pages[it].contains("Child $number") }
                assertEquals("Parent $number", 1, Regex(Regex.escape("Parent $number")).findAll(document).count())
                assertEquals("Child $number", 1, Regex(Regex.escape("Child $number")).findAll(document).count())
                assertEquals("Parent $number and Child $number", parentPages, childPages)
            }
        }
        assertEquals(1, Regex(Regex.escape("Parent 000")).findAll(reports[1].joinToString("\n")).count())
    }

    private fun writeTableAndCategoryReport(context: Context, writer: TransactionPdfWriter, file: File) {
        val headers = listOf(R.string.hint_date, R.string.hint_category, R.string.hint_money,
                R.string.hint_description, R.string.hint_note).map { context.getString(it) }
        val rows = listOf(CategoryRow(CategoryRowKind.PARENT, "Food", TableCell("€ -12.50", AmountDirection.EXPENSE), "100%", 1f),
                CategoryRow(CategoryRowKind.CHILD, "Fruit", TableCell("€ -12.50", AmountDirection.EXPENSE), "100%", 1f))
        val report = PdfReport("Report", "December 2026", "Generated today",
                listOf(SummaryLine("Total", TableCell("€ 300.00", AmountDirection.INCOME), false)),
                CategoryPart("Categories", rows),
                listOf(ReportSection(context.getString(R.string.hint_unknown), buildTable(headers), List(rowCount) { true }, null)))
        writer.writeReport(report, file)
    }

    private fun pageSizes(file: File): List<Pair<Float, Float>> {
        val reader = PdfReader(file.path)
        try {
            return (1..reader.numberOfPages).map { reader.getPageSize(it).width to reader.getPageSize(it).height }
        } finally {
            reader.close()
        }
    }

    @Test
    fun everyPageOfALandscapeReportIs842WideAnd595High() {
        val context = localeContext(Locale.ENGLISH)
        val file = File(context.cacheDir, "landscape_report.pdf")
        val sizes = try {
            writeTableAndCategoryReport(context, TransactionPdfWriter(context, true), file)
            pageSizes(file)
        } finally {
            file.delete()
        }

        assertTrue(sizes.size.toString(), sizes.size >= 3)
        for ((width, height) in sizes) {
            assertEquals(842f, width, 0.5f)
            assertEquals(595f, height, 0.5f)
        }
    }

    @Test
    fun everyPageOfADefaultReportIs595WideAnd842High() {
        val context = localeContext(Locale.ENGLISH)
        val file = File(context.cacheDir, "portrait_report.pdf")
        val sizes = try {
            writeTableAndCategoryReport(context, TransactionPdfWriter(context), file)
            pageSizes(file)
        } finally {
            file.delete()
        }

        assertTrue(sizes.size.toString(), sizes.size >= 3)
        for ((width, height) in sizes) {
            assertEquals(595f, width, 0.5f)
            assertEquals(842f, height, 0.5f)
        }
    }

    @Test
    fun theWidestLineOnTheFirstLandscapePageEndsBeyondThePortraitWidth() {
        val context = localeContext(Locale.ENGLISH)
        val file = File(context.cacheDir, "landscape_first_page.pdf")
        val lines = try {
            writeTableAndCategoryReport(context, TransactionPdfWriter(context, true), file)
            lineEdgesTopToBottom(file, 1)
        } finally {
            file.delete()
        }

        val widest = lines.maxByOrNull { it.endInclusive - it.start }
        assertTrue(lines.toString(), widest != null && widest.endInclusive > 595f)
    }

    private fun everyColumnPage(landscape: Boolean): String {
        val context = localeContext(Locale.ENGLISH)
        val headers = listOf(R.string.hint_date, R.string.hint_category, R.string.hint_money, R.string.hint_wallet,
                R.string.hint_description, R.string.hint_event, R.string.hint_people, R.string.hint_place,
                R.string.hint_note, R.string.hint_balance).map { context.getString(it) }
        val columns = headers.mapIndexed { index, header -> TableColumn(header, index == 0 || index == 2 || index == 9) }
        val row = listOf(TableCell("12/12/2026", null), TableCell("Self-employed", null),
                TableCell("€ -12.50", AmountDirection.EXPENSE), TableCell("Checking", null), TableCell("Paycheck", null),
                TableCell("", null), TableCell("", null), TableCell("", null), TableCell("", null), TableCell("€ 1,000.00", null))
        val file = File(context.cacheDir, "whole_words_$landscape.pdf")
        try {
            val writer = TransactionPdfWriter(context, landscape)
            writer.writeTable("Report", TransactionTable(columns, listOf(row)), listOf(true))
            writer.writeAndClose(file)
            val reader = PdfReader(file.path)
            try {
                return PdfTextExtractor.getTextFromPage(reader, 1)
            } finally {
                reader.close()
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun wordsStayWholeWithEveryOptionalColumnOn() {
        for (landscape in listOf(true, false)) {
            val page = everyColumnPage(landscape)
            for (word in listOf("Category", "Description", "Self-employed", "Checking", "Paycheck")) {
                assertTrue("$word in $page", page.contains(word))
            }
        }
    }
}
