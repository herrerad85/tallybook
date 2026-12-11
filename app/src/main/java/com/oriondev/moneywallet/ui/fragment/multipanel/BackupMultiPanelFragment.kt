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

import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.BackupService
import com.oriondev.moneywallet.ui.adapter.recycler.BackupServiceAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.secondary.BackupHandlerFragment

/**
 * Created by andre on 21/03/2018.
 */
class BackupMultiPanelFragment : MultiPanelFragment(), BackupServiceAdapter.Controller {

    companion object {

        private const val ARG_ALLOW_BACKUP = "BackupMultiPanelFragment::Arguments::AllowBackup"
        private const val ARG_ALLOW_RESTORE = "BackupMultiPanelFragment::Arguments::AllowRestore"
        private const val SS_SHOW_COVER_LAYOUT = "BackupMultiPanelFragment::Arguments::ShowCoverLayout"

        @JvmStatic
        fun newInstance(allowBackup: Boolean, allowRestore: Boolean): BackupMultiPanelFragment {
            val fragment = BackupMultiPanelFragment()
            val arguments = Bundle()
            arguments.putBoolean(ARG_ALLOW_BACKUP, allowBackup)
            arguments.putBoolean(ARG_ALLOW_RESTORE, allowRestore)
            fragment.setArguments(arguments)
            return fragment
        }
    }

    private var mSecondaryPanelCoverLayout: ViewGroup? = null
    private var mSecondaryPanelFragmentContainer: ViewGroup? = null

    private var mAllowBackup: Boolean = false
    private var mAllowRestore: Boolean = false

    private var mShowCoverLayout: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val arguments: Bundle? = arguments
        if (arguments != null) {
            mAllowBackup = arguments.getBoolean(ARG_ALLOW_BACKUP, true)
            mAllowRestore = arguments.getBoolean(ARG_ALLOW_RESTORE, true)
        } else {
            throw IllegalStateException("Arguments bundle is null, please instantiate the fragment using the newInstance() method instead.")
        }
    }

    override fun onCreatePrimaryPanel(inflater: LayoutInflater, primaryPanel: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_recycler_view, primaryPanel, true)
        val recyclerView = view.findViewById<RecyclerView>(R.id.recycler_view)
        recyclerView.setLayoutManager(LinearLayoutManager(activity))
        recyclerView.setAdapter(BackupServiceAdapter(this))
    }

    override fun onCreateSecondaryPanel(inflater: LayoutInflater, secondaryPanel: ViewGroup, savedInstanceState: Bundle?) {
        val view = inflater.inflate(R.layout.layout_secondary_panel_fragment_container, secondaryPanel, true)
        mSecondaryPanelCoverLayout = view.findViewById(R.id.secondary_panel_cover_layout)
        mSecondaryPanelFragmentContainer = view.findViewById(R.id.secondary_panel_fragment_container)
        // show the cover layout as default panel
        mShowCoverLayout = savedInstanceState == null || savedInstanceState.getBoolean(SS_SHOW_COVER_LAYOUT)
        showCoverLayout(mShowCoverLayout)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SS_SHOW_COVER_LAYOUT, mShowCoverLayout)
    }

    override fun getTitleRes(): Int {
        return R.string.title_activity_backup_services
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    private fun showCoverLayout(show: Boolean) {
        mSecondaryPanelCoverLayout!!.visibility = if (show) View.VISIBLE else View.GONE
        mSecondaryPanelFragmentContainer!!.visibility = if (show) View.GONE else View.VISIBLE
    }

    override fun onBackupServiceClick(service: BackupService) {
        val fragmentManager = childFragmentManager
        val tag = getBackupServiceTag(service)
        var fragment: Fragment? = fragmentManager.findFragmentByTag(tag)
        if (fragment != null) {
            fragmentManager.beginTransaction().show(fragment).commit()
        } else {
            val containerId = mSecondaryPanelFragmentContainer!!.id
            fragment = BackupHandlerFragment.newInstance(service.getIdentifier(), mAllowBackup, mAllowRestore)
            fragmentManager.beginTransaction().replace(containerId, fragment, tag).commit()
        }
        mShowCoverLayout = false
        showCoverLayout(mShowCoverLayout)
        showSecondaryPanel()
    }

    private fun getBackupServiceTag(service: BackupService): String {
        return "BackupMultiPanelFragment::Fragment::" + service.getIdentifier()
    }
}
