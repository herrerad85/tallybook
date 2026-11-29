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
import androidx.appcompat.widget.Toolbar
import android.view.View

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.activity.ToolbarController
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelFragment

/**
 * Created by andrea on 06/04/18.
 */
abstract class MultiPanelActivity : BaseActivity(), ToolbarController {

    private var mFragment: MultiPanelFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_root_container)
        val fragmentManager = supportFragmentManager
        val tag = getMultiPanelFragmentTag()
        mFragment = fragmentManager.findFragmentByTag(tag) as MultiPanelFragment?
        if (mFragment != null) {
            fragmentManager.beginTransaction().show(mFragment!!).commit()
        } else {
            mFragment = onCreateMultiPanelFragment()
            fragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, mFragment!!, tag)
                    .commit()
        }
    }

    protected abstract fun onCreateMultiPanelFragment(): MultiPanelFragment?

    protected abstract fun getMultiPanelFragmentTag(): String?

    override fun onBackPressed() {
        if (mFragment != null && !mFragment!!.navigateBack()) {
            super.onBackPressed()
        }
    }

    override fun setToolbar(toolbar: Toolbar?) {
        toolbar!!.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
        toolbar.setNavigationContentDescription(R.string.hint_navigate_up)
        toolbar.setNavigationOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                onBackPressed()
            }

        })
    }
}
