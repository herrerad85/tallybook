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

package com.oriondev.moneywallet.suggestion

import android.content.ContentResolver
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import android.widget.ArrayAdapter
import android.widget.EditText

import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.ListPopupWindow
import androidx.lifecycle.Lifecycle

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider

import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * A list of past descriptions under a description field, driven by the activity that owns the
 * field. The descriptions are read once, on the first [start], which the activity calls from
 * onPostCreate; text changes are ignored until then, and [release] has to be called from
 * onDestroy. The list shows only while the field has focus and the activity is resumed and not
 * finishing.
 */
class DescriptionSuggestionPopup(private val activity: AppCompatActivity,
                                 private val anchor: EditText,
                                 private val onPick: Runnable) {

    companion object {

        private const val TAG = "DescriptionSuggestionPopup"

        private val sDescriptionExecutor: Executor = Executors.newSingleThreadExecutor { Thread(it, "DescriptionSuggestions") }
        private val sMainHandler = Handler(Looper.getMainLooper())
    }

    private val mAdapter = ArrayAdapter<String>(activity, androidx.appcompat.R.layout.support_simple_spinner_dropdown_item)

    private val mPopup = ListPopupWindow(activity)

    private val mRowHeight = activity.obtainStyledAttributes(intArrayOf(androidx.appcompat.R.attr.dropdownListPreferredItemHeight)).run {
        val height = getLayoutDimension(0, 0)
        recycle()
        height
    }

    private val mBackCallback = object : OnBackPressedCallback(false) {

        override fun handleOnBackPressed() {
            dismiss()
        }

    }

    private val mReshow = Runnable {
        if (!mPopup.isShowing) {
            return@Runnable
        }
        val location = IntArray(2)
        anchor.getLocationInWindow(location)
        if (location.contentEquals(mLocation) && anchor.height == mHeight) {
            return@Runnable
        }
        val frame = Rect()
        val visible = Rect()
        if (!hasRoom(location, frame) || !anchor.getGlobalVisibleRect(visible) || !Rect.intersects(visible, frame)) {
            dismiss()
            return@Runnable
        }
        mPopup.width = anchor.width
        anchor.getLocationInWindow(mLocation)
        mHeight = anchor.height
        mPopup.show()
    }

    private val mScrollListener = ViewTreeObserver.OnScrollChangedListener {
        sMainHandler.removeCallbacks(mReshow)
        sMainHandler.post(mReshow)
    }

    private val mLayoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        sMainHandler.removeCallbacks(mReshow)
        sMainHandler.post(mReshow)
    }

    private val mLocation = IntArray(2)

    private var mHeight = 0

    private var mWindow: View? = null
    private var mViewTreeObserver: ViewTreeObserver? = null
    private var mPast: List<FoldedDescription>? = null
    private var mText: String? = null
    private var mStarted = false
    private var mPicking = false
    private var mReleased = false

    init {
        mPopup.anchorView = anchor
        mPopup.setAdapter(mAdapter)
        mPopup.isModal = false
        mPopup.inputMethodMode = ListPopupWindow.INPUT_METHOD_NEEDED
        mPopup.verticalOffset = mPopup.verticalOffset
        mPopup.setOnItemClickListener { _, _, position, _ -> pick(mAdapter.getItem(position)) }
        mPopup.setOnDismissListener {
            mBackCallback.isEnabled = false
            (mViewTreeObserver?.takeIf { it.isAlive } ?: anchor.viewTreeObserver).removeOnScrollChangedListener(mScrollListener)
            anchor.removeOnLayoutChangeListener(mLayoutListener)
            mViewTreeObserver = null
        }
    }

    fun start() {
        if (mStarted) {
            return
        }
        mStarted = true
        activity.onBackPressedDispatcher.addCallback(activity, mBackCallback)
        load()
    }

    fun onTextChanged(text: CharSequence) {
        if (!mStarted || mPicking || mReleased) {
            return
        }
        mText = text.toString()
        update()
    }

    fun dismiss() {
        mPopup.dismiss()
        mBackCallback.isEnabled = false
    }

    /**
     * The last dismiss, which also removes the list's window at once.
     */
    fun release() {
        mReleased = true
        dismiss()
        val window = mWindow
        if (window != null && window.isAttachedToWindow) {
            activity.windowManager.removeViewImmediate(window)
        }
        mBackCallback.remove()
    }

    private fun load() {
        val resolver = activity.applicationContext.contentResolver
        sDescriptionExecutor.execute {
            val past = DescriptionSuggestions.prepare(read(resolver))
            sMainHandler.post {
                if (!mReleased) {
                    mPast = past
                    update()
                }
            }
        }
    }

    private fun read(resolver: ContentResolver): List<PastDescription> {
        val past = ArrayList<PastDescription>()
        try {
            resolver.query(DataContentProvider.CONTENT_TRANSACTION_DESCRIPTIONS, null, null, null, null)?.use { cursor ->
                val text = cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION)
                val count = cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION_COUNT)
                val lastDate = cursor.getColumnIndexOrThrow(Contract.Transaction.DESCRIPTION_LAST_DATE)
                while (cursor.moveToNext()) {
                    past.add(PastDescription(cursor.getString(text), cursor.getInt(count), cursor.getString(lastDate)))
                }
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, "unable to read the past descriptions", e)
        }
        return past
    }

    private fun update() {
        val past = mPast
        val text = mText
        if (past == null || text == null) {
            return
        }
        val shown = anchor.hasFocus() && !activity.isFinishing
                && activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val matches = if (shown) DescriptionSuggestions.match(past, text) else emptyList()
        if (matches.isEmpty()) {
            dismiss()
            return
        }
        anchor.getLocationInWindow(mLocation)
        mHeight = anchor.height
        if (!hasRoom(mLocation, Rect())) {
            dismiss()
            return
        }
        mAdapter.clear()
        mAdapter.addAll(matches.map { it.text })
        val hidden = !mPopup.isShowing
        mPopup.width = anchor.width
        mPopup.show()
        if (hidden) {
            mWindow = mPopup.listView?.rootView
            val observer = anchor.viewTreeObserver
            observer.addOnScrollChangedListener(mScrollListener)
            anchor.addOnLayoutChangeListener(mLayoutListener)
            mViewTreeObserver = observer
            mBackCallback.isEnabled = true
            anchor.announceForAccessibility(activity.resources.getQuantityString(
                    R.plurals.message_description_suggestions, matches.size, matches.size))
        }
    }

    private fun hasRoom(location: IntArray, frame: Rect): Boolean {
        val screen = IntArray(2)
        anchor.getLocationOnScreen(screen)
        anchor.getWindowVisibleDisplayFrame(frame)
        frame.offset(location[0] - screen[0], location[1] - screen[1])
        val padding = Rect()
        mPopup.background?.getPadding(padding)
        val below = frame.bottom - (location[1] + anchor.height) - mPopup.verticalOffset
        val above = location[1] - frame.top + mPopup.verticalOffset
        return maxOf(below, above) - (padding.top + padding.bottom) >= mRowHeight
    }

    private fun pick(text: String?) {
        if (text == null) {
            return
        }
        dismiss()
        mPicking = true
        anchor.setText(text)
        mPicking = false
        anchor.setSelection(anchor.length())
        onPick.run()
    }
}
