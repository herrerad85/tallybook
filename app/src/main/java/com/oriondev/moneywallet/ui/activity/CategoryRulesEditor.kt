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

package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.view.text.MaterialEditText

/**
 * The rules of one stored category, listed on its edit screen. Every change is saved when it is
 * made and does not wait for the category to be saved.
 */
internal class CategoryRulesEditor(private val mActivity: Activity, private val mRulesLayout: View,
                                   private val mCategoryId: Long) {

    companion object {

        private const val REQUEST_CATEGORY_RULE = 376
    }

    private val mRuleListLayout: ViewGroup = mRulesLayout.findViewById(R.id.category_rule_list_layout)

    init {
        val addEditText = mRulesLayout.findViewById<MaterialEditText>(R.id.add_category_rule_edit_text)
        addEditText.setTextViewMode(true)
        addEditText.setOnClickListener { addRule() }
        mRulesLayout.visibility = View.VISIBLE
    }

    fun showRules() {
        mRuleListLayout.removeAllViews()
        val projection = arrayOf(Contract.CategoryRule.ID, Contract.CategoryRule.PATTERN)
        val sortBy = Contract.CategoryRule.INDEX + " ASC, " + Contract.CategoryRule.ID + " ASC"
        mActivity.contentResolver.query(DataContentProvider.CONTENT_CATEGORY_RULES, projection,
                Contract.CategoryRule.CATEGORY_ID + " = ?", arrayOf(mCategoryId.toString()), sortBy)?.use { cursor ->
            while (cursor.moveToNext()) {
                addRow(cursor.getLong(0), cursor.getString(1))
            }
        }
    }

    private fun addRow(ruleId: Long, pattern: String) {
        val view = mActivity.layoutInflater.inflate(R.layout.layout_category_rule, mRuleListLayout, false)
        val patternEditText = view.findViewById<MaterialEditText>(R.id.rule_pattern_edit_text)
        patternEditText.setTextViewMode(true)
        patternEditText.setText(pattern)
        patternEditText.setOnClickListener { editRule(ruleId) }
        val removeView = view.findViewById<View>(R.id.remove_rule_image_view)
        removeView.contentDescription = mActivity.getString(R.string.description_remove_category_rule, pattern)
        removeView.setOnClickListener {
            CategoryRuleDialogs.confirmDelete(mActivity, ruleId, pattern) { showRules() }
        }
        mRuleListLayout.addView(view)
    }

    private fun addRule() {
        val intent = Intent(mActivity, NewEditCategoryRuleActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        intent.putExtra(NewEditCategoryRuleActivity.CATEGORY_ID, mCategoryId)
        mActivity.startActivityForResult(intent, REQUEST_CATEGORY_RULE)
    }

    private fun editRule(ruleId: Long) {
        val intent = Intent(mActivity, NewEditCategoryRuleActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, ruleId)
        mActivity.startActivityForResult(intent, REQUEST_CATEGORY_RULE)
    }

    /**
     * @return whether the result was one of this list's own.
     */
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_CATEGORY_RULE) {
            return false
        }
        if (resultCode == Activity.RESULT_OK && data != null && data.hasExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID)) {
            CategoryRuleDialogs.offerRule(mActivity, mRulesLayout,
                    data.getLongExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, 0L))
        }
        return true
    }
}
