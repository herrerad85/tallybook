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
import android.view.Menu
import android.view.MenuItem
import androidx.annotation.MenuRes
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentManager
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.viewpager.widget.PagerAdapter

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.NewEditBudgetActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.adapter.pager.BudgetViewPagerAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelViewPagerItemFragment
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.primary.BudgetListFragment
import com.oriondev.moneywallet.ui.fragment.secondary.BudgetItemFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

/**
 * Created by andrea on 02/03/18.
 */
class BudgetMultiPanelViewPagerFragment : MultiPanelViewPagerItemFragment() {

    companion object {

        private const val SECONDARY_FRAGMENT_TAG = "BudgetMultiPanelViewPagerFragment::Tag::SecondaryPanelFragment"
    }

    private var mMenu: Menu? = null

    override fun onCreatePagerAdapter(fragmentManager: FragmentManager): PagerAdapter {
        return BudgetViewPagerAdapter(fragmentManager, activity)
    }

    override fun getTitleRes(): Int {
        return R.string.menu_budget
    }

    override fun showsCurrentWallet(): Boolean {
        return true
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_budget_multipanel_fragment
    }

    override fun setupPrimaryToolbar(toolbar: Toolbar?) {
        super.setupPrimaryToolbar(toolbar)
        mMenu = toolbar!!.menu
        mMenu!!.findItem(R.id.action_show_previous_periods).setChecked(PreferenceManager.isBudgetPreviousPeriodsEnabled())
    }

    override fun onPageSelected(position: Int) {
        mMenu!!.findItem(R.id.action_sort_items).setVisible(position == 0)
        mMenu!!.findItem(R.id.action_show_previous_periods).setVisible(position == 0)
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_sort_items) {
            showSorts()
        } else if (item.itemId == R.id.action_show_previous_periods) {
            val enabled = !item.isChecked
            item.setChecked(enabled)
            PreferenceManager.setBudgetPreviousPeriodsEnabled(enabled)
            reloadBudgetLists()
        }
        return false
    }

    private fun showSorts() {
        val names = arrayOf(
                getString(R.string.budget_sort_most_used),
                getString(R.string.budget_sort_end_date)
        )
        ThemedDialog.buildMaterialDialog(requireContext())
                .setTitle(R.string.dialog_budget_sort_title)
                .setSingleChoiceItems(names, if (PreferenceManager.isBudgetSortEndDateEnabled()) 1 else 0) { dialog, which ->
                    dialog.dismiss()
                    PreferenceManager.setBudgetSortEndDateEnabled(which == 1)
                    reloadBudgetLists()
                }
                .show()
    }

    private fun reloadBudgetLists() {
        for (fragment in childFragmentManager.fragments) {
            if (fragment is BudgetListFragment) {
                fragment.reloadList()
            }
        }
    }

    override fun onFloatingActionButtonClick() {
        val intent = Intent(activity, NewEditBudgetActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        startActivity(intent)
    }

    override fun onCreateSecondaryPanel(): SecondaryPanelFragment {
        return BudgetItemFragment()
    }

    override fun getSecondaryFragmentTag(): String {
        return SECONDARY_FRAGMENT_TAG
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
            if (intent != null && intent.getIntExtra(Message.ITEM_TYPE, 0) == Message.TYPE_BUDGET) {
                showItemId(intent.getLongExtra(Message.ITEM_ID, 0L))
                showSecondaryPanel()
            }
        }

    }
}
