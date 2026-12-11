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
import androidx.fragment.app.FragmentManager
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.viewpager.widget.PagerAdapter
import android.view.MenuItem

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.ui.activity.CategorySortActivity
import com.oriondev.moneywallet.ui.activity.NewEditCategoryActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.adapter.pager.CategoryViewPagerAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelViewPagerItemFragment
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.secondary.CategoryItemFragment

/**
 * Created by andrea on 10/02/18.
 */
class CategoryMultiPanelViewPagerFragment : MultiPanelViewPagerItemFragment() {

    companion object {

        private const val SECONDARY_FRAGMENT_TAG = "CategoryMultiPanelViewPagerFragment::Tag::SecondaryPanelFragment"
    }

    override fun onCreatePagerAdapter(fragmentManager: FragmentManager): PagerAdapter {
        return CategoryViewPagerAdapter(fragmentManager, activity, true, true, null, true)
    }

    override fun getDefaultViewPagerPosition(): Int {
        // most people record far more expenses than income, so open on the expense tab. The
        // category picker reached from a new transaction already does this; this is the standalone
        // Categories screen catching up rather than a new idea.
        return 1
    }

    override fun getTitleRes(): Int {
        return R.string.menu_category
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_category_multipanel_fragment
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_sort_items) {
            val intent = Intent(activity, CategorySortActivity::class.java)
            when (getViewPagerPosition()) {
                0 -> intent.putExtra(CategorySortActivity.TYPE, Contract.CategoryType.INCOME)
                1 -> intent.putExtra(CategorySortActivity.TYPE, Contract.CategoryType.EXPENSE)
                2 -> intent.putExtra(CategorySortActivity.TYPE, Contract.CategoryType.SYSTEM)
            }
            startActivity(intent)
        }
        return false
    }

    override fun onFloatingActionButtonClick() {
        val intent = Intent(activity, NewEditCategoryActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        when (getViewPagerPosition()) {
            0, 2 -> intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.INCOME)
            1 -> intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.EXPENSE)
        }
        startActivity(intent)
    }

    override fun onCreateSecondaryPanel(): SecondaryPanelFragment {
        return CategoryItemFragment()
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
            if (intent != null && intent.getIntExtra(Message.ITEM_TYPE, 0) == Message.TYPE_CATEGORY) {
                showItemId(intent.getLongExtra(Message.ITEM_ID, 0L))
                showSecondaryPanel()
            }
        }

    }
}
