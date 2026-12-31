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
import android.content.ContentResolver
import android.content.ContentUris
import android.os.Bundle
import android.view.View

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemSnackbar
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

internal object CategoryRuleDialogs {

    fun offerRule(activity: Activity, anchor: View, ruleId: Long) {
        val contentResolver = activity.applicationContext.contentResolver
        val extras = Bundle()
        extras.putLong(DataContentProvider.KEY_RULE_ID, ruleId)
        val result = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_COUNT_CATEGORY_RULE, null, extras)
        val transactions = if (result != null) result.getLong(DataContentProvider.KEY_TRANSACTIONS).toInt() else 0
        if (transactions > 0) {
            ThemedDialog.buildMaterialDialog(activity)
                    .setMessage(activity.resources.getQuantityString(R.plurals.message_apply_category_rule, transactions, transactions))
                    .setPositiveButton(R.string.action_apply) { _, _ ->
                        applyRule(activity, anchor, contentResolver, extras)
                    }
                    .setNegativeButton(R.string.action_not_now, null)
                    .show()
        }
    }

    private fun applyRule(activity: Activity, anchor: View, contentResolver: ContentResolver, extras: Bundle) {
        val record = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_APPLY_CATEGORY_RULE, null, extras)
        val transactions = if (record != null) record.getLong(DataContentProvider.KEY_TRANSACTIONS).toInt() else 0
        if (transactions > 0) {
            val message = activity.resources.getQuantityString(R.plurals.snackbar_message_category_rule_applied, transactions, transactions)
            DeletedItemSnackbar.show(anchor, message) {
                restoreTransactions(activity, contentResolver, record)
            }
        }
    }

    private fun restoreTransactions(activity: Activity, contentResolver: ContentResolver, record: Bundle?) {
        val result = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_RESTORE_CATEGORY_RULE, null, record)
        if (result == null || !result.getBoolean(DataContentProvider.KEY_RESTORED)) {
            ThemedDialog.buildMaterialDialog(activity)
                    .setTitle(R.string.title_error)
                    .setMessage(R.string.message_error_restore_category_rule)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
        }
    }

    fun confirmDelete(activity: Activity, ruleId: Long, pattern: String?, onDeleted: () -> Unit = {}) {
        ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.title_warning)
                .setMessage(activity.getString(R.string.message_delete_category_rule, pattern))
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORY_RULES, ruleId)
                    activity.contentResolver.delete(uri, null, null)
                    onDeleted()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }
}
