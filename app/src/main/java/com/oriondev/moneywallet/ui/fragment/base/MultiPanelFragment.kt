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
import androidx.drawerlayout.widget.DrawerLayout
import androidx.appcompat.widget.Toolbar
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.utils.SystemBars
import com.oriondev.moneywallet.ui.activity.base.ThemedActivity
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.CurrentWalletController
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.DrawerController
import com.oriondev.moneywallet.ui.activity.ToolbarController
import com.oriondev.moneywallet.utils.Utils

/**
 * Created by andrea on 09/02/18.
 */
abstract class MultiPanelFragment : Fragment(), MultiPanelController, Toolbar.OnMenuItemClickListener {

    companion object {

        private const val SAVED_STATE_SECONDARY_PANEL_VISIBLE = "MultiPanelFragment::SecondaryPanelVisible"

        private const val CURRENT_WALLET_LOADER_ID = 60001
    }

    private var mPrimaryToolbar: Toolbar? = null

    private var mPrimaryPanel: ViewGroup? = null
    private var mSecondaryPanel: ViewGroup? = null
    private var mPrimaryPanelBodyContainer: ViewGroup? = null
    private var mFloatingActionButton: FloatingActionButton? = null
    private var mExtendedLayout: Boolean = false
    private var mSecondaryPanelVisible: Boolean = false

    private var mCurrentWalletObserver: BroadcastReceiver? = null

