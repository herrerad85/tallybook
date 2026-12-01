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
import android.view.ContextThemeWrapper
import android.view.View

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue

/**
 * Selection in the transaction lists. The list with headers used here lays out as: 0 header of
 * the 15th, 1 id 1, 2 id 2, 3 id 3 which is a transfer leg, 4 header of the 14th, 5 id 4, 6 id 5.
 * A click reads its row through getAdapterPosition, which answers nothing between a change and
 * the next layout, so the list is laid out again after every change a later click depends on.
 */
@RunWith(RobolectricTestRunner::class)
class TransactionSelectionTest {

    companion object {

        private const val FIRST_DAY = "0:2019-03-15 00:00:00"
        private const val DAY_15 = "2019-03-15 10:00:00"
        private const val DAY_14 = "2019-03-14 10:00:00"

        private const val STANDARD = Contract.TransactionType.STANDARD
        private const val TRANSFER = Contract.TransactionType.TRANSFER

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
    fun clearTheStoredPeriods() {
        PreferenceManager.setCollapsedPeriods(Collections.emptySet<String>())
    }

    private fun bareCursor(ids: LongArray, types: IntArray, dates: Array<String>): MatrixCursor {
        val cursor = MatrixCursor(COLUMNS)
        for (row in 0 until ids.size) {
            cursor.addRow(arrayOf<Any?>(
                    ids[row], types[row], dates[row], Contract.Direction.EXPENSE, 1000L, "EUR",
                    1, 1, "Category", null, null, "Description"
            ))
        }
        return cursor
    }

    private fun twoDays(): TransactionHeaderCursor {
        return TransactionHeaderCursor(bareCursor(
                longArrayOf(1L, 2L, 3L, 4L, 5L),
                intArrayOf(STANDARD, STANDARD, TRANSFER, STANDARD, STANDARD),
                arrayOf(DAY_15, DAY_15, DAY_15, DAY_14, DAY_14)), Group.DAILY, null, null)
    }

    private fun adapter(listener: Records, cursor: Cursor?): TransactionCursorAdapter {
        val adapter = TransactionCursorAdapter(listener, true)
        adapter.changeCursor(cursor)
        return adapter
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
    fun aLongPressSelectsARowAndATapThenTogglesInsteadOfOpeningIt() {
        val listener = Records()
        val adapter = adapter(listener, twoDays())
        val list = listWith(adapter)
        assertTrue(childAt(list, 1).performLongClick())
        assertEquals(ids(1L), selected(adapter))
        assertEquals(1, listener.mSelectionCount)
        layOut(list)
        assertTrue(childAt(list, 1).isActivated)
        assertFalse(childAt(list, 2).isActivated)
        childAt(list, 2).performClick()
        assertEquals(ids(1L, 2L), selected(adapter))
        layOut(list)
        childAt(list, 1).performClick()
        assertEquals(ids(2L), selected(adapter))
        assertEquals(-1L, listener.mOpenedId)
        layOut(list)
        childAt(list, 2).performClick()
        assertTrue(selected(adapter).isEmpty())
        assertEquals(0, listener.mSelectionCount)
        layOut(list)
        // nothing selected, so a tap opens the row again
        childAt(list, 1).performClick()
        assertEquals(1L, listener.mOpenedId)
    }

    @Test
    fun aTransferLegCannotBeSelectedByLongPressOrByTap() {
        val listener = Records()
        val adapter = adapter(listener, twoDays())
        val list = listWith(adapter)
        assertFalse(childAt(list, 3).performLongClick())
        assertTrue(selected(adapter).isEmpty())
        childAt(list, 1).performLongClick()
        layOut(list)
        childAt(list, 3).performClick()
        assertEquals(ids(1L), selected(adapter))
        assertEquals(-1L, listener.mOpenedId)
    }

    @Test
    fun aHeaderCannotBeSelectedAndItsTapStillOpensTheReport() {
        val listener = Records()
        val adapter = adapter(listener, twoDays())
        val list = listWith(adapter)
        assertFalse(childAt(list, 0).performLongClick())
        assertTrue(selected(adapter).isEmpty())
        assertEquals(-1, listener.mSelectionCount)
        childAt(list, 1).performLongClick()
        layOut(list)
        childAt(list, 4).performClick()
        assertTrue(listener.mHeaderClicked)
        assertEquals(ids(1L), selected(adapter))
    }

    @Test
    fun selectAllSkipsRowsInACollapsedPeriodAndTransferLegs() {
        val listener = Records()
        val adapter = adapter(listener, twoDays())
        adapter.selectAll()
        assertEquals(ids(1L, 2L, 4L, 5L), selected(adapter))
        assertEquals(4, listener.mSelectionCount)
        adapter.clearSelection()
        PreferenceManager.setCollapsedPeriods(Collections.singleton(FIRST_DAY))
        adapter.reloadCollapsedPeriods()
        adapter.selectAll()
        assertEquals(ids(4L, 5L), selected(adapter))
    }

    @Test
    fun withoutHeadersSelectAllTakesEveryRowButTheTransferLegs() {
        val adapter = adapter(Records(), bareCursor(
                longArrayOf(1L, 2L, 3L),
                intArrayOf(STANDARD, TRANSFER, STANDARD),
                arrayOf(DAY_15, DAY_15, DAY_14)))
        adapter.selectAll()
        assertEquals(ids(1L, 3L), selected(adapter))
    }

    @Test
    fun theSelectionIsKeptByIdAcrossACursorSwapAndDropsIdsThatAreGone() {
        val listener = Records()
        val adapter = adapter(listener, twoDays())
        adapter.setSelectedIds(longArrayOf(2L, 4L))
        assertEquals(2, listener.mSelectionCount)
        // id 4 is gone, and id 2 moves up from position 2 to position 1
        adapter.changeCursor(TransactionHeaderCursor(bareCursor(
                longArrayOf(2L, 7L, 5L),
                intArrayOf(STANDARD, STANDARD, STANDARD),
                arrayOf(DAY_15, DAY_15, DAY_14)), Group.DAILY, null, null))
        assertEquals(ids(2L), selected(adapter))
        assertEquals(1, listener.mSelectionCount)
        val list = listWith(adapter)
        assertTrue(childAt(list, 1).isActivated)
        assertFalse(childAt(list, 2).isActivated)
    }

    @Test
    fun aSelectedRowIsDroppedWhenItsPeriodIsCollapsedAndExpandingDoesNotBringItBack() {
        val listener = Records()
        val adapter = adapter(listener, twoDays())
        adapter.setSelectedIds(longArrayOf(1L, 4L))
        assertEquals(2, listener.mSelectionCount)
        adapter.togglePeriod(FIRST_DAY)
        assertEquals(ids(4L), selected(adapter))
        assertEquals(1, listener.mSelectionCount)
        adapter.togglePeriod(FIRST_DAY)
        assertEquals(ids(4L), selected(adapter))
        assertEquals(1, listener.mSelectionCount)
    }

    @Test
    fun aPeriodCollapsedInTheOtherListDropsItsSelectedRowsHereOnReload() {
        val listener = Records()
        val adapter = adapter(listener, twoDays())
        adapter.setSelectedIds(longArrayOf(1L, 4L))
        PreferenceManager.setCollapsedPeriods(Collections.singleton(FIRST_DAY))
        adapter.reloadCollapsedPeriods()
        assertEquals(ids(4L), selected(adapter))
        assertEquals(1, listener.mSelectionCount)
    }

    @Test
    fun aRestoredSelectionWaitsForTheFirstLoadWhenThePeriodsAreReloadedBeforeIt() {
        val listener = Records()
        val adapter = TransactionCursorAdapter(listener, true)
        adapter.setSelectedIds(longArrayOf(1L, 4L))
        PreferenceManager.setCollapsedPeriods(Collections.singleton(FIRST_DAY))
        adapter.reloadCollapsedPeriods()
        assertEquals(ids(1L, 4L), selected(adapter))
        adapter.changeCursor(twoDays())
        assertEquals(ids(4L), selected(adapter))
        assertEquals(1, listener.mSelectionCount)
    }

    @Test
    fun withoutHeadersACursorSwapDropsASelectedIdThatIsGoneAndKeepsTheOneStillThere() {
        val listener = Records()
        val adapter = adapter(listener, bareCursor(
                longArrayOf(1L, 2L, 3L),
                intArrayOf(STANDARD, STANDARD, STANDARD),
                arrayOf(DAY_15, DAY_15, DAY_14)))
        adapter.setSelectedIds(longArrayOf(1L, 3L))
        adapter.changeCursor(bareCursor(
                longArrayOf(3L, 6L),
                intArrayOf(STANDARD, STANDARD),
                arrayOf(DAY_15, DAY_14)))
        assertEquals(ids(3L), selected(adapter))
        assertEquals(1, listener.mSelectionCount)
    }

    /**
     * The marker over the provider's own rows, from SplitLedger. RECEIPT reads as Groceries,
     * Household and Fuel, EXACT as Pharmacy and Fuel with nothing left for Groceries, TWICE as
     * Groceries and Household twice, which is two categories. OVER holds parts past its total and
     * reads as unsplit, and so does PLAIN_CASH, which has none.
     */
    @Test
    fun theSplitMarkerShowsOnlyOnARowThatReadsAsSplit() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        SplitLedger.build(context)
        val ids = longArrayOf(SplitLedger.RECEIPT, SplitLedger.EXACT, SplitLedger.OVER, SplitLedger.TWICE, SplitLedger.PLAIN_CASH)
        val cursor = context.contentResolver.query(DataContentProvider.CONTENT_TRANSACTIONS, null,
                Contract.Transaction.ID + " IN (" + ids[0] + ", " + ids[1] + ", " + ids[2] + ", " + ids[3] +
                        ", " + ids[4] + ")", null, Contract.Transaction.ID + " ASC")
        val adapter = adapter(Records(), cursor)
        val list = listWith(adapter)
        val categories = intArrayOf(3, 2, 0, 2, 0)
        for (position in 0 until ids.size) {
            val marker = childAt(list, position).findViewById<View>(R.id.split_image_view)
            if (categories[position] == 0) {
                assertEquals("row " + ids[position], View.GONE, marker.visibility)
            } else {
                assertEquals("row " + ids[position], View.VISIBLE, marker.visibility)
                assertEquals(context.resources.getQuantityString(R.plurals.description_split_categories,
                        categories[position], categories[position]), marker.contentDescription)
            }
        }
        adapter.changeCursor(null)
    }

    /** A row view reused for a row that reads as unsplit drops the marker of the row before. */
    @Test
    fun aReusedRowDropsTheSplitMarker() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        SplitLedger.build(context)
        val adapter = adapter(Records(), context.contentResolver.query(
                DataContentProvider.CONTENT_TRANSACTIONS, null, Contract.Transaction.ID + " = " + SplitLedger.RECEIPT, null, null))
        val list = listWith(adapter)
        val row = childAt(list, 0)
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.split_image_view).visibility)
        adapter.changeCursor(context.contentResolver.query(
                DataContentProvider.CONTENT_TRANSACTIONS, null, Contract.Transaction.ID + " = " + SplitLedger.PLAIN_CASH, null, null))
        layOut(list)
        assertSame("the row view was not reused", row, childAt(list, 0))
        val marker = row.findViewById<View>(R.id.split_image_view)
        assertEquals(View.GONE, marker.visibility)
        assertNull(marker.contentDescription)
        adapter.changeCursor(null)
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
