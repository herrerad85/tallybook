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

import android.os.Bundle
import android.view.View

import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.recyclerview.widget.RecyclerView

import com.oriondev.moneywallet.R

/**
 * Set it on the row in onBindViewHolder, not onCreateViewHolder. With accessibility on,
 * RecyclerView keeps this as the row's original delegate and calls it after adding the row's
 * position, so it must never call RecyclerView's item delegate itself. A row bound with
 * accessibility off loses its delegate when it goes to the recycled pool, and the next bind
 * puts it back.
 */
class ReorderAccessibilityDelegate : AccessibilityDelegateCompat {

    fun interface Mover {

        fun moveItem(from: Int, to: Int): Boolean
    }

    private val mMover: Mover?

    constructor(mover: Mover?) {
        mMover = mover
    }

    override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
        super.onInitializeAccessibilityNodeInfo(host, info)
        val position = getPosition(host)
        if (position == RecyclerView.NO_POSITION) {
            return
        }
        if (position > 0) {
            addAction(host, info, R.id.action_move_to_top, R.string.action_move_to_top)
            addAction(host, info, R.id.action_move_up, R.string.action_move_up)
        }
        if (position < getLastPosition(host)) {
            addAction(host, info, R.id.action_move_down, R.string.action_move_down)
            addAction(host, info, R.id.action_move_to_bottom, R.string.action_move_to_bottom)
        }
    }

    override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
        val position = getPosition(host)
        if (position != RecyclerView.NO_POSITION) {
            var target = RecyclerView.NO_POSITION
            if (action == R.id.action_move_to_top) {
                target = 0
            } else if (action == R.id.action_move_up) {
                target = position - 1
            } else if (action == R.id.action_move_down) {
                target = position + 1
            } else if (action == R.id.action_move_to_bottom) {
                target = getLastPosition(host)
            }
            if (target != RecyclerView.NO_POSITION) {
                val moved = target != position && mMover!!.moveItem(position, target)
                if (moved) {
                    (host.parent as RecyclerView).scrollToPosition(target)
                }
                return moved
            }
        }
        return super.performAccessibilityAction(host, action, args)
    }

    companion object {

        private fun getPosition(host: View): Int {
            val parent = host.parent
            return if (parent is RecyclerView)
                parent.getChildAdapterPosition(host) else RecyclerView.NO_POSITION
        }

        private fun getLastPosition(host: View): Int {
            val adapter = (host.parent as RecyclerView).adapter
            return if (adapter != null) adapter.itemCount - 1 else -1
        }

        private fun addAction(host: View, info: AccessibilityNodeInfoCompat, id: Int, label: Int) {
            info.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat(id, host.context.getString(label)))
        }
    }
}
