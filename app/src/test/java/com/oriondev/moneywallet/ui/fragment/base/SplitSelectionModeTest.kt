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

package com.oriondev.moneywallet.ui.fragment.base

import android.content.ContentResolver
import android.content.Context
import android.database.sqlite.SQLiteDatabase

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.ArrayList
import java.util.Collections

import com.oriondev.moneywallet.storage.database.SplitLedger.*
import org.junit.Assert.assertEquals

/**
 * The bulk actions on the selected rows of a list, over [SplitLedger].
 */
@RunWith(RobolectricTestRunner::class)
class SplitSelectionModeTest {

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mContext)
        TestDatabases.useFreshDatabase(mContext)
        mResolver = mContext.contentResolver
        SplitLedger.build(mContext)
    }

    /**
     * From two decimals to none the total and each part lose their two last digits together, so
     * the lines still add up to the total.
     */
    @Test
    fun aMoveAcrossDecimalsRescalesThePartsWithTheTotal() {
        assertEquals(0, TransactionSelectionMode.moveTransactions(mResolver, longArrayOf(RECEIPT), YEN, "JPY"))
        assertEquals(sorted("$GROCERIES:${(10000 - 2000 - 3000) / 100}", "$HOUSEHOLD:${2000 / 100}",
                "$FUEL:${3000 / 100}"), linesOf(RECEIPT))
        assertEquals(10000L / 100, totalOf(RECEIPT))
        // a split left in the euro wallet keeps its parts as they were
        assertEquals(sorted("$PHARMACY:1500", "$FUEL:2500"), linesOf(EXACT))
    }

    /** Within the same decimals the parts are not touched. */
    @Test
    fun aMoveWithinTheSameDecimalsKeepsTheParts() {
        assertEquals(0, TransactionSelectionMode.moveTransactions(mResolver, longArrayOf(RECEIPT), BANK, "EUR"))
        assertEquals(sorted("$GROCERIES:${10000 - 2000 - 3000}", "$HOUSEHOLD:2000",
                "$FUEL:3000"), linesOf(RECEIPT))
    }

    /**
     * A split row whose direction the new category would turn is skipped and counted, like a row
     * of a transfer, and the confirmation counts only the rows that change.
     */
    @Test
    fun aSplitRowIsNotMovedToACategoryOfTheOtherDirection() {
        val salary = Category(SALARY, "Salary", null, Contract.CategoryType.INCOME)
        val ids = longArrayOf(RECEIPT, PLAIN_CASH)
        assertEquals(mContext.resources.getQuantityString(
                R.plurals.message_change_category_selected_transactions, 1, 1, "Salary"),
                TransactionSelectionMode.buildCategoryMessage(mContext.resources, mResolver, ids, salary))
        val skipped = TransactionSelectionMode.changeCategory(mResolver, ids, salary)
        assertEquals(0, skipped.mRefused)
        assertEquals(1, skipped.mSplit)
        assertEquals(GROCERIES, longOf(RECEIPT, Contract.Transaction.CATEGORY_ID))
        assertEquals(Contract.Direction.EXPENSE.toLong(), longOf(RECEIPT, Contract.Transaction.DIRECTION))
        assertEquals(SALARY, longOf(PLAIN_CASH, Contract.Transaction.CATEGORY_ID))
        assertEquals(Contract.Direction.INCOME.toLong(), longOf(PLAIN_CASH, Contract.Transaction.DIRECTION))
    }

    /**
     * CROSSED is an expense whose one part sits in Salary, so the part is invalid and the row
     * reads as one Household line. Turned to Bonus, an income, the part would become valid and
     * the row would read Bonus and Salary. It is skipped as a split row is.
     */
    @Test
    fun aRowWithOnlyInvalidPartsIsNotMovedToACategoryOfTheOtherDirection() {
        val bonus = Category(BONUS, "Bonus", null, Contract.CategoryType.INCOME)
        val ids = longArrayOf(CROSSED)
        assertEquals(mContext.resources.getQuantityString(
                R.plurals.message_change_category_selected_transactions, 0, 0, "Bonus"),
                TransactionSelectionMode.buildCategoryMessage(mContext.resources, mResolver, ids, bonus))
        val skipped = TransactionSelectionMode.changeCategory(mResolver, ids, bonus)
        assertEquals(0, skipped.mRefused)
        assertEquals(1, skipped.mSplit)
        assertEquals(HOUSEHOLD, longOf(CROSSED, Contract.Transaction.CATEGORY_ID))
        assertEquals(Contract.Direction.EXPENSE.toLong(), longOf(CROSSED, Contract.Transaction.DIRECTION))
        assertEquals(sorted("$HOUSEHOLD:2000"), linesOf(CROSSED))
    }

    /**
     * A row whose only parts are flagged deleted is not split, so it moves to a category of the
     * other direction like any plain row.
     */
    @Test
    fun aRowWithOnlyDeletedPartsIsMovedToACategoryOfTheOtherDirection() {
        val row = 962L
        val db: SQLiteDatabase = database(mContext)
        db.execSQL("INSERT INTO transactions (transaction_id, transaction_money, transaction_date, " +
                "transaction_description, transaction_category, transaction_direction, " +
                "transaction_type, transaction_wallet, transaction_confirmed, " +
                "transaction_count_in_total, uuid, last_edit, deleted) VALUES (?, 1500, ?, " +
                "'deleted-parts', ?, ?, ?, ?, 1, 1, 'transaction-962', 1, 0)", arrayOf<Any>(row, DATE,
                GROCERIES, Contract.Direction.EXPENSE, Contract.TransactionType.STANDARD, CASH))
        db.execSQL("INSERT INTO transaction_splits (split_id, _transaction, split_category, " +
                "split_money, uuid, last_edit, deleted) VALUES (963, ?, ?, 500, 'split-963', 1, 1)",
                arrayOf<Any>(row, HOUSEHOLD))
        val salary = Category(SALARY, "Salary", null, Contract.CategoryType.INCOME)
        val ids = longArrayOf(row)
        assertEquals(mContext.resources.getQuantityString(
                R.plurals.message_change_category_selected_transactions, 1, 1, "Salary"),
                TransactionSelectionMode.buildCategoryMessage(mContext.resources, mResolver, ids, salary))
        val skipped = TransactionSelectionMode.changeCategory(mResolver, ids, salary)
        assertEquals(0, skipped.mRefused)
        assertEquals(0, skipped.mSplit)
        assertEquals(SALARY, longOf(row, Contract.Transaction.CATEGORY_ID))
        assertEquals(Contract.Direction.INCOME.toLong(), longOf(row, Contract.Transaction.DIRECTION))
    }

    /** Within the same direction a split row takes the new main category and keeps its parts. */
    @Test
    fun aSplitRowTakesAMainCategoryOfTheSameDirection() {
        val pharmacy = Category(PHARMACY, "Pharmacy", null, Contract.CategoryType.EXPENSE)
        val skipped =
                TransactionSelectionMode.changeCategory(mResolver, longArrayOf(RECEIPT), pharmacy)
        assertEquals(0, skipped.mRefused)
        assertEquals(0, skipped.mSplit)
        assertEquals(sorted("$PHARMACY:${10000 - 2000 - 3000}", "$HOUSEHOLD:2000",
                "$FUEL:3000"), linesOf(RECEIPT))
    }

    /**
     * DEBT_ROW is skipped as a debt and RECEIPT as a split row Salary would turn to income, and
     * each reason gets its own sentence. PLAIN_CASH moves.
     */
    @Test
    fun theSkipMessageNamesASplitRowApartFromADebtRow() {
        val salary = Category(SALARY, "Salary", null, Contract.CategoryType.INCOME)
        val skipped = TransactionSelectionMode.changeCategory(mResolver,
                longArrayOf(DEBT_ROW, RECEIPT, PLAIN_CASH), salary)
        assertEquals(1, skipped.mRefused)
        assertEquals(1, skipped.mSplit)
        assertEquals(mContext.resources.getQuantityString(R.plurals.message_error_change_selected_transactions, 1, 1) +
                "\n\n" + mContext.resources.getQuantityString(R.plurals.message_error_change_split_transactions, 1, 1),
                TransactionSelectionMode.buildSkippedMessage(mContext.resources, skipped))
        assertEquals(mContext.resources.getQuantityString(R.plurals.message_error_change_split_transactions, 2, 2),
                TransactionSelectionMode.buildSkippedMessage(mContext.resources, TransactionSelectionMode.SkippedRows(0, 2)))
        assertEquals(null, TransactionSelectionMode.buildSkippedMessage(mContext.resources, TransactionSelectionMode.SkippedRows(0, 0)))
    }

    private fun linesOf(transaction: Long): List<String> {
        val lines: MutableList<String> = ArrayList()
        mResolver.query(DataContentProvider.CONTENT_CATEGORY_LINES,
                arrayOf(Contract.Transaction.CATEGORY_ID, Contract.Transaction.MONEY),
                Contract.Transaction.ID + " = ?", arrayOf(transaction.toString()), null).use { cursor ->
            while (cursor!!.moveToNext()) {
                lines.add("${cursor.getLong(0)}:${cursor.getLong(1)}")
            }
        }
        Collections.sort(lines)
        return lines
    }

    private fun totalOf(transaction: Long): Long {
        return longOf(transaction, Contract.Transaction.MONEY)
    }

    private fun longOf(transaction: Long, column: String): Long {
        mResolver.query(DataContentProvider.CONTENT_TRANSACTIONS, arrayOf(column),
                Contract.Transaction.ID + " = ?", arrayOf(transaction.toString()), null).use { cursor ->
            cursor!!.moveToFirst()
            return cursor.getLong(0)
        }
    }

    private fun sorted(vararg lines: String): List<String> {
        val list: MutableList<String> = ArrayList()
        Collections.addAll(list, *lines)
        Collections.sort(list)
        return list
    }
}
