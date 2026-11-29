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
import com.oriondev.moneywallet.ui.fragment.single.PeriodDetailFlowFragment
import com.oriondev.moneywallet.ui.fragment.single.PeriodDetailSummaryFragment

import java.util.Date

/**
 * Created by andrea on 09/04/18.
 */
class PeriodViewPagerAdapter : FragmentPagerAdapter {

    private val mContext: Context
    private val mStartDate: Date?
    private val mEndDate: Date?

    constructor(fm: FragmentManager, context: Context, startDate: Date?, endDate: Date?) : super(fm) {
        mContext = context
        mStartDate = startDate
        mEndDate = endDate
    }

    override fun getItem(position: Int): Fragment {
        when (position) {
            0 -> return PeriodDetailFlowFragment.newInstance(mStartDate, mEndDate, true)
            1 -> return PeriodDetailFlowFragment.newInstance(mStartDate, mEndDate, false)
            2 -> return PeriodDetailSummaryFragment.newInstance(mStartDate, mEndDate)
            else -> throw IllegalArgumentException("Invalid position")
        }
    }

    override fun getCount(): Int {
        return 3
    }

    override fun getPageTitle(position: Int): CharSequence? {
        when (position) {
            0 -> return mContext.getString(R.string.hint_incomes)
            1 -> return mContext.getString(R.string.hint_expenses)
            2 -> return mContext.getString(R.string.hint_summary)
        }
        return null
    }
}
