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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.NonEmptyTextValidator
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.utils.IconLoader

/**
 * One rule, a snippet to look for in a transaction description and the category a transaction
 * holding it is filed under.
 */
class NewEditCategoryRuleActivity : NewEditItemActivity(), CategoryPicker.Controller {

    companion object {

        const val CATEGORY_ID = "NewEditCategoryRuleActivity::CategoryId"
        const val RESULT_RULE_ID = "NewEditCategoryRuleActivity::Result::RuleId"

        private const val TAG_CATEGORY_PICKER = "NewEditCategoryRuleActivity::Tag::CategoryPicker"

        /**
         * The category a stored rule names, read in full so the picker opens on it.
         *
         * @param contentResolver resolver to read through.
         * @param categoryId id the rule holds.
         * @return the category, or null when it is no longer there.
         */
        private fun readCategory(contentResolver: ContentResolver, categoryId: Long): Category? {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, categoryId)
            val projection = arrayOf(
                    Contract.Category.ID,
                    Contract.Category.NAME,
                    Contract.Category.ICON,
                    Contract.Category.TYPE,
                    Contract.Category.TAG
            )
            val cursor = contentResolver.query(uri, projection, null, null, null)
            var category: Category? = null
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    category = Category(
                            cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Category.ID)),
                            cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.NAME)),
                            IconLoader.parse(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.ICON))),
                            Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Category.TYPE))),
                            cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.TAG))
                    )
                }
                cursor.close()
            }
            return category
        }

        private fun placeRule(contentResolver: ContentResolver, contentValues: ContentValues): Long? {
            val pattern = contentValues.getAsString(Contract.CategoryRule.PATTERN)
            val categoryId = contentValues.getAsLong(Contract.CategoryRule.CATEGORY_ID)
            val extras = Bundle()
            extras.putString(DataContentProvider.KEY_PATTERN, pattern)
            extras.putLong(DataContentProvider.KEY_CATEGORY_ID, categoryId)
            contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_PLACE_CATEGORY_RULE, null, extras)
            val selection = "lower(" + Contract.CategoryRule.PATTERN + ") = lower(?) AND " +
                    Contract.CategoryRule.CATEGORY_ID + " = ?"
            val sortBy = Contract.CategoryRule.INDEX + " ASC, " + Contract.CategoryRule.ID + " ASC"
            return contentResolver.query(DataContentProvider.CONTENT_CATEGORY_RULES, arrayOf(Contract.CategoryRule.ID),
                    selection, arrayOf(pattern, categoryId.toString()), sortBy)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }
    }

    private var mPatternEditText: MaterialEditText? = null
    private var mCategoryEditText: MaterialEditText? = null

    private var mCategoryPicker: CategoryPicker? = null

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_category_rule, parent, true)
        mPatternEditText = view.findViewById(R.id.pattern_edit_text)
        mPatternEditText!!.addValidator(NonEmptyTextValidator(this, R.string.error_input_pattern_not_valid))
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_category_rule, parent, true)
        mCategoryEditText = view.findViewById(R.id.category_edit_text)
        mCategoryEditText!!.setTextViewMode(true)
        mCategoryEditText!!.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_category)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mCategoryPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mCategoryEditText!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mCategoryPicker!!.showPicker()
            }

        })
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var category: Category? = null
        if (savedInstanceState == null && getMode() == Mode.EDIT_ITEM) {
            val contentResolver = contentResolver
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORY_RULES, getItemId())
            val projection = arrayOf(
                    Contract.CategoryRule.PATTERN,
                    Contract.CategoryRule.CATEGORY_ID
            )
            val cursor = contentResolver.query(uri, projection, null, null, null)
            if (cursor != null) {
                if (cursor.moveToFirst()) {
                    mPatternEditText!!.setText(cursor.getString(cursor.getColumnIndexOrThrow(Contract.CategoryRule.PATTERN)))
                    category = readCategory(contentResolver,
                            cursor.getLong(cursor.getColumnIndexOrThrow(Contract.CategoryRule.CATEGORY_ID)))
                }
                cursor.close()
            }
        } else if (savedInstanceState == null && intent.hasExtra(CATEGORY_ID)) {
            category = readCategory(contentResolver, intent.getLongExtra(CATEGORY_ID, 0L))
        }
        val fragmentManager = supportFragmentManager
        mCategoryPicker = CategoryPicker.createPicker(fragmentManager, TAG_CATEGORY_PICKER, category)
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_category_rule
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_category_rule
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        return arrayOf(
                mPatternEditText!!.getTextAsString(),
                if (mCategoryPicker!!.isSelected()) mCategoryPicker!!.getCurrentCategory()!!.getId().toString() else null
        )
    }

    override fun onSaveChanges(mode: Mode?) {
        if (mPatternEditText!!.validate() && mCategoryEditText!!.validate()) {
            val contentResolver = contentResolver
            val contentValues = ContentValues()
            contentValues.put(Contract.CategoryRule.PATTERN, mPatternEditText!!.getTextAsString().trim { it <= ' ' })
            contentValues.put(Contract.CategoryRule.CATEGORY_ID, mCategoryPicker!!.getCurrentCategory()!!.getId())
            var data: Intent? = null
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    val placedId = if (intent.hasExtra(CATEGORY_ID)) placeRule(contentResolver, contentValues) else null
                    // no index is named, so the insert appends the rule after the ones stored
                    val ruleId = placedId ?: contentResolver.insert(DataContentProvider.CONTENT_CATEGORY_RULES, contentValues)
                            ?.let { ContentUris.parseId(it) }
                    if (ruleId != null) {
                        data = Intent()
                        data.putExtra(RESULT_RULE_ID, ruleId)
                    }
                }
                Mode.EDIT_ITEM -> {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORY_RULES, getItemId())
                    contentResolver.update(uri, contentValues, null, null)
                    data = Intent()
                    data.putExtra(RESULT_RULE_ID, getItemId())
                }
            }
            setResult(RESULT_OK, data)
            finish()
        }
    }

    override fun onCategoryChanged(tag: String?, category: Category?) {
        mCategoryEditText!!.setText(if (category != null) category.name else null)
    }
}
