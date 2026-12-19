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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Looper

import androidx.loader.app.LoaderManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.activity.TransactionListActivity
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * The transaction list of a budget or a category, opened through the real activity.
 */
@RunWith(RobolectricTestRunner::class)
class BudgetTransactionListTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    @Test
    fun aBudgetOverTwoWalletsListsTheRowsOfBothWhileOneIsSelected() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val resolver = context.contentResolver
        val category = insertCategory(resolver)
        val walletA = insertWallet(resolver, "A")
        val walletB = insertWallet(resolver, "B")
        val walletC = insertWallet(resolver, "C")
        val expenseA = insertExpense(resolver, walletA, category)
        val expenseB = insertExpense(resolver, walletB, category)
        insertExpense(resolver, walletC, category)
        val budgetId = insertBudget(resolver, Contract.BudgetType.EXPENSES, null, walletA, walletB)
        PreferenceManager.setCurrentWallet(context, walletA)
        val intent = Intent(context, TransactionListActivity::class.java)
        intent.putExtra(TransactionListActivity.BUDGET_ID, budgetId)
        val expected: MutableSet<Long> = HashSet()
        expected.add(expenseA)
        expected.add(expenseB)
        assertEquals(expected, listedTransactionIds(intent))
    }

    @Test
    fun aCategoryBudgetOverTwoWalletsListsTheRowsOfBothWhileOneIsSelected() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val resolver = context.contentResolver
        val category = insertCategory(resolver)
        val walletA = insertWallet(resolver, "A")
        val walletB = insertWallet(resolver, "B")
        val walletC = insertWallet(resolver, "C")
        val expenseA = insertExpense(resolver, walletA, category)
        val expenseB = insertExpense(resolver, walletB, category)
        insertExpense(resolver, walletC, category)
        val budgetId = insertBudget(resolver, Contract.BudgetType.CATEGORY, "<" + category + ">", walletA, walletB)
        PreferenceManager.setCurrentWallet(context, walletA)
        val intent = Intent(context, TransactionListActivity::class.java)
        intent.putExtra(TransactionListActivity.BUDGET_ID, budgetId)
        val expected: MutableSet<Long> = HashSet()
        expected.add(expenseA)
        expected.add(expenseB)
        assertEquals(expected, listedTransactionIds(intent))
    }

    @Test
    fun aCategoryListsOnlyTheRowsOfTheSelectedWallet() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TestDatabases.useFreshDatabase(context)
        val resolver = context.contentResolver
        val category = insertCategory(resolver)
        val walletA = insertWallet(resolver, "A")
        val walletB = insertWallet(resolver, "B")
        val expenseA = insertExpense(resolver, walletA, category)
        insertExpense(resolver, walletB, category)
        PreferenceManager.setCurrentWallet(context, walletA)
        val intent = Intent(context, TransactionListActivity::class.java)
        intent.putExtra(TransactionListActivity.CATEGORY_ID, category)
        val expected: MutableSet<Long> = HashSet()
        expected.add(expenseA)
        assertEquals(expected, listedTransactionIds(intent))
    }

    /**
     * Launches the activity, waits until its loader has delivered, and returns the ids of the
     * transaction rows it lists, leaving out the date headers.
     */
    private fun listedTransactionIds(intent: Intent): Set<Long> {
        val listed: MutableSet<Long> = HashSet()
        ActivityScenario.launch<TransactionListActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                var fragment: TransactionMultiPanelFragment? = null
                for (candidate in activity.supportFragmentManager.fragments) {
                    if (candidate is TransactionMultiPanelFragment) {
                        fragment = candidate
                    }
                }
                val loaders = LoaderManager.getInstance(fragment!!)
                val adapter = fragment.requireView()
                        .findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()!!.adapter!!
                for (i in 0 until 200) {
                    if (!(adapter.itemCount == 0 || loaders.hasRunningLoaders())) {
                        break
                    }
                    shadowOf(Looper.getMainLooper()).idle()
                    try {
                        Thread.sleep(25)
                    } catch (e: InterruptedException) {
                        throw AssertionError(e)
                    }
                }
                assertFalse("a load is still running", loaders.hasRunningLoaders())
                for (i in 0 until adapter.itemCount) {
                    if (adapter.getItemViewType(i) == TransactionHeaderCursor.TYPE_ITEM) {
                        listed.add(adapter.getItemId(i))
                    }
                }
            }
        }
        return listed
    }

    /**
     * The categories are stored only on a budget of the category type, any other type drops them.
     */
    private fun insertBudget(resolver: ContentResolver, type: Contract.BudgetType, categoryIds: String?, walletA: Long, walletB: Long): Long {
        val values = ContentValues()
        values.put(Contract.Budget.TYPE, type.value)
        values.put(Contract.Budget.MONEY, 100000L)
        values.put(Contract.Budget.CURRENCY, "EUR")
        values.put(Contract.Budget.WALLET_IDS, "<" + walletA + ">,<" + walletB + ">")
        values.put(Contract.Budget.CATEGORY_IDS, categoryIds)
        values.put(Contract.Budget.START_DATE, "2026-01-01")
        values.put(Contract.Budget.END_DATE, "2026-01-31")
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_BUDGETS, values)!!)
    }

    private fun insertCategory(resolver: ContentResolver): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, "Misc")
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun insertWallet(resolver: ContentResolver, name: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertExpense(resolver: ContentResolver, wallet: Long, category: Long): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, 200L)
        values.put(Contract.Transaction.DATE, "2026-01-15 12:00:00")
        values.put(Contract.Transaction.DESCRIPTION, "Row")
        values.put(Contract.Transaction.CATEGORY_ID, category)
        values.put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, wallet)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }
}
