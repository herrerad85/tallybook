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

import android.database.Cursor
import android.os.Bundle
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import android.view.LayoutInflater
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

/**
 * Created by andrea on 09/02/18.
 */
abstract class SinglePanelSimpleListActivity : SinglePanelActivity(), LoaderManager.LoaderCallbacks<Cursor>, SwipeRefreshLayout.OnRefreshListener {

    companion object {

        private const val DEFAULT_LOADER_ID = 23
    }

    private var mAdvancedRecyclerView: AdvancedRecyclerView? = null
    private var mAbstractCursorAdapter: AbstractCursorAdapter<*>? = null

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_activity_single_panel_body_list, parent, true)
        mAdvancedRecyclerView = view.findViewById(R.id.advanced_recycler_view)
        onPrepareRecyclerView(mAdvancedRecyclerView!!)
        mAbstractCursorAdapter = onCreateAdapter()
        mAdvancedRecyclerView!!.setAdapter(mAbstractCursorAdapter)
        mAdvancedRecyclerView!!.setOnRefreshListener(this)
        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.LOADING)
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        recreateLoader()
    }

    protected fun recreateLoader() {
        supportLoaderManager.restartLoader(DEFAULT_LOADER_ID, null, this)
    }

    protected abstract fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView)

    protected abstract fun onCreateAdapter(): AbstractCursorAdapter<*>

    protected fun getAdvancedRecyclerView(): AdvancedRecyclerView? {
        return mAdvancedRecyclerView
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        mAbstractCursorAdapter!!.changeCursor(cursor)
        if (cursor != null && cursor.count > 0) {
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.READY)
        } else {
            mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.EMPTY)
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        mAbstractCursorAdapter!!.changeCursor(null)
    }

    override fun onRefresh() {
        recreateLoader()
        mAdvancedRecyclerView!!.setState(AdvancedRecyclerView.State.REFRESHING)
    }
}
