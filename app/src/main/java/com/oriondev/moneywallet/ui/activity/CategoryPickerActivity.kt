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
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.viewpager.widget.PagerAdapter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.oriondev.moneywallet.R;
import com.oriondev.moneywallet.model.Category;
import com.oriondev.moneywallet.storage.database.Contract;
import com.oriondev.moneywallet.storage.database.DataContentProvider;
import com.oriondev.moneywallet.ui.activity.base.SinglePanelViewPagerActivity;
import com.oriondev.moneywallet.ui.adapter.pager.CategoryViewPagerAdapter;
import com.oriondev.moneywallet.ui.fragment.primary.CategoryListFragment;
import com.oriondev.moneywallet.ui.view.theme.ITheme;
import com.oriondev.moneywallet.ui.view.theme.Util;
import com.oriondev.moneywallet.utils.IconLoader;

/**
 * Created by andre on 17/03/2018.
 */
public class CategoryPickerActivity extends SinglePanelViewPagerActivity implements CategoryListFragment.Controller {

    public static final String SHOW_SUB_CATEGORIES = "CategoryPickerActivity::Argument::ShowSubCategories";
    public static final String SHOW_SYSTEM_CATEGORIES = "CategoryPickerActivity::Argument::ShowSystemCategories";
    public static final String RESULT_CATEGORY = "CategoryPickerActivity::Result::Category";
    public static final String ONLY_TYPE = "CategoryPickerActivity::Argument::OnlyType";
    public static final String RULE_DESCRIPTION = "CategoryPickerActivity::Argument::RuleDescription";
    public static final String RESULT_RULE_PATTERN = "CategoryPickerActivity::Result::RulePattern";

    private static final String SS_QUERY = "CategoryPickerActivity::SavedState::Query";

    private static final int REQUEST_NEW_CATEGORY = 375;

    private String mQuery = "";

