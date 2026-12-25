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

import android.app.Activity
import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import android.view.View
import android.widget.AdapterView
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.ui.view.theme.ThemedSpinner
import com.oriondev.moneywallet.utils.DateFormatter

import java.util.Date
import java.util.Locale

/**
 * Created by andrea on 07/11/18.
 */
class RecurrencePickerDialog : DialogFragment(), DateTimePicker.Controller {

    companion object {

        private const val TAG_START_DATE_PICKER = "RecurrencePickerDialog::Tag::StartDatePicker"
        private const val TAG_END_DATE_PICKER = "RecurrencePickerDialog::Tag::EndDatePicker"

        private const val SS_RECURRENCE_SETTING = "RecurrencePickerDialog::SavedState::RecurrenceSetting"
        private const val SS_END_TYPE_ENABLED = "RecurrencePickerDialog::SavedState::EndTypeEnabled"
        private const val SS_ONCE_A_PERIOD = "RecurrencePickerDialog::SavedState::OnceAPeriod"

        @JvmStatic
        fun newInstance(): RecurrencePickerDialog {
            return RecurrencePickerDialog()
        }
    }

    private var mCallback: Callback? = null

    private var mRecurrenceSetting: RecurrenceSetting? = null

    private var mEndTypeEnabled: Boolean = true

    private var mOnceAPeriod: Boolean = false

    private var mRecurrenceTypeSpinner: ThemedSpinner? = null
    private var mRecurrenceStartDateSpinner: MaterialEditText? = null
    private var mRecurrenceEveryNumberEditText: EditText? = null
    private var mRecurrenceEveryItemTextView: TextView? = null
    private var mRecurrenceTypeWeeklyLayout: LinearLayout? = null
    private var mRecurrenceTypeWeeklySundayRadioButton: CheckBox? = null
    private var mRecurrenceTypeWeeklyMondayRadioButton: CheckBox? = null
    private var mRecurrenceTypeWeeklyTuesdayRadioButton: CheckBox? = null
    private var mRecurrenceTypeWeeklyWednesdayRadioButton: CheckBox? = null
    private var mRecurrenceTypeWeeklyThursdayRadioButton: CheckBox? = null
    private var mRecurrenceTypeWeeklyFridayRadioButton: CheckBox? = null
    private var mRecurrenceTypeWeeklySaturdayRadioButton: CheckBox? = null
    private var mRecurrenceTypeMonthlyLayout: LinearLayout? = null
    private var mRecurrenceTypeMonthlySameDayRadioButton: RadioButton? = null
    private var mRecurrenceEndTypeSpinner: ThemedSpinner? = null
    private var mRecurrenceTimesLayout: LinearLayout? = null
    private var mRecurrenceTimesNumberEditText: EditText? = null
    private var mRecurrenceEndDateSpinner: MaterialEditText? = null

