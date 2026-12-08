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

package com.oriondev.moneywallet.ui.adapter.pager

import android.content.Context
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.ui.fragment.primary.CategoryListFragment

/**
 * Created by andrea on 10/02/18.
 */
class CategoryViewPagerAdapter : FragmentPagerAdapter {

    private val mContext: Context?
    private val mShowSubCategories: Boolean
    private val mShowSystemCategories: Boolean
    private val mOnlyType: Contract.CategoryType?
    private val mShowCounts: Boolean

    constructor(fm: FragmentManager, context: Context?, showSubCategories: Boolean, showSystemCategories: Boolean) :
            this(fm, context, showSubCategories, showSystemCategories, null)

    /**
     * @param onlyType the one type to show as the only page, or null for every type.
     */
    @JvmOverloads
    constructor(fm: FragmentManager, context: Context?, showSubCategories: Boolean,
                showSystemCategories: Boolean, onlyType: Contract.CategoryType?,
                showCounts: Boolean = false) : super(fm) {
        mContext = context
        mShowSubCategories = showSubCategories
        mShowSystemCategories = showSystemCategories
        mOnlyType = onlyType
        mShowCounts = showCounts
    }

    /**
     * The page a type is shown on when every type is.
     */
    private fun pageOf(position: Int): Int {
        if (mOnlyType == null) {
            return position
        }
        when (mOnlyType) {
            Contract.CategoryType.INCOME -> return 0
            Contract.CategoryType.EXPENSE -> return 1
            else -> return 2
        }
    }

    override fun getItem(position: Int): Fragment {
        when (pageOf(position)) {
            0 -> return CategoryListFragment.newInstance(Contract.CategoryType.INCOME, mShowSubCategories, mShowCounts)
            1 -> return CategoryListFragment.newInstance(Contract.CategoryType.EXPENSE, mShowSubCategories, mShowCounts)
            2 -> return CategoryListFragment.newInstance(Contract.CategoryType.SYSTEM, mShowSubCategories)
            else -> throw IllegalArgumentException("Invalid adapter position: " + position)
        }
    }

    override fun getCount(): Int {
        if (mOnlyType != null) {
            return 1
        }
        return if (mShowSystemCategories) 3 else 2
    }

    override fun getPageTitle(position: Int): CharSequence? {
        when (pageOf(position)) {
            0 -> return mContext!!.getString(R.string.menu_category_tab_income)
            1 -> return mContext!!.getString(R.string.menu_category_tab_expense)
            2 -> return mContext!!.getString(R.string.menu_category_tab_system)
        }
        return null
    }
}
