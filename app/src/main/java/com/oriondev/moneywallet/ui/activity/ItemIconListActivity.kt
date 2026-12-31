/*
 * Copyright (c) 2026.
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

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import androidx.annotation.StringRes
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.ItemIconLoader
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.ui.activity.base.SinglePanelActivity
import com.oriondev.moneywallet.ui.adapter.recycler.ItemIconAdapter
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemSnackbar
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.Utils

import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Everything with an icon, the icons the app cannot draw first. A tap on a row picks another icon
 * for every item of the row.
 */
internal class ItemIconListActivity : SinglePanelActivity(), SwipeRefreshLayout.OnRefreshListener,
        LoaderManager.LoaderCallbacks<List<ItemIconLoader.Section>>, ItemIconAdapter.Controller, IconPicker.Controller {

    companion object {

        private const val SS_TAPPED_ITEMS = "ItemIconListActivity::SavedState::TappedItems"
        private const val SS_TAPPED_ICON = "ItemIconListActivity::SavedState::TappedIcon"

        private const val TAG_ICON_PICKER = "ItemIconListActivity::Tag::IconPicker"

        private const val ITEM_ICON_LOADER_ID = 47

        private val sWriteExecutor: Executor = Executors.newSingleThreadExecutor { r -> Thread(r, "ItemIconWrite") }
        private val sMainHandler = Handler(Looper.getMainLooper())
    }

    private lateinit var mAdvancedRecyclerView: AdvancedRecyclerView
    private lateinit var mAdapter: ItemIconAdapter
    private lateinit var mIconPicker: IconPicker

    private var mTappedItems: Array<ItemIcons.Item>? = null
    private var mTappedIcon: Icon? = null
    private var mPickerOpening = false

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_activity_single_panel_body_list, parent, true)
        mAdvancedRecyclerView = view.findViewById(R.id.advanced_recycler_view)
        mAdapter = ItemIconAdapter(this)
        mAdvancedRecyclerView.setLayoutManager(LinearLayoutManager(this))
        mAdvancedRecyclerView.setEmptyText(R.string.message_no_icon_found)
        mAdvancedRecyclerView.setAdapter(mAdapter)
        mAdvancedRecyclerView.setOnRefreshListener(this)
        mAdvancedRecyclerView.setState(AdvancedRecyclerView.State.LOADING)
    }

    @Suppress("UNCHECKED_CAST")
    override fun onViewCreated(savedInstanceState: Bundle?) {
        if (savedInstanceState != null) {
            mTappedItems = savedInstanceState.getSerializable(SS_TAPPED_ITEMS) as Array<ItemIcons.Item>?
            mTappedIcon = savedInstanceState.getParcelable(SS_TAPPED_ICON)
        }
        mIconPicker = IconPicker.createPicker(supportFragmentManager, TAG_ICON_PICKER)
        supportLoaderManager.restartLoader(ITEM_ICON_LOADER_ID, null, this)
    }

    override fun onResume() {
        super.onResume()
        mPickerOpening = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(SS_TAPPED_ITEMS, mTappedItems)
        outState.putParcelable(SS_TAPPED_ICON, mTappedIcon)
    }

    @StringRes
    override fun getActivityTitleRes(): Int {
        return R.string.title_activity_icon_list
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    override fun onItemIconClick(row: ItemIconLoader.Row) {
        if (mPickerOpening) {
            return
        }
        mPickerOpening = true
        val icon = row.icon ?: IconLoader.UNKNOWN
        mTappedItems = row.items.toTypedArray()
        mTappedIcon = if (icon is ColorIcon && !icon.isEmoji()) ColorIcon(icon, null) else icon
        mIconPicker.setCurrentIcon(mTappedIcon)
        mIconPicker.showPicker()
    }

    override fun onIconChanged(tag: String?, icon: Icon?) {
        val items = mTappedItems
        if (items != null && icon != null && icon.toString() != mTappedIcon.toString()) {
            mTappedItems = null
            mTappedIcon = null
            changeIcon(items.asList(), icon)
        }
    }

    private fun changeIcon(items: List<ItemIcons.Item>, icon: Icon) {
        val context = applicationContext
        sWriteExecutor.execute {
            val replaced = ItemIcons.change(context, items, icon)
            sMainHandler.post {
                if (!isDestroyed && replaced.isNotEmpty()) {
                    showUndo(replaced)
                }
            }
        }
    }

    private fun showUndo(replaced: Map<ItemIcons.Item, String?>) {
        val context = applicationContext
        val anchor: View? = Utils.findViewGroupByIds(this,
                R.id.primary_panel_container_frame_layout,
                R.id.primary_panel_container_card_view
        )
        DeletedItemSnackbar.show(anchor!!, getString(R.string.snackbar_message_icon_changed)) {
            sWriteExecutor.execute { ItemIcons.restore(context, replaced) }
        }
    }

    override fun onRefresh() {
        supportLoaderManager.restartLoader(ITEM_ICON_LOADER_ID, null, this)
        mAdvancedRecyclerView.setState(AdvancedRecyclerView.State.REFRESHING)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<List<ItemIconLoader.Section>> {
        return ItemIconLoader(this)
    }

    override fun onLoadFinished(loader: Loader<List<ItemIconLoader.Section>>, sections: List<ItemIconLoader.Section>) {
        mAdapter.setSections(sections)
        if (sections.isNotEmpty()) {
            mAdvancedRecyclerView.setState(AdvancedRecyclerView.State.READY)
        } else {
            mAdvancedRecyclerView.setState(AdvancedRecyclerView.State.EMPTY)
        }
    }

    override fun onLoaderReset(loader: Loader<List<ItemIconLoader.Section>>) {
        mAdapter.setSections(emptyList())
    }
}