    private var mStartDatePicker: DateTimePicker? = null
    private var mEndDatePicker: DateTimePicker? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        if (savedInstanceState != null) {
            mRecurrenceSetting = savedInstanceState.getParcelable(SS_RECURRENCE_SETTING)
            mEndTypeEnabled = savedInstanceState.getBoolean(SS_END_TYPE_ENABLED, true)
            mOnceAPeriod = savedInstanceState.getBoolean(SS_ONCE_A_PERIOD, false)
        }
        // create the dialog
        val view: View = ThemedDialog.inflateScrollableView(activity, R.layout.dialog_recurrence_setting_picker)
        val dialog: AlertDialog = ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.dialog_recurrence_title)
                .setView(view)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        mRecurrenceSetting = getCurrentRecurrenceSetting()
                        if (mCallback != null) {
                            mCallback!!.onRecurrenceSettingChanged(mRecurrenceSetting)
                        }
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        mRecurrenceTypeSpinner = view.findViewById(R.id.type_spinner)
        mRecurrenceStartDateSpinner = view.findViewById(R.id.start_date_spinner)
        mRecurrenceEveryNumberEditText = view.findViewById(R.id.every_number_edit_text)
        mRecurrenceEveryItemTextView = view.findViewById(R.id.every_item_text_view)
        mRecurrenceTypeWeeklyLayout = view.findViewById(R.id.type_weekly_layout)
        mRecurrenceTypeWeeklySundayRadioButton = view.findViewById(R.id.type_weekly_sunday)
        mRecurrenceTypeWeeklyMondayRadioButton = view.findViewById(R.id.type_weekly_monday)
        mRecurrenceTypeWeeklyTuesdayRadioButton = view.findViewById(R.id.type_weekly_tuesday)
        mRecurrenceTypeWeeklyWednesdayRadioButton = view.findViewById(R.id.type_weekly_wednesday)
        mRecurrenceTypeWeeklyThursdayRadioButton = view.findViewById(R.id.type_weekly_thursday)
        mRecurrenceTypeWeeklyFridayRadioButton = view.findViewById(R.id.type_weekly_friday)
        mRecurrenceTypeWeeklySaturdayRadioButton = view.findViewById(R.id.type_weekly_saturday)
        mRecurrenceTypeMonthlyLayout = view.findViewById(R.id.type_monthly_layout)
        mRecurrenceTypeMonthlySameDayRadioButton = view.findViewById(R.id.type_monthly_repeat_same_day)
        mRecurrenceEndTypeSpinner = view.findViewById(R.id.end_type_spinner)
        mRecurrenceTimesLayout = view.findViewById(R.id.end_type_for_layout)
        mRecurrenceTimesNumberEditText = view.findViewById(R.id.end_type_for_edit_text)
        mRecurrenceEndDateSpinner = view.findViewById(R.id.end_date_spinner)
        // these two rows open a date picker instead of a dropdown, so they must not take focus
        // or raise the keyboard the way an editable field would
        mRecurrenceStartDateSpinner!!.setTextViewMode(true)
        mRecurrenceEndDateSpinner!!.setTextViewMode(true)
        // configure spinners
        mRecurrenceTypeSpinner!!.adapter = ThemedSpinner.Adapter(activity,
                getString(R.string.recurrence_type_daily),
                getString(R.string.recurrence_type_weekly),
                getString(R.string.recurrence_type_monthly),
                getString(R.string.recurrence_type_yearly)
        )
        mRecurrenceEndTypeSpinner!!.adapter = ThemedSpinner.Adapter(activity,
                getString(R.string.recurrence_end_type_forever),
                getString(R.string.recurrence_end_type_until),
                getString(R.string.recurrence_end_type_for)
        )
        mRecurrenceTypeSpinner!!.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {

            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                when (position) {
                    0 ->
                        updateRecurrenceType(RecurrenceSetting.TYPE_DAILY, true)
                    1 ->
                        updateRecurrenceType(RecurrenceSetting.TYPE_WEEKLY, true)
                    2 ->
                        updateRecurrenceType(RecurrenceSetting.TYPE_MONTHLY, true)
                    3 ->
                        updateRecurrenceType(RecurrenceSetting.TYPE_YEARLY, true)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                // only reached when the adapter empties, which it never does here
            }

        }
        mRecurrenceStartDateSpinner!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mStartDatePicker!!.showDatePicker()
            }

        })
        mRecurrenceTypeWeeklySundayRadioButton!!.setOnCheckedChangeListener(mWeekdayChangeListener)
        mRecurrenceTypeWeeklyMondayRadioButton!!.setOnCheckedChangeListener(mWeekdayChangeListener)
        mRecurrenceTypeWeeklyTuesdayRadioButton!!.setOnCheckedChangeListener(mWeekdayChangeListener)
        mRecurrenceTypeWeeklyWednesdayRadioButton!!.setOnCheckedChangeListener(mWeekdayChangeListener)
        mRecurrenceTypeWeeklyThursdayRadioButton!!.setOnCheckedChangeListener(mWeekdayChangeListener)
        mRecurrenceTypeWeeklyFridayRadioButton!!.setOnCheckedChangeListener(mWeekdayChangeListener)
        mRecurrenceTypeWeeklySaturdayRadioButton!!.setOnCheckedChangeListener(mWeekdayChangeListener)
        mRecurrenceEndTypeSpinner!!.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {

            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                when (position) {
                    0 ->
                        updateRecurrenceEndType(RecurrenceSetting.END_FOREVER, true)
                    1 ->
                        updateRecurrenceEndType(RecurrenceSetting.END_UNTIL, true)
                    2 ->
                        updateRecurrenceEndType(RecurrenceSetting.END_FOR, true)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                // only reached when the adapter empties, which it never does here
            }

        }
        mRecurrenceEndDateSpinner!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mEndDatePicker!!.showDatePicker()
            }

        })
        // create sub-pickers
        val fragmentManager: FragmentManager = childFragmentManager
        mStartDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_START_DATE_PICKER, mRecurrenceSetting!!.getStartDate())
        mEndDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_END_DATE_PICKER, mRecurrenceSetting!!.getEndDate())
        // update the whole ui using the recurrence object
        updateRecurrenceType(mRecurrenceSetting!!.getType(), false)
        updateRecurrenceOffsetValue(mRecurrenceSetting!!.getOffsetValue())
        updateRecurrenceWeekDays(mRecurrenceSetting!!.getWeekDays())
        updateRecurrenceMonthDay(mRecurrenceSetting!!.getMonthDay())
        updateRecurrenceEndType(mRecurrenceSetting!!.getEndType(), false)
        updateRecurrenceOccurrenceValue(mRecurrenceSetting!!.getOccurrenceValue())
        if (view != null && !mEndTypeEnabled) {
            view.findViewById<View>(R.id.end_layout).visibility = View.GONE
        }
        if (mOnceAPeriod) {
            mRecurrenceTypeWeeklyLayout!!.visibility = View.GONE
        }
        return dialog
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(SS_RECURRENCE_SETTING, getCurrentRecurrenceSetting())
        outState.putBoolean(SS_END_TYPE_ENABLED, mEndTypeEnabled)
        outState.putBoolean(SS_ONCE_A_PERIOD, mOnceAPeriod)
    }

    private fun updateRecurrenceType(type: Int, self: Boolean) {
        when (type) {
            RecurrenceSetting.TYPE_DAILY ->
                mRecurrenceEveryItemTextView!!.setText(R.string.recurrence_hint_days)
            RecurrenceSetting.TYPE_WEEKLY ->
                mRecurrenceEveryItemTextView!!.setText(R.string.recurrence_hint_weeks)
            RecurrenceSetting.TYPE_MONTHLY ->
                mRecurrenceEveryItemTextView!!.setText(R.string.recurrence_hint_months)
            RecurrenceSetting.TYPE_YEARLY ->
                mRecurrenceEveryItemTextView!!.setText(R.string.recurrence_hint_years)
        }
        mRecurrenceTypeWeeklyLayout!!.visibility = if (type == RecurrenceSetting.TYPE_WEEKLY && !mOnceAPeriod) View.VISIBLE else View.GONE
        mRecurrenceTypeMonthlyLayout!!.visibility = if (type == RecurrenceSetting.TYPE_MONTHLY) View.VISIBLE else View.GONE
        if (!self) {
            when (type) {
                RecurrenceSetting.TYPE_DAILY ->
                    mRecurrenceTypeSpinner!!.setSelection(0)
                RecurrenceSetting.TYPE_WEEKLY ->
                    mRecurrenceTypeSpinner!!.setSelection(1)
                RecurrenceSetting.TYPE_MONTHLY ->
                    mRecurrenceTypeSpinner!!.setSelection(2)
                RecurrenceSetting.TYPE_YEARLY ->
                    mRecurrenceTypeSpinner!!.setSelection(3)
            }
        }
    }

    private fun updateRecurrenceOffsetValue(offset: Int) {
        mRecurrenceEveryNumberEditText!!.setText(String.format(Locale.getDefault(), "%d", offset))
    }

    private fun updateRecurrenceWeekDays(days: BooleanArray) {
        mRecurrenceTypeWeeklySundayRadioButton!!.isChecked = days[0]
        mRecurrenceTypeWeeklyMondayRadioButton!!.isChecked = days[1]
        mRecurrenceTypeWeeklyTuesdayRadioButton!!.isChecked = days[2]
        mRecurrenceTypeWeeklyWednesdayRadioButton!!.isChecked = days[3]
        mRecurrenceTypeWeeklyThursdayRadioButton!!.isChecked = days[4]
        mRecurrenceTypeWeeklyFridayRadioButton!!.isChecked = days[5]
        mRecurrenceTypeWeeklySaturdayRadioButton!!.isChecked = days[6]
    }

    private fun updateRecurrenceMonthDay(flag: Int) {
        mRecurrenceTypeMonthlySameDayRadioButton!!.isChecked = flag == RecurrenceSetting.FLAG_MONTHLY_SAME_DAY
    }

    private fun updateRecurrenceEndType(type: Int, self: Boolean) {
        mRecurrenceEndDateSpinner!!.visibility = if (type == RecurrenceSetting.END_UNTIL) View.VISIBLE else View.GONE
        mRecurrenceTimesLayout!!.visibility = if (type == RecurrenceSetting.END_FOR) View.VISIBLE else View.GONE
        if (!self) {
            when (type) {
                RecurrenceSetting.END_FOREVER ->
                    mRecurrenceEndTypeSpinner!!.setSelection(0)
                RecurrenceSetting.END_UNTIL ->
                    mRecurrenceEndTypeSpinner!!.setSelection(1)
                RecurrenceSetting.END_FOR ->
                    mRecurrenceEndTypeSpinner!!.setSelection(2)
            }
        }
    }

    private fun updateRecurrenceOccurrenceValue(occurrences: Int) {
        mRecurrenceTimesNumberEditText!!.setText(String.format(Locale.getDefault(), "%d", occurrences))
    }

    private fun getCurrentRecurrenceType(): Int {
        when (mRecurrenceTypeSpinner!!.selectedItemPosition) {
            0 ->
                return RecurrenceSetting.TYPE_DAILY
            1 ->
                return RecurrenceSetting.TYPE_WEEKLY
            2 ->
                return RecurrenceSetting.TYPE_MONTHLY
            3 ->
                return RecurrenceSetting.TYPE_YEARLY
        }
        return RecurrenceSetting.TYPE_DAILY
    }

    private fun getCurrentRecurrenceOffset(): Int {
        try {
            return mRecurrenceEveryNumberEditText!!.text.toString().toInt()
        } catch (ignore: NumberFormatException) {}
        return 1
    }

    private fun getCurrentRecurrenceWeekDays(): BooleanArray {
        return booleanArrayOf(
                mRecurrenceTypeWeeklySundayRadioButton!!.isChecked,
                mRecurrenceTypeWeeklyMondayRadioButton!!.isChecked,
                mRecurrenceTypeWeeklyTuesdayRadioButton!!.isChecked,
                mRecurrenceTypeWeeklyWednesdayRadioButton!!.isChecked,
                mRecurrenceTypeWeeklyThursdayRadioButton!!.isChecked,
                mRecurrenceTypeWeeklyFridayRadioButton!!.isChecked,
                mRecurrenceTypeWeeklySaturdayRadioButton!!.isChecked
        )
    }

    private fun getCurrentRecurrenceEndType(): Int {
        when (mRecurrenceEndTypeSpinner!!.selectedItemPosition) {
            0 ->
                return RecurrenceSetting.END_FOREVER
            1 ->
                return RecurrenceSetting.END_UNTIL
            2 ->
                return RecurrenceSetting.END_FOR
        }
        return RecurrenceSetting.END_FOREVER
    }

    private fun getCurrentRecurrenceEndOccurrences(): Int {
        try {
            return mRecurrenceTimesNumberEditText!!.text.toString().toInt()
        } catch (ignore: NumberFormatException) {}
        return 1
    }

    fun getCurrentRecurrenceSetting(): RecurrenceSetting {
        val startDate: Date? = mStartDatePicker!!.getCurrentDateTime()
        val type = getCurrentRecurrenceType()
        val isJalali = PreferenceManager.getCurrentCalendar() == PreferenceManager.CALENDAR_JALALI
        val builder = RecurrenceSetting.Builder(startDate, type, isJalali)
        builder.setOffset(getCurrentRecurrenceOffset())
        if (type == RecurrenceSetting.TYPE_WEEKLY && !mOnceAPeriod) {
            builder.setRepeatWeekDay(getCurrentRecurrenceWeekDays())
        } else if (type == RecurrenceSetting.TYPE_MONTHLY) {
            builder.setRepeatSameMonthDay()
        } else if (type == RecurrenceSetting.TYPE_YEARLY) {
            builder.setRepeatSameYearDay()
        }
        when (getCurrentRecurrenceEndType()) {
            RecurrenceSetting.END_UNTIL ->
                builder.setEndUntil(mEndDatePicker!!.getCurrentDateTime())
            RecurrenceSetting.END_FOR ->
                builder.setEndFor(getCurrentRecurrenceEndOccurrences())
        }
        return builder.build()
    }

    fun setCallback(callback: Callback?) {
        mCallback = callback
    }

    fun showPicker(fragmentManager: FragmentManager, tag: String?, recurrenceSetting: RecurrenceSetting?, endTypeEnabled: Boolean, onceAPeriod: Boolean) {
        mRecurrenceSetting = recurrenceSetting
        mEndTypeEnabled = endTypeEnabled
        mOnceAPeriod = onceAPeriod
        show(fragmentManager, tag)
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        when (tag!!) {
            TAG_START_DATE_PICKER ->
                mRecurrenceStartDateSpinner!!.setText(DateFormatter.getFormattedDate(date))
            TAG_END_DATE_PICKER ->
                mRecurrenceEndDateSpinner!!.setText(DateFormatter.getFormattedDate(date))
        }
    }

    private val mWeekdayChangeListener: CompoundButton.OnCheckedChangeListener = object : CompoundButton.OnCheckedChangeListener {

        override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
            if (!mRecurrenceTypeWeeklySundayRadioButton!!.isChecked && !mRecurrenceTypeWeeklyMondayRadioButton!!.isChecked && !mRecurrenceTypeWeeklyTuesdayRadioButton!!.isChecked && !mRecurrenceTypeWeeklyWednesdayRadioButton!!.isChecked && !mRecurrenceTypeWeeklyThursdayRadioButton!!.isChecked && !mRecurrenceTypeWeeklyFridayRadioButton!!.isChecked && !mRecurrenceTypeWeeklySaturdayRadioButton!!.isChecked) {
                // if no checkbox is checked, force this checkbox to not be unchecked
                buttonView.isChecked = true
            }
        }

    }

    interface Callback {

        fun onRecurrenceSettingChanged(recurrenceSetting: RecurrenceSetting?)
    }
}
