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

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.os.Bundle
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.annotation.MenuRes
import androidx.annotation.StringRes
import com.google.android.material.floatingactionbutton.FloatingActionButton
import androidx.fragment.app.Fragment
import androidx.appcompat.widget.Toolbar
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.CurrentWalletController
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.ToolbarController
import com.oriondev.moneywallet.utils.SystemBars
import com.oriondev.moneywallet.utils.Utils

/**
 * Created by andrea on 17/08/18.
 */
abstract class SinglePanelFragment : Fragment(), Toolbar.OnMenuItemClickListener {

    companion object {

        private const val CURRENT_WALLET_LOADER_ID = 60002
    }

    private var mToolbar: Toolbar? = null

    private var mCurrentWalletObserver: BroadcastReceiver? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (showsCurrentWallet()) {
            // an anonymous listener rather than this class implementing CurrentWalletController,
            // because a subclass that implements it would override the callback and stop the
            // toolbar updating
            mCurrentWalletObserver = PreferenceManager.registerCurrentWalletObserver(context, object : CurrentWalletController {

                override fun onCurrentWalletChanged(walletId: Long) {
                    onCurrentWalletChanged(walletId, null)
                }

                override fun onCurrentWalletChanged(walletId: Long, walletName: String?) {
                    showCurrentWalletInToolbar(true, walletName)
                }

            })
        }
    }

    override fun onDetach() {
        if (mCurrentWalletObserver != null) {
            PreferenceManager.unregisterCurrentWalletObserver(activity, mCurrentWalletObserver)
            mCurrentWalletObserver = null
        }
        super.onDetach()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.activity_single_panel, container, false)
        // Only the width qualified copies of these layouts carry one.
        SystemBars.keepGuidelineBelowToolbar(view.findViewById(R.id.toolbar_delimiter_horizontal_guideline),
                view.findViewById(R.id.primary_toolbar))
        mToolbar = view.findViewById(R.id.primary_toolbar)
        val parent = Utils.findViewGroupByIds(view,
                R.id.primary_panel_container_frame_layout,
                R.id.primary_panel_container_card_view,
                R.id.primary_panel_container_linear_layout,
                R.id.primary_panel_container_coordinator_layout
        )
        onCreatePanelView(inflater, parent, savedInstanceState)
        val floatingActionButton = view.findViewById<FloatingActionButton>(R.id.floating_action_button)
        onSetupFloatingActionButton(floatingActionButton)
        setupPrimaryToolbar(mToolbar)
        return view
    }

    protected abstract fun onCreatePanelView(inflater: LayoutInflater, parent: ViewGroup?, savedInstanceState: Bundle?)

    @StringRes
    protected abstract fun getTitleRes(): Int

    protected fun onSetupFloatingActionButton(floatingActionButton: FloatingActionButton?) {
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

    protected fun setupPrimaryToolbar(toolbar: Toolbar?) {
        // setup toolbar title and menu (if provided)
        toolbar!!.setTitle(getTitleRes())
        showCurrentWalletInToolbar(false, null)
        val menuResId = onInflateMenu()
        if (menuResId > 0) {
            toolbar.inflateMenu(menuResId)
            toolbar.setOnMenuItemClickListener(this)
            onMenuCreated(toolbar.menu)
        }
        // attach toolbar to the activity
        val activity: Activity? = activity
        if (activity is ToolbarController) {
            activity.setToolbar(toolbar)
        }
    }

    protected fun onMenuCreated(menu: Menu) {

    }

    protected fun setToolbarSubtitle(subtitle: String?) {
        if (mToolbar != null) {
            mToolbar!!.subtitle = subtitle
        }
    }

    /**
     * Override to true on a screen whose content is filtered by the wallet selected in the
     * drawer. Naming the wallet is what stops such a screen looking empty for the wrong reason.
     * Leave it false everywhere else: a screen that shows every wallet, or none in particular,
     * would be claiming a scope it does not have. First read from onAttach, so an override
     * cannot depend on anything assigned in onCreate or later.
     */
    protected open fun showsCurrentWallet(): Boolean {
        return false
    }

    private val mCurrentWalletCallbacks: LoaderManager.LoaderCallbacks<Cursor> = object : LoaderManager.LoaderCallbacks<Cursor> {

        override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, PreferenceManager.getCurrentWallet())
            return CursorLoader(activity!!, uri, arrayOf(Contract.Wallet.NAME), null, null, null)
        }

        override fun onLoadFinished(loader: Loader<Cursor>, data: Cursor?) {
            if (mToolbar != null) {
                mToolbar!!.subtitle = Utils.readWalletName(data)
            }
        }

        override fun onLoaderReset(loader: Loader<Cursor>) {
            // the subtitle holds a copy of the string, not the cursor
        }

    }

    /**
     * @param reload true when the selected wallet may have changed, so the loader has to be
     *               rebuilt against the new id. False on the view creation path, where init
     *               redelivers the row a retained loader already holds instead of querying
     *               again on every rotation.
     * @param walletName the name the switch carried for the wallet being selected, or null.
     *                   Only read when reload is true.
     */
    private fun showCurrentWalletInToolbar(reload: Boolean, walletName: String?) {
        if (!showsCurrentWallet() || mToolbar == null || !isAdded) {
            return
        }
        val walletId = PreferenceManager.getCurrentWallet()
        if (walletId == PreferenceManager.TOTAL_WALLET_ID) {
            // synthetic, there is no row to load
            mToolbar!!.setSubtitle(R.string.total_wallet_name)
            LoaderManager.getInstance(this).destroyLoader(CURRENT_WALLET_LOADER_ID)
        } else if (walletId == PreferenceManager.NO_CURRENT_WALLET) {
            mToolbar!!.subtitle = null
            LoaderManager.getInstance(this).destroyLoader(CURRENT_WALLET_LOADER_ID)
        } else if (reload) {
            // the carried name belongs to the wallet being switched to, so it can go up before
            // the load lands and the toolbar keeps its height. With no name, clear, because the
            // load is asynchronous and until it lands the old name would be naming the wrong
            // wallet
            mToolbar!!.subtitle = walletName
            // a loader rather than a direct query: resolving a wallet row runs a balance
            // aggregate over the transactions table, and it redelivers when the row is renamed
            LoaderManager.getInstance(this).restartLoader(CURRENT_WALLET_LOADER_ID, null, mCurrentWalletCallbacks)
        } else if (isLoaderBuiltForAnotherWallet(walletId)) {
            // a retained loader outlives this fragment instance, so init would redeliver the row
            // it already holds, which belongs to a wallet that is no longer the selected one.
            // No clear needed before the reload, unlike the branch above: this path only runs
            // while the toolbar is freshly inflated, so there is no old name on it yet
            LoaderManager.getInstance(this).restartLoader(CURRENT_WALLET_LOADER_ID, null, mCurrentWalletCallbacks)
        } else {
            LoaderManager.getInstance(this).initLoader(CURRENT_WALLET_LOADER_ID, null, mCurrentWalletCallbacks)
        }
    }

    private fun isLoaderBuiltForAnotherWallet(walletId: Long): Boolean {
        val loader: Loader<Cursor>? = LoaderManager.getInstance(this).getLoader(CURRENT_WALLET_LOADER_ID)
        if (loader is CursorLoader) {
            return ContentUris.parseId(loader.uri) != walletId
        }
        return false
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

    protected fun onFloatingActionButtonClick() {
        // override this method if you have to handle the floating action button click event
    }
}
