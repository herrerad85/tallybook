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

package com.oriondev.moneywallet.ui.fragment.dialog

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowManager
import android.widget.EditText

import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.EmojiIconText

/**
 * A single line field where the user picks an emoji from the soft keyboard. OK is enabled only
 * while the field holds one emoji or symbol, which goes back to the parent fragment.
 */
class EmojiInputDialog : DialogFragment() {

    companion object {

        private const val ARG_CURRENT_EMOJI = "EmojiInputDialog::Arguments::CurrentEmoji"

        @JvmStatic
        fun newInstance(currentEmoji: String?): EmojiInputDialog {
            val dialog = EmojiInputDialog()
            val arguments = Bundle()
            arguments.putString(ARG_CURRENT_EMOJI, currentEmoji)
            dialog.arguments = arguments
            return dialog
        }
    }

    private var mCallback: Callback? = null

    private var mEditText: EditText? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        val parent: Fragment? = parentFragment
        if (parent !is Callback) {
            throw IllegalStateException("EmojiInputDialog must be shown from a parent fragment implementing Callback")
        }
        mCallback = parent
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog: AlertDialog = ThemedDialog.buildMaterialDialog(requireActivity())
                .setTitle(R.string.bottom_sheet_icon_picker_action_use_emoji)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(unused: DialogInterface?, which: Int) {
                        val text = mEditText?.text
                        if (EmojiIconText.isSingleSymbol(text)) {
                            mCallback?.onEmojiSelection(this@EmojiInputDialog, text.toString())
                        }
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        val view: View = layoutInflater.cloneInContext(dialog.context)
                .inflate(R.layout.dialog_input, null)
        val editText: EditText = view.findViewById(R.id.dialog_input_edit_text)
        mEditText = editText
        ThemedDialog.tintInput(editText)
        if (savedInstanceState == null) {
            val currentEmoji = arguments?.getString(ARG_CURRENT_EMOJI)
            if (currentEmoji != null) {
                editText.setText(currentEmoji)
                editText.selectAll()
            }
        }
        editText.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
                updatePositiveButton()
            }

            override fun afterTextChanged(text: Editable?) {}

        })
        dialog.setView(view)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
        return dialog
    }

    override fun onStart() {
        super.onStart()
        updatePositiveButton()
    }

    private fun updatePositiveButton() {
        val dialog: AlertDialog? = dialog as AlertDialog?
        dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = EmojiIconText.isSingleSymbol(mEditText?.text)
    }

    interface Callback {

        fun onEmojiSelection(dialog: EmojiInputDialog?, emoji: String)
    }
}
