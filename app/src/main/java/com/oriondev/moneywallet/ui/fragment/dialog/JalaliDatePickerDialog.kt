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

package com.oriondev.moneywallet.ui.fragment.dialog

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup

import androidx.fragment.app.DialogFragment

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.ui.view.calendar.MonthGridView
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.DateUtils

import java.text.DateFormat
import java.util.Calendar

/**
 * The day picker of the DateTimePicker that is its parent fragment. It takes and gives a day as
 * Gregorian yyyy-MM-dd with ASCII digits.
 */
class JalaliDatePickerDialog : DialogFragment() {

    companion object {

        private const val ARG_DAY = "JalaliDatePickerDialog::Arguments::Day"

        private const val SS_DAY = "JalaliDatePickerDialog::SavedState::Day"
        private const val SS_MONTH = "JalaliDatePickerDialog::SavedState::Month"
        private const val SS_YEARS = "JalaliDatePickerDialog::SavedState::Years"

        private const val FIRST_LISTED_DAY = "1900-03-21"
        private const val LAST_LISTED_DAY = "2100-12-31"

        fun newInstance(day: String): JalaliDatePickerDialog {
            val arguments = Bundle()
            arguments.putString(ARG_DAY, day)
            val dialog = JalaliDatePickerDialog()
            dialog.arguments = arguments
            return dialog
        }
    }

    private lateinit var mDay: String

    private lateinit var mMonthGridView: MonthGridView

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = ThemedDialog.buildMaterialDialog(requireActivity())
        val view = View.inflate(builder.context, R.layout.dialog_jalali_date_picker, null)
        view.background = null
        mMonthGridView = view.findViewById(R.id.jalali_date_picker_month_grid_view)
        val dialog = builder.setView(view)
                .setPositiveButton(android.R.string.ok) { _, _ -> (parentFragment as DateTimePicker).setDay(mDay) }
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        if (savedInstanceState != null) {
            mDay = savedInstanceState.getString(SS_DAY)!!
            mMonthGridView.showMonth(savedInstanceState.getString(SS_MONTH)!!)
            mMonthGridView.yearsShown = savedInstanceState.getBoolean(SS_YEARS)
        } else {
            mDay = requireArguments().getString(ARG_DAY)!!
            mMonthGridView.showMonth(mDay)
        }
        mMonthGridView.listedYears = Pair(FIRST_LISTED_DAY, LAST_LISTED_DAY)
        mMonthGridView.today = { Calendar.getInstance() }
        mMonthGridView.onDayClick = { day ->
            mDay = day
            bind(dialog)
        }
        bind(dialog)
        dialog.create()
        val buttonPanel = dialog.findViewById<ViewGroup>(androidx.appcompat.R.id.buttonPanel)!!
        (buttonPanel.parent as View).addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val height = buttonPanel.getChildAt(0).height + buttonPanel.paddingTop + buttonPanel.paddingBottom
            if (buttonPanel.minimumHeight != height) {
                buttonPanel.minimumHeight = height
            }
        }
        return dialog
    }

    private fun bind(dialog: Dialog) {
        dialog.setTitle(mMonthGridView.getDayFormat(DateFormat.MEDIUM)(DateUtils.getDateFromSQLDateString(mDay)))
        mMonthGridView.bind(mDay, null, false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SS_DAY, mDay)
        outState.putString(SS_MONTH, mMonthGridView.getFirstDay())
        outState.putBoolean(SS_YEARS, mMonthGridView.yearsShown)
    }
}
