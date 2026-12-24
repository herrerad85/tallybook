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

import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.NonEmptyTextValidator
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.utils.CalendarPeriods
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader

import java.util.Calendar
import java.util.Date

/**
 * Created by andrea on 02/03/18.
 */
class NewEditEventActivity : NewEditItemActivity(), IconPicker.Controller, DateTimePicker.Controller {

    companion object {

        private const val TAG_ICON_PICKER = "NewEditEventActivity::Tag::IconPicker"
        private const val TAG_START_DATE_PICKER = "NewEditEventActivity::Tag::StartDatePicker"
        private const val TAG_END_DATE_PICKER = "NewEditEventActivity::Tag::EndDatePicker"
    }

    private var mIconView: ImageView? = null
    private var mNameEditText: MaterialEditText? = null
    private var mStartDateEditText: MaterialEditText? = null
    private var mEndDateEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null

    private var mIconPicker: IconPicker? = null
    private var mStartDatePicker: DateTimePicker? = null
    private var mEndDatePicker: DateTimePicker? = null

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_icon_name_item, parent, true)
        mIconView = view.findViewById(R.id.icon_image_view)
        mNameEditText = view.findViewById(R.id.name_edit_text)
        mNameEditText!!.addValidator(NonEmptyTextValidator(this, R.string.error_input_name_not_valid))
        // attach a listener to the views
        mIconView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mIconPicker!!.showPicker()
            }

        })
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_event, parent, true)
        mStartDateEditText = view.findViewById(R.id.start_date_edit_text)
        mEndDateEditText = view.findViewById(R.id.end_date_edit_text)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
        // disable edit text capabilities when not needed
        mStartDateEditText!!.setTextViewMode(true)
        mEndDateEditText!!.setTextViewMode(true)
        // add validators
        mStartDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_start_date)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mStartDatePicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mEndDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_end_date)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mEndDatePicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mStartDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_invalid_date_range)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                val start = mStartDatePicker!!.getCurrentDateTime()
                val end = mEndDatePicker!!.getCurrentDateTime()
                return start != null && end != null && start.time <= end.time
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        // attach a listener to open the date picker
        mStartDateEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mStartDatePicker!!.showDatePicker()
            }

        })
        mEndDateEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mEndDatePicker!!.showDatePicker()
            }

        })
        // add validator
        mStartDateEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_date_range_not_valid)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                val startDate = mStartDatePicker!!.getCurrentDateTime()
                val endDate = mEndDatePicker!!.getCurrentDateTime()
                return startDate!!.compareTo(endDate!!) <= 0
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var name: String? = null
        var icon: Icon? = null
        val calendar = Calendar.getInstance()
        var startDate = calendar.time
        var endDate = CalendarPeriods.getSameDayOfNextMonth(startDate)
        val note: String? = null
        // load default values if in edit mode
        if (savedInstanceState == null && getMode() == Mode.EDIT_ITEM) {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_EVENTS, getItemId())
            val projection = arrayOf(
                    Contract.Event.NAME,
                    Contract.Event.ICON,
                    Contract.Event.START_DATE,
                    Contract.Event.END_DATE,
                    Contract.Event.NOTE
            )
            val contentResolver = contentResolver
            val cursor = contentResolver.query(uri, projection, null, null, null)
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    name = cursor.getString(cursor.getColumnIndex(Contract.Event.NAME))
                    icon = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Event.ICON)))
                    startDate = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Event.START_DATE)))
                    endDate = DateUtils.getDateFromSQLDateString(cursor.getString(cursor.getColumnIndex(Contract.Event.END_DATE)))
                    mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Event.NOTE)))
                }
                cursor.close()
            }
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mNameEditText!!.setText(name)
        mIconPicker = IconPicker.createPicker(fragmentManager, TAG_ICON_PICKER, icon)
        mStartDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_START_DATE_PICKER, startDate)
        mEndDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_END_DATE_PICKER, endDate)
        // configure pickers
        mIconPicker!!.listenOn(mNameEditText)
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_event
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_event
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        return arrayOf(
                mNameEditText!!.getTextAsString(),
                mIconPicker!!.getCurrentIconWithoutLetters().toString(),
                mStartDatePicker!!.getCurrentDateTime().toString(),
                mEndDatePicker!!.getCurrentDateTime().toString(),
                mNoteEditText!!.getTextAsString()
        )
    }

    private fun validate(): Boolean {
        return mNameEditText!!.validate() && mStartDateEditText!!.validate() && mEndDateEditText!!.validate()
    }

    override fun onSaveChanges(mode: Mode?) {
        if (validate()) {
            val contentValues = ContentValues()
            contentValues.put(Contract.Event.NAME, mNameEditText!!.getTextAsString())
            contentValues.put(Contract.Event.ICON, mIconPicker!!.getCurrentIcon()!!.toString())
            contentValues.put(Contract.Event.START_DATE, DateUtils.getSQLDateString(mStartDatePicker!!.getCurrentDateTime()))
            contentValues.put(Contract.Event.END_DATE, DateUtils.getSQLDateString(mEndDatePicker!!.getCurrentDateTime()))
            contentValues.put(Contract.Event.NOTE, mNoteEditText!!.getTextAsString())
            val contentResolver = contentResolver
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    contentResolver.insert(DataContentProvider.CONTENT_EVENTS, contentValues)
                }
                Mode.EDIT_ITEM -> {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_EVENTS, getItemId())
                    contentResolver.update(uri, contentValues, null, null)
                }
            }
            setResult(Activity.RESULT_OK)
            finish()
        }
    }

    override fun onIconChanged(tag: String?, icon: Icon?) {
        IconLoader.loadInto(icon, mIconView)
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        when (tag) {
            TAG_START_DATE_PICKER -> {
                DateFormatter.applyDate(mStartDateEditText, date)
            }
            TAG_END_DATE_PICKER -> {
                DateFormatter.applyDate(mEndDateEditText, date)
            }
        }
    }
}
