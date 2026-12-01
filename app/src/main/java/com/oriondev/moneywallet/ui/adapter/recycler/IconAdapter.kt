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

package com.oriondev.moneywallet.ui.adapter.recycler

import androidx.annotation.VisibleForTesting
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.IconGroup
import com.oriondev.moneywallet.model.VectorIcon
import com.oriondev.moneywallet.utils.IconLoader

import java.util.ArrayList
import java.util.Locale

/**
 * Created by andrea on 12/08/18.
 */
class IconAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder> {

    companion object {

        private const val INDEX_HEADER = -1

        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_ITEM = 1
    }

    private val mController: Controller?

    private val mIconGroups: MutableList<IconGroup> = ArrayList()
    private val mItems: MutableList<ItemWrapper> = ArrayList()

    private var mHeadingQuery: String = ""
    private var mNameQuery: String = ""

    constructor(controller: Controller?) {
        mController = controller
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        when (viewType) {
            VIEW_TYPE_HEADER ->
                return HeaderViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.adapter_header_item, parent, false))
            VIEW_TYPE_ITEM ->
                return ItemViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.adapter_icon_item, parent, false))
            else ->
                throw IllegalArgumentException("Invalid view holder type")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is HeaderViewHolder) {
            holder.mHeaderTextView.text = getHeaderTextAt(position)
        } else if (holder is ItemViewHolder) {
            IconLoader.loadInto(getIconAt(position), holder.mIconImageView)
            holder.itemView.contentDescription = getSpokenName(getIconAt(position))
        }
    }

    override fun getItemCount(): Int {
        return mItems.size
    }

    override fun getItemViewType(position: Int): Int {
        return if (isHeader(position)) VIEW_TYPE_HEADER else VIEW_TYPE_ITEM
    }

    fun setIconGroups(iconGroups: List<IconGroup>?) {
        mIconGroups.clear()
        mIconGroups.addAll(iconGroups!!)
        rebuildItems()
    }

    fun setQuery(query: String?) {
        val trimmed = if (query == null) "" else query.trim { it <= ' ' }
        // group headings are translated, icon file names are always English
        mHeadingQuery = trimmed.lowercase(Locale.getDefault())
        mNameQuery = trimmed.lowercase(Locale.ROOT)
        rebuildItems()
    }

    private fun rebuildItems() {
        mItems.clear()
        for (i in 0 until mIconGroups.size) {
            val group = mIconGroups[i]
            // a group whose heading matches keeps every icon, otherwise only the icons whose name matches
            val groupName = group.getGroupName()
            val keepAll = groupName != null && groupName.lowercase(Locale.getDefault()).contains(mHeadingQuery)
            val icons: MutableList<ItemWrapper> = ArrayList()
            for (j in 0 until group.size()) {
                if (keepAll || matches(group.getGroupIcons()[j])) {
                    icons.add(ItemWrapper(i, j))
                }
            }
            if (!icons.isEmpty()) {
                mItems.add(ItemWrapper(i, INDEX_HEADER))
                mItems.addAll(icons)
            }
        }
        notifyDataSetChanged()
    }

    private fun matches(icon: Icon): Boolean {
        val name = getSpokenName(icon)
        return name != null && name.lowercase(Locale.ROOT).contains(mNameQuery)
    }

    private fun getSpokenName(icon: Icon?): String? {
        if (icon is VectorIcon) {
            val name = icon.getResourceName()
            return name!!.replace("ic_icon_", "").replace('_', ' ')
        }
        return null
    }

    fun isHeader(position: Int): Boolean {
        return mItems[position].mItemIndex == INDEX_HEADER
    }

    @VisibleForTesting
    internal fun getHeaderTextAt(position: Int): String? {
        val itemWrapper = mItems[position]
        val group = mIconGroups[itemWrapper.mGroupIndex]
        return group.getGroupName()
    }

    @VisibleForTesting
    internal fun getIconAt(position: Int): Icon? {
        val itemWrapper = mItems[position]
        val group = mIconGroups[itemWrapper.mGroupIndex]
        return group.getGroupIcons()[itemWrapper.mItemIndex]
    }

    private class ItemWrapper {

        internal val mGroupIndex: Int
        internal val mItemIndex: Int

        internal constructor(groupIndex: Int, itemIndex: Int) {
            mGroupIndex = groupIndex
            mItemIndex = itemIndex
        }
    }

    private inner class HeaderViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView) {

        internal val mHeaderTextView: TextView = itemView.findViewById(R.id.left_text_view)
    }

    private inner class ItemViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mIconImageView: ImageView = itemView.findViewById(R.id.icon_image_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                val position = adapterPosition
                // the list is rebuilt on every keystroke and a tap can land before the next layout
                if (position == RecyclerView.NO_POSITION) {
                    return
                }
                val icon = getIconAt(position)
                if (icon != null) {
                    mController.onIconClick(icon)
                }
            }
        }
    }

    interface Controller {

        fun onIconClick(icon: Icon)
    }
}
