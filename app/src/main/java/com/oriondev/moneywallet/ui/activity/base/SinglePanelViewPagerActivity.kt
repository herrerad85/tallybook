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

package com.oriondev.moneywallet.ui.activity.base

import android.os.Bundle
import com.google.android.material.tabs.TabLayout
import androidx.fragment.app.FragmentManager
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager
import android.view.LayoutInflater
import android.view.ViewGroup

import com.oriondev.moneywallet.R

/**
 * Created by andre on 17/03/2018.
 */
abstract class SinglePanelViewPagerActivity : SinglePanelAppBarActivity(), ViewPager.OnPageChangeListener {

    private var mTabLayout: TabLayout? = null
    private var mViewPager: ViewPager? = null

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.view_multi_panel_view_pager_app_bar, parent, true)
        mTabLayout = view.findViewById(R.id.tab_layout)
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.view_multi_panel_view_pager_body, parent, true)
        mViewPager = view.findViewById(R.id.view_pager)
        // setup the view pager and the tab layout
        mViewPager!!.offscreenPageLimit = 3
        mViewPager!!.adapter = onCreatePagerAdapter(supportFragmentManager)
        mViewPager!!.addOnPageChangeListener(this)
        mTabLayout!!.setupWithViewPager(mViewPager)
    }

    protected abstract fun onCreatePagerAdapter(fragmentManager: FragmentManager): PagerAdapter

    protected fun setViewPagerPosition(position: Int) {
        mViewPager!!.currentItem = position
    }

    protected fun getViewPagerPosition(): Int {
        return mViewPager!!.currentItem
    }

    override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {

    }

    override fun onPageSelected(position: Int) {

    }

    override fun onPageScrollStateChanged(state: Int) {

    }

    public override fun onDestroy() {
        super.onDestroy()
        mViewPager!!.removeOnPageChangeListener(this)
    }
}
