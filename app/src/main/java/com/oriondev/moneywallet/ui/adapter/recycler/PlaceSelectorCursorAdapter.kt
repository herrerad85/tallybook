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
import androidx.recyclerview.widget.RecyclerView
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Place
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.utils.IconLoader

/**
 * Created by andre on 20/03/2018.
 */
class PlaceSelectorCursorAdapter : AbstractCursorAdapter<PlaceSelectorCursorAdapter.ViewHolder> {

    private var mIndexId = 0
    private var mIndexName = 0
    private var mIndexIcon = 0
    private var mIndexAddress = 0
    private var mIndexLatitude = 0
    private var mIndexLongitude = 0

    private var mController: Controller?

    constructor(controller: Controller?) : super(null, Contract.Place.ID) {
        mController = controller
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexId = cursor.getColumnIndex(Contract.Place.ID)
        mIndexName = cursor.getColumnIndex(Contract.Place.NAME)
        mIndexIcon = cursor.getColumnIndex(Contract.Place.ICON)
        mIndexAddress = cursor.getColumnIndex(Contract.Place.ADDRESS)
        mIndexLatitude = cursor.getColumnIndex(Contract.Place.LATITUDE)
        mIndexLongitude = cursor.getColumnIndex(Contract.Place.LONGITUDE)
    }

    override fun onBindViewHolder(holder: ViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexIcon))
        IconLoader.loadInto(icon, holder.mAvatarImageView)
        holder.mPrimaryTextView.text = cursor.getString(mIndexName)
        val address = cursor.getString(mIndexAddress)
        if (TextUtils.isEmpty(address)) {
            holder.mSecondaryTextView.setText(R.string.hint_address_unknown)
        } else {
            holder.mSecondaryTextView.text = address
        }
        val selected = mController!!.isPlaceSelected(cursor.getLong(mIndexId))
        holder.mSelectorImageView.visibility = if (selected) View.VISIBLE else View.GONE
        ViewCompat.setAccessibilityDelegate(holder.itemView, SelectableRowAccessibilityDelegate(selected))
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_place_selector_item, parent, false)
        return ViewHolder(itemView)
    }

    inner class ViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)
        internal val mSelectorImageView: ImageView = itemView.findViewById(R.id.selector_image_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                val cursor = getSafeCursor(adapterPosition)
                if (cursor != null) {
                    val place = Place(
                            cursor.getLong(mIndexId),
                            cursor.getString(mIndexName),
                            IconLoader.parse(cursor.getString(mIndexIcon)),
                            cursor.getString(mIndexAddress),
                            if (cursor.isNull(mIndexLatitude)) null else cursor.getDouble(mIndexLatitude),
                            if (cursor.isNull(mIndexLongitude)) null else cursor.getDouble(mIndexLongitude)
                    )
                    mController!!.onPlaceSelected(place)
                }
            }
        }
    }

    interface Controller {

        fun onPlaceSelected(place: Place)

        fun isPlaceSelected(id: Long): Boolean
    }
}
