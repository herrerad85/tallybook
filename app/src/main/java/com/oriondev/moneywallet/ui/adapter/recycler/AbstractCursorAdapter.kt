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
import android.database.DataSetObserver
import androidx.recyclerview.widget.RecyclerView

/**
 * Created by andrea on 26/01/18.
 */

abstract class AbstractCursorAdapter<VH : RecyclerView.ViewHolder> : RecyclerView.Adapter<VH> {

    private var mCursor: Cursor?

    private var mDataValid: Boolean
    private var mIdColumn: String
    private var mRowIdColumn: Int

    private var mDataSetObserver: DataSetObserver?

    constructor(cursor: Cursor?, id: String) {
        mCursor = cursor
        mDataValid = cursor != null
        mIdColumn = id
        mRowIdColumn = if (mDataValid) mCursor!!.getColumnIndex(id) else -1
        mDataSetObserver = NotifyingDataSetObserver()
        if (cursor != null) {
            mCursor!!.registerDataSetObserver(mDataSetObserver)
            onLoadColumnIndices(mCursor!!)
        }
    }

    private fun prepareNewCursor(cursor: Cursor) {
        onLoadColumnIndices(cursor)
    }

    protected abstract fun onLoadColumnIndices(cursor: Cursor)

    fun isDataValid(): Boolean {
        return mDataValid
    }

    fun getCursor(): Cursor? {
        return mCursor
    }

    override fun getItemCount(): Int {
        if (mDataValid && mCursor != null) {
            return mCursor!!.count
        }
        return 0
    }

    override fun getItemId(position: Int): Long {
        if (mDataValid && mCursor != null && mCursor!!.moveToPosition(position)) {
            return mCursor!!.getLong(mRowIdColumn)
        }
        return 0L
    }

    protected fun getSafeCursor(position: Int): Cursor? {
        if (mDataValid && mCursor != null && mCursor!!.moveToPosition(position)) {
            return mCursor
        }
        return null
    }

    override fun setHasStableIds(hasStableIds: Boolean) {
        super.setHasStableIds(true)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        if (!mDataValid) {
            throw IllegalStateException("this should only be called when cursor data is valid")
        }
        if (!mCursor!!.moveToPosition(position)) {
            throw IllegalStateException("couldn't move cursor to position: " + position)
        }
        onBindViewHolder(holder, mCursor!!)
    }

    abstract fun onBindViewHolder(holder: VH, cursor: Cursor)

    fun changeCursor(cursor: Cursor?) {
        val old = swapCursor(cursor)
        if (old != null) {
            old.close()
        }
    }

    open fun swapCursor(newCursor: Cursor?): Cursor? {
        if (newCursor === mCursor) {
            return null
        }
        val oldCursor = mCursor
        if (oldCursor != null && mDataSetObserver != null) {
            oldCursor.unregisterDataSetObserver(mDataSetObserver)
        }
        mCursor = newCursor
        if (mCursor != null) {
            if (mDataSetObserver != null) {
                mCursor!!.registerDataSetObserver(mDataSetObserver)
            }
            mRowIdColumn = newCursor!!.getColumnIndexOrThrow(mIdColumn)
            mDataValid = true
            prepareNewCursor(mCursor!!)
            notifyDataSetChanged()
        } else {
            mRowIdColumn = -1
            mDataValid = false
            notifyDataSetChanged()
        }
        return oldCursor
    }

    private inner class NotifyingDataSetObserver : DataSetObserver() {

        override fun onChanged() {
            super.onChanged()
            mDataValid = true
            notifyDataSetChanged()
        }

        override fun onInvalidated() {
            super.onInvalidated()
            mDataValid = false
            notifyDataSetChanged()
        }
    }
}
