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

package com.oriondev.moneywallet.ui.fragment.base

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup

/**
 * This fragment is a specific implementation of a MultiPanelViewPagerFragment.
 * The secondary panel is filled by a SecondaryPanelFragment that displays information
 * of a single item id.
 */
abstract class MultiPanelViewPagerItemFragment : MultiPanelViewPagerFragment() {

    private var mSecondaryFragment: SecondaryPanelFragment? = null

    override fun onCreateSecondaryPanel(inflater: LayoutInflater, secondaryPanel: ViewGroup, savedInstanceState: Bundle?) {
        val fragmentManager = childFragmentManager
        val fragmentTag = getSecondaryFragmentTag()
        mSecondaryFragment = fragmentManager.findFragmentByTag(fragmentTag) as SecondaryPanelFragment?
        if (mSecondaryFragment != null) {
            fragmentManager.beginTransaction().show(mSecondaryFragment!!).commitNow()
        } else {
            mSecondaryFragment = onCreateSecondaryPanel()
            fragmentManager.beginTransaction()
                    .replace(secondaryPanel.id, mSecondaryFragment!!, fragmentTag)
                    .commitNow()
        }
    }

    protected abstract fun onCreateSecondaryPanel(): SecondaryPanelFragment

    protected abstract fun getSecondaryFragmentTag(): String

    fun showItemId(id: Long) {
        if (mSecondaryFragment != null) {
            mSecondaryFragment!!.showItemId(id)
        }
    }
}
