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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.activity.SearchActivity
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

/**
 * Text matched in the description, note, event and place of a transaction.
 */
class TextSearchEditorFragment : SearchEditorFragment() {

    private var mEditText: EditText? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_search_editor_text, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mEditText = view.findViewById<EditText>(R.id.search_text_edit_text)
        ThemedDialog.tintInput(mEditText!!)
        if (savedInstanceState == null) {
            mEditText!!.setText(getFilter()!!.getText())
            mEditText!!.setSelection(mEditText!!.length())
        }
        val clearButton = view.findViewById<Button>(R.id.search_clear_button)
        clearButton.setTextColor(ThemedDialog.getAccentColor())
        clearButton.setOnClickListener { v ->
            getFilter()!!.setText(null)
            onFilterChanged()
            close()
        }
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        // after the field restored its own text, which would otherwise count as a change
        mEditText!!.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {

            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {

            }

            override fun afterTextChanged(s: Editable) {
                val previous = getFilter()!!.getText()
                getFilter()!!.setText(s.toString())
                if (!TextUtils.equals(previous, getFilter()!!.getText())) {
                    onFilterChanged()
                }
            }

        })
    }

    override fun showsKeyboardOnOpen(activity: SearchActivity): Boolean {
        return true
    }

    override fun onOpenedFromChip() {
        focus(mEditText, true)
    }
}
