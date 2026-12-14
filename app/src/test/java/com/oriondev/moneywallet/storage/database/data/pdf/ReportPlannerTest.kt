package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context
import android.database.MatrixCursor

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

@RunWith(RobolectricTestRunner::class)
class ReportPlannerTest {

    private class Row(val description: String, val currency: String, val money: Long, val direction: Int,
                      val confirmed: Int)

    private lateinit var mContext: Context
    private val mCash = Wallet(9001L, "Cash", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
    private val mBank = Wallet(9002L, "Bank", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
    }

    private fun cursor(vararg rows: Row): MatrixCursor {
        val cursor = MatrixCursor(arrayOf(Contract.Transaction.DATE, Contract.Transaction.CATEGORY_NAME,
                Contract.Transaction.MONEY, Contract.Transaction.WALLET_CURRENCY, Contract.Transaction.DIRECTION,
                Contract.Transaction.WALLET_NAME, Contract.Transaction.DESCRIPTION, Contract.Transaction.CONFIRMED,
                Contract.Transaction.COUNT_IN_TOTAL, Contract.Transaction.CATEGORY_SHOW_REPORT,
                Contract.Transaction.CATEGORY_PARENT_SHOW_REPORT, Contract.Transaction.CATEGORY_TAG))
        for (row in rows) {
            cursor.addRow(arrayOf<Any?>("2026-01-15 12:00:00", "Food", row.money, row.currency, row.direction, "Cash",
                    row.description, row.confirmed, 1, 1, null, null))
        }
        return cursor
    }

    private fun income(money: Long, currency: String = "EUR"): Row {
        return Row("income", currency, money, Contract.Direction.INCOME, 1)
    }

    private fun expense(money: Long): Row {
        return Row("expense", "EUR", money, Contract.Direction.EXPENSE, 1)
    }

    private fun unconfirmed(money: Long): Row {
        return Row("unconfirmed", "EUR", money, Contract.Direction.EXPENSE, 0)
    }

    private fun exporter(parts: PdfReportParts, startDate: Date? = null, endDate: Date = Date()): PDFDataExporter {
        return PDFDataExporter(mContext, mContext.cacheDir, startDate, endDate, parts)
    }

    private fun PDFDataExporter.export(cursor: MatrixCursor, vararg wallets: Wallet): PDFDataExporter {
        exportData(cursor, getColumns(true, null), *wallets)
        return this
    }

    private fun texts(report: PdfReport): List<String> {
        return report.summary.map { it.text }
    }

    private fun string(id: Int): String {
        return mContext.getString(id)
    }

    private val figureLabels: List<String>
        get() = listOf(R.string.hint_incomes, R.string.hint_expenses, R.string.hint_transfers, R.string.hint_net_incomes).map { string(it) }

    @Test
    fun theSummaryAloneHoldsTheFiguresAndNoTable() {
        val report = exporter(PdfReportParts.SUMMARY).export(cursor(income(30000L), expense(5000L), unconfirmed(700L)), mCash)
                .planReport()

        assertEquals(figureLabels, texts(report))
        assertEquals(listOf("€ 300.00", "€ 50.00", "€ 0.00", "€ 250.00"), report.summary.map { it.amount!!.text })
        assertEquals(listOf(AmountDirection.INCOME, AmountDirection.EXPENSE, null, AmountDirection.INCOME),
                report.summary.map { it.amount!!.amountDirection })
        assertTrue(report.sections.isEmpty())
    }

    @Test
    fun aNegativeNetIsMarkedAsAnExpense() {
        val report = exporter(PdfReportParts.SUMMARY).export(cursor(income(100L), expense(5000L)), mCash).planReport()

        assertEquals(AmountDirection.EXPENSE, report.summary.last().amount!!.amountDirection)
    }

    @Test
    fun theTransactionsAloneHoldOneSectionPerExportAndNoSummary() {
        val report = exporter(PdfReportParts.TRANSACTIONS)
                .export(cursor(income(30000L), unconfirmed(700L)), mCash)
                .export(cursor(expense(5000L)), mBank)
                .planReport()

        assertTrue(report.summary.isEmpty())
        assertEquals(listOf("Cash", "Bank"), report.sections.map { it.title })
        assertEquals(listOf(listOf(true, true), listOf(true)), report.sections.map { it.counted })
        assertEquals(listOf(null, null), report.sections.map { it.emptyMessage })
    }

    @Test
    fun bothPartsWithALeftOutRowEndTheSummaryWithTheGrayLegend() {
        val report = exporter(PdfReportParts.SUMMARY_AND_TRANSACTIONS)
                .export(cursor(income(30000L), unconfirmed(700L)), mCash).planReport()

        assertEquals(figureLabels + string(R.string.hint_export_gray_amounts), texts(report))
        assertNull(report.summary.last().amount)
        assertEquals(1, report.sections.size)
    }

    @Test
    fun aLeftOutRowIsMarkedNotCountedOnlyWhenTheSummaryIsOn() {
        val transactionsOnly = exporter(PdfReportParts.TRANSACTIONS)
                .export(cursor(income(30000L), unconfirmed(700L)), mCash).planReport()
        val bothParts = exporter(PdfReportParts.SUMMARY_AND_TRANSACTIONS)
                .export(cursor(income(30000L), unconfirmed(700L)), mCash).planReport()

        assertEquals(listOf(true, true), transactionsOnly.sections.single().counted)
        assertEquals(listOf(true, false), bothParts.sections.single().counted)
    }

    @Test
    fun theGrayLegendNeedsBothPartsAndALeftOutRow() {
        val summaryOnly = exporter(PdfReportParts.SUMMARY).export(cursor(income(30000L), unconfirmed(700L)), mCash).planReport()
        val nothingLeftOut = exporter(PdfReportParts.SUMMARY_AND_TRANSACTIONS).export(cursor(income(30000L)), mCash).planReport()

        assertEquals(figureLabels, texts(summaryOnly))
        assertEquals(figureLabels, texts(nothingLeftOut))
    }

    @Test
    fun anEmptyRangeSaysSoInTheSummaryAndInTheWalletSectionAndStillPrintsTheBalances() {
        val ledger = ReportLedger(mContext)
        val checking = Wallet(ledger.checking, "Checking", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)

        val report = exporter(PdfReportParts.SUMMARY_AND_TRANSACTIONS).export(cursor(), checking).planReport()

        val noTransaction = string(R.string.message_no_transaction_found)
        assertEquals(listOf(noTransaction, "Checking", string(R.string.hint_export_balance_start),
                string(R.string.hint_export_balance_end)), texts(report))
        assertEquals(listOf(false, true, false, false), report.summary.map { it.heading })
        assertEquals(noTransaction, report.sections.single().emptyMessage)
        assertEquals("Checking", report.sections.single().title)
    }

    @Test
    fun theCurrencyCodeHeadsItsFiguresOnlyWithTwoOrMoreCurrencies() {
        val oneCurrency = exporter(PdfReportParts.SUMMARY).export(cursor(income(100L), expense(50L)), mCash).planReport()
        val twoCurrencies = exporter(PdfReportParts.SUMMARY).export(cursor(income(100L, "JPY"), expense(50L)), mCash).planReport()

        assertTrue(oneCurrency.summary.none { it.heading })
        assertEquals(listOf("EUR") + figureLabels + "JPY" + figureLabels, texts(twoCurrencies))
        assertEquals(listOf(0, 5), twoCurrencies.summary.indices.filter { twoCurrencies.summary[it].heading })
    }

    @Test
    fun theHeaderJoinsTheWalletNamesAndPrintsThePeriodAndTheDayItWasMade() {
        val start = ReportLedger.dayStart(30)
        val end = ReportLedger.dayStart(2)
        val withStart = exporter(PdfReportParts.SUMMARY, start, end).export(cursor(income(100L)), mCash)
                .export(cursor(), mBank).planReport()
        val withoutStart = exporter(PdfReportParts.SUMMARY, null, end).export(cursor(income(100L)), mCash, mBank).planReport()
        val noWallet = exporter(PdfReportParts.SUMMARY, null, end).export(cursor(income(100L))).planReport()

        assertEquals("Cash, Bank", withStart.title)
        assertEquals("Cash, Bank", withoutStart.title)
        assertEquals(string(R.string.hint_unknown), noWallet.title)
        assertEquals(mContext.getString(R.string.hint_export_period_range, DateFormatter.getFormattedDate(start),
                DateFormatter.getFormattedDate(end)), withStart.period)
        assertEquals(mContext.getString(R.string.hint_export_period_up_to, DateFormatter.getFormattedDate(end)), withoutStart.period)
        assertEquals(mContext.getString(R.string.hint_export_generated_on, DateFormatter.getFormattedDate(Date())), withStart.generated)
    }

    @Test
    fun theSummaryAndTheBalancesPrintRealDigitsWhileAmountsAreHidden() {
        val ledger = ReportLedger(mContext)
        val checking = Wallet(ledger.checking, "Checking", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
        PreferenceManager.setHideAmountsEnabled(true)

        val report = exporter(PdfReportParts.SUMMARY).export(cursor(income(30000L), expense(5000L)), checking).planReport()

        assertEquals(listOf("€ 300.00", "€ 50.00", "€ 0.00", "€ 250.00", null, "€ 100.00", "€ 312.50"),
                report.summary.map { it.amount?.text })
    }
}
