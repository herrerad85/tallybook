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

import androidx.recyclerview.widget.RecyclerView
import android.text.Html
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.ChangeLog
import com.oriondev.moneywallet.storage.cache.TypefaceCache

/**
 * Created by andrea on 06/04/18.
 */
class ChangeLogAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private var mChangeLogList: List<ChangeLog>? = null

    constructor() {

    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        when (viewType) {
            ChangeLog.TYPE_HEADER ->
                return HeaderViewHolder(inflater.inflate(R.layout.adapter_change_log_header, parent, false))
            ChangeLog.TYPE_ITEM ->
                return ItemViewHolder(inflater.inflate(R.layout.adapter_change_log_item, parent, false))
            else ->
                throw IllegalArgumentException("Invalid item view type: " + viewType)
        }
    }

    override fun getItemViewType(position: Int): Int {
        return mChangeLogList!![position].getType()
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = mChangeLogList!![position]
        if (holder is HeaderViewHolder) {
            val context = holder.mVersionTextView.context
            val versionName = String.format(context.getString(R.string.relative_string_version_name), item.getVersionName())
            holder.mVersionTextView.text = versionName
            holder.mDateTextView.text = item.getVersionDate()
        } else if (holder is ItemViewHolder) {
            holder.mDescriptionTextView.text = Html.fromHtml(item.getChangeText())
            holder.mIndexTextView.text = getIndex(position)
        }
    }

    private fun getIndex(position: Int): String {
        var position = position
        var index = 0
        while (mChangeLogList!![position].getType() != ChangeLog.TYPE_HEADER) {
            index++
            position--
        }
        return index.toString() + " - "
    }

    fun setChangeLogs(changeLogList: List<ChangeLog>?) {
        mChangeLogList = changeLogList
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int {
        return if (mChangeLogList != null) mChangeLogList!!.size else 0
    }

    /*package-local*/ private class HeaderViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView) {

        internal val mVersionTextView: TextView = itemView.findViewById(R.id.version_name_text_view)
        internal val mDateTextView: TextView = itemView.findViewById(R.id.version_date_text_view)

        init {
            mVersionTextView.typeface = TypefaceCache.get(itemView.context, TypefaceCache.ROBOTO_MEDIUM)
            mDateTextView.typeface = TypefaceCache.get(itemView.context, TypefaceCache.ROBOTO_MEDIUM)
        }
    }

    /*package-local*/ private class ItemViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView) {

        internal val mDescriptionTextView: TextView = itemView.findViewById(R.id.description_text_view)
        internal val mIndexTextView: TextView = itemView.findViewById(R.id.index_text_view)

        init {
            mDescriptionTextView.typeface = TypefaceCache.get(itemView.context, TypefaceCache.ROBOTO_REGULAR)
            mIndexTextView.typeface = TypefaceCache.get(itemView.context, TypefaceCache.ROBOTO_REGULAR)
        }
    }
}
