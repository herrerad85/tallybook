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
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentManager
import androidx.viewpager.widget.PagerAdapter
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText

import com.google.android.material.checkbox.MaterialCheckBox
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.base.SinglePanelViewPagerActivity
import com.oriondev.moneywallet.ui.adapter.pager.CategoryViewPagerAdapter
import com.oriondev.moneywallet.ui.fragment.primary.CategoryListFragment
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.Util
import com.oriondev.moneywallet.utils.IconLoader

/**
 * Created by andre on 17/03/2018.
 */
class CategoryPickerActivity : SinglePanelViewPagerActivity(), CategoryListFragment.Controller {

    companion object {

        const val SHOW_SUB_CATEGORIES = "CategoryPickerActivity::Argument::ShowSubCategories"
        const val SHOW_SYSTEM_CATEGORIES = "CategoryPickerActivity::Argument::ShowSystemCategories"
        const val RESULT_CATEGORY = "CategoryPickerActivity::Result::Category"
        const val ONLY_TYPE = "CategoryPickerActivity::Argument::OnlyType"
        const val RULE_DESCRIPTION = "CategoryPickerActivity::Argument::RuleDescription"
        const val RESULT_RULE_PATTERN = "CategoryPickerActivity::Result::RulePattern"

        private const val SS_QUERY = "CategoryPickerActivity::SavedState::Query"

        private const val REQUEST_NEW_CATEGORY = 375
    }

    private var mQuery: String = ""

    private var mRuleCheckBox: MaterialCheckBox? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // The fragments pull the query when they build their adapters, so a restored query has
        // to be in the field already by then.
        if (savedInstanceState != null) {
            mQuery = savedInstanceState.getString(SS_QUERY, "")
        }
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SS_QUERY, mQuery)
    }

    override fun onToolbarReady(toolbar: Toolbar?) {
        toolbar!!.setTitle(null)
        val view = layoutInflater.inflate(R.layout.layout_toolbar_search_view, toolbar, true)
        val searchEditText = view.findViewById<EditText>(R.id.search_edit_text)
        searchEditText.setText(mQuery)
        searchEditText.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {

            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s!!.toString()
                // The view state restore after a rotation sets the same text again and would
                // filter for nothing.
                if (query != mQuery) {
                    mQuery = query
                    for (fragment in supportFragmentManager.fragments) {
                        if (fragment is CategoryListFragment) {
                            fragment.setQuery(mQuery)
                        }
                    }
                }
            }

            override fun afterTextChanged(s: Editable?) {

            }

        })
    }

    override fun getCategoryQuery(): String {
        return mQuery
    }

    override fun onCreatePagerAdapter(fragmentManager: FragmentManager): PagerAdapter {
        var showSubCategories = true
        var showSystemCategories = false
        val intent = intent
        if (intent != null) {
            showSubCategories = intent.getBooleanExtra(SHOW_SUB_CATEGORIES, true)
            showSystemCategories = intent.getBooleanExtra(SHOW_SYSTEM_CATEGORIES, false)
        }
        return CategoryViewPagerAdapter(fragmentManager, this, showSubCategories, showSystemCategories, getOnlyType())
    }

    private fun getOnlyType(): Contract.CategoryType? {
        val intent = intent
        return if (intent != null) intent.getSerializableExtra(ONLY_TYPE) as Contract.CategoryType? else null
    }

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        super.onCreateHeaderView(inflater, parent, savedInstanceState)
        val pattern = getRulePattern()
        if (pattern != null) {
            inflater!!.inflate(R.layout.layout_category_picker_rule, parent, true)
            mRuleCheckBox = parent!!.findViewById(R.id.rule_check_box)
            mRuleCheckBox!!.text = getString(R.string.hint_category_rule_from_description, pattern)
        }
    }

    private fun getRulePattern(): String? {
        val intent = intent
        val description = if (intent != null) intent.getStringExtra(RULE_DESCRIPTION) else null
        if (description == null || description.trim { it <= ' ' }.length < 3) {
            return null
        }
        return description.trim { it <= ' ' }
    }

    override fun onThemeSetup(theme: ITheme) {
        super.onThemeSetup(theme)
        if (mRuleCheckBox != null) {
            val background = theme.colorPrimaryBackground
            val text = theme.getBestTextColor(background)
            val checked = Util.visibleOr(theme.colorAccent, background, text)
            mRuleCheckBox!!.setTextColor(text)
            mRuleCheckBox!!.buttonTintList = ColorStateList(arrayOf(
                    intArrayOf(android.R.attr.state_checked),
                    intArrayOf(-android.R.attr.state_checked)
            ), intArrayOf(checked, text))
            mRuleCheckBox!!.buttonIconTintList = ColorStateList.valueOf(background)
        }
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        super.onCreatePanelView(inflater, parent, savedInstanceState)
        if (savedInstanceState == null && getOnlyType() == null) {
            setViewPagerPosition(1)
        }
    }

    override fun getActivityTitleRes(): Int {
        return R.string.title_activity_category_picker
    }

    override fun onFloatingActionButtonClick() {
        val intent = Intent(this, NewEditCategoryActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        val name = mQuery.trim { it <= ' ' }
        if (!name.isEmpty()) {
            intent.putExtra(NewEditCategoryActivity.NAME, name)
        }
        if (getOnlyType() != null) {
            intent.putExtra(NewEditCategoryActivity.TYPE, getOnlyType())
            intent.putExtra(NewEditCategoryActivity.LOCK_TYPE, true)
            startActivityForResult(intent, REQUEST_NEW_CATEGORY)
            return
        }
        when (getViewPagerPosition()) {
            0, 2 -> intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.INCOME)
            1 -> intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.EXPENSE)
        }
        startActivityForResult(intent, REQUEST_NEW_CATEGORY)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_NEW_CATEGORY) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID)) {
                pickCategory(data.getLongExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID, 0L), getOnlyType())
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onCategoryClick(id: Long) {
        pickCategory(id, null)
    }

    private fun pickCategory(id: Long, type: Contract.CategoryType?) {
        val contentResolver = contentResolver
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, id)
        val projection = arrayOf(
                Contract.Category.ID,
                Contract.Category.NAME,
                Contract.Category.ICON,
                Contract.Category.TYPE
        )
        val cursor = contentResolver.query(uri, projection, null, null, null)
        if (cursor != null) {
            val intent = Intent()
            var category: Category? = null
            if (cursor.moveToFirst()) {
                category = Category(
                        cursor.getLong(cursor.getColumnIndex(Contract.Category.ID)),
                        cursor.getString(cursor.getColumnIndex(Contract.Category.NAME)),
                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Category.ICON))),
                        Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Category.TYPE)))
                )
            }
            cursor.close()
            if (type != null && (category == null || category.type != type)) {
                return
            }
            intent.putExtra(RESULT_CATEGORY, category)
            if (category != null && mRuleCheckBox != null && mRuleCheckBox!!.isChecked) {
                intent.putExtra(RESULT_RULE_PATTERN, getRulePattern())
            }
            setResult(RESULT_OK, intent)
            finish()
        }
    }
}
