package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context
import android.content.res.Configuration
import android.database.MatrixCursor

import androidx.test.platform.app.InstrumentationRegistry

import com.itextpdf.text.pdf.PdfReader
import com.itextpdf.text.pdf.parser.PdfTextExtractor
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

import java.io.File
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PDFDataExporterTest {

    private val alphaMarkers = listOf("qxalpha one", "qxalpha two")
    private val betaMarkers = listOf("qxbeta one", "qxbeta two")
    private val categoryNames = listOf("qxgroceries", "qxtravel", "qxbakery")
    private val categoryMarkers = listOf("qxrow one", "qxrow two", "qxrow three")

    private fun englishContext(): Context {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.ENGLISH)
        return context.createConfigurationContext(configuration)
    }

    private fun cursor(markers: List<String>, leftOut: String?): MatrixCursor {
        val cursor = MatrixCursor(arrayOf(Contract.Transaction.DATE, Contract.Transaction.CATEGORY_NAME,
                Contract.Transaction.MONEY, Contract.Transaction.WALLET_CURRENCY, Contract.Transaction.DIRECTION,
                Contract.Transaction.WALLET_NAME, Contract.Transaction.DESCRIPTION, Contract.Transaction.CONFIRMED,
                Contract.Transaction.COUNT_IN_TOTAL, Contract.Transaction.CATEGORY_SHOW_REPORT,
                Contract.Transaction.CATEGORY_PARENT_SHOW_REPORT, Contract.Transaction.CATEGORY_TAG,
                Contract.Transaction.CATEGORY_ID, Contract.Transaction.CATEGORY_PARENT_ID))
        markers.forEachIndexed { index, marker ->
            val confirmed = if (marker == leftOut) 0 else 1
            cursor.addRow(arrayOf<Any?>("2026-01-15 12:00:00", "Food", 1000L * (index + 1), "EUR",
                    if (index % 2 == 0) Contract.Direction.INCOME else Contract.Direction.EXPENSE, "Wallet",
                    marker, confirmed, 1, 1, null, null, Long.MAX_VALUE - 100, null))
        }
        return cursor
    }

    private fun categoryCursor(): MatrixCursor {
        val cursor = MatrixCursor(arrayOf(Contract.Transaction.DATE, Contract.Transaction.CATEGORY_NAME,
                Contract.Transaction.MONEY, Contract.Transaction.WALLET_CURRENCY, Contract.Transaction.DIRECTION,
                Contract.Transaction.WALLET_NAME, Contract.Transaction.DESCRIPTION, Contract.Transaction.CONFIRMED,
                Contract.Transaction.COUNT_IN_TOTAL, Contract.Transaction.CATEGORY_SHOW_REPORT,
                Contract.Transaction.CATEGORY_PARENT_SHOW_REPORT, Contract.Transaction.CATEGORY_TAG,
                Contract.Transaction.CATEGORY_ID, Contract.Transaction.CATEGORY_PARENT_ID))
        val first = Long.MAX_VALUE - 10
        val second = Long.MAX_VALUE - 11
        val child = Long.MAX_VALUE - 12
        val rows = listOf(Triple(categoryNames[0], first, null), Triple(categoryNames[1], second, null),
                Triple(categoryNames[2], child, first))
        rows.forEachIndexed { index, (name, id, parent) ->
            cursor.addRow(arrayOf<Any?>("2026-01-15 12:00:00", name, 1000L * (index + 1), "EUR", Contract.Direction.EXPENSE,
                    "Wallet", categoryMarkers[index], 1, 1, 1, if (parent == null) null else 1,
                    null, id, parent))
        }
        return cursor
    }

    private fun wallet(id: Long, name: String): Wallet {
        return Wallet(id, name, null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
    }

    private fun readPages(file: File): List<String> {
        val pages = ArrayList<String>()
        val reader = PdfReader(file.path)
        try {
            for (page in 1..reader.numberOfPages) {
                pages.add(PdfTextExtractor.getTextFromPage(reader, page))
            }
        } finally {
            reader.close()
        }
        return pages
    }

    private fun exportThroughTheService(context: Context, parts: PdfReportParts, start: Date): List<String> {
        val folder = File(context.cacheDir, "pdf_service_test")
        folder.mkdirs()
        try {
            val exporter = ImportExportIntentService.exportTransactions(context, DataFormat.PDF, folder, start, null,
                    arrayOf<Wallet?>(wallet(Long.MAX_VALUE - 1, "Alpha")), false, null, parts)
            return readPages(exporter.outputFile)
        } finally {
            folder.deleteRecursively()
        }
    }

    private fun periods(context: Context, start: Date, ends: List<Date>): List<String> {
        return ends.map {
            context.getString(R.string.hint_export_period_range, DateFormatter.getFormattedDate(start),
                    DateFormatter.getFormattedDate(it))
        }
    }

    private fun countOf(text: String, pages: List<String>): Int {
        return Regex(Regex.escape(text)).findAll(pages.joinToString("\n")).count()
    }

    @Test
    fun theServiceGivesTheStartDateAndBothPartsToThePdfExport() {
        val context = englishContext()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val before = Date()
        val pages = exportThroughTheService(context, PdfReportParts(true, false, true), start)
        val periods = periods(context, start, listOf(before, Date()))

        assertEquals(pages.toString(), 2, countOf(context.getString(R.string.message_no_transaction_found), pages))
        assertTrue(pages[0], periods.any { pages[0].contains(it) })
    }

    @Test
    fun theServiceGivesTheStartDateAndTheSummaryAloneToThePdfExport() {
        val context = englishContext()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val before = Date()
        val pages = exportThroughTheService(context, PdfReportParts(true, false, false), start)
        val periods = periods(context, start, listOf(before, Date()))

        assertEquals(pages.toString(), 1, countOf(context.getString(R.string.message_no_transaction_found), pages))
        assertTrue(pages[0], periods.any { pages[0].contains(it) })
    }

    @Test
    fun theServiceGivesTheStartDateAndTheTransactionsAloneToThePdfExport() {
        val context = englishContext()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val before = Date()
        val pages = exportThroughTheService(context, PdfReportParts(false, false, true), start)
        val periods = periods(context, start, listOf(before, Date()))

        assertEquals(pages.toString(), 1, countOf(context.getString(R.string.message_no_transaction_found), pages))
        assertTrue(pages[0], periods.any { pages[0].contains(it) })
    }

    @Test
    fun twoWalletsBecomeOneReportWithTheSummaryFirstAndEveryRowOnce() {
        val context = englishContext()
        val folder = File(context.cacheDir, "pdf_report_test")
        folder.mkdirs()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val exporter = PDFDataExporter(context, folder, start, Date(), PdfReportParts(true, false, true), false)
        val columns = exporter.getColumns(false, null)
        exporter.exportData(cursor(alphaMarkers, null), columns, wallet(Long.MAX_VALUE - 1, "Alpha"))
        exporter.exportData(cursor(betaMarkers, betaMarkers[1]), columns, wallet(Long.MAX_VALUE - 2, "Beta"))
        exporter.close()

        val file = exporter.outputFile
        assertTrue(file.path, file.isFile)
        assertEquals("%PDF", String(file.readBytes().copyOf(4), Charsets.US_ASCII))
        val pages = ArrayList<String>()
        val reader = PdfReader(file.path)
        try {
            for (page in 1..reader.numberOfPages) {
                pages.add(PdfTextExtractor.getTextFromPage(reader, page))
            }
        } finally {
            reader.close()
        }

        assertTrue(pages[0], pages[0].lines().first().contains("Alpha, Beta"))
        for (label in listOf(R.string.hint_incomes, R.string.hint_expenses, R.string.hint_transfers,
                R.string.hint_net_incomes, R.string.hint_export_gray_amounts)) {
            assertTrue(pages[0], pages[0].contains(context.getString(label)))
        }
        val document = pages.joinToString("\n")
        for (marker in alphaMarkers + betaMarkers) {
            assertEquals(marker, 1, Regex(Regex.escape(marker)).findAll(document).count())
        }
    }

    @Test
    fun theFirstWalletStartsOnTheFirstPageUnderTheReportHeaderWhenTheSummaryIsOff() {
        val context = englishContext()
        val folder = File(context.cacheDir, "pdf_report_test")
        folder.mkdirs()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val end = Date()
        val exporter = PDFDataExporter(context, folder, start, end, PdfReportParts(false, false, true), false)
        val columns = exporter.getColumns(false, null)
        exporter.exportData(cursor(alphaMarkers, null), columns, wallet(Long.MAX_VALUE - 1, "Alpha"))
        exporter.exportData(cursor(betaMarkers, null), columns, wallet(Long.MAX_VALUE - 2, "Beta"))
        exporter.close()

        val pages = readPages(exporter.outputFile)

        val period = context.getString(R.string.hint_export_period_range,
                DateFormatter.getFormattedDate(start), DateFormatter.getFormattedDate(end))
        assertTrue(pages[0], pages[0].lines().first().contains("Alpha, Beta"))
        assertTrue(pages[0], pages[0].contains(period))
        assertTrue(pages[0], pages[0].lines().any { it.trim() == "Alpha" })
        for (marker in alphaMarkers) {
            assertTrue(pages[0], pages[0].contains(marker))
        }
        for (page in pages) {
            assertTrue(page, (alphaMarkers + betaMarkers).any { page.contains(it) })
        }
        val document = pages.joinToString("\n")
        for (marker in alphaMarkers + betaMarkers) {
            assertEquals(marker, 1, Regex(Regex.escape(marker)).findAll(document).count())
        }
    }

    @Test
    fun aSingleWalletIsTitledOnceOnTheFirstPageWhenTheSummaryIsOff() {
        val context = englishContext()
        val folder = File(context.cacheDir, "pdf_report_test")
        folder.mkdirs()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val exporter = PDFDataExporter(context, folder, start, Date(), PdfReportParts(false, false, true), false)
        val columns = exporter.getColumns(false, null)
        exporter.exportData(cursor(alphaMarkers, null), columns, wallet(Long.MAX_VALUE - 1, "Alpha"))
        exporter.close()

        val pages = readPages(exporter.outputFile)

        assertEquals(pages[0], 1, Regex("Alpha").findAll(pages[0]).count())
        for (marker in alphaMarkers) {
            assertTrue(pages[0], pages[0].contains(marker))
        }
    }

    @Test
    fun theCategoriesPartFollowsTheSummaryOnItsOwnPageAndNamesEachCategory() {
        val context = englishContext()
        val folder = File(context.cacheDir, "pdf_report_test")
        folder.mkdirs()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val exporter = PDFDataExporter(context, folder, start, Date(), PdfReportParts(true, true, true), false)
        val columns = exporter.getColumns(false, null)
        exporter.exportData(categoryCursor(), columns, wallet(Long.MAX_VALUE - 1, "Alpha"))
        exporter.close()

        val pages = readPages(exporter.outputFile)

        assertTrue(pages[0], pages[0].lines().first().contains("Alpha"))
        for (label in listOf(R.string.hint_incomes, R.string.hint_expenses, R.string.hint_transfers, R.string.hint_net_incomes)) {
            assertTrue(pages[0], pages[0].contains(context.getString(label)))
        }
        val categoriesPage = pages[1]
        assertTrue(categoriesPage, categoriesPage.contains(context.getString(R.string.hint_export_categories)))
        for (name in categoryNames) {
            assertTrue(categoriesPage, categoriesPage.contains(name))
            assertFalse(pages[0], pages[0].contains(name))
        }
        val document = pages.joinToString("\n")
        for (marker in categoryMarkers) {
            assertEquals(marker, 1, Regex(Regex.escape(marker)).findAll(document).count())
        }
    }

    @Test
    fun theServiceGivesTheStartDateAndTheCategoriesAloneToThePdfExport() {
        val context = englishContext()
        val start = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 1) }.time
        val before = Date()
        val pages = exportThroughTheService(context, PdfReportParts(false, true, false), start)
        val periods = periods(context, start, listOf(before, Date()))

        assertEquals(pages.toString(), 1, pages.size)
        assertEquals(pages.toString(), 1, countOf(context.getString(R.string.message_no_transaction_found), pages))
        assertTrue(pages[0], periods.any { pages[0].contains(it) })
        assertTrue(pages[0], pages[0].contains(context.getString(R.string.hint_export_categories)))
    }
}
