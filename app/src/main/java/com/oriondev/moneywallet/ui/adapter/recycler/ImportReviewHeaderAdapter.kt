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

import androidx.annotation.LayoutRes
import androidx.recyclerview.widget.RecyclerView

/**
 * Shows one item above the rows of an import review, or none while it is hidden. It keeps no
 * state of its own: each bind hands the item to the screen, which fills it from its state.
 */
class ImportReviewHeaderAdapter : RecyclerView.Adapter<ImportReviewHeaderAdapter.ViewHolder> {

    @LayoutRes
    private val mLayout: Int
    private val mBinder: (View) -> Unit
    private var mShown = false

    constructor(@LayoutRes layout: Int, binder: (View) -> Unit) {
        mLayout = layout
        mBinder = binder
    }

    fun setShown(shown: Boolean) {
        if (shown != mShown) {
            mShown = shown
            if (shown) {
                notifyItemInserted(0)
            } else {
                notifyItemRemoved(0)
            }
        }
    }

    fun onStateChanged() {
        if (mShown) {
            notifyItemChanged(0)
        }
    }

    override fun getItemCount(): Int = if (mShown) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(LayoutInflater.from(parent.context).inflate(mLayout, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        mBinder(holder.itemView)
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)
}
