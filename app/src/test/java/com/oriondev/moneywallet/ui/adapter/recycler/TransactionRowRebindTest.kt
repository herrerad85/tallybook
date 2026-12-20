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

import android.database.MatrixCursor
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xxhdpi")
class TransactionRowRebindTest {

    companion object {

        private const val NARROW_DATE = "2019-03-01 10:00:00"

        private const val WIDE_DATE = "2019-03-13 10:00:00"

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

    private fun cursorWith(date: String): TransactionHeaderCursor {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(arrayOf<Any?>(1L, Contract.TransactionType.STANDARD, date, Contract.Direction.EXPENSE,
                1250L, "EUR", "Category", null, null, "Description", 1, 1))
        return TransactionHeaderCursor(cursor, Group.DAILY, null, null)
    }

    private fun adapter(): TransactionCursorAdapter {
        return TransactionCursorAdapter(object : TransactionCursorAdapter.ActionListener {

            override fun onHeaderClick(startDate: Date, endDate: Date) {
            }

            override fun onTransactionClick(id: Long) {
            }

            override fun onSelectionChanged(count: Int) {
            }
        })
    }

    private fun listShowing(adapter: TransactionCursorAdapter): RecyclerView {
        val recyclerView = RecyclerView(ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
        recyclerView.layoutManager = LinearLayoutManager(recyclerView.context)
        recyclerView.adapter = adapter
        layOut(recyclerView)
        return recyclerView
    }

    private fun layOut(recyclerView: RecyclerView) {
        recyclerView.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        recyclerView.layout(0, 0, 1080, 2400)
    }

    private fun itemRow(recyclerView: RecyclerView): View {
        return recyclerView.layoutManager!!.findViewByPosition(1)!!
    }

    private fun dateRightInRow(row: View): Int {
        return row.findViewById<View>(R.id.balance_date_layout).left + row.findViewById<View>(R.id.date_text_view).right
    }

    private fun assertRecycledRowMatchesAFreshOne(firstDate: String, secondDate: String) {
        val adapter = adapter()
        adapter.changeCursor(cursorWith(firstDate))
        val list = listShowing(adapter)
        val row = itemRow(list)
        val firstWidth = row.findViewById<TextView>(R.id.date_text_view).width
        adapter.changeCursor(cursorWith(secondDate))
        layOut(list)
        assertSame(row, itemRow(list))
        val freshAdapter = adapter()
        freshAdapter.changeCursor(cursorWith(secondDate))
        val fresh = itemRow(listShowing(freshAdapter))
        val freshDate = fresh.findViewById<TextView>(R.id.date_text_view)
        val reboundDate = row.findViewById<TextView>(R.id.date_text_view)
        assertNotEquals(firstWidth, freshDate.width)
        assertEquals(freshDate.text.toString(), reboundDate.text.toString())
        assertEquals(freshDate.width, reboundDate.width)
        assertEquals(dateRightInRow(fresh), dateRightInRow(row))
        assertEquals(0, reboundDate.layout.getEllipsisCount(0))
    }

    @Test
    fun aRecycledRowGivenAWiderDateMeasuresItLikeAFreshRow() {
        assertRecycledRowMatchesAFreshOne(NARROW_DATE, WIDE_DATE)
    }

    @Test
    fun aRecycledRowGivenANarrowerDateMeasuresItLikeAFreshRow() {
        assertRecycledRowMatchesAFreshOne(WIDE_DATE, NARROW_DATE)
    }
}
