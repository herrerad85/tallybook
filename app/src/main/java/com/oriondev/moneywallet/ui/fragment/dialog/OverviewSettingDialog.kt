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
import android.content.ContentUris
import android.content.Context
import android.content.DialogInterface
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import android.view.View
import android.widget.AdapterView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.OverviewSetting
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.ui.view.theme.ThemedSpinner
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.IconLoader

import java.util.Date

/**
 * Created by andrea on 17/08/18.
 */
class OverviewSettingDialog : DialogFragment(), DateTimePicker.Controller, CategoryPicker.Controller {

    companion object {

        private const val TAG_START_DATE_PICKER = "OverviewSettingDialog::Tag::StartDatePicker"
        private const val TAG_END_DATE_PICKER = "OverviewSettingDialog::Tag::EndDatePicker"
        private const val TAG_CATEGORY_PICKER = "OverviewSettingDialog::Tag::CategoryPicker"

        private const val SS_OVERVIEW_SETTING = "OverviewSettingDialog::SavedState::OverviewSetting"

        @JvmStatic
        fun newInstance(): OverviewSettingDialog {
            return OverviewSettingDialog()
        }
    }

    private var mCallback: Callback? = null

    private var mOverviewSetting: OverviewSetting? = null

    private var mStartDateSpinner: MaterialEditText? = null
    private var mEndDateSpinner: MaterialEditText? = null
    private var mGroupTypeSpinner: ThemedSpinner? = null
    private var mOverviewTypeSpinner: ThemedSpinner? = null
    private var mCashFlowSpinner: ThemedSpinner? = null
    private var mCategorySpinner: MaterialEditText? = null

