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

package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.BalanceLedger
import com.oriondev.moneywallet.storage.database.BalanceLedger.Companion.noon
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.AbstractDataExporter
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.File
import java.math.BigDecimal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.mockito.Mockito.mockConstruction

@RunWith(RobolectricTestRunner::class)
class BalancePdfExportTest {

    private lateinit var mContext: Context
    private lateinit var mLedger: BalanceLedger

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = BalanceLedger(mContext)
    }

    private fun exportedTable(name: String, startDaysAgo: Int?, walletId: Long): TransactionTable {
        val folder = File(mContext.cacheDir, name)
        assertTrue(folder.isDirectory || folder.mkdirs())
        val wallet = Wallet(walletId, "Checking", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
        mockConstruction(TransactionPdfWriter::class.java).use {
            val exporter = ImportExportIntentService.exportTransactions(mContext, DataFormat.PDF, folder,
                    startDaysAgo?.let { BalanceLedger.dayStart(it) }, null, arrayOf(wallet), false,
                    arrayOf(AbstractDataExporter.COLUMN_BALANCE)) as PDFDataExporter
            return exporter.planReport().sections.single().table
        }
    }

    private fun cells(table: TransactionTable, header: String): List<String> {
        val index = table.columns.indexOfFirst { it.header == header }
        assertTrue(table.columns.map { it.header }.toString(), index >= 0)
        return table.rows.map { it[index].text }
    }

    @Test
    fun aPdfExportFromAStartDayOpensOnTheBalanceBeforeThatDay() {
        val checking = mLedger.insertWallet("Checking", 10000L)
        mLedger.income(checking, 30000L, noon(20), "salary")
        mLedger.expense(checking, 2000L, noon(15), "rent")
        mLedger.expense(checking, 1500L, noon(10), "food")
        mLedger.income(checking, 500L, noon(8), "refund")
        mLedger.expense(checking, 250L, noon(5), "coffee")
        val table = exportedTable("balance-pdf", 12, checking)
        val openingIsStartPlusSalaryMinusRent = 10000L + 30000L - 2000L
        assertEquals(listOf("coffee", "refund", "food"), cells(table, mContext.getString(R.string.hint_description)))
        assertEquals(listOf(openingIsStartPlusSalaryMinusRent - 1500L + 500L - 250L,
                openingIsStartPlusSalaryMinusRent - 1500L + 500L, openingIsStartPlusSalaryMinusRent - 1500L),
                cells(table, mContext.getString(R.string.hint_balance)).map {
                    BigDecimal(it.removePrefix("€ ")).movePointRight(2).longValueExact()
                })
    }

    @Test
    fun aNegativeBalanceIsWrittenWithItsMinusSignInPdf() {
        val empty = mLedger.insertWallet("Empty", 0L)
        mLedger.expense(empty, 1250L, noon(3), "overdraft")
        val table = exportedTable("negative-pdf", null, empty)
        assertEquals(listOf("€ -12.50"), cells(table, mContext.getString(R.string.hint_balance)))
    }

    @Test
    fun theBalanceColumnFitsItsWidestCellAndAlignsToTheEndLikeMoney() {
        val checking = mLedger.insertWallet("Checking", 10000L)
        mLedger.income(checking, 30000L, noon(5), "salary")
        val table = exportedTable("aligned-pdf", null, checking)
        val balance = table.columns.indexOfFirst { it.header == mContext.getString(R.string.hint_balance) }
        val description = table.columns.indexOfFirst { it.header == mContext.getString(R.string.hint_description) }
        assertTrue(table.columns[balance].fitsWidestCell)
        assertEquals("€ 400.00", table.rows.single()[balance].text)
        assertTrue(table.rows.single()[balance].alignEnd)
        assertFalse(table.rows.single()[description].alignEnd)
    }
}
