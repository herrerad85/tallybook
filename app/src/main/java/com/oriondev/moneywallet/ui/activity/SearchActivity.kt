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

package com.oriondev.moneywallet.ui.activity

import android.content.res.Configuration
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager

import com.oriondev.moneywallet.ui.activity.base.MultiPanelActivity
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.SearchMultiPanelFragment

/**
 * Created by andrea on 04/04/18.
 */
class SearchActivity : MultiPanelActivity() {

    companion object {

        private const val TAG_FRAGMENT_SEARCH = "SearchActivity::SearchMultiPanelFragment"
    }

    private var mAmountShowsKeyboardOnOpen = false

    /**
     * True from a down outside the editor panel and the rail, while an editor is open, to the end
     * of that gesture.
     */
    private var mSwallowingGesture = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // once, since a resize that crosses no width bucket does not relaunch
        mAmountShowsKeyboardOnOpen = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        // replaces both halves of the declared mode, so the resize flag is repeated here
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or (if (mAmountShowsKeyboardOnOpen)
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED
                else WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN))
        super.onCreate(savedInstanceState)
    }

    /**
     * In landscape the keyboard goes full screen and would cover the amount editor's choices.
     */
    fun amountShowsKeyboardOnOpen(): Boolean {
        return mAmountShowsKeyboardOnOpen
    }

    /**
     * A tap outside an open editor only closes it. The close waits for the up, since a back swipe
     * sends a down and then a cancel, and the Back after it closes the editor itself.
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val fragment = supportFragmentManager.findFragmentByTag(TAG_FRAGMENT_SEARCH)
        val search = if (fragment is SearchMultiPanelFragment) fragment else null
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            mSwallowingGesture = search != null && search.isEditorShown()
                    && !search.isOnEditorOrRail(event.rawX, event.rawY)
        }
        if (!mSwallowingGesture) {
            return super.dispatchTouchEvent(event)
        }
        if (action == MotionEvent.ACTION_UP) {
            mSwallowingGesture = false
            if (search != null) {
                search.closeEditor()
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            mSwallowingGesture = false
        }
        return true
    }

    override fun onCreateMultiPanelFragment(): MultiPanelFragment {
        return SearchMultiPanelFragment()
    }

    override fun getMultiPanelFragmentTag(): String {
        return TAG_FRAGMENT_SEARCH
    }
}
