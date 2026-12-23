/*
 * Copyright (c) 2018.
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

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.recyclerview.widget.LinearLayoutManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.CurrentWalletController
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelAppBarItemFragment
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.base.TransactionSelectionMode
import com.oriondev.moneywallet.ui.fragment.base.TransactionSwipeCallback
import com.oriondev.moneywallet.ui.fragment.secondary.TransactionItemFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.ui.view.calendar.MonthView
import com.oriondev.moneywallet.ui.view.calendar.OnDateSelectedListener
import com.oriondev.moneywallet.ui.view.calendar.TimelineView
import com.oriondev.moneywallet.utils.AppCalendar
import com.oriondev.moneywallet.utils.DateUtils

import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.HashSet

/**
 * Created by andrea on 06/04/18.
 */
class CalendarMultiPanelFragment : MultiPanelAppBarItemFragment(), MonthView.OnMonthSelectedListener, OnDateSelectedListener, TimelineView.OnMonthScrolledListener, SwipeRefreshLayout.OnRefreshListener, TransactionCursorAdapter.ActionListener, LoaderManager.LoaderCallbacks<Cursor>, CurrentWalletController, WalletPicker.SingleWalletController, CategoryPicker.Controller {

    companion object {

        private const val SECONDARY_PANEL_FRAGMENT_TAG = "CalendarMultiPanelFragment::Tag::TransactionItemFragment"

        private const val ARG_SELECTED_YEAR = "CalendarMultiPanelFragment::Arguments::Year"
        private const val ARG_SELECTED_MONTH = "CalendarMultiPanelFragment::Arguments::Month"
        private const val ARG_SELECTED_DAY = "CalendarMultiPanelFragment::Arguments::Day"

        private const val STATE_SELECTED_YEAR = "CalendarMultiPanelFragment::State::Year"
        private const val STATE_SELECTED_MONTH = "CalendarMultiPanelFragment::State::Month"
        private const val STATE_SELECTED_DAY = "CalendarMultiPanelFragment::State::Day"

        private const val DEFAULT_LOADER_ID = 4834
        private const val MARKED_DAYS_LOADER_ID = 4835

        private const val COLUMN_DAY = "day"

        /** No day at all, which no real date can collide with because no year is negative here. */
        internal const val NO_DAY = -1

        /**
         * One row per day that has a transaction. DISTINCT rides in the first column because the
         * provider passes a projection straight into the SELECT clause.
         */
        private val MARKED_DAYS_PROJECTION = arrayOf(
                "DISTINCT DATE(" + Contract.Transaction.DATE + ") AS " + COLUMN_DAY
        )

        /**
         * The wallet this screen is about. The marks under the strip come from this same rule, so a
         * day is marked when the list has something to show for it and not when it has not.
         *
         * The wallet id is written into the text and not bound, so neither query carries arguments.
         */
        private fun walletSelection(): String {
            val currentWallet = PreferenceManager.getCurrentWallet()
            if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
                return Contract.Transaction.WALLET_COUNT_IN_TOTAL + " = 1"
            }
            return Contract.Transaction.WALLET_ID + " = " + currentWallet
        }

        /**
         * The dates of a marked days cursor, as the keys the strip matches its cells against.
         */
        private fun readDays(cursor: Cursor?): Set<Int> {
            if (cursor == null) {
                return Collections.emptySet()
            }
            val days: MutableSet<Int> = HashSet(cursor.count)
            val index = cursor.getColumnIndex(COLUMN_DAY)
            cursor.moveToPosition(-1)
            while (cursor.moveToNext()) {
                val day = dayKey(cursor.getString(index))
                if (day != NO_DAY) {
                    days.add(day)
                }
            }
            return days
        }

