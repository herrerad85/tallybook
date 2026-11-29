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

import android.database.Cursor
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.utils.IconLoader

/**
 * Created by andrea on 04/03/18.
 */
class PersonCursorAdapter : AbstractCursorAdapter<PersonCursorAdapter.ViewHolder> {

    private val mActionListener: ActionListener?

    private var mIndexId = 0
    private var mIndexName = 0
    private var mIndexIcon = 0

    constructor(actionListener: ActionListener?) : super(null, Contract.Person.ID) {
        mActionListener = actionListener
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexId = cursor.getColumnIndex(Contract.Person.ID)
        mIndexName = cursor.getColumnIndex(Contract.Person.NAME)
        mIndexIcon = cursor.getColumnIndex(Contract.Person.ICON)
    }

    override fun onBindViewHolder(holder: PersonCursorAdapter.ViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexIcon))
        IconLoader.loadInto(icon, holder.mAvatarImageView)
        holder.mNameTextView.text = cursor.getString(mIndexName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PersonCursorAdapter.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_person_item, parent, false)
        return ViewHolder(itemView)
    }

    inner class ViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener, View.OnLongClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mNameTextView: TextView = itemView.findViewById(R.id.primary_text_view)

        init {
            itemView.setOnClickListener(this)
            itemView.setOnLongClickListener(this)
            ViewCompat.replaceAccessibilityAction(itemView,
                    AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_LONG_CLICK,
                    itemView.context.getString(R.string.action_open_person_details), null)
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    mActionListener.onPersonClick(cursor.getLong(mIndexId))
                }
            }
        }

        override fun onLongClick(v: View): Boolean {
            if (mActionListener == null) {
                return false
            }
            val cursor = getSafeCursor(adapterPosition)
            if (cursor != null) {
                mActionListener.onPersonLongClick(cursor.getLong(mIndexId))
            }
            // Consumed whenever there is a listener to consume it. Declining it would let the
            // release that follows run performClick instead, so a long press that lost its row
            // would open the transaction list rather than the panel the user was reaching for.
            return true
        }
    }

    interface ActionListener {

        fun onPersonClick(id: Long)

        fun onPersonLongClick(id: Long)
    }
}