    private var mStartDatePicker: DateTimePicker? = null
    private var mEndDatePicker: DateTimePicker? = null
    private var mCategoryPicker: CategoryPicker? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        if (savedInstanceState != null) {
            mOverviewSetting = savedInstanceState.getParcelable(SS_OVERVIEW_SETTING)
        }
        // create sub-pickers
        val fragmentManager: FragmentManager = childFragmentManager
        mStartDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_START_DATE_PICKER, mOverviewSetting!!.getStartDate())
        mEndDatePicker = DateTimePicker.createPicker(fragmentManager, TAG_END_DATE_PICKER, mOverviewSetting!!.getEndDate())
        mCategoryPicker = CategoryPicker.createPicker(fragmentManager, TAG_CATEGORY_PICKER, getFirstAvailableCategory(activity))
        // create the dialog
        val view: View = ThemedDialog.inflateScrollableView(activity, R.layout.dialog_overview_setting_picker)
        val dialog: AlertDialog = ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.dialog_overview_setting_title)
                .setView(view)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        mOverviewSetting = getCurrentOverviewSetting()
                        if (mCallback != null) {
                            mCallback!!.onOverviewSettingChanged(mOverviewSetting)
                        }
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        // obtain the references of all the spinners
        mStartDateSpinner = view.findViewById(R.id.start_date_spinner)
        mEndDateSpinner = view.findViewById(R.id.end_date_spinner)
        mGroupTypeSpinner = view.findViewById(R.id.group_type_spinner)
        mOverviewTypeSpinner = view.findViewById(R.id.overview_type_spinner)
        mCashFlowSpinner = view.findViewById(R.id.cash_flow_spinner)
        mCategorySpinner = view.findViewById(R.id.category_spinner)
        // these three rows open a picker instead of a dropdown, so they must not take focus or
        // raise the keyboard the way an editable field would
        mStartDateSpinner!!.setTextViewMode(true)
        mEndDateSpinner!!.setTextViewMode(true)
        mCategorySpinner!!.setTextViewMode(true)
        // setup the standard spinners
        mGroupTypeSpinner!!.adapter = ThemedSpinner.Adapter(activity,
                getString(R.string.spinner_item_group_type_daily),
                getString(R.string.spinner_item_group_type_weekly),
                getString(R.string.spinner_item_group_type_monthly),
                getString(R.string.spinner_item_group_type_yearly)
        )
        mOverviewTypeSpinner!!.adapter = ThemedSpinner.Adapter(activity,
                getString(R.string.spinner_item_type_cash_flow),
                getString(R.string.spinner_item_type_category)
        )
        mCashFlowSpinner!!.adapter = ThemedSpinner.Adapter(activity,
                getString(R.string.spinner_item_cash_flow_incomes),
                getString(R.string.spinner_item_cash_flow_expenses),
                getString(R.string.spinner_item_cash_flow_net_incomes)
        )
        // now we can attach the listeners to all the spinners
        mStartDateSpinner!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mStartDatePicker!!.showDatePicker()
            }

        })
        mEndDateSpinner!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mEndDatePicker!!.showDatePicker()
            }

        })
        mOverviewTypeSpinner!!.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {

            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                mCashFlowSpinner!!.visibility = if (position == 0) View.VISIBLE else View.GONE
                mCategorySpinner!!.visibility = if (position == 1) View.VISIBLE else View.GONE
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                // only reached when the adapter empties, which it never does here
            }

        }
        mCategorySpinner!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mCategoryPicker!!.showPicker(true, true)
            }

        })
        // now use the current data to update all the views
        when (mOverviewSetting!!.getGroupType()!!) {
            Group.DAILY ->
                mGroupTypeSpinner!!.setSelection(0)
            Group.WEEKLY ->
                mGroupTypeSpinner!!.setSelection(1)
            Group.MONTHLY ->
                mGroupTypeSpinner!!.setSelection(2)
            Group.YEARLY ->
                mGroupTypeSpinner!!.setSelection(3)
        }
        when (mOverviewSetting!!.getType()!!) {
            OverviewSetting.Type.CASH_FLOW -> {
                mOverviewTypeSpinner!!.setSelection(0)
                mCashFlowSpinner!!.visibility = View.VISIBLE
                mCategorySpinner!!.visibility = View.GONE
            }
            OverviewSetting.Type.CATEGORY -> {
                mOverviewTypeSpinner!!.setSelection(1)
                mCashFlowSpinner!!.visibility = View.GONE
                mCategorySpinner!!.visibility = View.VISIBLE
            }
        }
        when (mOverviewSetting!!.getCashFlow()!!) {
            OverviewSetting.CashFlow.INCOMES ->
                mCashFlowSpinner!!.setSelection(0)
            OverviewSetting.CashFlow.EXPENSES ->
                mCashFlowSpinner!!.setSelection(1)
            OverviewSetting.CashFlow.NET_INCOMES ->
                mCashFlowSpinner!!.setSelection(2)
        }
        return dialog
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(SS_OVERVIEW_SETTING, getCurrentOverviewSetting())
    }

    private fun getCurrentOverviewSetting(): OverviewSetting {
        val startDate: Date? = mStartDatePicker!!.getCurrentDateTime()
        val endDate: Date? = mEndDatePicker!!.getCurrentDateTime()
        var groupType: Group? = null
        when (mGroupTypeSpinner!!.selectedItemPosition) {
            0 ->
                groupType = Group.DAILY
            1 ->
                groupType = Group.WEEKLY
            2 ->
                groupType = Group.MONTHLY
            3 ->
                groupType = Group.YEARLY
        }
        if (mOverviewTypeSpinner!!.selectedItemPosition == 0) {
            var cashFlow: OverviewSetting.CashFlow? = null
            when (mCashFlowSpinner!!.selectedItemPosition) {
                0 ->
                    cashFlow = OverviewSetting.CashFlow.INCOMES
                1 ->
                    cashFlow = OverviewSetting.CashFlow.EXPENSES
                2 ->
                    cashFlow = OverviewSetting.CashFlow.NET_INCOMES
            }
            return OverviewSetting(startDate, endDate, groupType, cashFlow)
        } else {
            val category: Category? = mCategoryPicker!!.getCurrentCategory()
            return OverviewSetting(startDate, endDate, groupType, if (category != null) category.getId() else 0L)
        }
    }

    private fun getFirstAvailableCategory(context: Context): Category? {
        // this piece of code is executed on main thread during the onCreate phase
        // and cannot be executed in background due to initialization dependencies.
        var uri: Uri = DataContentProvider.CONTENT_CATEGORIES
        val projection = arrayOf(
                Contract.Category.ID,
                Contract.Category.NAME,
                Contract.Category.ICON,
                Contract.Category.TYPE
        )
        var selection: String? = null
        var selectionArgs: Array<String>? = null
        if (mOverviewSetting!!.getType() == OverviewSetting.Type.CATEGORY) {
            uri = ContentUris.withAppendedId(uri, mOverviewSetting!!.getCategoryId())
        } else {
            selection = Contract.Category.TYPE + " != ?"
            selectionArgs = arrayOf(Contract.CategoryType.SYSTEM.value.toString())
        }
        var category: Category? = null
        val cursor: Cursor? = context.contentResolver.query(uri, projection, selection, selectionArgs, null)
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                category = Category(
                        cursor.getLong(cursor.getColumnIndex(Contract.Category.ID)),
                        cursor.getString(cursor.getColumnIndex(Contract.Category.NAME)),
                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Category.ICON))),
                        Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Category.TYPE)))
                )
            }
            cursor.close()
        }
        return category
    }

    fun setCallback(callback: Callback?) {
        mCallback = callback
    }

    fun showPicker(fragmentManager: FragmentManager, tag: String?, overviewSetting: OverviewSetting?) {
        mOverviewSetting = overviewSetting
        show(fragmentManager, tag)
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        when (tag!!) {
            TAG_START_DATE_PICKER ->
                mStartDateSpinner!!.setText(getString(R.string.spinner_item_start_date, DateFormatter.getFormattedDate(date)))
            TAG_END_DATE_PICKER ->
                mEndDateSpinner!!.setText(getString(R.string.spinner_item_end_date, DateFormatter.getFormattedDate(date)))
        }
    }

    override fun onCategoryChanged(tag: String?, category: Category?) {
        if (category != null) {
            mCategorySpinner!!.setText(category.name)
        }
    }

    interface Callback {

        fun onOverviewSettingChanged(overviewSetting: OverviewSetting?)
    }
}
