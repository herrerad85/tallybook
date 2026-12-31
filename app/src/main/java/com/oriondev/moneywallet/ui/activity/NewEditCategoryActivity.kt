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

import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.RadioButton

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.NonEmptyTextValidator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.IconLoader

/**
 * Created by andrea on 02/03/18.
 */
class NewEditCategoryActivity : NewEditItemActivity(), IconPicker.Controller, CategoryPicker.Controller {

    companion object {

        const val TYPE = "NewEditCategoryActivity::Type"
        const val NAME = "NewEditCategoryActivity::Name"
        const val LOCK_TYPE = "NewEditCategoryActivity::LockType"
        const val RESULT_CATEGORY_ID = "NewEditCategoryActivity::Result::CategoryId"

        private const val TAG_ICON_PICKER = "NewEditCategoryActivity::Tag::IconPicker"
        private const val TAG_CURRENCY_PICKER = "NewEditCategoryActivity::Tag::CategoryPicker"

        private const val SS_SYSTEM_CATEGORY = "NewEditCategoryActivity::SavedState::IsSystemCategory"
    }

    private var mIconView: ImageView? = null
    private var mNameEditText: MaterialEditText? = null
    private var mParentCategoryEditText: MaterialEditText? = null
    private var mIncomeRadioButton: RadioButton? = null
    private var mExpenseRadioButton: RadioButton? = null
    private var mShowReportCheckBox: CheckBox? = null

    private var mIconPicker: IconPicker? = null
    private var mCategoryPicker: CategoryPicker? = null

    private var mCategoryRulesEditor: CategoryRulesEditor? = null

