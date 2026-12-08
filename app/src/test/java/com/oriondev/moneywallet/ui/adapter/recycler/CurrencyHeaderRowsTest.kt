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

import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.CurrencyHeaderCursor

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Collections
import java.util.Date
import java.util.HashSet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/**
 * The search list with a header before each currency. It lays out as: 0 Euro, 1 id 1, 2 id 2
 * which is a transfer leg, 3 Japanese Yen, 4 id 3, 5 a code this installation does not know,
 * 6 id 4.
 */
@RunWith(RobolectricTestRunner::class)
class CurrencyHeaderRowsTest {

    companion object {

        private const val DAY = "2026-01-15 12:00:00"

        private val COLUMNS = arrayOf(
                Contract.Transaction.ID,
                Contract.Transaction.TYPE,
                Contract.Transaction.DATE,
                Contract.Transaction.DIRECTION,
                Contract.Transaction.MONEY,
                Contract.Transaction.WALLET_CURRENCY,
                Contract.Transaction.CONFIRMED,
                Contract.Transaction.COUNT_IN_TOTAL,
                Contract.Transaction.CATEGORY_NAME,
                Contract.Transaction.CATEGORY_ICON,
                Contract.Transaction.CATEGORY_TAG,
                Contract.Transaction.DESCRIPTION
        )
    }

    @Before
    fun loadTheCurrenciesAndClearTheStoredPeriods() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        PreferenceManager.setCollapsedPeriods(Collections.emptySet<String>())
    }

    private fun threeCurrencies(): CurrencyHeaderCursor {
        val cursor = MatrixCursor(COLUMNS)
        addRow(cursor, 1L, Contract.TransactionType.STANDARD, "EUR")
        addRow(cursor, 2L, Contract.TransactionType.TRANSFER, "EUR")
        addRow(cursor, 3L, Contract.TransactionType.STANDARD, "JPY")
        addRow(cursor, 4L, Contract.TransactionType.STANDARD, "XTS")
        return CurrencyHeaderCursor(cursor)
    }

    private fun addRow(cursor: MatrixCursor, id: Long, type: Int, currency: String) {
        cursor.addRow(arrayOf<Any?>(
                id, type, DAY, Contract.Direction.EXPENSE, 1000L, currency, 1, 1, "Category", null,
                null, "Description"
        ))
    }

    private fun listWith(adapter: TransactionCursorAdapter): RecyclerView {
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

    private fun childAt(recyclerView: RecyclerView, position: Int): View {
        val view = recyclerView.layoutManager!!.findViewByPosition(position)
        assertNotNull("nothing was laid out at position " + position, view)
        return view!!
    }

    private fun adapter(listener: Records): TransactionCursorAdapter {
        // as the search screen builds it
        val adapter = TransactionCursorAdapter(listener)
        adapter.changeCursor(threeCurrencies())
        return adapter
    }

    private fun selected(adapter: TransactionCursorAdapter): Set<Long> {
        val ids: MutableSet<Long> = HashSet()
        for (id in adapter.getSelectedIds()) {
            ids.add(id)
        }
        return ids
    }

    private fun ids(vararg ids: Long): Set<Long> {
        return HashSet(ids.asList())
    }

    @Test
    fun theListCountsEveryRowAndEveryHeader() {
        assertEquals(7, adapter(Records()).itemCount)
    }

    @Test
    fun eachHeaderReadsTheCurrencyNameAndCodeOrTheCodeAloneWhenUnknown() {
        val list = listWith(adapter(Records()))
        assertEquals("Euro (EUR)", (childAt(list, 0) as TextView).text.toString())
        assertEquals("Japanese Yen (JPY)", (childAt(list, 3) as TextView).text.toString())
        assertEquals("XTS", (childAt(list, 5) as TextView).text.toString())
    }

    @Test
    fun aHeaderIsAnAccessibilityHeadingAndAnItemIsNot() {
        val list = listWith(adapter(Records()))
        assertTrue(ViewCompat.isAccessibilityHeading(childAt(list, 0)))
        assertFalse(ViewCompat.isAccessibilityHeading(childAt(list, 1)))
    }

    @Test
    fun aTapOrALongPressOnAHeaderOpensAndSelectsNothing() {
        val listener = Records()
        val adapter = adapter(listener)
        val list = listWith(adapter)
        val header = childAt(list, 3)
        assertFalse(header.hasOnClickListeners())
        assertFalse(header.performClick())
        assertFalse(header.performLongClick())
        assertEquals(-1L, listener.mOpenedId)
        assertFalse(listener.mHeaderClicked)
        assertTrue(selected(adapter).isEmpty())
        childAt(list, 4).performClick()
        assertEquals(3L, listener.mOpenedId)
    }

    @Test
    fun selectAllTakesOnlyTheRowsAndSkipsTheTransferLeg() {
        val listener = Records()
        val adapter = adapter(listener)
        adapter.selectAll()
        assertEquals(ids(1L, 3L, 4L), selected(adapter))
        assertEquals(3, listener.mSelectionCount)
    }

    @Test
    fun aRestoredSelectionKeepsTheRowsOnScreenAndDropsTheRest() {
        val listener = Records()
        val adapter = adapter(listener)
        adapter.setSelectedIds(longArrayOf(1L, 4L, 99L))
        assertEquals(ids(1L, 4L), selected(adapter))
        assertEquals(2, listener.mSelectionCount)
    }

    @Test
    fun aCurrencyHeaderNeverFoldsWhateverPeriodsAreStored() {
        val adapter = adapter(Records())
        // the key a header with no period and no grouping would come to
        PreferenceManager.setCollapsedPeriods(Collections.singleton("0:null"))
        adapter.reloadCollapsedPeriods()
        assertEquals(7, adapter.itemCount)
    }

    private class Records : TransactionCursorAdapter.ActionListener {

        internal var mOpenedId = -1L
        internal var mSelectionCount = -1
        internal var mHeaderClicked = false

        override fun onHeaderClick(startDate: Date, endDate: Date) {
            mHeaderClicked = true
        }

        override fun onTransactionClick(id: Long) {
            mOpenedId = id
        }

        override fun onSelectionChanged(count: Int) {
            mSelectionCount = count
        }
    }
}
