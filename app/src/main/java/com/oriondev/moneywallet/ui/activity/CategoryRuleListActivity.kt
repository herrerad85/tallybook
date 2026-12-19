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
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.os.Bundle
import android.view.MenuItem
import android.view.View

import androidx.annotation.MenuRes
import androidx.annotation.StringRes
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.recyclerview.widget.LinearLayoutManager

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.base.SinglePanelSimpleListActivity
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.CategoryRuleCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemSnackbar
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.Utils

/**
 * The rules that file a transaction under a category from what its description holds. A tap opens
 * a rule, a long press offers to delete it, and the button adds one.
 */
class CategoryRuleListActivity : SinglePanelSimpleListActivity(), CategoryRuleCursorAdapter.ActionListener {

    companion object {

        private const val REQUEST_CATEGORY_RULE = 376
    }

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView) {
        recyclerView.setLayoutManager(LinearLayoutManager(this))
        recyclerView.setEmptyText(R.string.message_no_category_rule_found)
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        return CategoryRuleCursorAdapter(this)
    }

    @StringRes
    override fun getActivityTitleRes(): Int {
        return R.string.title_activity_category_rule_list
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_sort_items
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_sort_items) {
            startActivity(Intent(this, CategoryRuleSortActivity::class.java))
        }
        return false
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return true
    }

    override fun onFloatingActionButtonClick() {
        val intent = Intent(this, NewEditCategoryRuleActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        startActivityForResult(intent, REQUEST_CATEGORY_RULE)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val uri = DataContentProvider.CONTENT_CATEGORY_RULES
        val projection = arrayOf(
                Contract.CategoryRule.ID,
                Contract.CategoryRule.PATTERN,
                Contract.CategoryRule.CATEGORY_NAME
        )
        // the order the rules are matched in, so the list reads the way the lookup does
        val sortBy = Contract.CategoryRule.INDEX + " ASC, " + Contract.CategoryRule.ID + " ASC"
        return CursorLoader(this, uri, projection, null, null, sortBy)
    }

    override fun onCategoryRuleClick(id: Long) {
        val intent = Intent(this, NewEditCategoryRuleActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, id)
        startActivityForResult(intent, REQUEST_CATEGORY_RULE)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_CATEGORY_RULE) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID)) {
                offerCategoryRule(data.getLongExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, 0L))
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    private fun offerCategoryRule(ruleId: Long) {
        val contentResolver = applicationContext.contentResolver
        val extras = Bundle()
        extras.putLong(DataContentProvider.KEY_RULE_ID, ruleId)
        val result = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_COUNT_CATEGORY_RULE, null, extras)
        val transactions = if (result != null) result.getLong(DataContentProvider.KEY_TRANSACTIONS).toInt() else 0
        if (transactions > 0) {
            ThemedDialog.buildMaterialDialog(this)
                    .setMessage(resources.getQuantityString(R.plurals.message_apply_category_rule, transactions, transactions))
                    .setPositiveButton(R.string.action_apply, object : DialogInterface.OnClickListener {

                        override fun onClick(dialog: DialogInterface?, which: Int) {
                            applyCategoryRule(contentResolver, extras)
                        }

                    })
                    .setNegativeButton(R.string.action_not_now, null)
                    .show()
        }
    }

    private fun applyCategoryRule(contentResolver: ContentResolver, extras: Bundle) {
        val record = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_APPLY_CATEGORY_RULE, null, extras)
        val transactions = if (record != null) record.getLong(DataContentProvider.KEY_TRANSACTIONS).toInt() else 0
        if (transactions > 0) {
            val anchor: View? = Utils.findViewGroupByIds(this,
                    R.id.primary_panel_container_frame_layout,
                    R.id.primary_panel_container_card_view
            )
            val message = resources.getQuantityString(R.plurals.snackbar_message_category_rule_applied, transactions, transactions)
            DeletedItemSnackbar.show(anchor!!, message, object : Runnable {

                override fun run() {
                    restoreCategoryRule(contentResolver, record)
                }

            })
        }
    }

    private fun restoreCategoryRule(contentResolver: ContentResolver, record: Bundle?) {
        val result = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_RESTORE_CATEGORY_RULE, null, record)
        if (result == null || !result.getBoolean(DataContentProvider.KEY_RESTORED)) {
            ThemedDialog.buildMaterialDialog(this)
                    .setTitle(R.string.title_error)
                    .setMessage(R.string.message_error_restore_category_rule)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
        }
    }

    override fun onCategoryRuleLongClick(id: Long, pattern: String?) {
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.title_warning)
                .setMessage(getString(R.string.message_delete_category_rule, pattern))
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORY_RULES, id)
                        contentResolver.delete(uri, null, null)
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }
}
