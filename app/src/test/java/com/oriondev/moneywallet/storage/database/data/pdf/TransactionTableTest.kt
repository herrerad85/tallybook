package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context
import android.database.MatrixCursor

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.Constants
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

@RunWith(RobolectricTestRunner::class)
class TransactionTableTest {

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        SplitLedger.build(mContext)
    }

    private fun readLedger(): Pair<Array<String>, TransactionTable> {
        val exporter = PDFDataExporter(mContext, mContext.cacheDir, null, Date(), PdfReportParts(true, false, true), false)
        val columns = exporter.getColumns(true, null)
        mContext.contentResolver.query(DataContentProvider.CONTENT_CATEGORY_LINES, null, null, null,
                Contract.Transaction.DATE + " DESC")!!.use { cursor ->
            assertTrue(cursor.count > 0)
            return columns to exporter.readTable(cursor, columns)
        }
    }

    private fun cellsOf(columns: Array<String>, table: TransactionTable, column: String): List<TableCell> {
        val index = columns.indexOf(column)
        return table.rows.map { it[index] }
    }

    @Test
    fun theDateCellHoldsTheDateOnlyInTheFormatTheUserChose() {
        PreferenceManager.setCurrentDateFormatIndex(5)
        val (dayFirstColumns, dayFirst) = readLedger()
        PreferenceManager.setCurrentDateFormatIndex(6)
        val (yearFirstColumns, yearFirst) = readLedger()

        assertEquals(setOf("15/01/2026"), cellsOf(dayFirstColumns, dayFirst, Constants.COLUMN_DATETIME).map { it.text }.toSet())
        assertEquals(setOf("2026/01/15"), cellsOf(yearFirstColumns, yearFirst, Constants.COLUMN_DATETIME).map { it.text }.toSet())
    }

    @Test
    fun aDateThatDoesNotParseIsPrintedAsStored() {
        val cursor = MatrixCursor(arrayOf(Contract.Transaction.DATE))
        cursor.addRow(arrayOf<Any>("15 January"))

        val table = PDFDataExporter(mContext, mContext.cacheDir, null, Date(), PdfReportParts(true, false, true), false).readTable(cursor, arrayOf(Constants.COLUMN_DATETIME))

        assertEquals("15 January", table.rows.single().single().text)
    }

    @Test
    fun theMoneyCellHoldsTheRealDigitsWhileAmountsAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)

        val (columns, table) = readLedger()

        val moneys = cellsOf(columns, table, Constants.COLUMN_MONEY).map { it.text }
        assertTrue(moneys.toString(), moneys.contains("€ 300.00"))
        assertTrue(moneys.toString(), moneys.contains("€ -50.00"))
    }

    @Test
    fun theMoneyCellIsMarkedIncomeOrExpenseFromTheDirection() {
        val (columns, table) = readLedger()

        val moneys = cellsOf(columns, table, Constants.COLUMN_MONEY)
        assertEquals(AmountDirection.INCOME, moneys.single { it.text == "€ 300.00" }.amountDirection)
        assertEquals(AmountDirection.EXPENSE, moneys.single { it.text == "€ -50.00" }.amountDirection)
        for (column in columns.filter { it != Constants.COLUMN_MONEY }) {
            for (cell in cellsOf(columns, table, column)) {
                assertNull(cell.amountDirection)
            }
        }
    }

    @Test
    fun theHeaderHoldsTheTranslatedNamesAndOnlyDateAndMoneyFitTheirWidestCell() {
        val (_, table) = readLedger()

        assertEquals(listOf(R.string.hint_date, R.string.hint_category, R.string.hint_money, R.string.hint_wallet,
                R.string.hint_description).map { mContext.getString(it) }, table.columns.map { it.header })
        assertEquals(listOf(true, false, true, false, false), table.columns.map { it.fitsWidestCell })
    }
}
