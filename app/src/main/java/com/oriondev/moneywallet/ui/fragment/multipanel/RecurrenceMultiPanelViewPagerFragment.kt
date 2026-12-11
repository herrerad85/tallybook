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
import androidx.fragment.app.FragmentManager
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.viewpager.widget.PagerAdapter

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.NewEditRecurrentTransactionActivity
import com.oriondev.moneywallet.ui.activity.NewEditRecurrentTransferActivity
import com.oriondev.moneywallet.ui.adapter.pager.RecurrenceViewPagerAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelViewPagerMultiItemFragment
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.secondary.RecurrentTransactionItemFragment
import com.oriondev.moneywallet.ui.fragment.secondary.RecurrentTransferItemFragment

/**
 * Created by andrea on 04/11/18.
 */
class RecurrenceMultiPanelViewPagerFragment : MultiPanelViewPagerMultiItemFragment() {

    companion object {

        private const val SECONDARY_FRAGMENT_TAG = "RecurrenceMultiPanelViewPagerFragment::Tag::SecondaryPanelFragment"

        private const val TYPE_TRANSACTION = 0
        private const val TYPE_TRANSFER = 1
    }

    override fun onCreateSecondaryPanel(index: Int): SecondaryPanelFragment {
        when (index) {
            TYPE_TRANSACTION -> return RecurrentTransactionItemFragment()
            TYPE_TRANSFER -> return RecurrentTransferItemFragment()
            else -> throw IllegalArgumentException("Unknown item type: " + index)
        }
    }

    override fun getSecondaryFragmentTag(index: Int): String {
        return SECONDARY_FRAGMENT_TAG + "::Type" + index.toString()
    }

    override fun onFloatingActionButtonClick() {
        val intent: Intent
        when (getViewPagerPosition()) {
            0 -> intent = Intent(activity, NewEditRecurrentTransactionActivity::class.java)
            1 -> intent = Intent(activity, NewEditRecurrentTransferActivity::class.java)
            else -> return
        }
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        startActivity(intent)
    }

    override fun onCreatePagerAdapter(fragmentManager: FragmentManager): PagerAdapter {
        return RecurrenceViewPagerAdapter(fragmentManager, activity)
    }

    override fun getTitleRes(): Int {
        return R.string.menu_recurrences
    }

    override fun showsCurrentWallet(): Boolean {
        return true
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
                    Message.TYPE_RECURRENT_TRANSACTION -> showItemId(TYPE_TRANSACTION, id)
                    Message.TYPE_RECURRENT_TRANSFER -> showItemId(TYPE_TRANSFER, id)
                    else -> return
                }
                showSecondaryPanel()
            }
        }

    }
}
