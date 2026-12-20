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

package com.oriondev.moneywallet.ui.fragment.primary

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.recyclerview.widget.LinearLayoutManager
import android.view.View

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.activity.PeriodDetailActivity
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.CursorListFragment
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.base.TransactionSelectionMode
import com.oriondev.moneywallet.ui.fragment.base.TransactionSwipeCallback
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

import java.util.Date

/**
 * Created by andrea on 03/03/18.
 */
class TransactionListFragment : CursorListFragment(), TransactionCursorAdapter.ActionListener, WalletPicker.SingleWalletController, CategoryPicker.Controller {

    companion object {

        private fun walletSelection(currentWallet: Long): String {
            if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
                return Contract.Transaction.WALLET_COUNT_IN_TOTAL + " = 1"
            }
            return Contract.Transaction.WALLET_ID + " = " + currentWallet
        }
    }

    private var mAdapter: TransactionCursorAdapter? = null
    private var mSelectionMode: TransactionSelectionMode? = null
    private var mAdvancedRecyclerView: AdvancedRecyclerView? = null

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView) {
        recyclerView.setLayoutManager(LinearLayoutManager(activity))
        recyclerView.setEmptyText(R.string.message_no_transaction_found)
        mAdvancedRecyclerView = recyclerView
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        // the only one of the four that opens the report from a header click
        mAdapter = TransactionCursorAdapter(this, true)
        // a page of the transactions pager, whose toolbar belongs to the pager fragment
        mSelectionMode = TransactionSelectionMode(this, parentFragment as MultiPanelFragment?, mAdapter!!)
        TransactionSwipeCallback.attach(mAdvancedRecyclerView!!.getRecyclerView()!!, mAdapter!!, mSelectionMode!!)
        return mAdapter!!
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

    /**
     * Which periods have their transactions hidden is stored once for the whole application, and
     * this list is not the only one reading it, since a filtered transactions list opens over this
     * one. Asking again here is what stops the one underneath drawing a state another has already
     * changed, which would make its next arrow tap do nothing. The rows themselves need no
     * reloading, since the loader is watching the transactions already.
     */
    override fun onResume() {
        super.onResume()
        mAdapter!!.reloadCollapsedPeriods()
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null) {
            val uri: Uri = DataContentProvider.CONTENT_TRANSACTIONS
            val currentWallet = PreferenceManager.getCurrentWallet()
            val selection = walletSelection(currentWallet) +
                    " AND (DATETIME(" + Contract.Transaction.DATE + ") <= DATETIME('now', 'localtime')" +
                    " OR DATETIME(" + Contract.Transaction.DATE + ", '+0 days') = " + Contract.Transaction.DATE + ")"
            val sortOrder = Contract.Transaction.DATE + " DESC, " + Contract.Transaction.ID + " DESC"
            val groupType: Group = PreferenceManager.getCurrentGroupType()
            val balanceWallet = if (currentWallet != PreferenceManager.TOTAL_WALLET_ID
                    && PreferenceManager.isBalanceAfterTransactionEnabled()) currentWallet else null
            return WrappedCursorLoader(activity, uri, null, selection, null,
                    sortOrder, groupType, null, null, balanceWallet)
        }
        throw IllegalStateException("Activity is null")
    }

    override fun onHeaderClick(startDate: Date, endDate: Date) {
        val intent = Intent(activity, PeriodDetailActivity::class.java)
        intent.putExtra(PeriodDetailActivity.START_DATE, startDate)
        intent.putExtra(PeriodDetailActivity.END_DATE, endDate)
        startActivity(intent)
    }

    override fun onTransactionClick(id: Long) {
        val activity: Activity? = activity
        if (activity != null) {
            val intent = Intent(LocalAction.ACTION_ITEM_CLICK)
            intent.putExtra(Message.ITEM_ID, id)
            intent.putExtra(Message.ITEM_TYPE, Message.TYPE_TRANSACTION)
            LocalBroadcastManager.getInstance(activity).sendBroadcast(intent)
        }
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
        mAdapter!!.clearSelection()
        super.onCurrentWalletChanged(walletId)
    }

    override fun shouldRefreshOnCurrentWalletChange(): Boolean {
        // this fragment content is dependant on the current
        // wallet when the loader is created, so the query
        // operation must be recreated from the beginning.
        return true
    }

    private class WrappedCursorLoader : CursorLoader {

        private val mGroup: Group
        private val mStartDate: Date?
        private val mEndDate: Date?
        private val mBalanceWallet: Long?

        internal constructor(context: Context, uri: Uri, projection: Array<String>?, selection: String?,
                             selectionArgs: Array<String>?, sortOrder: String?, group: Group, startDate: Date?, endDate: Date?,
                             balanceWallet: Long?) : super(context, uri, projection, selection, selectionArgs, sortOrder) {
            mGroup = group
            mStartDate = startDate
            mEndDate = endDate
            mBalanceWallet = balanceWallet
        }

        override fun loadInBackground(): Cursor? {
            val cursor = super.loadInBackground()
            val startMoney = if (mBalanceWallet == null) null else context.contentResolver.query(
                    ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, mBalanceWallet),
                    arrayOf(Contract.Wallet.START_MONEY), null, null, null)?.use { wallet ->
                if (wallet.moveToFirst()) wallet.getLong(0) else null
            }
            return TransactionHeaderCursor(cursor, mGroup, mStartDate, mEndDate, startMoney)
        }
    }
}
