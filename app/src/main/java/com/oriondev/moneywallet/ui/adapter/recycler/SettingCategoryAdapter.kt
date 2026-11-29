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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R

import java.util.ArrayList

/**
 * Created by andrea on 06/03/18.
 */
class SettingCategoryAdapter : RecyclerView.Adapter<SettingCategoryAdapter.ViewHolder> {

    private val mItems: MutableList<Item>
    private val mActionListener: ActionListener?

    constructor(actionListener: ActionListener?) {
        mItems = ArrayList()
        mActionListener = actionListener
    }

    fun addCategory(id: Int, @DrawableRes icon: Int, @StringRes primaryText: Int, @StringRes secondaryText: Int) {
        mItems.add(Item(id, icon, primaryText, secondaryText))
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_setting_item, parent, false)
        return ViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = mItems[position]
        holder.mIconImageView.setImageResource(item.mIconRes)
        holder.mPrimaryTextView.setText(item.mPrimaryTextRes)
        holder.mSecondaryTextView.setText(item.mSecondaryTextRes)
    }

    override fun getItemCount(): Int {
        return mItems.size
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mIconImageView: ImageView = itemView.findViewById(R.id.icon_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(view: View) {
            if (mActionListener != null) {
                val item = mItems[adapterPosition]
                mActionListener.onSettingCategoryClick(item.mId)
            }
        }
    }

    private inner class Item {

        internal val mId: Int
        internal val mIconRes: Int
        internal val mPrimaryTextRes: Int
        internal val mSecondaryTextRes: Int

        internal constructor(id: Int, iconRes: Int, primaryTextRes: Int, secondaryTextRes: Int) {
            mId = id
            mIconRes = iconRes
            mPrimaryTextRes = primaryTextRes
            mSecondaryTextRes = secondaryTextRes
        }
    }

    interface ActionListener {

        fun onSettingCategoryClick(id: Int)
    }
}
