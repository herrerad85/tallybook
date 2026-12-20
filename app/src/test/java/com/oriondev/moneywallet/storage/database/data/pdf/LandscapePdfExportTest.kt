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

import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.BalanceLedger
import com.oriondev.moneywallet.storage.database.BalanceLedger.Companion.noon
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.File

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.mockito.Mockito.mockConstruction

@RunWith(RobolectricTestRunner::class)
class LandscapePdfExportTest {

    private lateinit var mContext: Context
    private lateinit var mLedger: BalanceLedger

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = BalanceLedger(mContext)
    }

    private fun writerArguments(name: String, export: (File, Array<Wallet?>) -> Unit): List<List<Any?>> {
        val checking = mLedger.insertWallet("Checking", 10000L)
        mLedger.income(checking, 30000L, noon(5), "salary")
        val folder = File(mContext.cacheDir, name)
        assertTrue(folder.isDirectory || folder.mkdirs())
        val wallet = Wallet(checking, "Checking", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)
        val arguments = ArrayList<List<Any?>>()
        mockConstruction(TransactionPdfWriter::class.java) { _, context -> arguments.add(context.arguments().toList()) }.use {
            export(folder, arrayOf(wallet))
        }
        return arguments
    }

    @Test
    fun aPdfExportAskedForLandscapeConstructsTheWriterWithLandscapeOn() {
        val arguments = writerArguments("landscape-pdf") { folder, wallets ->
            ImportExportIntentService.exportTransactions(mContext, DataFormat.PDF, folder, null, null, wallets, false, null,
                    pdfLandscape = true)
        }

        assertEquals(1, arguments.size)
        assertEquals(listOf<Any?>(mContext, true), arguments.single())
    }

    @Test
    fun aPdfExportThatLeavesLandscapeOutConstructsAPortraitWriter() {
        val arguments = writerArguments("portrait-pdf") { folder, wallets ->
            ImportExportIntentService.exportTransactions(mContext, DataFormat.PDF, folder, null, null, wallets, false, null)
        }

        assertEquals(1, arguments.size)
        assertEquals(listOf<Any?>(mContext, false), arguments.single())
    }
}
