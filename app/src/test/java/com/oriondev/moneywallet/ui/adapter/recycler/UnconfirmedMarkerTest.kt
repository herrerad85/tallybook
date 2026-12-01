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

import android.database.Cursor
import android.database.MatrixCursor
import android.view.ContextThemeWrapper
import android.view.View

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Arrays
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame

@RunWith(RobolectricTestRunner::class)
class UnconfirmedMarkerTest {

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
                Contract.Transaction.DESCRIPTION,
                Contract.Transaction.CONFIRMED
        )
    }

    private fun row(id: Long, confirmed: Int): Array<Any?> {
        return arrayOf(
                id, Contract.TransactionType.STANDARD, "2019-03-15 10:00:00", Contract.Direction.EXPENSE,
                1000L, "EUR", "Category", null, "Description", confirmed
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

    private fun markerAt(recyclerView: RecyclerView, position: Int): View {
        val view = recyclerView.layoutManager!!.findViewByPosition(position)
        assertNotNull("nothing was laid out at position " + position, view)
        return view!!.findViewById(R.id.unconfirmed_image_view)
    }

    @Test
    fun theMarkerShowsOnlyOnAnUnconfirmedRow() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(1L, 1))
        cursor.addRow(row(2L, 0))
        val list = listWith(cursor)
        val confirmed = markerAt(list, 0)
        assertEquals(View.GONE, confirmed.visibility)
        assertNull(confirmed.contentDescription)
        val unconfirmed = markerAt(list, 1)
        assertEquals(View.VISIBLE, unconfirmed.visibility)
        assertEquals(list.context.getString(R.string.search_value_unconfirmed),
                unconfirmed.contentDescription)
    }

    @Test
    fun aRecycledRowHidesTheMarkerWhenItsNextRowIsConfirmed() {
        val unconfirmedCursor = MatrixCursor(COLUMNS)
        unconfirmedCursor.addRow(row(1L, 0))
        val list = listWith(unconfirmedCursor)
        val before = markerAt(list, 0)
        assertEquals(View.VISIBLE, before.visibility)
        val confirmedCursor = MatrixCursor(COLUMNS)
        confirmedCursor.addRow(row(2L, 1))
        (list.adapter as TransactionCursorAdapter).changeCursor(confirmedCursor)
        list.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        list.layout(0, 0, 1080, 2400)
        val after = markerAt(list, 0)
        assertSame("the row was not reused, so this did not test a rebind", before, after)
        assertEquals(View.GONE, after.visibility)
        assertNull(after.contentDescription)
    }

    @Test
    fun aCursorWithoutTheConfirmedColumnShowsNoMarker() {
        val cursor = MatrixCursor(Arrays.copyOf(COLUMNS, COLUMNS.size - 1))
        cursor.addRow(Arrays.copyOf(row(1L, 0), COLUMNS.size - 1))
        val marker = markerAt(listWith(cursor), 0)
        assertEquals(View.GONE, marker.visibility)
        assertNull(marker.contentDescription)
    }
}
