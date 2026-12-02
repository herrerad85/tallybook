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

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.MenuRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.appcompat.widget.Toolbar
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.activity.base.ThemedActivity
import com.oriondev.moneywallet.storage.database.DeletedItems
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.utils.Utils

import java.util.Collections
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.function.Consumer

/**
 * Created by andrea on 01/04/18.
 */
abstract class SecondaryPanelFragment : Fragment(), Toolbar.OnMenuItemClickListener {

    companion object {

        private const val SS_ITEM_ID = "SecondaryPanelFragment::SavedState::ItemId"

        private val sDeleteExecutor: Executor = Executors.newSingleThreadExecutor { r -> Thread(r, "SecondaryPanelDelete") }
        private val sMainHandler = Handler(Looper.getMainLooper())
    }

    private var mEmptyLayout: ViewGroup? = null
    private var mMainLayout: ViewGroup? = null
    private var mToolbar: Toolbar? = null

    private var mCurrentId: Long = 0

    private var mDeleting: Boolean = false

    private var mIsCreated: Boolean = false
    private var mCachedId: Long = 0

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.layout_secondary_panel_item, container, false)
        mEmptyLayout = view.findViewById(R.id.empty_screen_secondary_panel_layout)
        mMainLayout = Utils.findViewGroupByIds(view,
                R.id.main_screen_secondary_panel_scroll_view,
                R.id.main_screen_secondary_panel_linear_layout
        )
        val headerLayout = view.findViewById<ViewGroup>(R.id.header_secondary_panel_layout)
        mToolbar = view.findViewById(R.id.secondary_toolbar)
        val bodyLayout = view.findViewById<ViewGroup>(R.id.body_secondary_panel_layout)
        onCreateHeaderView(inflater, headerLayout, savedInstanceState)
        onCreateBodyView(inflater, bodyLayout, savedInstanceState)
        if (activity is ThemedActivity) {
            (activity as ThemedActivity).followScrollForStatusBarIcons(
                    view.findViewById(R.id.main_screen_secondary_panel_scroll_view), headerLayout)
        }
        if (mToolbar != null) {
            if (parentFragment is MultiPanelController && !(parentFragment as MultiPanelController).isExtendedLayout()) {
                mToolbar!!.setNavigationIcon(R.drawable.ic_arrow_back_black_24dp)
                mToolbar!!.setNavigationContentDescription(R.string.hint_navigate_up)
                mToolbar!!.setNavigationOnClickListener(object : View.OnClickListener {

                    override fun onClick(v: View) {
                        navigateBackSafely()
                    }

                })
            }
            mToolbar!!.title = getTitle()
            val menuRes = onInflateMenu()
            if (menuRes > 0) {
                mToolbar!!.inflateMenu(menuRes)
                mToolbar!!.setOnMenuItemClickListener { item -> mDeleting || onMenuItemClick(item) }
            }
        }
        mIsCreated = true
        return view
    }

    protected abstract fun onCreateHeaderView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?)

    protected abstract fun onCreateBodyView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (mCachedId > 0) {
            showItemId(mCachedId)
            mCachedId = 0L
        } else {
            if (savedInstanceState != null) {
                showItemId(savedInstanceState.getLong(SS_ITEM_ID, 0L))
            } else {
                showItemId(0L)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(SS_ITEM_ID, mCurrentId)
    }

    /**
     * Deletes a row through the content provider on one worker thread that every panel shares.
     * The toolbar menu ignores taps until the delete comes back, whichever item the panel shows
     * in the meantime, so the row cannot be edited, archived or deleted again and no second
     * delete can be queued from the panel. The result is dropped when the fragment has no view
     * left. A delete that went through is dropped when the panel has since been pointed at
     * another item, since the same fragment is reused for every item the list selects, and a
     * refused delete is reported whichever item the panel shows. With no error callback the
     * failure is rethrown on the main thread.
     */
    protected fun deleteItemInBackground(uri: Uri, onError: Consumer<SQLiteDataException>?) {
        deleteItemInBackground(uri, onError, null)
    }

    protected fun deleteItemInBackground(uri: Uri, onError: Consumer<SQLiteDataException>?, onDeleted: Runnable?) {
        deleteItemInBackground(uri, onError, onDeleted, null)
    }

    protected fun deleteItemWithUndoInBackground(itemUri: Uri, @StringRes message: Int, onError: Consumer<SQLiteDataException>?) {
        deleteItemInBackground(DeletedItems.deletedUri(itemUri), onError, null,
                { showDeletedSnackbar(message, itemUri) })
    }

    private fun showDeletedSnackbar(@StringRes message: Int, itemUri: Uri) {
        if (parentFragment is MultiPanelFragment) {
            val host = parentFragment as MultiPanelFragment
            DeletedItemSnackbar.show(host, host.primaryPanel, getString(message),
                    Collections.singletonList(itemUri), sDeleteExecutor)
        }
    }

    private fun deleteItemInBackground(uri: Uri, onError: Consumer<SQLiteDataException>?, onDeleted: Runnable?, onRowsDeleted: Runnable?) {
        val context: Context? = context
        if (context == null) {
            return
        }
        val resolver = context.applicationContext.contentResolver
        val itemId = itemId
        mDeleting = true
        sDeleteExecutor.execute {
            var failure: SQLiteDataException? = null
            var rows = 0
            try {
                rows = resolver.delete(uri, null, null)
            } catch (e: SQLiteDataException) {
                failure = e
            }
            if (failure == null && onDeleted != null) {
                onDeleted.run()
            }
            val error = failure
            val deleted = rows
            sMainHandler.post {
                if (view == null) {
                    return@post
                }
                mDeleting = false
                if (error != null) {
                    if (onError != null) {
                        onError.accept(error)
                    } else {
                        throw error
                    }
                    return@post
                }
                if (deleted > 0 && onRowsDeleted != null) {
                    onRowsDeleted.run()
                }
                if (this.itemId != itemId) {
                    return@post
                }
                navigateBackSafely()
                showItemId(0L)
            }
        }
    }

    fun navigateBackSafely() {
        if (parentFragment is MultiPanelController) {
            (parentFragment as MultiPanelController).closeSecondaryPanel()
        }
    }

    fun showItemId(itemId: Long) {
        if (mIsCreated) {
            mCurrentId = itemId
            if (mCurrentId > 0L) {
                mEmptyLayout!!.visibility = View.GONE
                mMainLayout!!.visibility = View.VISIBLE
                onShowItemId(mCurrentId)
            } else {
                mEmptyLayout!!.visibility = View.VISIBLE
                mMainLayout!!.visibility = View.GONE
                // a panel with nothing to show must not stay full screen on the one panel layout
                navigateBackSafely()
            }
        } else {
            mCachedId = itemId
        }
    }

    protected abstract fun getTitle(): String?

    @MenuRes
    protected abstract fun onInflateMenu(): Int

    abstract override fun onMenuItemClick(item: MenuItem): Boolean

    protected fun setMenuItemVisibility(id: Int, visible: Boolean) {
        val menu: Menu? = mToolbar!!.menu
        if (menu != null) {
            val menuItem: MenuItem? = menu.findItem(id)
            if (menuItem != null) {
                menuItem.setVisible(visible)
            }
        }
    }

    protected fun getToolbar(): Toolbar? {
        return mToolbar
    }

    val itemId: Long
        get() = mCurrentId

    protected abstract fun onShowItemId(itemId: Long)
}