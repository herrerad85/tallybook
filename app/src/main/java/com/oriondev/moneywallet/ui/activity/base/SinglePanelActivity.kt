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
import androidx.annotation.DrawableRes
import androidx.annotation.MenuRes
import androidx.annotation.StringRes
import com.google.android.material.floatingactionbutton.FloatingActionButton
import androidx.appcompat.widget.Toolbar
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.utils.SystemBars
import com.oriondev.moneywallet.utils.Utils

/**
 * Created by andrea on 09/02/18.
 */
abstract class SinglePanelActivity : BaseActivity(), Toolbar.OnMenuItemClickListener {

    private var mToolbar: Toolbar? = null
    private var mFloatingActionButton: FloatingActionButton? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onInflateRootLayout()
        // Only the width qualified copies of these layouts carry one.
        SystemBars.keepGuidelineBelowToolbar(findViewById(R.id.toolbar_delimiter_horizontal_guideline),
                findViewById(R.id.primary_toolbar))
        onSetupRootLayout()
        onConfigureRootLayout(savedInstanceState)
        onSetupFloatingActionButton(mFloatingActionButton)
        onViewCreated(savedInstanceState)
        setupToolbar()
    }

    protected open fun onInflateRootLayout() {
        setContentView(R.layout.activity_single_panel)
    }

    protected fun onSetupRootLayout() {
        mToolbar = findViewById(R.id.primary_toolbar)
        mFloatingActionButton = findViewById(R.id.floating_action_button)
    }

    private fun setupToolbar() {
        val titleRes = getActivityTitleRes()
        if (titleRes > 0) {
            mToolbar!!.setTitle(getActivityTitleRes())
        }
        val iconRes = getNavigationIcon()
        if (iconRes > 0) {
            mToolbar!!.setNavigationIcon(getNavigationIcon())
            mToolbar!!.setNavigationContentDescription(R.string.hint_navigate_up)
            mToolbar!!.setNavigationOnClickListener(object : View.OnClickListener {

                override fun onClick(view: View) {
                    onBackPressed()
                }

            })
        }
        val menuRes = onInflateMenu()
        if (menuRes > 0) {
            mToolbar!!.inflateMenu(menuRes)
            mToolbar!!.setOnMenuItemClickListener(this)
            onMenuCreated(mToolbar!!.menu)
        }
        onToolbarReady(mToolbar)
    }

    protected open fun onConfigureRootLayout(savedInstanceState: Bundle?) {
        val inflater = layoutInflater
        val parent = Utils.findViewGroupByIds(this,
                R.id.primary_panel_container_frame_layout,
                R.id.primary_panel_container_card_view,
                R.id.primary_panel_container_linear_layout,
                R.id.primary_panel_container_coordinator_layout
        )
        onCreatePanelView(inflater, parent, savedInstanceState)
    }

    protected open fun onSetupFloatingActionButton(floatingActionButton: FloatingActionButton?) {
        if (floatingActionButton != null) {
            if (isFloatingActionButtonEnabled()) {
                floatingActionButton.setOnClickListener(object : View.OnClickListener {

                    override fun onClick(view: View) {
                        onFloatingActionButtonClick()
                    }

                })
            } else {
                floatingActionButton.visibility = View.GONE
            }
        }
    }

    protected abstract fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?)

    protected open fun onViewCreated(savedInstanceState: Bundle?) {

    }

    protected open fun onMenuCreated(menu: Menu) {

    }

    protected open fun onToolbarReady(toolbar: Toolbar?) {

    }

    @StringRes
    protected abstract fun getActivityTitleRes(): Int

    protected fun setToolbarSubtitle(subtitle: String?) {
        if (mToolbar != null) {
            mToolbar!!.subtitle = subtitle
        }
    }

    @DrawableRes
    protected fun getNavigationIcon(): Int {
        return R.drawable.ic_arrow_back_black_24dp
    }

    @MenuRes
    protected open fun onInflateMenu(): Int {
        return 0
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        return false
    }

    protected open fun isFloatingActionButtonEnabled(): Boolean {
        return true
    }

    protected open fun onFloatingActionButtonClick() {
        // override this method if you have to handle the floating action button click event
    }
}
