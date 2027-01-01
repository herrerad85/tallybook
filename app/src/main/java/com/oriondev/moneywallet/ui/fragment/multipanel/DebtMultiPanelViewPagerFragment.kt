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
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.os.Bundle
import android.view.MenuItem

import androidx.annotation.MenuRes
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.viewpager.widget.PagerAdapter

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.broadcast.Message
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.NewEditDebtActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.adapter.pager.DebtViewPagerAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelViewPagerItemFragment
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.primary.DebtListFragment
import com.oriondev.moneywallet.ui.fragment.secondary.DebtItemFragment

/**
 * Created by andrea on 02/03/18.
 */
class DebtMultiPanelViewPagerFragment : MultiPanelViewPagerItemFragment() {

    companion object {

        private const val SECONDARY_FRAGMENT_TAG = "DebtMultiPanelViewPagerFragment::Tag::SecondaryPanelFragment"

        private const val ARG_PERSON_ID = "DebtMultiPanelViewPagerFragment::Arguments::PersonId"
        private const val ARG_DEBT_TYPE = "DebtMultiPanelViewPagerFragment::Arguments::DebtType"

        private const val PERSON_LOADER_ID = 60004

        /**
         * The debts of one person, from every wallet, opened on the tab of the given type.
         */
        @JvmStatic
        fun newInstance(personId: Long, debtType: Contract.DebtType?): DebtMultiPanelViewPagerFragment {
            val arguments = Bundle()
            arguments.putLong(ARG_PERSON_ID, personId)
            arguments.putSerializable(ARG_DEBT_TYPE, debtType)
            val fragment = DebtMultiPanelViewPagerFragment()
            fragment.arguments = arguments
            return fragment
        }
    }

    override fun onCreatePagerAdapter(fragmentManager: FragmentManager): PagerAdapter {
        return DebtViewPagerAdapter(fragmentManager, activity, getPersonId())
    }

    override fun getDefaultViewPagerPosition(): Int {
        val arguments: Bundle? = arguments
        val debtType: Any? = if (arguments != null) arguments.getSerializable(ARG_DEBT_TYPE) else null
        return if (debtType === Contract.DebtType.CREDIT) 1 else 0
    }

    private fun getPersonId(): Long? {
        val arguments: Bundle? = arguments
        return if (arguments != null) arguments.getLong(ARG_PERSON_ID) else null
    }

    override fun getTitleRes(): Int {
        return R.string.menu_debt
    }

    override fun showsCurrentWallet(): Boolean {
        return getPersonId() == null
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return if (getPersonId() == null) R.menu.menu_debt_multipanel_fragment else 0
    }

    override fun setupPrimaryToolbar(toolbar: Toolbar?) {
        super.setupPrimaryToolbar(toolbar)
        if (getPersonId() != null) {
            toolbar!!.setSubtitle(R.string.all_wallets)
            LoaderManager.getInstance(this).initLoader(PERSON_LOADER_ID, null, mPersonCallbacks)
        }
        // the menu is inflated fresh each time the toolbar is set up, so the tick has to be read
        // back from the stored value rather than left at whatever the resource declares
        val item: MenuItem? = toolbar!!.menu.findItem(R.id.action_show_finished_debts_only)
        if (item != null) {
            item.setChecked(PreferenceManager.isDebtFinishedOnlyEnabled())
        }
    }

    private val mPersonCallbacks: LoaderManager.LoaderCallbacks<Cursor> = object : LoaderManager.LoaderCallbacks<Cursor> {

        override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, getPersonId()!!)
            return CursorLoader(requireActivity(), uri, arrayOf(Contract.Person.NAME), null, null, null)
        }

        override fun onLoadFinished(loader: Loader<Cursor>, data: Cursor?) {
            if (data != null && data.moveToFirst()) {
                primaryToolbar!!.title = data.getString(data.getColumnIndexOrThrow(Contract.Person.NAME))
            }
        }

        override fun onLoaderReset(loader: Loader<Cursor>) {
        }

    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_show_finished_debts_only) {
            val enabled = !item.isChecked
            item.setChecked(enabled)
            PreferenceManager.setDebtFinishedOnlyEnabled(enabled)
            reloadDebtLists()
        }
        return false
    }

    /**
     * Both tabs filter on the same stored value, and the pager keeps both alive, so the one that
     * is not on screen has to be told as well.
     */
    private fun reloadDebtLists() {
        for (fragment in childFragmentManager.fragments) {
            if (fragment is DebtListFragment) {
                fragment.reloadList()
            }
        }
    }

    override fun onFloatingActionButtonClick() {
        val intent = Intent(activity, NewEditDebtActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        intent.putExtra(NewEditDebtActivity.TYPE, getCurrentDebtType())
        val personId = getPersonId()
        if (personId != null) {
            intent.putExtra(NewEditDebtActivity.PERSON_ID, personId)
        }
        startActivity(intent)
    }

    private fun getCurrentDebtType(): Contract.DebtType? {
        when (getViewPagerPosition()) {
            0 -> return Contract.DebtType.DEBT
            1 -> return Contract.DebtType.CREDIT
            else -> return null
        }
    }

    override fun onCreateSecondaryPanel(): SecondaryPanelFragment {
        return DebtItemFragment()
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
            if (intent != null && intent.getIntExtra(Message.ITEM_TYPE, 0) == Message.TYPE_DEBT
                    && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                showItemId(intent.getLongExtra(Message.ITEM_ID, 0L))
                showSecondaryPanel()
            }
        }

    }
}
