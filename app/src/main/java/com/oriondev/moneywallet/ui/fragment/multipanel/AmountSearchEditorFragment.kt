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

import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.SearchFilter
import com.oriondev.moneywallet.ui.activity.SearchActivity
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

import java.math.BigDecimal

/**
 * A typed amount, read in each wallet's own currency, on money out, money in or either.
 */
class AmountSearchEditorFragment : SearchEditorFragment() {

    companion object {

        private const val SS_OP = "AmountSearchEditorFragment::SavedState::Op"
        private const val SS_SIDE = "AmountSearchEditorFragment::SavedState::Side"

        // in the order of SearchFilter.AmountOp and SearchFilter.AmountSide
        private val OP_NAMES = intArrayOf(R.string.search_amount_exactly,
                R.string.search_amount_at_least, R.string.search_amount_at_most,
                R.string.search_amount_between)
        private val OP_SHORT_NAMES = intArrayOf(R.string.search_amount_exactly,
                R.string.search_amount_at_least, R.string.search_amount_at_most,
                R.string.search_amount_between_short)
        private val SIDE_CHIP_IDS = intArrayOf(R.id.search_amount_either_chip,
                R.id.search_amount_out_chip, R.id.search_amount_in_chip)

        private fun indexOf(ids: IntArray, id: Int): Int {
            for (i in 0 until ids.size) {
                if (ids[i] == id) {
                    return i
                }
            }
            throw IllegalStateException("No choice is checked")
        }

        /**
         * @return the number, with a dot, a comma or an Arabic decimal separator as the point, or null.
         */
        private fun parseAmount(text: CharSequence): BigDecimal? {
            val ascii = StringBuilder(text.length)
            for (i in 0 until text.length) {
                val c = text[i]
                val digit = Character.digit(c, 10)
                if (c == '.' || c == ',' || c == '\u066B') {
                    ascii.append('.')
                } else if (digit >= 0) {
                    ascii.append('0' + digit)
                } else {
                    ascii.append(c)
                }
            }
            val number = ascii.toString()
            // BigDecimal alone would also take a sign, an exponent and the digits of other scripts
            return if (number.matches("[0-9]+[.]?[0-9]*|[.][0-9]+".toRegex())) BigDecimal(number) else null
        }
    }

    private var mOp: SearchFilter.AmountOp? = null
    private var mOpChip: Chip? = null
    private var mSideChipGroup: ChipGroup? = null
    private var mAmountEditText: EditText? = null
    private var mAndTextView: View? = null
    private var mAmountToEditText: EditText? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_search_editor_amount, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mOpChip = view.findViewById<Chip>(R.id.search_amount_op_chip)
        mSideChipGroup = view.findViewById<ChipGroup>(R.id.search_amount_side_chip_group)
        mAmountEditText = view.findViewById<EditText>(R.id.search_amount_edit_text)
        mAndTextView = view.findViewById<View>(R.id.search_amount_and_text_view)
        mAmountToEditText = view.findViewById<EditText>(R.id.search_amount_to_edit_text)
        val filter: SearchFilter? = getFilter()
        mOp = SearchFilter.AmountOp.EXACTLY
        var side: SearchFilter.AmountSide? = SearchFilter.AmountSide.EITHER
        if (savedInstanceState != null) {
            mOp = SearchFilter.AmountOp.values()[savedInstanceState.getInt(SS_OP)]
            side = SearchFilter.AmountSide.values()[savedInstanceState.getInt(SS_SIDE)]
        } else if (filter!!.isAmountSet()) {
            mOp = filter.getAmountOp()
            side = filter.getAmountSide()
            mAmountEditText!!.setText(filter.getAmount()!!.toPlainString())
            mAmountEditText!!.setSelection(mAmountEditText!!.length())
            if (filter.getAmountTo() != null) {
                mAmountToEditText!!.setText(filter.getAmountTo()!!.toPlainString())
            }
        }
        mSideChipGroup!!.check(SIDE_CHIP_IDS[side!!.ordinal])
        styleOpChip()
        styleChoices(mSideChipGroup)
        ThemedDialog.tintInput(mAmountEditText!!)
        ThemedDialog.tintInput(mAmountToEditText!!)
        bindOp()
        // with no close icon listener a tap on the arrow is a tap on the chip
        mOpChip!!.setOnClickListener { v -> showOps() }
        bindClear(view, { getFilter()!!.setAmount(null, null, null, null) })
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        // after the fields restored their own text, which would otherwise count as a change
        val watcher: TextWatcher = object : TextWatcher {

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {

            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {

            }

            override fun afterTextChanged(s: Editable?) {
                apply()
            }

        }
        mAmountEditText!!.addTextChangedListener(watcher)
        mAmountToEditText!!.addTextChangedListener(watcher)
        mSideChipGroup!!.setOnCheckedStateChangeListener { group, checkedIds -> apply() }
    }

    private fun showOps() {
        val names = arrayOfNulls<String>(OP_NAMES.size)
        for (i in 0 until names.size) {
            names[i] = getString(OP_NAMES[i])
        }
        ThemedDialog.buildMaterialDialog(requireContext())
                .setSingleChoiceItems(names, mOp!!.ordinal) { dialog, which ->
                    dialog.dismiss()
                    mOp = SearchFilter.AmountOp.values()[which]
                    bindOp()
                    apply()
                }
                .show()
    }

    private fun bindOp() {
        mOpChip!!.setText(OP_SHORT_NAMES[mOp!!.ordinal])
        mOpChip!!.setContentDescription(getString(R.string.search_amount_op_description, getString(OP_NAMES[mOp!!.ordinal])))
        bindBetween()
    }

    private fun bindBetween() {
        val visibility = if (mOp === SearchFilter.AmountOp.BETWEEN) View.VISIBLE else View.GONE
        mAndTextView!!.setVisibility(visibility)
        mAmountToEditText!!.setVisibility(visibility)
    }

    private fun apply() {
        val amountTo = if (mOp === SearchFilter.AmountOp.BETWEEN) parseAmount(mAmountToEditText!!.text) else null
        getFilter()!!.setAmount(mOp, getSide(), parseAmount(mAmountEditText!!.text), amountTo)
        onFilterChanged()
    }

    private fun getSide(): SearchFilter.AmountSide {
        return SearchFilter.AmountSide.values()[indexOf(SIDE_CHIP_IDS, mSideChipGroup!!.checkedChipId)]
    }

    private fun styleOpChip() {
        val theme: ITheme = ThemeEngine.getTheme()
        val accent = ThemedDialog.getAccentColor()
        val foreground = theme.getBestTextColor(accent)
        mOpChip!!.setChipBackgroundColor(ColorStateList.valueOf(accent))
        mOpChip!!.setChipStrokeWidth(0f)
        mOpChip!!.setTextColor(foreground)
        mOpChip!!.setCloseIconTint(ColorStateList.valueOf(foreground))
        mOpChip!!.setRippleColor(ColorStateList.valueOf(theme.colorRipple))
    }

    override fun showsKeyboardOnOpen(activity: SearchActivity): Boolean {
        return activity.amountShowsKeyboardOnOpen()
    }

    // in landscape a full screen keyboard would cover the choices, so a tap on the field raises it
    override fun onOpenedFromChip() {
        focus(mAmountEditText, showsKeyboardOnOpen(requireActivity() as SearchActivity))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SS_OP, mOp!!.ordinal)
        outState.putInt(SS_SIDE, getSide().ordinal)
    }
}
