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

package com.oriondev.moneywallet.ui.activity;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.MenuRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.loader.content.CursorLoader;
import androidx.loader.content.Loader;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.oriondev.moneywallet.R;
import com.oriondev.moneywallet.storage.database.Contract;
import com.oriondev.moneywallet.storage.database.DataContentProvider;
import com.oriondev.moneywallet.ui.activity.base.SinglePanelSimpleListActivity;
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter;
import com.oriondev.moneywallet.ui.adapter.recycler.CategoryRuleCursorAdapter;
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemSnackbar;
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView;
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog;
import com.oriondev.moneywallet.utils.Utils;

/**
 * The rules that file a transaction under a category from what its description holds. A tap opens
 * a rule, a long press offers to delete it, and the button adds one.
 */
public class CategoryRuleListActivity extends SinglePanelSimpleListActivity implements CategoryRuleCursorAdapter.ActionListener {

    private static final int REQUEST_CATEGORY_RULE = 376;

    @Override
    protected void onPrepareRecyclerView(AdvancedRecyclerView recyclerView) {
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setEmptyText(R.string.message_no_category_rule_found);
    }

    @Override
    protected AbstractCursorAdapter onCreateAdapter() {
        return new CategoryRuleCursorAdapter(this);
    }

    @Override
    @StringRes
    protected int getActivityTitleRes() {
        return R.string.title_activity_category_rule_list;
    }

    @MenuRes
    @Override
    protected int onInflateMenu() {
        return R.menu.menu_sort_items;
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.action_sort_items) {
            startActivity(new Intent(this, CategoryRuleSortActivity.class));
        }
        return false;
    }

    @Override
    protected boolean isFloatingActionButtonEnabled() {
        return true;
    }

    @Override
    protected void onFloatingActionButtonClick() {
        Intent intent = new Intent(this, NewEditCategoryRuleActivity.class);
        intent.putExtra(NewEditCategoryRuleActivity.MODE, NewEditCategoryRuleActivity.Mode.NEW_ITEM);
        startActivityForResult(intent, REQUEST_CATEGORY_RULE);
    }

    @NonNull
    @Override
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {
        Uri uri = DataContentProvider.CONTENT_CATEGORY_RULES;
        String[] projection = new String[] {
                Contract.CategoryRule.ID,
                Contract.CategoryRule.PATTERN,
                Contract.CategoryRule.CATEGORY_NAME
        };
        // the order the rules are matched in, so the list reads the way the lookup does
        String sortBy = Contract.CategoryRule.INDEX + " ASC, " + Contract.CategoryRule.ID + " ASC";
        return new CursorLoader(this, uri, projection, null, null, sortBy);
    }

    @Override
    public void onCategoryRuleClick(long id) {
        Intent intent = new Intent(this, NewEditCategoryRuleActivity.class);
        intent.putExtra(NewEditCategoryRuleActivity.MODE, NewEditCategoryRuleActivity.Mode.EDIT_ITEM);
        intent.putExtra(NewEditCategoryRuleActivity.ID, id);
        startActivityForResult(intent, REQUEST_CATEGORY_RULE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (requestCode == REQUEST_CATEGORY_RULE) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID)) {
                offerCategoryRule(data.getLongExtra(NewEditCategoryRuleActivity.RESULT_RULE_ID, 0L));
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void offerCategoryRule(long ruleId) {
        final ContentResolver contentResolver = getApplicationContext().getContentResolver();
        final Bundle extras = new Bundle();
        extras.putLong(DataContentProvider.KEY_RULE_ID, ruleId);
        Bundle result = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_COUNT_CATEGORY_RULE, null, extras);
        int transactions = result != null ? (int) result.getLong(DataContentProvider.KEY_TRANSACTIONS) : 0;
        if (transactions > 0) {
            ThemedDialog.buildMaterialDialog(this)
                    .setMessage(getResources().getQuantityString(R.plurals.message_apply_category_rule, transactions, transactions))
                    .setPositiveButton(R.string.action_apply, new DialogInterface.OnClickListener() {

                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            applyCategoryRule(contentResolver, extras);
                        }

                    })
                    .setNegativeButton(R.string.action_not_now, null)
                    .show();
        }
    }

    private void applyCategoryRule(final ContentResolver contentResolver, Bundle extras) {
        final Bundle record = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_APPLY_CATEGORY_RULE, null, extras);
        int transactions = record != null ? (int) record.getLong(DataContentProvider.KEY_TRANSACTIONS) : 0;
        if (transactions > 0) {
            View anchor = Utils.findViewGroupByIds(this,
                    R.id.primary_panel_container_frame_layout,
                    R.id.primary_panel_container_card_view
            );
            String message = getResources().getQuantityString(R.plurals.snackbar_message_category_rule_applied, transactions, transactions);
            DeletedItemSnackbar.show(anchor, message, new Runnable() {

                @Override
                public void run() {
                    restoreCategoryRule(contentResolver, record);
                }

            });
        }
    }

    private void restoreCategoryRule(ContentResolver contentResolver, Bundle record) {
        Bundle result = contentResolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_RESTORE_CATEGORY_RULE, null, record);
        if (result == null || !result.getBoolean(DataContentProvider.KEY_RESTORED)) {
            ThemedDialog.buildMaterialDialog(this)
                    .setTitle(R.string.title_error)
                    .setMessage(R.string.message_error_restore_category_rule)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }

    @Override
    public void onCategoryRuleLongClick(final long id, String pattern) {
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.title_warning)
                .setMessage(getString(R.string.message_delete_category_rule, pattern))
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {

                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Uri uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORY_RULES, id);
                        getContentResolver().delete(uri, null, null);
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