    private var mSelectionMode: TransactionSelectionMode? = null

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
        val view = onInflateRootLayout(inflater, container, savedInstanceState)
        // Only the width qualified copies of these layouts carry one.
        SystemBars.keepGuidelineBelowToolbar(view.findViewById(R.id.toolbar_delimiter_horizontal_guideline),
                view.findViewById(R.id.primary_toolbar))
        onSetupRootLayout(view)
        onConfigureRootLayout(inflater, container, savedInstanceState)
        setupPrimaryToolbar(mPrimaryToolbar)
        setupPanelVisibility(savedInstanceState)
        return view
    }

    protected open fun onInflateRootLayout(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_multi_panel, container, false)
    }

    protected open fun onSetupRootLayout(view: View) {
        mPrimaryToolbar = view.findViewById(R.id.primary_toolbar)
        mPrimaryPanel = Utils.findViewGroupByIds(view,
                R.id.primary_panel_constraint_layout,
                R.id.primary_panel_card_view,
                R.id.primary_panel_coordinator_layout
        )
        mSecondaryPanel = Utils.findViewGroupByIds(view,
                R.id.secondary_panel_frame_layout,
                R.id.secondary_panel_card_view
        )
        mPrimaryPanelBodyContainer = Utils.findViewGroupByIds(view,
                R.id.primary_panel_body_container_frame_layout,
                R.id.primary_panel_body_container_card_view
        )
        mExtendedLayout = view.findViewById<View>(R.id.half_screen_vertical_guideline) != null // TODO find a way to identify the layout
        mFloatingActionButton = view.findViewById(R.id.floating_action_button)
        if (mFloatingActionButton != null) {
            if (isFloatingActionButtonEnabled()) {
                mFloatingActionButton!!.setOnClickListener(object : View.OnClickListener {

                    override fun onClick(view: View) {
                        onFloatingActionButtonClick()
                    }

                })
            } else {
                mFloatingActionButton!!.visibility = View.GONE
            }
        }
    }

    protected open fun onConfigureRootLayout(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) {
        val primaryContainer = if (mPrimaryPanelBodyContainer != null) mPrimaryPanelBodyContainer else mPrimaryPanel
        onCreatePrimaryPanel(inflater, primaryContainer!!, savedInstanceState)
        // the secondary panel is not the same id in every width qualifier, and a restored child
        // fragment keeps the container id it was added under. Nest one container that carries
        // the same id and the same view type everywhere so that id always resolves
        inflater.inflate(R.layout.layout_secondary_panel_container, mSecondaryPanel, true)
        val secondaryContainer = mSecondaryPanel!!.findViewById<ViewGroup>(R.id.secondary_panel_container)
        onCreateSecondaryPanel(inflater, secondaryContainer, savedInstanceState)
    }

    protected abstract fun onCreatePrimaryPanel(inflater: LayoutInflater, primaryPanel: ViewGroup, savedInstanceState: Bundle?)

    protected abstract fun onCreateSecondaryPanel(inflater: LayoutInflater, secondaryPanel: ViewGroup, savedInstanceState: Bundle?)

    protected open fun setupPrimaryToolbar(toolbar: Toolbar?) {
        // setup toolbar title and menu (if provided)
        toolbar!!.setTitle(getTitleRes())
        showCurrentWalletInToolbar(false, null)
        val menuResId = onInflateMenu()
        if (menuResId > 0) {
            toolbar.inflateMenu(menuResId)
            toolbar.setOnMenuItemClickListener(this)
        }
        // attach toolbar to the activity
        val activity: Activity? = activity
        if (activity is ToolbarController) {
            activity.setToolbar(toolbar)
        }
    }

    /**
     * Block the navigation drawer if a drawer controller is registered in the background activity.
     * @param locked state to apply to the drawer.
     */
    protected fun setDrawerLocked(locked: Boolean) {
        val activity: Activity? = activity
        if (activity is DrawerController) {
            activity.setDrawerLockMode(
                    if (locked) DrawerLayout.LOCK_MODE_LOCKED_CLOSED else DrawerLayout.LOCK_MODE_UNLOCKED
            )
        }
    }

    private fun setupPanelVisibility(savedInstanceState: Bundle?) {
        if (mExtendedLayout) {
            // both panels should be visible
            mPrimaryPanel!!.visibility = View.VISIBLE
            mSecondaryPanel!!.visibility = View.VISIBLE
            // restore the flag of the secondary panel visibility
            mSecondaryPanelVisible = savedInstanceState != null && savedInstanceState.getBoolean(SAVED_STATE_SECONDARY_PANEL_VISIBLE, false)
            // register the navigation drawer as unlocked
            setDrawerLocked(false)
        } else {
            if (savedInstanceState != null) {
                // take a look at previous state and check if details panel was visible
                if (savedInstanceState.getBoolean(SAVED_STATE_SECONDARY_PANEL_VISIBLE, false)) {
                    showSecondaryPanel()
                } else {
                    hideSecondaryPanel()
                }
            } else {
                // this is a small screen (only one panel at time can be visible) and not exists a
                // previous state to look for: make visible only the primary panel.
                hideSecondaryPanel()
            }
        }
    }

    protected open fun showSecondaryPanel() {
        mSecondaryPanelVisible = true
        if (!mExtendedLayout) {
            mPrimaryPanel!!.visibility = View.GONE
            mSecondaryPanel!!.visibility = View.VISIBLE
            // lock the navigation drawer
            setDrawerLocked(true)
        }
    }

    protected open fun hideSecondaryPanel() {
        if (activity is ThemedActivity) {
            (activity as ThemedActivity).resetStatusBarIconsToAppBar()
        }
        if (!mExtendedLayout) {
            mSecondaryPanelVisible = false
            mPrimaryPanel!!.visibility = View.VISIBLE
            mSecondaryPanel!!.visibility = View.GONE
            // unlock the navigation drawer
            setDrawerLocked(false)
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
            if (mPrimaryToolbar != null) {
                mPrimaryToolbar!!.subtitle = Utils.readWalletName(data)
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
        if (!showsCurrentWallet() || mPrimaryToolbar == null || !isAdded) {
            return
        }
        val walletId = PreferenceManager.getCurrentWallet()
        if (walletId == PreferenceManager.TOTAL_WALLET_ID) {
            // synthetic, there is no row to load
            mPrimaryToolbar!!.setSubtitle(R.string.total_wallet_name)
            LoaderManager.getInstance(this).destroyLoader(CURRENT_WALLET_LOADER_ID)
        } else if (walletId == PreferenceManager.NO_CURRENT_WALLET) {
            mPrimaryToolbar!!.subtitle = null
            LoaderManager.getInstance(this).destroyLoader(CURRENT_WALLET_LOADER_ID)
        } else if (reload) {
            // the carried name belongs to the wallet being switched to, so it can go up before
            // the load lands and the toolbar keeps its height. With no name, clear, because the
            // load is asynchronous and until it lands the old name would be naming the wrong
            // wallet
            mPrimaryToolbar!!.subtitle = walletName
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

    val primaryToolbar: Toolbar?
        get() = mPrimaryToolbar

    val primaryPanel: ViewGroup
        get() = mPrimaryPanel!!

    @StringRes
    protected abstract fun getTitleRes(): Int

    @MenuRes
    protected open fun onInflateMenu(): Int {
        return 0
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        return false
    }

    /**
     * Check if we are running using an extended layout.
     * @return true if is an extended layout, false otherwise.
     */
    override fun isExtendedLayout(): Boolean {
        return mExtendedLayout
    }

    protected open fun isFloatingActionButtonEnabled(): Boolean {
        return true
    }

    protected open fun onFloatingActionButtonClick() {
        // override this method if you need to intercept the fab click
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SAVED_STATE_SECONDARY_PANEL_VISIBLE, mSecondaryPanelVisible)
    }

    override fun navigateBack(): Boolean {
        if (closeSecondaryPanel()) {
            return true
        }
        if (mSelectionMode != null) {
            mSelectionMode!!.finish()
            return true
        }
        return false
    }

    override fun closeSecondaryPanel(): Boolean {
        if (mSecondaryPanel == null) {
            // The view has not been built yet, so there is no panel to close and
            // nothing for this fragment to do with the back press.
            return false
        }
        if (!mExtendedLayout) {
            val visible = mSecondaryPanel!!.visibility == View.VISIBLE
            hideSecondaryPanel()
            return visible
        }
        return false
    }

    /*package-local*/ internal fun setSelectionMode(selectionMode: TransactionSelectionMode?) {
        mSelectionMode = selectionMode
        onSelectionModeChanged(selectionMode != null)
    }

    protected fun onSelectionModeChanged(active: Boolean) {
        // override to hide what the selection title must not share the toolbar with
    }

    protected fun finishSelectionMode() {
        if (mSelectionMode != null) {
            mSelectionMode!!.finish()
        }
    }
}
