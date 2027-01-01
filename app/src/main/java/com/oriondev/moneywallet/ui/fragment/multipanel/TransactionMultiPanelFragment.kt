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
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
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
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelCursorListItemFragment
import com.oriondev.moneywallet.ui.fragment.base.PersonBalanceStrip
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.base.TransactionSelectionMode
import com.oriondev.moneywallet.ui.fragment.base.TransactionSwipeCallback
import com.oriondev.moneywallet.ui.fragment.secondary.TransactionItemFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.SystemBars

import java.util.Date

/**
 * Created by andrea on 08/04/18.
 */
class TransactionMultiPanelFragment : MultiPanelCursorListItemFragment(), TransactionCursorAdapter.ActionListener, CurrentWalletController, WalletPicker.SingleWalletController, CategoryPicker.Controller {

    companion object {

        private const val FILTER_TYPE = "TransactionMultiPanelFragment::Arguments::FilterType"
        private const val FILTER_ID = "TransactionMultiPanelFragment::Arguments::FilterId"
        private const val FILTER_START_DATE = "TransactionMultiPanelFragment::Arguments::FilterStartDate"
        private const val FILTER_END_DATE = "TransactionMultiPanelFragment::Arguments::FilterEndDate"

        private const val SECONDARY_PANEL_TAG = "TransactionMultiPanelFragment::Tag::SecondaryPanel"

        private const val HIDDEN_TRANSACTIONS_LOADER_ID = 60002

        private val HIDDEN_PROJECTION = arrayOf(
                Contract.Transaction.WALLET_ID,
                Contract.Transaction.WALLET_COUNT_IN_TOTAL,
                Contract.Transaction.DATE
        )

        @JvmStatic
        fun newInstance(type: FilterType?, id: Long, startDate: Date?, endDate: Date?): TransactionMultiPanelFragment {
            val fragment = TransactionMultiPanelFragment()
            val arguments = Bundle()
            arguments.putSerializable(FILTER_TYPE, type)
            arguments.putLong(FILTER_ID, id)
            arguments.putSerializable(FILTER_START_DATE, startDate)
            arguments.putSerializable(FILTER_END_DATE, endDate)
            fragment.setArguments(arguments)
            return fragment
        }

        /**
         * The content uri of the transactions belonging to the item this screen was opened for.
         * Falls back to the unfiltered transaction uri when there is no item, which is the same
         * default the loader has always carried.
         */
        private fun buildItemTransactionsUri(arguments: Bundle?): Uri? {
            var uri = DataContentProvider.CONTENT_TRANSACTIONS
            if (arguments == null) {
                return uri
            }
            val type = arguments.getSerializable(FILTER_TYPE) as FilterType?
            if (type == null) {
                return uri
            }
            val itemId = arguments.getLong(FILTER_ID)
            when (type) {
                FilterType.CATEGORY -> uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, itemId)
                FilterType.DEBT -> uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, itemId)
                FilterType.BUDGET -> uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, itemId)
                FilterType.SAVING -> uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_SAVINGS, itemId)
                FilterType.EVENT -> uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_EVENTS, itemId)
                FilterType.PLACE -> uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_PLACES, itemId)
                FilterType.PERSON -> uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, itemId)
            }
            return Uri.withAppendedPath(uri, "transactions")
        }

        /**
         * The period the caller asked for, which is scope this screen was given rather than scope it
         * applies on its own. Null when the caller asked for no period at all.
         */
        private fun buildDateRangeSelection(startDate: Date?, endDate: Date?): String? {
            val builder = StringBuilder()
            if (startDate != null) {
                builder.append("DATETIME(").append(Contract.Transaction.DATE).append(") >= DATETIME('")
                        .append(DateUtils.getSQLDateTimeString(startDate)).append("')")
            }
            if (endDate != null) {
                if (builder.length > 0) {
                    builder.append(" AND ")
                }
                builder.append("DATETIME(").append(Contract.Transaction.DATE).append(") <= DATETIME('")
                        .append(DateUtils.getSQLDateTimeString(endDate)).append("')")
            }
            return if (builder.length > 0) builder.toString() else null
        }
    }

    enum class FilterType {
        CATEGORY,
        DEBT,
        BUDGET,
        SAVING,
        EVENT,
        PLACE,
        PERSON
    }

    private var mBroadcastReceiver: BroadcastReceiver? = null
    private var mSelectionMode: TransactionSelectionMode? = null
    private var mAdvancedRecyclerView: AdvancedRecyclerView? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        mBroadcastReceiver = PreferenceManager.registerCurrentWalletObserver(context, this)
    }

    override fun onDetach() {
        PreferenceManager.unregisterCurrentWalletObserver(activity, mBroadcastReceiver)
        super.onDetach()
    }

    override fun onCreateSecondaryPanel(): SecondaryPanelFragment {
        return TransactionItemFragment()
    }

    override fun getSecondaryFragmentTag(): String {
        return SECONDARY_PANEL_TAG
    }

    override fun onCreatePrimaryPanel(inflater: LayoutInflater, primaryPanel: ViewGroup, savedInstanceState: Bundle?) {
        val arguments: Bundle? = arguments
        if (arguments == null || arguments.getSerializable(FILTER_TYPE) !== FilterType.PERSON) {
            super.onCreatePrimaryPanel(inflater, primaryPanel, savedInstanceState)
            return
        }
        inflater.inflate(R.layout.layout_person_transactions_primary_panel, primaryPanel, true)
        val strip = primaryPanel.findViewById<View>(R.id.person_balance_layout)
        SystemBars.pad(strip, false, resources.getBoolean(R.bool.panel_fills_window), false)
        PersonBalanceStrip(this, strip).showPerson(arguments.getLong(FILTER_ID))
        super.onCreatePrimaryPanel(inflater, primaryPanel.findViewById(R.id.person_transactions_frame_layout), savedInstanceState)
    }

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView?) {
        recyclerView!!.setLayoutManager(LinearLayoutManager(activity))
        recyclerView.setEmptyText(R.string.message_no_transaction_found)
        mAdvancedRecyclerView = recyclerView
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        val adapter = TransactionCursorAdapter(this)
        mSelectionMode = TransactionSelectionMode(this, this, adapter)
        TransactionSwipeCallback.attach(mAdvancedRecyclerView!!.getRecyclerView()!!, adapter, mSelectionMode!!)
        return adapter
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mSelectionMode!!.onRestoreInstanceState(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (mSelectionMode != null) {
            mSelectionMode!!.onSaveInstanceState(outState)
        }
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        val arguments: Bundle? = arguments
        if (activity != null && arguments != null) {
            val uri = buildItemTransactionsUri(arguments)
            val startDate = arguments.getSerializable(FILTER_START_DATE) as Date?
            val endDate = arguments.getSerializable(FILTER_END_DATE) as Date?
            var selection: String?
            val selectionArgs: Array<String>?
            val currentWallet = PreferenceManager.getCurrentWallet()
            if (!filtersByCurrentWallet()) {
                selection = null
                selectionArgs = null
            } else if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
                selection = Contract.Transaction.WALLET_COUNT_IN_TOTAL + " = 1"
                selectionArgs = null
            } else {
                selection = Contract.Transaction.WALLET_ID + " = ?"
                selectionArgs = arrayOf(currentWallet.toString())
            }
            val notFuture = "DATETIME(" + Contract.Transaction.DATE + ") <= DATETIME('now', 'localtime')"
            selection = if (selection != null) selection + " AND " + notFuture else notFuture
            val dateRange = buildDateRangeSelection(startDate, endDate)
            if (dateRange != null) {
                selection += " AND " + dateRange
            }
            val sortOrder = Contract.Transaction.DATE + " DESC"
            val groupType = PreferenceManager.getCurrentGroupType()
            return WrappedCursorLoader(activity, uri!!, null, selection, selectionArgs, sortOrder, groupType, startDate, endDate)
        }
        throw IllegalStateException("Activity is null or the fragment arguments are null")
    }

    /**
     * An empty list on this screen has three meanings the user cannot tell apart: the item has
     * no transactions at all, it has some in a wallet that is not the selected one, or it has
     * some dated in the future. {@link #onCreateLoader(int, Bundle)} hides the second and third
     * without saying so, so when it comes back with nothing, ask what it is hiding.
     */
    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        val empty = cursor == null || cursor.count == 0
        if (empty) {
            // back to the plain message before the base makes it visible: a refined one from an
            // earlier load would otherwise stand on screen while this load is being explained
            setEmptyText(R.string.message_no_transaction_found)
        }
        super.onLoadFinished(loader, cursor)
        if (empty) {
            LoaderManager.getInstance(this).restartLoader(HIDDEN_TRANSACTIONS_LOADER_ID, null, mHiddenTransactionsCallbacks)
        } else {
            LoaderManager.getInstance(this).destroyLoader(HIDDEN_TRANSACTIONS_LOADER_ID)
        }
    }

    private val mHiddenTransactionsCallbacks: LoaderManager.LoaderCallbacks<Cursor> = object : LoaderManager.LoaderCallbacks<Cursor> {

        override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
            val arguments: Bundle? = arguments
            val startDate: Date? = if (arguments != null) arguments.getSerializable(FILTER_START_DATE) as Date? else null
            val endDate: Date? = if (arguments != null) arguments.getSerializable(FILTER_END_DATE) as Date? else null
            // the same item, the same period, without the two clauses the user cannot see
            return CursorLoader(activity!!, buildItemTransactionsUri(arguments)!!, HIDDEN_PROJECTION,
                    buildDateRangeSelection(startDate, endDate), null, null)
        }

        override fun onLoadFinished(loader: Loader<Cursor>, data: Cursor?) {
            setEmptyText(describeHiddenTransactions(data))
        }

        override fun onLoaderReset(loader: Loader<Cursor>) {
            // the message holds a copy of the string, not the cursor
        }

    }

    /**
     * Walks the rows on the main thread, and stops early only once both answers are known, so
     * an item with many transactions and none of them dated ahead is read in full. The cost is
     * bounded by that one item's transactions and is paid only on a list that is already empty.
     *
     * @param cursor every transaction of this item within the period asked for, including the
     *               ones the list itself filters out.
     * @return the message for an empty list, naming what is being hidden from it.
     */
    @StringRes
    private fun describeHiddenTransactions(cursor: Cursor?): Int {
        var otherWallets = false
        var future = false
        if (cursor != null) {
            val currentWallet = PreferenceManager.getCurrentWallet()
            // compared as text rather than parsed: the column and this string are both
            // yyyy-MM-dd HH:mm:ss in local time, which is the comparison the query itself makes
            val now = DateUtils.getSQLDateTimeString(Date())
            val indexWalletId = cursor.getColumnIndex(Contract.Transaction.WALLET_ID)
            val indexCountInTotal = cursor.getColumnIndex(Contract.Transaction.WALLET_COUNT_IN_TOTAL)
            val indexDate = cursor.getColumnIndex(Contract.Transaction.DATE)
            var i = 0
            while (i < cursor.count && !(otherWallets && future)) {
                cursor.moveToPosition(i)
                val inSelectedWallet = !filtersByCurrentWallet() || (if (currentWallet == PreferenceManager.TOTAL_WALLET_ID)
                        cursor.getInt(indexCountInTotal) == 1
                else
                        cursor.getLong(indexWalletId) == currentWallet)
                if (!inSelectedWallet) {
                    otherWallets = true
                } else {
                    // in the selected wallet and still missing from the list, so the date is
                    // the only clause that can be holding it back
                    val date = cursor.getString(indexDate)
                    future = future or (date != null && date.compareTo(now) > 0)
                }
                i++
            }
        }
        if (otherWallets && future) {
            return R.string.message_no_transaction_found_other_wallets_and_future
        } else if (otherWallets) {
            return R.string.message_no_transaction_found_other_wallets
        } else if (future) {
            return R.string.message_no_transaction_found_future
        }
        return R.string.message_no_transaction_found
    }

    override fun getTitleRes(): Int {
        return R.string.menu_transaction
    }

    override fun showsCurrentWallet(): Boolean {
        return filtersByCurrentWallet()
    }

    /**
     * False for a debt, whose repayments may sit in any wallet of its currency, and for a budget,
     * whose list already holds only the wallets it covers. Each counts all of those rows toward
     * its progress, so hiding the ones outside the selected wallet would contradict it.
     */
    private fun filtersByCurrentWallet(): Boolean {
        val arguments: Bundle? = arguments
        val type: Any? = if (arguments != null) arguments.getSerializable(FILTER_TYPE) else null
        return type !== FilterType.DEBT && type !== FilterType.BUDGET
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    override fun onHeaderClick(startDate: Date, endDate: Date) {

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

    override fun onCurrentWalletChanged(walletId: Long) {
        mSelectionMode!!.finish()
        recreateLoader()
    }

    private class WrappedCursorLoader(context: Context, uri: Uri, projection: Array<String>?, selection: String?,
                                      selectionArgs: Array<String>?, sortOrder: String?, group: Group?, startDate: Date?, endDate: Date?) : CursorLoader(context, uri, projection, selection, selectionArgs, sortOrder) {

        private val mGroup: Group? = group
        private val mStartDate: Date? = startDate
        private val mEndDate: Date? = endDate

        override fun loadInBackground(): Cursor? {
            val cursor = super.loadInBackground()
            return TransactionHeaderCursor(cursor, mGroup, mStartDate, mEndDate)
        }
    }
}
