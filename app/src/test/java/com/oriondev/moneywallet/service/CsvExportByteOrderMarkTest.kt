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

import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.storage.database.BalanceLedger
import com.oriondev.moneywallet.storage.database.BalanceLedger.Companion.noon
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.csv.CSVDataImporter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.File

@RunWith(RobolectricTestRunner::class)
class CsvExportByteOrderMarkTest {

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        val ledger = BalanceLedger(mContext)
        val wallet = ledger.insertWallet("Кошелёк", 0L)
        ledger.income(wallet, 30000L, noon(3), "Μισθός")
        ledger.expense(wallet, 1250L, noon(2), "قهوه")
    }

    private fun export(name: String): File {
        val folder = File(mContext.cacheDir, name)
        assertTrue(folder.isDirectory || folder.mkdirs())
        return ImportExportIntentService.exportTransactions(mContext, DataFormat.CSV, folder,
                null, null, null, false, null).outputFile
    }

    @Test
    fun aCsvExportStartsWithOneByteOrderMark() {
        val text = export("mark").readText()
        assertTrue(text, text.startsWith("\uFEFF\"wallet\","))
        assertEquals(0, text.lastIndexOf('\uFEFF'))
    }

    @Test
    fun anExportImportedIntoAnEmptiedLedgerExportsTheSameFile() {
        val exported = export("first")
        val text = exported.readText()
        assertEquals(3, text.trim().lines().size)
        SplitLedger.database(mContext).execSQL("DELETE FROM transactions")
        SplitLedger.database(mContext).execSQL("DELETE FROM wallets")
        val importer = CSVDataImporter(mContext, exported)
        try {
            importer.importData()
            assertEquals(0, importer.alreadySavedRows)
        } finally {
            importer.close()
        }
        assertEquals(text, export("again").readText())
    }
}
