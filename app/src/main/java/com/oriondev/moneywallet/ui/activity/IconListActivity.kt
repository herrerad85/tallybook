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

package com.oriondev.moneywallet.ui.activity

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.annotation.MenuRes
import androidx.appcompat.widget.Toolbar
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.EditText

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.IconGroupLoader
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.IconGroup
import com.oriondev.moneywallet.ui.activity.base.SinglePanelActivity
import com.oriondev.moneywallet.ui.adapter.recycler.IconAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

/**
 * Created by andrea on 03/02/18.
 */
class IconListActivity : SinglePanelActivity(), SwipeRefreshLayout.OnRefreshListener, LoaderManager.LoaderCallbacks<MutableList<IconGroup>>, IconAdapter.Controller {

    companion object {

        const val CURRENT_ICON_TYPE = "IconListActivity::Arguments::CurrentIconType"
        const val CURRENT_ICON_EMOJI = "IconListActivity::Arguments::CurrentIconEmoji"
        const val RESULT_ICON = "IconListActivity::Result::SelectedIcon"
        const val RESULT_ACTION = "IconListActivity::Result::Action"

        const val ACTION_CHANGE_BG_COLOR = "IconListActivity::Action::ChangeBackgroundColor"
        const val ACTION_REMOVE_ICON = "IconListActivity::Action::RemoveIcon"
        const val ACTION_USE_EMOJI = "IconListActivity::Action::UseEmoji"

        private const val ICON_LOADER_ID = 46

        private const val ICON_WIDTH_DP = 64

        private const val SS_QUERY = "IconListActivity::SavedState::Query"
    }

    private var mAdvancedRecyclerView: AdvancedRecyclerView? = null
    private var mAdapter: IconAdapter? = null

    private var mQuery: String = ""

    private var mLoading: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // The adapter takes the query when the panel is built, so a restored query has to be in
        // the field already by then.
        if (savedInstanceState != null) {
            mQuery = savedInstanceState.getString(SS_QUERY, "")
        }
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SS_QUERY, mQuery)
    }

    override fun onToolbarReady(toolbar: Toolbar?) {
        toolbar!!.setTitle(null)
        val view = layoutInflater.inflate(R.layout.layout_toolbar_search_view, toolbar, true)
        val searchEditText = view.findViewById<EditText>(R.id.search_edit_text)
        searchEditText.setText(mQuery)
        searchEditText.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {

            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s!!.toString()
                // The view state restore after a rotation sets the same text again and would
                // filter for nothing.
                if (query != mQuery) {
                    mQuery = query
                    mAdapter!!.setQuery(mQuery)
                    // while the loader runs its own state is showing and onLoadFinished settles it
                    if (!mLoading) {
                        updateListState()
                    }
                }
            }

            override fun afterTextChanged(s: Editable?) {

            }

        })
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_activity_single_panel_body_list, parent, true)
        mAdvancedRecyclerView = view.findViewById(R.id.advanced_recycler_view)
        val iconWidth = Math.round(ICON_WIDTH_DP * resources.displayMetrics.density)
        val gridLayoutManager: GridLayoutManager = object : GridLayoutManager(this@IconListActivity, 1) {

            override fun onLayoutChildren(recycler: RecyclerView.Recycler?, state: RecyclerView.State?) {
                // the list is narrower than the display wherever the panel is a card or the side
                // system bars pad it, and set before the children are placed so no frame shows
                // the old count after the width changes
                setSpanCount(Math.max(1, (getWidth() - getPaddingLeft() - getPaddingRight()) / iconWidth))
                super.onLayoutChildren(recycler, state)
            }

        }
        gridLayoutManager.setSpanSizeLookup(object : GridLayoutManager.SpanSizeLookup() {

            override fun getSpanSize(position: Int): Int {
                return if (mAdapter!!.isHeader(position)) gridLayoutManager.spanCount else 1
            }

        })
        mAdvancedRecyclerView!!.setLayoutManager(gridLayoutManager)
        mAdvancedRecyclerView!!.setEmptyText(R.string.message_no_icon_found)
        mAdapter = IconAdapter(this)
        mAdapter!!.setQuery(mQuery)
        mAdvancedRecyclerView!!.setAdapter(mAdapter)
        mAdvancedRecyclerView!!.setOnRefreshListener(this)
        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.LOADING)
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        mLoading = true
        supportLoaderManager.restartLoader(ICON_LOADER_ID, null, this)
    }

    override fun getActivityTitleRes(): Int {
        return R.string.title_activity_icon_list
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_icon_list
    }

    override fun onMenuCreated(menu: Menu) {
        val type = intent.getSerializableExtra(CURRENT_ICON_TYPE) as Icon.Type?
        menu.findItem(R.id.action_change_bg_color).setVisible(type == Icon.Type.COLOR || type == Icon.Type.RESOURCE)
        val emoji = intent.getBooleanExtra(CURRENT_ICON_EMOJI, false)
        menu.findItem(R.id.action_remove_icon).setVisible(type == Icon.Type.RESOURCE || emoji)
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_change_bg_color) {
            finishWithAction(ACTION_CHANGE_BG_COLOR)
            return true
        } else if (itemId == R.id.action_use_emoji) {
            finishWithAction(ACTION_USE_EMOJI)
            return true
        } else if (itemId == R.id.action_remove_icon) {
            finishWithAction(ACTION_REMOVE_ICON)
            return true
        }
        return false
    }

    private fun finishWithAction(action: String) {
        val intent = Intent()
        intent.putExtra(RESULT_ACTION, action)
        setResult(RESULT_OK, intent)
        finish()
    }

    override fun onIconClick(icon: Icon) {
        val intent = Intent()
        intent.putExtra(RESULT_ICON, icon)
        setResult(RESULT_OK, intent)
        finish()
    }

    override fun onRefresh() {
        mLoading = true
        supportLoaderManager.restartLoader(ICON_LOADER_ID, null, this)
        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.REFRESHING)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<MutableList<IconGroup>> {
        return IconGroupLoader(this)
    }

    override fun onLoadFinished(loader: Loader<MutableList<IconGroup>>, iconGroups: MutableList<IconGroup>?) {
        mLoading = false
        mAdapter!!.setIconGroups(iconGroups)
        updateListState()
    }

    private fun updateListState() {
        if (mAdapter!!.itemCount > 0) {
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.READY)
        } else {
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.EMPTY)
        }
    }

    override fun onLoaderReset(loader: Loader<MutableList<IconGroup>>) {
        // nothing to release
    }
}
