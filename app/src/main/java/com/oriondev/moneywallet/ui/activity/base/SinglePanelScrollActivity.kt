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
import android.view.LayoutInflater
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.utils.Utils

/**
 * Created by andrea on 09/02/18.
 */
abstract class SinglePanelScrollActivity : SinglePanelActivity() {

    override fun onInflateRootLayout() {
        // this layout has no floating action button in the root
        setContentView(R.layout.activity_single_panel_scroll)
    }

    override fun onConfigureRootLayout(savedInstanceState: Bundle?) {
        val inflater = layoutInflater
        val headerContainer: ViewGroup? = findViewById(R.id.app_bar_container)
        val panelContainer = Utils.findViewGroupByIds(this,
                R.id.primary_panel_container_frame_layout,
                R.id.primary_panel_container_card_view,
                R.id.primary_panel_container_linear_layout,
                R.id.primary_panel_container_coordinator_layout
        )
        onCreateHeaderView(inflater, headerContainer, savedInstanceState)
        onCreatePanelView(inflater, panelContainer, savedInstanceState)
        followScrollForStatusBarIcons(findViewById(R.id.primary_panel_scroll_view), headerContainer)
    }

    protected abstract fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?)

    abstract override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?)
}
