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

package com.oriondev.moneywallet.ui.fragment.primary

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.database.BalanceLedger
import com.oriondev.moneywallet.storage.database.BalanceLedger.Companion.noon
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

import java.util.concurrent.CopyOnWriteArrayList

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class TransactionListBalanceTest {

    class WalletQueryCountingProvider : DataContentProvider() {

        companion object {

            val sWalletQueries: MutableList<Uri> = CopyOnWriteArrayList()
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?,
                           selectionArgs: Array<String>?, sortOrder: String?): Cursor? {
            if (uri.pathSegments.size == 2 && uri.pathSegments[0] == DataContentProvider.CONTENT_WALLETS.lastPathSegment) {
                sWalletQueries.add(uri)
            }
            return super.query(uri, projection, selection, selectionArgs, sortOrder)
        }
    }

    private lateinit var mContext: Context
    private lateinit var mLedger: BalanceLedger
    private var mCurrentWallet: Long = 0
    private var mCash: Long = 0

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mLedger = BalanceLedger(mContext)
        mCash = mLedger.insertWallet("Cash", 10000L)
        mCurrentWallet = PreferenceManager.getCurrentWallet()
        PreferenceManager.setCurrentWallet(mContext, mCash)
        PreferenceManager.setBalanceAfterTransactionEnabled(true)
        WalletQueryCountingProvider.sWalletQueries.clear()
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentWallet(mContext, mCurrentWallet)
        PreferenceManager.setBalanceAfterTransactionEnabled(false)
        PreferenceManager.setHideAmountsEnabled(false)
        PreferenceManager.setCollapsedPeriods(HashSet())
        PreferenceManager.setCurrentGroupType(Group.MONTHLY)
    }

    @Test
    fun everyCountedRowShowsTheStartMoneyPlusTheRowsUpToItAndTheNewestIsTheDrawerBalance() {
        val salary = mLedger.income(mCash, 30000L, noon(40), "salary")
        val rent = mLedger.expense(mCash, 1200L, noon(35), "rent")
        val food = mLedger.expense(mCash, 800L, noon(5), "food")
        val refund = mLedger.income(mCash, 250L, noon(3), "refund")
        withList { list ->
            val balances = balances(list)
            assertEquals(10000L + 30000L, balances[salary])
            assertEquals(10000L + 30000L - 1200L, balances[rent])
            assertEquals(10000L + 30000L - 1200L - 800L, balances[food])
            assertEquals(10000L + 30000L - 1200L - 800L + 250L, balances[refund])
            assertEquals(mLedger.drawerBalance(mCash), balances[refund])
            assertEquals(listOf(refund, food, rent, salary), balances.keys.toList())
        }
    }

    @Test
    fun anUnconfirmedANotCountedAndADatedAheadRowShowNoBalanceAndMoveNoOtherRow() {
        val salary = mLedger.income(mCash, 30000L, noon(40), "salary")
        val notCounted = mLedger.insertTransaction(mCash, mLedger.food, Contract.Direction.EXPENSE, 700L, noon(20),
                "not counted", true, false)
        val food = mLedger.expense(mCash, 800L, noon(5), "food")
        val unconfirmed = mLedger.insertTransaction(mCash, mLedger.food, Contract.Direction.EXPENSE, 1500L, noon(4),
                "unconfirmed", false, true)
        val refund = mLedger.income(mCash, 250L, noon(3), "refund")
        val ahead = mLedger.expense(mCash, 900L, BalanceLedger.twoHoursAhead(), "ahead")
        withList { list ->
            val balances = balances(list)
            assertNull(balances[notCounted])
            assertNull(balances[unconfirmed])
            assertNull(balances[ahead])
            assertTrue(balances.containsKey(notCounted) && balances.containsKey(unconfirmed) && balances.containsKey(ahead))
            assertEquals(10000L + 30000L, balances[salary])
            assertEquals(10000L + 30000L - 800L, balances[food])
            assertEquals(10000L + 30000L - 800L + 250L, balances[refund])
            assertEquals(mLedger.drawerBalance(mCash), balances[refund])
        }
    }

    @Test
    fun ofTwoRowsAtTheSameTimeTheHigherIdComesFirstAndItsBalanceIncludesTheOther() {
        val first = mLedger.expense(mCash, 300L, noon(2), "first")
        val second = mLedger.income(mCash, 1000L, noon(2), "second")
        withList { list ->
            val balances = balances(list)
            assertTrue(second > first)
            assertEquals(listOf(second, first), balances.keys.toList())
            assertEquals(10000L - 300L, balances[first])
            assertEquals(10000L - 300L + 1000L, balances[second])
        }
    }

    @Test
    fun aTransferOutItsFeeAndATransferInEachMoveTheBalanceByTheirSignedAmount() {
        val savings = mLedger.insertWallet("Savings", 5000L)
        mLedger.insertTransfer(mCash, savings, 2000L, 100L, noon(6), "out")
        mLedger.insertTransfer(savings, mCash, 500L, 0L, noon(3), "in")
        withList { list ->
            val rows = rows(list)
            assertEquals(3, rows.size)
            val transferIn = rows[0]
            val newerOut = rows[1]
            val olderOut = rows[2]
            assertEquals(Contract.Direction.INCOME, transferIn.direction)
            assertEquals(500L, transferIn.money)
            assertEquals(setOf(2000L, 100L), setOf(newerOut.money, olderOut.money))
            assertEquals(10000L - olderOut.money, olderOut.balance)
            assertEquals(10000L - 2000L - 100L, newerOut.balance)
            assertEquals(10000L - 2000L - 100L + 500L, transferIn.balance)
            assertEquals(mLedger.drawerBalance(mCash), transferIn.balance)
        }
    }

    @Test
    fun theTotalShowsNoBalanceAndReadsNoStartMoney() {
        mLedger.income(mCash, 30000L, noon(10), "salary")
        mLedger.expense(mCash, 800L, noon(5), "food")
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        val provider = Robolectric.setupContentProvider(WalletQueryCountingProvider::class.java,
                DataContentProvider.CONTENT_WALLETS.authority)
        try {
            withList { list ->
                val balances = balances(list)
                assertEquals(2, balances.size)
                for (balance in balances.values) {
                    assertNull(balance)
                }
                assertEveryBalanceViewGone(list)
                assertEquals(emptyList<Uri>(), WalletQueryCountingProvider.sWalletQueries)
            }
        } finally {
            provider.shutdown()
        }
    }

    @Test
    fun withTheSettingOffNoStartMoneyIsReadAndNoBalanceShowsUntilTheSettingIsOnAndTheListIsShownAgain() {
        val salary = mLedger.income(mCash, 30000L, noon(10), "salary")
        val food = mLedger.expense(mCash, 800L, noon(5), "food")
        PreferenceManager.setBalanceAfterTransactionEnabled(false)
        val provider = Robolectric.setupContentProvider(WalletQueryCountingProvider::class.java,
                DataContentProvider.CONTENT_WALLETS.authority)
        try {
            ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val off = TransactionListFragment()
                    val offList = loadedList(activity, off)
                    val offBalances = balances(offList)
                    assertEquals(2, offBalances.size)
                    for (balance in offBalances.values) {
                        assertNull(balance)
                    }
                    assertEveryBalanceViewGone(offList)
                    assertEquals(emptyList<Uri>(), WalletQueryCountingProvider.sWalletQueries)
                    PreferenceManager.setBalanceAfterTransactionEnabled(true)
                    activity.supportFragmentManager.beginTransaction().remove(off).commitNow()
                    val onList = loadedList(activity, TransactionListFragment())
                    val onBalances = balances(onList)
                    assertEquals(10000L + 30000L, onBalances[salary])
                    assertEquals(10000L + 30000L - 800L, onBalances[food])
                    assertEquals(View.VISIBLE, balanceViewOf(onList, food).visibility)
                    assertEquals(1, WalletQueryCountingProvider.sWalletQueries.size)
                }
            }
        } finally {
            provider.shutdown()
        }
    }

    @Test
    fun collapsingAPeriodLeavesTheBalancesOfThePeriodsAroundIt() {
        PreferenceManager.setCurrentGroupType(Group.DAILY)
        val salary = mLedger.income(mCash, 30000L, noon(30), "salary")
        mLedger.expense(mCash, 1200L, noon(20), "rent")
        val food = mLedger.expense(mCash, 800L, noon(10), "food")
        val formatter = MoneyFormatter.getInstance()
        val currency = CurrencyManager.getCurrency("EUR")
        withList { list ->
            assertEquals(formatter.getNotTintedString(currency, 10000L + 30000L), balanceViewOf(list, salary).text.toString())
            assertEquals(formatter.getNotTintedString(currency, 10000L + 30000L - 1200L - 800L),
                    balanceViewOf(list, food).text.toString())
            val middleHeader = list.layoutManager!!.findViewByPosition(2)!!
            middleHeader.findViewById<View>(R.id.period_toggle_image_view).performClick()
            layout(list)
            assertEquals(5, list.adapter!!.itemCount)
            assertEquals(formatter.getNotTintedString(currency, 10000L + 30000L), balanceViewOf(list, salary).text.toString())
            assertEquals(formatter.getNotTintedString(currency, 10000L + 30000L - 1200L - 800L),
                    balanceViewOf(list, food).text.toString())
            val balances = balances(list)
            assertEquals(10000L + 30000L, balances[salary])
            assertEquals(10000L + 30000L - 1200L - 800L, balances[food])
        }
    }

    @Test
    fun withHiddenAmountsTheBalanceAndItsDescriptionCarryTheMaskedTextAndNeverTheFigure() {
        PreferenceManager.setHideAmountsEnabled(true)
        val salary = mLedger.income(mCash, 30000L, noon(10), "salary")
        val currency = CurrencyManager.getCurrency("EUR")
        val masked = MoneyFormatter.getInstance().getNotTintedString(currency, 10000L + 30000L)
        val plainFormatter = MoneyFormatter.getInstance()
        plainFormatter.setHideAmountsEnabled(false)
        val plain = plainFormatter.getNotTintedString(currency, 10000L + 30000L)
        assertNotEquals(plain, masked)
        withList { list ->
            val view = balanceViewOf(list, salary)
            assertEquals(View.VISIBLE, view.visibility)
            assertEquals(masked, view.text.toString())
            assertEquals(mContext.getString(R.string.description_balance, masked), view.contentDescription.toString())
            assertFalse(view.text.any { it.isDigit() })
            assertFalse(view.contentDescription.toString().contains(plain))
        }
    }

    private class Row(val id: Long, val direction: Int, val money: Long, val balance: Long?)

    private fun rows(list: RecyclerView): List<Row> {
        val cursor = (list.adapter as TransactionCursorAdapter).getCursor()!!
        val type = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_ITEM_TYPE)
        val id = cursor.getColumnIndex(Contract.Transaction.ID)
        val direction = cursor.getColumnIndex(Contract.Transaction.DIRECTION)
        val money = cursor.getColumnIndex(Contract.Transaction.MONEY)
        val balance = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_ITEM_BALANCE)
        val rows = ArrayList<Row>()
        for (position in 0 until cursor.count) {
            cursor.moveToPosition(position)
            if (cursor.getInt(type) == TransactionHeaderCursor.TYPE_ITEM) {
                rows.add(Row(cursor.getLong(id), cursor.getInt(direction), cursor.getLong(money),
                        if (cursor.isNull(balance)) null else cursor.getLong(balance)))
            }
        }
        return rows
    }

    private fun balances(list: RecyclerView): LinkedHashMap<Long, Long?> {
        val balances = LinkedHashMap<Long, Long?>()
        for (row in rows(list)) {
            balances[row.id] = row.balance
        }
        return balances
    }

    private fun balanceViewOf(list: RecyclerView, transaction: Long): TextView {
        val adapter = list.adapter!!
        for (position in 0 until adapter.itemCount) {
            if (adapter.getItemViewType(position) == TransactionHeaderCursor.TYPE_ITEM && adapter.getItemId(position) == transaction) {
                return list.layoutManager!!.findViewByPosition(position)!!.findViewById(R.id.balance_text_view)
            }
        }
        throw AssertionError("transaction $transaction is not on screen")
    }

    private fun assertEveryBalanceViewGone(list: RecyclerView) {
        val adapter = list.adapter!!
        var items = 0
        for (position in 0 until adapter.itemCount) {
            if (adapter.getItemViewType(position) == TransactionHeaderCursor.TYPE_ITEM) {
                val view = list.layoutManager!!.findViewByPosition(position)!!.findViewById<TextView>(R.id.balance_text_view)
                assertEquals(View.GONE, view.visibility)
                assertNull(view.contentDescription)
                items++
            }
        }
        assertTrue(items > 0)
    }

    private fun withList(block: (RecyclerView) -> Unit) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                block(loadedList(activity, TransactionListFragment()))
            }
        }
    }

    private fun loadedList(activity: BackupListActivity, fragment: Fragment): RecyclerView {
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        val list = (fragment.view as AdvancedRecyclerView).getRecyclerView()!!
        var i = 0
        while (i < 200 && list.adapter!!.itemCount == 0) {
            idle()
            i++
        }
        layout(list)
        return list
    }

    private fun layout(list: RecyclerView) {
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
        list.layout(0, 0, 1080, 1920)
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        try {
            Thread.sleep(25)
        } catch (e: InterruptedException) {
            throw AssertionError(e)
        }
    }
}
