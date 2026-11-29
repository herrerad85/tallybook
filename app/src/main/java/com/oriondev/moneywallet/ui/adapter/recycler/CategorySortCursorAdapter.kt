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
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.utils.IconLoader

import java.util.ArrayList

/**
 * Created by andrea on 12/02/18.
 */
class CategorySortCursorAdapter : AbstractCursorAdapter<CategorySortCursorAdapter.CategoryViewHolder> {

    private var mIndexCategoryId = 0
    private var mIndexCategoryIcon = 0
    private var mIndexCategoryName = 0

    private val mListener: CategorySortListener?
    private val mSortedIndices: MutableList<Int>
    private val mReorderDelegate = ReorderAccessibilityDelegate(this::moveItem)

    constructor(listener: CategorySortListener?) : super(null, Contract.Category.ID) {
        mListener = listener
        mSortedIndices = ArrayList()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexCategoryId = cursor.getColumnIndex(Contract.Category.ID)
        mIndexCategoryIcon = cursor.getColumnIndex(Contract.Category.ICON)
        mIndexCategoryName = cursor.getColumnIndex(Contract.Category.NAME)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        ViewCompat.setAccessibilityDelegate(holder.itemView, mReorderDelegate)
        if (position >= 0 && position < mSortedIndices.size) {
            super.onBindViewHolder(holder, mSortedIndices[position])
        }
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexCategoryIcon))
        IconLoader.loadInto(icon, holder.mIconImageView)
        holder.mNameTextView.text = cursor.getString(mIndexCategoryName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_category_sort_item, parent, false)
        itemView.isFocusable = true
        return CategoryViewHolder(itemView)
    }

    override fun getItemId(position: Int): Long {
        if (position >= 0 && position < mSortedIndices.size) {
            return super.getItemId(mSortedIndices[position])
        }
        return 0L
    }

    override fun swapCursor(newCursor: Cursor?): Cursor? {
        if (newCursor === getCursor()) {
            return null
        }
        val oldCursor = super.swapCursor(newCursor)
        mSortedIndices.clear()
        if (newCursor != null) {
            for (i in 0 until newCursor.count) {
                mSortedIndices.add(i)
            }
        }
        return oldCursor
    }

    fun moveItem(from: Int, to: Int): Boolean {
        if (Math.min(from, to) >= 0 && Math.max(from, to) < mSortedIndices.size) {
            mSortedIndices.add(to, mSortedIndices.removeAt(from))
            notifyItemMoved(from, to)
            return true
        }
        return false
    }

    fun getSortedCategoryIds(): List<Long> {
        val categoryIds: MutableList<Long> = ArrayList()
        for (i in 0 until mSortedIndices.size) {
            val cursor = getSafeCursor(mSortedIndices[i])
            if (cursor != null) {
                categoryIds.add(cursor.getLong(mIndexCategoryId))
            }
        }
        return categoryIds
    }

    inner class CategoryViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnTouchListener {

        internal val mIconImageView: ImageView = itemView.findViewById(R.id.icon_image_view)
        internal val mNameTextView: TextView = itemView.findViewById(R.id.name_text_view)
        private val mActionImageView: ImageView = itemView.findViewById(R.id.action_image_view)

        init {
            mActionImageView.setOnTouchListener(this)
        }

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                if (mListener != null) {
                    mListener.onCategoryDragStarted(this)
                }
            }
            return false
        }
    }

    interface CategorySortListener {

        fun onCategoryDragStarted(viewHolder: RecyclerView.ViewHolder)
    }
}
