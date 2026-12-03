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
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.SavingCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.CursorListFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

/**
 * Created by andrea on 03/03/18.
 */
class SavingListFragment : CursorListFragment(), SavingCursorAdapter.ActionListener {

    companion object {

        private const val ARG_SAVING_COMPLETED = "SavingListFragment::Arguments::SavingCompleted"

        @JvmStatic
        fun newInstance(completed: Boolean): SavingListFragment {
            val arguments = Bundle()
            arguments.putBoolean(ARG_SAVING_COMPLETED, completed)
            val fragment = SavingListFragment()
            fragment.arguments = arguments
            return fragment
        }
    }

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView) {
        recyclerView.setLayoutManager(LinearLayoutManager(activity))
        recyclerView.setEmptyText(R.string.message_no_saving_found)
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        return SavingCursorAdapter(this)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        val arguments: Bundle? = arguments
        if (activity != null && arguments != null) {
            // unpack the argument bundle
            val completed = arguments.getBoolean(ARG_SAVING_COMPLETED, true)
            // query the content provider
            val uri: Uri = DataContentProvider.CONTENT_SAVINGS
            val projection = arrayOf(
                    Contract.Saving.ID,
                    Contract.Saving.ICON,
                    Contract.Saving.DESCRIPTION,
                    Contract.Saving.COMPLETE,
                    Contract.Saving.START_MONEY,
                    Contract.Saving.END_MONEY,
                    Contract.Saving.WALLET_CURRENCY,
                    Contract.Saving.PROGRESS
            )
            val selection: String
            val selectionArgs: Array<String>
            val currentWallet = PreferenceManager.getCurrentWallet()
            if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
                selection = Contract.Saving.WALLET_COUNT_IN_TOTAL + " = 1 AND " + Contract.Saving.COMPLETE + " = ?"
                selectionArgs = arrayOf((if (completed) 1 else 0).toString())
            } else {
                selection = Contract.Saving.WALLET_ID + " = ? AND " + Contract.Saving.COMPLETE + " = ?"
                selectionArgs = arrayOf(currentWallet.toString(), (if (completed) 1 else 0).toString())
            }
            val sortOrder = Contract.Saving.ID + " DESC"
            return CursorLoader(activity, uri, projection, selection, selectionArgs, sortOrder)
        }
        throw IllegalStateException("Activity or arguments is null")
    }

    override fun onSavingClick(id: Long) {
        val activity: Activity? = activity
        if (activity != null) {
            val intent = Intent(LocalAction.ACTION_ITEM_CLICK)
            intent.putExtra(Message.ITEM_ID, id)
            intent.putExtra(Message.ITEM_TYPE, Message.TYPE_SAVING)
            LocalBroadcastManager.getInstance(activity).sendBroadcast(intent)
        }
    }

    override fun onWithdrawEverything(id: Long) {
        val intent = Intent(activity, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_SAVING)
        intent.putExtra(NewEditTransactionActivity.SAVING_ID, id)
        intent.putExtra(NewEditTransactionActivity.SAVING_ACTION, NewEditTransactionActivity.SAVING_WITHDRAW_EVERYTHING)
        startActivity(intent)
    }

    override fun onWithdraw(id: Long) {
        val intent = Intent(activity, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_SAVING)
        intent.putExtra(NewEditTransactionActivity.SAVING_ID, id)
        intent.putExtra(NewEditTransactionActivity.SAVING_ACTION, NewEditTransactionActivity.SAVING_WITHDRAW)
        startActivity(intent)
    }

    override fun onDeposit(id: Long) {
        val intent = Intent(activity, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_SAVING)
        intent.putExtra(NewEditTransactionActivity.SAVING_ID, id)
        intent.putExtra(NewEditTransactionActivity.SAVING_ACTION, NewEditTransactionActivity.SAVING_DEPOSIT)
        startActivity(intent)
    }

    override fun shouldRefreshOnCurrentWalletChange(): Boolean {
        // this fragment content is dependant on the current
        // wallet when the loader is created, so the query
        // operation must be recreated from the beginning.
        return true
    }
}
