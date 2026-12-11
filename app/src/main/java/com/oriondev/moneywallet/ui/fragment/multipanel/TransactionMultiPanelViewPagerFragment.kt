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
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.MenuRes
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentManager
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.viewpager.widget.PagerAdapter
import android.view.MenuItem

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.CalendarActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransferActivity
import com.oriondev.moneywallet.ui.activity.SearchActivity
import com.oriondev.moneywallet.ui.adapter.pager.TransactionViewPagerAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelViewPagerMultiItemFragment
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.secondary.TransactionItemFragment
import com.oriondev.moneywallet.ui.fragment.secondary.TransferItemFragment

/**
 * Created by andrea on 02/03/18.
 */
class TransactionMultiPanelViewPagerFragment : MultiPanelViewPagerMultiItemFragment() {

    companion object {

        private const val SECONDARY_FRAGMENT_TAG = "TransactionMultiPanelViewPagerFragment::Tag::SecondaryPanelFragment"

        private const val TYPE_TRANSACTION = 0
        private const val TYPE_TRANSFER = 1
    }

    override fun onCreatePagerAdapter(fragmentManager: FragmentManager): PagerAdapter {
        return TransactionViewPagerAdapter(fragmentManager, activity)
    }

    override fun getTitleRes(): Int {
        return R.string.menu_transaction
    }

    override fun showsCurrentWallet(): Boolean {
        return true
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_transaction_multipanel_fragment
    }

    override fun setupPrimaryToolbar(toolbar: Toolbar?) {
        super.setupPrimaryToolbar(toolbar)
        val hidden = PreferenceManager.isHideAmountsEnabled()
        val hideItem: MenuItem? = toolbar!!.menu.findItem(R.id.action_hide_amounts)
        if (hideItem != null) {
            hideItem.setVisible(!hidden)
        }
        val showItem: MenuItem? = toolbar.menu.findItem(R.id.action_show_amounts)
        if (showItem != null) {
            showItem.setVisible(hidden)
        }
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_search_item) {
            startActivity(Intent(activity, SearchActivity::class.java))
        } else if (itemId == R.id.action_open_calendar) {
            startActivity(Intent(activity, CalendarActivity::class.java))
        } else if (itemId == R.id.action_hide_amounts || itemId == R.id.action_show_amounts) {
            PreferenceManager.setHideAmountsEnabled(!PreferenceManager.isHideAmountsEnabled())
            requireActivity().recreate()
        }
        return false
    }

    override fun onPageSelected(position: Int) {
        // the transactions page draws its selection on this toolbar, which the transfers page shares
        finishSelectionMode()
    }

    override fun onCreateSecondaryPanel(type: Int): SecondaryPanelFragment {
        when (type) {
            TYPE_TRANSACTION -> return TransactionItemFragment()
            TYPE_TRANSFER -> return TransferItemFragment()
            else -> throw IllegalArgumentException("Unknown item type: " + type)
        }
    }

    override fun getSecondaryFragmentTag(type: Int): String {
        return SECONDARY_FRAGMENT_TAG + "::Type" + type
    }

    override fun onFloatingActionButtonClick() {
        val intent: Intent
        when (getViewPagerPosition()) {
            0 -> intent = Intent(activity, NewEditTransactionActivity::class.java)
            1 -> intent = Intent(activity, NewEditTransferActivity::class.java)
            else -> return
        }
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        startActivity(intent)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        val filter = IntentFilter(LocalAction.ACTION_ITEM_CLICK)
        LocalBroadcastManager.getInstance(context).registerReceiver(mItemClickReceiver, filter)
    }

    override fun onDetach() {
        super.onDetach()
        val activity: Activity? = activity
        if (activity != null) {
            LocalBroadcastManager.getInstance(activity).unregisterReceiver(mItemClickReceiver)
        }
    }

    private var mItemClickReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            if (intent != null) {
                val id = intent.getLongExtra(Message.ITEM_ID, 0L)
                when (intent.getIntExtra(Message.ITEM_TYPE, 0)) {
                    Message.TYPE_TRANSACTION -> showItemId(TYPE_TRANSACTION, id)
                    Message.TYPE_TRANSFER -> showItemId(TYPE_TRANSFER, id)
                    else -> return
                }
                showSecondaryPanel()
            }
        }

    }
}
