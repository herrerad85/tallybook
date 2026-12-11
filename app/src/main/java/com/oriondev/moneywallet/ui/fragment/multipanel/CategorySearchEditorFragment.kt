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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.res.ColorStateList
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView

import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.widget.ImageViewCompat
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader

import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.tabs.TabLayout
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.SearchCategoryLoader
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.IconLoader

import java.text.NumberFormat
import java.util.Collections
import java.util.HashSet
import java.util.LinkedHashMap
import java.util.TreeSet

/**
 * The expense and income categories, one tab each, every parent able to show its children, with
 * the system categories under them in both tabs. A parent's checkbox ticks it with every child.
 */
class CategorySearchEditorFragment : SearchEditorFragment(), LoaderManager.LoaderCallbacks<MutableList<SearchCategoryLoader.Entry>> {

    companion object {

        private const val SS_TAB = "CategorySearchEditorFragment::SavedState::Tab"
        private const val SS_EXPANDED = "CategorySearchEditorFragment::SavedState::Expanded"

        private const val LOADER_ID = 1

        private const val TAB_INCOME = 1

        private const val CHILD_INDENT_DP = 32f

        private fun getCheckedState(category: SearchCategoryLoader.Entry, ids: Set<Long>): Int {
            val own: List<Long> = category.getIds()
            var ticked = 0
            for (id in own) {
                if (ids.contains(id)) {
                    ticked++
                }
            }
            return if (ticked == 0) MaterialCheckBox.STATE_UNCHECKED
            else if (ticked == own.size) MaterialCheckBox.STATE_CHECKED else MaterialCheckBox.STATE_INDETERMINATE
        }
    }

    private var mTab: Int = 0
    private val mExpanded: MutableSet<Long> = HashSet()

    private var mTabLayout: TabLayout? = null
    private var mList: ViewGroup? = null

    /**
     * Null until the first load lands.
     */
    private var mCategories: MutableList<SearchCategoryLoader.Entry>? = null

    private val mRows: MutableMap<SearchCategoryLoader.Entry, View> = LinkedHashMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            mTab = savedInstanceState.getInt(SS_TAB)
            val expanded: LongArray? = savedInstanceState.getLongArray(SS_EXPANDED)
            if (expanded != null) {
                for (id in expanded) {
                    mExpanded.add(id)
                }
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_search_editor_list, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mList = view.findViewById<ViewGroup>(R.id.search_list_linear_layout)
        mTabLayout = view.findViewById<TabLayout>(R.id.search_category_tab_layout)
        mTabLayout!!.setVisibility(View.VISIBLE)
        mTabLayout!!.addTab(mTabLayout!!.newTab().setText(R.string.menu_category_tab_expense))
        mTabLayout!!.addTab(mTabLayout!!.newTab().setText(R.string.menu_category_tab_income), mTab == TAB_INCOME)
        val scroll = view.findViewById<ScrollView>(R.id.search_list_scroll_view)
        mTabLayout!!.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {

            override fun onTabSelected(tab: TabLayout.Tab) {
                mTab = tab.position
                bindList()
                scroll.scrollTo(0, 0)
                // scrollTo leaves a running fling going, and its next frame would carry the new list back down. A fling with no velocity replaces it.
                scroll.fling(0)
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {

            }

            override fun onTabReselected(tab: TabLayout.Tab?) {

            }

        })
        bindClear(view, { getFilter()!!.setCategoryIds(Collections.emptySet()) })
        LoaderManager.getInstance(this).initLoader(LOADER_ID, null, this)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<MutableList<SearchCategoryLoader.Entry>> {
        return SearchCategoryLoader(requireContext())
    }

    override fun onLoadFinished(loader: Loader<MutableList<SearchCategoryLoader.Entry>>, categories: MutableList<SearchCategoryLoader.Entry>?) {
        mCategories = categories
        bindList()
    }

    override fun onLoaderReset(loader: Loader<MutableList<SearchCategoryLoader.Entry>>) {
    }

    private fun bindList() {
        mList!!.removeAllViews()
        mRows.clear()
        if (mCategories == null) {
            return
        }
        val type = if (mTab == TAB_INCOME) Contract.CategoryType.INCOME else Contract.CategoryType.EXPENSE
        var heading = false
        for (category in mCategories!!) {
            if (category.getType() === type) {
                addRow(category, false, mList!!.childCount)
                if (mExpanded.contains(category.getId())) {
                    for (child in category.getChildren()) {
                        addRow(child, true, mList!!.childCount)
                    }
                }
            } else if (category.getType() === Contract.CategoryType.SYSTEM) {
                if (!heading) {
                    addHeading()
                    heading = true
                }
                addRow(category, false, mList!!.childCount)
            }
        }
        bindChecks()
    }

    private fun addHeading() {
        val heading = TextView(requireContext())
        val padding = Math.round(16 * resources.displayMetrics.density)
        heading.setPaddingRelative(padding, padding, padding, padding / 2)
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        heading.setTextColor(ThemeEngine.getTheme().textColorSecondary)
        heading.setText(R.string.menu_category_tab_system)
        ViewCompat.setAccessibilityHeading(heading, true)
        mList!!.addView(heading)
    }

    private fun addRow(category: SearchCategoryLoader.Entry, child: Boolean, index: Int) {
        val row = layoutInflater.inflate(R.layout.layout_search_editor_category_row, mList, false)
        val checkBox = row.findViewById<MaterialCheckBox>(R.id.search_row_check_box)
        val theme: ITheme = ThemeEngine.getTheme()
        val accent = ThemedDialog.getAccentColor()
        checkBox.setButtonTintList(ColorStateList(arrayOf(
                intArrayOf(com.google.android.material.R.attr.state_indeterminate),
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
        ), intArrayOf(accent, accent, theme.textColorSecondary)))
        checkBox.setButtonIconTintList(ColorStateList.valueOf(theme.getBestTextColor(accent)))
        IconLoader.parseAndLoad(category.getIcon(), row.findViewById<ImageView>(R.id.search_row_icon_image_view))
        row.findViewById<TextView>(R.id.search_row_name_text_view).setText(category.getName())
        val count = category.getCount()
        row.findViewById<TextView>(R.id.search_row_count_text_view).setText(NumberFormat.getIntegerInstance().format(count.toLong()))
        row.setContentDescription(resources.getQuantityString(R.plurals.search_category_description, count, category.getName(), count))
        if (child) {
            row.setPaddingRelative(row.paddingStart + Math.round(CHILD_INDENT_DP * resources.displayMetrics.density),
                    row.paddingTop, row.paddingEnd, row.paddingBottom)
        } else if (!category.getChildren().isEmpty()) {
            val expand = row.findViewById<ImageView>(R.id.search_row_expand_image_view)
            expand.setVisibility(View.VISIBLE)
            ImageViewCompat.setImageTintList(expand, ColorStateList.valueOf(theme.iconColor))
            bindExpand(expand, category)
            expand.setOnClickListener { v -> toggleExpanded(category, expand) }
        }
        row.setOnClickListener { v -> onRowClick(category) }
        ViewCompat.setAccessibilityDelegate(row, object : AccessibilityDelegateCompat() {

            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                val state = checkBox.checkedState
                info.setClassName(CheckBox::class.java.name)
                info.setCheckable(true)
                info.setChecked(state == MaterialCheckBox.STATE_CHECKED)
                if (state == MaterialCheckBox.STATE_INDETERMINATE) {
                    info.setStateDescription(getString(R.string.search_partly_checked))
                }
            }

        })
        mList!!.addView(row, index)
        mRows.put(category, row)
    }