    private MaterialCheckBox mRuleCheckBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // The fragments pull the query when they build their adapters, so a restored query has
        // to be in the field already by then.
        if (savedInstanceState != null) {
            mQuery = savedInstanceState.getString(SS_QUERY, "");
        }
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(SS_QUERY, mQuery);
    }

    @Override
    protected void onToolbarReady(Toolbar toolbar) {
        toolbar.setTitle(null);
        View view = getLayoutInflater().inflate(R.layout.layout_toolbar_search_view, toolbar, true);
        EditText searchEditText = view.findViewById(R.id.search_edit_text);
        searchEditText.setText(mQuery);
        searchEditText.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString();
                // The view state restore after a rotation sets the same text again and would
                // filter for nothing.
                if (!query.equals(mQuery)) {
                    mQuery = query;
                    for (Fragment fragment : getSupportFragmentManager().getFragments()) {
                        if (fragment instanceof CategoryListFragment) {
                            ((CategoryListFragment) fragment).setQuery(mQuery);
                        }
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {

            }

        });
    }

    @Override
    public String getCategoryQuery() {
        return mQuery;
    }

    @NonNull
    @Override
    protected PagerAdapter onCreatePagerAdapter(FragmentManager fragmentManager) {
        boolean showSubCategories = true;
        boolean showSystemCategories = false;
        Intent intent = getIntent();
        if (intent != null) {
            showSubCategories = intent.getBooleanExtra(SHOW_SUB_CATEGORIES, true);
            showSystemCategories = intent.getBooleanExtra(SHOW_SYSTEM_CATEGORIES, false);
        }
        return new CategoryViewPagerAdapter(fragmentManager, this, showSubCategories, showSystemCategories, getOnlyType());
    }

    private Contract.CategoryType getOnlyType() {
        Intent intent = getIntent();
        return intent != null ? (Contract.CategoryType) intent.getSerializableExtra(ONLY_TYPE) : null;
    }

    @Override
    protected void onCreateHeaderView(LayoutInflater inflater, ViewGroup parent, Bundle savedInstanceState) {
        super.onCreateHeaderView(inflater, parent, savedInstanceState);
        String pattern = getRulePattern();
        if (pattern != null) {
            inflater.inflate(R.layout.layout_category_picker_rule, parent, true);
            mRuleCheckBox = parent.findViewById(R.id.rule_check_box);
            mRuleCheckBox.setText(getString(R.string.hint_category_rule_from_description, pattern));
        }
    }

    private String getRulePattern() {
        Intent intent = getIntent();
        String description = intent != null ? intent.getStringExtra(RULE_DESCRIPTION) : null;
        if (description == null || description.trim().length() < 3) {
            return null;
        }
        return description.trim();
    }

    @Override
    protected void onThemeSetup(@NonNull ITheme theme) {
        super.onThemeSetup(theme);
        if (mRuleCheckBox != null) {
            int background = theme.getColorPrimaryBackground();
            int text = theme.getBestTextColor(background);
            int checked = Util.visibleOr(theme.getColorAccent(), background, text);
            mRuleCheckBox.setTextColor(text);
            mRuleCheckBox.setButtonTintList(new ColorStateList(new int[][] {
                    new int[] {android.R.attr.state_checked},
                    new int[] {-android.R.attr.state_checked}
            }, new int[] {checked, text}));
            mRuleCheckBox.setButtonIconTintList(ColorStateList.valueOf(background));
        }
    }

    @Override
    protected void onCreatePanelView(LayoutInflater inflater, ViewGroup parent, Bundle savedInstanceState) {
        super.onCreatePanelView(inflater, parent, savedInstanceState);
        if (savedInstanceState == null && getOnlyType() == null) {
            setViewPagerPosition(1);
        }
    }

    @Override
    protected int getActivityTitleRes() {
        return R.string.title_activity_category_picker;
    }

    @Override
    protected void onFloatingActionButtonClick() {
        Intent intent = new Intent(this, NewEditCategoryActivity.class);
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM);
        String name = mQuery.trim();
        if (!name.isEmpty()) {
            intent.putExtra(NewEditCategoryActivity.NAME, name);
        }
        if (getOnlyType() != null) {
            intent.putExtra(NewEditCategoryActivity.TYPE, getOnlyType());
            intent.putExtra(NewEditCategoryActivity.LOCK_TYPE, true);
            startActivityForResult(intent, REQUEST_NEW_CATEGORY);
            return;
        }
        switch (getViewPagerPosition()) {
            case 0:
            case 2:
                intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.INCOME);
                break;
            case 1:
                intent.putExtra(NewEditCategoryActivity.TYPE, Contract.CategoryType.EXPENSE);
                break;
        }
        startActivityForResult(intent, REQUEST_NEW_CATEGORY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_NEW_CATEGORY) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID)) {
                pickCategory(data.getLongExtra(NewEditCategoryActivity.RESULT_CATEGORY_ID, 0L), getOnlyType());
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public void onCategoryClick(long id) {
        pickCategory(id, null);
    }

    private void pickCategory(long id, Contract.CategoryType type) {
        ContentResolver contentResolver = getContentResolver();
        Uri uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_CATEGORIES, id);
        String[] projection = new String[] {
                Contract.Category.ID,
                Contract.Category.NAME,
                Contract.Category.ICON,
                Contract.Category.TYPE
        };
        Cursor cursor = contentResolver.query(uri, projection, null, null, null);
        if (cursor != null) {
            Intent intent = new Intent();
            Category category = null;
            if (cursor.moveToFirst()) {
                category = new Category(
                        cursor.getLong(cursor.getColumnIndex(Contract.Category.ID)),
                        cursor.getString(cursor.getColumnIndex(Contract.Category.NAME)),
                        IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Category.ICON))),
                        Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndex(Contract.Category.TYPE)))
                );
            }
            cursor.close();
            if (type != null && (category == null || category.getType() != type)) {
                return;
            }
            intent.putExtra(RESULT_CATEGORY, category);
            if (category != null && mRuleCheckBox != null && mRuleCheckBox.isChecked()) {
                intent.putExtra(RESULT_RULE_PATTERN, getRulePattern());
            }
            setResult(RESULT_OK, intent);
            finish();
        }
    }
}