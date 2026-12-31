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

package com.oriondev.moneywallet.ui.adapter.recycler

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import androidx.annotation.StringRes
import androidx.recyclerview.widget.RecyclerView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.ItemIconLoader
import com.oriondev.moneywallet.utils.IconLoader

internal class ItemIconAdapter(private val mController: Controller) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {

        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_ITEM = 1
    }

    private val mItems: MutableList<ItemWrapper> = ArrayList()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_HEADER) {
            HeaderViewHolder(inflater.inflate(R.layout.adapter_header_item, parent, false))
        } else {
            ItemViewHolder(inflater.inflate(R.layout.adapter_item_icon_item, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = mItems[position]
        if (holder is HeaderViewHolder) {
            holder.mHeaderTextView.setText(item.mTitle)
        } else if (holder is ItemViewHolder) {
            val row = item.mRow!!
            IconLoader.loadInto(row.icon, holder.mIconImageView)
            holder.mPrimaryTextView.text = row.title
            holder.mSecondaryTextView.text = row.usedBy
            holder.mSecondaryTextView.visibility = if (row.usedBy != null) View.VISIBLE else View.GONE
        }
    }

    override fun getItemCount(): Int {
        return mItems.size
    }

    override fun getItemViewType(position: Int): Int {
        return if (mItems[position].mRow == null) VIEW_TYPE_HEADER else VIEW_TYPE_ITEM
    }

    fun setSections(sections: List<ItemIconLoader.Section>) {
        mItems.clear()
        for (section in sections) {
            mItems.add(ItemWrapper(section.title, null))
            section.rows.mapTo(mItems) { ItemWrapper(section.title, it) }
        }
        notifyDataSetChanged()
    }

    private class ItemWrapper(@StringRes val mTitle: Int, val mRow: ItemIconLoader.Row?)

    private class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        val mHeaderTextView: TextView = itemView.findViewById(R.id.left_text_view)
    }

    private inner class ItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        val mIconImageView: ImageView = itemView.findViewById(R.id.icon_image_view)
        val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(view: View) {
            val row = mItems.getOrNull(adapterPosition)?.mRow
            if (row != null) {
                mController.onItemIconClick(row)
            }
        }
    }

    interface Controller {

        fun onItemIconClick(row: ItemIconLoader.Row)
    }
}
