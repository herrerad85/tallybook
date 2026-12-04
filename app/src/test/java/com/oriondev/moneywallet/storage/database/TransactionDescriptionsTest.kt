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

package com.oriondev.moneywallet.storage.database

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TransactionDescriptionsTest {

    private val mContext: Context
        get() = ApplicationProvider.getApplicationContext()

    private val mLedger: DeletedLedger
        get() = DeletedLedger(mContext)

    private var mCash = 0L
    private var mBank = 0L
    private var mCategory = 0L

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(mContext)
        mCash = mLedger.insertWallet("Cash", "EUR")
        mBank = mLedger.insertWallet("Bank", "EUR")
        mCategory = mLedger.insertCategory("Food", Contract.CategoryType.EXPENSE)
    }

    @Test
    fun onlyLivePlainTransactionsWithADescriptionComeBack() {
        insertStandard(mCash, "Groceries", "2026-01-05 10:00:00")
        mLedger.insertTransfer(mCash, mBank, null, emptyList(), emptyList(), null)
        mLedger.insertDebt(mCash, 1000L, listOf(mLedger.insertPerson("Ann")))
        val saving = mLedger.insertSaving(mCash)
        mLedger.insertTransaction(mLedger.transaction(mCash, mCategory, 500L).apply {
            put(Contract.Transaction.TYPE, Contract.TransactionType.SAVING)
            put(Contract.Transaction.SAVING_ID, saving)
            put(Contract.Transaction.DESCRIPTION, "Holiday deposit")
        })
        val deleted = insertStandard(mCash, "Old receipt", "2026-01-06 10:00:00")
        assertEquals(1, mLedger.flagTransactionDeleted(deleted))
        assertNotEquals(0L, mLedger.rows("transactions", "transaction_id = $deleted").single()["deleted"])
        mLedger.insertTransaction(mLedger.transaction(mCash, mCategory, 700L).apply {
            putNull(Contract.Transaction.DESCRIPTION)
        })
        insertStandard(mCash, "   ", "2026-01-07 10:00:00")
        assertEquals(setOf("Move", "Loan", "Holiday deposit", "Old receipt", "Groceries"),
                mLedger.rows("transactions", "transaction_description IS NOT NULL AND " +
                        "TRIM(transaction_description) <> ''").map { it["transaction_description"] }.toSet())
        assertEquals(listOf("Groceries"), descriptions().map { it.first })
    }

    @Test
    fun eachDescriptionCarriesItsCountAndNewestDateAcrossWallets() {
        insertStandard(mCash, "Groceries", "2026-01-05 10:00:00")
        insertStandard(mBank, "Groceries", "2026-03-01 09:00:00")
        insertStandard(mCash, "Groceries", "2026-02-01 18:30:00")
        insertStandard(mBank, "Rent", "2026-01-01 08:00:00")
        assertEquals(setOf(
                Triple("Groceries", 3, "2026-03-01 09:00:00"),
                Triple("Rent", 1, "2026-01-01 08:00:00")),
                descriptions().toSet())
    }

    private fun insertStandard(wallet: Long, description: String, date: String): Long {
        return mLedger.insertTransaction(mLedger.transaction(wallet, mCategory, 1000L).apply {
            put(Contract.Transaction.DESCRIPTION, description)
            put(Contract.Transaction.DATE, date)
        })
    }

    private fun descriptions(): List<Triple<String, Int, String>> {
        val rows = ArrayList<Triple<String, Int, String>>()
        mContext.contentResolver.query(DataContentProvider.CONTENT_TRANSACTION_DESCRIPTIONS,
                null, null, null, null)!!.use { cursor ->
            while (cursor.moveToNext()) {
                rows.add(Triple(
                        cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION)),
                        cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION_COUNT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION_LAST_DATE))))
            }
        }
        return rows
    }
}
