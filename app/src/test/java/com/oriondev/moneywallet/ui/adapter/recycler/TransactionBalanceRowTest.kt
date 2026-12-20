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

package com.oriondev.moneywallet.ui.adapter.recycler

import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.database.BalanceLedger
import com.oriondev.moneywallet.storage.database.BalanceLedger.Companion.noon
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class TransactionBalanceRowTest {

    companion object {

        private val COLUMNS = arrayOf(
                Contract.Transaction.ID,
                Contract.Transaction.TYPE,
                Contract.Transaction.DATE,
                Contract.Transaction.DIRECTION,
                Contract.Transaction.MONEY,
                Contract.Transaction.WALLET_CURRENCY,
                Contract.Transaction.CATEGORY_NAME,
                Contract.Transaction.CATEGORY_ICON,
                Contract.Transaction.CATEGORY_TAG,
                Contract.Transaction.DESCRIPTION,
                Contract.Transaction.CONFIRMED,
                Contract.Transaction.COUNT_IN_TOTAL
        )
    }

    private fun row(id: Long, direction: Int, money: Long, confirmed: Int): Array<Any?> {
        return arrayOf(
                id, Contract.TransactionType.STANDARD, "2019-03-15 10:00:00", direction,
                money, "EUR", "Category", null, null, "Description", confirmed, 1
        )
    }

    private fun listWith(cursor: Cursor): RecyclerView {
        val adapter = TransactionCursorAdapter(object : TransactionCursorAdapter.ActionListener {

            override fun onHeaderClick(startDate: Date, endDate: Date) {
            }

            override fun onTransactionClick(id: Long) {
            }

            override fun onSelectionChanged(count: Int) {
            }
        })
        adapter.changeCursor(cursor)
        val recyclerView = RecyclerView(ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
        recyclerView.layoutManager = LinearLayoutManager(recyclerView.context)
        recyclerView.adapter = adapter
        recyclerView.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        recyclerView.layout(0, 0, 1080, 2400)
        return recyclerView
    }

    private fun rowAt(recyclerView: RecyclerView, position: Int): View {
        return recyclerView.layoutManager!!.findViewByPosition(position)!!
    }

    @Test
    fun aCountedRowShowsItsBalanceUntintedThroughTheFormatterAndARowWithoutOneHidesTheView() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(2L, Contract.Direction.EXPENSE, 300L, 0))
        cursor.addRow(row(1L, Contract.Direction.EXPENSE, 1250L, 1))
        val list = listWith(TransactionHeaderCursor(cursor, Group.DAILY, null, null, 5000L))
        val counted = rowAt(list, 2)
        val balance = counted.findViewById<TextView>(R.id.balance_text_view)
        val expected = MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"), 5000L - 1250L)
        assertEquals(View.VISIBLE, balance.visibility)
        assertEquals(expected, balance.text.toString())
        assertFalse(balance.text is Spanned && (balance.text as Spanned)
                .getSpans(0, balance.text.length, ForegroundColorSpan::class.java).isNotEmpty())
        assertEquals(counted.findViewById<TextView>(R.id.date_text_view).currentTextColor, balance.currentTextColor)
        assertEquals(list.context.getString(R.string.description_balance, expected), balance.contentDescription.toString())
        val secondary = counted.findViewById<View>(R.id.secondary_text_view)
        assertTrue(secondary.right <= counted.findViewById<View>(R.id.balance_date_layout).left + balance.left)
        val unconfirmed = rowAt(list, 1).findViewById<TextView>(R.id.balance_text_view)
        assertEquals(View.GONE, unconfirmed.visibility)
        assertNull(unconfirmed.contentDescription)
    }

    @Test
    fun withTheBalanceGoneTheDescriptionEndsWhereItEndedBeforeTheBalanceExisted() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(1L, Contract.Direction.EXPENSE, 1250L, 1))
        val list = listWith(TransactionHeaderCursor(cursor, Group.DAILY, null, null))
        val item = rowAt(list, 1)
        val endMargin = list.resources.getDimensionPixelSize(R.dimen.material_component_lists_two_line_primary_text_end_margin)
        assertEquals(View.GONE, item.findViewById<View>(R.id.balance_text_view).visibility)
        assertEquals(item.findViewById<View>(R.id.balance_date_layout).left
                + item.findViewById<View>(R.id.date_text_view).left - endMargin,
                item.findViewById<View>(R.id.secondary_text_view).right)
    }

    @Test
    fun aFilteredListBuiltLikeTransactionMultiPanelFragmentShowsNoBalance() {
        assertNoBalanceOnAnyRow(Group.MONTHLY)
    }

    @Test
    fun theCalendarListBuiltLikeCalendarMultiPanelFragmentShowsNoBalance() {
        assertNoBalanceOnAnyRow(Group.DAILY)
    }

    private fun assertNoBalanceOnAnyRow(group: Group) {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        val ledger = BalanceLedger(context)
        val cash = ledger.insertWallet("Cash", 10000L)
        ledger.income(cash, 30000L, noon(10), "salary")
        ledger.expense(cash, 800L, noon(5), "food")
        val cursor = context.contentResolver.query(DataContentProvider.CONTENT_TRANSACTIONS, null,
                Contract.Transaction.WALLET_ID + " = " + cash, null, Contract.Transaction.DATE + " DESC")
        val wrapper = TransactionHeaderCursor(cursor, group, null, null)
        val balance = wrapper.getColumnIndex(TransactionHeaderCursor.COLUMN_ITEM_BALANCE)
        var items = 0
        for (position in 0 until wrapper.count) {
            wrapper.moveToPosition(position)
            assertTrue(wrapper.isNull(balance))
            if (!wrapper.isHeaderAt(position)) {
                items++
            }
        }
        assertEquals(2, items)
        val list = listWith(wrapper)
        for (position in 0 until list.adapter!!.itemCount) {
            if (list.adapter!!.getItemViewType(position) == TransactionHeaderCursor.TYPE_ITEM) {
                assertEquals(View.GONE, rowAt(list, position).findViewById<View>(R.id.balance_text_view).visibility)
            }
        }
    }
}
