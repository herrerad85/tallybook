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
import com.oriondev.moneywallet.ui.fragment.primary.DebtListFragment

/**
 * Created by andrea on 02/03/18.
 */
class DebtViewPagerAdapter : FragmentPagerAdapter {

    private val mContext: Context?
    private val mPersonId: Long?

    constructor(fm: FragmentManager, context: Context?, personId: Long?) : super(fm) {
        mContext = context
        mPersonId = personId
    }

    override fun getItem(position: Int): Fragment {
        when (position) {
            0 -> return DebtListFragment.newInstance(Contract.DebtType.DEBT, mPersonId)
            1 -> return DebtListFragment.newInstance(Contract.DebtType.CREDIT, mPersonId)
            else -> throw IllegalArgumentException("Invalid adapter position: " + position)
        }
    }

    override fun getCount(): Int {
        return 2
    }

    override fun getPageTitle(position: Int): CharSequence? {
        when (position) {
            0 -> return mContext!!.getString(R.string.menu_debt_tab_debt)
            1 -> return mContext!!.getString(R.string.menu_debt_tab_credit)
        }
        return null
    }
}