    private var mIsSystemCategory = false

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
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_category, parent, true)
        mParentCategoryEditText = view.findViewById(R.id.parent_category_edit_text)
        mIncomeRadioButton = view.findViewById(R.id.income_radio_button)
        mExpenseRadioButton = view.findViewById(R.id.expense_radio_button)
        mShowReportCheckBox = view.findViewById(R.id.show_report_check_box)
        // disable edit text capabilities when not needed
        mParentCategoryEditText!!.setTextViewMode(true)
        // attach a click listener to the picker views
        mParentCategoryEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mCategoryPicker!!.showParentPicker(getItemId(), getCurrentCategoryType())
            }

        })
        mParentCategoryEditText!!.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mCategoryPicker!!.setCategory(null)
                return false
            }

        })
        mIncomeRadioButton!!.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {

            override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
                if (mCategoryPicker!!.isSelected()) {
                    val category = mCategoryPicker!!.getCurrentCategory()
                    if ((isChecked && category!!.type != Contract.CategoryType.INCOME) || (!isChecked && category!!.type != Contract.CategoryType.EXPENSE)) {
                        mCategoryPicker!!.setCategory(null)
                    }
                }
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var icon: Icon? = null
        var category: Category? = null
        var type: Contract.CategoryType? = null
        if (savedInstanceState == null) {
            if (getMode() == Mode.EDIT_ITEM) {
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, getItemId())
                val projection = arrayOf(
                        Contract.Category.NAME,
                        Contract.Category.ICON,
                        Contract.Category.PARENT,
                        Contract.Category.PARENT_NAME,
                        Contract.Category.PARENT_ICON,
                        Contract.Category.PARENT_TYPE,
                        Contract.Category.TYPE,
                        Contract.Category.SHOW_REPORT
                )
                val cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        mNameEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Category.NAME)))
                        icon = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Category.ICON)))
                        if (!cursor.isNull(cursor.getColumnIndex(Contract.Category.PARENT))) {
                            category = Category(
                                    cursor.getLong(cursor.getColumnIndex(Contract.Category.PARENT)),
                                    cursor.getString(cursor.getColumnIndex(Contract.Category.PARENT_NAME)),
                                    IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Category.PARENT_ICON))),
                                    Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Category.PARENT_TYPE)))
                            )
                        }
                        type = Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Category.TYPE)))
                        mShowReportCheckBox!!.setChecked(cursor.getInt(cursor.getColumnIndex(Contract.Category.SHOW_REPORT)) == 1)
                        mIsSystemCategory = type == Contract.CategoryType.SYSTEM
                    }
                    cursor.close()
                }
            } else if (getMode() == Mode.NEW_ITEM) {
                val intent = intent
                type = intent.getSerializableExtra(TYPE) as Contract.CategoryType?
                if (type == null) {
                    type = Contract.CategoryType.INCOME
                }
                val name = intent.getStringExtra(NAME)
                if (name != null) {
                    mNameEditText!!.setText(name)
                    icon = ColorIcon(IconPicker.DEFAULT_BACKGROUND_COLOR, IconLoader.getColorIconString(name))
                }
            }
        } else {
            mIsSystemCategory = savedInstanceState.getBoolean(SS_SYSTEM_CATEGORY)
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mIconPicker = IconPicker.createPicker(fragmentManager, TAG_ICON_PICKER, icon)
        mCategoryPicker = CategoryPicker.createPicker(fragmentManager, TAG_CURRENCY_PICKER, category)
        setCurrentCategoryType(type)
        if (intent.getBooleanExtra(LOCK_TYPE, false)) {
            findViewById<View>(R.id.category_type).visibility = View.GONE
        }
        // configure pickers
        mIconPicker!!.listenOn(mNameEditText)
        if (getMode() == Mode.EDIT_ITEM && !mIsSystemCategory) {
            mCategoryRulesEditor = CategoryRulesEditor(this, findViewById(R.id.category_rules_layout), getItemId())
        }
    }

    override fun onResume() {
        super.onResume()
        mCategoryRulesEditor?.showRules()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (mCategoryRulesEditor?.onActivityResult(requestCode, resultCode, data) != true) {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_category
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_category
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        return arrayOf(
                mNameEditText!!.getTextAsString(),
                mIconPicker!!.getCurrentIconWithoutLetters().toString(),
                if (mCategoryPicker!!.isSelected()) mCategoryPicker!!.getCurrentCategory()!!.getId().toString() else null,
                getCurrentCategoryType().toString(),
                mShowReportCheckBox!!.isChecked.toString()
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SS_SYSTEM_CATEGORY, mIsSystemCategory)
    }

    private fun validate(mode: Mode?): Boolean {
        if (mNameEditText!!.validate()) {
            val category = mCategoryPicker!!.getCurrentCategory()
            if (category != null && mode == Mode.EDIT_ITEM) {
                // TODO check if the category is a parent that is going to be a child.
                // TODO this MUST NOT BE ALLOWED or we could generate a hierarchy.
            }
            return category == null || category.type == getCurrentCategoryType()
        }
        return false
    }

    private fun setCurrentCategoryType(type: Contract.CategoryType?) {
        if (mIsSystemCategory) {
            mParentCategoryEditText!!.visibility = View.GONE
            mIncomeRadioButton!!.visibility = View.GONE
            mExpenseRadioButton!!.visibility = View.GONE
        } else if (type != null) {
            when (type) {
                Contract.CategoryType.INCOME -> {
                    mIncomeRadioButton!!.isChecked = true
                }
                Contract.CategoryType.EXPENSE -> {
                    mExpenseRadioButton!!.isChecked = true
                }
                else -> {}
            }
        }
    }

    private fun getCurrentCategoryType(): Contract.CategoryType {
        if (mIncomeRadioButton!!.isChecked) {
            return Contract.CategoryType.INCOME
        } else {
            return Contract.CategoryType.EXPENSE
        }
    }

    override fun onSaveChanges(mode: Mode?) {
        if (validate(mode)) {
            val contentValues = ContentValues()
            contentValues.put(Contract.Category.NAME, mNameEditText!!.getTextAsString())
            contentValues.put(Contract.Category.ICON, mIconPicker!!.getCurrentIcon()!!.toString())
            if (!mIsSystemCategory) {
                contentValues.put(Contract.Category.PARENT, if (mCategoryPicker!!.isSelected()) mCategoryPicker!!.getCurrentCategory()!!.getId() else null)
                contentValues.put(Contract.Category.TYPE, getCurrentCategoryType().value)
            }
            contentValues.put(Contract.Category.SHOW_REPORT, mShowReportCheckBox!!.isChecked)
            val contentResolver = contentResolver
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    try {
                        val uri = contentResolver.insert(DataContentProvider.CONTENT_CATEGORIES, contentValues)
                        if (uri != null) {
                            val data = Intent()
                            data.putExtra(RESULT_CATEGORY_ID, ContentUris.parseId(uri))
                            setResult(RESULT_OK, data)
                        } else {
                            setResult(RESULT_OK)
                        }
                        finish()
                    } catch (e: SQLiteDataException) {
                        // this should never happen because the ui will handle it but a bug may still be here
                        var contentRes = 0
                        when (e.errorCode) {
                            Contract.ErrorCode.CATEGORY_HIERARCHY_NOT_SUPPORTED -> {
                                contentRes = R.string.message_error_insert_category_deep_hierarchy
                            }
                            Contract.ErrorCode.CATEGORY_NOT_CONSISTENT -> {
                                contentRes = R.string.message_error_insert_category_not_consistent
                            }
                        }
                        if (contentRes != 0) {
                            ThemedDialog.buildMaterialDialog(this)
                                    .setTitle(R.string.title_error)
                                    .setMessage(contentRes)
                                    .setPositiveButton(android.R.string.ok, null)
                                    .show()
                        }
                    }
                }
                Mode.EDIT_ITEM -> {
                    try {
                        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, getItemId())
                        contentResolver.update(uri, contentValues, null, null)
                        setResult(RESULT_OK)
                        finish()
                    } catch (e: SQLiteDataException) {
                        var contentRes = 0
                        when (e.errorCode) {
                            Contract.ErrorCode.CATEGORY_HIERARCHY_NOT_SUPPORTED -> {
                                contentRes = R.string.message_error_update_category_deep_hierarchy
                            }
                            Contract.ErrorCode.CATEGORY_NOT_CONSISTENT -> {
                                contentRes = R.string.message_error_update_category_not_consistent
                            }
                            Contract.ErrorCode.CATEGORY_IN_USE -> {
                                contentRes = R.string.message_error_update_category_type_in_split
                            }
                        }
                        if (contentRes != 0) {
                            ThemedDialog.buildMaterialDialog(this)
                                    .setTitle(R.string.title_error)
                                    .setMessage(contentRes)
                                    .setPositiveButton(android.R.string.ok, null)
                                    .show()
                        }
                    }
                }
            }
        }
    }

    override fun onIconChanged(tag: String?, icon: Icon?) {
        IconLoader.loadInto(icon, mIconView)
    }

    override fun onCategoryChanged(tag: String?, category: Category?) {
        if (category != null) {
            mParentCategoryEditText!!.setText(category.name)
            if (category.type != getCurrentCategoryType()) {
                setCurrentCategoryType(category.type)
            }
        } else {
            mParentCategoryEditText!!.setText(null)
        }
    }
}
