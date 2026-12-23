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
import android.os.Looper
import android.os.SystemClock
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
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.activity.CalendarActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.ui.view.calendar.MonthView
import com.oriondev.moneywallet.ui.view.calendar.TimelineView
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
class JalaliCalendarScreenTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private const val TODAY = "2026-12-22 12:00:00"

        private const val FARVARDIN = 0
        private const val AZAR = 8
        private const val DEY = 9
        private const val BAHMAN = 10
        private const val ESFAND = 11

        private const val DAYS_ON_THE_STRIP = 73335
    }

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
        PreferenceManager.setCurrentWallet(ApplicationProvider.getApplicationContext(), PreferenceManager.TOTAL_WALLET_ID)
        insertTransactions("2026-11-21 23:30:00", "2026-11-22 00:30:00", "2026-11-22 12:00:00",
                "2026-12-21 23:59:59", "2027-01-21 09:00:00", "2022-03-22 01:00:00")
    }

    @Test
    fun theScreenOpensOnTheMonthOfToday() = onTheScreen(TODAY) { activity ->
        assertRowAndStrip(activity, 1405, DEY, "DEY 05", "1")
        assertSelected(activity, 2026, Calendar.DECEMBER, 22)
        assertEquals(0, adapter(activity).itemCount)
    }

    @Test
    fun theScreenStartsOnTheFirstOfFarvardin1279() = onTheScreen(TODAY) { activity ->
        val row = row(activity)
        row.scrollToPosition(0)
        val strip = strip(activity)
        strip.scrollToPosition(0)
        awaitTheList(activity)
        assertEquals("FARVARDIN 79", monthLabel(row.layoutManager!!.findViewByPosition(0)!!))
        assertEquals("1", dayNumber(strip.layoutManager!!.findViewByPosition(0)!!))
        assertEquals(listOf(1900, Calendar.MARCH, 21),
                listOf(strip.getStartYear(), strip.getStartMonth(), strip.getStartDay()))
        assertEquals(DAYS_ON_THE_STRIP, strip.adapter!!.itemCount)
    }

    @Test
    fun aTappedDayShowsItsTransactionsAndMovesTheRowToItsMonth() = onTheScreen(TODAY) { activity ->
        tap(activity, dayNamed(activity, "30"))
        assertRowAndStrip(activity, 1405, AZAR, "AZAR 05", "30")
        assertSelected(activity, 2026, Calendar.DECEMBER, 21)
        assertDays(activity, "2026-12-21 23:59:59")
        tap(activity, dayNamed(activity, "1"))
        assertRowAndStrip(activity, 1405, DEY, "DEY 05", "1")
        assertDays(activity)
    }

    @Test
    fun aDotIsUnderADayWithTransactions() = onTheScreen(TODAY) { activity ->
        assertEquals(View.VISIBLE, dot(dayNamed(activity, "30")))
        assertEquals(View.INVISIBLE, dot(dayNamed(activity, "1")))
        assertEquals(View.INVISIBLE, dot(dayNamed(activity, "29")))
    }

    @Test
    fun aTappedMonthPutsTheStripOnItsFirstDayAndLoadsIt() = onTheScreen(TODAY) { activity ->
        tap(activity, monthNamed(activity, "AZAR 05"))
        assertRowAndStrip(activity, 1405, AZAR, "AZAR 05", "1")
        assertSelected(activity, 2026, Calendar.NOVEMBER, 22)
        assertDays(activity, "2026-11-22 12:00:00", "2026-11-22 00:30:00")
    }

    @Test
    fun aDragAcrossAMonthEdgeMovesTheRowAndNotTheList() = onTheScreen(TODAY) { activity ->
        tap(activity, dayNamed(activity, "30"))
        val strip = strip(activity)
        strip.scrollBy(strip.getChildAt(0).width, 0)
        awaitTheList(activity)
        assertRowAndStrip(activity, 1405, DEY, "DEY 05", "1")
        strip.scrollBy(-strip.getChildAt(0).width, 0)
        awaitTheList(activity)
        assertRowAndStrip(activity, 1405, AZAR, "AZAR 05", "30")
        assertSelected(activity, 2026, Calendar.DECEMBER, 21)
        assertDays(activity, "2026-12-21 23:59:59")
    }

    @Test
    fun theMarkedMonthTappedAfterADragPutsTheStripOnItsFirstDay() = onTheScreen(TODAY) { activity ->
        val strip = strip(activity)
        strip.scrollBy(35 * strip.getChildAt(0).width, 0)
        awaitTheList(activity)
        assertRowAndStrip(activity, 1405, BAHMAN, "BAHMAN 05", "6")
        tap(activity, monthNamed(activity, "BAHMAN 05"))
        assertRowAndStrip(activity, 1405, BAHMAN, "BAHMAN 05", "1")
        assertSelected(activity, 2027, Calendar.JANUARY, 21)
        assertDays(activity, "2027-01-21 09:00:00")
    }

    @Test
    fun aDayWithNoMidnightShowsItsTransactions() = onTheScreen("2022-03-22 12:00:00") { activity ->
        assertRowAndStrip(activity, 1401, FARVARDIN, "FARVARDIN 01", "2")
        assertDays(activity, "2022-03-22 01:00:00")
        tap(activity, dayNamed(activity, "29"))
        assertRowAndStrip(activity, 1400, ESFAND, "ESFAND 00", "29")
        assertSelected(activity, 2022, Calendar.MARCH, 20)
        tap(activity, monthNamed(activity, "FARVARDIN 01"))
        assertRowAndStrip(activity, 1401, FARVARDIN, "FARVARDIN 01", "1")
        assertSelected(activity, 2022, Calendar.MARCH, 21)
    }

    @Test
    fun aRecreatedScreenKeepsTheDay() = JalaliInTehran.run {
        open(TODAY) { scenario ->
            scenario.onActivity { activity ->
                awaitTheList(activity)
                tap(activity, dayNamed(activity, "30"))
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                awaitTheList(activity)
                assertRowAndStrip(activity, 1405, AZAR, "AZAR 05", "30")
                assertSelected(activity, 2026, Calendar.DECEMBER, 21)
                assertDays(activity, "2026-12-21 23:59:59")
            }
        }
    }

    @Test
    fun backFromATransactionAfterARebuildReturnsToTheSelectedDay() = JalaliInTehran.run {
        open(TODAY) { scenario ->
            scenario.onActivity { activity -> openATransactionAfterADrag(activity, 35) }
            scenario.recreate()
            scenario.onActivity { activity ->
                goBack(activity)
                assertRowAndStrip(activity, 1405, AZAR, "AZAR 05", "30")
                assertSelected(activity, 2026, Calendar.DECEMBER, 21)
                assertDays(activity, "2026-12-21 23:59:59")
            }
        }
    }

    @Test
    fun backFromATransactionOnAWiderScreenReturnsToTheSelectedDay() = JalaliInTehran.run {
        open(TODAY) { scenario ->
            scenario.onActivity { activity -> openATransactionAfterADrag(activity, 0) }
            RuntimeEnvironment.setQualifiers("w560dp-h320dp")
            scenario.recreate()
            scenario.onActivity { activity ->
                goBack(activity)
                assertRowAndStrip(activity, 1405, AZAR, "AZAR 05", "30")
            }
        }
    }

    @Test
    fun backFromATransactionAfterACalendarChangeReturnsToTheSelectedDay() = open(TODAY) { scenario ->
        scenario.onActivity { activity -> openATransactionAfterADrag(activity, 0, "21") }
        JalaliInTehran.run {
            scenario.recreate()
            scenario.onActivity { activity ->
                goBack(activity)
                assertRowAndStrip(activity, 1405, AZAR, "AZAR 05", "30")
            }
        }
    }

    @Test
    fun backFromATransactionWithoutARebuildKeepsTheDraggedPlace() = onTheScreen(TODAY) { activity ->
        openATransactionAfterADrag(activity, 35)
        goBack(activity)
        assertRowAndStrip(activity, 1405, BAHMAN, "BAHMAN 05", "5")
        assertSelected(activity, 2026, Calendar.DECEMBER, 21)
    }

    @Test
    fun aDragAfterComingBackIsKept() = JalaliInTehran.run {
        open(TODAY) { scenario ->
            scenario.onActivity { activity -> openATransactionAfterADrag(activity, 0) }
            scenario.recreate()
            scenario.onActivity { activity ->
                goBack(activity)
                drag(activity, 35)
                assertRowAndStrip(activity, 1405, BAHMAN, "BAHMAN 05", "5")
            }
        }
    }

    private fun onTheScreen(now: String, block: (CalendarActivity) -> Unit) = JalaliInTehran.run {
        open(now) { scenario ->
            scenario.onActivity { activity ->
                awaitTheList(activity)
                block(activity)
            }
        }
    }

    private fun open(now: String, block: (ActivityScenario<CalendarActivity>) -> Unit) {
        val date = DateUtils.getDateFromSQLDateTimeString(now)
        SystemClock.setCurrentTimeMillis(date.time)
        FixedClock.at(date) { ActivityScenario.launch(CalendarActivity::class.java).use(block) }
    }

    private fun calendar(activity: CalendarActivity): CalendarMultiPanelFragment {
        return activity.supportFragmentManager.fragments.filterIsInstance<CalendarMultiPanelFragment>().single()
    }

    private fun openATransactionAfterADrag(activity: CalendarActivity, cells: Int, day: String = "30") {
        awaitTheList(activity)
        tap(activity, dayNamed(activity, day))
        drag(activity, cells)
        calendar(activity).onTransactionClick(1L)
        awaitTheList(activity)
        assertEquals(View.GONE, calendar(activity).primaryPanel.visibility)
    }

    private fun goBack(activity: CalendarActivity) {
        awaitTheList(activity)
        assertEquals(View.GONE, calendar(activity).primaryPanel.visibility)
        assertTrue(calendar(activity).navigateBack())
        awaitTheList(activity)
        assertEquals(View.VISIBLE, calendar(activity).primaryPanel.visibility)
    }

    private fun drag(activity: CalendarActivity, cells: Int) {
        val strip = strip(activity)
        strip.scrollBy(cells * strip.getChildAt(0).width, 0)
        awaitTheList(activity)
    }

    private fun assertRowAndStrip(activity: CalendarActivity, year: Int, month: Int, label: String, day: String) {
        val row = row(activity)
        assertEquals(listOf(year, month), listOf(row.getSelectedYear(), row.getSelectedMonth()))
        assertEquals(label, monthLabel(middle(row)))
        assertEquals(day, dayNumber(middle(strip(activity))))
    }

    private fun assertSelected(activity: CalendarActivity, year: Int, month: Int, day: Int) {
        val strip = strip(activity)
        assertEquals(listOf(year, month, day),
                listOf(strip.getSelectedYear(), strip.getSelectedMonth(), strip.getSelectedDay()))
    }

    private fun assertDays(activity: CalendarActivity, vararg dates: String) {
        val adapter = adapter(activity)
        val cursor = adapter.getCursor()!!
        val shown = (0 until adapter.itemCount)
                .filter { adapter.getItemViewType(it) == TransactionHeaderCursor.TYPE_ITEM }
                .map {
                    cursor.moveToPosition(it)
                    cursor.getString(cursor.getColumnIndex(Contract.Transaction.DATE))
                }
        assertEquals(dates.toList(), shown)
    }

    private fun tap(activity: CalendarActivity, cell: View) {
        cell.performClick()
        awaitTheList(activity)
    }

    private fun row(activity: CalendarActivity): MonthView {
        return activity.findViewById(R.id.month_view)
    }

    private fun strip(activity: CalendarActivity): TimelineView {
        return activity.findViewById(R.id.timeline_view)
    }

    private fun adapter(activity: CalendarActivity): TransactionCursorAdapter {
        val list = activity.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view)
        return list.getRecyclerView()!!.adapter as TransactionCursorAdapter
    }

    private fun middle(view: RecyclerView): View {
        return view.findChildViewUnder(view.width / 2f, view.height / 2f)!!
    }

    private fun monthLabel(cell: View): String {
        return cell.findViewById<TextView>(R.id.mti_month_lbl).text.toString()
    }

    private fun dayNumber(cell: View): String {
        return cell.findViewById<TextView>(R.id.mti_timeline_lbl_date).text.toString()
    }

    private fun dot(cell: View): Int {
        return cell.findViewById<View>(R.id.mti_timeline_dot_marker).visibility
    }

    private fun monthNamed(activity: CalendarActivity, label: String): View {
        return cells(row(activity)).single { monthLabel(it) == label }
    }

    private fun dayNamed(activity: CalendarActivity, number: String): View {
        return cells(strip(activity)).single { dayNumber(it) == number }
    }

    private fun cells(view: RecyclerView): List<View> {
        return (0 until view.childCount).map { view.getChildAt(it) }
    }

    private fun awaitTheList(activity: CalendarActivity) {
        val loaders = LoaderManager.getInstance(calendar(activity))
        for (i in 0 until 200) {
            if (!loaders.hasRunningLoaders()) {
                break
            }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse("a load is still running", loaders.hasRunningLoaders())
    }

    private fun insertTransactions(vararg dates: String) {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        val wallet = ContentValues()
        wallet.put(Contract.Wallet.NAME, "Euro")
        wallet.put(Contract.Wallet.ICON, ICON)
        wallet.put(Contract.Wallet.CURRENCY, "EUR")
        wallet.put(Contract.Wallet.START_MONEY, 0L)
        wallet.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        wallet.put(Contract.Wallet.ARCHIVED, false)
        val walletId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, wallet)!!)
        val category = ContentValues()
        category.put(Contract.Category.NAME, "Misc")
        category.put(Contract.Category.ICON, ICON)
        category.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        category.put(Contract.Category.SHOW_REPORT, true)
        val categoryId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, category)!!)
        for (date in dates) {
            insertTransaction(resolver, walletId, categoryId, date)
        }
    }

    private fun insertTransaction(resolver: ContentResolver, walletId: Long, categoryId: Long, date: String) {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, 2000L)
        values.put(Contract.Transaction.DATE, date)
        values.put(Contract.Transaction.DESCRIPTION, "Description")
        values.put(Contract.Transaction.CATEGORY_ID, categoryId)
        values.put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, walletId)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        resolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)
    }
}
