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
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.recyclerview.widget.LinearLayoutManager

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.TransferHeaderCursor
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.TransferCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.CursorListFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

/**
 * Created by andrea on 03/03/18.
 */
class TransferListFragment : CursorListFragment(), TransferCursorAdapter.ActionListener {

    companion object {

        private fun walletSelection(currentWallet: Long): String {
            if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
                return "(" + Contract.Transfer.TRANSACTION_FROM_WALLET_COUNT_IN_TOTAL + " = 1 OR " +
                        Contract.Transfer.TRANSACTION_TO_WALLET_COUNT_IN_TOTAL + " = 1)"
            }
            return "(" + Contract.Transfer.TRANSACTION_FROM_WALLET_ID + " = " + currentWallet + " OR " +
                    Contract.Transfer.TRANSACTION_TO_WALLET_ID + " = " + currentWallet + ")"
        }
    }

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView) {
        recyclerView.setLayoutManager(LinearLayoutManager(activity))
        recyclerView.setEmptyText(R.string.message_no_transfer_found)
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        return TransferCursorAdapter(this)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null) {
            val uri: Uri = DataContentProvider.CONTENT_TRANSFERS
            val currentWallet = PreferenceManager.getCurrentWallet()
            val selection = walletSelection(currentWallet) +
                    " AND (DATETIME(" + Contract.Transfer.DATE + ") <= DATETIME('now', 'localtime')" +
                    " OR DATETIME(" + Contract.Transfer.DATE + ", '+0 days') = " + Contract.Transfer.DATE + ")"
            val sortOrder = Contract.Transfer.DATE + " DESC"
            val groupType: Group = PreferenceManager.getCurrentGroupType()
            return WrappedCursorLoader(activity, uri, null, selection, null,
                    sortOrder, groupType)
        }
        throw IllegalStateException("Activity is null")
    }

    override fun onHeaderClick() {

    }

    override fun onTransferClick(id: Long) {
        val activity: Activity? = activity
        if (activity != null) {
            val intent = Intent(LocalAction.ACTION_ITEM_CLICK)
            intent.putExtra(Message.ITEM_ID, id)
            intent.putExtra(Message.ITEM_TYPE, Message.TYPE_TRANSFER)
            LocalBroadcastManager.getInstance(activity).sendBroadcast(intent)
        }
    }

    override fun shouldRefreshOnCurrentWalletChange(): Boolean {
        // this fragment content is dependant on the current
        // wallet when the loader is created, so the query
        // operation must be recreated from the beginning.
        return true
    }

    private class WrappedCursorLoader : CursorLoader {

        private val mGroup: Group

        internal constructor(context: Context, uri: Uri, projection: Array<String>?, selection: String?,
                             selectionArgs: Array<String>?, sortOrder: String?, group: Group) : super(context, uri, projection, selection, selectionArgs, sortOrder) {
            mGroup = group
        }

        override fun loadInBackground(): Cursor? {
            val cursor = super.loadInBackground()
            return TransferHeaderCursor(cursor, mGroup)
        }
    }
}
