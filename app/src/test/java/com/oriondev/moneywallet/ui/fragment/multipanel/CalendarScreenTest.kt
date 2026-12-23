package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.loader.app.LoaderManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.activity.CalendarActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.ui.view.calendar.TimelineView

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

import java.util.Calendar
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
class CalendarScreenTest {

    companion object {
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private const val DAY = "0:2019-03-15 00:00:00"
    }

    @After
    fun clearTheStoredPeriods() {
        PreferenceManager.setCollapsedPeriods(Collections.emptySet<String>())
    }

    @Test
    fun aDayWithTransactionsShowsItsHeaderFirstThenItsTransactions() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        insertIncomeAndExpense()
        ActivityScenario.launch(CalendarActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                showTheDay(activity)
                val adapter = adapter(activity)
                assertEquals(3, adapter.itemCount)
                assertEquals(TransactionHeaderCursor.TYPE_HEADER, adapter.getItemViewType(0))
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(1))
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(2))
                val header = row(activity, 0)
                assertEquals("March 15, 2019", text(header, R.id.left_text_view))
                assertEquals("€ 30.00", text(header, R.id.right_text_view))
                assertEquals("€ 50.00", text(header, R.id.income_text_view))
                assertEquals("€ 20.00", text(header, R.id.expense_text_view))
                val cursor = adapter.getCursor()
                cursor!!.moveToPosition(0)
                assertEquals("2019-03-15 00:00:00", cursor.getString(
                        cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_START_DATE)))
                assertEquals("2019-03-15 23:59:59", cursor.getString(
                        cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_END_DATE)))
            }
        }
    }

    @Test
    fun aDayFoldedOnTheMainListStillShowsItsTransactions() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        insertIncomeAndExpense()
        PreferenceManager.setCollapsedPeriods(Collections.singleton(DAY))
        ActivityScenario.launch(CalendarActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                showTheDay(activity)
                val adapter = adapter(activity)
                assertEquals(3, adapter.itemCount)
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(1))
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(2))
                assertEquals(View.GONE, row(activity, 0).findViewById<View>(R.id.period_toggle_image_view).visibility)
            }
        }
    }

    @Test
    fun aDayWithNoTransactionsShowsTheEmptyText() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        insertIncomeAndExpense()
        ActivityScenario.launch(CalendarActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitTheList(activity)
                val list = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view)
                assertEquals(0, adapter(activity).itemCount)
                assertEquals(View.GONE, list.getRecyclerView()!!.visibility)
                assertEquals(View.VISIBLE, list.getTextView()!!.visibility)
                assertEquals("No transaction found", list.getTextView()!!.text.toString())
            }
        }
    }

    @Test
    fun backFromATransactionOnAWiderScreenReturnsToTheSelectedDay() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        insertIncomeAndExpense()
        ActivityScenario.launch(CalendarActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                showTheDay(activity)
                calendar(activity).onTransactionClick(1L)
                awaitTheList(activity)
            }
            RuntimeEnvironment.setQualifiers("w560dp-h320dp")
            scenario.recreate()
            scenario.onActivity { activity ->
                awaitTheList(activity)
                assertEquals(View.GONE, calendar(activity).primaryPanel.visibility)
                assertTrue(calendar(activity).navigateBack())
                awaitTheList(activity)
                assertEquals("MAR 19", text(middleCell(activity, R.id.month_view), R.id.mti_month_lbl))
                assertEquals("15", text(middleCell(activity, R.id.timeline_view), R.id.mti_timeline_lbl_date))
            }
        }
    }

    private fun calendar(activity: CalendarActivity): CalendarMultiPanelFragment {
        for (fragment in activity.supportFragmentManager.fragments) {
            if (fragment is CalendarMultiPanelFragment) {
                return fragment
            }
        }
        throw AssertionError("no calendar fragment")
    }

    private fun adapter(activity: CalendarActivity): TransactionCursorAdapter {
        val list = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view)
        return list.getRecyclerView()!!.adapter as TransactionCursorAdapter
    }

    private fun showTheDay(activity: CalendarActivity) {
        activity.findViewById<TimelineView>(R.id.timeline_view).setSelectedDate(2019, Calendar.MARCH, 15)
        awaitTheList(activity)
    }

    private fun awaitTheList(activity: CalendarActivity) {
        val loaders = LoaderManager.getInstance(calendar(activity))
        for (i in 0 until 200) {
            if (!loaders.hasRunningLoaders()) {
                break
            }
            shadowOf(Looper.getMainLooper()).idle()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse("a load is still running", loaders.hasRunningLoaders())
    }

    private fun row(activity: CalendarActivity, position: Int): View {
        val recyclerView = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view).getRecyclerView()
        recyclerView!!.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
        recyclerView.layout(0, 0, 1080, 1920)
        val holder = recyclerView.findViewHolderForAdapterPosition(position)
        assertNotNull("nothing was laid out at position " + position, holder)
        return holder!!.itemView
    }

    private fun middleCell(activity: CalendarActivity, id: Int): View {
        val view = activity.findViewById<RecyclerView>(id)
        return view.findChildViewUnder(view.width / 2f, view.height / 2f)!!
    }

    private fun text(row: View, id: Int): String {
        return row.findViewById<TextView>(id).text.toString()
    }

    private fun insertIncomeAndExpense() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resolver = context.contentResolver
        val wallet = ContentValues()
        wallet.put(Contract.Wallet.NAME, "Euro")
        wallet.put(Contract.Wallet.ICON, ICON)
        wallet.put(Contract.Wallet.CURRENCY, "EUR")
        wallet.put(Contract.Wallet.START_MONEY, 0L)
        wallet.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        wallet.put(Contract.Wallet.ARCHIVED, false)
        val walletId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, wallet)!!)
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        insertTransaction(resolver, walletId, Contract.CategoryType.INCOME, Contract.Direction.INCOME, 5000L, "2019-03-15 12:00:00")
        insertTransaction(resolver, walletId, Contract.CategoryType.EXPENSE, Contract.Direction.EXPENSE, 2000L, "2019-03-15 09:00:00")
    }

    private fun insertTransaction(resolver: ContentResolver, walletId: Long, type: Contract.CategoryType, direction: Int, money: Long, date: String) {
        val category = ContentValues()
        category.put(Contract.Category.NAME, "Misc")
        category.put(Contract.Category.ICON, ICON)
        category.put(Contract.Category.TYPE, type.value)
        category.put(Contract.Category.SHOW_REPORT, true)
        val categoryId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, date)
        values.put(Contract.Transaction.DESCRIPTION, "Description")
        values.put(Contract.Transaction.CATEGORY_ID, categoryId)
        values.put(Contract.Transaction.DIRECTION, direction)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, walletId)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        resolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)
    }
}
