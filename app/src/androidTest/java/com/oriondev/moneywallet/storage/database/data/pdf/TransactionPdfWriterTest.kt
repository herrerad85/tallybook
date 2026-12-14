package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context
import android.content.res.Configuration

import androidx.test.platform.app.InstrumentationRegistry

import com.itextpdf.text.pdf.PdfReader
import com.itextpdf.text.pdf.parser.PdfTextExtractor
import com.oriondev.moneywallet.R

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

import java.io.File
import java.util.Locale

class TransactionPdfWriterTest {

    private val rowCount = 120
    private val longNoteRow = 40

    private fun englishContext(): Context {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.ENGLISH)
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

    @Test
    fun everyRowIsWrittenOnceAndTheHeaderIsOnEveryPage() {
        val context = englishContext()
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
}
