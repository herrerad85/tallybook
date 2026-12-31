/*
 * Copyright (c) 2026.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.service

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.opencsv.CSVReader
import com.opencsv.CSVWriter
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.BalanceLedger
import com.oriondev.moneywallet.storage.database.BalanceLedger.Companion.noon
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.AbstractDataExporter
import com.oriondev.moneywallet.storage.database.data.Constants
import com.oriondev.moneywallet.storage.database.data.LineBalanceQuery
import com.oriondev.moneywallet.storage.database.data.csv.CSVDataImporter
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils

import jxl.Workbook

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.File
import java.io.FileWriter
import java.io.StringReader
import java.math.BigDecimal
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class BalanceExportTest {

    private lateinit var mContext: Context
    private lateinit var mLedger: BalanceLedger
    private var mChecking: Long = 0

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = BalanceLedger(mContext)
        mChecking = mLedger.insertWallet("Checking", 10000L)
    }

    private fun wallet(id: Long, name: String): Wallet {
        return Wallet(id, name, null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
    }

    private fun export(dataFormat: DataFormat, name: String, startDaysAgo: Int?, wallets: Array<Wallet?>,
                       uniqueWallet: Boolean = false,
                       columns: Array<String>? = arrayOf(AbstractDataExporter.COLUMN_BALANCE)): File {
        val folder = File(mContext.cacheDir, name)
        assertTrue(folder.isDirectory || folder.mkdirs())
        return ImportExportIntentService.exportTransactions(mContext, dataFormat, folder,
                startDaysAgo?.let { BalanceLedger.dayStart(it) }, null, wallets, uniqueWallet, columns).outputFile
    }

    private fun csv(file: File): List<Array<String>> {
        CSVReader(StringReader(file.readText().removePrefix("\uFEFF"))).use { reader ->
            return reader.readAll()
        }
    }

    private fun column(rows: List<Array<String>>, header: String): List<String> {
        val index = rows[0].indexOf(header)
        assertTrue(rows[0].toList().toString(), index >= 0)
        return rows.subList(1, rows.size).map { it[index] }
    }

    private fun minor(cell: String): Long? {
        if (cell.isEmpty()) {
            return null
        }
        return BigDecimal(cell.removePrefix("€ ")).movePointRight(2).longValueExact()
    }

    private fun byDescription(rows: List<Array<String>>): Map<String, Long?> {
        return column(rows, Constants.COLUMN_DESCRIPTION).zip(column(rows, Constants.COLUMN_BALANCE).map { minor(it) }).toMap()
    }

    private fun insertRangeLedger() {
        mLedger.income(mChecking, 30000L, noon(20), "salary")
        mLedger.expense(mChecking, 2000L, noon(15), "rent")
        mLedger.expense(mChecking, 1500L, noon(10), "food")
        mLedger.income(mChecking, 500L, noon(8), "refund")
        mLedger.expense(mChecking, 250L, noon(5), "coffee")
    }

    @Test
    fun aCsvExportFromAStartDayOpensOnTheBalanceBeforeThatDay() {
        insertRangeLedger()
        val rows = csv(export(DataFormat.CSV, "balance-csv", 12, arrayOf(wallet(mChecking, "Checking"))))
        val openingIsStartPlusSalaryMinusRent = 10000L + 30000L - 2000L
        assertEquals(listOf("coffee", "refund", "food"), column(rows, Constants.COLUMN_DESCRIPTION))
        assertEquals(listOf(openingIsStartPlusSalaryMinusRent - 1500L + 500L - 250L,
                openingIsStartPlusSalaryMinusRent - 1500L + 500L, openingIsStartPlusSalaryMinusRent - 1500L),
                column(rows, Constants.COLUMN_BALANCE).map { minor(it) })
    }

    @Test
    fun anXlsExportFromAStartDayOpensOnTheBalanceBeforeThatDay() {
        insertRangeLedger()
        val workbook = Workbook.getWorkbook(export(DataFormat.XLS, "balance-xls", 12, arrayOf(wallet(mChecking, "Checking"))))
        try {
            val sheet = workbook.getSheet(0)
            val header = sheet.getRow(0).map { it.contents }
            val balance = header.indexOf(mContext.getString(R.string.hint_balance))
            val description = header.indexOf(mContext.getString(R.string.hint_description))
            assertEquals(header.size - 1, balance)
            val openingIsStartPlusSalaryMinusRent = 10000L + 30000L - 2000L
            assertEquals(listOf("coffee", "refund", "food"), (1 until sheet.rows).map { sheet.getCell(description, it).contents })
            assertEquals(listOf(openingIsStartPlusSalaryMinusRent - 1500L + 500L - 250L,
                    openingIsStartPlusSalaryMinusRent - 1500L + 500L, openingIsStartPlusSalaryMinusRent - 1500L),
                    (1 until sheet.rows).map { minor(sheet.getCell(balance, it).contents) })
        } finally {
            workbook.close()
        }
    }

    @Test
    fun aNegativeBalanceIsWrittenWithItsMinusSignInCsvAndXls() {
        val empty = mLedger.insertWallet("Empty", 0L)
        mLedger.expense(empty, 1250L, noon(3), "overdraft")
        val csvRows = csv(export(DataFormat.CSV, "negative-csv", null, arrayOf(wallet(empty, "Empty"))))
        assertEquals(listOf("-12.50"), column(csvRows, Constants.COLUMN_BALANCE))
        val workbook = Workbook.getWorkbook(export(DataFormat.XLS, "negative-xls", null, arrayOf(wallet(empty, "Empty"))))
        try {
            val sheet = workbook.getSheet(0)
            assertEquals("€ -12.50", sheet.getCell(sheet.columns - 1, 1).contents)
        } finally {
            workbook.close()
        }
    }

    @Test
    fun eachLineOfASplitTransactionMovesTheBalanceByItsOwnPart() {
        val receipt = mLedger.expense(mChecking, 4000L, noon(4), "receipt")
        mLedger.insertSplitPart(receipt, mLedger.food, 1500L)
        mLedger.insertSplitPart(receipt, mLedger.fuel, 2500L)
        val rows = csv(export(DataFormat.CSV, "balance-split", null, arrayOf(wallet(mChecking, "Checking"))))
        val moneys = column(rows, Constants.COLUMN_MONEY).map { minor(it)!! }
        val balances = column(rows, Constants.COLUMN_BALANCE).map { minor(it) }
        assertEquals(2, rows.size - 1)
        assertEquals(setOf(-1500L, -2500L), moneys.toSet())
        assertEquals(10000L + moneys[1], balances[1])
        assertEquals(10000L - 1500L - 2500L, balances[0])
    }

    @Test
    fun anUnconfirmedAndANotCountedLineGetAnEmptyCellAndDoNotMoveTheNextBalance() {
        mLedger.expense(mChecking, 1000L, noon(9), "before")
        mLedger.insertTransaction(mChecking, mLedger.food, Contract.Direction.EXPENSE, 700L, noon(8), "unconfirmed", false, true)
        mLedger.insertTransaction(mChecking, mLedger.food, Contract.Direction.EXPENSE, 600L, noon(7), "not counted", true, false)
        mLedger.income(mChecking, 400L, noon(6), "after")
        val balances = byDescription(csv(export(DataFormat.CSV, "balance-uncounted", null, arrayOf(wallet(mChecking, "Checking")))))
        assertEquals(10000L - 1000L, balances["before"])
        assertTrue(balances.containsKey("unconfirmed") && balances["unconfirmed"] == null)
        assertTrue(balances.containsKey("not counted") && balances["not counted"] == null)
        assertEquals(10000L - 1000L + 400L, balances["after"])
    }

    @Test
    fun twoWalletsInOneFileEachRunOnTheirOwnBalance() {
        val savings = mLedger.insertWallet("Savings", 5000L)
        mLedger.expense(mChecking, 1000L, noon(9), "checking food")
        mLedger.income(savings, 700L, noon(8), "savings interest")
        mLedger.expense(mChecking, 300L, noon(7), "checking fuel")
        mLedger.expense(savings, 200L, noon(6), "savings fee")
        val balances = byDescription(csv(export(DataFormat.CSV, "balance-two-wallets", null,
                arrayOf(wallet(mChecking, "Checking"), wallet(savings, "Savings")))))
        assertEquals(10000L - 1000L, balances["checking food"])
        assertEquals(10000L - 1000L - 300L, balances["checking fuel"])
        assertEquals(5000L + 700L, balances["savings interest"])
        assertEquals(5000L + 700L - 200L, balances["savings fee"])
    }

    @Test
    fun aTransferLegTheCsvLeavesOutStillMovesTheNextBalance() {
        val savings = mLedger.insertWallet("Savings", 5000L)
        mLedger.expense(mChecking, 100L, noon(8), "before")
        mLedger.insertTransfer(mChecking, savings, 2000L, 0L, noon(6), "move")
        mLedger.expense(mChecking, 300L, noon(4), "after")
        val rows = csv(export(DataFormat.CSV, "balance-transfer", null, arrayOf(wallet(mChecking, "Checking"))))
        assertEquals(listOf("after", "before"), column(rows, Constants.COLUMN_DESCRIPTION))
        assertEquals(listOf(10000L - 100L - 2000L - 300L, 10000L - 100L), column(rows, Constants.COLUMN_BALANCE).map { minor(it) })
    }

    @Test
    fun aLineDatedAheadOfNowGetsNoBalance() {
        val before = mLedger.expense(mChecking, 1000L, noon(1), "before")
        val ahead = mLedger.expense(mChecking, 900L, BalanceLedger.twoHoursAhead(), "ahead")
        val throughTwoDaysAhead = DateUtils.getSQLDateString(Date(System.currentTimeMillis() + 2 * 24 * 60 * 60 * 1000L))
        val balances = LineBalanceQuery.read(mContext.contentResolver, "DATE (" + Contract.Transaction.DATE + ") <= DATE(?)",
                listOf(throughTwoDaysAhead), arrayOf(wallet(mChecking, "Checking")), null, Date())
        assertEquals(10000L - 1000L, balances.get(-before))
        assertNull(balances.get(-ahead))
    }

    @Test
    fun twoLinesAtTheSameTimeReadInOrderDownTheFile() {
        val first = mLedger.expense(mChecking, 300L, noon(2), "first")
        val second = mLedger.income(mChecking, 1000L, noon(2), "second")
        assertTrue(second > first)
        val rows = csv(export(DataFormat.CSV, "balance-same-time", null, arrayOf(wallet(mChecking, "Checking"))))
        assertEquals(listOf("second", "first"), column(rows, Constants.COLUMN_DESCRIPTION))
        assertEquals(listOf(10000L - 300L + 1000L, 10000L - 300L), column(rows, Constants.COLUMN_BALANCE).map { minor(it) })
    }

    @Test
    fun aCsvWithTheBalanceImportedBackIntoItsWalletAddsNothingAndItsBalanceIsNeverRead() {
        insertRangeLedger()
        val file = export(DataFormat.CSV, "balance-round-trip", null, arrayOf(wallet(mChecking, "Checking")))
        val rows = csv(file)
        val balance = rows[0].indexOf(Constants.COLUMN_BALANCE)
        for (row in rows.subList(1, rows.size)) {
            row[balance] = "not a number"
        }
        val edited = File(file.parentFile, "edited.csv")
        CSVWriter(FileWriter(edited)).use { writer ->
            writer.writeAll(rows)
        }
        val before = countTransactions()
        val importer = CSVDataImporter(mContext, edited)
        try {
            importer.importData()
            assertEquals(rows.size - 1, importer.alreadySavedRows)
        } finally {
            importer.close()
        }
        assertEquals(before, countTransactions())
    }

    @Test
    fun withoutTheBalancePickedTheFileHasExactlyTheColumnsItHadBefore() {
        insertRangeLedger()
        val optional = arrayOf(AbstractDataExporter.COLUMN_EVENT, AbstractDataExporter.COLUMN_PEOPLE,
                AbstractDataExporter.COLUMN_PLACE, AbstractDataExporter.COLUMN_NOTE)
        val csvHeader = csv(export(DataFormat.CSV, "no-balance-csv", null, arrayOf(wallet(mChecking, "Checking")),
                columns = optional))[0].toList()
        assertEquals(listOf("wallet", "currency", "category", "datetime", "money", "description",
                "event", "people", "place", "note"), csvHeader)
        val bareHeader = csv(export(DataFormat.CSV, "no-columns-csv", null, arrayOf(wallet(mChecking, "Checking")),
                columns = null))[0].toList()
        assertEquals(listOf("wallet", "currency", "category", "datetime", "money", "description"), bareHeader)
        val workbook = Workbook.getWorkbook(export(DataFormat.XLS, "no-balance-xls", null, arrayOf(wallet(mChecking, "Checking")),
                columns = null))
        try {
            assertEquals(listOf(mContext.getString(R.string.hint_date), mContext.getString(R.string.hint_category),
                    mContext.getString(R.string.hint_money), mContext.getString(R.string.hint_wallet),
                    mContext.getString(R.string.hint_description)),
                    workbook.getSheet(0).getRow(0).map { it.contents })
        } finally {
            workbook.close()
        }
    }

    @Test
    fun theBalanceTokenAddsTheBalanceKeyAsTheLastCsvColumn() {
        insertRangeLedger()
        val header = csv(export(DataFormat.CSV, "balance-key", null, arrayOf(wallet(mChecking, "Checking"))))[0]
        assertEquals("balance", Constants.COLUMN_BALANCE)
        assertEquals(Constants.COLUMN_BALANCE, header.last())
    }

    private fun countTransactions(): Int {
        SplitLedger.database(mContext).rawQuery("SELECT COUNT(*) FROM transactions WHERE deleted = 0", null).use { cursor ->
            cursor.moveToFirst()
            return cursor.getInt(0)
        }
    }
}