        /**
         * One yyyy-MM-dd date read as the key the strip matches its cells against, or {@link #NO_DAY}
         * for anything that is not one. The month is put in the strip's terms here, counted from zero.
         *
         * DATE() returns either that spelling or null, so a value SQLite could not read arrives as
         * null and a value it could is ten characters of digits and dashes.
         */
        internal fun dayKey(date: String?): Int {
            if (date == null || date.length != 10) {
                return NO_DAY
            }
            return TimelineView.dayKey(
                    Integer.parseInt(date.substring(0, 4)),
                    Integer.parseInt(date.substring(5, 7)) - 1,
                    Integer.parseInt(date.substring(8, 10)))
        }
    }

    private var mCurrentWalletObserver: BroadcastReceiver? = null

    private lateinit var mAppCalendar: AppCalendar
    private var mMonthView: MonthView? = null
    private var mTimelineView: TimelineView? = null
    private var mAdvancedRecyclerView: AdvancedRecyclerView? = null
    private var mAbstractCursorAdapter: AbstractCursorAdapter<*>? = null
    private var mSelectionMode: TransactionSelectionMode? = null

    override fun onInflateRootLayout(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_multi_panel_appbar_without_scroll, container, false)
    }

    override fun onCreatePrimaryAppBar(inflater: LayoutInflater, primaryAppBar: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_calendar_app_bar_layout, primaryAppBar, true)
        mMonthView = view.findViewById<MonthView>(R.id.month_view)
        mAppCalendar = AppCalendar()
        mMonthView!!.setFirstDate(mAppCalendar.firstDay.year, mAppCalendar.firstDay.month)
        mMonthView!!.setOnMonthSelectedListener(this)
    }

    override fun onCreatePrimaryPanel(inflater: LayoutInflater, primaryPanel: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_calendar_primary_panel, primaryPanel, true)
        mTimelineView = view.findViewById<TimelineView>(R.id.timeline_view)
        mAdvancedRecyclerView = view.findViewById<AdvancedRecyclerView>(R.id.advanced_recycler_view)
        val firstDay = mAppCalendar.toGregorian(mAppCalendar.firstDay.year, mAppCalendar.firstDay.month,
                mAppCalendar.firstDay.day)
        mTimelineView!!.setFirstDate(firstDay.year, firstDay.month, firstDay.day)
        mTimelineView!!.setLastDate(2100, Calendar.DECEMBER, 31)
        val adapter = TransactionCursorAdapter(this, false, false)
        mSelectionMode = TransactionSelectionMode(this, this, adapter)
        TransactionSwipeCallback.attach(mAdvancedRecyclerView!!.getRecyclerView()!!, adapter, mSelectionMode!!)
        mAbstractCursorAdapter = adapter
        mAdvancedRecyclerView!!.setLayoutManager(LinearLayoutManager(activity))
        mAdvancedRecyclerView!!.setEmptyText(R.string.message_no_transaction_found)
        mAdvancedRecyclerView!!.setAdapter(mAbstractCursorAdapter)
        mAdvancedRecyclerView!!.setOnRefreshListener(this)
        val calendar = Calendar.getInstance()
        var year = calendar.get(Calendar.YEAR)
        var month = calendar.get(Calendar.MONTH)
        var day = calendar.get(Calendar.DAY_OF_MONTH)
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_SELECTED_YEAR)) {
            year = savedInstanceState.getInt(STATE_SELECTED_YEAR)
            month = savedInstanceState.getInt(STATE_SELECTED_MONTH)
            day = savedInstanceState.getInt(STATE_SELECTED_DAY)
        }
        // The listener is attached after the first selection, and the first load is made here,
        // because the strip reports nothing when the day selected is the one it already holds.
        // After setFirstDate above that day is the first on the strip, which a restored date can equal.
        mTimelineView!!.setSelectedDate(year, month, day)
        mTimelineView!!.setOnDateSelectedListener(this)
        mTimelineView!!.setOnMonthScrolledListener(this)
        onDateSelected(year, month, day, mTimelineView!!.getSelectedPosition())
        LoaderManager.getInstance(this).initLoader(MARKED_DAYS_LOADER_ID, null, mMarkedDaysCallbacks)
    }

    /**
     * The day is saved as a date and not as the strip position that also identifies it.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (mTimelineView != null) {
            outState.putInt(STATE_SELECTED_YEAR, mTimelineView!!.getSelectedYear())
            outState.putInt(STATE_SELECTED_MONTH, mTimelineView!!.getSelectedMonth())
            outState.putInt(STATE_SELECTED_DAY, mTimelineView!!.getSelectedDay())
        }
        if (mSelectionMode != null) {
            mSelectionMode!!.onSaveInstanceState(outState)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mSelectionMode!!.onRestoreInstanceState(savedInstanceState)
    }

    override fun onCreateSecondaryPanel(): SecondaryPanelFragment {
        return TransactionItemFragment()
    }

    override fun getSecondaryFragmentTag(): String {
        return SECONDARY_PANEL_FRAGMENT_TAG
    }

    override fun getTitleRes(): Int {
        return R.string.title_activity_calendar
    }

    override fun showsCurrentWallet(): Boolean {
        return true
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    override fun onMonthSelected(year: Int, month: Int, index: Int) {
        val firstDay = mAppCalendar.toGregorian(year, month, 1)
        mTimelineView!!.setSelectedDate(firstDay.year, firstDay.month, firstDay.day)
    }

    override fun onDateSelected(year: Int, month: Int, day: Int, index: Int) {
        val date = mAppCalendar.fromGregorian(year, month, day)
        mMonthView!!.setSelectedMonth(date.year, date.month, false, true)
        loadTransactions(year, month, day)
        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.LOADING)
    }

    /**
     * The month row names the month the strip is on, so dragging the strip into another month
     * moves the row with it. A day number says nothing about which month it belongs to, and the
     * row is the only thing on the screen that appears to answer that.
     *
     * Nothing is done while the strip is still inside the month the row already shows, because
     * setSelectedMonth centers the row on every call and the row would slide under the finger
     * through a whole month of cells.
     *
     * Without callListener the row would call back into onMonthSelected below, which sends the
     * strip to the first of the month and takes it out from under the drag. The day selected and
     * the list under the strip are left alone, which is why the transactions are not loaded again.
     */
    override fun onMonthScrolled(year: Int, month: Int) {
        if (year == mMonthView!!.getSelectedYear() && month == mMonthView!!.getSelectedMonth()) {
            return
        }
        mMonthView!!.setSelectedMonth(year, month, false, true)
    }

    override fun onHeaderClick(startDate: Date, endDate: Date) {
        // never used here
    }

    override fun onTransactionClick(id: Long) {
        showItemId(id)
        showSecondaryPanel()
    }

    override fun onSelectionChanged(count: Int) {
        mSelectionMode!!.onSelectionChanged(count)
    }

    override fun onWalletChanged(tag: String?, wallet: Wallet?) {
        mSelectionMode!!.onWalletPicked(wallet)
    }

    override fun onCategoryChanged(tag: String?, category: Category?) {
        mSelectionMode!!.onCategoryPicked(category)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null && args != null) {
            val date = DateUtils.getDate(
                    args.getInt(ARG_SELECTED_YEAR),
                    args.getInt(ARG_SELECTED_MONTH),
                    args.getInt(ARG_SELECTED_DAY)
            )
            val uri = DataContentProvider.CONTENT_TRANSACTIONS
            val selection = walletSelection() +
                    " AND DATE(" + Contract.Transaction.DATE + ") == DATE('" + DateUtils.getSQLDateString(date) + "')"
            val sortOrder = Contract.Transaction.DATE + " DESC"
            return WrappedCursorLoader(activity, uri, null, selection, null, sortOrder)
        }
        throw IllegalStateException("Activity is null or the loader arguments are null")
    }

    /**
     * The days this wallet has transactions on, one row each, which is all the strip needs to
     * know.
     *
     * ponytail: few rows come back and that says nothing about the work. The provider has no
     * query that answers this on its own, so the dates come from the transaction query, whose
     * GROUP BY leaves the wallet clause outside a subquery SQLite cannot push it into. EXPLAIN
     * QUERY PLAN answers SCAN t, every transaction row in every wallet, and it answers the same
     * for the day list this screen already runs on every day tapped. Tapping a day does not run
     * this one again, so a tap costs what it always did, and the second scan falls on opening the
     * screen, changing wallet, pulling to refresh, and any change the cursor is watching for. A
     * provider uri of its own is the way out.
     */
    private val mMarkedDaysCallbacks: LoaderManager.LoaderCallbacks<Cursor> = object : LoaderManager.LoaderCallbacks<Cursor> {

        override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
            return CursorLoader(requireContext(), DataContentProvider.CONTENT_TRANSACTIONS,
                    MARKED_DAYS_PROJECTION, walletSelection(), null, null)
        }

        override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
            if (mTimelineView != null) {
                mTimelineView!!.setMarkedDays(readDays(cursor))
            }
        }

        override fun onLoaderReset(loader: Loader<Cursor>) {
            if (mTimelineView != null) {
                mTimelineView!!.setMarkedDays(Collections.emptySet())
            }
        }

    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        mAbstractCursorAdapter!!.changeCursor(cursor)
        if (cursor != null && cursor.count > 0) {
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.READY)
        } else {
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.EMPTY)
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        mAbstractCursorAdapter!!.changeCursor(null)
    }

    override fun onRefresh() {
        loadTransactions(
                mTimelineView!!.getSelectedYear(),
                mTimelineView!!.getSelectedMonth(),
                mTimelineView!!.getSelectedDay()
        )
        // a pull is what somebody does when the screen looks wrong, and the marks are part of
        // what they are looking at
        loadMarkedDays()
        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.REFRESHING)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mCurrentWalletObserver = PreferenceManager.registerCurrentWalletObserver(context, this)
    }

    override fun onDetach() {
        PreferenceManager.unregisterCurrentWalletObserver(activity, mCurrentWalletObserver)
        super.onDetach()
    }

    override fun onCurrentWalletChanged(walletId: Long) {
        if (mTimelineView == null) {
            return
        }
        mSelectionMode!!.finish()
        // this screen names the wallet in its toolbar, so the day list has to follow it
        loadTransactions(
                mTimelineView!!.getSelectedYear(),
                mTimelineView!!.getSelectedMonth(),
                mTimelineView!!.getSelectedDay()
        )
        loadMarkedDays()
        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.LOADING)
    }

    private fun loadTransactions(year: Int, month: Int, day: Int) {
        val arguments = Bundle()
        arguments.putInt(ARG_SELECTED_YEAR, year)
        arguments.putInt(ARG_SELECTED_MONTH, month)
        arguments.putInt(ARG_SELECTED_DAY, day)
        LoaderManager.getInstance(this).restartLoader(DEFAULT_LOADER_ID, arguments, this)
    }

    /**
     * Read again for a wallet the query cannot be told about, since the wallet is read where the
     * selection is built. A transaction added or removed inside this wallet needs none of this,
     * because the cursor is watching the transactions it came from.
     */
    private fun loadMarkedDays() {
        LoaderManager.getInstance(this).restartLoader(MARKED_DAYS_LOADER_ID, null, mMarkedDaysCallbacks)
    }

    private class WrappedCursorLoader(context: Context, uri: Uri, projection: Array<String>?, selection: String?,
                                      selectionArgs: Array<String>?, sortOrder: String?) : CursorLoader(context, uri, projection, selection, selectionArgs, sortOrder) {

        override fun loadInBackground(): Cursor? {
            return TransactionHeaderCursor(super.loadInBackground(), Group.DAILY, null, null)
        }
    }
}
