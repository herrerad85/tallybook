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
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract

import java.util.ArrayList

class CategoryRuleSortCursorAdapter : AbstractCursorAdapter<CategoryRuleSortCursorAdapter.RuleViewHolder> {

    private var mIndexRuleId = 0
    private var mIndexPattern = 0
    private var mIndexCategoryName = 0

    private val mListener: CategoryRuleSortListener?
    private val mSortedIndices: MutableList<Int>
    private val mReorderDelegate = ReorderAccessibilityDelegate(this::moveItem)

    constructor(listener: CategoryRuleSortListener?) : super(null, Contract.CategoryRule.ID) {
        mListener = listener
        mSortedIndices = ArrayList()
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexRuleId = cursor.getColumnIndex(Contract.CategoryRule.ID)
        mIndexPattern = cursor.getColumnIndex(Contract.CategoryRule.PATTERN)
        mIndexCategoryName = cursor.getColumnIndex(Contract.CategoryRule.CATEGORY_NAME)
    }

    override fun onBindViewHolder(holder: RuleViewHolder, position: Int) {
        ViewCompat.setAccessibilityDelegate(holder.itemView, mReorderDelegate)
        if (position >= 0 && position < mSortedIndices.size) {
            super.onBindViewHolder(holder, mSortedIndices[position])
        }
    }

    override fun onBindViewHolder(holder: RuleViewHolder, cursor: Cursor) {
        holder.mPatternTextView.text = cursor.getString(mIndexPattern)
        holder.mCategoryTextView.text = cursor.getString(mIndexCategoryName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RuleViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_category_rule_sort_item, parent, false)
        itemView.isFocusable = true
        return RuleViewHolder(itemView)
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

    fun getSortedCategoryRuleIds(): List<Long> {
        val ruleIds: MutableList<Long> = ArrayList()
        for (i in 0 until mSortedIndices.size) {
            val cursor = getSafeCursor(mSortedIndices[i])
            if (cursor != null) {
                ruleIds.add(cursor.getLong(mIndexRuleId))
            }
        }
        return ruleIds
    }

    inner class RuleViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnTouchListener {

        internal val mPatternTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mCategoryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)
        private val mActionImageView: ImageView = itemView.findViewById(R.id.action_image_view)

        init {
            mActionImageView.setOnTouchListener(this)
        }

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                if (mListener != null) {
                    mListener.onCategoryRuleDragStarted(this)
                }
            }
            return false
        }
    }

    interface CategoryRuleSortListener {

        fun onCategoryRuleDragStarted(viewHolder: RecyclerView.ViewHolder)
    }
}