    private fun bindExpand(expand: ImageView, category: SearchCategoryLoader.Entry) {
        val expanded = mExpanded.contains(category.getId())
        expand.setRotation(if (expanded) 180f else 0f)
        expand.setContentDescription(getString(if (expanded) R.string.search_hide_subcategories
        else R.string.search_show_subcategories, category.getName()))
    }

    /**
     * Adds or removes the children under the parent's row, so the rest of the list stays put.
     */
    private fun toggleExpanded(category: SearchCategoryLoader.Entry, expand: ImageView) {
        val expanding = !mExpanded.remove(category.getId())
        if (expanding) {
            mExpanded.add(category.getId())
        }
        var index = mList!!.indexOfChild(mRows.get(category)) + 1
        for (child in category.getChildren()) {
            if (expanding) {
                addRow(child, true, index++)
            } else {
                mList!!.removeView(mRows.remove(child))
            }
        }
        bindExpand(expand, category)
        bindChecks()
    }

    /**
     * A ticked parent unticks with every child, an unticked or partly ticked one ticks with every
     * child, and a child or a system category toggles alone.
     */
    private fun onRowClick(category: SearchCategoryLoader.Entry) {
        val ids: MutableSet<Long> = TreeSet(getFilter()!!.getCategoryIds())
        if (getCheckedState(category, ids) == MaterialCheckBox.STATE_CHECKED) {
            ids.removeAll(category.getIds())
        } else {
            ids.addAll(category.getIds())
        }
        getFilter()!!.setCategoryIds(ids)
        onFilterChanged()
        bindChecks()
    }

    private fun bindChecks() {
        val ids: Set<Long> = getFilter()!!.getCategoryIds()
        for (row in mRows.entries) {
            val checkBox = row.value.findViewById<MaterialCheckBox>(R.id.search_row_check_box)
            checkBox.setCheckedState(getCheckedState(row.key, ids))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SS_TAB, mTab)
        val expanded = LongArray(mExpanded.size)
        var i = 0
        for (id in mExpanded) {
            expanded[i++] = id
        }
        outState.putLongArray(SS_EXPANDED, expanded)
    }
}
