package com.oriondev.moneywallet.ui.adapter.recycler

import android.database.MatrixCursor
import android.view.ContextThemeWrapper
import android.view.View

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.wrapper.TransferHeaderCursor
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Calendar
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assume.assumeTrue

@RunWith(RobolectricTestRunner::class)
class DatedAheadRowTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private val TRANSACTION_COLUMNS = arrayOf(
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

        private val TRANSFER_COLUMNS = arrayOf(
                Contract.Transfer.ID,
                Contract.Transfer.DATE,
                Contract.Transfer.DESCRIPTION,
                Contract.Transfer.TRANSACTION_FROM_WALLET_NAME,
                Contract.Transfer.TRANSACTION_FROM_WALLET_CURRENCY,
                Contract.Transfer.TRANSACTION_TO_WALLET_NAME,
                Contract.Transfer.TRANSACTION_TO_WALLET_ICON,
                Contract.Transfer.TRANSACTION_FROM_MONEY
        )
    }

    private fun yearsFromNow(years: Int): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.YEAR, years)
        return DateUtils.getSQLDateTimeString(calendar.time)
    }

    private fun minutesFromNow(minutes: Int): String {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.MINUTE, minutes)
        return DateUtils.getSQLDateTimeString(calendar.time)
    }

    private fun transaction(id: Long, date: String, confirmed: Int): Array<Any?> {
        return arrayOf(
                id, Contract.TransactionType.STANDARD, date, Contract.Direction.EXPENSE,
                1000L, "EUR", "Category", null, "Description", confirmed
        )
    }

    private fun transfer(id: Long, date: String): Array<Any?> {
        return arrayOf(id, date, "Description", "Cash", "EUR", "Bank", ICON, 1000L)
    }

    private fun transactionAdapter(): TransactionCursorAdapter {
        return TransactionCursorAdapter(object : TransactionCursorAdapter.ActionListener {

            override fun onHeaderClick(startDate: Date, endDate: Date) {
            }

            override fun onTransactionClick(id: Long) {
            }

            override fun onSelectionChanged(count: Int) {
            }
        })
    }

    private fun listWith(adapter: RecyclerView.Adapter<*>): RecyclerView {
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

    private fun viewAt(recyclerView: RecyclerView, position: Int, id: Int): View {
        val row = recyclerView.layoutManager!!.findViewByPosition(position)
        assertNotNull("nothing was laid out at position " + position, row)
        return row!!.findViewById(id)
    }

    private fun assertDatedAhead(list: RecyclerView, marker: View) {
        assertEquals(View.VISIBLE, marker.visibility)
        assertEquals(list.context.getString(R.string.description_dated_ahead), marker.contentDescription)
    }

    private fun assertNotDatedAhead(marker: View) {
        assertEquals(View.GONE, marker.visibility)
        assertNull(marker.contentDescription)
    }

    @Test
    fun theCalendarShowsOnlyOnATransactionDatedAhead() {
        val cursor = MatrixCursor(TRANSACTION_COLUMNS)
        cursor.addRow(transaction(1L, yearsFromNow(1), 1))
        cursor.addRow(transaction(2L, yearsFromNow(-1), 1))
        val adapter = transactionAdapter()
        adapter.changeCursor(cursor)
        val list = listWith(adapter)
        assertDatedAhead(list, viewAt(list, 0, R.id.future_image_view))
        assertNotDatedAhead(viewAt(list, 1, R.id.future_image_view))
    }

    @Test
    fun anUnconfirmedTransactionDatedAheadShowsTheClockAndTheCalendar() {
        val cursor = MatrixCursor(TRANSACTION_COLUMNS)
        cursor.addRow(transaction(1L, yearsFromNow(1), 0))
        val adapter = transactionAdapter()
        adapter.changeCursor(cursor)
        val list = listWith(adapter)
        assertEquals(View.VISIBLE, viewAt(list, 0, R.id.unconfirmed_image_view).visibility)
        assertDatedAhead(list, viewAt(list, 0, R.id.future_image_view))
    }

    @Test
    fun theCalendarShowsOnlyOnATransferDatedAhead() {
        val cursor = MatrixCursor(TRANSFER_COLUMNS)
        cursor.addRow(transfer(1L, yearsFromNow(1)))
        cursor.addRow(transfer(2L, yearsFromNow(-1)))
        val adapter = TransferCursorAdapter(null)
        adapter.changeCursor(TransferHeaderCursor(cursor, Group.DAILY))
        val list = listWith(adapter)
        assertDatedAhead(list, viewAt(list, 1, R.id.future_image_view))
        assertNotDatedAhead(viewAt(list, 3, R.id.future_image_view))
    }

    @Test
    fun theCalendarShowsOnATransactionDatedAheadByMinutes() {
        val date = minutesFromNow(10)
        assumeTrue(date.compareTo(DateUtils.getSQLDateTimeString(Date())) > 0)
        val cursor = MatrixCursor(TRANSACTION_COLUMNS)
        cursor.addRow(transaction(1L, date, 1))
        val adapter = transactionAdapter()
        adapter.changeCursor(cursor)
        val list = listWith(adapter)
        assertDatedAhead(list, viewAt(list, 0, R.id.future_image_view))
    }

    @Test
    fun theCalendarShowsOnATransferDatedAheadByMinutes() {
        val date = minutesFromNow(10)
        assumeTrue(date.compareTo(DateUtils.getSQLDateTimeString(Date())) > 0)
        val cursor = MatrixCursor(TRANSFER_COLUMNS)
        cursor.addRow(transfer(1L, date))
        val adapter = TransferCursorAdapter(null)
        adapter.changeCursor(TransferHeaderCursor(cursor, Group.DAILY))
        val list = listWith(adapter)
        assertDatedAhead(list, viewAt(list, 1, R.id.future_image_view))
    }

    @Test
    fun theCalendarDoesNotShowOnATransactionDatedMinutesAgo() {
        val date = minutesFromNow(-10)
        assumeTrue(date.compareTo(DateUtils.getSQLDateTimeString(Date())) < 0)
        val cursor = MatrixCursor(TRANSACTION_COLUMNS)
        cursor.addRow(transaction(1L, date, 1))
        val adapter = transactionAdapter()
        adapter.changeCursor(cursor)
        val list = listWith(adapter)
        assertNotDatedAhead(viewAt(list, 0, R.id.future_image_view))
    }

    @Test
    fun theCalendarDoesNotShowOnATransferDatedMinutesAgo() {
        val date = minutesFromNow(-10)
        assumeTrue(date.compareTo(DateUtils.getSQLDateTimeString(Date())) < 0)
        val cursor = MatrixCursor(TRANSFER_COLUMNS)
        cursor.addRow(transfer(1L, date))
        val adapter = TransferCursorAdapter(null)
        adapter.changeCursor(TransferHeaderCursor(cursor, Group.DAILY))
        val list = listWith(adapter)
        assertNotDatedAhead(viewAt(list, 1, R.id.future_image_view))
    }

    @Test
    fun theCalendarDoesNotShowOnATransactionDatedWithAnOffset() {
        val cursor = MatrixCursor(TRANSACTION_COLUMNS)
        cursor.addRow(transaction(1L, minutesFromNow(60) + "+14:00", 1))
        val adapter = transactionAdapter()
        adapter.changeCursor(cursor)
        val list = listWith(adapter)
        assertNotDatedAhead(viewAt(list, 0, R.id.future_image_view))
    }

    @Test
    fun theCalendarDoesNotShowOnATransferDatedWithAnOffset() {
        val cursor = MatrixCursor(TRANSFER_COLUMNS)
        cursor.addRow(transfer(1L, minutesFromNow(60) + "+14:00"))
        val adapter = TransferCursorAdapter(null)
        adapter.changeCursor(TransferHeaderCursor(cursor, Group.DAILY))
        val list = listWith(adapter)
        assertNotDatedAhead(viewAt(list, 1, R.id.future_image_view))
    }

    @Test
    fun aRecycledTransactionRowHidesTheCalendarWhenItsNextRowIsNotDatedAhead() {
        val aheadCursor = MatrixCursor(TRANSACTION_COLUMNS)
        aheadCursor.addRow(transaction(1L, yearsFromNow(1), 1))
        val adapter = transactionAdapter()
        adapter.changeCursor(aheadCursor)
        val list = listWith(adapter)
        val before = list.findViewHolderForAdapterPosition(0)
        assertNotNull(before)
        assertDatedAhead(list, before!!.itemView.findViewById(R.id.future_image_view))
        val backCursor = MatrixCursor(TRANSACTION_COLUMNS)
        backCursor.addRow(transaction(2L, yearsFromNow(-1), 1))
        adapter.changeCursor(backCursor)
        list.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        list.layout(0, 0, 1080, 2400)
        val after = list.findViewHolderForAdapterPosition(0)
        assertNotNull(after)
        assertSame("the row was not reused, so this did not test a rebind", before.itemView, after!!.itemView)
        assertNotDatedAhead(after.itemView.findViewById(R.id.future_image_view))
    }

    @Test
    fun aRecycledTransferRowHidesTheCalendarWhenItsNextRowIsNotDatedAhead() {
        val aheadCursor = MatrixCursor(TRANSFER_COLUMNS)
        aheadCursor.addRow(transfer(1L, yearsFromNow(1)))
        val adapter = TransferCursorAdapter(null)
        adapter.changeCursor(TransferHeaderCursor(aheadCursor, Group.DAILY))
        val list = listWith(adapter)
        val before = list.findViewHolderForAdapterPosition(1)
        assertNotNull(before)
        assertDatedAhead(list, before!!.itemView.findViewById(R.id.future_image_view))
        val backCursor = MatrixCursor(TRANSFER_COLUMNS)
        backCursor.addRow(transfer(2L, yearsFromNow(-1)))
        adapter.changeCursor(TransferHeaderCursor(backCursor, Group.DAILY))
        list.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        list.layout(0, 0, 1080, 2400)
        val after = list.findViewHolderForAdapterPosition(1)
        assertNotNull(after)
        assertSame("the row was not reused, so this did not test a rebind", before.itemView, after!!.itemView)
        assertNotDatedAhead(after.itemView.findViewById(R.id.future_image_view))
    }
}
